package com.oryno.piggy_ledger.data

import android.content.Context
import androidx.annotation.StringRes
import com.oryno.piggy_ledger.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

enum class AchievementCategory(@StringRes val labelRes: Int) {
    STREAKS(R.string.ach_cat_streaks),
    GOALS(R.string.ach_cat_goals),
    LOANS(R.string.ach_cat_loans),
    ACCOUNTS(R.string.ach_cat_accounts),
    SPENDING(R.string.ach_cat_spending),
    INVITES(R.string.ach_cat_invites)
}

enum class AchievementGlyph {
    FLAME,
    GOAL_TARGET,
    GOAL_SPRINT,
    LOAN_PAYOFF,
    WALLET_BANK,
    SHIELD_BUDGET,
    LEDGER_SPARK,
    GIFT_INVITE
}

enum class AchievementTone {
    FLAME,
    ROSE,
    EMERALD,
    INDIGO,
    AMBER,
    SKY
}

data class AchievementSnapshot(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalActiveDays: Int = 0,
    val totalGoalsCount: Int = 0,
    val completedGoalsCount: Int = 0,
    val maxGoalsCompletedIn5Days: Int = 0,
    val goalDepositsCount: Int = 0,
    val maxGoalProgressPercent: Int = 0,
    val paidOffLoansCount: Int = 0,
    val activeUnpaidLoansCount: Int = 0,
    val loanPaymentsCount: Int = 0,
    val userAccountsCount: Int = 0,
    val wealthAccountsCount: Int = 0,
    val distinctAccountCurrencies: Int = 0,
    val loggedTransactionsCount: Int = 0,
    val monthlyExpenseTotal: Double = 0.0,
    val monthlyExpenseCount: Int = 0,
    val monthlyIncomeTotal: Double = 0.0,
    val monthlySpendTarget: Double = 0.0,
    val hasCustomBudget: Boolean = false,
    val giftSharesCount: Int = 0,
    val invitedFriendsCount: Int = 0,
    val activeInvitedFriendsCount: Int = 0
)

data class AchievementDefinition(
    val id: String,
    val category: AchievementCategory,
    val glyph: AchievementGlyph,
    val tone: AchievementTone,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val targetValue: Int,
    val progressSelector: (AchievementSnapshot) -> Int,
    val tierLabel: String? = null,
    val isSurprise: Boolean = false
)

data class AchievementBadgeState(
    val definition: AchievementDefinition,
    val currentValue: Int,
    val targetValue: Int,
    val isUnlocked: Boolean,
    val dynamicTargetAmount: Double? = null,
    val dynamicSpentAmount: Double? = null,
    val hasCustomBudget: Boolean = false
) {
    val progressFraction: Float
        get() = if (targetValue <= 0) 0f else (currentValue.toFloat() / targetValue.toFloat()).coerceIn(0f, 1f)
}

/**
 * Fully derived Achievements & Badges engine.
 * Requires zero Neon/database schema changes: every badge state is computed on the fly
 * from synced Goals, Transactions, Loans, LoanPayments, Accounts, Monthly Budget, and Streak data.
 * Only "already celebrated" badge IDs are stored locally so popups trigger once per unlock.
 */
object AchievementsManager {
    private const val PREFS_NAME = "piggy_achievements_prefs"
    private const val KEY_SEEN_IDS = "seen_unlocked_badge_ids"
    private const val KEY_BASELINE_INITIALIZED = "baseline_initialized"
    private const val KEY_LEGACY_MIGRATED = "legacy_seen_migrated"

    private val prefsLock = Any()

    private const val FIVE_DAYS_MILLIS = 5L * 24L * 60L * 60L * 1000L

    private val _badges = MutableStateFlow<List<AchievementBadgeState>>(emptyList())
    val badges: StateFlow<List<AchievementBadgeState>> = _badges.asStateFlow()

    private val _pendingUnlockQueue = MutableStateFlow<List<AchievementBadgeState>>(emptyList())
    val pendingUnlockQueue: StateFlow<List<AchievementBadgeState>> = _pendingUnlockQueue.asStateFlow()

    val definitions: List<AchievementDefinition> = listOf(
        // Streaks (Endowed start, classic 21-day habit milestone, and anti-anxiety cumulative days surprise)
        AchievementDefinition(
            id = "streak_1",
            category = AchievementCategory.STREAKS,
            glyph = AchievementGlyph.FLAME,
            tone = AchievementTone.AMBER,
            titleRes = R.string.ach_streak_1_title,
            descriptionRes = R.string.ach_streak_1_desc,
            targetValue = 1,
            progressSelector = { maxOf(it.currentStreak, it.longestStreak) },
            tierLabel = "1"
        ),
        AchievementDefinition(
            id = "streak_5",
            category = AchievementCategory.STREAKS,
            glyph = AchievementGlyph.FLAME,
            tone = AchievementTone.FLAME,
            titleRes = R.string.ach_streak_5_title,
            descriptionRes = R.string.ach_streak_5_desc,
            targetValue = 5,
            progressSelector = { maxOf(it.currentStreak, it.longestStreak) },
            tierLabel = "5"
        ),
        AchievementDefinition(
            id = "streak_10",
            category = AchievementCategory.STREAKS,
            glyph = AchievementGlyph.FLAME,
            tone = AchievementTone.FLAME,
            titleRes = R.string.ach_streak_10_title,
            descriptionRes = R.string.ach_streak_10_desc,
            targetValue = 10,
            progressSelector = { maxOf(it.currentStreak, it.longestStreak) },
            tierLabel = "10"
        ),
        AchievementDefinition(
            id = "streak_15",
            category = AchievementCategory.STREAKS,
            glyph = AchievementGlyph.FLAME,
            tone = AchievementTone.AMBER,
            titleRes = R.string.ach_streak_15_title,
            descriptionRes = R.string.ach_streak_15_desc,
            targetValue = 15,
            progressSelector = { maxOf(it.currentStreak, it.longestStreak) },
            tierLabel = "15"
        ),
        AchievementDefinition(
            id = "streak_21",
            category = AchievementCategory.STREAKS,
            glyph = AchievementGlyph.FLAME,
            tone = AchievementTone.EMERALD,
            titleRes = R.string.ach_streak_21_title,
            descriptionRes = R.string.ach_streak_21_desc,
            targetValue = 21,
            progressSelector = { maxOf(it.currentStreak, it.longestStreak) },
            tierLabel = "21"
        ),
        AchievementDefinition(
            id = "streak_30",
            category = AchievementCategory.STREAKS,
            glyph = AchievementGlyph.FLAME,
            tone = AchievementTone.ROSE,
            titleRes = R.string.ach_streak_30_title,
            descriptionRes = R.string.ach_streak_30_desc,
            targetValue = 30,
            progressSelector = { maxOf(it.currentStreak, it.longestStreak) },
            tierLabel = "30"
        ),
        AchievementDefinition(
            id = "streak_50",
            category = AchievementCategory.STREAKS,
            glyph = AchievementGlyph.FLAME,
            tone = AchievementTone.INDIGO,
            titleRes = R.string.ach_streak_50_title,
            descriptionRes = R.string.ach_streak_50_desc,
            targetValue = 50,
            progressSelector = { maxOf(it.currentStreak, it.longestStreak) },
            tierLabel = "50"
        ),
        AchievementDefinition(
            id = "streak_total_14",
            category = AchievementCategory.STREAKS,
            glyph = AchievementGlyph.FLAME,
            tone = AchievementTone.SKY,
            titleRes = R.string.ach_streak_total_14_title,
            descriptionRes = R.string.ach_streak_total_14_desc,
            targetValue = 14,
            progressSelector = { maxOf(it.totalActiveDays, maxOf(it.currentStreak, it.longestStreak)) },
            tierLabel = "14d",
            isSurprise = true
        ),

        // Goals (First deposit endowed win, halfway goal-gradient surprise, smooth 1->3->5 pacing)
        AchievementDefinition(
            id = "goal_seed",
            category = AchievementCategory.GOALS,
            glyph = AchievementGlyph.GOAL_TARGET,
            tone = AchievementTone.SKY,
            titleRes = R.string.ach_goal_seed_title,
            descriptionRes = R.string.ach_goal_seed_desc,
            targetValue = 1,
            progressSelector = { maxOf(it.goalDepositsCount, it.completedGoalsCount) },
            tierLabel = "1"
        ),
        AchievementDefinition(
            id = "goal_halfway",
            category = AchievementCategory.GOALS,
            glyph = AchievementGlyph.GOAL_TARGET,
            tone = AchievementTone.AMBER,
            titleRes = R.string.ach_goal_halfway_title,
            descriptionRes = R.string.ach_goal_halfway_desc,
            targetValue = 50,
            progressSelector = { if (it.completedGoalsCount > 0) 100 else it.maxGoalProgressPercent },
            tierLabel = "50%",
            isSurprise = true
        ),
        AchievementDefinition(
            id = "goal_first",
            category = AchievementCategory.GOALS,
            glyph = AchievementGlyph.GOAL_TARGET,
            tone = AchievementTone.EMERALD,
            titleRes = R.string.ach_goal_1_title,
            descriptionRes = R.string.ach_goal_1_desc,
            targetValue = 1,
            progressSelector = { it.completedGoalsCount },
            tierLabel = "1"
        ),
        AchievementDefinition(
            id = "goal_sprint_2_in_5d",
            category = AchievementCategory.GOALS,
            glyph = AchievementGlyph.GOAL_SPRINT,
            tone = AchievementTone.ROSE,
            titleRes = R.string.ach_goal_sprint_title,
            descriptionRes = R.string.ach_goal_sprint_desc,
            targetValue = 2,
            progressSelector = { it.maxGoalsCompletedIn5Days },
            tierLabel = "2x"
        ),
        AchievementDefinition(
            id = "goal_3",
            category = AchievementCategory.GOALS,
            glyph = AchievementGlyph.GOAL_TARGET,
            tone = AchievementTone.EMERALD,
            titleRes = R.string.ach_goal_3_title,
            descriptionRes = R.string.ach_goal_3_desc,
            targetValue = 3,
            progressSelector = { it.completedGoalsCount },
            tierLabel = "3"
        ),
        AchievementDefinition(
            id = "goal_master_5",
            category = AchievementCategory.GOALS,
            glyph = AchievementGlyph.GOAL_TARGET,
            tone = AchievementTone.INDIGO,
            titleRes = R.string.ach_goal_5_title,
            descriptionRes = R.string.ach_goal_5_desc,
            targetValue = 5,
            progressSelector = { it.completedGoalsCount },
            tierLabel = "5"
        ),

        // Loans & Payoffs (Celebrate first payment step, smooth 1->2->3->5, clean slate surprise)
        AchievementDefinition(
            id = "payoff_payment_1",
            category = AchievementCategory.LOANS,
            glyph = AchievementGlyph.LOAN_PAYOFF,
            tone = AchievementTone.SKY,
            titleRes = R.string.ach_payoff_payment_1_title,
            descriptionRes = R.string.ach_payoff_payment_1_desc,
            targetValue = 1,
            progressSelector = { maxOf(it.loanPaymentsCount, it.paidOffLoansCount) },
            tierLabel = "1"
        ),
        AchievementDefinition(
            id = "payoff_1",
            category = AchievementCategory.LOANS,
            glyph = AchievementGlyph.LOAN_PAYOFF,
            tone = AchievementTone.EMERALD,
            titleRes = R.string.ach_payoff_1_title,
            descriptionRes = R.string.ach_payoff_1_desc,
            targetValue = 1,
            progressSelector = { it.paidOffLoansCount },
            tierLabel = "1"
        ),
        AchievementDefinition(
            id = "payoff_2",
            category = AchievementCategory.LOANS,
            glyph = AchievementGlyph.LOAN_PAYOFF,
            tone = AchievementTone.AMBER,
            titleRes = R.string.ach_payoff_2_title,
            descriptionRes = R.string.ach_payoff_2_desc,
            targetValue = 2,
            progressSelector = { it.paidOffLoansCount },
            tierLabel = "2"
        ),
        AchievementDefinition(
            id = "payoff_3",
            category = AchievementCategory.LOANS,
            glyph = AchievementGlyph.LOAN_PAYOFF,
            tone = AchievementTone.ROSE,
            titleRes = R.string.ach_payoff_3_title,
            descriptionRes = R.string.ach_payoff_3_desc,
            targetValue = 3,
            progressSelector = { it.paidOffLoansCount },
            tierLabel = "3"
        ),
        AchievementDefinition(
            id = "payoff_5",
            category = AchievementCategory.LOANS,
            glyph = AchievementGlyph.LOAN_PAYOFF,
            tone = AchievementTone.INDIGO,
            titleRes = R.string.ach_payoff_5_title,
            descriptionRes = R.string.ach_payoff_5_desc,
            targetValue = 5,
            progressSelector = { it.paidOffLoansCount },
            tierLabel = "5"
        ),
        AchievementDefinition(
            id = "payoff_clean_slate",
            category = AchievementCategory.LOANS,
            glyph = AchievementGlyph.LOAN_PAYOFF,
            tone = AchievementTone.EMERALD,
            titleRes = R.string.ach_payoff_clean_slate_title,
            descriptionRes = R.string.ach_payoff_clean_slate_desc,
            targetValue = 1,
            progressSelector = { if (it.paidOffLoansCount >= 1 && it.activeUnpaidLoansCount == 0) 1 else 0 },
            tierLabel = "0",
            isSurprise = true
        ),

        // Accounts / Banks (Smooth progression + wealth & multi-currency discovery)
        AchievementDefinition(
            id = "bank_1",
            category = AchievementCategory.ACCOUNTS,
            glyph = AchievementGlyph.WALLET_BANK,
            tone = AchievementTone.SKY,
            titleRes = R.string.ach_bank_1_title,
            descriptionRes = R.string.ach_bank_1_desc,
            targetValue = 1,
            progressSelector = { it.userAccountsCount },
            tierLabel = "1"
        ),
        AchievementDefinition(
            id = "bank_2",
            category = AchievementCategory.ACCOUNTS,
            glyph = AchievementGlyph.WALLET_BANK,
            tone = AchievementTone.INDIGO,
            titleRes = R.string.ach_bank_2_title,
            descriptionRes = R.string.ach_bank_2_desc,
            targetValue = 2,
            progressSelector = { it.userAccountsCount },
            tierLabel = "2"
        ),
        AchievementDefinition(
            id = "bank_3",
            category = AchievementCategory.ACCOUNTS,
            glyph = AchievementGlyph.WALLET_BANK,
            tone = AchievementTone.EMERALD,
            titleRes = R.string.ach_bank_3_title,
            descriptionRes = R.string.ach_bank_3_desc,
            targetValue = 3,
            progressSelector = { it.userAccountsCount },
            tierLabel = "3"
        ),
        AchievementDefinition(
            id = "bank_4",
            category = AchievementCategory.ACCOUNTS,
            glyph = AchievementGlyph.WALLET_BANK,
            tone = AchievementTone.ROSE,
            titleRes = R.string.ach_bank_4_title,
            descriptionRes = R.string.ach_bank_4_desc,
            targetValue = 4,
            progressSelector = { it.userAccountsCount },
            tierLabel = "4"
        ),
        AchievementDefinition(
            id = "bank_wealth",
            category = AchievementCategory.ACCOUNTS,
            glyph = AchievementGlyph.WALLET_BANK,
            tone = AchievementTone.AMBER,
            titleRes = R.string.ach_bank_wealth_title,
            descriptionRes = R.string.ach_bank_wealth_desc,
            targetValue = 1,
            progressSelector = { it.wealthAccountsCount },
            tierLabel = "W"
        ),
        AchievementDefinition(
            id = "bank_multi_currency",
            category = AchievementCategory.ACCOUNTS,
            glyph = AchievementGlyph.WALLET_BANK,
            tone = AchievementTone.INDIGO,
            titleRes = R.string.ach_bank_currency_title,
            descriptionRes = R.string.ach_bank_currency_desc,
            targetValue = 2,
            progressSelector = { it.distinctAccountCurrencies },
            tierLabel = "2+",
            isSurprise = true
        ),

        // Finance-dependent Spending Target & Activity
        AchievementDefinition(
            id = "tx_first_3",
            category = AchievementCategory.SPENDING,
            glyph = AchievementGlyph.LEDGER_SPARK,
            tone = AchievementTone.SKY,
            titleRes = R.string.ach_tx_3_title,
            descriptionRes = R.string.ach_tx_3_desc,
            targetValue = 3,
            progressSelector = { it.loggedTransactionsCount },
            tierLabel = "3"
        ),
        AchievementDefinition(
            id = "logger_10",
            category = AchievementCategory.SPENDING,
            glyph = AchievementGlyph.LEDGER_SPARK,
            tone = AchievementTone.AMBER,
            titleRes = R.string.ach_tx_10_title,
            descriptionRes = R.string.ach_tx_10_desc,
            targetValue = 10,
            progressSelector = { it.loggedTransactionsCount },
            tierLabel = "10"
        ),
        AchievementDefinition(
            id = "logger_30",
            category = AchievementCategory.SPENDING,
            glyph = AchievementGlyph.LEDGER_SPARK,
            tone = AchievementTone.ROSE,
            titleRes = R.string.ach_tx_30_title,
            descriptionRes = R.string.ach_tx_30_desc,
            targetValue = 30,
            progressSelector = { it.loggedTransactionsCount },
            tierLabel = "30"
        ),
        AchievementDefinition(
            id = "logger_60",
            category = AchievementCategory.SPENDING,
            glyph = AchievementGlyph.LEDGER_SPARK,
            tone = AchievementTone.INDIGO,
            titleRes = R.string.ach_tx_60_title,
            descriptionRes = R.string.ach_tx_60_desc,
            targetValue = 60,
            progressSelector = { it.loggedTransactionsCount },
            tierLabel = "60"
        ),
        AchievementDefinition(
            id = "spend_under_target",
            category = AchievementCategory.SPENDING,
            glyph = AchievementGlyph.SHIELD_BUDGET,
            tone = AchievementTone.EMERALD,
            titleRes = R.string.ach_spend_target_title,
            descriptionRes = R.string.ach_spend_target_desc,
            targetValue = 1,
            progressSelector = { snap ->
                if (snap.monthlySpendTarget > 0.0 &&
                    snap.monthlyExpenseCount >= 3 &&
                    snap.monthlyExpenseTotal <= snap.monthlySpendTarget
                ) {
                    1
                } else {
                    0
                }
            },
            tierLabel = "%"
        ),
        AchievementDefinition(
            id = "spend_positive_month",
            category = AchievementCategory.SPENDING,
            glyph = AchievementGlyph.SHIELD_BUDGET,
            tone = AchievementTone.AMBER,
            titleRes = R.string.ach_spend_positive_title,
            descriptionRes = R.string.ach_spend_positive_desc,
            targetValue = 1,
            progressSelector = { snap ->
                if (snap.monthlyIncomeTotal > 0.0 &&
                    snap.monthlyExpenseCount >= 3 &&
                    snap.monthlyIncomeTotal > snap.monthlyExpenseTotal
                ) {
                    1
                } else {
                    0
                }
            },
            tierLabel = "+",
            isSurprise = true
        ),

        // Invites (Gift Piggy & Invited Friends — warmth & relatedness without spam pressure)
        AchievementDefinition(
            id = "invite_gift_sent",
            category = AchievementCategory.INVITES,
            glyph = AchievementGlyph.GIFT_INVITE,
            tone = AchievementTone.ROSE,
            titleRes = R.string.ach_invite_share_1_title,
            descriptionRes = R.string.ach_invite_share_1_desc,
            targetValue = 1,
            progressSelector = { maxOf(it.giftSharesCount, it.invitedFriendsCount) },
            tierLabel = "1"
        ),
        AchievementDefinition(
            id = "invite_friend_1",
            category = AchievementCategory.INVITES,
            glyph = AchievementGlyph.GIFT_INVITE,
            tone = AchievementTone.EMERALD,
            titleRes = R.string.ach_invite_friend_1_title,
            descriptionRes = R.string.ach_invite_friend_1_desc,
            targetValue = 1,
            progressSelector = { it.invitedFriendsCount },
            tierLabel = "1"
        ),
        AchievementDefinition(
            id = "invite_active_1",
            category = AchievementCategory.INVITES,
            glyph = AchievementGlyph.GIFT_INVITE,
            tone = AchievementTone.AMBER,
            titleRes = R.string.ach_invite_active_1_title,
            descriptionRes = R.string.ach_invite_active_1_desc,
            targetValue = 1,
            progressSelector = { it.activeInvitedFriendsCount },
            tierLabel = "1+",
            isSurprise = true
        ),
        AchievementDefinition(
            id = "invite_friend_3",
            category = AchievementCategory.INVITES,
            glyph = AchievementGlyph.GIFT_INVITE,
            tone = AchievementTone.SKY,
            titleRes = R.string.ach_invite_friend_3_title,
            descriptionRes = R.string.ach_invite_friend_3_desc,
            targetValue = 3,
            progressSelector = { it.invitedFriendsCount },
            tierLabel = "3"
        ),
        AchievementDefinition(
            id = "invite_friend_5",
            category = AchievementCategory.INVITES,
            glyph = AchievementGlyph.GIFT_INVITE,
            tone = AchievementTone.INDIGO,
            titleRes = R.string.ach_invite_friend_5_title,
            descriptionRes = R.string.ach_invite_friend_5_desc,
            targetValue = 5,
            progressSelector = { it.invitedFriendsCount },
            tierLabel = "5"
        )
    )

    private val WEALTH_ACCOUNT_TYPES = setOf(
        AccountType.INVESTMENT,
        AccountType.ASSET_GOLD,
        AccountType.ASSET_SILVER,
        AccountType.ASSET_PROPERTY,
        AccountType.CERTIFICATE
    )

    fun buildSnapshot(
        currentStreak: Int,
        longestStreak: Int,
        goals: List<Goal>,
        goalTransactions: List<Transaction>,
        loans: List<Loan>,
        loanPayments: List<LoanPayment>,
        userAccounts: List<Account>,
        accountTransactions: List<AccountTransaction>,
        monthlyBudget: Double,
        nowMillis: Long = System.currentTimeMillis(),
        totalActiveDays: Int = 0,
        giftSharesCount: Int = 0,
        invitedFriendsCount: Int = 0,
        activeInvitedFriendsCount: Int = 0
    ): AchievementSnapshot {
        val activeGoals = goals.filter { !it.is_deleted }
        val activeGoalTx = goalTransactions.filter { !it.is_deleted }
        val txByGoal = activeGoalTx.groupBy { it.goalId }

        val completionTimestamps = mutableListOf<Long>()
        var completedGoalsCount = 0
        var maxGoalProgressPercent = 0
        for (goal in activeGoals) {
            if (goal.targetAmount <= 0.0) continue
            val sortedTx = txByGoal[goal.id].orEmpty().sortedBy { it.timestamp }
            var running = 0.0
            var completedAt: Long? = null
            for (tx in sortedTx) {
                running += tx.amount
                if (running >= goal.targetAmount && completedAt == null) {
                    completedAt = tx.timestamp
                }
            }
            val pct = ((running / goal.targetAmount) * 100.0).toInt().coerceIn(0, 100)
            if (pct > maxGoalProgressPercent) {
                maxGoalProgressPercent = pct
            }
            if (running >= goal.targetAmount) {
                completedGoalsCount++
                completionTimestamps.add(completedAt ?: goal.updatedAt)
            }
        }

        val maxIn5Days = computeMaxWithinWindow(completionTimestamps, FIVE_DAYS_MILLIS)

        val activeLoans = loans.filter { !it.is_deleted }
        val activeLoanPayments = loanPayments.filter { !it.is_deleted }
        val paymentsByLoan = activeLoanPayments.groupBy { it.loanId }
        var paidOffLoansCount = 0
        var activeUnpaidLoansCount = 0
        for (loan in activeLoans) {
            val paid = paymentsByLoan[loan.id].orEmpty().sumOf { it.amount }
            val isPaid = loan.isPaidOff || (loan.amount > 0.0 && paid >= loan.amount)
            if (isPaid) {
                paidOffLoansCount++
            } else {
                activeUnpaidLoansCount++
            }
        }

        val nonDeletedAccounts = userAccounts.filter { !it.is_deleted }
        val validUserAccountIds = nonDeletedAccounts.map { it.id }.toSet()
        val activeAccountTx = accountTransactions.filter { !it.is_deleted && it.account_id in validUserAccountIds }
        val wealthAccountsCount = nonDeletedAccounts.count { it.type in WEALTH_ACCOUNT_TYPES }
        val distinctCurrencies = nonDeletedAccounts
            .mapNotNull { it.currency.trim().uppercase(Locale.US).takeIf { c -> c.isNotEmpty() } }
            .distinct()
            .size

        // Current calendar month spending & income window
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val curYear = cal.get(Calendar.YEAR)
        val curMonth = cal.get(Calendar.MONTH)
        val monthCheck = Calendar.getInstance()

        var monthlyExpenseTotal = 0.0
        var monthlyExpenseCount = 0
        var monthlyIncomeTotal = 0.0

        for (tx in activeAccountTx) {
            monthCheck.timeInMillis = tx.timestamp
            if (monthCheck.get(Calendar.YEAR) == curYear && monthCheck.get(Calendar.MONTH) == curMonth) {
                if (tx.amount < 0.0) {
                    monthlyExpenseTotal += abs(tx.amount)
                    monthlyExpenseCount++
                } else if (tx.amount > 0.0) {
                    monthlyIncomeTotal += tx.amount
                }
            }
        }

        val hasCustomBudget = monthlyBudget > 0.0
        // Spend target depends directly on the user's own finances:
        // their configured monthly budget, or 85% of their current month inflows if no budget is set.
        val effectiveSpendTarget = when {
            hasCustomBudget -> monthlyBudget
            monthlyIncomeTotal > 0.0 -> monthlyIncomeTotal * 0.85
            else -> 0.0
        }

        return AchievementSnapshot(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            totalActiveDays = maxOf(totalActiveDays, maxOf(currentStreak, longestStreak)),
            totalGoalsCount = activeGoals.size,
            completedGoalsCount = completedGoalsCount,
            maxGoalsCompletedIn5Days = maxIn5Days,
            goalDepositsCount = activeGoalTx.count { it.amount > 0.0 },
            maxGoalProgressPercent = maxGoalProgressPercent,
            paidOffLoansCount = paidOffLoansCount,
            activeUnpaidLoansCount = activeUnpaidLoansCount,
            loanPaymentsCount = maxOf(activeLoanPayments.size, paidOffLoansCount),
            userAccountsCount = nonDeletedAccounts.size,
            wealthAccountsCount = wealthAccountsCount,
            distinctAccountCurrencies = distinctCurrencies,
            loggedTransactionsCount = activeAccountTx.size + activeGoalTx.size,
            monthlyExpenseTotal = monthlyExpenseTotal,
            monthlyExpenseCount = monthlyExpenseCount,
            monthlyIncomeTotal = monthlyIncomeTotal,
            monthlySpendTarget = effectiveSpendTarget,
            hasCustomBudget = hasCustomBudget,
            giftSharesCount = giftSharesCount,
            invitedFriendsCount = invitedFriendsCount,
            activeInvitedFriendsCount = activeInvitedFriendsCount
        )
    }

    internal fun computeMaxWithinWindow(timestamps: List<Long>, windowMillis: Long): Int {
        if (timestamps.isEmpty()) return 0
        val sorted = timestamps.sorted()
        var left = 0
        var maxCount = 1
        for (right in sorted.indices) {
            while (sorted[right] - sorted[left] > windowMillis) {
                left++
            }
            val count = right - left + 1
            if (count > maxCount) {
                maxCount = count
            }
        }
        return maxCount
    }

    fun evaluateSnapshot(snapshot: AchievementSnapshot): List<AchievementBadgeState> {
        return definitions.map { def ->
            val raw = def.progressSelector(snapshot).coerceAtLeast(0)
            val isSpendBadge = def.id == "spend_under_target"
            AchievementBadgeState(
                definition = def,
                currentValue = raw.coerceAtMost(def.targetValue),
                targetValue = def.targetValue,
                isUnlocked = raw >= def.targetValue,
                dynamicTargetAmount = if (isSpendBadge) snapshot.monthlySpendTarget else null,
                dynamicSpentAmount = if (isSpendBadge) snapshot.monthlyExpenseTotal else null,
                hasCustomBudget = if (isSpendBadge) snapshot.hasCustomBudget else false
            )
        }
    }

    private fun normalizeUserId(userId: String?): String? {
        return userId?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun seenIdsKey(userId: String?): String {
        val normalized = normalizeUserId(userId)
        return if (normalized != null) "${KEY_SEEN_IDS}_$normalized" else KEY_SEEN_IDS
    }

    private fun baselineKey(userId: String?): String {
        val normalized = normalizeUserId(userId)
        return if (normalized != null) "${KEY_BASELINE_INITIALIZED}_$normalized" else KEY_BASELINE_INITIALIZED
    }

    /**
     * Re-evaluates all achievements from current app state.
     * On first initialization for a user, existing earned badges are seeded silently so updating
     * users aren't spammed with popups; every subsequent new unlock is queued once and saved
     * locally so signing out and signing back in never replays already-displayed achievements.
     */
    fun refresh(
        context: Context,
        snapshot: AchievementSnapshot,
        allowQueueing: Boolean = true,
        userId: String? = null
    ): List<AchievementBadgeState> {
        val evaluated = evaluateSnapshot(snapshot)
        _badges.value = evaluated

        if (!allowQueueing) {
            return evaluated
        }

        val normalizedUserId = normalizeUserId(userId)
        val unlockedNow = evaluated.filter { it.isUnlocked }
        val additions = synchronized(prefsLock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val userSeenKey = seenIdsKey(normalizedUserId)
            val userBaselineKey = baselineKey(normalizedUserId)

            var initialized = prefs.getBoolean(userBaselineKey, false)
            val seenIds = prefs.getStringSet(userSeenKey, null)?.toMutableSet() ?: mutableSetOf()

            // One-time migration of pre-per-user seen IDs so existing users keep their history
            // without leaking those IDs onto a different account signing in later.
            if (!initialized && normalizedUserId != null &&
                prefs.getBoolean(KEY_BASELINE_INITIALIZED, false) &&
                !prefs.getBoolean(KEY_LEGACY_MIGRATED, false)
            ) {
                val legacySeen = prefs.getStringSet(KEY_SEEN_IDS, emptySet()).orEmpty()
                seenIds.addAll(legacySeen)
                initialized = true
                prefs.edit()
                    .putBoolean(userBaselineKey, true)
                    .putStringSet(userSeenKey, HashSet(seenIds))
                    .putBoolean(KEY_LEGACY_MIGRATED, true)
                    .apply()
            }

            if (!initialized) {
                val allUnlockedIds = HashSet(seenIds).apply {
                    addAll(unlockedNow.map { it.definition.id })
                }
                prefs.edit()
                    .putBoolean(userBaselineKey, true)
                    .putStringSet(userSeenKey, allUnlockedIds)
                    .apply()
                return@synchronized emptyList()
            }

            val newlyUnlocked = unlockedNow.filter { it.definition.id !in seenIds }
            if (newlyUnlocked.isEmpty()) {
                return@synchronized emptyList()
            }

            seenIds.addAll(newlyUnlocked.map { it.definition.id })
            prefs.edit()
                .putStringSet(userSeenKey, HashSet(seenIds))
                .apply()

            val existingQueueIds = _pendingUnlockQueue.value.map { it.definition.id }.toSet()
            newlyUnlocked.filter { it.definition.id !in existingQueueIds }
        }

        if (additions.isNotEmpty()) {
            _pendingUnlockQueue.value = _pendingUnlockQueue.value + additions
        }
        return evaluated
    }

    /**
     * Permanently records locally that [badgeId] has been displayed for [userId] (or the legacy
     * global scope when signed out/unspecified) so it is never shown again after sign-out/sign-in.
     */
    fun markBadgeDisplayed(
        context: Context,
        badgeId: String,
        userId: String? = null
    ) {
        if (badgeId.isBlank()) return
        val normalizedUserId = normalizeUserId(userId)
        synchronized(prefsLock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val userSeenKey = seenIdsKey(normalizedUserId)
            val userBaselineKey = baselineKey(normalizedUserId)
            val seenIds = prefs.getStringSet(userSeenKey, null)?.toMutableSet() ?: mutableSetOf()
            if (seenIds.add(badgeId) || !prefs.getBoolean(userBaselineKey, false)) {
                prefs.edit()
                    .putBoolean(userBaselineKey, true)
                    .putStringSet(userSeenKey, HashSet(seenIds))
                    .apply()
            }
        }
    }

    fun isBadgeDisplayed(
        context: Context,
        badgeId: String,
        userId: String? = null
    ): Boolean {
        if (badgeId.isBlank()) return false
        val normalizedUserId = normalizeUserId(userId)
        return synchronized(prefsLock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getStringSet(seenIdsKey(normalizedUserId), emptySet())?.contains(badgeId) == true
        }
    }

    fun consumeNextPendingUnlock() {
        val cur = _pendingUnlockQueue.value
        if (cur.isNotEmpty()) {
            _pendingUnlockQueue.value = cur.drop(1)
        }
    }

    /**
     * Clears only in-memory session state on sign-out while preserving locally stored
     * displayed achievement IDs so returning users are never re-shown old celebration popups.
     */
    fun clearSessionState() {
        _badges.value = emptyList()
        _pendingUnlockQueue.value = emptyList()
    }

    /**
     * Clears both in-memory state and persisted achievement history.
     * Intended for tests and full local resets, NOT routine sign-out.
     */
    fun clear(context: Context) {
        synchronized(prefsLock) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        }
        _badges.value = emptyList()
        _pendingUnlockQueue.value = emptyList()
    }

    fun currentMonthLabel(locale: Locale = Locale.getDefault()): String {
        return SimpleDateFormat("MMMM", locale).format(Calendar.getInstance().time)
    }
}
