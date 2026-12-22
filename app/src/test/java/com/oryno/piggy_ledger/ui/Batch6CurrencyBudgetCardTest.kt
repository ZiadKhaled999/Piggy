package com.oryno.piggy_ledger.ui

import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.ui.analytics.InsightsPeriodMode
import com.oryno.piggy_ledger.ui.analytics.VelocityBenchmarkMode
import com.oryno.piggy_ledger.ui.analytics.buildSpendingVelocityMatrixData
import com.oryno.piggy_ledger.ui.analytics.scaleMonthlyBudgetForPeriod
import com.oryno.piggy_ledger.widget.FinancialRingsWidgetData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class Batch6CurrencyBudgetCardTest {

    @Test
    fun financialRingsWidgetData_convertsMixedCurrencyTransactionsBeforeSumming() {
        val now = System.currentTimeMillis()
        val egpAcc = Account(
            id = "acc-egp",
            name = "EGP Bank",
            type = AccountType.BANK,
            icon_color = "#111111",
            currency = "EGP",
            starting_balance = 0.0
        )
        val usdAcc = Account(
            id = "acc-usd",
            name = "USD Bank",
            type = AccountType.BANK,
            icon_color = "#222222",
            currency = "USD",
            starting_balance = 0.0
        )
        val txs = listOf(
            AccountTransaction(id = "t1", account_id = "acc-egp", amount = -100.0, merchant = "Food", timestamp = now),
            AccountTransaction(id = "t2", account_id = "acc-usd", amount = -10.0, merchant = "SaaS", timestamp = now),
            AccountTransaction(id = "t3", account_id = "acc-usd", amount = 5.0, merchant = "Refund", timestamp = now)
        )

        val expectedSpend = 100.0 + CurrencyConverter.convert(10.0, "USD", "EGP")!!
        val expectedIncome = CurrencyConverter.convert(5.0, "USD", "EGP")!!

        val snapshot = FinancialRingsWidgetData.buildFinancialRingsMetrics(
            accounts = listOf(egpAcc, usdAcc),
            transactions = txs,
            goals = emptyList(),
            goalTransactions = emptyList(),
            currencySymbol = "EGP",
            nowMillis = now,
            locale = Locale.US,
            targetCurrency = "EGP"
        )

        assertEquals(expectedSpend, snapshot.spendingAmount, 0.01)
        assertEquals(expectedIncome, snapshot.incomeAmount, 0.01)
        assertTrue(snapshot.spendingAmount > 110.0)
    }

    @Test
    fun spendingVelocity_budgetPaceScalesForWeeklyMonthlyAndYearly() {
        val monthly = 3000.0
        assertEquals(700.0, scaleMonthlyBudgetForPeriod(monthly, InsightsPeriodMode.WEEKLY), 0.01)
        assertEquals(3000.0, scaleMonthlyBudgetForPeriod(monthly, InsightsPeriodMode.MONTHLY), 0.01)
        assertEquals(36000.0, scaleMonthlyBudgetForPeriod(monthly, InsightsPeriodMode.YEARLY), 0.01)

        val weeklyData = buildSpendingVelocityMatrixData(
            expenses = emptyList(),
            mode = InsightsPeriodMode.WEEKLY,
            offset = 0,
            benchmarkMode = VelocityBenchmarkMode.BUDGET_PACE,
            monthlyBudget = monthly
        )
        val yearlyData = buildSpendingVelocityMatrixData(
            expenses = emptyList(),
            mode = InsightsPeriodMode.YEARLY,
            offset = 0,
            benchmarkMode = VelocityBenchmarkMode.BUDGET_PACE,
            monthlyBudget = monthly
        )

        assertEquals(700.0, weeklyData.benchmarkFullTotal, 0.01)
        assertEquals(36000.0, yearlyData.benchmarkFullTotal, 0.01)
    }

    @Test
    fun editAccount_cardBalancePreservedWhenCreditFieldsUnchanged() {
        val original = Account(
            id = "card-1",
            name = "Platinum Card",
            type = AccountType.CARD,
            icon_color = "#000000",
            currency = "EGP",
            starting_balance = 0.0,
            current_balance = -1250.0,
            credit_limit = 10000.0,
            available_credit = 8000.0
        )

        // Metadata-only edit (same limit & available): keep current_balance = -1250.0
        val unchanged = computeEditedAccountBalance(
            original = original,
            newType = AccountType.CARD,
            newLimit = 10000.0,
            newAvailable = 8000.0,
            parsedCurrentBalance = 0.0,
            fallbackInitialBalance = 0.0
        )
        assertEquals(-1250.0, unchanged, 0.001)

        // Credit limit changed: recalculate available - limit
        val updatedLimit = computeEditedAccountBalance(
            original = original,
            newType = AccountType.CARD,
            newLimit = 12000.0,
            newAvailable = 8000.0,
            parsedCurrentBalance = 0.0,
            fallbackInitialBalance = 0.0
        )
        assertEquals(-4000.0, updatedLimit, 0.001)

        // Available credit changed: recalculate available - limit
        val updatedAvailable = computeEditedAccountBalance(
            original = original,
            newType = AccountType.CARD,
            newLimit = 10000.0,
            newAvailable = 7500.0,
            parsedCurrentBalance = 0.0,
            fallbackInitialBalance = 0.0
        )
        assertEquals(-2500.0, updatedAvailable, 0.001)

        // Non-card account uses parsed currentBalance
        val cash = original.copy(type = AccountType.CASH, current_balance = 500.0)
        val editedCash = computeEditedAccountBalance(
            original = cash,
            newType = AccountType.CASH,
            newLimit = null,
            newAvailable = null,
            parsedCurrentBalance = 900.0,
            fallbackInitialBalance = 0.0
        )
        assertEquals(900.0, editedCash, 0.001)
    }
}
