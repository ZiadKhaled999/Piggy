package com.oryno.piggy_ledger.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.oryno.piggy_ledger.MainActivity
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.service.ClerkSyncAuthProvider
import com.oryno.piggy_ledger.ui.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
data class NotificationItem(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "announcement", // "announcement", "app_update", "direct"
    @SerialName("deep_link") val deepLink: String? = null,
    @SerialName("target_audience") val targetAudience: String = "all",
    @SerialName("target_country") val targetCountry: String = "all",
    @SerialName("target_language") val targetLanguage: String = "all",
    @SerialName("expires_at") val expiresAt: Long? = null,
    @SerialName("createdAt") val createdAt: Long = 0L
)

@Serializable
data class NotificationConfigResponse(
    val notifications: List<NotificationItem> = emptyList()
)

object NotificationRemoteManager {
    private const val TAG = "NotificationRemoteMgr"
    private const val PREFS_NAME = "piggy_notifications_prefs"
    private const val KEY_SEEN_IDS = "seen_notification_ids"
    private const val KEY_READ_IDS = "read_notification_ids"
    private const val KEY_BADGE_SEEN_IDS = "badge_seen_notification_ids"
    private const val KEY_DISMISSED_IDS = "dismissed_notification_ids"
    private const val KEY_NOTIFICATIONS_JSON = "notifications_json"
    private const val MAX_CACHED_ITEMS = 100

    private val fetchMutex = Mutex()
    private val prefsLock = Any()

    private val _notificationUpdates = MutableStateFlow(0L)
    val notificationUpdates: StateFlow<Long> = _notificationUpdates.asStateFlow()

    private val jsonFormatter = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private fun notifyStateChanged() {
        _notificationUpdates.value = _notificationUpdates.value + 1L
    }

    internal fun stableId(item: NotificationItem): String {
        val cleanId = item.id.trim()
        if (cleanId.isNotEmpty()) return cleanId
        return "auto_${item.title.trim()}|${item.body.trim()}".hashCode().toString()
    }

    fun getReadIds(context: Context): Set<String> = synchronized(prefsLock) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getStringSet(KEY_READ_IDS, emptySet())?.toSet() ?: emptySet()
    }

    fun getDismissedIds(context: Context): Set<String> = synchronized(prefsLock) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getStringSet(KEY_DISMISSED_IDS, emptySet())?.toSet() ?: emptySet()
    }

    fun getBadgeSeenIds(context: Context): Set<String> = synchronized(prefsLock) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getStringSet(KEY_BADGE_SEEN_IDS, emptySet())?.toSet() ?: emptySet()
    }

    fun markAsDismissed(context: Context, id: String) {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return
        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val dismissedIds = prefs.getStringSet(KEY_DISMISSED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            val badgeSeenIds = prefs.getStringSet(KEY_BADGE_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            val changed = dismissedIds.add(cleanId) or badgeSeenIds.add(cleanId)
            if (changed) {
                prefs.edit()
                    .putStringSet(KEY_DISMISSED_IDS, dismissedIds)
                    .putStringSet(KEY_BADGE_SEEN_IDS, badgeSeenIds)
                    .apply()
            }
        }
        notifyStateChanged()
    }

    fun markAsRead(context: Context, id: String) {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return
        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val readIds = prefs.getStringSet(KEY_READ_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            val badgeSeenIds = prefs.getStringSet(KEY_BADGE_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            val changed = readIds.add(cleanId) or badgeSeenIds.add(cleanId)
            if (changed) {
                prefs.edit()
                    .putStringSet(KEY_READ_IDS, readIds)
                    .putStringSet(KEY_BADGE_SEEN_IDS, badgeSeenIds)
                    .apply()
            }
        }
        notifyStateChanged()
    }

    fun markAllAsRead(context: Context, ids: List<String>) {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanIds.isEmpty()) return
        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val readIds = prefs.getStringSet(KEY_READ_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            val badgeSeenIds = prefs.getStringSet(KEY_BADGE_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            val readAdded = readIds.addAll(cleanIds)
            val badgeAdded = badgeSeenIds.addAll(cleanIds)
            if (readAdded || badgeAdded) {
                prefs.edit()
                    .putStringSet(KEY_READ_IDS, readIds)
                    .putStringSet(KEY_BADGE_SEEN_IDS, badgeSeenIds)
                    .apply()
            }
        }
        notifyStateChanged()
    }

    /**
     * Marks matching notifications as acknowledged on the Dashboard bell indicator
     * once the user visits the announcements inbox, without altering individual
     * unread highlights inside NotificationsScreen.
     */
    fun markInboxSeen(context: Context, ids: List<String>) {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanIds.isEmpty()) return
        var changed = false
        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val badgeSeenIds = prefs.getStringSet(KEY_BADGE_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            if (badgeSeenIds.addAll(cleanIds)) {
                prefs.edit()
                    .putStringSet(KEY_BADGE_SEEN_IDS, badgeSeenIds)
                    .apply()
                changed = true
            }
        }
        if (changed) {
            notifyStateChanged()
        }
    }

    fun clearAll(context: Context) {
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        }
        notifyStateChanged()
    }

    fun getUnreadBadgeCount(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val notifications = getSavedNotifications(context, nowMillis)
        if (notifications.isEmpty()) return 0
        val readIds = getReadIds(context)
        val dismissedIds = getDismissedIds(context)
        val badgeSeenIds = getBadgeSeenIds(context)
        return notifications.count { item ->
            val id = stableId(item)
            !dismissedIds.contains(id) && !readIds.contains(id) && !badgeSeenIds.contains(id)
        }
    }

    fun getSavedNotifications(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): List<NotificationItem> {
        val jsonString = synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getString(KEY_NOTIFICATIONS_JSON, null)
        } ?: return emptyList()

        return try {
            val store = jsonFormatter.decodeFromString<NotificationConfigResponse>(jsonString)
            store.notifications
                .asSequence()
                .filter { !it.type.equals("silent_sync", ignoreCase = true) }
                .filter { item -> item.expiresAt == null || item.expiresAt > nowMillis }
                .map { item ->
                    val normalizedId = stableId(item)
                    if (normalizedId == item.id) item else item.copy(id = normalizedId)
                }
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt }
                .toList()
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing saved notifications", e)
            emptyList()
        }
    }

    internal fun recordIncomingFcmCampaign(
        context: Context,
        item: NotificationItem,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (item.type.equals("silent_sync", ignoreCase = true)) return false
        if (item.expiresAt != null && item.expiresAt <= nowMillis) return false

        val normalizedId = stableId(item)
        val normalizedItem = if (normalizedId == item.id) item else item.copy(id = normalizedId)
        val shouldPostSystemNotification: Boolean

        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existingList = try {
                val raw = prefs.getString(KEY_NOTIFICATIONS_JSON, null)
                if (raw.isNullOrBlank()) {
                    emptyList()
                } else {
                    jsonFormatter.decodeFromString<NotificationConfigResponse>(raw).notifications
                }
            } catch (_: Exception) {
                emptyList()
            }

            val merged = (listOf(normalizedItem) + existingList)
                .asSequence()
                .filter { !it.type.equals("silent_sync", ignoreCase = true) }
                .filter { it.expiresAt == null || it.expiresAt > nowMillis }
                .map { existing ->
                    val id = stableId(existing)
                    if (id == existing.id) existing else existing.copy(id = id)
                }
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt }
                .take(MAX_CACHED_ITEMS)
                .toList()

            val encoded = jsonFormatter.encodeToString(NotificationConfigResponse(notifications = merged))

            val seenIds = prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            val dismissedIds = prefs.getStringSet(KEY_DISMISSED_IDS, emptySet()) ?: emptySet()
            val readIds = prefs.getStringSet(KEY_READ_IDS, emptySet()) ?: emptySet()

            val alreadyHandled = seenIds.contains(normalizedId) ||
                dismissedIds.contains(normalizedId) ||
                readIds.contains(normalizedId)

            val editor = prefs.edit().putString(KEY_NOTIFICATIONS_JSON, encoded)
            if (!alreadyHandled) {
                seenIds.add(normalizedId)
                editor.putStringSet(KEY_SEEN_IDS, seenIds)
                shouldPostSystemNotification = true
            } else {
                shouldPostSystemNotification = false
            }
            editor.commit()
        }

        notifyStateChanged()
        return shouldPostSystemNotification
    }

    fun handleIncomingFcmCampaign(
        context: Context,
        campaignId: String,
        title: String,
        body: String,
        type: String,
        deepLink: String?,
        sentAt: Long
    ): Boolean {
        val normalizedType = type.trim().lowercase(Locale.ROOT).ifBlank { "announcement" }
        val item = NotificationItem(
            id = campaignId.trim(),
            title = title.trim(),
            body = body.trim(),
            type = normalizedType,
            deepLink = deepLink?.trim()?.takeIf { it.isNotBlank() },
            createdAt = sentAt
        )
        val shouldDisplay = recordIncomingFcmCampaign(context, item)
        if (shouldDisplay) {
            showFcmNotification(context, item)
        }
        return shouldDisplay
    }

    internal fun replaceInboxFromServer(
        context: Context,
        campaigns: List<NotificationCampaignDto>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<NotificationItem> {
        val normalized = campaigns
            .asSequence()
            .filter { !it.type.equals("silent_sync", ignoreCase = true) }
            .filter { it.expires_at == null || it.expires_at > nowMillis }
            .map { dto ->
                NotificationItem(
                    id = dto.id.trim(),
                    title = dto.title.trim(),
                    body = dto.body.trim(),
                    type = dto.type.trim().lowercase(Locale.ROOT).ifBlank { "announcement" },
                    deepLink = dto.deep_link?.trim()?.takeIf { it.isNotBlank() },
                    targetAudience = dto.target_audience,
                    targetCountry = dto.target_country,
                    targetLanguage = dto.target_language,
                    expiresAt = dto.expires_at,
                    createdAt = dto.createdAt
                )
            }
            .map { item ->
                val id = stableId(item)
                if (id == item.id) item else item.copy(id = id)
            }
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt }
            .take(MAX_CACHED_ITEMS)
            .toList()

        val encoded = jsonFormatter.encodeToString(NotificationConfigResponse(notifications = normalized))
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_NOTIFICATIONS_JSON, encoded)
                .commit()
        }
        notifyStateChanged()
        return normalized
    }

    suspend fun syncHistoryFromServer(context: Context): Boolean = withContext(Dispatchers.IO) {
        fetchMutex.withLock {
            val appContext = context.applicationContext ?: context
            val authHeader = com.oryno.piggy_ledger.service.FcmTokenManager
                .awaitClerkSessionIfSignedIn(appContext)
                ?.second
                ?: ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = false)
                ?: ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = true)
                ?: return@withLock false

            var result = ApiClient.fetchNotificationHistory(authHeader)
            if (result is ApiSyncResult.HttpError && result.code == 401) {
                val refreshed = ClerkSyncAuthProvider.fetchAuthHeader(forceRefresh = true)
                if (!refreshed.isNullOrBlank()) {
                    result = ApiClient.fetchNotificationHistory(refreshed)
                }
            }

            when (result) {
                is ApiSyncResult.Success -> {
                    replaceInboxFromServer(appContext, result.data.campaigns)
                    true
                }
                is ApiSyncResult.HttpError -> {
                    Log.w(TAG, "History fetch HTTP error: ${result.code} ${result.message}")
                    false
                }
                is ApiSyncResult.ParseError -> {
                    Log.w(TAG, "History fetch parse error: ${result.message}")
                    false
                }
                is ApiSyncResult.NetworkError -> {
                    Log.w(TAG, "History fetch network error: ${result.message}")
                    false
                }
            }
        }
    }

    fun showFcmNotification(context: Context, item: NotificationItem) {
        if (item.type.equals("silent_sync", ignoreCase = true)) return

        // Ensure all notification channels exist before notifying
        NotificationHelper(context)

        val itemId = stableId(item)
        val sentAt = System.currentTimeMillis()
        val campaignType = item.type.trim().lowercase(Locale.ROOT).ifBlank { "announcement" }
        val channelId = if (campaignType == "app_update") {
            NotificationHelper.CHANNEL_APP_UPDATES_ID
        } else {
            NotificationHelper.CHANNEL_ANNOUNCEMENTS_ID
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("open_notification_id", itemId)
            if (!item.deepLink.isNullOrBlank()) {
                putExtra("deep_link", item.deepLink)
            }
            com.oryno.piggy_ledger.analytics.NotificationAnalytics.attachTelemetryExtras(
                intent = this,
                notifId = itemId,
                source = com.oryno.piggy_ledger.analytics.NotificationAnalytics.SOURCE_FCM,
                type = campaignType,
                sentAt = sentAt,
                channelId = channelId
            )
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            itemId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val dismissIntent = com.oryno.piggy_ledger.analytics.NotificationAnalytics.createDismissPendingIntent(
            context = context,
            requestCode = itemId.hashCode(),
            notifId = itemId,
            source = com.oryno.piggy_ledger.analytics.NotificationAnalytics.SOURCE_FCM,
            type = campaignType,
            channelId = channelId
        )

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val largeIcon = try {
            android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.img_app_logo)
        } catch (_: Exception) {
            null
        }

        val publicVersion = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("New activity")
            .setColor(ContextCompat.getColor(context, R.color.pink_primary))
            .build()

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .apply { if (largeIcon != null) setLargeIcon(largeIcon) }
            .setContentTitle(item.title)
            .setContentText(item.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.body))
            .setColor(ContextCompat.getColor(context, R.color.pink_primary))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(pendingIntent)
            .setDeleteIntent(dismissIntent)

        try {
            NotificationManagerCompat.from(context).notify(itemId.hashCode(), builder.build())
            com.oryno.piggy_ledger.analytics.NotificationAnalytics.recordFcmSent(
                context = context,
                itemId = itemId,
                type = campaignType,
                channelId = channelId,
                hasDeepLink = !item.deepLink.isNullOrBlank(),
                nowMillis = sentAt
            )
            Log.d(TAG, "Displayed FCM notification [$channelId]: ${item.title}")
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing notification permission", e)
        }
    }

    fun resolveDeviceCountryCode(context: Context): String {
        try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
            val networkCountry = tm?.networkCountryIso?.trim().orEmpty()
            if (networkCountry.length == 2 && networkCountry.all { it.isLetter() }) {
                return networkCountry.uppercase(Locale.ROOT)
            }
            val simCountry = tm?.simCountryIso?.trim().orEmpty()
            if (simCountry.length == 2 && simCountry.all { it.isLetter() }) {
                return simCountry.uppercase(Locale.ROOT)
            }
        } catch (_: Exception) {}

        try {
            val sysLocale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                android.content.res.Resources.getSystem().configuration.locales[0]
            } else {
                @Suppress("DEPRECATION")
                android.content.res.Resources.getSystem().configuration.locale
            }
            val sysCountry = sysLocale?.country?.trim().orEmpty()
            if (sysCountry.length == 2 && sysCountry.all { it.isLetter() }) {
                return sysCountry.uppercase(Locale.ROOT)
            }
        } catch (_: Exception) {}

        return Locale.getDefault().country.trim().uppercase(Locale.ROOT)
    }

    suspend fun resolveCurrentUserIdentity(context: Context): Pair<String, String> {
        val clerkUser = try {
            com.clerk.api.Clerk.userFlow.value ?: com.clerk.api.Clerk.user
        } catch (_: Exception) {
            null
        }
        val clerkId = clerkUser?.id?.trim().orEmpty()
        val clerkEmail = try {
            clerkUser?.primaryEmailAddress?.emailAddress
                ?: clerkUser?.emailAddresses?.firstOrNull()?.emailAddress
                ?: ""
        } catch (_: Exception) {
            ""
        }.trim()

        val prefs = UserPreferences(context)
        val resolvedEmail = if (clerkEmail.isNotBlank()) {
            clerkEmail
        } else {
            try {
                prefs.authUserEmail.firstOrNull().orEmpty().trim()
            } catch (_: Exception) {
                ""
            }
        }

        val resolvedId = if (clerkId.isNotBlank()) {
            clerkId
        } else {
            try {
                prefs.authUserId.firstOrNull().orEmpty().trim()
            } catch (_: Exception) {
                ""
            }
        }
        return resolvedEmail to resolvedId
    }
}
