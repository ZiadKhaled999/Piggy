package com.oryno.piggy_ledger

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.service.SyncWorker
import com.posthog.android.PostHogAndroid
import com.posthog.android.PostHogAndroidConfig
import com.clerk.api.Clerk
import com.clerk.api.ClerkConfigurationOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PiggyLedgerApplication : Application() {

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreate() {
        super.onCreate()
        
        // Restore locally saved language choice immediately (cached for SDK metadata below)
        val savedLanguage: String? = try {
            val lang = UserPreferences.getSavedAppLanguageSync(this)
            if (!lang.isNullOrBlank()) {
                val currentLocales = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                if (!currentLocales.contains(lang)) {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
                }
                java.util.Locale.setDefault(java.util.Locale.forLanguageTag(lang))
            }
            lang
        } catch (e: Exception) {
            Log.e("PiggyLedgerApp", "Failed to restore saved app locale", e)
            null
        }
        
        // FIX(first-install-crash): the repo ships no google-services.json (CI injects
        // it); only touch Crashlytics when Firebase actually initialized, otherwise
        // the release build can throw here before anything else runs.
        try {
            if (com.google.firebase.FirebaseApp.getApps(this).isNotEmpty()) {
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(true)
            }
        } catch (e: Exception) {
            Log.e("PiggyLedgerApp", "Failed to initialize Crashlytics", e)
        }

        // FIX: placeholder keys from .env.example ("..._placeholder") are not blank,
        // so the old isNotBlank() check configured SDKs with invalid keys on Play
        // builds. Treat placeholders as missing.
        try {
            val posthogKey = BuildConfig.POSTHOG_API_KEY
            if (posthogKey.isNotBlank() && !posthogKey.contains("placeholder", ignoreCase = true)) {
                val config = PostHogAndroidConfig(
                    apiKey = posthogKey,
                    host = "https://us.i.posthog.com"
                ).apply {
                    captureApplicationLifecycleEvents = true
                    captureDeepLinks = true
                    captureScreenViews = true
                    captureElementInteractions = true
                    captureRageClicks = true
                    captureDeadClicks = true
                    capturePushNotificationSubscriptions = true
                    capturePushNotificationOpened = true
                    personProfiles = com.posthog.PersonProfiles.ALWAYS
                    preloadFeatureFlags = true
                    sendFeatureFlagEvent = true
                    releaseIdentifier = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

                    sessionReplay = true
                    sessionReplayConfig.apply {
                        screenshot = true
                        maskAllTextInputs = false
                        maskAllImages = false
                        captureTouches = true
                        screenshotCompressionQuality = 75
                        screenshotScale = 0.75f
                    }

                    errorTrackingConfig.apply {
                        autoCapture = true
                        captureNativeCrashes = true
                        inAppIncludes.add("com.oryno.piggy_ledger")
                    }
                }
                PostHogAndroid.setup(this, config)
                com.oryno.piggy_ledger.analytics.PiggyAnalytics.markSdkConfigured(true)
                com.oryno.piggy_ledger.analytics.PiggyAnalytics.registerSuperProperties(
                    mapOf(
                        "app_version" to BuildConfig.VERSION_NAME,
                        "version_code" to BuildConfig.VERSION_CODE,
                        "build_type" to if (BuildConfig.DEBUG) "debug" else "release",
                        "app_language" to (savedLanguage ?: java.util.Locale.getDefault().language),
                        "locale" to java.util.Locale.getDefault().toString()
                    )
                )
            } else {
                com.oryno.piggy_ledger.analytics.PiggyAnalytics.markSdkConfigured(false)
                Log.w("PiggyLedgerApp", "PostHog disabled: no real API key")
            }
        } catch (e: Exception) {
            com.oryno.piggy_ledger.analytics.PiggyAnalytics.markSdkConfigured(false)
            Log.e("PiggyLedgerApp", "Failed to initialize PostHog", e)
        }

        try {
            val revenuecatKey = BuildConfig.REVENUECAT_API_KEY
            if (revenuecatKey.isNotBlank() && !revenuecatKey.contains("placeholder", ignoreCase = true)) {
                com.revenuecat.purchases.Purchases.logLevel =
                    if (BuildConfig.DEBUG) com.revenuecat.purchases.LogLevel.DEBUG else com.revenuecat.purchases.LogLevel.INFO
                com.revenuecat.purchases.Purchases.configure(
                    com.revenuecat.purchases.PurchasesConfiguration.Builder(this, revenuecatKey)
                        .entitlementVerificationMode(com.revenuecat.purchases.EntitlementVerificationMode.INFORMATIONAL)
                        .build()
                )
            } else {
                Log.w("PiggyLedgerApp", "RevenueCat disabled: no real API key")
            }
        } catch (e: Exception) {
            Log.w("PiggyLedgerApp", "RevenueCat Purchases initialization skipped/failed: ${e.message}")
        }

        val clerkKey = BuildConfig.CLERK_PUBLISHABLE_KEY
        // FIX: debug mode was hardcoded ON in production; only enable for debug builds.
        if (clerkKey.isNotBlank() && !clerkKey.contains("placeholder", ignoreCase = true)) {
            try {
                Clerk.initialize(
                    this,
                    clerkKey,
                    options = ClerkConfigurationOptions(enableDebugMode = BuildConfig.DEBUG),
                )
            } catch (e: Exception) {
                Log.e("PiggyLedgerApp", "Failed to initialize Clerk", e)
            }
        } else {
            Log.w("PiggyLedgerApp", "Clerk Publishable Key is missing.")
        }

        com.oryno.piggy_ledger.service.FcmTokenManager.startSessionObserver(this)
        com.oryno.piggy_ledger.service.InstallReferrerManager.start(this)

        // Defer non-UI startup work off the main thread so cold launch renders the first frame faster.
        val appContext = this
        CoroutineScope(Dispatchers.IO).launch {
            // Non-blocking release APK signature check (no-op in debug or when PLAY_SIGNING_CERT_SHA256 is unset)
            try {
                val expectedDigests = com.oryno.piggy_ledger.security.AppIntegrityChecker.parseConfiguredCertDigests(
                    BuildConfig.PLAY_SIGNING_CERT_SHA256
                )
                val report = com.oryno.piggy_ledger.security.AppIntegrityChecker.checkInstalledPackage(
                    context = appContext,
                    expectedCertDigests = expectedDigests,
                    requirePlayStoreInstaller = false
                )
                if (!BuildConfig.DEBUG && report.hasTamperSignal) {
                    com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent(
                        "app_integrity_tamper_detected",
                        mapOf(
                            "issues" to report.issues.joinToString(",") { it.name },
                            "installer" to (report.installerPackage ?: "unknown")
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w("PiggyLedgerApp", "App integrity check skipped: ${e.message}")
            }

            // Initialize Notification Channels & Schedule Background Reminders
            try {
                com.oryno.piggy_ledger.ui.NotificationHelper(appContext)
                com.oryno.piggy_ledger.service.NotificationScheduler.scheduleAll(appContext)
                com.oryno.piggy_ledger.service.SubscriptionNotificationScheduler.rescheduleAll(appContext)
            } catch (e: Exception) {
                Log.e("PiggyLedgerApp", "Failed to initialize NotificationScheduler", e)
            }

            // Cancel deprecated remote polling workers cleanly for upgrading installs
            try {
                val wm = androidx.work.WorkManager.getInstance(appContext)
                wm.cancelUniqueWork("CustomPushNotificationsSync")
                wm.cancelUniqueWork("PiggyRemoteConfigSync")
            } catch (e: Exception) {
                Log.w("PiggyLedgerApp", "Failed canceling legacy polling workers", e)
            }

            try {
                com.oryno.piggy_ledger.service.SyncManager.initializeDiagnostics(appContext)
            } catch (e: Exception) {
                Log.e("PiggyLedgerApp", "Failed to initialize SyncManager diagnostics", e)
            }

            // FIX(sync): periodic cloud sync (6h, CONNECTED, UPDATE) so data converges
            // even without edits; one-time triggers cover immediacy. Best-effort.
            try {
                com.oryno.piggy_ledger.service.SyncWorker.schedulePeriodic(appContext)
            } catch (e: Exception) {
                Log.e("PiggyLedgerApp", "Failed to schedule SyncWorker", e)
            }

            // FIX(sync): if previous sync attempts were capped, trigger full resync now
            // (flag is cleared inside SyncManager/SyncWorker only once sync actually succeeds).
            try {
                if (com.oryno.piggy_ledger.service.SyncWorker.needsFullResync(appContext)) {
                    Log.i("PiggyLedgerApp", "Full resync flagged, triggering instant sync")
                    com.oryno.piggy_ledger.service.SyncWorker.triggerInstantOnConnectivity(appContext)
                }
            } catch (e: Exception) {
                Log.e("PiggyLedgerApp", "Failed to check or trigger full resync", e)
            }

            // FIX(sync): register network callback to trigger instant sync as soon as
            // connectivity returns or becomes validated, avoiding WorkManager scheduling delays.
            try {
                registerNetworkCallback()
            } catch (e: Exception) {
                Log.e("PiggyLedgerApp", "Failed to register network callback", e)
            }
        }
    }

    private fun registerNetworkCallback() {
        try {
            val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val networkRequest = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                .build()

            networkCallback = object : ConnectivityManager.NetworkCallback() {
                @Volatile
                private var lastValidated: Boolean = false

                override fun onAvailable(network: Network) {
                    val caps = connectivityManager.getNetworkCapabilities(network)
                    val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != false
                    val isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
                    lastValidated = isValidated
                    if (hasInternet) {
                        Log.i("PiggyLedgerApp", "Network available (validated=$isValidated), triggering instant sync")
                        com.oryno.piggy_ledger.service.SyncWorker.triggerInstantOnConnectivity(this@PiggyLedgerApplication)
                        CoroutineScope(Dispatchers.IO).launch {
                            com.oryno.piggy_ledger.service.FcmTokenManager.syncTokenWithBackendIfSignedIn(this@PiggyLedgerApplication)
                        }
                    }
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    val isValidated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    if (hasInternet && isValidated && !lastValidated) {
                        lastValidated = true
                        Log.i("PiggyLedgerApp", "Network validated, triggering instant sync")
                        com.oryno.piggy_ledger.service.SyncWorker.triggerInstantOnConnectivity(this@PiggyLedgerApplication)
                        CoroutineScope(Dispatchers.IO).launch {
                            com.oryno.piggy_ledger.service.FcmTokenManager.syncTokenWithBackendIfSignedIn(this@PiggyLedgerApplication)
                        }
                    } else if (!hasInternet) {
                        lastValidated = false
                    }
                }

                override fun onLost(network: Network) {
                    if (connectivityManager.activeNetwork == null) {
                        lastValidated = false
                    }
                    Log.i("PiggyLedgerApp", "Network lost")
                }
            }

            connectivityManager.registerNetworkCallback(networkRequest, networkCallback!!)
        } catch (e: Exception) {
            Log.e("PiggyLedgerApp", "Failed to register network callback", e)
        }
    }
}