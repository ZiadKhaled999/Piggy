package com.oryno.piggy_ledger.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NotificationEngagementPolicyTest {

    private fun baseInput() = NotificationEngagementPolicy.EveningInput(
        daysSinceLastOpenOrLog = 1L,
        hasSentPauseNoticeThisGap = false,
        hasEveningSentToday = false,
        hasFinancialAlertTodayOrDue = false,
        currentStreak = 1,
        hasLoggedToday = false,
        hasOpenedToday = false,
        consecutiveMissedDays = 1,
        hasSentStartFreshThisGap = false,
        hasClosestIncompleteGoal = false
    )

    @Test
    fun evaluateEveningDecision_financialAlertAlwaysWinsEvenPast7DayCutoff() {
        val input = baseInput().copy(
            daysSinceLastOpenOrLog = 14L,
            hasSentPauseNoticeThisGap = true,
            hasEveningSentToday = true,
            hasFinancialAlertTodayOrDue = true,
            currentStreak = 5,
            hasClosestIncompleteGoal = true
        )
        assertEquals(
            NotificationEngagementPolicy.EveningDecision.FinancialAlertPriority,
            NotificationEngagementPolicy.evaluateEveningDecision(input)
        )
    }

    @Test
    fun evaluateEveningDecision_skipsWhenEveningAlreadySentToday() {
        val input = baseInput().copy(
            hasEveningSentToday = true,
            currentStreak = 5,
            hasClosestIncompleteGoal = true
        )
        assertEquals(
            NotificationEngagementPolicy.EveningDecision.Skip,
            NotificationEngagementPolicy.evaluateEveningDecision(input)
        )
    }

    @Test
    fun evaluateEveningDecision_7DayCutoffSendsPauseNoticeOnceThenSkips() {
        val firstDay7 = baseInput().copy(
            daysSinceLastOpenOrLog = 7L,
            hasSentPauseNoticeThisGap = false,
            currentStreak = 1,
            consecutiveMissedDays = 7,
            hasClosestIncompleteGoal = true
        )
        assertEquals(
            NotificationEngagementPolicy.EveningDecision.SendPauseNotice,
            NotificationEngagementPolicy.evaluateEveningDecision(firstDay7)
        )

        val day8 = firstDay7.copy(
            daysSinceLastOpenOrLog = 8L,
            hasSentPauseNoticeThisGap = true
        )
        assertEquals(
            NotificationEngagementPolicy.EveningDecision.Skip,
            NotificationEngagementPolicy.evaluateEveningDecision(day8)
        )
    }

    @Test
    fun evaluateEveningDecision_streakAtRiskFiresBeforeStreakBreaks() {
        val input = baseInput().copy(
            currentStreak = 4,
            hasLoggedToday = false,
            consecutiveMissedDays = 1,
            hasClosestIncompleteGoal = true
        )
        assertEquals(
            NotificationEngagementPolicy.EveningDecision.SendStreakAtRisk(4),
            NotificationEngagementPolicy.evaluateEveningDecision(input)
        )
    }

    @Test
    fun evaluateEveningDecision_missed2To6DaysSendsStartFreshOnceThenFallsBackToGoal() {
        val startFresh = baseInput().copy(
            daysSinceLastOpenOrLog = 3L,
            currentStreak = 1,
            consecutiveMissedDays = 3,
            hasSentStartFreshThisGap = false,
            hasClosestIncompleteGoal = true
        )
        assertEquals(
            NotificationEngagementPolicy.EveningDecision.SendStartFresh(3),
            NotificationEngagementPolicy.evaluateEveningDecision(startFresh)
        )

        val afterStartFresh = startFresh.copy(hasSentStartFreshThisGap = true)
        assertEquals(
            NotificationEngagementPolicy.EveningDecision.SendGoalReminder,
            NotificationEngagementPolicy.evaluateEveningDecision(afterStartFresh)
        )
    }

    @Test
    fun evaluateEveningDecision_motivationOnlyFiresWhenNothingAboveMatchesAndInactiveToday() {
        val idleToday = baseInput().copy(
            hasLoggedToday = false,
            hasOpenedToday = false,
            hasClosestIncompleteGoal = false
        )
        assertEquals(
            NotificationEngagementPolicy.EveningDecision.SendMotivation,
            NotificationEngagementPolicy.evaluateEveningDecision(idleToday)
        )

        assertEquals(
            NotificationEngagementPolicy.EveningDecision.Skip,
            NotificationEngagementPolicy.evaluateEveningDecision(idleToday.copy(hasLoggedToday = true))
        )
        assertEquals(
            NotificationEngagementPolicy.EveningDecision.Skip,
            NotificationEngagementPolicy.evaluateEveningDecision(idleToday.copy(hasOpenedToday = true))
        )
    }

    @Test
    fun selectPhraseIndex_excludesPhrasesWithin14DaysAndFallsBackToLeastRecentlyUsed() {
        val today = 100L
        val history = mapOf(
            0 to 99L, // 1 day ago (excluded)
            1 to 90L, // 10 days ago (excluded)
            2 to 86L  // 14 days ago (eligible)
        )
        assertEquals(
            2,
            NotificationEngagementPolicy.selectPhraseIndex(
                history = history,
                totalPhrases = 3,
                todayEpochDay = today,
                cooldownDays = 14L,
                random = Random(42)
            )
        )

        // All phrases inside cooldown -> pick least recently used (index 2, day 88)
        val allRecent = mapOf(
            0 to 99L,
            1 to 95L,
            2 to 88L
        )
        assertEquals(
            2,
            NotificationEngagementPolicy.selectPhraseIndex(
                history = allRecent,
                totalPhrases = 3,
                todayEpochDay = today,
                cooldownDays = 14L,
                random = Random(42)
            )
        )
    }

    @Test
    fun isWithinConversionWindow_enforces2HourLimitAndSingleAttribution() {
        val sentAt = 1_000_000L
        val twoHours = NotificationEngagementPolicy.CONVERSION_WINDOW_MS

        assertTrue(NotificationEngagementPolicy.isWithinConversionWindow(sentAt, sentAt + 5_000L, alreadyConverted = false))
        assertTrue(NotificationEngagementPolicy.isWithinConversionWindow(sentAt, sentAt + twoHours, alreadyConverted = false))
        assertFalse(NotificationEngagementPolicy.isWithinConversionWindow(sentAt, sentAt + twoHours + 1L, alreadyConverted = false))
        assertFalse(NotificationEngagementPolicy.isWithinConversionWindow(sentAt, sentAt + 5_000L, alreadyConverted = true))
        assertFalse(NotificationEngagementPolicy.isWithinConversionWindow(sentAt, sentAt - 1_000L, alreadyConverted = false))
    }

    @Test
    fun notificationScheduler_eveningCheckInUsesRetiredStreakRequestCode() {
        assertEquals(
            2001,
            NotificationScheduler.alarmRequestCode(NotificationWorker.TYPE_EVENING_CHECK_IN, NotificationScheduler.EVENING_CHECK_IN_HOUR)
        )
    }
}
