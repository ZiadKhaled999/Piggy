package com.oryno.piggy_ledger.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AchievementsManagerTest {

    @Before
    fun setUp() {
        AchievementsManager.clear(RuntimeEnvironment.getApplication())
    }

    @Test
    fun buildSnapshot_detectsTwoGoalsInFiveDaysSprintAndRejectsSixDaysApart() {
        val day = 24L * 60L * 60L * 1000L
        val base = 1_767_225_600_000L // Jan 1, 2026 UTC

        val g1 = Goal(id = "g1", name = "A", targetAmount = 100.0)
        val g2 = Goal(id = "g2", name = "B", targetAmount = 100.0)

        val closeTx = listOf(
            Transaction(id = "t1", goalId = "g1", amount = 100.0, note = "", timestamp = base),
            Transaction(id = "t2", goalId = "g2", amount = 100.0, note = "", timestamp = base + 4 * day)
        )
        val closeSnap = AchievementsManager.buildSnapshot(
            currentStreak = 1,
            longestStreak = 1,
            goals = listOf(g1, g2),
            goalTransactions = closeTx,
            loans = emptyList(),
            loanPayments = emptyList(),
            userAccounts = emptyList(),
            accountTransactions = emptyList(),
            monthlyBudget = 0.0,
            nowMillis = base + 4 * day
        )
        assertEquals(2, closeSnap.completedGoalsCount)
        assertEquals(2, closeSnap.maxGoalsCompletedIn5Days)

        val farTx = listOf(
            Transaction(id = "t1", goalId = "g1", amount = 100.0, note = "", timestamp = base),
            Transaction(id = "t2", goalId = "g2", amount = 100.0, note = "", timestamp = base + 6 * day)
        )
        val farSnap = AchievementsManager.buildSnapshot(
            currentStreak = 1,
            longestStreak = 1,
            goals = listOf(g1, g2),
            goalTransactions = farTx,
            loans = emptyList(),
            loanPayments = emptyList(),
            userAccounts = emptyList(),
            accountTransactions = emptyList(),
            monthlyBudget = 0.0,
            nowMillis = base + 6 * day
        )
        assertEquals(2, farSnap.completedGoalsCount)
        assertEquals(1, farSnap.maxGoalsCompletedIn5Days)
    }

    @Test
    fun evaluateSnapshot_unlocksStreaksPayoffsAccountsAndFinanceSpendTarget() {
        val snap = AchievementSnapshot(
            currentStreak = 15,
            longestStreak = 15,
            completedGoalsCount = 2,
            maxGoalsCompletedIn5Days = 2,
            paidOffLoansCount = 2,
            userAccountsCount = 2,
            loggedTransactionsCount = 12,
            monthlyExpenseTotal = 4000.0,
            monthlyExpenseCount = 5,
            monthlySpendTarget = 6000.0,
            hasCustomBudget = true
        )
        val map = AchievementsManager.evaluateSnapshot(snap).associateBy { it.definition.id }

        assertTrue(map["streak_5"]!!.isUnlocked)
        assertTrue(map["streak_10"]!!.isUnlocked)
        assertTrue(map["streak_15"]!!.isUnlocked)
        assertFalse(map["streak_30"]!!.isUnlocked)
        assertFalse(map["streak_50"]!!.isUnlocked)

        assertTrue(map["goal_first"]!!.isUnlocked)
        assertTrue(map["goal_sprint_2_in_5d"]!!.isUnlocked)
        assertFalse(map["goal_master_5"]!!.isUnlocked)

        assertTrue(map["payoff_1"]!!.isUnlocked)
        assertTrue(map["payoff_2"]!!.isUnlocked)
        assertFalse(map["payoff_5"]!!.isUnlocked)

        assertTrue(map["bank_1"]!!.isUnlocked)
        assertTrue(map["bank_2"]!!.isUnlocked)
        assertFalse(map["bank_4"]!!.isUnlocked)

        assertTrue(map["spend_under_target"]!!.isUnlocked)
        assertTrue(map["logger_10"]!!.isUnlocked)
        assertFalse(map["logger_30"]!!.isUnlocked)
    }

    @Test
    fun refresh_seedsBaselineSilentlyThenQueuesOnlyNewUnlocks() {
        val context = RuntimeEnvironment.getApplication()
        val initial = AchievementSnapshot(currentStreak = 5, longestStreak = 5, userAccountsCount = 1)
        AchievementsManager.refresh(context, initial)
        assertTrue(AchievementsManager.pendingUnlockQueue.value.isEmpty())

        val updated = initial.copy(userAccountsCount = 2, paidOffLoansCount = 2)
        AchievementsManager.refresh(context, updated)
        val queuedIds = AchievementsManager.pendingUnlockQueue.value.map { it.definition.id }.toSet()
        assertTrue(queuedIds.contains("bank_2"))
        assertTrue(queuedIds.contains("payoff_1"))
        assertTrue(queuedIds.contains("payoff_2"))
        assertFalse(queuedIds.contains("streak_5"))

        val beforeSize = AchievementsManager.pendingUnlockQueue.value.size
        AchievementsManager.consumeNextPendingUnlock()
        assertEquals(beforeSize - 1, AchievementsManager.pendingUnlockQueue.value.size)

        // Calling refresh again with same snapshot must not re-queue already seen badges
        AchievementsManager.refresh(context, updated)
        assertEquals(beforeSize - 1, AchievementsManager.pendingUnlockQueue.value.size)
    }

    @Test
    fun evaluateSnapshot_unlocksNewPsychologyBadgesAndInvitesCategory() {
        val snap = AchievementSnapshot(
            currentStreak = 21,
            longestStreak = 21,
            totalActiveDays = 14,
            completedGoalsCount = 3,
            goalDepositsCount = 4,
            maxGoalProgressPercent = 65,
            paidOffLoansCount = 3,
            activeUnpaidLoansCount = 0,
            loanPaymentsCount = 3,
            userAccountsCount = 3,
            wealthAccountsCount = 1,
            distinctAccountCurrencies = 2,
            loggedTransactionsCount = 60,
            monthlyExpenseTotal = 2000.0,
            monthlyExpenseCount = 4,
            monthlyIncomeTotal = 5000.0,
            monthlySpendTarget = 4000.0,
            hasCustomBudget = true,
            giftSharesCount = 1,
            invitedFriendsCount = 3,
            activeInvitedFriendsCount = 1
        )
        val map = AchievementsManager.evaluateSnapshot(snap).associateBy { it.definition.id }

        // Streaks
        assertTrue(map["streak_1"]!!.isUnlocked)
        assertTrue(map["streak_21"]!!.isUnlocked)
        assertTrue(map["streak_total_14"]!!.isUnlocked)
        assertTrue(map["streak_total_14"]!!.definition.isSurprise)

        // Goals
        assertTrue(map["goal_seed"]!!.isUnlocked)
        assertTrue(map["goal_halfway"]!!.isUnlocked)
        assertTrue(map["goal_3"]!!.isUnlocked)

        // Payoffs
        assertTrue(map["payoff_payment_1"]!!.isUnlocked)
        assertTrue(map["payoff_3"]!!.isUnlocked)
        assertTrue(map["payoff_clean_slate"]!!.isUnlocked)

        // Accounts
        assertTrue(map["bank_3"]!!.isUnlocked)
        assertTrue(map["bank_wealth"]!!.isUnlocked)
        assertTrue(map["bank_multi_currency"]!!.isUnlocked)

        // Spending
        assertTrue(map["tx_first_3"]!!.isUnlocked)
        assertTrue(map["logger_60"]!!.isUnlocked)
        assertTrue(map["spend_positive_month"]!!.isUnlocked)

        // Invites
        assertTrue(map["invite_gift_sent"]!!.isUnlocked)
        assertTrue(map["invite_friend_1"]!!.isUnlocked)
        assertTrue(map["invite_active_1"]!!.isUnlocked)
        assertTrue(map["invite_friend_3"]!!.isUnlocked)
        assertFalse(map["invite_friend_5"]!!.isUnlocked)
    }

    @Test
    fun buildSnapshot_derivesWealthCurrenciesGoalProgressAndCleanLoanSlate() {
        val goals = listOf(Goal(id = "g1", name = "Trip", targetAmount = 1000.0))
        val goalTx = listOf(Transaction(id = "gt1", goalId = "g1", amount = 550.0, note = "seed"))
        val loans = listOf(Loan(id = "l1", type = LoanType.BORROWED, amount = 500.0, contactName = "Ali", note = "", isPaidOff = true))
        val accounts = listOf(
            Account(id = "a1", name = "Bank", type = AccountType.BANK, icon_color = "#000000", currency = "EGP", starting_balance = 1000.0),
            Account(id = "a2", name = "Gold", type = AccountType.ASSET_GOLD, icon_color = "#000000", currency = "USD", starting_balance = 500.0)
        )
        val snap = AchievementsManager.buildSnapshot(
            currentStreak = 2,
            longestStreak = 2,
            goals = goals,
            goalTransactions = goalTx,
            loans = loans,
            loanPayments = emptyList(),
            userAccounts = accounts,
            accountTransactions = emptyList(),
            monthlyBudget = 0.0,
            totalActiveDays = 6,
            giftSharesCount = 1,
            invitedFriendsCount = 1,
            activeInvitedFriendsCount = 0
        )

        assertEquals(1, snap.goalDepositsCount)
        assertEquals(55, snap.maxGoalProgressPercent)
        assertEquals(1, snap.paidOffLoansCount)
        assertEquals(0, snap.activeUnpaidLoansCount)
        assertEquals(1, snap.wealthAccountsCount)
        assertEquals(2, snap.distinctAccountCurrencies)
        assertEquals(6, snap.totalActiveDays)
        assertEquals(1, snap.giftSharesCount)
        assertEquals(1, snap.invitedFriendsCount)

        val evaluated = AchievementsManager.evaluateSnapshot(snap).associateBy { it.definition.id }
        assertTrue(evaluated["goal_seed"]!!.isUnlocked)
        assertTrue(evaluated["goal_halfway"]!!.isUnlocked)
        assertTrue(evaluated["payoff_clean_slate"]!!.isUnlocked)
        assertTrue(evaluated["bank_wealth"]!!.isUnlocked)
        assertTrue(evaluated["bank_multi_currency"]!!.isUnlocked)
        assertTrue(evaluated["invite_gift_sent"]!!.isUnlocked)
        assertTrue(evaluated["invite_friend_1"]!!.isUnlocked)
    }

    @Test
    fun installReferrerManager_tracksGiftSharesAndUserScopedInvitedStats() {
        val context = RuntimeEnvironment.getApplication()
        com.oryno.piggy_ledger.service.InstallReferrerManager.clearUserReferralStats(context)

        com.oryno.piggy_ledger.service.InstallReferrerManager.recordGiftShare(context)
        com.oryno.piggy_ledger.service.InstallReferrerManager.saveInvitedStats(context, "user_1", 3, 2)

        val statsSameUser = com.oryno.piggy_ledger.service.InstallReferrerManager
            .getReferralAchievementStats(context, "user_1")
        assertEquals(Triple(1, 3, 2), statsSameUser)

        val statsOtherUser = com.oryno.piggy_ledger.service.InstallReferrerManager
            .getReferralAchievementStats(context, "user_2")
        assertEquals(Triple(1, 0, 0), statsOtherUser)
    }

    @Test
    fun clearSessionState_preservesDisplayedBadgesAcrossSignOutAndResync() {
        val context = RuntimeEnvironment.getApplication()
        val userId = "user_alpha"

        // Initial baseline with 1 earned badge (seeded silently)
        val initial = AchievementSnapshot(currentStreak = 1, longestStreak = 1)
        AchievementsManager.refresh(context, initial, allowQueueing = true, userId = userId)
        assertTrue(AchievementsManager.pendingUnlockQueue.value.isEmpty())

        // User earns more badges
        val earned = AchievementSnapshot(
            currentStreak = 5,
            longestStreak = 5,
            userAccountsCount = 2,
            paidOffLoansCount = 1
        )
        AchievementsManager.refresh(context, earned, allowQueueing = true, userId = userId)
        val firstBatch = AchievementsManager.pendingUnlockQueue.value.map { it.definition.id }.toSet()
        assertTrue(firstBatch.contains("streak_5"))
        assertTrue(firstBatch.contains("bank_2"))
        assertTrue(firstBatch.contains("payoff_1"))

        firstBatch.forEach { badgeId ->
            AchievementsManager.markBadgeDisplayed(context, badgeId, userId = userId)
            assertTrue(AchievementsManager.isBadgeDisplayed(context, badgeId, userId = userId))
        }

        // Simulate sign-out wipeLocalData() -> clears in-memory session only
        AchievementsManager.clearSessionState()
        assertTrue(AchievementsManager.pendingUnlockQueue.value.isEmpty())
        assertTrue(AchievementsManager.badges.value.isEmpty())

        // Simulate fresh empty DB right after sign-in, then cloud sync restoring all earned badges
        AchievementsManager.refresh(context, AchievementSnapshot(), allowQueueing = true, userId = userId)
        assertTrue(AchievementsManager.pendingUnlockQueue.value.isEmpty())

        AchievementsManager.refresh(context, earned, allowQueueing = true, userId = userId)
        assertTrue(AchievementsManager.pendingUnlockQueue.value.isEmpty())

        // Only a genuinely new badge earned later should queue
        val later = earned.copy(userAccountsCount = 3)
        AchievementsManager.refresh(context, later, allowQueueing = true, userId = userId)
        val laterQueue = AchievementsManager.pendingUnlockQueue.value.map { it.definition.id }.toSet()
        assertEquals(setOf("bank_3"), laterQueue)
    }

    @Test
    fun refresh_migratesLegacySeenIdsOnceWithoutLeakingToOtherUser() {
        val context = RuntimeEnvironment.getApplication()

        // Seed legacy global prefs as if written by an older app version
        val legacy = AchievementSnapshot(currentStreak = 5, longestStreak = 5, userAccountsCount = 1)
        AchievementsManager.refresh(context, legacy, allowQueueing = true, userId = null)

        // First signed-in user inherits legacy seen IDs
        AchievementsManager.refresh(context, legacy, allowQueueing = true, userId = "user_one")
        assertTrue(AchievementsManager.isBadgeDisplayed(context, "streak_5", userId = "user_one"))
        assertTrue(AchievementsManager.isBadgeDisplayed(context, "bank_1", userId = "user_one"))

        // Second user does NOT inherit user_one's legacy seen IDs
        assertFalse(AchievementsManager.isBadgeDisplayed(context, "streak_5", userId = "user_two"))
        AchievementsManager.refresh(context, AchievementSnapshot(), allowQueueing = true, userId = "user_two")
        assertTrue(AchievementsManager.pendingUnlockQueue.value.isEmpty())
    }

    @Test
    fun refresh_withAllowQueueingFalse_doesNotInitializeBaselineOrQueue() {
        val context = RuntimeEnvironment.getApplication()
        val earned = AchievementSnapshot(currentStreak = 5, longestStreak = 5, userAccountsCount = 2)

        // Signed-out transient empty refresh must not lock in an empty baseline
        AchievementsManager.refresh(context, AchievementSnapshot(), allowQueueing = false, userId = "user_x")
        assertTrue(AchievementsManager.pendingUnlockQueue.value.isEmpty())

        // First signed-in refresh should still seed existing earned badges silently
        AchievementsManager.refresh(context, earned, allowQueueing = true, userId = "user_x")
        assertTrue(AchievementsManager.pendingUnlockQueue.value.isEmpty())
        assertTrue(AchievementsManager.isBadgeDisplayed(context, "streak_5", userId = "user_x"))
    }
}
