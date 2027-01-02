package com.oryno.piggy_ledger.analytics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationAnalyticsTest {

    @Test
    fun stablePhraseId_formatsMotivationAndFallbackPrefixes() {
        assertEquals("mot_00", NotificationAnalytics.stablePhraseId("motivation", 0))
        assertEquals("mot_07", NotificationAnalytics.stablePhraseId("motivation", 7))
        assertEquals("mot_14", NotificationAnalytics.stablePhraseId("motivation", 14))
        assertEquals("str_03", NotificationAnalytics.stablePhraseId("streak_warning", 3))
        assertNull(NotificationAnalytics.stablePhraseId("motivation", -1))
    }

    @Test
    fun selectConversionCandidate_picksMostRecentUnconvertedWithin2Hours() {
        val now = 10_000_000L
        val local = NotificationAnalytics.ConversionCandidate(
            source = NotificationAnalytics.SOURCE_LOCAL,
            notifId = "loc-1",
            type = "goal_reminder",
            phraseId = null,
            sentAtMs = now - 60_000L * 45L,
            alreadyConverted = false
        )
        val fcm = NotificationAnalytics.ConversionCandidate(
            source = NotificationAnalytics.SOURCE_FCM,
            notifId = "fcm-1",
            type = "announcement",
            phraseId = null,
            sentAtMs = now - 60_000L * 15L,
            alreadyConverted = false
        )

        val picked = NotificationAnalytics.selectConversionCandidate(local, fcm, now)
        assertNotNull(picked)
        assertEquals("fcm-1", picked?.notifId)
        assertEquals(NotificationAnalytics.SOURCE_FCM, picked?.source)
    }

    @Test
    fun selectConversionCandidate_ignoresAlreadyConvertedOrExpired() {
        val now = 10_000_000L
        val expiredLocal = NotificationAnalytics.ConversionCandidate(
            source = NotificationAnalytics.SOURCE_LOCAL,
            notifId = "loc-old",
            type = "motivation",
            phraseId = "mot_01",
            sentAtMs = now - NotificationAnalytics.CONVERSION_WINDOW_MS - 1L,
            alreadyConverted = false
        )
        val convertedFcm = NotificationAnalytics.ConversionCandidate(
            source = NotificationAnalytics.SOURCE_FCM,
            notifId = "fcm-done",
            type = "announcement",
            phraseId = null,
            sentAtMs = now - 60_000L * 5L,
            alreadyConverted = true
        )

        assertNull(NotificationAnalytics.selectConversionCandidate(expiredLocal, convertedFcm, now))
    }

    @Test
    fun selectConversionCandidate_keepsLocalWhenFcmIsOlderOrAlreadyConverted() {
        val now = 10_000_000L
        val local = NotificationAnalytics.ConversionCandidate(
            source = NotificationAnalytics.SOURCE_LOCAL,
            notifId = "loc-2",
            type = "streak_warning",
            phraseId = null,
            sentAtMs = now - 60_000L * 30L,
            alreadyConverted = false
        )
        val convertedFcm = NotificationAnalytics.ConversionCandidate(
            source = NotificationAnalytics.SOURCE_FCM,
            notifId = "fcm-2",
            type = "announcement",
            phraseId = null,
            sentAtMs = now - 60_000L * 5L,
            alreadyConverted = true
        )

        val picked = NotificationAnalytics.selectConversionCandidate(local, convertedFcm, now)
        assertNotNull(picked)
        assertEquals("loc-2", picked?.notifId)
        assertEquals(NotificationAnalytics.SOURCE_LOCAL, picked?.source)
    }

    @Test
    fun computePermissionDiff_returnsNullWhenUnchanged() {
        val channels = mapOf(
            "daily_reminders" to true,
            "daily_motivation" to false
        )
        val diff = NotificationAnalytics.computePermissionDiff(
            prevGlobal = true,
            currGlobal = true,
            prevChannels = channels,
            currChannels = channels
        )
        assertNull(diff)
    }

    @Test
    fun computePermissionDiff_reportsGlobalAndChannelChanges() {
        val diff = NotificationAnalytics.computePermissionDiff(
            prevGlobal = true,
            currGlobal = false,
            prevChannels = mapOf(
                "daily_reminders" to true,
                "daily_motivation" to true,
                "subscription_reminders" to true
            ),
            currChannels = mapOf(
                "daily_reminders" to true,
                "daily_motivation" to false,
                "subscription_reminders" to true
            )
        )
        assertNotNull(diff)
        assertEquals(NotificationAnalytics.SOURCE_LOCAL, diff?.get("source"))
        assertEquals(false, diff?.get("global_enabled"))
        assertEquals(true, diff?.get("global_changed"))
        assertEquals("daily_motivation", diff?.get("changed_channels"))
        assertEquals(false, diff?.get("channel_daily_motivation"))
    }
}
