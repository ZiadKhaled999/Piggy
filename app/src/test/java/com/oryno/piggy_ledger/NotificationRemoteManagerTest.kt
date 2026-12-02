package com.oryno.piggy_ledger

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.oryno.piggy_ledger.data.NotificationItem
import com.oryno.piggy_ledger.data.NotificationRemoteManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationRemoteManagerTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("piggy_notifications_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun matchesRegion_supportsGlobalSingleAndMultipleCountries() {
        assertTrue(NotificationRemoteManager.matchesRegion("", "EG"))
        assertTrue(NotificationRemoteManager.matchesRegion("all", "US"))
        assertTrue(NotificationRemoteManager.matchesRegion("EG", "eg"))
        assertFalse(NotificationRemoteManager.matchesRegion("EG", "US"))

        // Multiple selected countries
        assertTrue(NotificationRemoteManager.matchesRegion("EG, SA, AE", "SA"))
        assertTrue(NotificationRemoteManager.matchesRegion("EG, SA, AE", "AE"))
        assertFalse(NotificationRemoteManager.matchesRegion("EG, SA, AE", "GB"))
        assertFalse(NotificationRemoteManager.matchesRegion("EG, SA, AE", ""))
    }

    @Test
    fun matchesUser_supportsEmailAndClerkUserId() {
        assertTrue(NotificationRemoteManager.matchesUser("", "ahmed@example.com", "user_123"))
        assertTrue(NotificationRemoteManager.matchesUser("Ahmed@Example.com", "ahmed@example.com", "user_123"))
        assertTrue(NotificationRemoteManager.matchesUser("user_123", "ahmed@example.com", "user_123"))
        assertTrue(NotificationRemoteManager.matchesUser("other@mail.com, user_123", "ahmed@example.com", "user_123"))

        assertFalse(NotificationRemoteManager.matchesUser("someone@mail.com", "ahmed@example.com", "user_123"))
        assertFalse(NotificationRemoteManager.matchesUser("user_999", "", ""))
    }

    @Test
    fun matchesNotificationTarget_appliesAllFiltersTogether() {
        val targeted = NotificationItem(
            id = "n1",
            title = "Offer",
            body = "Special offer",
            targetAudience = "free",
            targetRegion = "EG, SA",
            targetUser = "user_abc",
            status = "active",
            expiresAt = null
        )

        assertTrue(
            NotificationRemoteManager.matchesNotificationTarget(
                item = targeted,
                isPremium = false,
                region = "EG",
                userEmail = "test@example.com",
                userId = "user_abc",
                now = Date(1700000000000L)
            )
        )

        // Fails if pro user when targeting free
        assertFalse(
            NotificationRemoteManager.matchesNotificationTarget(
                item = targeted,
                isPremium = true,
                region = "EG",
                userEmail = "test@example.com",
                userId = "user_abc",
                now = Date(1700000000000L)
            )
        )

        // Fails if outside selected countries
        assertFalse(
            NotificationRemoteManager.matchesNotificationTarget(
                item = targeted,
                isPremium = false,
                region = "US",
                userEmail = "test@example.com",
                userId = "user_abc",
                now = Date(1700000000000L)
            )
        )
    }

    @Test
    fun processNotifications_firesOnlyOncePerNotificationId() {
        val targeted = NotificationItem(
            id = "promo_once_1",
            title = "One Time Promo",
            body = "Limited targeted alert",
            targetAudience = "all",
            targetRegion = "EG",
            targetUser = "user_abc",
            status = "active"
        )

        val firstCount = NotificationRemoteManager.processNotifications(
            context = context,
            notifications = listOf(targeted),
            isPremium = false,
            region = "EG",
            userEmail = "test@example.com",
            userId = "user_abc"
        )
        assertEquals(1, firstCount)

        // Subsequent app opens / worker runs must NOT re-fire the same notification
        val secondCount = NotificationRemoteManager.processNotifications(
            context = context,
            notifications = listOf(targeted),
            isPremium = false,
            region = "EG",
            userEmail = "test@example.com",
            userId = "user_abc"
        )
        assertEquals(0, secondCount)
    }

    @Test
    fun unreadBadgeCount_clearsAfterInboxSeenOrReadAndStaysCleared() {
        val json = """
            {
              "notifications": [
                {
                  "id": "t_badge_1",
                  "title": "Targeted",
                  "body": "Hello",
                  "target_audience": "all",
                  "target_region": "EG",
                  "target_user": "user_abc",
                  "status": "active"
                }
              ]
            }
        """.trimIndent()
        context.getSharedPreferences("piggy_notifications_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("notifications_json", json)
            .commit()

        assertEquals(
            1,
            NotificationRemoteManager.getUnreadBadgeCount(
                context = context,
                isPremium = false,
                region = "EG",
                userEmail = "test@example.com",
                userId = "user_abc"
            )
        )

        // Visiting NotificationsScreen acknowledges the Dashboard bell badge without marking card read
        NotificationRemoteManager.markInboxSeen(context, listOf("t_badge_1"))
        assertEquals(
            0,
            NotificationRemoteManager.getUnreadBadgeCount(
                context = context,
                isPremium = false,
                region = "EG",
                userEmail = "test@example.com",
                userId = "user_abc"
            )
        )
        assertFalse(NotificationRemoteManager.getReadIds(context).contains("t_badge_1"))

        // Marking as read keeps badge at 0 and marks card read
        NotificationRemoteManager.markAsRead(context, "t_badge_1")
        assertTrue(NotificationRemoteManager.getReadIds(context).contains("t_badge_1"))
        assertEquals(
            0,
            NotificationRemoteManager.getUnreadBadgeCount(
                context = context,
                isPremium = false,
                region = "EG",
                userEmail = "test@example.com",
                userId = "user_abc"
            )
        )
    }
}
