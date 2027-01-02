package com.oryno.piggy_ledger

import android.os.Bundle
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.room.Room
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.PiggyLedgerRepository
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.ui.PiggyLedgerApp
import com.oryno.piggy_ledger.ui.ViewModelFactory
import com.oryno.piggy_ledger.service.SyncWorker
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.Executor
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import android.view.WindowManager
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import kotlinx.coroutines.flow.combine

import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.ui.draw.scale
import com.oryno.piggy_ledger.ui.theme.NavyDark

import com.oryno.piggy_ledger.ui.BiometricLockScreen
import com.oryno.piggy_ledger.ui.Screen

import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.install.InstallStateUpdatedListener
import androidx.compose.material3.Snackbar
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding

class MainActivity : AppCompatActivity() {

  private var isAuthenticatedByBiometric by mutableStateOf(false)
  private var isBiometricCheckComplete by mutableStateOf(false)
  private var biometricStatusMessage by mutableStateOf<String?>(null)
  private var showBiometricRecovery by mutableStateOf(false)
  private var canOpenSecuritySettings by mutableStateOf(false)
  private var initialDestination by mutableStateOf<Screen?>(null)
  private var activeShortcutAction by mutableStateOf<String?>(null)
  private var activeOpenNotificationId by mutableStateOf<String?>(null)
  private var activeDeepLink by mutableStateOf<String?>(null)
  private val userPreferences: UserPreferences by lazy { UserPreferences(applicationContext) }

  private val notificationPermissionLauncher = registerForActivityResult(
      ActivityResultContracts.RequestPermission()
  ) { isGranted ->
      PiggyAnalytics.trackEvent(
          "notification_permission_result",
          mapOf("granted" to isGranted, "source" to "main_activity")
      )
      if (isGranted) {
          try {
              com.oryno.piggy_ledger.service.NotificationScheduler.scheduleAll(this)
              com.oryno.piggy_ledger.service.SubscriptionNotificationScheduler.rescheduleAll(this)
          } catch (e: Exception) {
              android.util.Log.e("MainActivity", "NotificationScheduler failed after permission grant", e)
          }
      }
  }

  private var isUpdateReady by mutableStateOf(false)
  private val appUpdateManager by lazy { AppUpdateManagerFactory.create(this) }
  private val UPDATE_REQUEST_CODE = 9001
  private val installStateUpdatedListener = InstallStateUpdatedListener { state ->
      if (state.installStatus() == InstallStatus.DOWNLOADED) {
          isUpdateReady = true
          PiggyAnalytics.trackEvent("app_update_downloaded")
      }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    val splashScreen = installSplashScreen()
    super.onCreate(savedInstanceState)
    
    // Ensure locally saved language is applied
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
        android.util.Log.e("MainActivity", "Failed to apply saved language", e)
    }

    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
    enableEdgeToEdge()

    // Keep native splash screen until initial destination & ViewModelFactory are loaded
    splashScreen.setKeepOnScreenCondition {
        initialDestination == null
    }

    // Request Notification permission for Android 13+ (API 33+) if not granted
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Failed to launch notification permission request", e)
        }
    }

    // Refresh home-screen widgets asynchronously so they never block cold launch.
    // (best-effort: a widget/DB hiccup must never crash the launch).
    val appCtx = applicationContext
    lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
        try {
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(appCtx)
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Summary widget update failed", e)
        }
        try {
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(appCtx)
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Goals widget update failed", e)
        }
        try {
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(appCtx)
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Heatmap widget update failed", e)
        }
        try {
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(appCtx)
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Financial rings widget update failed", e)
        }
    }

    var viewModelFactory by mutableStateOf<ViewModelFactory?>(null)

    lifecycleScope.launch {
        val (loadedFactory, loadedDest) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val database = PiggyLedgerDatabase.getInstance(appCtx)
            val repository = PiggyLedgerRepository(database.piggyLedgerDao(), appCtx)
            val builtFactory = ViewModelFactory(repository, userPreferences, appCtx, database)
            // FIX(first-install-crash): getInitialDestination() is already non-throwing,
            // but the splash gate depends on this assignment — guarantee it resolves.
            val dest = try {
                userPreferences.getInitialDestination()
            } catch (e: Exception) {
                android.util.Log.e("MainActivity", "getInitialDestination failed, using LanguageSelection", e)
                com.oryno.piggy_ledger.ui.Screen.LanguageSelection
            }
            builtFactory to dest
        }
        viewModelFactory = loadedFactory
        initialDestination = loadedDest
    }

    observeSecuritySettings()
    observeAuthentication()

    activeOpenNotificationId = intent?.getStringExtra("open_notification_id")
    activeDeepLink = intent?.getStringExtra("deep_link")?.takeIf { it.isNotBlank() }
    activeShortcutAction = intent?.getStringExtra("shortcut_action")
    if (!activeOpenNotificationId.isNullOrBlank()) {
        PiggyAnalytics.trackEvent("notification_launch_opened", mapOf("source" to "cold_start"))
    }
    if (!activeShortcutAction.isNullOrBlank()) {
        PiggyAnalytics.trackEvent("app_shortcut_launched", mapOf("shortcut_action" to (activeShortcutAction ?: ""), "source" to "cold_start"))
    }
    trackNotificationAttributionFromIntent(intent, source = "cold_start")

    // Play in-app updates: best-effort, deferred past the first frame.
    // Play Core throws on devices without Play (emulators, sideloads, some OEM ROMs).
    window.decorView.post {
        try {
            appUpdateManager.registerListener(installStateUpdatedListener)
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "AppUpdate listener registration failed", e)
        }
        try {
            checkForAppUpdate()
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "AppUpdate check failed", e)
        }
    }

    setContent {
      PiggyLedgerTheme {
        val dest = initialDestination
        val factory = viewModelFactory
        if (dest != null && factory != null) {
            val isPreAuth = dest != Screen.MainContainer
            val isLocked = !isPreAuth && !isAuthenticatedByBiometric

            if (!isBiometricCheckComplete && !isPreAuth) {
                Box(modifier = Modifier.fillMaxSize().background(Color(0xFFFFF9F5)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PinkPrimary)
                }
            } else if (!isLocked) {
                PiggyLedgerApp(
                    factory = factory,
                    initialDestination = dest,
                    openNotificationId = activeOpenNotificationId,
                    onConsumeOpenNotificationId = {
                        activeOpenNotificationId = null
                        intent?.removeExtra("open_notification_id")
                    },
                    openDeepLink = activeDeepLink,
                    onConsumeOpenDeepLink = {
                        activeDeepLink = null
                        intent?.removeExtra("deep_link")
                    },
                    shortcutAction = activeShortcutAction,
                    onConsumeShortcut = { activeShortcutAction = null }
                )
            } else {
                BiometricLockScreen(
                    onUnlockClick = { checkBiometricLock(userPreferences) },
                    statusMessage = biometricStatusMessage,
                    showEnrollRecovery = canOpenSecuritySettings,
                    onOpenSecuritySettings = {
                        try {
                            startActivity(Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS))
                        } catch (e: Exception) {
                            android.util.Log.e("MainActivity", "Failed to open security settings", e)
                        }
                    },
                    onDisableAppLock = if (showBiometricRecovery) {
                        {
                            lifecycleScope.launch {
                                userPreferences.saveBiometricLockEnabled(false)
                                biometricStatusMessage = null
                                showBiometricRecovery = false
                                canOpenSecuritySettings = false
                                isAuthenticatedByBiometric = true
                                isBiometricCheckComplete = true
                            }
                        }
                    } else null
                )
            }
        }
        
        if (isUpdateReady) {
            Box(modifier = Modifier.fillMaxSize()) {
                Snackbar(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                        .navigationBarsPadding(),
                    action = {
                        TextButton(onClick = {
                            PiggyAnalytics.trackEvent("app_update_restart_clicked")
                            try {
                                appUpdateManager.completeUpdate()
                            } catch (e: Exception) {
                                android.util.Log.e("MainActivity", "completeUpdate failed", e)
                            }
                        }) {
                            Text(stringResource(R.string.restart), color = PinkPrimary)
                        }
                    }
                ) {
                    Text(stringResource(R.string.update_downloaded))
                }
            }
        }
      }
    }
  }

  private fun applyBiometricUnavailableState(statusCode: Int) {
      val notEnrolled = shouldOfferDisableLockRecovery(statusCode)
      canOpenSecuritySettings = notEnrolled
      showBiometricRecovery = notEnrolled
      biometricStatusMessage = getString(
          if (notEnrolled) R.string.biometric_not_enrolled_error
          else R.string.biometric_unavailable_error
      )
      isAuthenticatedByBiometric = false
      isBiometricCheckComplete = true
      isPromptShowing = false
  }

  private fun clearBiometricRecoveryState() {
      biometricStatusMessage = null
      showBiometricRecovery = false
      canOpenSecuritySettings = false
  }

  private fun launchBiometricPrompt(userPreferences: UserPreferences) {
      isPromptShowing = true
      clearBiometricRecoveryState()
      PiggyAnalytics.trackBiometricEvent("prompt_shown")
      com.oryno.piggy_ledger.ui.BiometricHelper.authenticateToUnhide(
          context = this@MainActivity,
          onSuccess = {
              PiggyAnalytics.trackBiometricEvent("unlock_success")
              clearBiometricRecoveryState()
              isAuthenticatedByBiometric = true
              isBiometricCheckComplete = true
              lifecycleScope.launch {
                  try {
                      userPreferences.saveLastExitTime(System.currentTimeMillis())
                      kotlinx.coroutines.delay(500)
                  } catch (_: Exception) {}
                  isPromptShowing = false
              }
          },
          onError = { err ->
              PiggyAnalytics.trackBiometricEvent("unlock_failed")
              isAuthenticatedByBiometric = false
              isBiometricCheckComplete = true
              biometricStatusMessage = err.takeIf { it.isNotBlank() }
              isPromptShowing = false
          },
          onNotEnrolled = {
              applyBiometricUnavailableState(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED)
          }
      )
  }

  private fun checkBiometricLock(userPreferences: UserPreferences) {
      if (isPromptShowing || isLockCheckInProgress) return
      isLockCheckInProgress = true
      lifecycleScope.launch {
          try {
              val isAuth = userPreferences.isAuthenticated.first()
              val isEnabled = userPreferences.isBiometricLockEnabled.first()
              if (!isAuth || !isEnabled) {
                  clearBiometricRecoveryState()
                  isAuthenticatedByBiometric = true
                  isBiometricCheckComplete = true
                  return@launch
              }

              val biometricManager = BiometricManager.from(this@MainActivity)
              val canAuthenticate = biometricManager.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
              if (canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS) {
                  launchBiometricPrompt(userPreferences)
              } else {
                  PiggyAnalytics.trackBiometricEvent("hardware_unavailable", mapOf("status_code" to canAuthenticate))
                  applyBiometricUnavailableState(canAuthenticate)
              }
          } catch (e: Exception) {
              android.util.Log.e("MainActivity", "checkBiometricLock failed", e)
              showBiometricRecovery = false
              canOpenSecuritySettings = false
              biometricStatusMessage = getString(R.string.biometric_unavailable_error)
              isAuthenticatedByBiometric = false
              isBiometricCheckComplete = true
              isPromptShowing = false
          } finally {
              isLockCheckInProgress = false
          }
      }
  }

  private fun observeSecuritySettings() {
      lifecycleScope.launch {
          userPreferences.isScreenshotProtectionEnabled.collectLatest { isEnabled ->
              if (isEnabled) {
                  window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
              } else {
                  window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
              }
          }
      }
  }

  private fun observeAuthentication() {
      lifecycleScope.launch {
          var wasAuthenticated = false
          val identityFlow = combine(
              userPreferences.isAuthenticated,
              userPreferences.authUserEmail,
              userPreferences.authUserId,
              userPreferences.authUserName
          ) { authenticated, email, userId, name ->
              AuthIdentitySnapshot(authenticated, email, userId, name)
          }
          val personalizationFlow = combine(
              userPreferences.personalizedIntent,
              userPreferences.personalizedIntensity,
              userPreferences.savingMode
          ) { intent, intensity, mode -> Triple(intent, intensity, mode) }
          val subscriptionAndLocaleFlow = combine(
              userPreferences.isPremium,
              userPreferences.appCurrency,
              userPreferences.appLanguage
          ) { isPremium, currency, language -> Triple(isPremium, currency, language) }
          val securityFlow = combine(
              userPreferences.isBiometricLockEnabled,
              userPreferences.isScreenshotProtectionEnabled,
              userPreferences.isPrivacyModeEnabled,
              userPreferences.selectedAppIcon
          ) { biometric, screenshot, privacy, appIcon ->
              SecuritySnapshot(biometric, screenshot, privacy, appIcon)
          }

          combine(identityFlow, personalizationFlow, subscriptionAndLocaleFlow, securityFlow) { idSnap, pers, subLocale, sec ->
              AnalyticsUserState(
                  authenticated = idSnap.authenticated,
                  email = idSnap.email,
                  userId = idSnap.userId,
                  name = idSnap.name,
                  intent = pers.first,
                  intensity = pers.second,
                  savingMode = pers.third,
                  isPremium = subLocale.first,
                  currency = subLocale.second,
                  language = subLocale.third,
                  biometricEnabled = sec.biometric,
                  screenshotProtected = sec.screenshot,
                  privacyModeEnabled = sec.privacy,
                  selectedAppIcon = sec.appIcon
              )
          }.collectLatest { data ->
              try {
                  val resolvedLang = data.language?.takeIf { it.isNotBlank() } ?: java.util.Locale.getDefault().language
                  val superProps = mapOf<String, Any>(
                      "is_authenticated" to data.authenticated,
                      "is_pro" to data.isPremium,
                      "plan_type" to if (data.isPremium) "pro" else "free",
                      "app_currency" to data.currency,
                      "app_language" to resolvedLang,
                      "locale" to java.util.Locale.getDefault().toString(),
                      "biometric_lock_enabled" to data.biometricEnabled,
                      "screenshot_protection_enabled" to data.screenshotProtected,
                      "privacy_mode_enabled" to data.privacyModeEnabled,
                      "selected_app_icon" to data.selectedAppIcon,
                      "personalized_intent" to data.intent,
                      "personalized_intensity" to data.intensity,
                      "saving_mode" to data.savingMode,
                      "app_version" to BuildConfig.VERSION_NAME
                  )
                  PiggyAnalytics.registerSuperProperties(superProps)

                  val distinctId = data.email.ifBlank { data.userId }
                  if (data.authenticated && distinctId.isNotBlank()) {
                      wasAuthenticated = true
                      val personProps = mutableMapOf<String, Any>(
                          "is_pro" to data.isPremium,
                          "plan_type" to if (data.isPremium) "pro" else "free",
                          "app_currency" to data.currency,
                          "app_language" to resolvedLang,
                          "personalized_intent" to data.intent,
                          "personalized_intensity" to data.intensity,
                          "saving_mode" to data.savingMode,
                          "biometric_lock_enabled" to data.biometricEnabled,
                          "screenshot_protection_enabled" to data.screenshotProtected,
                          "privacy_mode_enabled" to data.privacyModeEnabled,
                          "selected_app_icon" to data.selectedAppIcon,
                          "app_version" to BuildConfig.VERSION_NAME,
                          "locale" to java.util.Locale.getDefault().toString()
                      )
                      if (data.name.isNotBlank()) personProps["name"] = data.name
                      if (data.userId.isNotBlank()) personProps["clerk_user_id"] = data.userId
                      PiggyAnalytics.identifyUser(
                          distinctId = distinctId,
                          personProperties = personProps
                      )
                      lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                          com.oryno.piggy_ledger.service.FcmTokenManager.syncTokenWithBackendIfSignedIn(
                              context = this@MainActivity,
                              explicitTier = data.isPremium,
                              explicitLanguage = resolvedLang,
                              explicitEmail = data.email
                          )
                      }
                  } else if (wasAuthenticated && !data.authenticated) {
                      wasAuthenticated = false
                      PiggyAnalytics.resetSession()
                  }
              } catch (e: Exception) {
                  android.util.Log.e("PostHog", "Failed to identify/reset", e)
              }
          }
      }
  }

  private data class AuthIdentitySnapshot(
      val authenticated: Boolean,
      val email: String,
      val userId: String,
      val name: String
  )

  private data class SecuritySnapshot(
      val biometric: Boolean,
      val screenshot: Boolean,
      val privacy: Boolean,
      val appIcon: String
  )

  private data class AnalyticsUserState(
      val authenticated: Boolean,
      val email: String,
      val userId: String,
      val name: String,
      val intent: Int,
      val intensity: Int,
      val savingMode: String,
      val isPremium: Boolean,
      val currency: String,
      val language: String?,
      val biometricEnabled: Boolean,
      val screenshotProtected: Boolean,
      val privacyModeEnabled: Boolean,
      val selectedAppIcon: String
  )

  override fun onStart() {
      super.onStart()
      checkLockStatus()
  }

override fun onResume() {
        super.onResume()
        // Track app open for 7-day notification inactivity cutoff & same-day suppression
        try {
            com.oryno.piggy_ledger.service.NotificationEngagementPolicy.recordAppOpen(applicationContext)
        } catch (_: Exception) { }
        // Emit notification_permission_changed only when global or channel state differs from last snapshot
        try {
            com.oryno.piggy_ledger.analytics.NotificationAnalytics.checkAndEmitPermissionChanges(applicationContext)
        } catch (_: Exception) { }
        // Reset auth if we've been gone too long
        checkLockStatus()
        
        // Check if update is downloaded while app was in background
        try {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { appUpdateInfo ->
                if (appUpdateInfo.installStatus() == InstallStatus.DOWNLOADED) {
                    isUpdateReady = true
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "AppUpdate resume check failed", e)
        }
        
        // FIX(sync): trigger sync when app resumes and user is authenticated.
        // This catches cases where network callback didn't fire or WorkManager
        // periodic was delayed/failed. Uses APPEND_OR_REPLACE so it chains
        // after any in-flight sync.
        // Also check if a full resync was flagged due to retry exhaustion.
        lifecycleScope.launch {
            try {
                val isAuth = userPreferences.isAuthenticated.first()
                val needsFullResync = com.oryno.piggy_ledger.service.SyncWorker.needsFullResync(this@MainActivity)
                if (isAuth || needsFullResync) {
                    com.oryno.piggy_ledger.service.SyncWorker.triggerInstantOnConnectivity(this@MainActivity)
                }
                if (isAuth) {
                    com.oryno.piggy_ledger.service.FcmTokenManager.syncTokenWithBackendIfSignedIn(this@MainActivity)
                }
            } catch (e: Exception) {
                android.util.Log.e("MainActivity", "Foreground sync trigger failed", e)
            }
        }
    }

  override fun onStop() {
      super.onStop()
      if (isAuthenticatedByBiometric && isBiometricCheckComplete) {
          lifecycleScope.launch {
              userPreferences.saveLastExitTime(System.currentTimeMillis())
          }
      }
  }

  override fun onDestroy() {
      super.onDestroy()
      try {
          appUpdateManager.unregisterListener(installStateUpdatedListener)
      } catch (e: Exception) {
          android.util.Log.e("MainActivity", "AppUpdate unregister failed", e)
      }
  }

  private fun checkForAppUpdate() {
      try {
          appUpdateManager.appUpdateInfo.addOnSuccessListener { appUpdateInfo ->
          if (appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
              && appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
          ) {
              PiggyAnalytics.trackEvent("app_update_available")
              try {
                  appUpdateManager.startUpdateFlowForResult(
                      appUpdateInfo,
                      AppUpdateType.FLEXIBLE,
                      this,
                      UPDATE_REQUEST_CODE
                  )
              } catch (e: Exception) {
                  e.printStackTrace()
              }
          }
      }.addOnFailureListener { e ->
          android.util.Log.e("MainActivity", "AppUpdate info failed", e)
      }
      } catch (e: Exception) {
          android.util.Log.e("MainActivity", "AppUpdate check failed", e)
      }
  }

  private var isPromptShowing = false
  private var isLockCheckInProgress = false

  private fun checkLockStatus() {
      if (isPromptShowing || isLockCheckInProgress) return
      isLockCheckInProgress = true
      lifecycleScope.launch {
          try {
              val isAuth = userPreferences.isAuthenticated.first()
              val isEnabled = userPreferences.isBiometricLockEnabled.first()

              if (!isAuth || !isEnabled) {
                  clearBiometricRecoveryState()
                  isAuthenticatedByBiometric = true
                  isBiometricCheckComplete = true
                  return@launch
              }

              val biometricManager = BiometricManager.from(this@MainActivity)
              val canAuthenticate = biometricManager.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
              if (canAuthenticate != BiometricManager.BIOMETRIC_SUCCESS) {
                  PiggyAnalytics.trackBiometricEvent("hardware_unavailable", mapOf("status_code" to canAuthenticate))
                  applyBiometricUnavailableState(canAuthenticate)
                  return@launch
              }

              val lastExit = userPreferences.lastExitTime.first()
              val timeoutSeconds = userPreferences.lockTimeoutSeconds.first()

              val currentTime = System.currentTimeMillis()

              if (shouldLockApp(lastExit = lastExit, currentTime = currentTime, timeoutSeconds = timeoutSeconds)) {
                  isAuthenticatedByBiometric = false
                  isBiometricCheckComplete = true
                  launchBiometricPrompt(userPreferences)
              } else {
                  clearBiometricRecoveryState()
                  isAuthenticatedByBiometric = true
                  isBiometricCheckComplete = true
              }
          } catch (e: Exception) {
              android.util.Log.e("MainActivity", "checkLockStatus failed", e)
              showBiometricRecovery = false
              canOpenSecuritySettings = false
              biometricStatusMessage = getString(R.string.biometric_unavailable_error)
              isAuthenticatedByBiometric = false
              isBiometricCheckComplete = true
              isPromptShowing = false
          } finally {
              isLockCheckInProgress = false
          }
      }
  }

  override fun onNewIntent(intent: Intent) {
      super.onNewIntent(intent)
      setIntent(intent)
      intent.getStringExtra("open_notification_id")?.let {
          activeOpenNotificationId = it
          PiggyAnalytics.trackEvent("notification_launch_opened", mapOf("source" to "new_intent"))
      }
      intent.getStringExtra("deep_link")?.takeIf { it.isNotBlank() }?.let {
          activeDeepLink = it
      }
      intent.getStringExtra("shortcut_action")?.let {
          activeShortcutAction = it
          PiggyAnalytics.trackEvent("app_shortcut_launched", mapOf("shortcut_action" to it, "source" to "new_intent"))
      }
      trackNotificationAttributionFromIntent(intent, source = "new_intent")
  }

  private fun trackNotificationAttributionFromIntent(launchIntent: Intent?, source: String) {
      if (launchIntent == null) return
      val notifType = launchIntent.getStringExtra(com.oryno.piggy_ledger.ui.NotificationHelper.EXTRA_NOTIF_TYPE)
          ?.takeIf { it.isNotBlank() }
      if (notifType != null) {
          val phraseIndex = launchIntent.getIntExtra(com.oryno.piggy_ledger.ui.NotificationHelper.EXTRA_PHRASE_INDEX, -1)
          com.oryno.piggy_ledger.service.NotificationEngagementPolicy.recordNotificationOpened(
              notifType = notifType,
              phraseIndex = phraseIndex,
              source = source
          )
          launchIntent.removeExtra(com.oryno.piggy_ledger.ui.NotificationHelper.EXTRA_NOTIF_TYPE)
          launchIntent.removeExtra(com.oryno.piggy_ledger.ui.NotificationHelper.EXTRA_PHRASE_INDEX)
      }

      val analyticsNotifId = launchIntent.getStringExtra(
          com.oryno.piggy_ledger.analytics.NotificationAnalytics.EXTRA_NOTIF_ID
      )?.takeIf { it.isNotBlank() }
      if (analyticsNotifId != null) {
          val analyticsSource = launchIntent.getStringExtra(
              com.oryno.piggy_ledger.analytics.NotificationAnalytics.EXTRA_SOURCE
          )?.takeIf { it.isNotBlank() } ?: com.oryno.piggy_ledger.analytics.NotificationAnalytics.SOURCE_LOCAL
          val analyticsType = launchIntent.getStringExtra(
              com.oryno.piggy_ledger.analytics.NotificationAnalytics.EXTRA_NOTIF_TYPE
          )?.takeIf { it.isNotBlank() } ?: notifType ?: "unknown"
          val analyticsPhraseId = launchIntent.getStringExtra(
              com.oryno.piggy_ledger.analytics.NotificationAnalytics.EXTRA_PHRASE_ID
          )?.takeIf { it.isNotBlank() }
          val analyticsSentAt = launchIntent.getLongExtra(
              com.oryno.piggy_ledger.analytics.NotificationAnalytics.EXTRA_SENT_AT,
              0L
          )
          try {
              com.oryno.piggy_ledger.analytics.NotificationAnalytics.emitTapped(
                  context = applicationContext,
                  notifId = analyticsNotifId,
                  source = analyticsSource,
                  type = analyticsType,
                  phraseId = analyticsPhraseId,
                  sentAt = analyticsSentAt,
                  openSurface = com.oryno.piggy_ledger.analytics.NotificationAnalytics.OPEN_SURFACE_PUSH
              )
          } catch (_: Exception) { }
          launchIntent.removeExtra(com.oryno.piggy_ledger.analytics.NotificationAnalytics.EXTRA_NOTIF_ID)
          launchIntent.removeExtra(com.oryno.piggy_ledger.analytics.NotificationAnalytics.EXTRA_SOURCE)
          launchIntent.removeExtra(com.oryno.piggy_ledger.analytics.NotificationAnalytics.EXTRA_NOTIF_TYPE)
          launchIntent.removeExtra(com.oryno.piggy_ledger.analytics.NotificationAnalytics.EXTRA_PHRASE_ID)
          launchIntent.removeExtra(com.oryno.piggy_ledger.analytics.NotificationAnalytics.EXTRA_SENT_AT)
          launchIntent.removeExtra(com.oryno.piggy_ledger.analytics.NotificationAnalytics.EXTRA_CHANNEL_ID)
      }
  }

  companion object {
      internal fun shouldLockApp(lastExit: Long, currentTime: Long, timeoutSeconds: Long): Boolean {
          if (lastExit == 0L || currentTime < lastExit) return true
          val elapsedSeconds = (currentTime - lastExit) / 1000L
          return elapsedSeconds >= timeoutSeconds
      }

      internal fun shouldOfferDisableLockRecovery(statusCode: Int): Boolean =
          statusCode == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
  }
}



