package com.oryno.piggy_ledger.analytics

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.oryno.piggy_ledger.data.StreakManager
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.service.NotificationDismissReceiver
import com.oryno.piggy_ledger.service.NotificationEngagementPolicy
import com.oryno.piggy_ledger.ui.NotificationHelper
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.UUID

/**
 * Lightweight PostHog telemetry helper for local notifications, FCM pushes, and in-app inbox opens.
 *
 * Privacy rule: NEVER pass financial amounts, balances, goal names, loan titles,
 * subscription names, raw deep links, or localized message text.
 */
object NotificationAnalytics {

    private const val PREFS_NAME = "piggy_notif_analytics_prefs"

    // Local notification attribution state
    private const val KEY_LAST_NOTIF_ID = "last_notif_id"
    private const val KEY_LAST_NOTIF_TYPE = "last_notif_type"
    private const val KEY_LAST_PHRASE_ID = "last_phrase_id"
    private const val KEY_LAST_SENT_AT = "last_sent_at"
    private const val KEY_LAST_CONVERTED_ID = "last_converted_notif_id"

    // Separate FCM attribution state so push and local do not overwrite each other
    private const val KEY_LAST_FCM_NOTIF_ID = "last_fcm_notif_id"
    private const val KEY_LAST_FCM_NOTIF_TYPE = "last_fcm_notif_type"
    private const val KEY_LAST_FCM_SENT_AT = "last_fcm_sent_at"
    private const val KEY_LAST_FCM_CONVERTED_ID = "last_fcm_converted_notif_id"

    // Last tapped notification (used to attribute conversion trigger = "tap" vs "2h_window")
    private const val KEY_LAST_TAPPED_ID = "last_tapped_notif_id"

    // Permission / channel state diff cache
    private const val KEY_HAS_PERMISSION_SNAPSHOT = "has_permission_snapshot"
    private const val KEY_LAST_GLOBAL_ENABLED = "last_global_enabled"
    private const val KEY_LAST_CHANNEL_STATES = "last_channel_states"

    // Intent extras (strictly separate from routing extras)
    const val EXTRA_NOTIF_ID = "analytics_notif_id"
    const val EXTRA_NOTIF_TYPE = "analytics_notif_type"
    const val EXTRA_PHRASE_ID = "analytics_phrase_id"
    const val EXTRA_SENT_AT = "analytics_sent_at"
    const val EXTRA_SOURCE = "analytics_notif_source"
    const val EXTRA_CHANNEL_ID = "analytics_channel_id"

    const val SOURCE_LOCAL = "local"
    const val SOURCE_FCM = "fcm"
    const val OPEN_SURFACE_PUSH = "push"
    const val OPEN_SURFACE_INBOX = "inbox"

    const val CONVERSION_WINDOW_MS = 2L * 60L * 60L * 1000L // 2 hours

    private const val DISMISS_REQUEST_CODE_OFFSET = 50_000

    private val TRACKED_CHANNELS = listOf(
        NotificationHelper.CHANNEL_DEADLINE_ID,
        NotificationHelper.CHANNEL_SUBSCRIPTIONS_ID,
        NotificationHelper.CHANNEL_REMINDERS_ID,
        NotificationHelper.CHANNEL_MOTIVATION_ID,
        NotificationHelper.CHANNEL_AUTH_STATUS_ID,
        NotificationHelper.CHANNEL_ANNOUNCEMENTS_ID,
        NotificationHelper.CHANNEL_APP_UPDATES_ID
    )

    fun newNotifId(): String = UUID.randomUUID().toString()

    fun stablePhraseId(type: String, phraseIndex: Int): String? {
        if (phraseIndex < 0) return null
        val prefix = when (type) {
            "motivation" -> "mot"
            else -> type.take(3).lowercase(Locale.ROOT)
        }
        return "${prefix}_${phraseIndex.toString().padStart(2, '0')}"
    }

    fun resolveLanguage(context: Context): String {
        val raw = (UserPreferences.getSavedAppLanguageSync(context)
            ?: Locale.getDefault().language)
            .lowercase(Locale.ROOT)
        return if (raw.startsWith("ar")) "ar" else "en"
    }

    fun attachTelemetryExtras(
        intent: Intent,
        notifId: String,
        source: String,
        type: String,
        phraseId: String? = null,
        sentAt: Long = System.currentTimeMillis(),
        channelId: String? = null
    ) {
        intent.putExtra(EXTRA_NOTIF_ID, notifId)
        intent.putExtra(EXTRA_SOURCE, source)
        intent.putExtra(EXTRA_NOTIF_TYPE, type)
        if (!phraseId.isNullOrBlank()) {
            intent.putExtra(EXTRA_PHRASE_ID, phraseId)
        }
        intent.putExtra(EXTRA_SENT_AT, sentAt)
        if (!channelId.isNullOrBlank()) {
            intent.putExtra(EXTRA_CHANNEL_ID, channelId)
        }
    }

    fun createDismissPendingIntent(
        context: Context,
        requestCode: Int,
        notifId: String,
        source: String,
        type: String,
        phraseId: String? = null,
        channelId: String
    ): PendingIntent {
        val intent = Intent(context, NotificationDismissReceiver::class.java).apply {
            action = NotificationDismissReceiver.ACTION_NOTIFICATION_DISMISSED
            putExtra(EXTRA_NOTIF_ID, notifId)
            putExtra(EXTRA_SOURCE, source)
            putExtra(EXTRA_NOTIF_TYPE, type)
            if (!phraseId.isNullOrBlank()) {
                putExtra(EXTRA_PHRASE_ID, phraseId)
            }
            putExtra(EXTRA_CHANNEL_ID, channelId)
        }
        return PendingIntent.getBroadcast(
            context,
            DISMISS_REQUEST_CODE_OFFSET + (requestCode and 0x7FFF),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    fun recordLocalSent(
        context: Context,
        notifId: String,
        type: String,
        phraseId: String? = null,
        channelId: String,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAST_NOTIF_ID, notifId)
            .putString(KEY_LAST_NOTIF_TYPE, type)
            .putString(KEY_LAST_PHRASE_ID, phraseId ?: "")
            .putLong(KEY_LAST_SENT_AT, nowMillis)
            .apply()

        val sendHour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        val streakDays = try {
            StreakManager.getStreak(context)
        } catch (_: Exception) {
            1
        }
        val daysInactive = try {
            NotificationEngagementPolicy.getDaysSinceLastOpenOrLog(context, nowMillis)
        } catch (_: Exception) {
            0L
        }

        val props = mutableMapOf<String, Any?>(
            "source" to SOURCE_LOCAL,
            "notif_id" to notifId,
            "type" to type,
            "phrase_id" to phraseId,
            "channel_id" to channelId,
            "language" to resolveLanguage(context),
            "streak_days" to streakDays,
            "days_inactive" to daysInactive,
            "send_hour" to sendHour
        )
        PiggyAnalytics.trackEvent("notification_sent", props)
    }

    fun recordFcmSent(
        context: Context,
        itemId: String,
        type: String,
        channelId: String,
        hasDeepLink: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAST_FCM_NOTIF_ID, itemId)
            .putString(KEY_LAST_FCM_NOTIF_TYPE, type)
            .putLong(KEY_LAST_FCM_SENT_AT, nowMillis)
            .apply()

        val tier = try {
            val isPro = kotlinx.coroutines.runBlocking {
                kotlinx.coroutines.withTimeoutOrNull(250L) {
                    UserPreferences(context).isPremium.first()
                } ?: false
            }
            if (isPro) "pro" else "free"
        } catch (_: Exception) {
            "free"
        }

        val props = mutableMapOf<String, Any?>(
            "source" to SOURCE_FCM,
            "notif_id" to itemId,
            "type" to type,
            "channel_id" to channelId,
            "has_deep_link" to hasDeepLink,
            "language" to resolveLanguage(context),
            "tier" to tier
        )
        PiggyAnalytics.trackEvent("notification_sent", props)
    }

    fun emitTapped(
        context: Context,
        notifId: String,
        source: String,
        type: String,
        phraseId: String? = null,
        sentAt: Long = 0L,
        openSurface: String = OPEN_SURFACE_PUSH,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (notifId.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_TAPPED_ID, notifId)
            .apply()

        val minutesSinceSent = if (sentAt > 0L && nowMillis >= sentAt) {
            (nowMillis - sentAt) / 60_000L
        } else {
            -1L
        }
        val props = mutableMapOf<String, Any?>(
            "source" to source,
            "notif_id" to notifId,
            "type" to type,
            "phrase_id" to phraseId,
            "open_surface" to openSurface
        )
        if (minutesSinceSent >= 0L) {
            props["minutes_since_sent"] = minutesSinceSent
        }
        PiggyAnalytics.trackEvent("notification_tapped", props)
    }

    fun emitDismissed(
        notifId: String,
        source: String,
        type: String,
        phraseId: String? = null,
        channelId: String? = null
    ) {
        if (notifId.isBlank()) return
        PiggyAnalytics.trackEvent(
            "notification_dismissed",
            mapOf(
                "source" to source,
                "notif_id" to notifId,
                "type" to type,
                "phrase_id" to phraseId,
                "channel_id" to channelId
            )
        )
    }

    internal data class ConversionCandidate(
        val source: String,
        val notifId: String,
        val type: String,
        val phraseId: String?,
        val sentAtMs: Long,
        val alreadyConverted: Boolean
    )

    internal fun selectConversionCandidate(
        local: ConversionCandidate?,
        fcm: ConversionCandidate?,
        nowMillis: Long,
        windowMs: Long = CONVERSION_WINDOW_MS
    ): ConversionCandidate? {
        return listOfNotNull(local, fcm)
            .filter { candidate ->
                candidate.notifId.isNotBlank() &&
                    !candidate.alreadyConverted &&
                    candidate.sentAtMs > 0L &&
                    (nowMillis - candidate.sentAtMs) in 0L..windowMs
            }
            .maxByOrNull { it.sentAtMs }
    }

    fun checkAndEmitConversion(
        context: Context,
        actionSource: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastLocalId = prefs.getString(KEY_LAST_NOTIF_ID, null).orEmpty()
        val lastLocalConvertedId = prefs.getString(KEY_LAST_CONVERTED_ID, null).orEmpty()
        val localCandidate = if (lastLocalId.isNotBlank()) {
            ConversionCandidate(
                source = SOURCE_LOCAL,
                notifId = lastLocalId,
                type = prefs.getString(KEY_LAST_NOTIF_TYPE, "unknown").orEmpty(),
                phraseId = prefs.getString(KEY_LAST_PHRASE_ID, null)?.takeIf { it.isNotBlank() },
                sentAtMs = prefs.getLong(KEY_LAST_SENT_AT, 0L),
                alreadyConverted = (lastLocalId == lastLocalConvertedId)
            )
        } else null

        val lastFcmId = prefs.getString(KEY_LAST_FCM_NOTIF_ID, null).orEmpty()
        val lastFcmConvertedId = prefs.getString(KEY_LAST_FCM_CONVERTED_ID, null).orEmpty()
        val fcmCandidate = if (lastFcmId.isNotBlank()) {
            ConversionCandidate(
                source = SOURCE_FCM,
                notifId = lastFcmId,
                type = prefs.getString(KEY_LAST_FCM_NOTIF_TYPE, "announcement").orEmpty(),
                phraseId = null,
                sentAtMs = prefs.getLong(KEY_LAST_FCM_SENT_AT, 0L),
                alreadyConverted = (lastFcmId == lastFcmConvertedId)
            )
        } else null

        val selected = selectConversionCandidate(localCandidate, fcmCandidate, nowMillis) ?: return false

        val lastTappedId = prefs.getString(KEY_LAST_TAPPED_ID, null).orEmpty()
        val trigger = if (lastTappedId == selected.notifId) "tap" else "2h_window"
        val minutesSinceSent = ((nowMillis - selected.sentAtMs) / 60_000L).coerceAtLeast(0L)

        prefs.edit().apply {
            if (selected.source == SOURCE_FCM) {
                putString(KEY_LAST_FCM_CONVERTED_ID, selected.notifId)
            } else {
                putString(KEY_LAST_CONVERTED_ID, selected.notifId)
            }
            if (lastTappedId == selected.notifId) {
                remove(KEY_LAST_TAPPED_ID)
            }
        }.apply()

        PiggyAnalytics.trackEvent(
            "notification_converted",
            mapOf(
                "source" to selected.source,
                "notif_id" to selected.notifId,
                "type" to selected.type,
                "phrase_id" to selected.phraseId,
                "trigger" to trigger,
                "action_source" to actionSource,
                "minutes_since_sent" to minutesSinceSent
            )
        )
        return true
    }

    internal fun computePermissionDiff(
        prevGlobal: Boolean,
        currGlobal: Boolean,
        prevChannels: Map<String, Boolean>,
        currChannels: Map<String, Boolean>
    ): Map<String, Any>? {
        val changedChannels = mutableMapOf<String, Boolean>()
        currChannels.forEach { (channelId, isEnabled) ->
            if (prevChannels[channelId] != isEnabled) {
                changedChannels[channelId] = isEnabled
            }
        }
        val globalChanged = prevGlobal != currGlobal
        if (!globalChanged && changedChannels.isEmpty()) return null

        val payload = mutableMapOf<String, Any>(
            "source" to SOURCE_LOCAL,
            "global_enabled" to currGlobal,
            "global_changed" to globalChanged,
            "changed_channels" to changedChannels.keys.sorted().joinToString(",")
        )
        currChannels.forEach { (channelId, isEnabled) ->
            payload["channel_$channelId"] = isEnabled
        }
        return payload
    }

    fun checkAndEmitPermissionChanges(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val currGlobal = NotificationManagerCompat.from(context).areNotificationsEnabled()
            val currChannels = mutableMapOf<String, Boolean>()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                if (nm != null) {
                    TRACKED_CHANNELS.forEach { channelId ->
                        val channel = nm.getNotificationChannel(channelId)
                        if (channel != null) {
                            currChannels[channelId] = channel.importance != NotificationManager.IMPORTANCE_NONE
                        }
                    }
                }
            }

            val hasSnapshot = prefs.getBoolean(KEY_HAS_PERMISSION_SNAPSHOT, false)
            val prevGlobal = prefs.getBoolean(KEY_LAST_GLOBAL_ENABLED, currGlobal)
            val prevChannels = parseChannelStates(prefs.getString(KEY_LAST_CHANNEL_STATES, null))

            val diff = if (hasSnapshot) {
                computePermissionDiff(prevGlobal, currGlobal, prevChannels, currChannels)
            } else {
                null
            }

            prefs.edit()
                .putBoolean(KEY_HAS_PERMISSION_SNAPSHOT, true)
                .putBoolean(KEY_LAST_GLOBAL_ENABLED, currGlobal)
                .putString(KEY_LAST_CHANNEL_STATES, serializeChannelStates(currChannels))
                .apply()

            if (diff != null) {
                PiggyAnalytics.trackEvent("notification_permission_changed", diff)
            }
        } catch (_: Exception) { }
    }

    private fun parseChannelStates(raw: String?): Map<String, Boolean> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, Boolean>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optBoolean(k, true)
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun serializeChannelStates(states: Map<String, Boolean>): String {
        val obj = JSONObject()
        states.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }
}
