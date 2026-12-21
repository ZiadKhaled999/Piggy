package com.oryno.piggy_ledger.ui

import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.BackupData
import com.oryno.piggy_ledger.data.BackupExportOptions
import com.oryno.piggy_ledger.data.BackupHelper
import com.oryno.piggy_ledger.data.FullBackupData
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanType
import com.oryno.piggy_ledger.data.PendingTransaction
import com.oryno.piggy_ledger.data.Transaction
import com.oryno.piggy_ledger.data.applyExportFilters
import com.oryno.piggy_ledger.data.applyJsonExportFilters
import com.oryno.piggy_ledger.service.SmsActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Batch5NotificationsAuthBackupTest {

    @Test
    fun notificationHelper_withdrawalTitle_usesTitleStringResource() {
        assertEquals(
            R.string.notif_tx_title_withdrawal,
            NotificationHelper.txNotificationTitleRes(SmsActionType.WITHDRAWAL)
        )
        assertEquals(
            R.string.notif_tx_title_deposit,
            NotificationHelper.txNotificationTitleRes(SmsActionType.DEPOSIT)
        )
        assertEquals(
            R.string.notif_tx_title_transfer,
            NotificationHelper.txNotificationTitleRes(SmsActionType.TRANSFER_OUT)
        )
        assertEquals(
            R.string.notif_tx_title_purchase,
            NotificationHelper.txNotificationTitleRes(SmsActionType.PURCHASE)
        )
        assertEquals(
            R.string.notif_tx_title_unknown,
            NotificationHelper.txNotificationTitleRes(SmsActionType.UNKNOWN)
        )
    }

    @Test
    fun backupExportFilters_excludePendingBalancesAndGoalsIndependently() {
        val goal = Goal(id = "g1", name = "Car", targetAmount = 10000.0)
        val goalTx = Transaction(id = "gt1", goalId = "g1", amount = 500.0, note = "Save")
        val loan = Loan(id = "l1", contactName = "Ali", amount = 200.0, note = "Lunch", type = LoanType.LENT)
        val account = Account(
            id = "a1",
            name = "Main",
            type = AccountType.BANK,
            icon_color = "#3B82F6",
            currency = "EGP",
            starting_balance = 5000.0
        )
        val accountTx = AccountTransaction(id = "at1", account_id = "a1", amount = -50.0, merchant = "Cafe")
        val pending = PendingTransaction(
            id = "p1",
            amount = -75.0,
            merchant = "Store",
            raw_sms_body = "Debited 75 EGP",
            sender = "CIB"
        )

        val full = FullBackupData(
            goals = listOf(goal),
            transactions = listOf(goalTx),
            loans = listOf(loan),
            accounts = listOf(account),
            accountTransactions = listOf(accountTx),
            pendingTransactions = listOf(pending),
            streakDates = setOf("2026-12-20")
        )

        val noPending = applyExportFilters(full, BackupExportOptions(includePending = false))
        assertTrue(noPending.pendingTransactions.isEmpty())
        assertEquals(1, noPending.accounts.size)
        assertEquals(1, noPending.goals.size)

        val noBalances = applyExportFilters(full, BackupExportOptions(includeBalances = false))
        assertTrue(noBalances.accounts.isEmpty())
        assertTrue(noBalances.accountTransactions.isEmpty())
        assertEquals(1, noBalances.pendingTransactions.size)
        assertEquals(1, noBalances.goals.size)

        val noGoals = applyExportFilters(full, BackupExportOptions(includeGoals = false))
        assertTrue(noGoals.goals.isEmpty())
        assertTrue(noGoals.transactions.isEmpty())
        assertEquals(1, noGoals.accounts.size)
        assertEquals(1, noGoals.pendingTransactions.size)

        val csvNoPendingNoGoals = BackupHelper.generateFullCsv(
            goals = noPending.copy(goals = emptyList(), transactions = emptyList()).goals,
            transactions = emptyList(),
            loans = noPending.loans,
            loanPayments = emptyList(),
            accounts = noPending.accounts,
            accountTransactions = noPending.accountTransactions,
            pendingTransactions = noPending.pendingTransactions,
            streakDates = noPending.streakDates
        )
        assertFalse(csvNoPendingNoGoals.contains("Debited 75 EGP"))
        assertFalse(csvNoPendingNoGoals.contains("Car"))
        assertTrue(csvNoPendingNoGoals.contains("Cafe"))
    }

    @Test
    fun backupJsonExportFilters_excludesGoalsAndTransactionsWhenDisabled() {
        val backup = BackupData(
            goals = listOf(Goal(id = "g1", name = "Trip", targetAmount = 3000.0)),
            transactions = listOf(Transaction(id = "t1", goalId = "g1", amount = 100.0, note = "Seed")),
            loans = listOf(Loan(id = "l1", contactName = "Sara", amount = 100.0, note = "Taxi", type = LoanType.BORROWED)),
            streakDates = setOf("2026-12-20")
        )

        val filtered = applyJsonExportFilters(backup, BackupExportOptions(includeGoals = false))
        assertTrue(filtered.goals.isEmpty())
        assertTrue(filtered.transactions.isEmpty())
        assertEquals(1, filtered.loans.size)
    }
}
