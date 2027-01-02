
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
import com.oryno.piggy_ledger.data.AchievementsManager
import com.oryno.piggy_ledger.data.PiggyLedgerRepository
import com.oryno.piggy_ledger.data.StreakManager
import com.oryno.piggy_ledger.data.Transaction
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import java.util.UUID
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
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

    sealed class AccomplishmentEvent {
        data class GoalCompleted(val title: String) : AccomplishmentEvent()
        data class LoanPaidOff(val title: String) : AccomplishmentEvent()
    }

    private val _pendingAccomplishment = MutableStateFlow<AccomplishmentEvent?>(null)
    val pendingAccomplishment: StateFlow<AccomplishmentEvent?> = _pendingAccomplishment.asStateFlow()

    fun consumeAccomplishment() {
        _pendingAccomplishment.value = null
    }

    private val _streakCount = MutableStateFlow<Int>(1)
    val streakCount: StateFlow<Int> = _streakCount.asStateFlow()

    private val streakPrefs by lazy {
        context.applicationContext.getSharedPreferences("piggy_streak_prefs", Context.MODE_PRIVATE)
    }

    private val streakPrefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == "action_dates") {
            refreshStreak()
        }
    }

    fun refreshStreak() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _streakCount.value = StreakManager.getStreak(context)
        }
    }

    private fun recordStreakAction() {
        StreakManager.recordAction(context)
        refreshStreak()
    }

    val syncDiagnostics: StateFlow<com.oryno.piggy_ledger.data.SyncDiagnosticsSnapshot> =
        com.oryno.piggy_ledger.service.SyncManager.diagnosticsFlow

    val syncRejections: StateFlow<List<com.oryno.piggy_ledger.data.SyncRejectionEntity>> =
        repository.allSyncRejections.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshStreak()
        refreshSyncDiagnostics()
        try {
            streakPrefs.registerOnSharedPreferenceChangeListener(streakPrefsListener)
        } catch (e: Exception) {
            android.util.Log.w("PiggyLedgerVM", "Failed to register streak prefs listener", e)
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            StreakManager.streakUpdates.collect {
                _streakCount.value = StreakManager.getStreak(context)
            }
        }
        viewModelScope.launch {
            try {
                var hasSyncedOnStart = false
                com.clerk.api.Clerk.sessionFlow.collect { session ->
                    if (session != null && !hasSyncedOnStart) {
                        hasSyncedOnStart = true
                        triggerCloudSync()
                        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching {
                                com.oryno.piggy_ledger.service.InstallReferrerManager
                                    .fetchAndCacheOwnReferralCodeIfReady(context)
                            }
                        }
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
        startAchievementsObserver()
    }

    @OptIn(FlowPreview::class)
    private fun startAchievementsObserver() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val goalsAndTxFlow = combine(
                    repository.allGoals,
                    repository.allTransactions
                ) { g, tx -> g to tx }

                val loansFlow = combine(
                    repository.allLoans,
                    repository.allLoanPayments
                ) { l, lp -> l to lp }

                val accountsFlow = combine(
                    repository.allAccounts,
                    repository.getAllAccountTransactions(),
                    userPreferences.monthlyBudget
                ) { accs, accTx, budget ->
                    Triple(accs, accTx, budget)
                }

                val streakAndInviteTickFlow = combine(
                    _streakCount,
                    StreakManager.streakUpdates,
                    com.oryno.piggy_ledger.service.InstallReferrerManager.referralStatsUpdates
                ) { count, _, _ -> count }

                combine(
                    streakAndInviteTickFlow,
                    goalsAndTxFlow,
                    loansFlow,
                    accountsFlow
                ) { currentStreak, (goalsList, goalTxList), (loansList, loanPayList), (accsList, accTxList, budget) ->
                    val filteredAccounts = accsList.filter { account ->
                        !account.isSystemAccount &&
                            !account.is_deleted &&
                            !account.name.contains("Uncategorized", ignoreCase = true) &&
                            !account.name.contains("Opening Balance", ignoreCase = true) &&
                            !account.name.contains("Equity", ignoreCase = true) &&
                            !account.name.contains("Income Balance", ignoreCase = true) &&
                            !account.name.contains("Expense Balance", ignoreCase = true)
                    }
                    val currentUserId = (
                        com.oryno.piggy_ledger.service.ClerkSyncAuthProvider.currentUserId()
                            ?: com.clerk.api.Clerk.user?.id
                        )?.trim()
                    val (giftShares, invitedCount, activeInvitedCount) =
                        com.oryno.piggy_ledger.service.InstallReferrerManager
                            .getReferralAchievementStats(context, currentUserId)
                    AchievementsManager.buildSnapshot(
                        currentStreak = currentStreak,
                        longestStreak = StreakManager.getLongestStreak(context),
                        goals = goalsList,
                        goalTransactions = goalTxList,
                        loans = loansList,
                        loanPayments = loanPayList,
                        userAccounts = filteredAccounts,
                        accountTransactions = accTxList,
                        monthlyBudget = budget,
                        totalActiveDays = StreakManager.getActionDates(context).size,
                        giftSharesCount = giftShares,
                        invitedFriendsCount = invitedCount,
                        activeInvitedFriendsCount = activeInvitedCount
                    ) to currentUserId
                }
                    .debounce(250L)
                    .collect { (snapshot, userId) ->
                        val isSignedIn = userPreferences.isAuthenticated.first() && !logoutInFlight.get()
                        AchievementsManager.refresh(
                            context = context,
                            snapshot = snapshot,
                            allowQueueing = isSignedIn,
                            userId = userId
                        )
                    }
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerVM", "Achievements observer failed", e)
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

            PiggyAnalytics.trackEvent(
                "custom_identifier_added",
                mapOf(
                    "provider" to providerName,
                    "added_count" to keywords.size,
                    "total_keywords_for_provider" to existingKeywords.size
                )
            )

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

    fun exportData(
        options: com.oryno.piggy_ledger.data.BackupExportOptions = com.oryno.piggy_ledger.data.BackupExportOptions(),
        onResult: (String) -> Unit
    ) {
        viewModelScope.launch {
            val streakDates = com.oryno.piggy_ledger.data.StreakManager.getActionDates(context)
            val backup = com.oryno.piggy_ledger.data.applyJsonExportFilters(
                repository.getFullBackup(streakDates),
                options
            )
            val jsonString = json.encodeToString(backup)
            PiggyAnalytics.trackEvent(
                "data_exported",
                mapOf(
                    "total_goals" to backup.goals.size,
                    "total_loans" to backup.loans.size,
                    "total_transactions" to backup.transactions.size,
                    "include_goals" to options.includeGoals,
                    "include_balances" to options.includeBalances,
                    "include_pending" to options.includePending
                )
            )
            onResult(jsonString)
        }
    }

    fun exportCSVData(
        options: com.oryno.piggy_ledger.data.BackupExportOptions = com.oryno.piggy_ledger.data.BackupExportOptions(),
        onResult: (String) -> Unit
    ) {
        viewModelScope.launch {
            val streakDates = com.oryno.piggy_ledger.data.StreakManager.getActionDates(context)
            val backup = com.oryno.piggy_ledger.data.applyExportFilters(
                repository.getFullDatabaseBackup(streakDates),
                options
            )
            val csvString = com.oryno.piggy_ledger.data.BackupHelper.generateFullCsv(
                goals = backup.goals,
                transactions = backup.transactions,
                loans = backup.loans,
                loanPayments = backup.loanPayments,
                accounts = backup.accounts,
                accountTransactions = backup.accountTransactions,
                pendingTransactions = backup.pendingTransactions,
                streakDates = backup.streakDates,
                assets = backup.assets,
                subscriptions = backup.subscriptions,
                journalEntries = backup.journalEntries,
                postings = backup.postings
            )
            PiggyAnalytics.trackEvent(
                "csv_data_exported",
                mapOf(
                    "total_goals" to backup.goals.size,
                    "total_loans" to backup.loans.size,
                    "total_transactions" to backup.transactions.size,
                    "total_accounts" to backup.accounts.size,
                    "total_account_transactions" to backup.accountTransactions.size,
                    "total_pending_transactions" to backup.pendingTransactions.size,
                    "include_goals" to options.includeGoals,
                    "include_balances" to options.includeBalances,
                    "include_pending" to options.includePending
                )
            )
            onResult(csvString)
        }
    }

    fun exportExcelData(
        options: com.oryno.piggy_ledger.data.BackupExportOptions = com.oryno.piggy_ledger.data.BackupExportOptions(),
        onResult: (String) -> Unit
    ) {
        viewModelScope.launch {
            val streakDates = com.oryno.piggy_ledger.data.StreakManager.getActionDates(context)
            val backup = com.oryno.piggy_ledger.data.applyExportFilters(
                repository.getFullDatabaseBackup(streakDates),
                options
            )
            val excelString = com.oryno.piggy_ledger.data.BackupHelper.generateBeautifulExcel(
                goals = backup.goals,
                transactions = backup.transactions,
                loans = backup.loans,
                loanPayments = backup.loanPayments,
                accounts = backup.accounts,
                accountTransactions = backup.accountTransactions,
                pendingTransactions = backup.pendingTransactions,
                streakDates = backup.streakDates,
                assets = backup.assets,
                subscriptions = backup.subscriptions,
                journalEntries = backup.journalEntries,
                postings = backup.postings
            )
            PiggyAnalytics.trackEvent(
                "excel_data_exported",
                mapOf(
                    "total_goals" to backup.goals.size,
                    "total_loans" to backup.loans.size,
                    "total_transactions" to backup.transactions.size,
                    "total_accounts" to backup.accounts.size,
                    "total_account_transactions" to backup.accountTransactions.size,
                    "total_pending_transactions" to backup.pendingTransactions.size,
                    "include_goals" to options.includeGoals,
                    "include_balances" to options.includeBalances,
                    "include_pending" to options.includePending
                )
            )
            onResult(excelString)
        }
    }

    fun restoreBackup(backup: com.oryno.piggy_ledger.data.FullBackupData, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                repository.restoreFullBackup(backup)
                refreshStreak()
                com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
                PiggyAnalytics.trackEvent(
                    "data_imported",
                    mapOf(
                        "total_goals" to backup.goals.size,
                        "total_loans" to backup.loans.size,
                        "total_transactions" to backup.transactions.size,
                        "total_accounts" to backup.accounts.size,
                        "total_account_transactions" to backup.accountTransactions.size
                    )
                )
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

    fun setAppLanguage(lang: String, onPersisted: (() -> Unit)? = null) {
        viewModelScope.launch {
            userPreferences.saveAppLanguage(lang)
            val currentLocales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags()
            if (!currentLocales.contains(lang)) {
                androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                    androidx.core.os.LocaleListCompat.forLanguageTags(lang)
                )
            }
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag(lang))
            PiggyAnalytics.registerSuperProperties(mapOf("app_language" to lang))
            PiggyAnalytics.updatePersonProperties(mapOf("app_language" to lang))
            PiggyAnalytics.trackEvent("language_changed", mapOf("language" to lang))
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
            onPersisted?.invoke()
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

    val customCategories: StateFlow<List<com.oryno.piggy_ledger.data.CustomCategoryRecord>> =
        userPreferences.customCategoriesJson.map { raw ->
            com.oryno.piggy_ledger.data.CustomCategoryStorage.decode(raw)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun addCustomCategory(record: com.oryno.piggy_ledger.data.CustomCategoryRecord) {
        viewModelScope.launch {
            userPreferences.addCustomCategory(record)
            PiggyAnalytics.trackEvent(
                "custom_category_created",
                mapOf("category_key" to record.key)
            )
        }
    }

    fun setPremiumStatus(isPremium: Boolean, expectedSessionEpoch: Long? = UserPreferences.authSessionEpoch.get()) {
        viewModelScope.launch {
            if (UserPreferences.isWriteBlockedForSession(expectedSessionEpoch)) return@launch
            userPreferences.savePremiumStatus(isPremium)
            val planType = if (isPremium) "pro" else "free"
            PiggyAnalytics.registerSuperProperties(mapOf("is_pro" to isPremium, "plan_type" to planType))
            PiggyAnalytics.updatePersonProperties(mapOf("is_pro" to isPremium, "plan_type" to planType))
            PiggyAnalytics.trackEvent(
                "premium_status_changed",
                mapOf("is_premium" to isPremium, "plan_type" to planType)
            )
        }
    }

    init {
        viewModelScope.launch {
            ensureRevenueCatIdentitySynced()
            checkRevenueCatPremiumStatus()
        }
    }

    suspend fun ensureRevenueCatIdentitySynced() {
        try {
            if (!com.revenuecat.purchases.Purchases.isConfigured) return
            val sessionEpoch = UserPreferences.authSessionEpoch.get()
            val authenticated = userPreferences.isAuthenticated.first()
            val savedUserId = userPreferences.authUserId.first().trim()
            if (authenticated && savedUserId.isNotEmpty() &&
                com.revenuecat.purchases.Purchases.sharedInstance.appUserID != savedUserId
            ) {
                kotlinx.coroutines.suspendCancellableCoroutine<Unit> { cont ->
                    com.revenuecat.purchases.Purchases.sharedInstance.logIn(
                        savedUserId,
                        object : com.revenuecat.purchases.interfaces.LogInCallback {
                            override fun onReceived(
                                customerInfo: com.revenuecat.purchases.CustomerInfo,
                                created: Boolean
                            ) {
                                val verificationPassed = customerInfo.entitlements.verification != com.revenuecat.purchases.VerificationResult.FAILED
                                val integrityOk = !com.oryno.piggy_ledger.security.AppIntegrityChecker.isCurrentInstallTampered()
                                val isProActive = verificationPassed && integrityOk && (
                                    customerInfo.entitlements["Piggy Ledger Pro"]?.isActive == true ||
                                        customerInfo.entitlements.all.values.any { it.isActive }
                                )
                                viewModelScope.launch {
                                    if (!UserPreferences.isWriteBlockedForSession(sessionEpoch)) {
                                        userPreferences.savePremiumStatus(isProActive)
                                    }
                                }
                                if (cont.isActive) cont.resumeWith(Result.success(Unit))
                            }

                            override fun onError(error: com.revenuecat.purchases.PurchasesError) {
                                android.util.Log.w("PiggyLedgerVM", "RevenueCat startup logIn warning: ${error.message}")
                                if (cont.isActive) cont.resumeWith(Result.success(Unit))
                            }
                        }
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("PiggyLedgerVM", "RevenueCat identity sync skipped: ${e.message}")
        }
    }

    fun checkRevenueCatPremiumStatus() {
        try {
            if (com.revenuecat.purchases.Purchases.isConfigured) {
                val sessionEpoch = UserPreferences.authSessionEpoch.get()
                com.revenuecat.purchases.Purchases.sharedInstance.getCustomerInfo(
                    object : com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback {
                        override fun onReceived(customerInfo: com.revenuecat.purchases.CustomerInfo) {
                            val verificationPassed = customerInfo.entitlements.verification != com.revenuecat.purchases.VerificationResult.FAILED
                            val integrityOk = !com.oryno.piggy_ledger.security.AppIntegrityChecker.isCurrentInstallTampered()
                            val isProActive = verificationPassed && integrityOk && (
                                customerInfo.entitlements["Piggy Ledger Pro"]?.isActive == true ||
                                    customerInfo.entitlements.all.values.any { it.isActive }
                            )
                            viewModelScope.launch {
                                if (!UserPreferences.isWriteBlockedForSession(sessionEpoch)) {
                                    userPreferences.savePremiumStatus(isProActive)
                                }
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

    fun setAuthUser(
        email: String,
        name: String,
        photoUrl: String,
        clerkUserId: String = "",
        phone: String = "",
        birthDate: String = "",
        createdAtMillis: Long? = null
    ) {
        viewModelScope.launch {
            val sessionEpoch = UserPreferences.bumpAuthSessionEpoch()
            userPreferences.saveAuthentication(true, email, name, photoUrl, phone, birthDate, userId = clerkUserId)
            val resolvedCreatedAt = createdAtMillis
                ?: extractClerkCreatedAtMillis(com.clerk.api.Clerk.userFlow.value)
            if (resolvedCreatedAt != null && resolvedCreatedAt > 0L) {
                com.oryno.piggy_ledger.data.StreakManager.recordSignupTimestamp(context, resolvedCreatedAt)
            }
            val distinctId = email.ifBlank { clerkUserId }
            val personProps = mutableMapOf<String, Any>(
                "has_phone" to phone.isNotBlank(),
                "has_birth_date" to birthDate.isNotBlank(),
                "has_photo" to photoUrl.isNotBlank()
            )
            if (name.isNotBlank()) personProps["name"] = name
            if (clerkUserId.isNotBlank()) personProps["clerk_user_id"] = clerkUserId
            PiggyAnalytics.identifyUser(distinctId = distinctId, personProperties = personProps)
            PiggyAnalytics.trackEvent(
                "user_sign_in",
                mapOf(
                    "method" to "clerk",
                    "has_name" to name.isNotBlank(),
                    "has_phone" to phone.isNotBlank(),
                    "has_birth_date" to birthDate.isNotBlank(),
                    "has_photo" to photoUrl.isNotBlank()
                )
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
                                    if (!UserPreferences.isWriteBlockedForSession(sessionEpoch)) {
                                        val verificationPassed = customerInfo.entitlements.verification != com.revenuecat.purchases.VerificationResult.FAILED
                                        val integrityOk = !com.oryno.piggy_ledger.security.AppIntegrityChecker.isCurrentInstallTampered()
                                        val isProActive = verificationPassed && integrityOk && (
                                            customerInfo.entitlements["Piggy Ledger Pro"]?.isActive == true ||
                                                customerInfo.entitlements.all.values.any { it.isActive }
                                        )
                                        setPremiumStatus(isProActive, expectedSessionEpoch = sessionEpoch)
                                    }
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
                val props = mutableMapOf<String, Any>()
                if (resolvedName.isNotBlank()) props["name"] = resolvedName
                if (phone != null) props["has_phone"] = phone.isNotBlank()
                if (birthDate != null) props["has_birth_date"] = birthDate.isNotBlank()
                if (photoUrl.isNotBlank()) props["has_photo"] = true
                PiggyAnalytics.identifyUser(resolvedEmail, personProperties = props)
                PiggyAnalytics.trackEvent(
                    "profile_updated",
                    mapOf(
                        "updated_name" to name.isNotBlank(),
                        "updated_photo" to photoUrl.isNotBlank(),
                        "updated_phone" to (phone != null),
                        "updated_birth_date" to (birthDate != null)
                    )
                )
            }
        }
    }

    private val _logoutState = MutableStateFlow<LogoutState>(LogoutState.Idle)
    val logoutState: StateFlow<LogoutState> = _logoutState.asStateFlow()

    fun resetLogoutState() {
        _logoutState.value = LogoutState.Idle
    }

    private val logoutInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    fun performSyncAndLogout(forceDeleteIfOffline: Boolean = false, onSuccess: () -> Unit = {}) {
        if (!logoutInFlight.compareAndSet(false, true)) return
        _logoutState.value = LogoutState.Syncing
        viewModelScope.launch {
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

                try {
                    com.oryno.piggy_ledger.service.FcmTokenManager.unregisterCurrentTokenBeforeSignOut(context)
                } catch (e: Exception) {
                    android.util.Log.w("PiggyLedgerViewModel", "FCM unregister before logout failed", e)
                }

                UserPreferences.beginLogout()
                try {
                    wipeLocalData()

                    try {
                        com.clerk.api.Clerk.auth.signOut()
                    } catch (e: Exception) {
                        android.util.Log.e("PiggyLedgerViewModel", "Clerk sign out failed", e)
                    }

                    try {
                        if (com.revenuecat.purchases.Purchases.isConfigured) {
                            kotlinx.coroutines.withTimeoutOrNull(2500L) {
                                kotlinx.coroutines.suspendCancellableCoroutine<Unit> { cont ->
                                    com.revenuecat.purchases.Purchases.sharedInstance.logOut(
                                        object : com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback {
                                            override fun onReceived(customerInfo: com.revenuecat.purchases.CustomerInfo) {
                                                // clearForLogout already cleared local premium flags; never write back to Room/cloud during logout.
                                                if (cont.isActive) cont.resumeWith(Result.success(Unit))
                                            }
                                            override fun onError(error: com.revenuecat.purchases.PurchasesError) {
                                                android.util.Log.e("PiggyLedgerViewModel", "RevenueCat logOut error: ${error.message}")
                                                if (cont.isActive) cont.resumeWith(Result.success(Unit))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } catch (e: Exception) {
                        android.util.Log.e("PiggyLedgerViewModel", "RevenueCat logOut failed", e)
                    }
                    userPreferences.saveAuthentication(false, "", "", "", syncToDb = false)
                } finally {
                    UserPreferences.endLogout()
                }
                PiggyAnalytics.trackEvent("user_sign_out", mapOf("forced_offline" to forceDeleteIfOffline))
                PiggyAnalytics.resetSession()
                com.oryno.piggy_ledger.ui.NotificationHelper(context).showAuthNotification(false)

                _logoutState.value = LogoutState.Success
                onSuccess()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerViewModel", "Perform sync and logout failed", e)
                _logoutState.value = LogoutState.Error(
                    UserFriendlyErrorMapper.toMessage(context, e, e.message, R.string.error_logout_failed)
                )
            } finally {
                logoutInFlight.set(false)
            }
        }
    }

    private suspend fun wipeLocalData() = com.oryno.piggy_ledger.service.SyncManager.withSyncLock {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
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
            AchievementsManager.clearSessionState()
            com.oryno.piggy_ledger.service.InstallReferrerManager.clearUserReferralStats(context)
        } catch (e: Exception) {
            android.util.Log.e("PiggyLedgerViewModel", "Clear streak manager failed", e)
        }

        try {
            com.oryno.piggy_ledger.data.SyncCheckpointStore(context.applicationContext).clearAll()
            com.oryno.piggy_ledger.service.SyncWorker.clearFullResyncFlag(context.applicationContext)
            com.oryno.piggy_ledger.service.SyncManager.updateDiagnosticsOnLogout(context.applicationContext)
            com.oryno.piggy_ledger.service.FcmTokenManager.clearSyncState(context.applicationContext)
            com.oryno.piggy_ledger.data.NotificationRemoteManager.clearAll(context.applicationContext)
        } catch (e: Exception) {
            android.util.Log.e("PiggyLedgerViewModel", "Clear sync checkpoint failed", e)
        }

        try {
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
        } catch (e: Exception) {
            // Widget update fail silent
        }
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
            PiggyAnalytics.registerSuperProperties(mapOf("biometric_lock_enabled" to enabled))
            PiggyAnalytics.trackSecurityEvent("biometric_lock_toggled", mapOf("enabled" to enabled))
        }
    }

    fun setLockTimeout(seconds: Long) {
        viewModelScope.launch {
            userPreferences.saveLockTimeout(seconds)
            PiggyAnalytics.trackSecurityEvent("lock_timeout_changed", mapOf("timeout_seconds" to seconds))
        }
    }

    fun setSelectedAppIcon(iconKey: String) {
        viewModelScope.launch {
            userPreferences.saveSelectedAppIcon(iconKey)
            PiggyAnalytics.registerSuperProperties(mapOf("selected_app_icon" to iconKey))
            PiggyAnalytics.trackEvent("app_icon_changed", mapOf("icon" to iconKey))
        }
    }

    fun setScreenshotProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.saveScreenshotProtectionEnabled(enabled)
            PiggyAnalytics.registerSuperProperties(mapOf("screenshot_protection_enabled" to enabled))
            PiggyAnalytics.trackSecurityEvent("screenshot_protection_toggled", mapOf("enabled" to enabled))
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
        val clean = bankName.trim().lowercase(java.util.Locale.ROOT)
        val fromKnown = when {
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
            else -> null
        }
        if (fromKnown != null) return fromKnown

        val sanitized = clean
            .replace(Regex("[^a-z0-9.-]"), "")
            .replace(Regex("\\.{2,}"), ".")
            .trim('.', '-')
        return when {
            sanitized.isBlank() -> "bank.com"
            sanitized.contains(".") -> sanitized
            else -> "$sanitized.com"
        }
    }

    private suspend fun downloadAndSaveLogo(context: Context, domain: String): String? {
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val safeDomain = domain.trim()
                    .lowercase(java.util.Locale.ROOT)
                    .replace(Regex("[^a-z0-9.-]"), "")
                    .replace(Regex("\\.{2,}"), ".")
                    .trim('.', '-')
                if (safeDomain.isBlank()) return@withContext null

                val encodedDomain = java.net.URLEncoder.encode(safeDomain, "UTF-8")
                val logoUrlSpec = "https://www.google.com/s2/favicons?sz=128&domain=$encodedDomain"
                val url = java.net.URL(logoUrlSpec)
                val connection = (url.openConnection() as java.net.HttpURLConnection).apply {
                    doInput = true
                    connectTimeout = 5000
                    readTimeout = 5000
                }
                try {
                    connection.connect()
                    if (connection.responseCode == java.net.HttpURLConnection.HTTP_OK) {
                        val directory = java.io.File(context.filesDir, "bank_logos")
                        if (!directory.exists()) {
                            directory.mkdirs()
                        }
                        val filename = ("logo_${safeDomain.replace(".", "_")}.png")
                            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        val file = java.io.File(directory, filename)
                        val canonicalDir = directory.canonicalPath
                        if (!file.canonicalPath.startsWith(canonicalDir + java.io.File.separator)) {
                            return@withContext null
                        }

                        connection.inputStream.use { input ->
                            java.io.FileOutputStream(file).use { output ->
                                input.copyTo(output)
                            }
                        }
                        file.absolutePath
                    } else {
                        null
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("PiggyLedgerViewModel", "Failed to download bank logo", e)
                null
            }
        }
    }

    fun addAccount(
        account: com.oryno.piggy_ledger.data.Account,
        linkedNotificationPackage: String? = null,
        customKeywords: List<String> = emptyList(),
        onResult: ((Result<String>) -> Unit)? = null
    ) {
        viewModelScope.launch {
            try {
                val finalLogoUrl = if (
                    account.type == com.oryno.piggy_ledger.data.AccountType.BANK ||
                    account.type == com.oryno.piggy_ledger.data.AccountType.CARD ||
                    account.type == com.oryno.piggy_ledger.data.AccountType.WALLET
                ) {
                    val providerOrName = account.provider?.takeIf { it.isNotBlank() } ?: account.name
                    account.logo_url?.takeIf { it.isNotBlank() }
                        ?: getOnlineProviderLogoUrl(providerOrName)
                } else {
                    account.logo_url
                }

                val accountToInsert = account.copy(logo_url = finalLogoUrl)
                repository.insertAccount(accountToInsert)
                val rowId = accountToInsert.id

                if (!linkedNotificationPackage.isNullOrBlank()) {
                    val hasAccess = isListenerAccessGranted(context)
                    notificationParserPrefs.setAccountNotificationPackage(
                        accountId = rowId,
                        packageName = linkedNotificationPackage,
                        autoEnableIfAccessGranted = hasAccess
                    )
                }
                if (customKeywords.isNotEmpty()) {
                    mergeCustomIdentifierKeywords(rowId, customKeywords)
                }

                PiggyAnalytics.trackEvent(
                    "account_created",
                    mapOf(
                        "account_type" to accountToInsert.type.name,
                        "provider" to (accountToInsert.provider ?: ""),
                        "currency" to accountToInsert.currency,
                        "has_initial_balance" to (accountToInsert.current_balance != 0.0),
                        "has_linked_notification_app" to !linkedNotificationPackage.isNullOrBlank(),
                        "custom_keywords_count" to customKeywords.size
                    )
                )

                recordStreakAction()
                com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)

                // Only download a fallback favicon when no Logo.dev / custom logo URL is already set.
                if (finalLogoUrl.isNullOrBlank() &&
                    (accountToInsert.type == com.oryno.piggy_ledger.data.AccountType.BANK ||
                        accountToInsert.type == com.oryno.piggy_ledger.data.AccountType.CARD ||
                        accountToInsert.type == com.oryno.piggy_ledger.data.AccountType.WALLET)
                ) {
                    val providerOrName = accountToInsert.provider?.takeIf { it.isNotBlank() } ?: accountToInsert.name
                    val domain = getDomainForBank(providerOrName)
                    viewModelScope.launch {
                        val localPath = downloadAndSaveLogo(context, domain)
                        if (localPath != null) {
                            val acc = repository.getAccountById(rowId)
                            if (acc != null) {
                                repository.updateAccount(acc.copy(local_logo_path = localPath))
                            }
                        }
                    }
                }

                onResult?.invoke(Result.success(rowId))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("PiggyLedgerViewModel", "Failed to add account", e)
                onResult?.invoke(Result.failure(e))
            }
        }
    }

    fun updateAccount(account: com.oryno.piggy_ledger.data.Account) {
        viewModelScope.launch {
            repository.updateAccount(account)
            PiggyAnalytics.trackEvent(
                "account_updated",
                mapOf(
                    "account_type" to account.type.name,
                    "provider" to (account.provider ?: ""),
                    "currency" to account.currency
                )
            )
        }
    }

    fun updateAccountEdits(
        accountId: String,
        analyticsType: String,
        analyticsProvider: String?,
        analyticsCurrency: String,
        transform: (com.oryno.piggy_ledger.data.Account) -> com.oryno.piggy_ledger.data.Account
    ) {
        viewModelScope.launch {
            repository.updateAccountEdits(accountId, transform)
            PiggyAnalytics.trackEvent(
                "account_updated",
                mapOf(
                    "account_type" to analyticsType,
                    "provider" to (analyticsProvider ?: ""),
                    "currency" to analyticsCurrency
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
            PiggyAnalytics.trackEvent("account_deleted", mapOf("account_id" to id))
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
        PiggyAnalytics.trackEvent(
            "account_selected",
            mapOf("has_account" to !accountId.isNullOrBlank())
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
            PiggyAnalytics.trackEvent(
                "category_limit_updated",
                mapOf("category" to categoryKey, "removed" to (limit <= 0.0))
            )
        }
    }

    fun setMonthlyBudget(budget: Double) {
        val safeBudget = budget.coerceAtLeast(0.0)
        viewModelScope.launch {
            userPreferences.saveMonthlyBudget(safeBudget)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
        PiggyAnalytics.trackEvent(
            "budget_updated",
            mapOf("has_budget" to (safeBudget > 0.0))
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
            PiggyAnalytics.trackEvent(
                "account_transaction_added",
                mapOf(
                    "account_id" to accountId,
                    "direction" to if (amount >= 0) "income" else "expense",
                    "has_merchant" to merchant.isNotBlank(),
                    "source" to source
                )
            )
            try {
                com.oryno.piggy_ledger.analytics.NotificationAnalytics.checkAndEmitConversion(
                    context,
                    "account_transaction_added"
                )
            } catch (_: Exception) { }
            recordStreakAction()
        }
    }

    fun getTransactionsForGoal(goalId: String): Flow<List<Transaction>> {
        return allTransactions.map { list -> list.filter { it.goalId == goalId } }
    }

    fun setAppCurrency(currencyCode: String) {
        viewModelScope.launch {
            userPreferences.saveAppCurrency(currencyCode)
            PiggyAnalytics.registerSuperProperties(mapOf("app_currency" to currencyCode))
            PiggyAnalytics.updatePersonProperties(mapOf("app_currency" to currencyCode))
            PiggyAnalytics.trackEvent("currency_changed", mapOf("currency" to currencyCode))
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

            PiggyAnalytics.updatePersonProperties(
                mapOf(
                    "personalized_intent" to intent,
                    "personalized_intensity" to intensity,
                    "saving_mode" to savingMode,
                    "has_onboarded" to true
                )
            )
            PiggyAnalytics.registerSuperProperties(
                mapOf(
                    "personalized_intent" to intent,
                    "personalized_intensity" to intensity,
                    "saving_mode" to savingMode
                )
            )
            PiggyAnalytics.trackEvent(
                "onboarding_completed",
                mapOf(
                    "personalized_intent" to intent,
                    "personalized_intensity" to intensity,
                    "saving_mode" to savingMode,
                    "relates_to_loans" to (relatesToLoans?.toString() ?: "unanswered"),
                    "relates_to_accounts" to (relatesToAccounts?.toString() ?: "unanswered"),
                    "relates_to_emergency" to (relatesToEmergency?.toString() ?: "unanswered")
                )
            )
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
                PiggyAnalytics.registerSuperProperties(mapOf("app_language" to langCode))
                PiggyAnalytics.updatePersonProperties(mapOf("app_language" to langCode))
                PiggyAnalytics.trackEvent(
                    "language_selection_completed",
                    mapOf("language" to langCode, "readable_language" to readableLanguage)
                )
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
                PiggyAnalytics.updatePersonProperties(mapOf("hear_about_us_source" to source))
                PiggyAnalytics.trackEvent(
                    "hear_about_us_answered",
                    mapOf("source" to source)
                )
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
            PiggyAnalytics.trackEvent("onboarding_skipped_already_have_account")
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
            PiggyAnalytics.trackEvent(
                "goal_created",
                mapOf("goal_type" to "general", "has_target" to (targetAmount > 0.0), "deadline" to "none")
            )
            recordStreakAction()
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    fun addTransaction(goalId: String, amount: Double, note: String) {
        viewModelScope.launch {
            val goal = goals.value.find { it.id == goalId }
            val previousSaved = if (goal != null && goal.targetAmount > 0.0) {
                allTransactions.value.filter { it.goalId == goalId }.sumOf { it.amount }
            } else {
                0.0
            }
            repository.insertTransaction(
                Transaction(
                    id = UUID.randomUUID().toString(),
                    goalId = goalId,
                    amount = amount,
                    note = note
                )
            )
            if (amount > 0.0 && goal != null && goal.targetAmount > 0.0) {
                val newSaved = previousSaved + amount
                if (previousSaved < goal.targetAmount - 0.0001 && newSaved >= goal.targetAmount - 0.0001) {
                    _pendingAccomplishment.value = AccomplishmentEvent.GoalCompleted(goal.name)
                }
            }
            PiggyAnalytics.trackEvent(
                "goal_transaction_added",
                mapOf(
                    "goal_id" to goalId,
                    "direction" to if (amount >= 0) "deposit" else "withdraw",
                    "has_note" to note.isNotBlank()
                )
            )
            try {
                com.oryno.piggy_ledger.analytics.NotificationAnalytics.checkAndEmitConversion(
                    context,
                    "goal_transaction_added"
                )
            } catch (_: Exception) { }
            recordStreakAction()
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    fun addLoan(loan: Loan) {
        viewModelScope.launch {
            repository.insertLoan(loan)
            PiggyAnalytics.trackEvent(
                "loan_created",
                mapOf(
                    "type" to loan.type.name,
                    "has_deadline" to (loan.deadline != null)
                )
            )
            recordStreakAction()
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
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
            val loan = loans.value.find { it.id == loanId }
            val previousRemaining = if (loan != null && !loan.isPaidOff) {
                val existingPayments = repository.getPaymentsForLoan(loanId).first()
                com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.computeRemainingLoanAmount(loan, existingPayments)
            } else {
                0.0
            }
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
                        if (amount > 0.0 && previousRemaining > 0.0001) {
                            _pendingAccomplishment.value = AccomplishmentEvent.LoanPaidOff(loan.contactName)
                        }
                    }
                }
            } catch (_: Exception) { }
            PiggyAnalytics.trackEvent(
                "loan_payment_added",
                mapOf(
                    "loan_id" to loanId,
                    "has_note" to !note.isNullOrBlank(),
                    "has_account" to !accountId.isNullOrBlank()
                )
            )
            try {
                com.oryno.piggy_ledger.analytics.NotificationAnalytics.checkAndEmitConversion(
                    context,
                    "loan_payment_added"
                )
            } catch (_: Exception) { }
            recordStreakAction()
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    fun deleteLoanPayment(id: String) {
        viewModelScope.launch {
            repository.deleteLoanPayment(id)
            PiggyAnalytics.trackEvent("loan_payment_deleted", mapOf("payment_id" to id))
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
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
            if (targetLoan != null && !targetLoan.isPaidOff) {
                _pendingAccomplishment.value = AccomplishmentEvent.LoanPaidOff(targetLoan.contactName)
            }
            PiggyAnalytics.trackEvent(
                "loan_paid",
                mapOf("loan_id" to id, "has_account" to !accountId.isNullOrBlank())
            )
            try {
                com.oryno.piggy_ledger.analytics.NotificationAnalytics.checkAndEmitConversion(
                    context,
                    "loan_paid"
                )
            } catch (_: Exception) { }
            recordStreakAction()
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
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
            PiggyAnalytics.trackEvent("loan_deleted", mapOf("loan_id" to id))
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    fun deleteGoal(id: String) {
        viewModelScope.launch {
            repository.deleteGoal(id)
            PiggyAnalytics.trackEvent("goal_deleted", mapOf("goal_id" to id))
            com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    val allPendingTransactions: StateFlow<List<com.oryno.piggy_ledger.data.PendingTransaction>> = repository.allPendingTransactions.stateIn(
        viewModelScope, SharingStarted.Eagerly, emptyList()
    )

    private val inFlightPendingResolutions = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun resolvePendingTransaction(pendingId: String, accountId: String) {
        if (!inFlightPendingResolutions.add(pendingId)) return
        viewModelScope.launch {
            try {
                val resolved = repository.resolvePendingTransaction(pendingId, accountId)
                if (resolved) {
                    PiggyAnalytics.trackEvent(
                        "pending_transaction_resolved",
                        mapOf("pending_id" to pendingId, "account_id" to accountId)
                    )
                    recordStreakAction()
                    com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
                    com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
                    com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
                    com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
                }
            } finally {
                inFlightPendingResolutions.remove(pendingId)
            }
        }
    }

    fun deletePendingTransaction(pendingId: String) {
        viewModelScope.launch {
            repository.deletePendingTransaction(pendingId)
            PiggyAnalytics.trackEvent("pending_transaction_deleted", mapOf("pending_id" to pendingId))
        }
    }

    fun updateAccountTransactionCategory(tx: AccountTransaction, newCategoryKey: String) {
        viewModelScope.launch {
            val updated = repository.updateAccountTransactionCategory(tx, newCategoryKey)
            if (updated) {
                PiggyAnalytics.trackEvent(
                    "transaction_category_updated",
                    mapOf("category_key" to newCategoryKey)
                )
            }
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

    private fun hasTrustedProAccess(): Boolean =
        isPremium.value && !com.oryno.piggy_ledger.security.AppIntegrityChecker.isCurrentInstallTampered()

    fun canAddAccount(currentCount: Int): Boolean = hasTrustedProAccess() || currentCount < 2
    fun canAddBudget(): Boolean = hasTrustedProAccess()
    fun canAddGoal(currentCount: Int): Boolean = hasTrustedProAccess() || currentCount < 2
    fun canAddLoan(currentCount: Int): Boolean = hasTrustedProAccess() || currentCount < 15
    fun canAccessFullAnalytics(): Boolean = hasTrustedProAccess()
    fun canExportData(): Boolean = hasTrustedProAccess()
    fun canUseCustomCategories(): Boolean = hasTrustedProAccess()
    fun canSendAiMessage(): Boolean = hasTrustedProAccess() || (aiMessagesCount.value < 3)

    private val _paywallTrigger = MutableStateFlow<PaywallTrigger?>(null)
    val paywallTrigger: StateFlow<PaywallTrigger?> = _paywallTrigger.asStateFlow()

    private val _showSubscriptionCelebration = MutableStateFlow(false)
    val showSubscriptionCelebration: StateFlow<Boolean> = _showSubscriptionCelebration.asStateFlow()

    fun triggerSubscriptionCelebration() {
        _showSubscriptionCelebration.value = true
    }

    fun consumeSubscriptionCelebration() {
        _showSubscriptionCelebration.value = false
    }

    fun openPaywall(
        startFeatureId: String,
        reason: PaywallReason,
        limitContext: String? = null
    ) {
        PiggyAnalytics.trackPaywallEvent(
            event = "paywall_trigger_opened",
            source = "telegram_sheet",
            extra = mapOf(
                "feature_id" to startFeatureId,
                "reason" to reason.name,
                "has_limit_context" to !limitContext.isNullOrBlank()
            )
        )
        _paywallTrigger.value = PaywallTrigger(
            startFeatureId = startFeatureId,
            reason = reason,
            limitContext = limitContext
        )
    }

    fun dismissPaywall() {
        _paywallTrigger.value?.let { trigger ->
            PiggyAnalytics.trackPaywallEvent(
                event = "paywall_dismissed",
                source = "telegram_sheet",
                extra = mapOf("feature_id" to trigger.startFeatureId, "reason" to trigger.reason.name)
            )
        }
        _paywallTrigger.value = null
    }

    private val _isPrivacyModeEnabled = MutableStateFlow<Boolean>(false)
    val isPrivacyModeEnabled: StateFlow<Boolean> = _isPrivacyModeEnabled.asStateFlow()

    fun togglePrivacyMode(context: Context) {
        if (!_isPrivacyModeEnabled.value) {
            _isPrivacyModeEnabled.value = true
            PiggyAnalytics.registerSuperProperties(mapOf("privacy_mode_enabled" to true))
            PiggyAnalytics.trackEvent("privacy_mode_toggled", mapOf("enabled" to true))
            viewModelScope.launch {
                userPreferences.savePrivacyModeEnabled(true)
                com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
            }
        } else {
            BiometricHelper.authenticateToUnhide(
                context = context,
                onSuccess = {
                    _isPrivacyModeEnabled.value = false
                    PiggyAnalytics.registerSuperProperties(mapOf("privacy_mode_enabled" to false))
                    PiggyAnalytics.trackEvent("privacy_mode_toggled", mapOf("enabled" to false))
                    viewModelScope.launch {
                        userPreferences.savePrivacyModeEnabled(false)
                        com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
                        com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
                        com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
                    }
                },
                onError = { err ->
                    PiggyAnalytics.trackEvent("privacy_mode_unhide_failed")
                    android.widget.Toast.makeText(
                        context,
                        err.ifBlank { "Authentication required to unhide numbers" },
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            streakPrefs.unregisterOnSharedPreferenceChangeListener(streakPrefsListener)
        } catch (_: Exception) {}
    }
}
