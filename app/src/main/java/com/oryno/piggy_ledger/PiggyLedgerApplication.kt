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
        
        // Restore locally saved language choice immediately
        try {
            val savedLanguage = UserPreferences.getSavedAppLanguageSync(this)
            if (!savedLanguage.isNullOrBlank()) {
                val currentLocales = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                if (!currentLocales.contains(savedLanguage)) {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(savedLanguage))
                }
                java.util.Locale.setDefault(java.util.Locale.forLanguageTag(savedLanguage))
            }
        } catch (e: Exception) {
            Log.e("PiggyLedgerApp", "Failed to restore saved app locale", e)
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
                        maskAllTextInputs = true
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
                        "app_language" to (UserPreferences.getSavedAppLanguageSync(this) ?: java.util.Locale.getDefault().language),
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
                com.revenuecat.purchases.Purchases.logLevel = com.revenuecat.purchases.LogLevel.INFO
                com.revenuecat.purchases.Purchases.configure(
                    com.revenuecat.purchases.PurchasesConfiguration.Builder(this, revenuecatKey).build()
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

        // Initialize Notification Channels & Schedule Background Reminders
        try {
            com.oryno.piggy_ledger.ui.NotificationHelper(this)
            com.oryno.piggy_ledger.service.NotificationScheduler.scheduleAll(this)
            com.oryno.piggy_ledger.service.SubscriptionNotificationScheduler.rescheduleAll(this)
        } catch (e: Exception) {
            Log.e("PiggyLedgerApp", "Failed to initialize NotificationScheduler", e)
        }
        
        // Schedule Custom Push Notifications Pull
        try {
            // Immediate startup sync
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val isPremium = com.oryno.piggy_ledger.data.NotificationRemoteManager.resolveIsPremium(this@PiggyLedgerApplication)
                    com.oryno.piggy_ledger.data.NotificationRemoteManager.fetchAndShowNotifications(this@PiggyLedgerApplication, isPremium)
                } catch (e: Exception) {
                    Log.e("PiggyLedgerApp", "Immediate notification fetch error", e)
                }
            }

            val periodicNotifSync = androidx.work.PeriodicWorkRequestBuilder<com.oryno.piggy_ledger.data.NotificationWorker>(
                4, java.util.concurrent.TimeUnit.HOURS
            ).build()
            androidx.work.WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "CustomPushNotificationsSync",
                androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                periodicNotifSync
            )
        } catch (e: Exception) {
            Log.e("PiggyLedgerApp", "Failed to schedule NotificationWorker", e)
        }

        // Schedule Remote Config & Mascot Asset Sync
        try {
            // Immediate startup sync
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val updated = com.oryno.piggy_ledger.data.PiggyRemoteConfigManager.fetchAndSyncConfig(this@PiggyLedgerApplication)
                    if (updated) {
                        com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(this@PiggyLedgerApplication)
                    }
                } catch (e: Exception) {
                    Log.e("PiggyLedgerApp", "Immediate fetch error", e)
                }
            }

            val oneTimeSync = androidx.work.OneTimeWorkRequestBuilder<com.oryno.piggy_ledger.service.PiggyRemoteConfigWorker>().build()
            androidx.work.WorkManager.getInstance(this).enqueue(oneTimeSync)

            val periodicSync = androidx.work.PeriodicWorkRequestBuilder<com.oryno.piggy_ledger.service.PiggyRemoteConfigWorker>(
                12, java.util.concurrent.TimeUnit.HOURS
            ).build()
            androidx.work.WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "PiggyRemoteConfigSync",
                androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                periodicSync
            )
        } catch (e: Exception) {
            Log.e("PiggyLedgerApp", "Failed to schedule PiggyRemoteConfigWorker", e)
        }

        try {
            com.oryno.piggy_ledger.service.SyncManager.initializeDiagnostics(this)
        } catch (e: Exception) {
            Log.e("PiggyLedgerApp", "Failed to initialize SyncManager diagnostics", e)
        }

        // FIX(sync): periodic cloud sync (6h, CONNECTED, UPDATE) so data converges
        // even without edits; one-time triggers cover immediacy. Best-effort.
        try {
            com.oryno.piggy_ledger.service.SyncWorker.schedulePeriodic(this)
        } catch (e: Exception) {
            Log.e("PiggyLedgerApp", "Failed to schedule SyncWorker", e)
        }

        // FIX(sync): if previous sync attempts were capped, trigger full resync now
        // (flag is cleared inside SyncManager/SyncWorker only once sync actually succeeds).
        try {
            if (com.oryno.piggy_ledger.service.SyncWorker.needsFullResync(this)) {
                Log.i("PiggyLedgerApp", "Full resync flagged, triggering instant sync")
                com.oryno.piggy_ledger.service.SyncWorker.triggerInstantOnConnectivity(this)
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
                    }
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    val isValidated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    if (hasInternet && isValidated && !lastValidated) {
                        lastValidated = true
                        Log.i("PiggyLedgerApp", "Network validated, triggering instant sync")
                        com.oryno.piggy_ledger.service.SyncWorker.triggerInstantOnConnectivity(this@PiggyLedgerApplication)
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