package com.oryno.piggy_ledger.service

import android.content.Context
import android.util.Log
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import com.android.installreferrer.api.ReferrerDetails
import com.clerk.api.Clerk
import com.oryno.piggy_ledger.BuildConfig
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.data.ApiClient
import com.oryno.piggy_ledger.data.ApiSyncResult
import com.oryno.piggy_ledger.data.ClaimReferralRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Handles one-time Google Play Install Referrer capture and deferred referral attribution
 * once the user signs in with Clerk.
 *
 * - Never clears [KEY_REFERRER_CHECKED] on logout so Play Store is not re-queried on every launch.
 * - Retains [KEY_PENDING_REFERRAL_CODE] across pre-auth onboarding and transient network failures.
 * - Always calls [InstallReferrerClient.endConnection] to avoid service leaks.
 */
object InstallReferrerManager {
    private const val TAG = "InstallReferrerMgr"

    const val PREFS_NAME = "piggy_referral_prefs"
    const val KEY_REFERRER_CHECKED = "referrer_checked"
    const val KEY_PENDING_REFERRAL_CODE = "pending_referral_code"
    const val KEY_CLAIMED_REFERRAL_CODE = "claimed_referral_code"
    const val KEY_CLAIMED_FOR_USER_ID = "claimed_for_user_id"
    const val KEY_OWN_REFERRAL_CODE = "own_referral_code"
    const val KEY_OWN_REFERRAL_USER_ID = "own_referral_user_id"
    const val KEY_GIFT_SHARE_COUNT = "gift_share_count"
    const val KEY_INVITED_TOTAL_COUNT = "invited_total_count"
    const val KEY_INVITED_ACTIVE_COUNT = "invited_active_count"
    const val KEY_INVITED_STATS_USER_ID = "invited_stats_user_id"

    const val PLAY_STORE_BASE_URL = "https://play.google.com/store/apps/details"
    const val PACKAGE_ID = "com.oryno.piggy_ledger"
    const val DEFAULT_PLAY_STORE_URL = "$PLAY_STORE_BASE_URL?id=$PACKAGE_ID"

    /** Crockford/Base32 alphabet (32 symbols) excluding confusing 0/O/1/I characters. */
    internal const val CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private val VALID_CODE_REGEX = Regex("^[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{4,16}$")

    private val secureRandom = SecureRandom()
    private val observerStarted = AtomicBoolean(false)
    private val referrerCheckInFlight = AtomicBoolean(false)
    private val claimMutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _referralStatsUpdates = MutableStateFlow(0)
    val referralStatsUpdates: StateFlow<Int> = _referralStatsUpdates.asStateFlow()

    fun start(context: Context) {
        val appContext = context.applicationContext ?: context
        startSessionObserver(appContext)
        if (!isReferrerChecked(appContext)) {
            scope.launch {
                checkInstallReferrerOnce(appContext)
            }
        }
    }

    private fun startSessionObserver(appContext: Context) {
        if (!observerStarted.compareAndSet(false, true)) return
        scope.launch {
            try {
                combine(Clerk.userFlow, Clerk.sessionFlow) { user, session ->
                    user?.id?.trim().orEmpty() to session?.id?.trim().orEmpty()
                }
                    .distinctUntilChanged()
                    .collect { (userId, sessionId) ->
                        if (userId.isNotEmpty() && sessionId.isNotEmpty()) {
                            claimPendingReferralIfReady(appContext)
                        }
                    }
            } catch (t: Throwable) {
                Log.w(TAG, "Clerk session observer stopped: ${t.message}")
            }
        }
    }

    private fun checkInstallReferrerOnce(appContext: Context) {
        if (isReferrerChecked(appContext)) return
        if (!referrerCheckInFlight.compareAndSet(false, true)) return

        val client = try {
            InstallReferrerClient.newBuilder(appContext).build()
        } catch (t: Throwable) {
            referrerCheckInFlight.set(false)
            Log.w(TAG, "Failed to build InstallReferrerClient: ${t.message}")
            return
        }

        val finished = AtomicBoolean(false)
        fun finishSafely() {
            if (finished.compareAndSet(false, true)) {
                try {
                    client.endConnection()
                } catch (_: Throwable) {
                    // Best-effort cleanup
                } finally {
                    referrerCheckInFlight.set(false)
                }
            }
        }

        try {
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(responseCode: Int) {
                    try {
                        when (responseCode) {
                            InstallReferrerClient.InstallReferrerResponse.OK -> {
                                val details: ReferrerDetails? = try {
                                    client.installReferrer
                                } catch (t: Throwable) {
                                    Log.w(TAG, "Failed reading installReferrer: ${t.message}")
                                    null
                                }
                                val parsedCode = parseReferralCode(details?.installReferrer)
                                if (parsedCode != null) {
                                    savePendingReferralCode(appContext, parsedCode)
                                    PiggyAnalytics.trackEvent(
                                        "referral_code_captured",
                                        mapOf("source" to "play_install_referrer")
                                    )
                                    scope.launch {
                                        claimPendingReferralIfReady(appContext)
                                    }
                                }
                                markReferrerChecked(appContext, true)
                            }
                            InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED,
                            InstallReferrerClient.InstallReferrerResponse.DEVELOPER_ERROR -> {
                                // Permanent for this device/environment; don't re-query every launch.
                                markReferrerChecked(appContext, true)
                            }
                            InstallReferrerClient.InstallReferrerResponse.SERVICE_UNAVAILABLE,
                            InstallReferrerClient.InstallReferrerResponse.SERVICE_DISCONNECTED,
                            InstallReferrerClient.InstallReferrerResponse.PERMISSION_ERROR -> {
                                // Transient or unavailable right now; allow retry on a future launch.
                                Log.w(TAG, "Install referrer unavailable (code=$responseCode); will retry later.")
                            }
                            else -> {
                                Log.w(TAG, "Unexpected install referrer response code=$responseCode")
                            }
                        }
                    } finally {
                        finishSafely()
                    }
                }

                override fun onInstallReferrerServiceDisconnected() {
                    finishSafely()
                }
            })
        } catch (t: Throwable) {
            Log.w(TAG, "InstallReferrerClient.startConnection failed: ${t.message}")
            finishSafely()
        }
    }

    suspend fun claimPendingReferralIfReady(context: Context): Boolean {
        val appContext = context.applicationContext ?: context
        return claimMutex.withLock {
            val apiUrl = BuildConfig.NEON_API_URL
            if (apiUrl.isBlank() || apiUrl.contains("placeholder", ignoreCase = true)) {
                return@withLock false
            }

            val pendingCode = getPendingReferralCode(appContext) ?: return@withLock false
            val userId = (ClerkSyncAuthProvider.currentUserId() ?: Clerk.user?.id)?.trim().orEmpty()
            if (userId.isEmpty()) return@withLock false

            val authHeader = ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = false)
            if (authHeader.isNullOrBlank()) return@withLock false

            when (val result = ApiClient.claimReferral(authHeader, ClaimReferralRequest(pendingCode))) {
                is ApiSyncResult.Success -> {
                    markReferralClaimed(appContext, pendingCode, userId)
                    PiggyAnalytics.trackEvent(
                        "referral_claim_succeeded",
                        mapOf("status" to result.data.status.ifBlank { "claimed" })
                    )
                    true
                }
                is ApiSyncResult.HttpError -> {
                    if (!result.isTransient && result.code in setOf(400, 404, 409, 422)) {
                        // Definitive rejection (invalid code, self-invite, already claimed).
                        clearPendingReferralCode(appContext)
                        PiggyAnalytics.trackEvent(
                            "referral_claim_rejected",
                            mapOf("http_code" to result.code.toString())
                        )
                    } else {
                        Log.w(TAG, "Transient referral claim failure (HTTP ${result.code}); keeping pending code.")
                    }
                    false
                }
                is ApiSyncResult.NetworkError,
                is ApiSyncResult.ParseError -> {
                    Log.w(TAG, "Referral claim deferred due to transient error.")
                    false
                }
            }
        }
    }

    /**
     * Parses a Play Install Referrer string (raw or URL-encoded) and returns a normalized
     * Crockford/Base32 referral code, or `null` for organic/empty/invalid values.
     */
    internal fun parseReferralCode(rawReferrer: String?): String? {
        if (rawReferrer.isNullOrBlank()) return null

        var decoded = rawReferrer.trim()
        repeat(2) {
            if (decoded.contains('%')) {
                decoded = try {
                    URLDecoder.decode(decoded, "UTF-8")
                } catch (_: IllegalArgumentException) {
                    return@repeat
                }
            }
        }

        val refValue = decoded
            .split('&')
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val key = pair.substring(0, idx).trim().lowercase(Locale.ROOT)
                val value = pair.substring(idx + 1).trim()
                if (key == "ref") value else null
            }
            .firstOrNull()
            ?: return null

        return normalizeReferralCode(refValue)
    }

    internal fun normalizeReferralCode(rawCode: String?): String? {
        if (rawCode.isNullOrBlank()) return null
        val normalized = rawCode.trim().uppercase(Locale.ROOT)
        return if (VALID_CODE_REGEX.matches(normalized)) normalized else null
    }

    fun generateReferralCode(length: Int = 6): String {
        val safeLen = length.coerceIn(4, 16)
        return buildString(safeLen) {
            repeat(safeLen) {
                append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
            }
        }
    }

    fun buildShareLink(referralCode: String): String {
        val normalized = requireNotNull(normalizeReferralCode(referralCode)) {
            "Invalid referral code format"
        }
        val referrerParam = "utm_source=invite&ref=$normalized"
        val encodedReferrer = URLEncoder.encode(referrerParam, "UTF-8")
        return "$PLAY_STORE_BASE_URL?id=$PACKAGE_ID&referrer=$encodedReferrer"
    }

    /**
     * Returns the personalized Play Store invite URL when [referralCode] is valid,
     * falling back to the plain Play Store listing URL otherwise.
     */
    fun resolveShareUrl(referralCode: String?): String {
        val normalized = normalizeReferralCode(referralCode) ?: return DEFAULT_PLAY_STORE_URL
        return buildShareLink(normalized)
    }

    /**
     * Fetches the signed-in user's own referral code from `GET /api/referrals/invited`
     * and caches it per Clerk `userId`. Returns the cached code if offline or on failure.
     */
    suspend fun fetchAndCacheOwnReferralCodeIfReady(context: Context): String? {
        val appContext = context.applicationContext ?: context
        val userId = (ClerkSyncAuthProvider.currentUserId() ?: Clerk.user?.id)?.trim().orEmpty()
        if (userId.isEmpty()) return null

        val cached = getOwnReferralCode(appContext, userId)
        val apiUrl = BuildConfig.NEON_API_URL
        if (apiUrl.isBlank() || apiUrl.contains("placeholder", ignoreCase = true)) {
            return cached
        }

        val authHeader = ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = false)
        if (authHeader.isNullOrBlank()) return cached

        return when (val result = ApiClient.fetchInvitedUsers(authHeader)) {
            is ApiSyncResult.Success -> {
                val totalCount = maxOf(result.data.total_count, result.data.invited_users.size)
                val activeCount = result.data.invited_users.count {
                    it.status.equals("qualified", ignoreCase = true) ||
                        it.status.equals("rewarded", ignoreCase = true)
                }
                saveInvitedStats(appContext, userId, totalCount, activeCount)
                val fresh = normalizeReferralCode(result.data.referral_code)
                if (fresh != null) {
                    saveOwnReferralCode(appContext, userId, fresh)
                    fresh
                } else {
                    cached
                }
            }
            else -> cached
        }
    }

    fun recordGiftShare(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getInt(KEY_GIFT_SHARE_COUNT, 0)
        prefs.edit().putInt(KEY_GIFT_SHARE_COUNT, current + 1).apply()
        _referralStatsUpdates.update { it + 1 }
    }

    fun saveInvitedStats(context: Context, userId: String, totalCount: Int, activeCount: Int) {
        val cleanUserId = userId.trim()
        if (cleanUserId.isEmpty()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_INVITED_STATS_USER_ID, cleanUserId)
            .putInt(KEY_INVITED_TOTAL_COUNT, totalCount.coerceAtLeast(0))
            .putInt(KEY_INVITED_ACTIVE_COUNT, activeCount.coerceAtLeast(0))
            .apply()
        _referralStatsUpdates.update { it + 1 }
    }

    fun getReferralAchievementStats(context: Context, userId: String?): Triple<Int, Int, Int> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val giftShares = prefs.getInt(KEY_GIFT_SHARE_COUNT, 0).coerceAtLeast(0)
        val cleanUserId = userId?.trim().orEmpty()
        val storedUserId = prefs.getString(KEY_INVITED_STATS_USER_ID, null).orEmpty()
        val (invitedTotal, invitedActive) = if (cleanUserId.isNotEmpty() && cleanUserId == storedUserId) {
            prefs.getInt(KEY_INVITED_TOTAL_COUNT, 0).coerceAtLeast(0) to
                prefs.getInt(KEY_INVITED_ACTIVE_COUNT, 0).coerceAtLeast(0)
        } else {
            0 to 0
        }
        return Triple(giftShares, invitedTotal, invitedActive)
    }

    fun clearUserReferralStats(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_GIFT_SHARE_COUNT)
            .remove(KEY_INVITED_TOTAL_COUNT)
            .remove(KEY_INVITED_ACTIVE_COUNT)
            .remove(KEY_INVITED_STATS_USER_ID)
            .remove(KEY_OWN_REFERRAL_CODE)
            .remove(KEY_OWN_REFERRAL_USER_ID)
            .apply()
        _referralStatsUpdates.update { it + 1 }
    }

    fun getOwnReferralCode(context: Context, userId: String?): String? {
        val cleanUserId = userId?.trim().orEmpty()
        if (cleanUserId.isEmpty()) return null
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_OWN_REFERRAL_USER_ID, null) != cleanUserId) return null
        return prefs.getString(KEY_OWN_REFERRAL_CODE, null)?.let(::normalizeReferralCode)
    }

    internal fun saveOwnReferralCode(context: Context, userId: String, rawCode: String): Boolean {
        val cleanUserId = userId.trim()
        val normalized = normalizeReferralCode(rawCode) ?: return false
        if (cleanUserId.isEmpty()) return false
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OWN_REFERRAL_USER_ID, cleanUserId)
            .putString(KEY_OWN_REFERRAL_CODE, normalized)
            .apply()
        return true
    }

    internal fun isReferrerChecked(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_REFERRER_CHECKED, false)

    internal fun markReferrerChecked(context: Context, checked: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_REFERRER_CHECKED, checked)
            .apply()
    }

    internal fun getPendingReferralCode(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_REFERRAL_CODE, null)
            ?.let(::normalizeReferralCode)

    internal fun savePendingReferralCode(context: Context, rawCode: String): Boolean {
        val normalized = normalizeReferralCode(rawCode) ?: return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getString(KEY_CLAIMED_REFERRAL_CODE, null).isNullOrBlank()) {
            return false
        }
        prefs.edit()
            .putString(KEY_PENDING_REFERRAL_CODE, normalized)
            .apply()
        return true
    }

    internal fun clearPendingReferralCode(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PENDING_REFERRAL_CODE)
            .apply()
    }

    internal fun markReferralClaimed(context: Context, code: String, userId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CLAIMED_REFERRAL_CODE, code)
            .putString(KEY_CLAIMED_FOR_USER_ID, userId)
            .remove(KEY_PENDING_REFERRAL_CODE)
            .apply()
    }
}
