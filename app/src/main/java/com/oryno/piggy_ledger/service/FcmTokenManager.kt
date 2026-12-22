package com.oryno.piggy_ledger.service

import android.content.Context
import android.util.Log
import com.clerk.api.Clerk
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.oryno.piggy_ledger.BuildConfig
import com.oryno.piggy_ledger.data.ApiClient
import com.oryno.piggy_ledger.data.ApiSyncResult
import com.oryno.piggy_ledger.data.NotificationRemoteManager
import com.oryno.piggy_ledger.data.RegisterFcmTokenRequest
import com.oryno.piggy_ledger.data.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

data class FcmRegistrationDiagnostics(
    val state: String = "IDLE",
    val firebaseInitialized: Boolean = false,
    val hasToken: Boolean = false,
    val tokenPreview: String? = null,
    val registeredEmail: String? = null,
    val registeredUserId: String? = null,
    val lastError: String? = null,
    val lastRegisteredAtMillis: Long = 0L
)

object FcmTokenManager {
    private const val TAG = "FcmTokenManager"
    private const val PREFS_NAME = "piggy_fcm_prefs"
    private const val KEY_FCM_TOKEN = "fcm_token"
    private const val KEY_LAST_SYNCED_SIGNATURE = "last_synced_signature"

    private val syncMutex = Mutex()
    private val prefsLock = Any()
    private val observerStarted = AtomicBoolean(false)
    private val observerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var hasRegisteredInCurrentProcess = false

    private val _diagnosticsFlow = MutableStateFlow(FcmRegistrationDiagnostics())
    val diagnosticsFlow: StateFlow<FcmRegistrationDiagnostics> = _diagnosticsFlow.asStateFlow()

    fun getCachedTokenSync(context: Context): String? = synchronized(prefsLock) {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FCM_TOKEN, null)
            ?.trim()
        raw?.takeIf { it.isNotEmpty() }
    }

    fun saveTokenLocally(context: Context, token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) return
        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val prev = prefs.getString(KEY_FCM_TOKEN, null)?.trim()
            val editor = prefs.edit().putString(KEY_FCM_TOKEN, clean)
            if (prev != clean) {
                editor.remove(KEY_LAST_SYNCED_SIGNATURE)
            }
            editor.apply()
        }
        val prevDiag = _diagnosticsFlow.value
        _diagnosticsFlow.value = prevDiag.copy(
            hasToken = true,
            tokenPreview = clean.take(10) + "…"
        )
    }

    fun clearSyncState(context: Context, wipeToken: Boolean = false) {
        hasRegisteredInCurrentProcess = false
        synchronized(prefsLock) {
            val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LAST_SYNCED_SIGNATURE)
            if (wipeToken) {
                editor.remove(KEY_FCM_TOKEN)
            }
            editor.apply()
        }
        _diagnosticsFlow.value = FcmRegistrationDiagnostics(
            hasToken = !wipeToken && getCachedTokenSync(context) != null,
            tokenPreview = if (wipeToken) null else getCachedTokenSync(context)?.take(10)?.plus("…")
        )
    }

    internal fun normalizeBackendLanguage(rawLanguage: String?): String {
        val clean = rawLanguage?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return if (clean.startsWith("ar")) "ar" else "en"
    }

    internal fun normalizeCountryCode(rawCountry: String?): String {
        val clean = rawCountry?.trim()?.uppercase(Locale.ROOT).orEmpty()
        return if (clean.length == 2 && clean.all { it.isLetter() }) clean else "EG"
    }

    internal fun buildSyncSignature(
        userId: String,
        token: String,
        tier: String,
        language: String,
        countryCode: String,
        appVersion: String,
        email: String = ""
    ): String = "$userId|$token|$tier|$language|$countryCode|$appVersion|$email"

    /**
     * Observes Clerk's async userFlow + sessionFlow from Application startup so that the moment
     * a persisted session finishes hydrating or a user signs in, the device registers its FCM
     * token with Neon and pulls the latest notification inbox without missing cold-boot timing.
     */
    fun startSessionObserver(context: Context) {
        if (!observerStarted.compareAndSet(false, true)) return
        val appContext = context.applicationContext ?: context
        observerScope.launch {
            try {
                combine(Clerk.userFlow, Clerk.sessionFlow) { user, session ->
                    user?.id?.trim().orEmpty() to session?.id?.trim().orEmpty()
                }
                    .distinctUntilChanged()
                    .collect { (userId, sessionId) ->
                        if (userId.isNotEmpty() && sessionId.isNotEmpty()) {
                            Log.i(TAG, "Clerk session ready; syncing FCM token & inbox")
                            var registered = syncTokenWithBackendIfSignedIn(
                                context = appContext,
                                force = !hasRegisteredInCurrentProcess
                            )
                            if (!registered) {
                                delay(3_000L)
                                registered = syncTokenWithBackendIfSignedIn(
                                    context = appContext,
                                    force = !hasRegisteredInCurrentProcess
                                )
                            }
                            if (!registered) {
                                Log.w(TAG, "Initial FCM registration did not complete: ${_diagnosticsFlow.value.lastError}")
                            }
                            try {
                                NotificationRemoteManager.syncHistoryFromServer(appContext)
                            } catch (t: Throwable) {
                                Log.w(TAG, "History sync after session ready failed: ${t.message}")
                            }
                        } else if (userId.isEmpty()) {
                            hasRegisteredInCurrentProcess = false
                        }
                    }
            } catch (t: Throwable) {
                Log.w(TAG, "Clerk session observer stopped: ${t.message}")
            }
        }
    }

    /**
     * Waits briefly for Clerk SDK to finish hydrating sessionFlow/userFlow if local preferences
     * indicate the user is signed in, avoiding false-negative cold-start aborts.
     */
    suspend fun awaitClerkSessionIfSignedIn(
        context: Context,
        timeoutMs: Long = 6_000L
    ): Pair<String, String>? {
        val fastUserId = (ClerkSyncAuthProvider.currentUserId() ?: Clerk.user?.id)?.trim().orEmpty()
        val fastAuth = ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = false)
        if (fastUserId.isNotEmpty() && !fastAuth.isNullOrBlank()) {
            return fastUserId to fastAuth
        }

        val likelySignedIn = try {
            fastUserId.isNotEmpty() || UserPreferences.getAuthenticatedSync(context)
        } catch (_: Throwable) {
            false
        }
        if (!likelySignedIn) return null

        withTimeoutOrNull(timeoutMs) {
            combine(Clerk.userFlow, Clerk.sessionFlow) { user, session ->
                (user != null && session != null)
            }.firstOrNull { ready -> ready }
        }

        val resolvedUserId = (ClerkSyncAuthProvider.currentUserId() ?: Clerk.user?.id)?.trim().orEmpty()
        if (resolvedUserId.isEmpty()) return null

        val resolvedAuth = ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = false)
            ?: ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = true)
            ?: return null

        return resolvedUserId to resolvedAuth
    }

    private suspend fun fetchTokenOnce(): Pair<String?, String?> {
        return try {
            suspendCancellableCoroutine { continuation ->
                try {
                    FirebaseMessaging.getInstance().token
                        .addOnSuccessListener { token ->
                            if (continuation.isActive) {
                                continuation.resume(token?.trim()?.takeIf { it.isNotEmpty() } to null)
                            }
                        }
                        .addOnFailureListener { error ->
                            val msg = error.message ?: error.javaClass.simpleName
                            Log.w(TAG, "Failed to fetch FCM token: $msg")
                            if (continuation.isActive) {
                                continuation.resume(null to msg)
                            }
                        }
                } catch (t: Throwable) {
                    val msg = t.message ?: t.javaClass.simpleName
                    Log.w(TAG, "FirebaseMessaging.getInstance().token threw: $msg")
                    if (continuation.isActive) {
                        continuation.resume(null to msg)
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (t: Throwable) {
            null to (t.message ?: t.javaClass.simpleName)
        }
    }

    suspend fun fetchCurrentFcmToken(context: Context): String? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext ?: context
        val isFirebaseInitialized = try {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext) != null || FirebaseApp.getApps(appContext).isNotEmpty()
            } else {
                true
            }
        } catch (t: Throwable) {
            Log.w(TAG, "FirebaseApp check/init failed: ${t.message}")
            false
        }

        if (!isFirebaseInitialized) {
            _diagnosticsFlow.value = _diagnosticsFlow.value.copy(
                state = "UNAVAILABLE",
                firebaseInitialized = false,
                lastError = "FirebaseApp not initialized"
            )
            return@withContext getCachedTokenSync(appContext)
        }

        var fetchedToken: String? = null
        var lastTokenError: String? = null
        val delaysMs = longArrayOf(0L, 1_200L, 2_500L)
        for (waitMs in delaysMs) {
            if (waitMs > 0L) delay(waitMs)
            val (tok, err) = fetchTokenOnce()
            if (!tok.isNullOrBlank()) {
                fetchedToken = tok
                lastTokenError = null
                break
            }
            lastTokenError = err
        }

        if (!fetchedToken.isNullOrBlank()) {
            saveTokenLocally(appContext, fetchedToken)
            fetchedToken
        } else {
            val cached = getCachedTokenSync(appContext)
            if (cached == null) {
                _diagnosticsFlow.value = _diagnosticsFlow.value.copy(
                    state = "UNAVAILABLE",
                    firebaseInitialized = true,
                    hasToken = false,
                    lastError = lastTokenError ?: "FCM token unavailable (check Google Play Services)"
                )
            }
            cached
        }
    }

    suspend fun syncTokenWithBackendIfSignedIn(
        context: Context,
        force: Boolean = false,
        explicitTier: Boolean? = null,
        explicitLanguage: String? = null,
        explicitCountryCode: String? = null,
        explicitEmail: String? = null
    ): Boolean = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext ?: context
            val sessionPair = awaitClerkSessionIfSignedIn(appContext)
            if (sessionPair == null) {
                _diagnosticsFlow.value = _diagnosticsFlow.value.copy(
                    state = "AUTH_MISSING",
                    lastError = "Clerk session not signed in"
                )
                return@withContext false
            }
            val (userId, authHeader) = sessionPair

            val token = fetchCurrentFcmToken(appContext)
            if (token.isNullOrBlank()) {
                Log.w(TAG, "Cannot register device token: FirebaseMessaging returned no token (${_diagnosticsFlow.value.lastError})")
                return@withContext false
            }

            val userPrefs = UserPreferences(appContext)
            val isPro = explicitTier ?: try {
                userPrefs.isPremium.firstOrNull() ?: false
            } catch (_: Exception) {
                false
            }
            val tier = if (isPro) "pro" else "free"

            val rawLang = explicitLanguage?.takeIf { it.isNotBlank() }
                ?: UserPreferences.getSavedAppLanguageSync(appContext)
                ?: try {
                    userPrefs.appLanguage.firstOrNull()
                } catch (_: Exception) {
                    null
                }
                ?: Locale.getDefault().language
            val language = normalizeBackendLanguage(rawLang)

            val rawCountry = explicitCountryCode?.takeIf { it.isNotBlank() }
                ?: NotificationRemoteManager.resolveDeviceCountryCode(appContext)
            val countryCode = normalizeCountryCode(rawCountry)

            val email = explicitEmail?.trim()?.takeIf { it.isNotEmpty() }
                ?: try {
                    val user = Clerk.userFlow.value ?: Clerk.user
                    user?.primaryEmailAddress?.emailAddress
                        ?: user?.emailAddresses?.firstOrNull()?.emailAddress
                } catch (_: Exception) {
                    null
                }?.trim()?.takeIf { it.isNotEmpty() }
                ?: try {
                    userPrefs.authUserEmail.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                } catch (_: Exception) {
                    null
                }

            val appVersion = BuildConfig.VERSION_NAME
            val signature = buildSyncSignature(
                userId = userId,
                token = token,
                tier = tier,
                language = language,
                countryCode = countryCode,
                appVersion = appVersion,
                email = email.orEmpty()
            )

            // Skip network call only if we ALREADY registered this exact signature in this process
            // and the caller didn't pass force=true.
            if (!force && hasRegisteredInCurrentProcess) {
                val cachedSignature = synchronized(prefsLock) {
                    appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .getString(KEY_LAST_SYNCED_SIGNATURE, null)
                }
                if (cachedSignature == signature) {
                    return@withContext true
                }
            }

            _diagnosticsFlow.value = _diagnosticsFlow.value.copy(
                state = "SYNCING",
                firebaseInitialized = true,
                hasToken = true,
                tokenPreview = token.take(10) + "…"
            )

            val payload = RegisterFcmTokenRequest(
                fcm_token = token,
                email = email,
                tier = tier,
                language = language,
                country_code = countryCode,
                app_version = appVersion
            )

            var result = ApiClient.registerFcmToken(authHeader, payload)
            if (result is ApiSyncResult.HttpError && result.code == 401) {
                val refreshed = ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = true)
                if (!refreshed.isNullOrBlank()) {
                    result = ApiClient.registerFcmToken(refreshed, payload)
                }
            }

            if (result is ApiSyncResult.Success && result.data.ok) {
                hasRegisteredInCurrentProcess = true
                synchronized(prefsLock) {
                    appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_LAST_SYNCED_SIGNATURE, signature)
                        .apply()
                }
                val now = System.currentTimeMillis()
                _diagnosticsFlow.value = FcmRegistrationDiagnostics(
                    state = "REGISTERED",
                    firebaseInitialized = true,
                    hasToken = true,
                    tokenPreview = token.take(10) + "…",
                    registeredEmail = email,
                    registeredUserId = userId,
                    lastError = null,
                    lastRegisteredAtMillis = now
                )
                Log.i(TAG, "Registered FCM token with backend (tier=$tier, lang=$language, country=$countryCode)")
                true
            } else {
                val errMsg = when (result) {
                    is ApiSyncResult.HttpError -> result.message
                    is ApiSyncResult.ParseError -> result.message
                    is ApiSyncResult.NetworkError -> result.message
                    is ApiSyncResult.Success -> "Backend returned ok=false"
                }
                _diagnosticsFlow.value = _diagnosticsFlow.value.copy(
                    state = "ERROR",
                    firebaseInitialized = true,
                    hasToken = true,
                    tokenPreview = token.take(10) + "…",
                    lastError = errMsg
                )
                Log.w(TAG, "FCM token registration failed: $errMsg")
                false
            }
        }
    }

    suspend fun unregisterCurrentTokenBeforeSignOut(context: Context): Boolean = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext ?: context
            val token = getCachedTokenSync(appContext)
            clearSyncState(appContext, wipeToken = false)

            if (token.isNullOrBlank()) {
                return@withContext false
            }

            val authHeader = ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = false)
                ?: ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = true)
                ?: return@withContext false

            var result = ApiClient.unregisterFcmToken(authHeader, token)
            if (result is ApiSyncResult.HttpError && result.code == 401) {
                val refreshed = ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = true)
                if (!refreshed.isNullOrBlank()) {
                    result = ApiClient.unregisterFcmToken(refreshed, token)
                }
            }

            val ok = result is ApiSyncResult.Success && result.data.ok
            if (ok) {
                Log.d(TAG, "Unregistered FCM token before sign-out")
            } else {
                val errType = result::class.simpleName ?: "Unknown"
                Log.w(TAG, "Failed to unregister FCM token before sign-out ($errType)")
            }
            ok
        }
    }
}
