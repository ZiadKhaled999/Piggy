package com.oryno.piggy_ledger.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.oryno.piggy_ledger.analytics.NotificationAnalytics

/**
 * Emits PostHog `notification_dismissed` telemetry when a user swipes away a notification.
 */
class NotificationDismissReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_NOTIFICATION_DISMISSED) return
        val notifId = intent.getStringExtra(NotificationAnalytics.EXTRA_NOTIF_ID).orEmpty()
        if (notifId.isBlank()) return
        val source = intent.getStringExtra(NotificationAnalytics.EXTRA_SOURCE)
            ?.takeIf { it.isNotBlank() } ?: NotificationAnalytics.SOURCE_LOCAL
        val type = intent.getStringExtra(NotificationAnalytics.EXTRA_NOTIF_TYPE)
            ?.takeIf { it.isNotBlank() } ?: "unknown"
        val phraseId = intent.getStringExtra(NotificationAnalytics.EXTRA_PHRASE_ID)
            ?.takeIf { it.isNotBlank() }
        val channelId = intent.getStringExtra(NotificationAnalytics.EXTRA_CHANNEL_ID)
            ?.takeIf { it.isNotBlank() }

        NotificationAnalytics.emitDismissed(
            notifId = notifId,
            source = source,
            type = type,
            phraseId = phraseId,
            channelId = channelId
        )
    }

    companion object {
        const val ACTION_NOTIFICATION_DISMISSED = "com.oryno.piggy_ledger.ACTION_NOTIFICATION_DISMISSED"
    }
}
