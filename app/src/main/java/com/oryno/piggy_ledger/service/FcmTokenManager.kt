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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

object FcmTokenManager {
    private const val TAG = "FcmTokenManager"
    private const val PREFS_NAME = "piggy_fcm_prefs"
    private const val KEY_FCM_TOKEN = "fcm_token"
    private const val KEY_LAST_SYNCED_SIGNATURE = "last_synced_signature"

    private val syncMutex = Mutex()
    private val prefsLock = Any()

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
    }

    fun clearSyncState(context: Context, wipeToken: Boolean = false) {
        synchronized(prefsLock) {
            val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LAST_SYNCED_SIGNATURE)
            if (wipeToken) {
                editor.remove(KEY_FCM_TOKEN)
            }
            editor.apply()
        }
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
        appVersion: String
    ): String = "$userId|$token|$tier|$language|$countryCode|$appVersion"

    suspend fun fetchCurrentFcmToken(context: Context): String? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext ?: context
        val isFirebaseInitialized = try {
            FirebaseApp.getApps(appContext).isNotEmpty()
        } catch (t: Throwable) {
            Log.w(TAG, "FirebaseApp check failed: ${t.message}")
            false
        }

        if (!isFirebaseInitialized) {
            return@withContext getCachedTokenSync(appContext)
        }

        val fetchedToken: String? = try {
            suspendCancellableCoroutine { continuation ->
                try {
                    FirebaseMessaging.getInstance().token
                        .addOnSuccessListener { token ->
                            if (continuation.isActive) {
                                continuation.resume(token?.trim()?.takeIf { it.isNotEmpty() })
                            }
                        }
                        .addOnFailureListener { error ->
                            Log.w(TAG, "Failed to fetch FCM token: ${error.message}")
                            if (continuation.isActive) {
                                continuation.resume(null)
                            }
                        }
                } catch (t: Throwable) {
                    Log.w(TAG, "FirebaseMessaging.getInstance().token threw: ${t.message}")
                    if (continuation.isActive) {
                        continuation.resume(null)
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "FCM token coroutine failed: ${t.message}")
            null
        }

        if (!fetchedToken.isNullOrBlank()) {
            saveTokenLocally(appContext, fetchedToken)
            fetchedToken
        } else {
            getCachedTokenSync(appContext)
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
            val userId = ClerkSyncAuthProvider.currentUserId()?.trim().orEmpty()
            if (userId.isEmpty()) {
                return@withContext false
            }

            val authHeader = ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = false)
                ?: ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = true)
                ?: return@withContext false

            val token = fetchCurrentFcmToken(appContext) ?: return@withContext false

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
                appVersion = appVersion
            )

            if (!force) {
                val cachedSignature = synchronized(prefsLock) {
                    appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .getString(KEY_LAST_SYNCED_SIGNATURE, null)
                }
                if (cachedSignature == signature) {
                    return@withContext true
                }
            }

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
                synchronized(prefsLock) {
                    appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_LAST_SYNCED_SIGNATURE, signature)
                        .apply()
                }
                Log.d(TAG, "Registered FCM token with backend (tier=$tier, lang=$language, country=$countryCode)")
                true
            } else {
                Log.w(TAG, "FCM token registration failed: $result")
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
                Log.w(TAG, "Failed to unregister FCM token before sign-out: $result")
            }
            ok
        }
    }
}
