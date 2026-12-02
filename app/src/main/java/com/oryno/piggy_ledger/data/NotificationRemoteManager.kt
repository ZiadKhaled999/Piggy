package com.oryno.piggy_ledger.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.oryno.piggy_ledger.MainActivity
import com.oryno.piggy_ledger.R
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
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@Serializable
data class NotificationItem(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    @SerialName("target_audience") val targetAudience: String = "all", // "free", "pro", "all"
    @SerialName("target_region") val targetRegion: String = "", // region code or "all"
    @SerialName("target_user") val targetUser: String = "", // specific user email/id
    val status: String = "active", // "active", "inactive"
    @SerialName("expires_at") val expiresAt: String? = null // ISO string or simple date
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

    private val fetchMutex = Mutex()
    private val prefsLock = Any()

    private val _notificationUpdates = MutableStateFlow(0L)
    val notificationUpdates: StateFlow<Long> = _notificationUpdates.asStateFlow()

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

    fun getUnreadBadgeCount(
        context: Context,
        isPremium: Boolean,
        region: String = "",
        userEmail: String = "",
        userId: String = ""
    ): Int {
        val notifications = getSavedNotifications(
            context = context,
            isPremium = isPremium,
            region = region,
            userEmail = userEmail,
            userId = userId
        )
        if (notifications.isEmpty()) return 0
        val readIds = getReadIds(context)
        val dismissedIds = getDismissedIds(context)
        val badgeSeenIds = getBadgeSeenIds(context)
        return notifications.count { item ->
            val id = stableId(item)
            !dismissedIds.contains(id) && !readIds.contains(id) && !badgeSeenIds.contains(id)
        }
    }

    private const val DEFAULT_REMOTE_URL = "https://piggy-assets.vercel.app/notifications_config.json"
    private const val FALLBACK_GITHUB_RAW_URL = "https://raw.githubusercontent.com/ZiadKhaled999/piggy-assets/main/notifications_config.json"

    private val jsonFormatter = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val CHANNEL_ID = "piggy_custom_notifications"
    private const val CHANNEL_NAME = "Piggy Announcements"

    suspend fun resolveIsPremium(context: Context): Boolean {
        val cachedPref = try {
            UserPreferences(context).isPremium.firstOrNull() ?: false
        } catch (_: Exception) {
            false
        }

        val rcActive: Boolean? = try {
            if (com.revenuecat.purchases.Purchases.isConfigured) {
                suspendCoroutine { continuation ->
                    try {
                        com.revenuecat.purchases.Purchases.sharedInstance.getCustomerInfo(
                            object : com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback {
                                override fun onReceived(customerInfo: com.revenuecat.purchases.CustomerInfo) {
                                    val active = customerInfo.entitlements.all.values.any { it.isActive } ||
                                        customerInfo.entitlements["Piggy Ledger Pro"]?.isActive == true ||
                                        customerInfo.entitlements["pro"]?.isActive == true
                                    continuation.resume(active)
                                }

                                override fun onError(error: com.revenuecat.purchases.PurchasesError) {
                                    Log.w(TAG, "RevenueCat check unavailable: ${error.message}")
                                    continuation.resume(null)
                                }
                            }
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "RevenueCat call threw: ${e.message}")
                        continuation.resume(null)
                    }
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Exception checking RevenueCat", e)
            null
        }

        return rcActive ?: cachedPref
    }

    suspend fun fetchAndShowNotifications(
        context: Context,
        isPremium: Boolean,
        region: String = "",
        userEmail: String = "",
        userId: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        fetchMutex.withLock {
            val resolvedRegion = region.ifBlank { resolveDeviceCountryCode(context) }
            val (resolvedEmail, resolvedUserId) = if (userEmail.isBlank() && userId.isBlank()) {
                resolveCurrentUserIdentity(context)
            } else {
                userEmail to userId
            }

            val urlsToTry = listOf(
                DEFAULT_REMOTE_URL,
                FALLBACK_GITHUB_RAW_URL
            )

            for (configUrl in urlsToTry) {
                try {
                    Log.d(TAG, "Fetching notifications config from: $configUrl")
                    val request = Request.Builder().url(configUrl).build()
                    val response = httpClient.newCall(request).execute()
                    response.use { res ->
                        if (res.isSuccessful) {
                            val jsonBody = res.body?.string()
                            if (!jsonBody.isNullOrBlank()) {
                                val config = jsonFormatter.decodeFromString<NotificationConfigResponse>(jsonBody)
                                synchronized(prefsLock) {
                                    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                                    prefs.edit().putString(KEY_NOTIFICATIONS_JSON, jsonBody).commit()
                                }
                                processNotifications(
                                    context = context,
                                    notifications = config.notifications,
                                    isPremium = isPremium,
                                    region = resolvedRegion,
                                    userEmail = resolvedEmail,
                                    userId = resolvedUserId
                                )
                                notifyStateChanged()
                                return@withLock true
                            }
                        } else {
                            Log.w(TAG, "Fetch from $configUrl returned code ${res.code}")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching notifications from $configUrl", e)
                }
            }
            return@withLock false
        }
    }

    fun getSavedNotifications(
        context: Context,
        isPremium: Boolean,
        region: String = "",
        userEmail: String = "",
        userId: String = ""
    ): List<NotificationItem> {
        val resolvedRegion = region.ifBlank { resolveDeviceCountryCode(context) }
        val jsonString = synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getString(KEY_NOTIFICATIONS_JSON, null)
        } ?: return emptyList()
        try {
            val config = jsonFormatter.decodeFromString<NotificationConfigResponse>(jsonString)
            return config.notifications
                .map { item ->
                    val normalizedId = stableId(item)
                    if (normalizedId == item.id) item else item.copy(id = normalizedId)
                }
                .filter { item ->
                    matchesNotificationTarget(
                        item = item,
                        isPremium = isPremium,
                        region = resolvedRegion,
                        userEmail = userEmail,
                        userId = userId
                    )
                }
                .reversed() // Show newest first (assuming array order is chronological)
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing saved notifications", e)
        }
        return emptyList()
    }

    internal fun matchesNotificationTarget(
        item: NotificationItem,
        isPremium: Boolean,
        region: String,
        userEmail: String,
        userId: String = "",
        now: Date = Date()
    ): Boolean {
        if (!item.status.equals("active", ignoreCase = true)) return false

        // Check expiry
        if (!item.expiresAt.isNullOrBlank()) {
            val expiryDate = parseExpiryDate(item.expiresAt)
            if (expiryDate != null && now.after(expiryDate)) {
                return false
            }
        }

        // Target audience check
        val target = item.targetAudience.lowercase(Locale.ROOT)
        if (target == "pro" && !isPremium) return false
        if (target == "free" && isPremium) return false

        // Region check (supports single or comma-separated ISO codes, or "all"/blank)
        if (!matchesRegion(item.targetRegion, region)) return false

        // Specific user check (supports email or Clerk user ID, single or comma-separated)
        if (!matchesUser(item.targetUser, userEmail, userId)) return false

        return true
    }

    internal fun parseExpiryDate(raw: String): Date? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null

        val isoPatterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (pattern in isoPatterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                if (pattern.endsWith("'Z'")) {
                    fmt.timeZone = java.util.TimeZone.getTimeZone("UTC")
                }
                fmt.isLenient = false
                return fmt.parse(clean)
            } catch (_: Exception) {
            }
        }

        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
            }
            val parsed = fmt.parse(clean) ?: return null
            // Plain date covers through end of that calendar day
            Calendar.getInstance().apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.time
        } catch (e: Exception) {
            try {
                Log.e(TAG, "Date parse error for $clean", e)
            } catch (_: Throwable) {}
            null
        }
    }

    internal fun matchesRegion(targetRegion: String, deviceRegion: String): Boolean {
        val raw = targetRegion.trim()
        if (raw.isBlank() || raw.equals("all", ignoreCase = true)) return true

        val targets = raw.split(',', ';', ' ')
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (targets.isEmpty() || targets.any { it.equals("all", ignoreCase = true) }) {
            return true
        }

        val normalizedDevice = deviceRegion.trim().uppercase(Locale.ROOT)
        if (normalizedDevice.isBlank()) return false

        val deviceCountryName = try {
            Locale("", normalizedDevice).getDisplayCountry(Locale.ENGLISH)
        } catch (_: Exception) {
            ""
        }

        return targets.any { token ->
            token.equals(normalizedDevice, ignoreCase = true) ||
                (deviceCountryName.isNotBlank() && token.equals(deviceCountryName, ignoreCase = true))
        }
    }

    internal fun matchesUser(targetUser: String, userEmail: String, userId: String): Boolean {
        val raw = targetUser.trim()
        if (raw.isBlank() || raw.equals("all", ignoreCase = true)) return true

        val targets = raw.split(',', ';')
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (targets.isEmpty()) return true

        val cleanEmail = userEmail.trim()
        val cleanId = userId.trim()

        return targets.any { token ->
            (cleanEmail.isNotBlank() && token.equals(cleanEmail, ignoreCase = true)) ||
                (cleanId.isNotBlank() && token.equals(cleanId, ignoreCase = true))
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

    internal fun processNotifications(
        context: Context,
        notifications: List<NotificationItem>,
        isPremium: Boolean,
        region: String = "",
        userEmail: String = "",
        userId: String = "",
        now: Date = Date()
    ): Int {
        val itemsToNotify = mutableListOf<NotificationItem>()

        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val seenIds = prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
            val dismissedIds = prefs.getStringSet(KEY_DISMISSED_IDS, emptySet()) ?: emptySet()
            val readIds = prefs.getStringSet(KEY_READ_IDS, emptySet()) ?: emptySet()

            for (rawItem in notifications) {
                val id = stableId(rawItem)
                val item = if (id == rawItem.id) rawItem else rawItem.copy(id = id)
                if (seenIds.contains(id) || dismissedIds.contains(id) || readIds.contains(id)) continue
                if (!matchesNotificationTarget(item, isPremium, region, userEmail, userId, now)) continue

                seenIds.add(id)
                itemsToNotify.add(item)
            }

            if (itemsToNotify.isNotEmpty()) {
                // Commit synchronously before returning so rapid parallel startup/worker checks never double-fire
                prefs.edit().putStringSet(KEY_SEEN_IDS, seenIds).commit()
            }
        }

        for (item in itemsToNotify) {
            showNotification(context, item)
        }
        if (itemsToNotify.isNotEmpty()) {
            notifyStateChanged()
        }
        return itemsToNotify.size
    }

    private fun showNotification(context: Context, item: NotificationItem) {
        createNotificationChannel(context)

        val itemId = stableId(item)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("open_notification_id", itemId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            itemId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val iconRes = R.drawable.ic_notification

        val largeIcon = android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.img_app_logo)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(iconRes)
            .setLargeIcon(largeIcon)
            .setContentTitle(item.title)
            .setContentText(item.body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSound(soundUri)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            NotificationManagerCompat.from(context).notify(itemId.hashCode(), builder.build())
            Log.d(TAG, "Displayed notification: ${item.title}")
        } catch (e: SecurityException) {
            Log.e(TAG, "Missing notification permission", e)
        }
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = "Important announcements and updates"
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
