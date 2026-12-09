
package com.oryno.piggy_ledger.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.data.BackupData
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanPayment
import com.oryno.piggy_ledger.data.PendingTransaction
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.PiggyLedgerRepository
import com.oryno.piggy_ledger.data.StreakManager
import com.oryno.piggy_ledger.data.Transaction
import com.oryno.piggy_ledger.data.UserPreferences
import com.posthog.PostHog
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.oryno.piggy_ledger.ui.paywall.PaywallReason
import com.oryno.piggy_ledger.ui.paywall.PaywallTrigger

sealed class LogoutState {
    object Idle : LogoutState()
    object Syncing : LogoutState()
    object Success : LogoutState()
    data class OfflineError(val unsyncedCount: Int) : LogoutState()
    data class Error(val message: String) : LogoutState()
}

class PiggyLedgerViewModel(
    private val repository: PiggyLedgerRepository,
    private val userPreferences: UserPreferences,
    private val context: Context
) : ViewModel() {

    private val json = Json { 
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val _streakCount = MutableStateFlow<Int>(0)
    val streakCount: StateFlow<Int> = _streakCount.asStateFlow()

    fun refreshStreak() {
        viewModelScope.launch {
            _streakCount.value = StreakManager.getStreak(context)
        }
    }

    private fun recordStreakAction() {
        StreakManager.recordAction(context)
        refreshStreak()
    }

    val syncDiagnostics: StateFlow<com.oryno.piggy_ledger.data.SyncDiagnosticsSnapshot> =
        com.oryno.piggy_ledger.service.SyncManager.diagnosticsFlow

    init {
        refreshStreak()
        refreshSyncDiagnostics()
        viewModelScope.launch {
            try {
                var hasSyncedOnStart = false
                com.clerk.api.Clerk.sessionFlow.collect { session ->
                    if (session != null && !hasSyncedOnStart) {
                        hasSyncedOnStart = true
                        triggerCloudSync()
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerVM", "Session flow collection failed", e)
            }
        }
        viewModelScope.launch {
            try {
                userPreferences.isPrivacyModeEnabled.collect { savedState ->
                    _isPrivacyModeEnabled.value = savedState
                }
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerVM", "Privacy mode collection failed", e)
            }
        }
    }

    fun refreshSyncDiagnostics() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                com.oryno.piggy_ledger.service.SyncManager.refreshPendingDiagnostics(context.applicationContext)
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerVM", "Refresh sync diagnostics failed", e)
            }
        }
    }

    fun triggerCloudSync() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                com.oryno.piggy_ledger.service.SyncManager(context).syncAll()
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerVM", "Cloud sync failed", e)
            }
        }
    }

    fun forceFullResync() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                com.oryno.piggy_ledger.service.SyncManager(context).forceFullResync()
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerVM", "Force full resync failed", e)
            }
        }
    }

    private val notificationParserPrefs = com.oryno.piggy_ledger.data.NotificationParserPrefs(context.applicationContext)

    val notificationParserEnabled: StateFlow<Boolean> = notificationParserPrefs.enabled.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), false
    )

    val watchedNotificationPackages: StateFlow<Set<String>> = notificationParserPrefs.watchedPackages.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet()
    )

    val packageAccountMap: StateFlow<Map<String, List<String>>> = notificationParserPrefs.packageAccountMap.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyMap()
    )

    fun setNotificationParserEnabled(enabled: Boolean) {
        viewModelScope.launch {
            notificationParserPrefs.setEnabled(enabled)
        }
    }

    fun toggleWatchedNotificationPackage(packageName: String, watched: Boolean) {
        viewModelScope.launch {
            if (watched) {
                notificationParserPrefs.addPackage(packageName)
            } else {
                notificationParserPrefs.removePackage(packageName)
            }
        }
    }

    fun setAccountNotificationPackage(accountId: String, packageName: String?) {
        viewModelScope.launch {
            val hasAccess = isListenerAccessGranted(context)
            notificationParserPrefs.setAccountNotificationPackage(
                accountId = accountId,
                packageName = packageName,
                autoEnableIfAccessGranted = hasAccess && !packageName.isNullOrBlank()
            )
        }
    }

    fun setAccountsForPackage(packageName: String, accountIds: List<String>) {
        viewModelScope.launch {
            notificationParserPrefs.setAccountsForPackage(packageName, accountIds)
        }
    }

    val customIdentifiers: StateFlow<Map<String, List<String>>> = userPreferences.customIdentifiersJson.map { jsonStr ->
        try {
            json.decodeFromString<Map<String, List<String>>>(jsonStr)
        } catch (e: Exception) {
            emptyMap()
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private suspend fun mergeCustomIdentifierKeywords(providerName: String, keywords: List<String>) {
        if (providerName.isBlank() || keywords.isEmpty()) return
        val currentJson = try {
            userPreferences.customIdentifiersJson.first()
        } catch (e: Exception) {
            "{}"
        }
        val currentMap = try {
            json.decodeFromString<Map<String, List<String>>>(currentJson).toMutableMap()
        } catch (e: Exception) {
            customIdentifiers.value.toMutableMap()
        }
        val existingKeywords = currentMap[providerName]?.toMutableList() ?: mutableListOf()
        keywords.forEach { kw ->
            val trimmed = kw.trim()
            if (trimmed.isNotEmpty() && !existingKeywords.contains(trimmed)) {
                existingKeywords.add(trimmed)
            }
        }
        currentMap[providerName] = existingKeywords
        userPreferences.saveCustomIdentifiersJson(json.encodeToString(currentMap))
    }

    fun setCustomIdentifierKeywords(providerName: String, keywords: List<String>) {
        if (providerName.isBlank()) return
        viewModelScope.launch {
            val currentJson = try {
                userPreferences.customIdentifiersJson.first()
            } catch (e: Exception) {
                "{}"
            }
            val currentMap = try {
                json.decodeFromString<Map<String, List<String>>>(currentJson).toMutableMap()
            } catch (e: Exception) {
                customIdentifiers.value.toMutableMap()
            }
            val cleaned = keywords.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (cleaned.isEmpty()) {
                currentMap.remove(providerName)
            } else {
                currentMap[providerName] = cleaned
            }
            userPreferences.saveCustomIdentifiersJson(json.encodeToString(currentMap))
        }
    }

    fun addCustomIdentifierKeywords(providerName: String, keywords: List<String>, onComplete: () -> Unit) {
        viewModelScope.launch {
            val currentJson = try {
                userPreferences.customIdentifiersJson.first()
            } catch (e: Exception) {
                "{}"
            }
            val currentMap = try {
                json.decodeFromString<Map<String, List<String>>>(currentJson).toMutableMap()
            } catch (e: Exception) {
                customIdentifiers.value.toMutableMap()
            }
            val existingKeywords = currentMap[providerName]?.toMutableList() ?: mutableListOf()
            keywords.forEach { kw ->
                val trimmed = kw.trim()
                if (trimmed.isNotEmpty() && !existingKeywords.contains(trimmed)) {
                    existingKeywords.add(trimmed)
                }
            }
            currentMap[providerName] = existingKeywords
            val jsonString = json.encodeToString(currentMap)
            userPreferences.saveCustomIdentifiersJson(jsonString)

            try {
                PostHog.capture(
                    event = "custom_identifier_added",
                    properties = mapOf(
                        "provider" to providerName,
                        "added_keywords" to keywords.joinToString(", "),
                        "total_keywords_for_provider" to existingKeywords.size
                    )
                )
            } catch (e: Exception) {
                android.util.Log.e("PostHog", "Failed to capture custom identifier added", e)
            }

            // Upload identifier keywords to central repository post endpoint
            uploadIdentifierKeywordsToPost(providerName, existingKeywords)

            onComplete()
        }
    }

    fun deleteCustomIdentifierKeyword(providerName: String, keyword: String, onComplete: (() -> Unit)? = null) {
        viewModelScope.launch {
            val currentJson = try {
                userPreferences.customIdentifiersJson.first()
            } catch (e: Exception) {
                "{}"
            }
            val currentMap = try {
                json.decodeFromString<Map<String, List<String>>>(currentJson).toMutableMap()
            } catch (e: Exception) {
                customIdentifiers.value.toMutableMap()
            }
            val existingKeywords = currentMap[providerName]?.toMutableList() ?: mutableListOf()
            existingKeywords.remove(keyword)
            if (existingKeywords.isEmpty()) {
                currentMap.remove(providerName)
            } else {
                currentMap[providerName] = existingKeywords
            }
            val jsonString = json.encodeToString(currentMap)
            userPreferences.saveCustomIdentifiersJson(jsonString)
            onComplete?.invoke()
        }
    }

    fun clearCustomIdentifierKeywordsForProvider(providerName: String, onComplete: (() -> Unit)? = null) {
        viewModelScope.launch {
            val currentJson = try {
                userPreferences.customIdentifiersJson.first()
            } catch (e: Exception) {
                "{}"
            }
            val currentMap = try {
                json.decodeFromString<Map<String, List<String>>>(currentJson).toMutableMap()
            } catch (e: Exception) {
                customIdentifiers.value.toMutableMap()
            }
            currentMap.remove(providerName)
            val jsonString = json.encodeToString(currentMap)
            userPreferences.saveCustomIdentifiersJson(jsonString)
            onComplete?.invoke()
        }
    }

    private fun uploadIdentifierKeywordsToPost(providerName: String, keywords: List<String>) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val url = java.net.URL("https://api.piggyledger.com/v1/community-identifiers")
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.connectTimeout = 3000
                conn.readTimeout = 3000
                val payload = """{"provider":"$providerName","keywords":${json.encodeToString(keywords)}}"""
                conn.outputStream.use { os ->
                    os.write(payload.toByteArray(Charsets.UTF_8))
                }
                conn.responseCode
                conn.disconnect()
            } catch (e: Exception) {
                // Silently handle offline/mock server exception
            }
        }
    }

    fun exportData(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val streakDates = com.oryno.piggy_ledger.data.StreakManager.getActionDates(context)
            val backup = repository.getFullBackup(streakDates)
            val jsonString = json.encodeToString(backup)
            try {
                PostHog.capture(
                    event = "data_exported",
                    properties = mapOf(
                        "total_goals" to backup.goals.size,
                        "total_loans" to backup.loans.size,
                        "total_transactions" to backup.transactions.size
                    )
                )
            } catch (e: Exception) {
                android.util.Log.e("PostHog", "Failed to capture data exported", e)
            }
            onResult(jsonString)
        }
    }

    fun exportCSVData(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val streakDates = com.oryno.piggy_ledger.data.StreakManager.getActionDates(context)
            val backup = repository.getFullDatabaseBackup(streakDates)
            val csvString = com.oryno.piggy_ledger.data.BackupHelper.generateFullCsv(
                goals = backup.goals,
                transactions = backup.transactions,
                loans = backup.loans,
                loanPayments = backup.loanPayments,
                accounts = backup.accounts,
                accountTransactions = backup.accountTransactions,
                pendingTransactions = backup.pendingTransactions,
                streakDates = backup.streakDates
            )
            try {
                PostHog.capture(
                    event = "csv_data_exported",
                    properties = mapOf(
                        "total_goals" to backup.goals.size,
                        "total_loans" to backup.loans.size,
                        "total_transactions" to backup.transactions.size,
                        "total_accounts" to backup.accounts.size,
                        "total_account_transactions" to backup.accountTransactions.size,
                        "total_pending_transactions" to backup.pendingTransactions.size
                    )
                )
            } catch (e: Exception) {
                android.util.Log.e("PostHog", "Failed to capture csv data exported", e)
            }
            onResult(csvString)
        }
    }

    fun exportExcelData(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val streakDates = com.oryno.piggy_ledger.data.StreakManager.getActionDates(context)
            val backup = repository.getFullDatabaseBackup(streakDates)
            val excelString = com.oryno.piggy_ledger.data.BackupHelper.generateBeautifulExcel(
                goals = backup.goals,
                transactions = backup.transactions,
                loans = backup.loans,
                loanPayments = backup.loanPayments,
                accounts = backup.accounts,
                accountTransactions = backup.accountTransactions,
                pendingTransactions = backup.pendingTransactions,
                streakDates = backup.streakDates
            )
            try {
                PostHog.capture(
                    event = "excel_data_exported",
                    properties = mapOf(
                        "total_goals" to backup.goals.size,
                        "total_loans" to backup.loans.size,
                        "total_transactions" to backup.transactions.size,
                        "total_accounts" to backup.accounts.size,
                        "total_account_transactions" to backup.accountTransactions.size,
                        "total_pending_transactions" to backup.pendingTransactions.size
                    )
                )
            } catch (e: Exception) {
                android.util.Log.e("PostHog", "Failed to capture excel data exported", e)
            }
            onResult(excelString)
        }
    }

    fun restoreBackup(backup: com.oryno.piggy_ledger.data.FullBackupData, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                repository.restoreFullBackup(backup)
                refreshStreak()
                com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
                try {
                    PostHog.capture(
                        event = "data_imported",
                        properties = mapOf(
                            "total_goals" to backup.goals.size,
                            "total_loans" to backup.loans.size,
                            "total_transactions" to backup.transactions.size,
                            "total_accounts" to backup.accounts.size,
                            "total_account_transactions" to backup.accountTransactions.size
                        )
                    )
                } catch (e: Exception) {
                    // Ignore analytics error
                }
                onComplete(true)
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerViewModel", "Failed to restore backup", e)
                onComplete(false)
            }
        }
    }

    val appCurrency = userPreferences.appCurrency.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), "USD"
    )

    val appLanguage = userPreferences.appLanguage.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )

    fun setAppLanguage(lang: String) {
        viewModelScope.launch {
            userPreferences.saveAppLanguage(lang)
            val currentLocales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags()
            if (!currentLocales.contains(lang)) {
                androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                    androidx.core.os.LocaleListCompat.forLanguageTags(lang)
                )
            }
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag(lang))
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    val hasOnboarded = userPreferences.hasOnboarded.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )
    
    val hasLanguageSelected = userPreferences.hasLanguageSelected.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )
    val hasHeardAboutUs = userPreferences.hasHeardAboutUs.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )

    val isAuthenticated = userPreferences.isAuthenticated.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )

    val authUserEmail = userPreferences.authUserEmail.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), ""
    )

    val authUserName = userPreferences.authUserName.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), ""
    )

    val authUserPhotoUrl = userPreferences.authUserPhotoUrl.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), ""
    )

    val authUserPhone = userPreferences.authUserPhone.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), ""
    )

    val authUserBirthDate = userPreferences.authUserBirthDate.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), ""
    )

    val isBiometricLockEnabled = userPreferences.isBiometricLockEnabled.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), false
    )

    val lockTimeoutSeconds = userPreferences.lockTimeoutSeconds.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), 0L
    )

    val selectedAppIcon = userPreferences.selectedAppIcon.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), "wow"
    )

    val isScreenshotProtectionEnabled = userPreferences.isScreenshotProtectionEnabled.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), false
    )

    val isPremium = userPreferences.isPremium.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), false
    )

    val aiMessagesCount = userPreferences.aiMessagesCount.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), 0
    )

    fun setPremiumStatus(isPremium: Boolean) {
        viewModelScope.launch {
            userPreferences.savePremiumStatus(isPremium)
            try {
                PostHog.capture(
                    event = "premium_status_changed",
                    properties = mapOf("is_premium" to isPremium)
                )
            } catch (e: Exception) {
                // Ignore analytics error
            }
        }
    }

    init {
        checkRevenueCatPremiumStatus()
    }

    fun checkRevenueCatPremiumStatus() {
        try {
            if (com.revenuecat.purchases.Purchases.isConfigured) {
                com.revenuecat.purchases.Purchases.sharedInstance.getCustomerInfo(
                    object : com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback {
                        override fun onReceived(customerInfo: com.revenuecat.purchases.CustomerInfo) {
                            val isProActive = customerInfo.entitlements["Piggy Ledger Pro"]?.isActive == true || customerInfo.entitlements.all.values.any { it.isActive }
                            viewModelScope.launch {
                                userPreferences.savePremiumStatus(isProActive)
                            }
                        }
                        override fun onError(error: com.revenuecat.purchases.PurchasesError) {
                            // Keep current cached status
                        }
                    }
                )
            }
        } catch (e: Exception) {
            // RevenueCat not initialized or billing unavailable
        }
    }

    fun setAuthUser(email: String, name: String, photoUrl: String, clerkUserId: String = "", phone: String = "", birthDate: String = "") {
        viewModelScope.launch {
            userPreferences.saveAuthentication(true, email, name, photoUrl, phone, birthDate, userId = clerkUserId)
            PostHog.identify(email, mapOf("name" to name))
            PostHog.capture(
                event = "user_sign_in",
                properties = mapOf("email" to email, "name" to name, "method" to "clerk")
            )
            com.oryno.piggy_ledger.ui.NotificationHelper(context).showAuthNotification(true)

            if (clerkUserId.isNotBlank()) {
                try {
                    if (com.revenuecat.purchases.Purchases.isConfigured) {
                        com.revenuecat.purchases.Purchases.sharedInstance.logIn(
                            clerkUserId,
                            object : com.revenuecat.purchases.interfaces.LogInCallback {
                                override fun onReceived(
                                    customerInfo: com.revenuecat.purchases.CustomerInfo,
                                    created: Boolean
                                ) {
                                    val isProActive = customerInfo.entitlements["Piggy Ledger Pro"]?.isActive == true || customerInfo.entitlements.all.values.any { it.isActive }
                                    setPremiumStatus(isProActive)
                                }
                                override fun onError(error: com.revenuecat.purchases.PurchasesError) {
                                    android.util.Log.w("PiggyLedgerVM", "RevenueCat logIn warning: ${error.message}")
                                }
                            }
                        )
                    }
                } catch (e: Exception) {
                    android.util.Log.w("PiggyLedgerVM", "RevenueCat logIn exception: ${e.message}")
                }
            }
        }
    }

    fun updateAuthProfile(
        email: String = "",
        name: String = "",
        photoUrl: String = "",
        phone: String? = null,
        birthDate: String? = null
    ) {
        viewModelScope.launch {
            userPreferences.saveAuthProfile(
                email = email,
                name = name,
                photoUrl = photoUrl,
                phone = phone,
                birthDate = birthDate
            )
            val resolvedEmail = email.ifBlank { authUserEmail.value }
            val resolvedName = name.ifBlank { authUserName.value }
            if (resolvedEmail.isNotBlank()) {
                try {
                    PostHog.identify(resolvedEmail, mapOf("name" to resolvedName))
                } catch (_: Exception) {}
            }
        }
    }

    private val _logoutState = MutableStateFlow<LogoutState>(LogoutState.Idle)
    val logoutState: StateFlow<LogoutState> = _logoutState.asStateFlow()

    fun resetLogoutState() {
        _logoutState.value = LogoutState.Idle
    }

    fun performSyncAndLogout(forceDeleteIfOffline: Boolean = false, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _logoutState.value = LogoutState.Syncing
            try {
                val initialUnsyncedCount = repository.getPendingUploadCount()
                val networkAvailable = isNetworkAvailable(context)

                if (initialUnsyncedCount > 0 && !networkAvailable && !forceDeleteIfOffline) {
                    _logoutState.value = LogoutState.OfflineError(initialUnsyncedCount)
                    return@launch
                }

                if (initialUnsyncedCount > 0 && networkAvailable) {
                    val ok = com.oryno.piggy_ledger.service.SyncManager(context).syncAll()
                    val remainingCount = repository.getPendingUploadCount()
                    
                    if ((!ok || remainingCount > 0) && !forceDeleteIfOffline) {
                        val errorMsg = context.getString(com.oryno.piggy_ledger.R.string.logout_sync_failed_items, remainingCount)
                        _logoutState.value = LogoutState.Error(errorMsg)
                        return@launch
                    }
                }

                wipeLocalData()

                try {
                    com.clerk.api.Clerk.auth.signOut()
                } catch (e: Exception) {
                    android.util.Log.e("PiggyLedgerViewModel", "Clerk sign out failed", e)
                }
                
                try {
                    if (com.revenuecat.purchases.Purchases.isConfigured) {
                        com.revenuecat.purchases.Purchases.sharedInstance.logOut(
                            object : com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback {
                                override fun onReceived(customerInfo: com.revenuecat.purchases.CustomerInfo) {
                                    setPremiumStatus(false)
                                }
                                override fun onError(error: com.revenuecat.purchases.PurchasesError) {
                                    android.util.Log.e("PiggyLedgerViewModel", "RevenueCat logOut error: ${error.message}")
                                }
                            }
                        )
                    }
                } catch (e: Exception) {
                    android.util.Log.e("PiggyLedgerViewModel", "RevenueCat logOut failed", e)
                }
                userPreferences.saveAuthentication(false, "", "", "")
                PostHog.capture("user_sign_out")
                PostHog.reset()
                com.oryno.piggy_ledger.ui.NotificationHelper(context).showAuthNotification(false)

                _logoutState.value = LogoutState.Success
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerViewModel", "Perform sync and logout failed", e)
                _logoutState.value = LogoutState.Error(e.localizedMessage ?: "Logout failed")
            }
        }
    }

    private suspend fun wipeLocalData() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        // FIX(sync): cancel queued/periodic sync workers BEFORE wiping. A stray
        // pull running after clearAllTables() while still authed would
        // repopulate the just-wiped rows from cloud.
        try {
            com.oryno.piggy_ledger.service.SyncWorker.cancelAll(context.applicationContext)
        } catch (e: Exception) {
            android.util.Log.e("PiggyLedgerViewModel", "Cancel sync workers failed", e)
        }
        try {
            PiggyLedgerDatabase.getInstance(context.applicationContext).clearAllTables()
        } catch (e: Exception) {
            android.util.Log.e("PiggyLedgerViewModel", "Clear database tables failed", e)
        }

        try {
            _pendingDismissedAlertKeys.value = emptySet()
            userPreferences.clearAll()
        } catch (e: Exception) {
            android.util.Log.e("PiggyLedgerViewModel", "Clear UserPreferences failed", e)
        }

        try {
            context.cacheDir?.deleteRecursively()
        } catch (e: Exception) {
            android.util.Log.e("PiggyLedgerViewModel", "Clear cache failed", e)
        }

        try {
            StreakManager.clear(context)
        } catch (e: Exception) {
            android.util.Log.e("PiggyLedgerViewModel", "Clear streak manager failed", e)
        }

        try {
            com.oryno.piggy_ledger.data.SyncCheckpointStore(context.applicationContext).clearAll()
            com.oryno.piggy_ledger.service.SyncWorker.clearFullResyncFlag(context.applicationContext)
            com.oryno.piggy_ledger.service.SyncManager.updateDiagnosticsOnLogout(context.applicationContext)
        } catch (e: Exception) {
            android.util.Log.e("PiggyLedgerViewModel", "Clear sync checkpoint failed", e)
        }

        try {
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
        } catch (e: Exception) {
            // Widget update fail silent
        }
    }

    private fun isNetworkAvailable(context: android.content.Context): Boolean {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun signOut() {
        performSyncAndLogout(forceDeleteIfOffline = true)
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.saveBiometricLockEnabled(enabled)
            PostHog.capture(
                event = "security_setting_changed",
                properties = mapOf("setting" to "biometric_lock", "enabled" to enabled)
            )
        }
    }

    fun setLockTimeout(seconds: Long) {
        viewModelScope.launch {
            userPreferences.saveLockTimeout(seconds)
            PostHog.capture(
                event = "security_setting_changed",
                properties = mapOf("setting" to "lock_timeout", "timeout_seconds" to seconds)
            )
        }
    }

    fun setSelectedAppIcon(iconKey: String) {
        viewModelScope.launch {
            userPreferences.saveSelectedAppIcon(iconKey)
            PostHog.capture(
                event = "app_icon_changed",
                properties = mapOf("icon" to iconKey)
            )
        }
    }

    fun setScreenshotProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.saveScreenshotProtectionEnabled(enabled)
            PostHog.capture(
                event = "security_setting_changed",
                properties = mapOf("setting" to "screenshot_protection", "enabled" to enabled)
            )
        }
    }

    val goals: StateFlow<List<Goal>> = repository.allGoals.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )
    
    val loans: StateFlow<List<Loan>> = repository.allLoans.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    val allLoanPayments: StateFlow<List<com.oryno.piggy_ledger.data.LoanPayment>> = repository.allLoanPayments.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    val allAccounts: StateFlow<List<com.oryno.piggy_ledger.data.Account>> = repository.allAccounts.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    val userAccounts: StateFlow<List<com.oryno.piggy_ledger.data.Account>> = repository.allAccounts.map { list ->
        list.filter { account ->
            !account.isSystemAccount && 
            !account.is_deleted && 
            !account.exclude_from_all &&
            !account.name.contains("Uncategorized", ignoreCase = true) &&
            !account.name.contains("Opening Balance", ignoreCase = true) &&
            !account.name.contains("Equity", ignoreCase = true) &&
            !account.name.contains("Income Balance", ignoreCase = true) &&
            !account.name.contains("Expense Balance", ignoreCase = true)
        }
    }.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    val linkableAccounts: StateFlow<List<com.oryno.piggy_ledger.data.Account>> = repository.allAccounts.map { list ->
        list.filter { account ->
            !account.isSystemAccount &&
            !account.is_deleted &&
            account.type in setOf(
                com.oryno.piggy_ledger.data.AccountType.BANK,
                com.oryno.piggy_ledger.data.AccountType.CARD,
                com.oryno.piggy_ledger.data.AccountType.CASH,
                com.oryno.piggy_ledger.data.AccountType.WALLET
            ) &&
            !account.name.contains("Uncategorized", ignoreCase = true) &&
            !account.name.contains("Opening Balance", ignoreCase = true) &&
            !account.name.contains("Equity", ignoreCase = true) &&
            !account.name.contains("Income Balance", ignoreCase = true) &&
            !account.name.contains("Expense Balance", ignoreCase = true)
        }
    }.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    val includedAccounts: StateFlow<List<com.oryno.piggy_ledger.data.Account>> = repository.includedAccounts.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    fun getDomainForBank(bankName: String): String {
        val clean = bankName.trim().lowercase()
        return when {
            clean.contains("cib") || clean.contains("commercial international bank") -> "cibeg.com"
            clean.contains("qnb") -> "qnbalahli.com"
            clean.contains("misr") || clean.contains("banque misr") -> "banquemisr.com"
            clean.contains("nbe") || clean.contains("ahly") || clean.contains("national bank") -> "nbe.com.eg"
            clean.contains("hsbc") -> "hsbc.com"
            clean.contains("alex") || clean.contains("alexandria") -> "alexbank.com"
            clean.contains("arab bank") -> "arabbank.com.eg"
            clean.contains("faisal") -> "faisalbank.com.eg"
            clean.contains("adib") || clean.contains("abu dhabi islamic") -> "adib.eg"
            clean.contains("audi") -> "bankaudi.com.eg"
            clean.contains("eg bank") || clean.contains("egyptian gulf") -> "eg-bank.com"
            clean.contains("saib") -> "saib.com.eg"
            clean.contains("barclays") -> "barclays.co.uk"
            clean.contains("citi") -> "citibank.com"
            clean.contains("chase") -> "chase.com"
            clean.contains("bofa") || clean.contains("america") -> "bankofamerica.com"
            clean.contains("wells") -> "wellsfargo.com"
            clean.contains("scb") || clean.contains("standard chartered") -> "sc.com"
            clean.contains("db") || clean.contains("deutsche") -> "db.com"
            clean.contains("fnb") -> "fnb.co.za"
            clean.contains("standard") -> "standardbank.co.za"
            clean.contains("nedbank") -> "nedbank.co.za"
            clean.contains("absa") -> "absa.co.za"
            clean.contains("vodafone") -> "vodafone.com.eg"
            clean.contains("orange") -> "orange.eg"
            clean.contains("etisalat") || clean.contains("e&") -> "etisalat.eg"
            clean.contains("we pay") || clean.contains("telecom egypt") -> "te.eg"
            clean.contains("telda") -> "telda.app"
            clean.contains("klivvr") -> "klivvr.com"
            clean.contains("instapay") -> "instapay.eg"
            clean.contains(".") -> bankName.trim()
            else -> "$clean.com"
        }
    }

    private suspend fun downloadAndSaveLogo(context: Context, domain: String): String? {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val logoUrlSpec = "https://www.google.com/s2/favicons?sz=128&domain=$domain"
                val url = java.net.URL(logoUrlSpec)
                val connection = url.openConnection() as java.net.HttpURLConnection
                connection.doInput = true
                connection.connectTimeout = 5000
                connection.readTimeout = 5000
                connection.connect()
                
                if (connection.responseCode == java.net.HttpURLConnection.HTTP_OK) {
                    val directory = java.io.File(context.filesDir, "bank_logos")
                    if (!directory.exists()) {
                        directory.mkdirs()
                    }
                    val filename = "logo_${domain.replace(".", "_")}.png"
                    val file = java.io.File(directory, filename)
                    
                    connection.inputStream.use { input ->
                        java.io.FileOutputStream(file).use { output ->
                            input.copyTo(output)
                        }
                    }
                    file.absolutePath
                } else {
                    null
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    fun addAccount(
        account: com.oryno.piggy_ledger.data.Account,
        linkedNotificationPackage: String? = null,
        customKeywords: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            PostHog.capture(
                event = "account_created",
                properties = mapOf(
                    "account_name" to account.name,
                    "account_type" to account.type.name,
                    "provider" to (account.provider ?: ""),
                    "currency" to account.currency,
                    "initial_balance" to account.current_balance,
                    "has_linked_notification_app" to !linkedNotificationPackage.isNullOrBlank()
                )
            )
            if (!linkedNotificationPackage.isNullOrBlank()) {
                val hasAccess = isListenerAccessGranted(context)
                notificationParserPrefs.setAccountNotificationPackage(
                    accountId = account.id,
                    packageName = linkedNotificationPackage,
                    autoEnableIfAccessGranted = hasAccess
                )
            }
            if (customKeywords.isNotEmpty()) {
                val keywordKey = account.provider?.takeIf { it.isNotBlank() } ?: account.name
                mergeCustomIdentifierKeywords(keywordKey, customKeywords)
            }

            if (account.type == com.oryno.piggy_ledger.data.AccountType.BANK ||
                account.type == com.oryno.piggy_ledger.data.AccountType.CARD ||
                account.type == com.oryno.piggy_ledger.data.AccountType.WALLET) {

                val providerOrName = account.provider?.takeIf { it.isNotBlank() } ?: account.name
                val domain = getDomainForBank(providerOrName)
                val logoUrl = "https://www.google.com/s2/favicons?sz=128&domain=$domain"
                val initialAccount = account.copy(logo_url = logoUrl)
                repository.insertAccount(initialAccount)
                val rowId = initialAccount.id

                recordStreakAction()
                com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)

                // Fetch and save logo once online in background
                viewModelScope.launch {
                    val localPath = downloadAndSaveLogo(context, domain)
                    if (localPath != null) {
                        val acc = repository.getAccountById(rowId)
                        if (acc != null) {
                            repository.updateAccount(acc.copy(local_logo_path = localPath))
                        }
                    }
                }
            } else {
                repository.insertAccount(account)
                recordStreakAction()
                com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
            }
        }
    }

    fun updateAccount(account: com.oryno.piggy_ledger.data.Account) {
        viewModelScope.launch {
            repository.updateAccount(account)
            PostHog.capture(
                event = "account_updated",
                properties = mapOf(
                    "account_name" to account.name,
                    "account_type" to account.type.name,
                    "provider" to (account.provider ?: ""),
                    "currency" to account.currency
                )
            )
        }
    }

    fun deleteAccount(id: String) {
        viewModelScope.launch {
            repository.deleteAccount(id)
            notificationParserPrefs.unlinkAccountFromAllPackages(id)
            if (_selectedAccountId.value == id) {
                selectAccount(null)
            }
            PostHog.capture(
                event = "account_deleted",
                properties = mapOf("account_id" to id)
            )
        }
    }

    val overdueLoansWithRemaining: StateFlow<List<Pair<Loan, Double>>> = combine(
        loans,
        repository.allLoanPayments
    ) { list, payments ->
        com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.filterOverdueLoansWithRemaining(
            loans = list,
            payments = payments,
            nowMillis = System.currentTimeMillis()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val overdueLoans: StateFlow<List<Loan>> = overdueLoansWithRemaining.map { list ->
        list.map { it.first }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _pendingDismissedAlertKeys = MutableStateFlow<Set<String>>(emptySet())

    fun overdueAlertKey(loan: Loan): String = "${loan.id}:${loan.deadline ?: 0L}"

    val activeOverdueAlerts: StateFlow<List<Pair<Loan, Double>>> = combine(
        loans,
        repository.allLoanPayments,
        userPreferences.dismissedOverdueLoanAlerts,
        _pendingDismissedAlertKeys
    ) { list, payments, persistedDismissed, pendingDismissed ->
        val dismissed = persistedDismissed + pendingDismissed
        com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.filterOverdueLoansWithRemaining(
            loans = list,
            payments = payments,
            nowMillis = System.currentTimeMillis()
        ).filter { (loan, _) ->
            overdueAlertKey(loan) !in dismissed && loan.id !in dismissed
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun dismissOverdueLoanAlert(loan: Loan) {
        val key = overdueAlertKey(loan)
        _pendingDismissedAlertKeys.value = _pendingDismissedAlertKeys.value + key
        viewModelScope.launch {
            userPreferences.dismissOverdueLoanAlert(key)
        }
    }

    init {
        viewModelScope.launch {
            userPreferences.preferredAccountId.collect { prefAccId ->
                if (_selectedAccountId.value != prefAccId) {
                    _selectedAccountId.value = prefAccId
                }
            }
        }
        viewModelScope.launch {
            delay(5000)
            while (true) {
                try {
                    com.oryno.piggy_ledger.service.LoanDeadlineNotifier.notifyOverdueLoans(
                        context = context,
                        minIntervalMs = java.util.concurrent.TimeUnit.HOURS.toMillis(4)
                    )
                } catch (e: Throwable) {
                    android.util.Log.e("PiggyLedgerVM", "Error in overdue notifications loop", e)
                }
                delay(java.util.concurrent.TimeUnit.HOURS.toMillis(4))
            }
        }
    }

    val allTransactions: StateFlow<List<Transaction>> = repository.allTransactions.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    val allAccountTransactions: StateFlow<List<com.oryno.piggy_ledger.data.AccountTransaction>> = repository.getAllAccountTransactions().stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    val allSubscriptions: StateFlow<List<com.oryno.piggy_ledger.data.SubscriptionEntity>> = repository.allSubscriptions.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    private val _selectedAccountId = MutableStateFlow<String?>(null)
    val selectedAccountId: StateFlow<String?> = _selectedAccountId

    fun selectAccount(accountId: String?) {
        _selectedAccountId.value = accountId
        viewModelScope.launch {
            userPreferences.savePreferredAccountId(accountId)
        }
        PostHog.capture(
            event = "account_selected",
            properties = mapOf("account_id" to (accountId ?: -1))
        )
    }

    val monthlyBudget: StateFlow<Double> = userPreferences.monthlyBudget.stateIn(
        viewModelScope, SharingStarted.Eagerly, 10000.0
    )

    val categoryLimits: StateFlow<Map<String, Double>> = userPreferences.categoryLimitsJson.map { raw ->
        try {
            json.decodeFromString<Map<String, Double>>(raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun setCategoryLimit(categoryKey: String, limit: Double) {
        viewModelScope.launch {
            val current = categoryLimits.value.toMutableMap()
            if (limit > 0.0) {
                current[categoryKey] = limit
            } else {
                current.remove(categoryKey)
            }
            userPreferences.saveCategoryLimitsJson(json.encodeToString(current))
        }
    }

    fun setMonthlyBudget(budget: Double) {
        val safeBudget = budget.coerceAtLeast(0.0)
        viewModelScope.launch {
            userPreferences.saveMonthlyBudget(safeBudget)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
        PostHog.capture(
            event = "budget_updated",
            properties = mapOf("budget_amount" to safeBudget)
        )
    }

    fun addAccountTransaction(accountId: String, amount: Double, merchant: String, source: String = "MANUAL", timestamp: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            repository.insertAccountTransactionWithBalanceEffect(
                com.oryno.piggy_ledger.data.AccountTransaction(
                    account_id = accountId,
                    amount = amount,
                    merchant = merchant,
                    source = source,
                    timestamp = timestamp
                )
            )
            PostHog.capture(
                event = "account_transaction_added",
                properties = mapOf(
                    "account_id" to accountId,
                    "amount" to amount,
                    "merchant" to merchant,
                    "source" to source
                )
            )
            recordStreakAction()
            com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
        }
    }

    fun getTransactionsForGoal(goalId: String): Flow<List<Transaction>> {
        return allTransactions.map { list -> list.filter { it.goalId == goalId } }
    }

    fun setAppCurrency(currencyCode: String) {
        viewModelScope.launch {
            userPreferences.saveAppCurrency(currencyCode)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    private fun localizedContext(): Context {
        val savedLang = UserPreferences.getSavedAppLanguageSync(context)
            ?.takeIf { it.isNotBlank() }
            ?: androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags()
                .takeIf { it.isNotBlank() }
            ?: return context
        val locale = java.util.Locale.forLanguageTag(savedLang)
        val config = android.content.res.Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }

    // FIX(onboarding-again): completion used to be fire-and-forget — the UI navigated
    // away immediately while the DataStore edit was still in flight. A process kill
    // or crash in that window lost the flag and the user saw onboarding again on
    // next launch. Callers now navigate inside onSaved, which runs after the
    // DataStore commit (and best-effort cloud snapshot) completes.
    fun completeOnboarding(
        intent: Int,
        intensity: Int,
        savingMode: String,
        relatesToLoans: Boolean? = null,
        relatesToAccounts: Boolean? = null,
        relatesToEmergency: Boolean? = null,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            userPreferences.saveOnboarding(true)
            userPreferences.savePersonalization(intent, intensity, savingMode)

            val resContext = localizedContext()
            val intentLabels = listOf(
                R.string.onboarding_personalize_intent_personal,
                R.string.onboarding_personalize_intent_loans,
                R.string.onboarding_personalize_intent_auto
            )
            val intensityLabels = listOf(
                R.string.onboarding_personalize_intensity_casual,
                R.string.onboarding_personalize_intensity_balanced,
                R.string.onboarding_personalize_intensity_aggressive
            )

            val answersMap = com.oryno.piggy_ledger.data.OnboardingAnswerFormatter.buildAnswersMap(
                intentQuestion = resContext.getString(R.string.onboarding_personalize_intent_title),
                intentAnswer = resContext.getString(intentLabels.getOrElse(intent) { intentLabels[0] }),
                intensityQuestion = resContext.getString(R.string.onboarding_personalize_intensity_title),
                intensityAnswer = resContext.getString(intensityLabels.getOrElse(intensity) { intensityLabels[0] }),
                completedAtMillis = System.currentTimeMillis(),
                relatesToLoans = relatesToLoans,
                loansQuestion = resContext.getString(R.string.onboarding_relatable_statement_1),
                relatesToAccounts = relatesToAccounts,
                accountsQuestion = resContext.getString(R.string.onboarding_relatable_statement_2),
                relatesToEmergency = relatesToEmergency,
                emergencyQuestion = resContext.getString(R.string.onboarding_relatable_statement_3),
                yesLabel = resContext.getString(R.string.yes_label),
                noLabel = resContext.getString(R.string.no_label)
            )

            try {
                repository.saveOnboardingAnswers(answersMap)
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerVM", "saveOnboardingAnswers failed (flag already saved)", e)
            }

            try {
                PostHog.capture(
                    event = "onboarding_completed",
                    properties = mapOf(
                        "personalized_intent" to intent,
                        "personalized_intensity" to intensity,
                        "saving_mode" to savingMode
                    )
                )
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerVM", "onboarding_completed analytics failed", e)
            }
            onSaved()
        }
    }

    fun completeLanguageSelection(onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            userPreferences.saveLanguageSelected(true)
            try {
                val langCode = UserPreferences.getSavedAppLanguageSync(context)
                    ?.takeIf { it.isNotBlank() }
                    ?: androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags()
                        .takeIf { it.isNotBlank() }
                    ?: java.util.Locale.getDefault().toLanguageTag()
                userPreferences.saveAppLanguage(langCode)
                val readableLanguage = com.oryno.piggy_ledger.data.OnboardingAnswerFormatter.formatLanguage(langCode)
                repository.saveOnboardingAnswer("language", readableLanguage)
                PostHog.capture("language_selection_completed", properties = mapOf("\$set" to mapOf("language" to langCode)))
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerVM", "language selection side-effects failed (flag already saved)", e)
            }
            onSaved()
        }
    }

    fun completeHearAboutUs(source: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            userPreferences.saveHeardAboutUs(true)
            try {
                repository.saveOnboardingAnswer("hear_about_us_source", source)
                PostHog.capture("hear_about_us_answered", properties = mapOf("source" to source, "\$set" to mapOf("hear_about_us_source" to source)))
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerVM", "hear-about-us side-effects failed (flag already saved)", e)
            }
            onSaved()
        }
    }

    // FIX(onboarding-again): the "already have an account" shortcut used to fire
    // three independent racing coroutines (each with its own read-modify-write cloud
    // snapshot) and navigate immediately. One sequential coroutine + onSaved makes
    // the skip durable before leaving the screen.
    fun completeAlreadyHaveAccount(onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            userPreferences.saveLanguageSelected(true)
            userPreferences.saveHeardAboutUs(true)
            userPreferences.saveOnboarding(true)
            userPreferences.savePersonalization(1, 1, "Balanced")
            onSaved()
        }
    }

    fun addGoal(name: String, targetAmount: Double) {
        viewModelScope.launch {
            repository.insertGoal(
                Goal(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    targetAmount = targetAmount
                )
            )
            PostHog.capture(
                event = "goal_created",
                properties = mapOf("goal_name" to name, "target_amount" to targetAmount, "goal_type" to "general", "deadline" to "none")
            )
            recordStreakAction()
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    fun addTransaction(goalId: String, amount: Double, note: String) {
        viewModelScope.launch {
            repository.insertTransaction(
                Transaction(
                    id = UUID.randomUUID().toString(),
                    goalId = goalId,
                    amount = amount,
                    note = note
                )
            )
            val allTx = repository.getTransactionsForGoal(goalId).first()
            val runningTotal = allTx.sumOf { it.amount }
            PostHog.capture(
                event = "goal_transaction_added",
                properties = mapOf("goal_id" to goalId, "amount" to amount, "note" to note, "running_total" to runningTotal)
            )
            recordStreakAction()
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    fun addLoan(loan: Loan) {
        viewModelScope.launch {
            repository.insertLoan(loan)
            PostHog.capture(
                event = "loan_created",
                properties = mapOf(
                    "contact_name" to loan.contactName,
                    "amount" to loan.amount,
                    "type" to loan.type.name
                )
            )
            recordStreakAction()
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    fun getPaymentsForLoan(loanId: String): Flow<List<com.oryno.piggy_ledger.data.LoanPayment>> {
        return repository.getPaymentsForLoan(loanId)
    }

    fun addLoanPayment(loanId: String, amount: Double, note: String?, accountId: String? = null) {
        viewModelScope.launch {
            repository.insertLoanPayment(
                payment = com.oryno.piggy_ledger.data.LoanPayment(
                    loanId = loanId,
                    amount = amount,
                    timestamp = System.currentTimeMillis(),
                    note = note
                ),
                accountId = accountId
            )
            try {
                val loan = loans.value.find { it.id == loanId }
                if (loan != null) {
                    val payments = repository.getPaymentsForLoan(loanId).first()
                    val remaining = com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.computeRemainingLoanAmount(loan, payments)
                    if (remaining <= 0.0001) {
                        val hasOtherOverdueSameContact = overdueLoans.value.any {
                            it.id != loanId && it.contactName.trim().equals(loan.contactName.trim(), ignoreCase = true)
                        }
                        NotificationHelper(context).cancelDeadlineNotification(
                            loanId = loanId,
                            legacyContactName = loan.contactName,
                            cancelLegacyContactId = !hasOtherOverdueSameContact
                        )
                        com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.clearLoanDeadlineNotified(context, loanId)
                    }
                }
            } catch (_: Exception) { }
            PostHog.capture(
                event = "loan_payment_added",
                properties = mapOf<String, Any>(
                    "loan_id" to loanId,
                    "amount" to amount,
                    "note" to (note ?: ""),
                    "account_id" to (accountId ?: "")
                )
            )
            recordStreakAction()
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    fun deleteLoanPayment(id: String) {
        viewModelScope.launch {
            repository.deleteLoanPayment(id)
            PostHog.capture(
                event = "loan_payment_deleted",
                properties = mapOf("payment_id" to id)
            )
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    fun markLoanAsPaid(id: String, accountId: String? = null) {
        val targetLoan = loans.value.find { it.id == id }
        val hasOtherOverdueSameContact = targetLoan != null && overdueLoans.value.any {
            it.id != id && it.contactName.trim().equals(targetLoan.contactName.trim(), ignoreCase = true)
        }
        NotificationHelper(context).cancelDeadlineNotification(
            loanId = id,
            legacyContactName = targetLoan?.contactName,
            cancelLegacyContactId = !hasOtherOverdueSameContact
        )
        com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.clearLoanDeadlineNotified(context, id)
        viewModelScope.launch {
            repository.markLoanAsPaid(id, accountId)
            NotificationHelper(context).cancelDeadlineNotification(
                loanId = id,
                legacyContactName = targetLoan?.contactName,
                cancelLegacyContactId = !hasOtherOverdueSameContact
            )
            com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.clearLoanDeadlineNotified(context, id)
            PostHog.capture(
                event = "loan_paid",
                properties = mapOf("loan_id" to id, "account_id" to (accountId ?: ""))
            )
            recordStreakAction()
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }
    
    fun deleteLoan(id: String) {
        val targetLoan = loans.value.find { it.id == id }
        val hasOtherOverdueSameContact = targetLoan != null && overdueLoans.value.any {
            it.id != id && it.contactName.trim().equals(targetLoan.contactName.trim(), ignoreCase = true)
        }
        NotificationHelper(context).cancelDeadlineNotification(
            loanId = id,
            legacyContactName = targetLoan?.contactName,
            cancelLegacyContactId = !hasOtherOverdueSameContact
        )
        com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.clearLoanDeadlineNotified(context, id)
        viewModelScope.launch {
            repository.deleteLoan(id)
            NotificationHelper(context).cancelDeadlineNotification(
                loanId = id,
                legacyContactName = targetLoan?.contactName,
                cancelLegacyContactId = !hasOtherOverdueSameContact
            )
            com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.clearLoanDeadlineNotified(context, id)
            PostHog.capture(
                event = "loan_deleted",
                properties = mapOf("loan_id" to id)
            )
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    fun deleteGoal(id: String) {
        viewModelScope.launch {
            repository.deleteGoal(id)
            PostHog.capture(
                event = "goal_deleted",
                properties = mapOf("goal_id" to id)
            )
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    val allPendingTransactions: StateFlow<List<com.oryno.piggy_ledger.data.PendingTransaction>> = repository.allPendingTransactions.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    fun resolvePendingTransaction(pendingId: String, accountId: String) {
        viewModelScope.launch {
            repository.resolvePendingTransaction(pendingId, accountId)
            PostHog.capture(
                event = "pending_transaction_resolved",
                properties = mapOf("pending_id" to pendingId, "account_id" to accountId)
            )
            recordStreakAction()
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.StreakWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    fun deletePendingTransaction(pendingId: String) {
        viewModelScope.launch {
            repository.deletePendingTransaction(pendingId)
            PostHog.capture(
                event = "pending_transaction_deleted",
                properties = mapOf("pending_id" to pendingId)
            )
        }
    }

    fun keepSms(id: String) {
        viewModelScope.launch { repository.clearPendingReviewFlag(id) }
    }

    fun keepNotification(id: String) {
        viewModelScope.launch { repository.clearPendingReviewFlag(id) }
    }

    fun keepBoth(ids: List<String>) {
        viewModelScope.launch { ids.forEach { repository.clearPendingReviewFlag(it) } }
    }

    fun discardBoth(ids: List<String>) {
        viewModelScope.launch { ids.forEach { repository.deletePendingTransaction(it) } }
    }

    fun canAddAccount(currentCount: Int): Boolean = isPremium.value || currentCount < 2
    fun canAddBudget(): Boolean = isPremium.value
    fun canAddGoal(currentCount: Int): Boolean = isPremium.value || currentCount < 2
    fun canAddLoan(currentCount: Int): Boolean = isPremium.value || currentCount < 15
    fun canAccessFullAnalytics(): Boolean = isPremium.value
    fun canExportData(): Boolean = isPremium.value
    fun canUseCustomCategories(): Boolean = isPremium.value
    fun canSendAiMessage(): Boolean = isPremium.value || (aiMessagesCount.value < 3)

    private val _paywallTrigger = MutableStateFlow<PaywallTrigger?>(null)
    val paywallTrigger: StateFlow<PaywallTrigger?> = _paywallTrigger.asStateFlow()

    fun openPaywall(
        startFeatureId: String,
        reason: PaywallReason,
        limitContext: String? = null
    ) {
        _paywallTrigger.value = PaywallTrigger(
            startFeatureId = startFeatureId,
            reason = reason,
            limitContext = limitContext
        )
    }

    fun dismissPaywall() {
        _paywallTrigger.value = null
    }

    private val _isPrivacyModeEnabled = MutableStateFlow<Boolean>(false)
    val isPrivacyModeEnabled: StateFlow<Boolean> = _isPrivacyModeEnabled.asStateFlow()

    fun togglePrivacyMode(context: Context) {
        if (!_isPrivacyModeEnabled.value) {
            _isPrivacyModeEnabled.value = true
            viewModelScope.launch {
                userPreferences.savePrivacyModeEnabled(true)
                com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
            }
        } else {
            BiometricHelper.authenticateToUnhide(
                context = context,
                onSuccess = {
                    _isPrivacyModeEnabled.value = false
                    viewModelScope.launch {
                        userPreferences.savePrivacyModeEnabled(false)
                        com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
                    }
                },
                onError = { err ->
                    android.widget.Toast.makeText(
                        context,
                        err.ifBlank { "Authentication required to unhide numbers" },
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    }
}
