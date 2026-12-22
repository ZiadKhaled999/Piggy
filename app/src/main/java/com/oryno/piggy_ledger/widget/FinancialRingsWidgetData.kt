package com.oryno.piggy_ledger.widget

import android.content.Context
import android.view.View
import androidx.core.text.layoutDirection
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.Transaction
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.ui.CurrencyConverter
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class FinancialRingsSnapshot(
    val dayNumber: String,
    val monthAbbrev: String,
    val incomeAmount: Double,
    val savingsAmount: Double,
    val spendingAmount: Double,
    val incomePct: Int,
    val savingsPct: Int,
    val spendingPct: Int,
    val currencySymbol: String,
    val isPrivacyMode: Boolean,
    val incomeLabel: String,
    val savingsLabel: String,
    val spendingLabel: String,
    val isRtl: Boolean,
    val hasUnavailableRates: Boolean = false
)

object FinancialRingsWidgetData {

    suspend fun loadSnapshot(context: Context): FinancialRingsSnapshot {
        val appContext = context.applicationContext
        val localizedContext = WidgetUtils.getLocalizedContext(appContext)
        val locale = localizedContext.resources.configuration.locales[0] ?: Locale.getDefault()
        val isRtl = locale.layoutDirection == View.LAYOUT_DIRECTION_RTL

        val userPrefs = UserPreferences(appContext)
        val currencyCode = try {
            userPrefs.appCurrency.first()
        } catch (_: Exception) {
            "EGP"
        }
        val isPrivacyMode = try {
            userPrefs.isPrivacyModeEnabled.first()
        } catch (_: Exception) {
            false
        }
        val currencySymbol = WidgetUtils.getWidgetCurrencySymbol(appContext, currencyCode)

        val dao = PiggyLedgerDatabase.getInstance(appContext).piggyLedgerDao()
        val accounts = try {
            dao.getActiveAccountsSync()
        } catch (_: Exception) {
            emptyList()
        }
        val transactions = try {
            dao.getAllAccountTransactionsSync()
        } catch (_: Exception) {
            emptyList()
        }
        val goals = try {
            dao.getActiveGoalsSync()
        } catch (_: Exception) {
            emptyList()
        }
        val goalTransactions = try {
            dao.getActiveTransactionsSync()
        } catch (_: Exception) {
            emptyList()
        }

        return buildFinancialRingsMetrics(
            accounts = accounts,
            transactions = transactions,
            goals = goals,
            goalTransactions = goalTransactions,
            currencySymbol = currencySymbol,
            isPrivacyMode = isPrivacyMode,
            incomeLabel = localizedContext.getString(R.string.widget_rings_income),
            savingsLabel = localizedContext.getString(R.string.widget_rings_savings),
            spendingLabel = localizedContext.getString(R.string.widget_rings_spending),
            isRtl = isRtl,
            locale = locale,
            targetCurrency = currencyCode.ifBlank { "EGP" }
        )
    }

    fun buildFinancialRingsMetrics(
        accounts: List<Account>,
        transactions: List<AccountTransaction>,
        goals: List<Goal>,
        goalTransactions: List<Transaction>,
        currencySymbol: String,
        isPrivacyMode: Boolean = false,
        incomeLabel: String = "Income",
        savingsLabel: String = "Savings",
        spendingLabel: String = "Spending",
        isRtl: Boolean = false,
        monthlyBudget: Double = 0.0,
        nowMillis: Long = System.currentTimeMillis(),
        locale: Locale = Locale.US,
        targetCurrency: String = "EGP"
    ): FinancialRingsSnapshot {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val dayNumber = cal.get(Calendar.DAY_OF_MONTH).toString()
        val monthAbbrev = SimpleDateFormat("MMM", locale)
            .format(Date(nowMillis))
            .uppercase(locale)

        val currMonthStart = (cal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val currMonthEnd = (cal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        val prevCal = (cal.clone() as Calendar).apply {
            add(Calendar.MONTH, -1)
        }
        val prevMonthStart = (prevCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val prevMonthEnd = (prevCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        val activeAccounts = accounts.filter { !it.is_deleted && !it.isSystemAccount }
        val validAccountIds = activeAccounts.map { it.id }.toSet()
        val accountCurrencyMap = activeAccounts.associate { it.id to it.currency.ifBlank { targetCurrency } }

        val validTxs = transactions.filter { tx ->
            !tx.is_deleted && validAccountIds.contains(tx.account_id)
        }

        val currMonthTxs = validTxs.filter { it.timestamp in currMonthStart..currMonthEnd }
        val prevMonthTxs = validTxs.filter { it.timestamp in prevMonthStart..prevMonthEnd }

        var hasUnavailableRates = false
        fun convertTxAmount(tx: AccountTransaction): Double {
            val fromCurrency = accountCurrencyMap[tx.account_id] ?: targetCurrency
            val converted = CurrencyConverter.convert(tx.amount, fromCurrency, targetCurrency)
            if (converted == null) {
                hasUnavailableRates = true
                return 0.0
            }
            return converted
        }

        val monthIncome = currMonthTxs.filter { it.amount > 0.0 }.sumOf { convertTxAmount(it) }
        val monthSpending = currMonthTxs.filter { it.amount < 0.0 }.sumOf { abs(convertTxAmount(it)) }

        val prevMonthIncome = prevMonthTxs.filter { it.amount > 0.0 }.sumOf { convertTxAmount(it) }
        val prevMonthSpending = prevMonthTxs.filter { it.amount < 0.0 }.sumOf { abs(convertTxAmount(it)) }

        val activeGoals = goals.filter { !it.is_deleted }
        val totalGoalTarget = activeGoals.sumOf { it.targetAmount }
        val activeGoalIds = activeGoals.map { it.id }.toSet()
        val totalGoalSaved = goalTransactions
            .filter { !it.is_deleted && activeGoalIds.contains(it.goalId) }
            .sumOf { it.amount }
            .coerceAtLeast(0.0)

        val displayedSavings: Double
        val savingsPct: Int
        if (totalGoalTarget > 0.0) {
            displayedSavings = totalGoalSaved
            savingsPct = ((totalGoalSaved / totalGoalTarget) * 100.0).roundToInt().coerceIn(0, 100)
        } else {
            displayedSavings = (monthIncome - monthSpending).coerceAtLeast(0.0)
            savingsPct = if (monthIncome > 0.0) {
                ((displayedSavings / monthIncome) * 100.0).roundToInt().coerceIn(0, 100)
            } else {
                0
            }
        }

        val incomePct = when {
            prevMonthIncome > 0.0 -> ((monthIncome / prevMonthIncome) * 100.0).roundToInt().coerceIn(0, 100)
            monthIncome > 0.0 -> 100
            else -> 0
        }

        val spendingPct = when {
            monthlyBudget > 0.0 -> ((monthSpending / monthlyBudget) * 100.0).roundToInt().coerceIn(0, 100)
            monthIncome > 0.0 -> ((monthSpending / monthIncome) * 100.0).roundToInt().coerceIn(0, 100)
            prevMonthSpending > 0.0 -> ((monthSpending / prevMonthSpending) * 100.0).roundToInt().coerceIn(0, 100)
            monthSpending > 0.0 -> 100
            else -> 0
        }

        return FinancialRingsSnapshot(
            dayNumber = dayNumber,
            monthAbbrev = monthAbbrev,
            incomeAmount = monthIncome,
            savingsAmount = displayedSavings,
            spendingAmount = monthSpending,
            incomePct = incomePct,
            savingsPct = savingsPct,
            spendingPct = spendingPct,
            currencySymbol = currencySymbol,
            isPrivacyMode = isPrivacyMode,
            incomeLabel = incomeLabel,
            savingsLabel = savingsLabel,
            spendingLabel = spendingLabel,
            isRtl = isRtl,
            hasUnavailableRates = hasUnavailableRates
        )
    }
}
