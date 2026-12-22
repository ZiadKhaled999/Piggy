package com.oryno.piggy_ledger.data

import kotlin.math.abs

/**
 * Pure accounting and atomic Room helper functions for synchronizing Loans and Loan Payoffs
 * with linked user accounts (banks, wallets, cash, and credit cards).
 */
object LoanAccountLedgerHelper {

    fun computeLoanCreationSignedAmount(type: LoanType, amount: Double): Double {
        if (!amount.isFinite()) return 0.0
        val positive = abs(amount)
        if (positive <= 0.0) return 0.0
        return when (type) {
            // Lending money moves cash OUT of the chosen account
            LoanType.LENT -> -positive
            // Borrowing money brings cash INTO the chosen account
            LoanType.BORROWED -> positive
        }
    }

    fun computeLoanPaymentSignedAmount(type: LoanType, amount: Double): Double {
        if (!amount.isFinite()) return 0.0
        val positive = abs(amount)
        if (positive <= 0.0) return 0.0
        return when (type) {
            // Someone repaying a loan you lent brings cash INTO the chosen account
            LoanType.LENT -> positive
            // Repaying a loan you borrowed moves cash OUT of the chosen account
            LoanType.BORROWED -> -positive
        }
    }

    fun buildLoanCreationMerchant(loan: Loan): String {
        val contact = loan.contactName.trim().ifBlank { "Loan" }
        return when (loan.type) {
            LoanType.LENT -> "cat_loans|Lent to $contact"
            LoanType.BORROWED -> "cat_loans|Borrowed from $contact"
        }
    }

    fun buildLoanPaymentMerchant(loan: Loan, note: String?): String {
        val contact = loan.contactName.trim().ifBlank { "Loan" }
        val base = when (loan.type) {
            LoanType.LENT -> "Payoff from $contact"
            LoanType.BORROWED -> "Payoff to $contact"
        }
        val cleanNote = note?.trim()?.takeIf { it.isNotBlank() }
        return if (cleanNote != null) "cat_loans|$base ($cleanNote)" else "cat_loans|$base"
    }

    fun loanReference(loanId: String): String = "loan:$loanId"

    fun loanPaymentReference(paymentId: String): String = "loan_payment:$paymentId"

    suspend fun applyAccountBalanceEffect(
        dao: PiggyLedgerDao,
        accountId: String,
        signedAmount: Double,
        merchant: String,
        timestamp: Long,
        userId: String,
        reference: String
    ): Boolean {
        if (accountId.isBlank() || !signedAmount.isFinite() || abs(signedAmount) <= 0.0001) return false
        val account = dao.getAccountById(accountId) ?: return false
        val now = System.currentTimeMillis()

        val tx = AccountTransaction(
            userId = userId.ifBlank { account.userId.ifBlank { "local_user" } },
            account_id = account.id,
            amount = signedAmount,
            merchant = merchant,
            timestamp = timestamp,
            source = "LOAN_SYNC",
            createdAt = now,
            updatedAt = now,
            isSynced = false,
            is_deleted = false,
            reference = reference
        )
        dao.insertAccountTransaction(tx)

        val newBalance = account.current_balance + signedAmount
        val newAvailableCredit = if (account.type == AccountType.CARD && account.available_credit != null) {
            account.available_credit + signedAmount
        } else {
            account.available_credit
        }
        dao.updateAccount(
            account.copy(
                current_balance = newBalance,
                available_credit = newAvailableCredit,
                updatedAt = now,
                isSynced = false
            )
        )
        return true
    }

    suspend fun reverseTransactionsByReference(
        dao: PiggyLedgerDao,
        reference: String
    ) {
        val linkedTxs = dao.getActiveAccountTransactionsByReference(reference)
        if (linkedTxs.isEmpty()) return
        val now = System.currentTimeMillis()
        linkedTxs.forEach { tx ->
            val account = dao.getAccountById(tx.account_id)
            if (account != null) {
                val reversedDelta = -tx.amount
                val newBalance = account.current_balance + reversedDelta
                val newAvailableCredit = if (account.type == AccountType.CARD && account.available_credit != null) {
                    account.available_credit + reversedDelta
                } else {
                    account.available_credit
                }
                dao.updateAccount(
                    account.copy(
                        current_balance = newBalance,
                        available_credit = newAvailableCredit,
                        updatedAt = now,
                        isSynced = false
                    )
                )
            }
            dao.deleteAccountTransactionById(tx.id, updatedAt = now)
        }
    }
}
