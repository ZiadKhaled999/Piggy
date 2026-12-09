package com.oryno.piggy_ledger.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PiggyLedgerDao {

    @Query("SELECT * FROM goals WHERE isSynced = 0")
    suspend fun getUnsyncedGoals(): List<Goal>

    @Query("SELECT * FROM transactions WHERE isSynced = 0")
    suspend fun getUnsyncedTransactions(): List<Transaction>

    @Query("SELECT * FROM loans WHERE isSynced = 0")
    suspend fun getUnsyncedLoans(): List<Loan>

    @Query("SELECT * FROM loan_payments WHERE isSynced = 0")
    suspend fun getUnsyncedLoanPayments(): List<LoanPayment>

    @Query("SELECT * FROM accounts WHERE isSynced = 0 AND NOT (isSystemAccount = 1 AND id IN ('SYS_UNCAT_EXPENSE', 'SYS_UNCAT_INCOME', 'SYS_OPENING_BALANCE'))")
    suspend fun getUnsyncedAccounts(): List<Account>

    @Query("SELECT * FROM account_transactions WHERE isSynced = 0")
    suspend fun getUnsyncedAccountTransactions(): List<AccountTransaction>

    @Query("SELECT * FROM pending_transactions WHERE isSynced = 0")
    suspend fun getUnsyncedPendingTransactions(): List<PendingTransaction>

    @Query("SELECT * FROM user_preferences WHERE isSynced = 0")
    suspend fun getUnsyncedUserPreferences(): List<UserPreferencesEntity>

    @Query("SELECT * FROM streak_dates WHERE isSynced = 0")
    suspend fun getUnsyncedStreakDates(): List<StreakDateEntity>

    @Query("SELECT * FROM ai_conversations WHERE isSynced = 0")
    suspend fun getUnsyncedAiConversations(): List<AiConversation>

    @Query("SELECT * FROM ai_chat_messages WHERE isSynced = 0")
    suspend fun getUnsyncedAiChatMessages(): List<AiChatMessage>

    @Query("SELECT * FROM onboarding_answers WHERE isSynced = 0")
    suspend fun getUnsyncedOnboardingAnswers(): List<OnboardingAnswer>

    suspend fun getUnsyncedCountByTable(): Map<String, Int> {
        val counts = linkedMapOf<String, Int>()
        fun putIfNonZero(name: String, size: Int) {
            if (size > 0) counts[name] = size
        }
        putIfNonZero("onboarding_answers", getUnsyncedOnboardingAnswers().size)
        putIfNonZero("user_preferences", getUnsyncedUserPreferences().size)
        putIfNonZero("streak_dates", getUnsyncedStreakDates().size)
        putIfNonZero("goals", getUnsyncedGoals().size)
        putIfNonZero("accounts", getUnsyncedAccounts().size)
        putIfNonZero("loans", getUnsyncedLoans().size)
        putIfNonZero("assets", getUnsyncedAssets().size)
        putIfNonZero("subscriptions", getUnsyncedSubscriptions().size)
        putIfNonZero("journal_entries", getUnsyncedJournalEntries().size)
        putIfNonZero("transactions", getUnsyncedTransactions().size)
        putIfNonZero("loan_payments", getUnsyncedLoanPayments().size)
        putIfNonZero("account_transactions", getUnsyncedAccountTransactions().size)
        putIfNonZero("pending_transactions", getUnsyncedPendingTransactions().size)
        putIfNonZero("postings", getUnsyncedPostings().size)
        putIfNonZero("ai_conversations", getUnsyncedAiConversations().size)
        putIfNonZero("ai_chat_messages", getUnsyncedAiChatMessages().size)
        return counts
    }

    suspend fun getTotalUnsyncedCount(): Int {
        return getUnsyncedCountByTable().values.sum()
    }

    @Query("SELECT * FROM goals WHERE is_deleted = 0 ORDER BY createdAt DESC")
    fun getAllGoals(): Flow<List<Goal>>

    @Query("SELECT * FROM goals WHERE id = :id AND is_deleted = 0")
    fun getGoalById(id: String): Flow<Goal?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: Goal)

    @Query("SELECT * FROM transactions WHERE goalId = :goalId AND is_deleted = 0 ORDER BY timestamp DESC")
    fun getTransactionsForGoal(goalId: String): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE is_deleted = 0 ORDER BY timestamp DESC")
    fun getAllTransactionsFlow(): Flow<List<Transaction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: Transaction)

    @Query("SELECT * FROM loans WHERE is_deleted = 0 ORDER BY isPaidOff ASC, timestamp DESC")
    fun getAllLoans(): Flow<List<Loan>>

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun getLoanById(id: String): Loan?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoan(loan: Loan)
    
    @Update
    suspend fun updateLoan(loan: Loan)

    @Query("SELECT * FROM loan_payments WHERE loanId = :loanId AND is_deleted = 0 ORDER BY timestamp DESC")
    fun getPaymentsForLoan(loanId: String): Flow<List<LoanPayment>>

    @Query("SELECT * FROM loan_payments WHERE loanId = :loanId AND is_deleted = 0 ORDER BY timestamp DESC")
    suspend fun getPaymentsForLoanSync(loanId: String): List<LoanPayment>

    @Query("SELECT * FROM account_transactions WHERE reference = :reference AND is_deleted = 0")
    suspend fun getActiveAccountTransactionsByReference(reference: String): List<AccountTransaction>

    @Query("UPDATE account_transactions SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deleteAccountTransactionById(id: String, updatedAt: Long = System.currentTimeMillis())

    @androidx.room.Transaction
    suspend fun insertLoanWithAccountEffect(loan: Loan) {
        insertLoan(loan)
        val linkedAccountId = loan.accountId?.takeIf { it.isNotBlank() } ?: return
        val signedAmount = LoanAccountLedgerHelper.computeLoanCreationSignedAmount(loan.type, loan.amount)
        LoanAccountLedgerHelper.applyAccountBalanceEffect(
            dao = this,
            accountId = linkedAccountId,
            signedAmount = signedAmount,
            merchant = LoanAccountLedgerHelper.buildLoanCreationMerchant(loan),
            timestamp = loan.timestamp,
            userId = loan.userId,
            reference = LoanAccountLedgerHelper.loanReference(loan.id)
        )
    }

    @androidx.room.Transaction
    suspend fun insertLoanPaymentWithAccountEffect(payment: LoanPayment, accountId: String?) {
        insertLoanPayment(payment)
        val loan = getLoanById(payment.loanId) ?: return
        val now = System.currentTimeMillis()
        val totalPaid = getPaymentsForLoanSync(loan.id).sumOf { it.amount }
        if (!loan.isPaidOff && totalPaid >= loan.amount - 0.0001) {
            updateLoan(loan.copy(isPaidOff = true, isSynced = false, updatedAt = now))
        }
        val targetAccountId = accountId?.takeIf { it.isNotBlank() } ?: return
        val signedAmount = LoanAccountLedgerHelper.computeLoanPaymentSignedAmount(loan.type, payment.amount)
        LoanAccountLedgerHelper.applyAccountBalanceEffect(
            dao = this,
            accountId = targetAccountId,
            signedAmount = signedAmount,
            merchant = LoanAccountLedgerHelper.buildLoanPaymentMerchant(loan, payment.note),
            timestamp = payment.timestamp,
            userId = payment.userId,
            reference = LoanAccountLedgerHelper.loanPaymentReference(payment.id)
        )
    }

    @androidx.room.Transaction
    suspend fun markLoanAsPaidWithAccountEffect(
        loanId: String,
        accountId: String?,
        userIdFallback: String = "local_user"
    ) {
        val loan = getLoanById(loanId) ?: return
        if (loan.isPaidOff) return
        val now = System.currentTimeMillis()
        val existingPayments = getPaymentsForLoanSync(loanId)
        val paidSoFar = existingPayments.sumOf { it.amount }
        val remaining = (loan.amount - paidSoFar).coerceAtLeast(0.0)

        updateLoan(
            loan.copy(
                isPaidOff = true,
                isSynced = false,
                updatedAt = now
            )
        )

        if (remaining > 0.0001) {
            val resolvedUserId = loan.userId.ifBlank { userIdFallback }
            val finalPayment = LoanPayment(
                loanId = loan.id,
                userId = resolvedUserId,
                amount = remaining,
                timestamp = now,
                note = "Final payoff",
                createdAt = now,
                updatedAt = now,
                isSynced = false,
                is_deleted = false
            )
            insertLoanPayment(finalPayment)
            val targetAccountId = accountId?.takeIf { it.isNotBlank() }
            if (targetAccountId != null) {
                val signedAmount = LoanAccountLedgerHelper.computeLoanPaymentSignedAmount(loan.type, remaining)
                LoanAccountLedgerHelper.applyAccountBalanceEffect(
                    dao = this,
                    accountId = targetAccountId,
                    signedAmount = signedAmount,
                    merchant = LoanAccountLedgerHelper.buildLoanPaymentMerchant(loan, finalPayment.note),
                    timestamp = now,
                    userId = resolvedUserId,
                    reference = LoanAccountLedgerHelper.loanPaymentReference(finalPayment.id)
                )
            }
        }
    }

    @androidx.room.Transaction
    suspend fun deleteLoanPaymentWithAccountEffect(paymentId: String) {
        LoanAccountLedgerHelper.reverseTransactionsByReference(
            dao = this,
            reference = LoanAccountLedgerHelper.loanPaymentReference(paymentId)
        )
        deleteLoanPaymentById(paymentId)
    }

    @androidx.room.Transaction
    suspend fun deleteLoanWithAccountEffect(loanId: String) {
        val payments = getPaymentsForLoanSync(loanId)
        payments.forEach { payment ->
            LoanAccountLedgerHelper.reverseTransactionsByReference(
                dao = this,
                reference = LoanAccountLedgerHelper.loanPaymentReference(payment.id)
            )
        }
        LoanAccountLedgerHelper.reverseTransactionsByReference(
            dao = this,
            reference = LoanAccountLedgerHelper.loanReference(loanId)
        )
        deleteLoanPaymentsForLoan(loanId)
        deleteLoanById(loanId)
    }

    @Query("SELECT * FROM loan_payments WHERE is_deleted = 0 ORDER BY timestamp DESC")
    fun getAllLoanPaymentsFlow(): Flow<List<LoanPayment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoanPayment(payment: LoanPayment)

    @Query("SELECT * FROM loan_payments WHERE id = :id")
    suspend fun getLoanPaymentById(id: String): LoanPayment?

    @Query("UPDATE loan_payments SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deleteLoanPaymentById(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE loan_payments SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE loanId = :loanId")
    suspend fun deleteLoanPaymentsForLoan(loanId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM loan_payments")
    suspend fun getAllLoanPaymentsSync(): List<LoanPayment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoanPayments(payments: List<LoanPayment>)

    @Query("DELETE FROM loan_payments")
    suspend fun clearLoanPayments()

    @Query("UPDATE loans SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deleteLoanById(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM accounts WHERE is_deleted = 0 ORDER BY name ASC")
    fun getAllAccounts(): Flow<List<Account>>

    @Query("SELECT * FROM accounts WHERE exclude_from_all = 0 AND is_deleted = 0 ORDER BY name ASC")
    fun getIncludedAccounts(): Flow<List<Account>>

    @Query("SELECT * FROM accounts WHERE id = :id AND is_deleted = 0")
    suspend fun getAccountById(id: String): Account?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: Account)

    @Update
    suspend fun updateAccount(account: Account)

    @Query("UPDATE accounts SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deleteAccountById(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE account_transactions SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE account_id = :accountId")
    suspend fun deleteTransactionsForAccount(accountId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM account_transactions WHERE account_id = :accountId AND is_deleted = 0 ORDER BY timestamp DESC")
    fun getTransactionsForAccount(accountId: String): Flow<List<AccountTransaction>>

    @Query("SELECT * FROM account_transactions WHERE is_deleted = 0 ORDER BY timestamp DESC")
    fun getAllAccountTransactions(): Flow<List<AccountTransaction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccountTransaction(transaction: AccountTransaction)

    @Query("UPDATE subscriptions SET accountId = NULL, autoDebit = 0, isSynced = 0, updatedAt = :updatedAt WHERE accountId = :accountId AND is_deleted = 0")
    suspend fun detachSubscriptionsFromAccount(accountId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE loans SET accountId = NULL, isSynced = 0, updatedAt = :updatedAt WHERE accountId = :accountId AND is_deleted = 0")
    suspend fun detachLoansFromAccount(accountId: String, updatedAt: Long = System.currentTimeMillis())

    @androidx.room.Transaction
    suspend fun softDeleteAccountAndDetach(accountId: String, updatedAt: Long = System.currentTimeMillis()) {
        deleteTransactionsForAccount(accountId, updatedAt)
        detachSubscriptionsFromAccount(accountId, updatedAt)
        detachLoansFromAccount(accountId, updatedAt)
        deleteAccountById(accountId, updatedAt)
    }

    @androidx.room.Transaction
    suspend fun insertAccountTransactionWithBalanceEffect(transaction: AccountTransaction) {
        insertAccountTransaction(transaction)
        val account = getAccountById(transaction.account_id) ?: return
        val now = System.currentTimeMillis()
        val newBalance = account.current_balance + transaction.amount
        val newAvailable = if (account.type == AccountType.CARD && account.available_credit != null) {
            account.available_credit + transaction.amount
        } else {
            account.available_credit
        }
        updateAccount(
            account.copy(
                current_balance = newBalance,
                available_credit = newAvailable,
                isSynced = false,
                updatedAt = now
            )
        )
    }

    @androidx.room.Transaction
    suspend fun executeAtomicTransfer(
        journalEntry: JournalEntryEntity,
        postings: List<PostingEntity>,
        updatedFromAccount: Account,
        updatedToAccount: Account
    ) {
        insertJournalEntry(journalEntry)
        insertPostings(postings)
        updateAccount(updatedFromAccount)
        updateAccount(updatedToAccount)
    }

    @androidx.room.Transaction
    suspend fun executeSubscriptionPayment(
        subscriptionId: String,
        targetAccountId: String,
        cycleRenewalTs: Long,
        amountInAccountCurrency: Double,
        amountInSubCurrency: Double,
        nextRenewalDate: Long,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        val sub = getSubscriptionByIdSync(subscriptionId) ?: return false
        if (sub.is_deleted || !sub.isActive || !sub.status.equals("ACTIVE", ignoreCase = true)) return false
        val account = getAccountById(targetAccountId) ?: return false

        val idempotencyRef = "sub:${sub.id}:$cycleRenewalTs"
        if (getActiveAccountTransactionsByReference(idempotencyRef).isNotEmpty()) {
            // Cycle already recorded; ensure renewal date is at least advanced
            if (sub.nextRenewalDate < nextRenewalDate) {
                updateSubscription(
                    sub.copy(
                        accountId = targetAccountId,
                        nextRenewalDate = nextRenewalDate,
                        hasFreeTrial = false,
                        isSynced = false,
                        updatedAt = now
                    )
                )
            }
            return false
        }

        val resolvedUserId = sub.userId.ifBlank { account.userId.ifBlank { "local_user" } }
        val tx = AccountTransaction(
            userId = resolvedUserId,
            account_id = targetAccountId,
            amount = -kotlin.math.abs(amountInAccountCurrency),
            merchant = "${sub.category}|${sub.name} (Subscription)",
            source = "SUBSCRIPTION",
            reference = idempotencyRef,
            timestamp = now,
            createdAt = now,
            updatedAt = now
        )
        insertAccountTransaction(tx)

        val absCharge = kotlin.math.abs(amountInAccountCurrency)
        val newBalance = account.current_balance - absCharge
        val newCredit = if (account.type == AccountType.CARD && account.available_credit != null) {
            account.available_credit - absCharge
        } else {
            account.available_credit
        }
        updateAccount(
            account.copy(
                current_balance = newBalance,
                available_credit = newCredit,
                isSynced = false,
                updatedAt = now
            )
        )

        updateSubscription(
            sub.copy(
                accountId = targetAccountId,
                nextRenewalDate = nextRenewalDate,
                hasFreeTrial = false,
                totalPaidCount = sub.totalPaidCount + 1,
                totalSpent = sub.totalSpent + kotlin.math.abs(amountInSubCurrency),
                isSynced = false,
                updatedAt = now
            )
        )
        return true
    }

    @androidx.room.Transaction
    suspend fun executeAssetAcquisition(
        asset: AssetEntity,
        journalEntry: JournalEntryEntity,
        postings: List<PostingEntity>,
        updatedFundingAccount: Account?
    ) {
        insertJournalEntry(journalEntry)
        insertPostings(postings)
        if (updatedFundingAccount != null) {
            updateAccount(updatedFundingAccount)
        }
        insertAsset(asset)
    }

    @androidx.room.Transaction
    suspend fun executeAssetSale(
        assetId: String,
        updatedAsset: AssetEntity?,
        deleteAsset: Boolean,
        journalEntry: JournalEntryEntity,
        postings: List<PostingEntity>,
        updatedDestinationAccount: Account,
        now: Long = System.currentTimeMillis()
    ) {
        insertJournalEntry(journalEntry)
        insertPostings(postings)
        updateAccount(updatedDestinationAccount)
        if (deleteAsset) {
            deleteAssetById(assetId, updatedAt = now)
        } else if (updatedAsset != null) {
            updateAsset(updatedAsset)
        }
    }

    @androidx.room.Transaction
    suspend fun processSmsTransaction(
        accountId: String,
        amount: Double,
        merchant: String,
        applyInstaPayFee: Boolean,
        isIncome: Boolean = false,
        source: String = "AUTOMATIC_SMS",
        sourceKey: String? = null,
        reference: String? = null,
        userId: String? = null
    ): String? {
        val account = getAccountById(accountId) ?: return null
        val now = System.currentTimeMillis()
        val resolvedUserId = userId?.takeIf { it.isNotBlank() }
            ?: account.userId.takeIf { it.isNotBlank() }
            ?: "local_user"

        var finalAmount = amount
        if (!isIncome && applyInstaPayFee) {
            val fee = minOf(amount * 0.001, 20.0)
            finalAmount += fee
        }
        val signedAmount = if (isIncome) finalAmount else -finalAmount

        val newTransaction = AccountTransaction(
            userId = resolvedUserId,
            account_id = accountId,
            amount = signedAmount,
            merchant = merchant,
            source = source,
            sourceKey = sourceKey,
            reference = reference,
            createdAt = now,
            updatedAt = now
        )
        insertAccountTransaction(newTransaction)

        val newBalance = account.current_balance + signedAmount
        var newAvailableCredit = account.available_credit
        if (account.type == AccountType.CARD && newAvailableCredit != null) {
            newAvailableCredit += signedAmount
        }
        updateAccount(
            account.copy(
                current_balance = newBalance,
                available_credit = newAvailableCredit,
                isSynced = false,
                updatedAt = now
            )
        )
        return newTransaction.id
    }


    @Query("UPDATE goals SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deleteGoalById(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE transactions SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE goalId = :goalId")
    suspend fun deleteTransactionsForGoal(goalId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactions(): List<Transaction>

    @Query("SELECT * FROM transactions WHERE is_deleted = 0 ORDER BY timestamp DESC")
    suspend fun getActiveTransactionsSync(): List<Transaction>

    @Query("SELECT * FROM goals")
    suspend fun getAllGoalsSync(): List<Goal>

    @Query("SELECT * FROM goals WHERE is_deleted = 0 ORDER BY createdAt DESC")
    suspend fun getActiveGoalsSync(): List<Goal>

    @Query("SELECT * FROM accounts")
    suspend fun getAllAccountsSync(): List<Account>

    @Query("SELECT * FROM accounts WHERE is_deleted = 0")
    suspend fun getActiveAccountsSync(): List<Account>

    @Query("SELECT * FROM loans")
    suspend fun getAllLoansSync(): List<Loan>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoals(goals: List<Goal>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<Transaction>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoans(loans: List<Loan>)

    @Query("DELETE FROM goals")
    suspend fun clearGoals()

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM loans")
    suspend fun clearLoans()

    @Query("SELECT * FROM account_transactions")
    suspend fun getAllAccountTransactionsSync(): List<AccountTransaction>

    @Query("SELECT * FROM pending_transactions")
    suspend fun getAllPendingTransactionsSync(): List<PendingTransaction>

    @Query("DELETE FROM accounts")
    suspend fun clearAccounts()

    @Query("DELETE FROM account_transactions")
    suspend fun clearAccountTransactions()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<Account>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccountTransactions(transactions: List<AccountTransaction>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingTransactions(transactions: List<PendingTransaction>)

    @Query("SELECT * FROM pending_transactions WHERE is_deleted = 0 ORDER BY timestamp DESC")
    fun getAllPendingTransactionsFlow(): Flow<List<PendingTransaction>>

    @Query("SELECT * FROM pending_transactions WHERE id = :id")
    suspend fun getPendingTransactionById(id: String): PendingTransaction?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingTransaction(transaction: PendingTransaction)

    @Query("""
        SELECT id, 'account_transactions' AS table_name, amount,
               CASE WHEN amount > 0 THEN 1 ELSE 0 END AS is_income,
               merchant, timestamp, source, sourceKey, reference,
               merchant AS rawText
        FROM account_transactions
        WHERE timestamp >= :since AND is_deleted = 0
        UNION ALL
        SELECT id, 'pending_transactions' AS table_name, amount,
               CASE WHEN amount > 0 THEN 1 ELSE 0 END AS is_income,
               merchant, timestamp, source, sourceKey, reference,
               raw_sms_body AS rawText
        FROM pending_transactions
        WHERE timestamp >= :since AND is_deleted = 0
    """)
    suspend fun getRecentRowsForDedup(since: Long): List<RecentRow>

    @Query("""
        UPDATE pending_transactions
        SET needsReview = 1, duplicateGroupId = :groupId, isSynced = 0, updatedAt = :updatedAt
        WHERE id = :id
    """)
    suspend fun flagPendingDuplicate(id: String, groupId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("""
        UPDATE account_transactions
        SET needsReview = 1, duplicateGroupId = :groupId, isSynced = 0, updatedAt = :updatedAt
        WHERE id = :id
    """)
    suspend fun flagAccountDuplicate(id: String, groupId: String, updatedAt: Long = System.currentTimeMillis())

    @androidx.room.Transaction
    suspend fun flagDuplicate(table: String, id: String, groupId: String) {
        when (table) {
            "pending_transactions" -> flagPendingDuplicate(id, groupId)
            "account_transactions" -> flagAccountDuplicate(id, groupId)
        }
    }

    @Query("""
        UPDATE pending_transactions
        SET reference = COALESCE(:reference, reference),
            raw_sms_body = raw_sms_body || '\n---\n' || :rawText,
            isSynced = 0, updatedAt = :updatedAt
        WHERE id = :id
    """)
    suspend fun enrichPending(id: String, reference: String?, rawText: String, updatedAt: Long = System.currentTimeMillis())

    @Query("""
        UPDATE account_transactions
        SET reference = COALESCE(:reference, reference),
            isSynced = 0, updatedAt = :updatedAt
        WHERE id = :id
    """)
    suspend fun enrichAccount(id: String, reference: String?, updatedAt: Long = System.currentTimeMillis())

    @androidx.room.Transaction
    suspend fun enrichFromDuplicate(table: String, id: String, reference: String?, rawText: String) {
        when (table) {
            "pending_transactions" -> enrichPending(id, reference, rawText)
            "account_transactions" -> enrichAccount(id, reference)
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingTransactionReturningId(transaction: PendingTransaction): Long

    @Query("""
        UPDATE pending_transactions
        SET needsReview = 0, duplicateGroupId = NULL, isSynced = 0, updatedAt = :updatedAt
        WHERE id = :id
    """)
    suspend fun clearPendingReviewFlag(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE pending_transactions SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deletePendingTransactionById(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM pending_transactions")
    suspend fun clearPendingTransactions()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOnboardingAnswer(answer: OnboardingAnswer)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOnboardingAnswers(answers: List<OnboardingAnswer>)

    @Query("SELECT * FROM onboarding_answers")
    suspend fun getAllOnboardingAnswers(): List<OnboardingAnswer>

    @Query("SELECT * FROM onboarding_answers")
    suspend fun getAllOnboardingAnswersSync(): List<OnboardingAnswer>

    @Query("SELECT * FROM onboarding_answers WHERE `key` = :key")
    suspend fun getOnboardingAnswerByKey(key: String): OnboardingAnswer?

    @Query("SELECT * FROM onboarding_answers WHERE `key` = :key ORDER BY updatedAt DESC")
    suspend fun getOnboardingAnswersByKey(key: String): List<OnboardingAnswer>

    @Query("UPDATE onboarding_answers SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deleteOnboardingAnswerById(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE onboarding_answers SET userId = :userId, isSynced = 0 WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedOnboardingAnswers(userId: String)

    @androidx.room.Transaction
    suspend fun resolvePendingTransaction(pendingId: String, accountId: String) {
        val pending = getPendingTransactionById(pendingId) ?: return
        val account = getAccountById(accountId) ?: return
        val isIncome = pending.amount > 0
        val absAmount = kotlin.math.abs(pending.amount)
        val combinedText = "${pending.sender} ${pending.merchant} ${pending.raw_sms_body} ${pending.sourceKey ?: ""}".lowercase()
        val isInstaPayTx = combinedText.contains("instapay") || combinedText.contains("انستاباي")
        processSmsTransaction(
            accountId = accountId,
            amount = absAmount,
            merchant = pending.merchant,
            applyInstaPayFee = isInstaPayTx && account.insta_pay_fee,
            isIncome = isIncome,
            source = pending.source,
            sourceKey = pending.sourceKey,
            reference = pending.reference,
            userId = pending.userId.ifBlank { account.userId }
        )
        deletePendingTransactionById(pendingId)
    }

    @Query("SELECT * FROM ai_conversations WHERE is_deleted = 0 ORDER BY isPinned DESC, updatedAt DESC")
    fun getAllConversationsFlow(): Flow<List<AiConversation>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: AiConversation)

    @Query("UPDATE ai_conversations SET title = :title, updatedAt = :updatedAt, isSynced = 0 WHERE id = :id")
    suspend fun updateConversationTitle(id: String, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE ai_conversations SET isPinned = :isPinned, updatedAt = :updatedAt, isSynced = 0 WHERE id = :id")
    suspend fun updateConversationPinned(id: String, isPinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE ai_conversations SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deleteConversationById(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE ai_chat_messages SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE conversationId = :conversationId")
    suspend fun deleteChatMessagesForConversation(conversationId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM ai_chat_messages WHERE conversationId = :conversationId AND is_deleted = 0 ORDER BY timestamp ASC")
    fun getChatMessagesForConversationFlow(conversationId: String): Flow<List<AiChatMessage>>

    @Query("SELECT * FROM ai_chat_messages WHERE is_deleted = 0 ORDER BY timestamp ASC")
    fun getAllChatMessagesFlow(): Flow<List<AiChatMessage>>

    @Query("SELECT COUNT(*) FROM ai_chat_messages WHERE role = 'user' AND is_deleted = 0")
    fun getUserAiMessagesCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM ai_chat_messages WHERE role = 'user' AND is_deleted = 0")
    suspend fun getUserAiMessagesCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: AiChatMessage)

    @Query("UPDATE ai_chat_messages SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE is_deleted = 0")
    suspend fun clearChatMessages(updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE ai_chat_messages SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deleteChatMessageById(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM user_preferences")
    suspend fun getAllUserPreferencesSync(): List<UserPreferencesEntity>

    @Query("SELECT * FROM user_preferences WHERE userId = :userId")
    suspend fun getUserPreferencesByUserId(userId: String): UserPreferencesEntity?

    @Query("DELETE FROM user_preferences WHERE userId = :userId")
    suspend fun deleteUserPreferencesByUserId(userId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserPreferences(userPreferences: UserPreferencesEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserPreferencesList(preferencesList: List<UserPreferencesEntity>)

    @Query("SELECT * FROM streak_dates")
    suspend fun getAllStreakDatesSync(): List<StreakDateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStreakDate(streakDate: StreakDateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStreakDates(streakDates: List<StreakDateEntity>)

    @Query("UPDATE streak_dates SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deleteStreakDateById(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM ai_conversations")
    suspend fun getAllAiConversationsSync(): List<AiConversation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiConversations(conversations: List<AiConversation>)

    @Query("SELECT * FROM ai_chat_messages")
    suspend fun getAllAiChatMessagesSync(): List<AiChatMessage>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiChatMessages(messages: List<AiChatMessage>)

    // Double-Entry Journal & Postings DAOs
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalEntry(journalEntry: JournalEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPosting(posting: PostingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPostings(postings: List<PostingEntity>)

    @Query("SELECT * FROM journal_entries WHERE is_deleted = 0 ORDER BY date DESC")
    fun getAllJournalEntriesFlow(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM postings WHERE journalEntryId = :journalEntryId AND is_deleted = 0")
    fun getPostingsForJournalEntry(journalEntryId: String): Flow<List<PostingEntity>>

    @Query("SELECT * FROM postings WHERE journalEntryId = :journalEntryId AND is_deleted = 0")
    suspend fun getPostingsForJournalEntrySync(journalEntryId: String): List<PostingEntity>

    // Subscriptions DAOs
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscription(subscription: SubscriptionEntity)

    @Update
    suspend fun updateSubscription(subscription: SubscriptionEntity)

    @Query("UPDATE subscriptions SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deleteSubscriptionById(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM subscriptions WHERE is_deleted = 0 ORDER BY nextRenewalDate ASC")
    fun getAllSubscriptionsFlow(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions WHERE is_deleted = 0 ORDER BY nextRenewalDate ASC")
    suspend fun getAllSubscriptionsSync(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions WHERE id = :id AND is_deleted = 0 LIMIT 1")
    fun getSubscriptionByIdSync(id: String): SubscriptionEntity?

    @Query("SELECT * FROM accounts WHERE id = :id AND is_deleted = 0")
    suspend fun getAccountByIdSync(id: String): Account?

    @Query("SELECT * FROM accounts WHERE type = :type AND isSystemAccount = 1 LIMIT 1")
    suspend fun getSystemAccountByType(type: AccountType): Account?

    @Query("SELECT * FROM journal_entries WHERE isSynced = 0")
    suspend fun getUnsyncedJournalEntries(): List<JournalEntryEntity>

    @Query("SELECT * FROM postings WHERE isSynced = 0")
    suspend fun getUnsyncedPostings(): List<PostingEntity>

    @Query("SELECT * FROM subscriptions WHERE isSynced = 0")
    suspend fun getUnsyncedSubscriptions(): List<SubscriptionEntity>

    // Wealth Asset DAOs
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAsset(asset: AssetEntity)

    @Update
    suspend fun updateAsset(asset: AssetEntity)

    @Query("UPDATE assets SET is_deleted = 1, isSynced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deleteAssetById(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM assets WHERE is_deleted = 0 ORDER BY createdAt DESC")
    fun getAllAssetsFlow(): Flow<List<AssetEntity>>

    @Query("SELECT * FROM assets WHERE is_deleted = 0 ORDER BY createdAt DESC")
    suspend fun getAllAssetsSync(): List<AssetEntity>

    @Query("SELECT * FROM assets WHERE id = :id AND is_deleted = 0")
    suspend fun getAssetByIdSync(id: String): AssetEntity?

    // Live Market Rates DAOs
    @Query("SELECT * FROM live_market_rates WHERE id = 'singleton_rates' LIMIT 1")
    suspend fun getLiveMarketRatesSync(): LiveMarketRatesEntity?

    @Query("SELECT * FROM live_market_rates WHERE id = 'singleton_rates' LIMIT 1")
    fun getLiveMarketRatesFlow(): Flow<LiveMarketRatesEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateMarketRates(rates: LiveMarketRatesEntity)

    // Portfolio History DAOs
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPortfolioSnapshot(snapshot: PortfolioHistoryEntity)

    @Query("SELECT * FROM portfolio_history ORDER BY date ASC")
    fun getPortfolioHistoryFlow(): Flow<List<PortfolioHistoryEntity>>

    @Query("SELECT * FROM portfolio_history ORDER BY date ASC")
    suspend fun getPortfolioHistorySync(): List<PortfolioHistoryEntity>

    @Query("SELECT * FROM assets WHERE isSynced = 0")
    suspend fun getUnsyncedAssets(): List<AssetEntity>

    @Query("SELECT * FROM assets")
    suspend fun getAllAssetsSyncFull(): List<AssetEntity>

    @Query("SELECT * FROM subscriptions")
    suspend fun getAllSubscriptionsSyncFull(): List<SubscriptionEntity>

    @Query("SELECT * FROM journal_entries")
    suspend fun getAllJournalEntriesSync(): List<JournalEntryEntity>

    @Query("SELECT * FROM postings")
    suspend fun getAllPostingsSync(): List<PostingEntity>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsSync(): List<Transaction>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssets(assets: List<AssetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscriptions(subscriptions: List<SubscriptionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalEntries(entries: List<JournalEntryEntity>)

    @Query("UPDATE assets SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markAssetsSynced(ids: Set<String>)

    @Query("UPDATE subscriptions SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markSubscriptionsSynced(ids: Set<String>)

    @Query("UPDATE journal_entries SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markJournalEntriesSynced(ids: Set<String>)

    @Query("UPDATE postings SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markPostingsSynced(ids: Set<String>)

    @Query("UPDATE goals SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markGoalsSynced(ids: Set<String>)

    @Query("UPDATE transactions SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markTransactionsSynced(ids: Set<String>)

    @Query("UPDATE loans SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markLoansSynced(ids: Set<String>)

    @Query("UPDATE loan_payments SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markLoanPaymentsSynced(ids: Set<String>)

    @Query("UPDATE accounts SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markAccountsSynced(ids: Set<String>)

    @Query("UPDATE account_transactions SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markAccountTransactionsSynced(ids: Set<String>)

    @Query("UPDATE pending_transactions SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markPendingTransactionsSynced(ids: Set<String>)

    @Query("UPDATE user_preferences SET isSynced = 1 WHERE userId IN (:ids)")
    suspend fun markUserPreferencesSynced(ids: Set<String>)

    @Query("UPDATE streak_dates SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markStreakDatesSynced(ids: Set<String>)

    @Query("UPDATE ai_conversations SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markAiConversationsSynced(ids: Set<String>)

    @Query("UPDATE ai_chat_messages SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markAiChatMessagesSynced(ids: Set<String>)

    @Query("UPDATE onboarding_answers SET isSynced = 1 WHERE id IN (:ids)")
    suspend fun markOnboardingAnswersSynced(ids: Set<String>)

    // Activity Heatmap Queries
    @Query("SELECT timestamp FROM account_transactions WHERE is_deleted = 0 AND timestamp >= :since")
    suspend fun getAccountTransactionTimestampsSince(since: Long): List<Long>

    @Query("SELECT timestamp FROM transactions WHERE is_deleted = 0 AND timestamp >= :since")
    suspend fun getGoalTransactionTimestampsSince(since: Long): List<Long>

    @Query("SELECT timestamp FROM loans WHERE is_deleted = 0 AND timestamp >= :since")
    suspend fun getLoanTimestampsSince(since: Long): List<Long>

    @Query("SELECT timestamp FROM loan_payments WHERE is_deleted = 0 AND timestamp >= :since")
    suspend fun getLoanPaymentTimestampsSince(since: Long): List<Long>

    @Query("SELECT date FROM journal_entries WHERE is_deleted = 0 AND date >= :since")
    suspend fun getJournalEntryTimestampsSince(since: Long): List<Long>

    @Query("SELECT dateStr FROM streak_dates WHERE is_deleted = 0")
    suspend fun getActiveStreakDateStrings(): List<String>

    // PiggySync v1.0: Claim pre-login / unowned local rows for authenticated userId
    @Query("UPDATE goals SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedGoals(userId: String)

    @Query("UPDATE transactions SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedTransactions(userId: String)

    @Query("UPDATE loans SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedLoans(userId: String)

    @Query("UPDATE loan_payments SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedLoanPayments(userId: String)

    @Query("UPDATE accounts SET userId = :userId WHERE (userId IS NULL OR userId = '' OR userId = 'local_user') AND NOT (isSystemAccount = 1 AND id IN ('SYS_UNCAT_EXPENSE', 'SYS_UNCAT_INCOME', 'SYS_OPENING_BALANCE'))")
    suspend fun assignUserIdToUnownedAccounts(userId: String)

    @Query("UPDATE account_transactions SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedAccountTransactions(userId: String)

    @Query("UPDATE pending_transactions SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedPendingTransactions(userId: String)

    @Query("UPDATE streak_dates SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedStreakDates(userId: String)

    @Query("UPDATE assets SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedAssets(userId: String)

    @Query("UPDATE subscriptions SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedSubscriptions(userId: String)

    @Query("UPDATE journal_entries SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedJournalEntries(userId: String)

    @Query("UPDATE postings SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedPostings(userId: String)

    @Query("UPDATE ai_conversations SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedAiConversations(userId: String)

    @Query("UPDATE ai_chat_messages SET userId = :userId WHERE userId IS NULL OR userId = '' OR userId = 'local_user'")
    suspend fun assignUserIdToUnownedAiChatMessages(userId: String)

    @Query("UPDATE accounts SET isSynced = 1 WHERE isSystemAccount = 1 AND id IN ('SYS_UNCAT_EXPENSE', 'SYS_UNCAT_INCOME', 'SYS_OPENING_BALANCE') AND isSynced = 0")
    suspend fun markSystemTemplateAccountsSynced()

    @androidx.room.Transaction
    suspend fun assignUserIdToAllUnownedRows(userId: String) {
        if (userId.isBlank()) return
        markSystemTemplateAccountsSynced()
        assignUserIdToUnownedOnboardingAnswers(userId)
        val localPrefs = getUserPreferencesByUserId("local_user")
        if (localPrefs != null) {
            val existingUserPrefs = getUserPreferencesByUserId(userId)
            if (existingUserPrefs == null || localPrefs.updatedAt > existingUserPrefs.updatedAt) {
                insertUserPreferences(
                    localPrefs.copy(
                        userId = userId,
                        isSynced = false,
                        updatedAt = maxOf(localPrefs.updatedAt, System.currentTimeMillis())
                    )
                )
            }
            deleteUserPreferencesByUserId("local_user")
        }
        assignUserIdToUnownedStreakDates(userId)
        assignUserIdToUnownedGoals(userId)
        assignUserIdToUnownedAccounts(userId)
        assignUserIdToUnownedLoans(userId)
        assignUserIdToUnownedAssets(userId)
        assignUserIdToUnownedSubscriptions(userId)
        assignUserIdToUnownedJournalEntries(userId)
        assignUserIdToUnownedTransactions(userId)
        assignUserIdToUnownedLoanPayments(userId)
        assignUserIdToUnownedAccountTransactions(userId)
        assignUserIdToUnownedPendingTransactions(userId)
        assignUserIdToUnownedPostings(userId)
        assignUserIdToUnownedAiConversations(userId)
        assignUserIdToUnownedAiChatMessages(userId)
    }

    // PiggySync v1.0 FR-10: Full resync deletes only already-synced rows (child-before-parent)
    @Query("DELETE FROM ai_chat_messages WHERE isSynced = 1")
    suspend fun deleteSyncedAiChatMessages()

    @Query("DELETE FROM ai_conversations WHERE isSynced = 1 AND id NOT IN (SELECT DISTINCT conversationId FROM ai_chat_messages WHERE isSynced = 0)")
    suspend fun deleteSyncedAiConversations()

    @Query("DELETE FROM postings WHERE isSynced = 1")
    suspend fun deleteSyncedPostings()

    @Query("DELETE FROM pending_transactions WHERE isSynced = 1")
    suspend fun deleteSyncedPendingTransactions()

    @Query("DELETE FROM account_transactions WHERE isSynced = 1")
    suspend fun deleteSyncedAccountTransactions()

    @Query("DELETE FROM loan_payments WHERE isSynced = 1")
    suspend fun deleteSyncedLoanPayments()

    @Query("DELETE FROM transactions WHERE isSynced = 1")
    suspend fun deleteSyncedTransactions()

    @Query("DELETE FROM journal_entries WHERE isSynced = 1 AND id NOT IN (SELECT DISTINCT journalEntryId FROM postings WHERE isSynced = 0)")
    suspend fun deleteSyncedJournalEntries()

    @Query("DELETE FROM subscriptions WHERE isSynced = 1")
    suspend fun deleteSyncedSubscriptions()

    @Query("DELETE FROM assets WHERE isSynced = 1")
    suspend fun deleteSyncedAssets()

    @Query("DELETE FROM loans WHERE isSynced = 1 AND id NOT IN (SELECT DISTINCT loanId FROM loan_payments WHERE isSynced = 0)")
    suspend fun deleteSyncedLoans()

    @Query("DELETE FROM accounts WHERE isSynced = 1 AND NOT (isSystemAccount = 1 AND id IN ('SYS_UNCAT_EXPENSE', 'SYS_UNCAT_INCOME', 'SYS_OPENING_BALANCE')) AND id NOT IN (SELECT DISTINCT account_id FROM account_transactions WHERE isSynced = 0)")
    suspend fun deleteSyncedAccounts()

    @Query("DELETE FROM goals WHERE isSynced = 1 AND id NOT IN (SELECT DISTINCT goalId FROM transactions WHERE isSynced = 0)")
    suspend fun deleteSyncedGoals()

    @Query("DELETE FROM streak_dates WHERE isSynced = 1")
    suspend fun deleteSyncedStreakDates()

    @Query("DELETE FROM user_preferences WHERE isSynced = 1")
    suspend fun deleteSyncedUserPreferences()

    @Query("DELETE FROM onboarding_answers WHERE isSynced = 1")
    suspend fun deleteSyncedOnboardingAnswers()

    @androidx.room.Transaction
    suspend fun deleteSyncedRowsForFullResync() {
        deleteSyncedAiChatMessages()
        deleteSyncedAiConversations()
        deleteSyncedPostings()
        deleteSyncedPendingTransactions()
        deleteSyncedAccountTransactions()
        deleteSyncedLoanPayments()
        deleteSyncedTransactions()
        deleteSyncedJournalEntries()
        deleteSyncedSubscriptions()
        deleteSyncedAssets()
        deleteSyncedLoans()
        deleteSyncedAccounts()
        deleteSyncedGoals()
        deleteSyncedStreakDates()
        deleteSyncedUserPreferences()
        deleteSyncedOnboardingAnswers()
    }

}
