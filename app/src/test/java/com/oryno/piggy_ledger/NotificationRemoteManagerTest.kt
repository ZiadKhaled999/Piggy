package com.oryno.piggy_ledger

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.oryno.piggy_ledger.data.NotificationCampaignDto
import com.oryno.piggy_ledger.data.NotificationItem
import com.oryno.piggy_ledger.data.NotificationRemoteManager
import com.oryno.piggy_ledger.data.PushRequest
import com.oryno.piggy_ledger.service.FcmTokenManager
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
        context.getSharedPreferences("piggy_fcm_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun recordIncomingFcmCampaign_savesDedupesAndExcludesSilentSyncAndExpired() {
        val now = 2_000_000L

        val firstDelivery = NotificationRemoteManager.recordIncomingFcmCampaign(
            context = context,
            item = NotificationItem(
                id = "camp_1",
                title = "New Feature",
                body = "Try Smart Budgets",
                type = "announcement",
                deepLink = "goals",
                createdAt = now - 1_000L
            ),
            nowMillis = now
        )
        assertTrue(firstDelivery)

        // Re-delivering the same campaignId must NOT trigger another system popup
        val duplicateDelivery = NotificationRemoteManager.recordIncomingFcmCampaign(
            context = context,
            item = NotificationItem(
                id = "camp_1",
                title = "New Feature",
                body = "Try Smart Budgets",
                type = "announcement",
                deepLink = "goals",
                createdAt = now - 1_000L
            ),
            nowMillis = now
        )
        assertFalse(duplicateDelivery)

        // silent_sync must never enter the notification inbox or trigger a popup
        val silentSyncResult = NotificationRemoteManager.recordIncomingFcmCampaign(
            context = context,
            item = NotificationItem(
                id = "sync_1",
                title = "",
                body = "",
                type = "silent_sync",
                createdAt = now
            ),
            nowMillis = now
        )
        assertFalse(silentSyncResult)

        // Expired campaign must be ignored
        val expiredResult = NotificationRemoteManager.recordIncomingFcmCampaign(
            context = context,
            item = NotificationItem(
                id = "expired_1",
                title = "Old promo",
                body = "Expired",
                type = "announcement",
                expiresAt = now - 10L,
                createdAt = now - 50L
            ),
            nowMillis = now
        )
        assertFalse(expiredResult)

        val saved = NotificationRemoteManager.getSavedNotifications(context, nowMillis = now)
        assertEquals(1, saved.size)
        assertEquals("camp_1", saved.first().id)
        assertEquals("goals", saved.first().deepLink)
    }

    @Test
    fun replaceInboxFromServer_removesDeletedCampaignsAndPreservesReadState() {
        val now = 3_000_000L

        NotificationRemoteManager.recordIncomingFcmCampaign(
            context = context,
            item = NotificationItem(
                id = "camp_keep",
                title = "Keep me",
                body = "Still active",
                type = "announcement",
                createdAt = now - 500L
            ),
            nowMillis = now
        )
        NotificationRemoteManager.recordIncomingFcmCampaign(
            context = context,
            item = NotificationItem(
                id = "camp_deleted",
                title = "Deleted on server",
                body = "Should vanish",
                type = "announcement",
                createdAt = now - 400L
            ),
            nowMillis = now
        )
        NotificationRemoteManager.markAsRead(context, "camp_keep")

        val synced = NotificationRemoteManager.replaceInboxFromServer(
            context = context,
            campaigns = listOf(
                NotificationCampaignDto(
                    id = "camp_keep",
                    title = "Keep me",
                    body = "Still active",
                    type = "announcement",
                    deep_link = "analytics",
                    createdAt = now - 500L
                ),
                NotificationCampaignDto(
                    id = "camp_new",
                    title = "Update Ready",
                    body = "Version 2.0",
                    type = "app_update",
                    deep_link = "about",
                    createdAt = now
                )
            ),
            nowMillis = now
        )

        assertEquals(listOf("camp_new", "camp_keep"), synced.map { it.id })
        assertTrue(NotificationRemoteManager.getReadIds(context).contains("camp_keep"))
        // Only camp_new is unseen for the bell badge
        assertEquals(1, NotificationRemoteManager.getUnreadBadgeCount(context, nowMillis = now))
    }

    @Test
    fun unreadBadgeCount_clearsAfterInboxSeenOrReadAndStaysCleared() {
        val now = 4_000_000L
        NotificationRemoteManager.recordIncomingFcmCampaign(
            context = context,
            item = NotificationItem(
                id = "t_badge_1",
                title = "Direct Alert",
                body = "Hello",
                type = "direct",
                createdAt = now
            ),
            nowMillis = now
        )

        assertEquals(1, NotificationRemoteManager.getUnreadBadgeCount(context, nowMillis = now))

        // Visiting NotificationsScreen acknowledges the Dashboard bell badge without marking card read
        NotificationRemoteManager.markInboxSeen(context, listOf("t_badge_1"))
        assertEquals(0, NotificationRemoteManager.getUnreadBadgeCount(context, nowMillis = now))
        assertFalse(NotificationRemoteManager.getReadIds(context).contains("t_badge_1"))

        // Marking as read keeps badge at 0 and marks card read
        NotificationRemoteManager.markAsRead(context, "t_badge_1")
        assertTrue(NotificationRemoteManager.getReadIds(context).contains("t_badge_1"))
        assertEquals(0, NotificationRemoteManager.getUnreadBadgeCount(context, nowMillis = now))

        NotificationRemoteManager.clearAll(context)
        assertTrue(NotificationRemoteManager.getSavedNotifications(context, nowMillis = now).isEmpty())
    }

    @Test
    fun fcmTokenManager_normalizesFieldsAndCachesToken() {
        assertEquals("ar", FcmTokenManager.normalizeBackendLanguage("ar-EG"))
        assertEquals("en", FcmTokenManager.normalizeBackendLanguage("fr-FR"))
        assertEquals("SA", FcmTokenManager.normalizeCountryCode(" sa "))
        assertEquals("EG", FcmTokenManager.normalizeCountryCode("123"))

        assertNull(FcmTokenManager.getCachedTokenSync(context))
        FcmTokenManager.saveTokenLocally(context, "fcm_tok_abc123")
        assertEquals("fcm_tok_abc123", FcmTokenManager.getCachedTokenSync(context))

        FcmTokenManager.clearSyncState(context, wipeToken = true)
        assertNull(FcmTokenManager.getCachedTokenSync(context))

        val sigWithoutEmail = FcmTokenManager.buildSyncSignature(
            userId = "user_1",
            token = "tok_1",
            tier = "free",
            language = "en",
            countryCode = "EG",
            appVersion = "4.4.6",
            email = ""
        )
        val sigWithEmail = FcmTokenManager.buildSyncSignature(
            userId = "user_1",
            token = "tok_1",
            tier = "free",
            language = "en",
            countryCode = "EG",
            appVersion = "4.4.6",
            email = "user@example.com"
        )
        assertFalse(sigWithoutEmail == sigWithEmail)
    }

    @Test
    fun pushRequest_serializesSourceFcmToken() {
        val json = Json { encodeDefaults = true }
        val payload = json.encodeToString(
            PushRequest(
                deviceId = "dev_1",
                changes = emptyList(),
                source_fcm_token = "fcm_device_xyz"
            )
        )
        assertTrue(payload.contains("\"source_fcm_token\":\"fcm_device_xyz\""))
    }
}
