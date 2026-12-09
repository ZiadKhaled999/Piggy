package com.oryno.piggy_ledger.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class PiggyLedgerRepository(private val dao: PiggyLedgerDao, private val context: android.content.Context) {

    private fun triggerSync() {
        // Single trigger only — delegates to SyncWorker.scheduleOneTime (piggy-sync,
        // APPEND_OR_REPLACE, CONNECTED) plus immediate coalesced sync when online.
        com.oryno.piggy_ledger.service.SyncWorker.scheduleOneTime(context)
    }

    fun notifyExternalWriteAndSync() {
        triggerSync()
    }

    val allGoals: Flow<List<Goal>> = dao.getAllGoals()
    val allLoans: Flow<List<Loan>> = dao.getAllLoans()
    val allTransactions: Flow<List<Transaction>> = dao.getAllTransactionsFlow()
    val allAccounts: Flow<List<Account>> = dao.getAllAccounts()
    val includedAccounts: Flow<List<Account>> = dao.getIncludedAccounts()
    val allSubscriptions: Flow<List<SubscriptionEntity>> = dao.getAllSubscriptionsFlow()
    val allJournalEntries: Flow<List<JournalEntryEntity>> = dao.getAllJournalEntriesFlow()

    suspend fun getPendingUploadCount(): Int = dao.getTotalUnsyncedCount()

    fun getGoalById(id: String) = dao.getGoalById(id)
    fun getTransactionsForGoal(id: String) = dao.getTransactionsForGoal(id)
    
    suspend fun getAccountById(id: String) = dao.getAccountById(id)
    fun getTransactionsForAccount(id: String) = dao.getTransactionsForAccount(id)
    fun getAllAccountTransactions() = dao.getAllAccountTransactions()

    suspend fun insertGoal(goal: Goal) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        val updatedGoal = if (goal.userId.isBlank()) goal.copy(userId = userId) else goal
        dao.insertGoal(updatedGoal)
        triggerSync()
    }
    suspend fun insertTransaction(transaction: Transaction) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        val updatedTransaction = if (transaction.userId.isBlank()) transaction.copy(userId = userId) else transaction
        dao.insertTransaction(updatedTransaction)
        triggerSync()
    }
    
    suspend fun insertLoan(loan: Loan) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        val updatedLoan = if (loan.userId.isBlank()) loan.copy(userId = userId) else loan
        dao.insertLoanWithAccountEffect(updatedLoan)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        triggerSync()
    }
    val allLoanPayments: Flow<List<LoanPayment>> = dao.getAllLoanPaymentsFlow()
    fun getPaymentsForLoan(loanId: String) = dao.getPaymentsForLoan(loanId)
    suspend fun insertLoanPayment(payment: LoanPayment, accountId: String? = null) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        val updatedPayment = if (payment.userId.isBlank()) payment.copy(userId = userId) else payment
        dao.insertLoanPaymentWithAccountEffect(updatedPayment, accountId)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        triggerSync()
    }
    suspend fun deleteLoanPayment(id: String) {
        dao.deleteLoanPaymentWithAccountEffect(id)
        triggerSync()
    }
    
    suspend fun insertAccount(account: Account) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        val updatedAccount = if (account.userId.isBlank()) account.copy(userId = userId) else account
        dao.insertAccount(updatedAccount)
        triggerSync()
    }
    suspend fun updateAccount(account: Account) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        // FIX(sync): bump updatedAt so last-writer-wins compares the edit time,
        // not the row's creation time.
        val now = System.currentTimeMillis()
        val updatedAccount = if (account.userId.isBlank()) account.copy(userId = userId, isSynced = false, updatedAt = now) else account.copy(isSynced = false, updatedAt = now)
        dao.updateAccount(updatedAccount)
        triggerSync()
    }
    suspend fun deleteAccount(id: String) {
        dao.softDeleteAccountAndDetach(id)
        triggerSync()
    }
    suspend fun insertAccountTransaction(transaction: AccountTransaction) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        val updatedTransaction = if (transaction.userId.isBlank()) transaction.copy(userId = userId) else transaction
        dao.insertAccountTransaction(updatedTransaction)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        triggerSync()
    }
    suspend fun insertAccountTransactionWithBalanceEffect(transaction: AccountTransaction) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        val updatedTransaction = if (transaction.userId.isBlank()) transaction.copy(userId = userId) else transaction
        dao.insertAccountTransactionWithBalanceEffect(updatedTransaction)
        com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        triggerSync()
    }
    suspend fun markLoanAsPaid(id: String, accountId: String? = null) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        dao.markLoanAsPaidWithAccountEffect(id, accountId, userIdFallback = userId)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        triggerSync()
    }
    suspend fun deleteLoan(id: String) {
        dao.deleteLoanWithAccountEffect(id)
        triggerSync()
    }

    suspend fun deleteGoal(id: String) {
        dao.deleteTransactionsForGoal(id)
        dao.deleteGoalById(id)
        triggerSync()
    }

    suspend fun getFullBackup(streakDates: Set<String>): BackupData {
        return BackupData(
            goals = dao.getAllGoalsSync(),
            transactions = dao.getAllTransactions(),
            loans = dao.getAllLoansSync(),
            loanPayments = dao.getAllLoanPaymentsSync(),
            streakDates = streakDates
        )
    }


    suspend fun getFullDatabaseBackup(streakDates: Set<String>): FullBackupData {
        return FullBackupData(
            goals = dao.getAllGoalsSync(),
            transactions = dao.getAllTransactions(),
            loans = dao.getAllLoansSync(),
            loanPayments = dao.getAllLoanPaymentsSync(),
            accounts = dao.getAllAccountsSync(),
            accountTransactions = dao.getAllAccountTransactionsSync(),
            pendingTransactions = dao.getAllPendingTransactionsSync(),
            streakDates = streakDates,
            assets = dao.getAllAssetsSyncFull(),
            subscriptions = dao.getAllSubscriptionsSyncFull(),
            journalEntries = dao.getAllJournalEntriesSync(),
            postings = dao.getAllPostingsSync()
        )
    }

    suspend fun restoreFullBackup(backup: FullBackupData) {
        val activeUserId = try {
            com.clerk.api.Clerk.userFlow.value?.id
        } catch (_: Throwable) {
            null
        } ?: "local_user"
        val now = System.currentTimeMillis()
        val systemTemplateIds = setOf(
            SystemAccountsHelper.SYS_UNCAT_EXPENSE_ID,
            SystemAccountsHelper.SYS_UNCAT_INCOME_ID,
            SystemAccountsHelper.SYS_OPENING_BALANCE_ID
        )

        if (backup.goals.isNotEmpty()) {
            dao.insertGoals(backup.goals.map { it.copy(userId = activeUserId, updatedAt = now, isSynced = false) })
        }
        if (backup.transactions.isNotEmpty()) {
            dao.insertTransactions(backup.transactions.map { it.copy(userId = activeUserId, updatedAt = now, isSynced = false) })
        }
        if (backup.loans.isNotEmpty()) {
            dao.insertLoans(backup.loans.map { it.copy(userId = activeUserId, updatedAt = now, isSynced = false) })
        }
        if (backup.loanPayments.isNotEmpty()) {
            dao.insertLoanPayments(backup.loanPayments.map { it.copy(userId = activeUserId, updatedAt = now, isSynced = false) })
        }
        if (backup.accounts.isNotEmpty()) {
            dao.insertAccounts(backup.accounts.map { acc ->
                if (acc.id in systemTemplateIds) {
                    acc.copy(userId = "", isSystemAccount = true, isSynced = true)
                } else {
                    acc.copy(userId = activeUserId, updatedAt = now, isSynced = false)
                }
            })
        }
        if (backup.accountTransactions.isNotEmpty()) {
            dao.insertAccountTransactions(backup.accountTransactions.map { it.copy(userId = activeUserId, updatedAt = now, isSynced = false) })
        }
        if (backup.pendingTransactions.isNotEmpty()) {
            dao.insertPendingTransactions(backup.pendingTransactions.map { it.copy(userId = activeUserId, updatedAt = now, isSynced = false) })
        }
        if (backup.assets.isNotEmpty()) {
            dao.insertAssets(backup.assets.map { it.copy(userId = activeUserId, updatedAt = now, isSynced = false) })
        }
        if (backup.subscriptions.isNotEmpty()) {
            dao.insertSubscriptions(backup.subscriptions.map { it.copy(userId = activeUserId, updatedAt = now, isSynced = false) })
        }
        if (backup.journalEntries.isNotEmpty()) {
            dao.insertJournalEntries(backup.journalEntries.map { it.copy(userId = activeUserId, updatedAt = now, isSynced = false) })
        }
        if (backup.postings.isNotEmpty()) {
            dao.insertPostings(backup.postings.map { it.copy(userId = activeUserId, updatedAt = now, isSynced = false) })
        }
        if (backup.streakDates.isNotEmpty()) {
            val currentDates = StreakManager.getActionDates(context)
            val mergedDates = currentDates.toMutableSet().apply { addAll(backup.streakDates) }
            StreakManager.setActionDates(context, mergedDates)
        }
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
        triggerSync()
    }


    val allPendingTransactions: Flow<List<PendingTransaction>> = dao.getAllPendingTransactionsFlow()
    suspend fun insertPendingTransaction(transaction: PendingTransaction) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        val updatedTransaction = if (transaction.userId.isBlank()) transaction.copy(userId = userId) else transaction
        dao.insertPendingTransaction(updatedTransaction)
        triggerSync()
    }
    suspend fun deletePendingTransaction(id: String) {
        dao.deletePendingTransactionById(id)
        triggerSync()
    }
    suspend fun resolvePendingTransaction(pendingId: String, accountId: String) { dao.resolvePendingTransaction(pendingId, accountId); triggerSync() }
    suspend fun clearPendingReviewFlag(id: String) { dao.clearPendingReviewFlag(id); triggerSync() }

    suspend fun saveOnboardingAnswer(key: String, value: String) {
        val now = System.currentTimeMillis()
        // FIX(sync): stable id per key. Timestamp ids created a new row per save
        // so duplicates accumulated locally and remotely; reuse the newest row's
        // id (upsert) and tombstone any older duplicates for the same key.
        val existing = dao.getOnboardingAnswersByKey(key)
        val activeUserId = com.clerk.api.Clerk.userFlow.value?.id ?: existing.firstOrNull()?.userId
        val keepId = existing.firstOrNull()?.id
            ?: "${now}_${OnboardingAnswerFormatter.sanitizeIdSlug(key)}_${java.util.UUID.randomUUID().toString().take(6)}"
        val answer = OnboardingAnswer(
            id = keepId,
            userId = activeUserId,
            key = key,
            value = value,
            createdAt = existing.firstOrNull()?.createdAt ?: now,
            updatedAt = now,
            isSynced = false,
            is_deleted = false
        )
        dao.insertOnboardingAnswer(answer)
        for (dup in existing.drop(1)) {
            if (!dup.is_deleted) {
                try { dao.deleteOnboardingAnswerById(dup.id, now) } catch (_e: Exception) {}
            }
        }
        triggerSync()
    }

    suspend fun saveOnboardingAnswers(answers: Map<String, String>) {
        val now = System.currentTimeMillis()
        val clerkUserId = com.clerk.api.Clerk.userFlow.value?.id
        for ((k, v) in answers) {
            val existing = dao.getOnboardingAnswersByKey(k)
            val keepId = existing.firstOrNull()?.id
                ?: "${now}_${OnboardingAnswerFormatter.sanitizeIdSlug(k)}_${java.util.UUID.randomUUID().toString().take(6)}"
            dao.insertOnboardingAnswer(
                OnboardingAnswer(
                    id = keepId,
                    userId = clerkUserId ?: existing.firstOrNull()?.userId,
                    key = k,
                    value = v,
                    createdAt = existing.firstOrNull()?.createdAt ?: now,
                    updatedAt = now,
                    isSynced = false,
                    is_deleted = false
                )
            )
            for (dup in existing.drop(1)) {
                if (!dup.is_deleted) {
                    try { dao.deleteOnboardingAnswerById(dup.id, now) } catch (_e: Exception) {}
                }
            }
        }
        triggerSync()
    }

    suspend fun ensureSystemAccountsCreated() {
        SystemAccountsHelper.ensureSystemAccountsCreated(dao)
    }

    suspend fun insertSubscription(subscription: SubscriptionEntity) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        val updated = if (subscription.userId.isBlank()) subscription.copy(userId = userId) else subscription
        dao.insertSubscription(updated)
        triggerSync()
    }

    suspend fun updateSubscription(subscription: SubscriptionEntity) {
        val user = com.clerk.api.Clerk.userFlow.value
        val userId = user?.id ?: "local_user"
        val now = System.currentTimeMillis()
        val updated = subscription.copy(userId = userId, isSynced = false, updatedAt = now)
        dao.updateSubscription(updated)
        triggerSync()
    }

    suspend fun deleteSubscription(id: String) {
        dao.deleteSubscriptionById(id)
        triggerSync()
    }
}
