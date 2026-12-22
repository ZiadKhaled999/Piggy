package com.oryno.piggy_ledger.service

import android.util.Log
import com.clerk.api.Clerk
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.oryno.piggy_ledger.BuildConfig
import com.oryno.piggy_ledger.data.NotificationRemoteManager
import com.oryno.piggy_ledger.data.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

class PiggyFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
        FcmTokenManager.saveTokenLocally(applicationContext, token)
        serviceScope.launch {
            try {
                FcmTokenManager.syncTokenWithBackendIfSignedIn(
                    context = applicationContext,
                    force = true
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Failed syncing refreshed FCM token", t)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        if (data.isEmpty()) return

        val type = data["type"]?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val campaignId = data["campaignId"]?.trim().orEmpty()
            .ifBlank { remoteMessage.messageId ?: UUID.randomUUID().toString() }
        val title = data["title"]?.trim().orEmpty()
        val body = data["body"]?.trim().orEmpty()
        val deepLink = data["deep_link"]?.trim()?.takeIf { it.isNotBlank() }
        val sentAt = data["sentAt"]?.toLongOrNull() ?: System.currentTimeMillis()

        if (type == TYPE_SILENT_SYNC) {
            handleSilentSync()
            return
        }

        if (title.isBlank() && body.isBlank()) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Ignoring empty FCM campaign message: id=$campaignId type=$type")
            }
            return
        }

        try {
            NotificationRemoteManager.handleIncomingFcmCampaign(
                context = applicationContext,
                campaignId = campaignId,
                title = title,
                body = body,
                type = type,
                deepLink = deepLink,
                sentAt = sentAt
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Error handling incoming FCM campaign", t)
        }
    }

    private fun handleSilentSync() {
        val isAuthed = try {
            Clerk.userFlow.value != null || UserPreferences.getAuthenticatedSync(applicationContext)
        } catch (_: Throwable) {
            false
        }
        if (!isAuthed) {
            Log.d(TAG, "Ignoring silent_sync while signed out")
            return
        }

        Log.d(TAG, "Received silent_sync push; triggering background sync")
        try {
            SyncWorker.triggerInstantOnConnectivity(applicationContext)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed triggering SyncWorker on silent_sync", t)
        }
    }

    companion object {
        private const val TAG = "PiggyFcmService"
        internal const val TYPE_SILENT_SYNC = "silent_sync"
    }
}
