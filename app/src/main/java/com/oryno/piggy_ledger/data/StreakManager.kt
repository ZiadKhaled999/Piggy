package com.oryno.piggy_ledger.data

import android.content.Context
import com.oryno.piggy_ledger.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object StreakManager {
    private const val PREFS_NAME = "piggy_streak_prefs"
    private const val KEY_ACTION_DATES = "action_dates"
    private const val KEY_PENDING_WELCOME_SHEET = "pending_streak_welcome_sheet"
    private const val KEY_SIGNUP_DATE_STR = "signup_date_str"
    private val streakScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    data class StreakCelebrationEvent(
        val streakDays: Int,
        val previousStreakDays: Int,
        val isNewRecord: Boolean,
        val isFirstDay: Boolean
    )

    private const val KEY_PENDING_CELEBRATION_DAY = "pending_streak_celebration_day"
    private const val KEY_PENDING_CELEBRATION_PREV = "pending_streak_celebration_prev"
    private const val KEY_PENDING_CELEBRATION_RECORD = "pending_streak_celebration_record"
    private const val KEY_PENDING_CELEBRATION_FIRST = "pending_streak_celebration_first"

    private val _streakUpdates = MutableStateFlow(0)
    val streakUpdates: StateFlow<Int> = _streakUpdates.asStateFlow()

    private val _pendingWelcomeSheet = MutableStateFlow(false)
    val pendingWelcomeSheet: StateFlow<Boolean> = _pendingWelcomeSheet.asStateFlow()

    private val _pendingCelebration = MutableStateFlow<StreakCelebrationEvent?>(null)
    val pendingCelebration: StateFlow<StreakCelebrationEvent?> = _pendingCelebration.asStateFlow()

    fun markPendingWelcomeSheet(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PENDING_WELCOME_SHEET, true)
            .putInt(KEY_PENDING_CELEBRATION_DAY, 1)
            .putInt(KEY_PENDING_CELEBRATION_PREV, 0)
            .putBoolean(KEY_PENDING_CELEBRATION_RECORD, true)
            .putBoolean(KEY_PENDING_CELEBRATION_FIRST, true)
            .apply()
        _pendingWelcomeSheet.value = true
        _pendingCelebration.value = StreakCelebrationEvent(
            streakDays = 1,
            previousStreakDays = 0,
            isNewRecord = true,
            isFirstDay = true
        )
    }

    fun loadPendingCelebration(context: Context): StreakCelebrationEvent? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val day = prefs.getInt(KEY_PENDING_CELEBRATION_DAY, 0)
        if (day <= 0) {
            if (prefs.getBoolean(KEY_PENDING_WELCOME_SHEET, false)) {
                return StreakCelebrationEvent(1, 0, isNewRecord = true, isFirstDay = true)
            }
            return null
        }
        return StreakCelebrationEvent(
            streakDays = day,
            previousStreakDays = prefs.getInt(KEY_PENDING_CELEBRATION_PREV, (day - 1).coerceAtLeast(0)),
            isNewRecord = prefs.getBoolean(KEY_PENDING_CELEBRATION_RECORD, false),
            isFirstDay = prefs.getBoolean(KEY_PENDING_CELEBRATION_FIRST, day <= 1)
        )
    }

    fun consumePendingCelebration(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PENDING_WELCOME_SHEET, false)
            .remove(KEY_PENDING_CELEBRATION_DAY)
            .remove(KEY_PENDING_CELEBRATION_PREV)
            .remove(KEY_PENDING_CELEBRATION_RECORD)
            .remove(KEY_PENDING_CELEBRATION_FIRST)
            .apply()
        _pendingWelcomeSheet.value = false
        _pendingCelebration.value = null
    }

    fun hasPendingWelcomeSheet(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_PENDING_WELCOME_SHEET, false)
    }

    fun consumePendingWelcomeSheet(context: Context) {
        consumePendingCelebration(context)
    }

    private fun notifyStreakChanged() {
        _streakUpdates.update { it + 1 }
    }

    fun recordSignupTimestamp(context: Context, epochMillis: Long) {
        if (epochMillis <= 0L) return
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMillis))
        setSignupDateIfEarlier(context, dateStr)
    }

    fun setSignupDateIfEarlier(context: Context, dateStr: String) {
        if (dateStr.length != 10) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_SIGNUP_DATE_STR, null)?.takeIf { it.length == 10 }
        if (existing == null || dateStr < existing) {
            prefs.edit().putString(KEY_SIGNUP_DATE_STR, dateStr).apply()
            notifyStreakChanged()
        }
    }

    internal fun computeEffectiveSignupDateStr(
        storedSignupDateStr: String?,
        actionDates: Set<String>
    ): String? {
        val validStored = storedSignupDateStr?.takeIf { it.length == 10 }
        val earliestAction = actionDates.filter { it.length == 10 }.minOrNull()
        return listOfNotNull(validStored, earliestAction).minOrNull()
    }

    internal fun shouldMarkDayMissed(
        cellDateStr: String,
        todayStr: String,
        effectiveSignupDateStr: String?,
        isCompleted: Boolean,
        isFrozen: Boolean
    ): Boolean {
        if (isCompleted || isFrozen) return false
        if (cellDateStr >= todayStr) return false
        if (effectiveSignupDateStr == null) return false
        return cellDateStr >= effectiveSignupDateStr
    }

    fun getEffectiveSignupDateStr(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val stored = prefs.getString(KEY_SIGNUP_DATE_STR, null)
        val dates = prefs.getStringSet(KEY_ACTION_DATES, emptySet()) ?: emptySet()
        return computeEffectiveSignupDateStr(stored, dates)
    }

    fun recordAction(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dates = prefs.getStringSet(KEY_ACTION_DATES, emptySet())?.toMutableSet() ?: mutableSetOf()
        val hadAnyPriorDates = dates.isNotEmpty()
        val prevStreak = if (hadAnyPriorDates) getStreak(context) else 0
        val prevLongest = if (hadAnyPriorDates) getLongestStreak(context) else 0
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (dates.add(todayStr)) {
            prefs.edit().putStringSet(KEY_ACTION_DATES, dates).apply()
            val newStreak = getStreak(context)
            val isFirstDay = !hadAnyPriorDates || newStreak <= 1
            val isNewRecord = newStreak > prevLongest
            val event = StreakCelebrationEvent(
                streakDays = newStreak,
                previousStreakDays = if (newStreak > 1) prevStreak.coerceAtMost(newStreak - 1) else 0,
                isNewRecord = isNewRecord,
                isFirstDay = isFirstDay
            )
            prefs.edit()
                .putInt(KEY_PENDING_CELEBRATION_DAY, event.streakDays)
                .putInt(KEY_PENDING_CELEBRATION_PREV, event.previousStreakDays)
                .putBoolean(KEY_PENDING_CELEBRATION_RECORD, event.isNewRecord)
                .putBoolean(KEY_PENDING_CELEBRATION_FIRST, event.isFirstDay)
                .apply()
            _pendingCelebration.value = event
            notifyStreakChanged()
            syncStreakToDb(context)
        }
        try {
            com.oryno.piggy_ledger.service.NotificationEngagementPolicy.recordUserAction(context)
        } catch (_: Exception) { }
        // Trigger update for financial widgets
        com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
    }

    fun removeTodayAction(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dates = prefs.getStringSet(KEY_ACTION_DATES, emptySet())?.toMutableSet() ?: mutableSetOf()
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (dates.remove(todayStr)) {
            prefs.edit().putStringSet(KEY_ACTION_DATES, dates).apply()
            notifyStreakChanged()
            syncStreakToDb(context)
        }
        // Trigger update for financial widgets
        com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
    }

    fun getStreakAndFrozenDates(context: Context): Pair<Int, Set<String>> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dates = prefs.getStringSet(KEY_ACTION_DATES, emptySet()) ?: return Pair(1, emptySet())
        if (dates.isEmpty()) return Pair(1, emptySet())

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        
        val currentDay = Calendar.getInstance()
        var streak = 0
        var consecutiveFreezes = 0
        val monthFreezes = mutableMapOf<String, Int>()
        var isFirstDay = true

        val frozenDates = mutableSetOf<String>()
        val pendingFreezes = mutableSetOf<String>()

        var earliestDateStr = "9999-99-99"
        for (d in dates) {
            if (d < earliestDateStr) earliestDateStr = d
        }

        while (true) {
            val dateStr = dateFormat.format(currentDay.time)
            val monthStr = monthFormat.format(currentDay.time)

            if (dates.contains(dateStr)) {
                streak++
                consecutiveFreezes = 0
                frozenDates.addAll(pendingFreezes)
                pendingFreezes.clear()
            } else {
                if (!isFirstDay) {
                    val freezes = monthFreezes[monthStr] ?: 0
                    if (consecutiveFreezes < 3 && freezes < 5) {
                        consecutiveFreezes++
                        monthFreezes[monthStr] = freezes + 1
                        pendingFreezes.add(dateStr)
                    } else {
                        break
                    }
                }
            }

            if (dateStr < earliestDateStr) {
                break
            }

            currentDay.add(Calendar.DAY_OF_YEAR, -1)
            isFirstDay = false
        }
        
        return Pair(maxOf(1, streak), frozenDates)
    }

    fun getStreak(context: Context): Int {
        return getStreakAndFrozenDates(context).first
    }

    fun getLongestStreak(context: Context): Int {
        val dates = getActionDates(context)
        if (dates.isEmpty()) return 1
        val sortedDates = dates.sorted()
        val utcFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }

        var maxStreak = 0
        var currentStreak = 0
        var prevDayMillis: Long? = null

        for (dateStr in sortedDates) {
            val date = try { utcFormat.parse(dateStr) } catch (_: Exception) { null } ?: continue
            val currDayMillis = date.time

            if (prevDayMillis == null) {
                currentStreak = 1
            } else {
                val diffDays = ((currDayMillis - prevDayMillis) / 86_400_000L).toInt()
                if (diffDays == 1) {
                    currentStreak++
                } else if (diffDays > 1) {
                    currentStreak = 1
                }
            }
            if (currentStreak > maxStreak) {
                maxStreak = currentStreak
            }
            prevDayMillis = currDayMillis
        }
        val activeStreak = getStreak(context)
        return maxOf(1, maxOf(maxStreak, activeStreak))
    }

    fun getFrozenDates(context: Context): Set<String> {
        return getStreakAndFrozenDates(context).second
    }

    fun hasActionToday(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dates = prefs.getStringSet(KEY_ACTION_DATES, emptySet()) ?: return false
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return dates.contains(todayStr)
    }

    fun getConsecutiveMissedDays(context: Context): Int {
        val dates = getActionDates(context)
        if (dates.isEmpty()) return 0
        val effectiveSignupDateStr = getEffectiveSignupDateStr(context)
        
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val currentDay = Calendar.getInstance()
        var missed = 0
        
        while (true) {
            val dateStr = dateFormat.format(currentDay.time)
            if (dates.contains(dateStr)) {
                break
            }
            if (effectiveSignupDateStr != null && dateStr < effectiveSignupDateStr) {
                break
            }
            missed++
            currentDay.add(Calendar.DAY_OF_YEAR, -1)
            
            if (missed > 100) break
        }
        return missed
    }

    fun getActionDates(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_ACTION_DATES, emptySet()) ?: emptySet()
    }

    fun setActionDates(context: Context, dates: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_ACTION_DATES, dates).apply()
        notifyStreakChanged()
        syncStreakToDb(context)
        com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
    }

    fun clear(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        _pendingWelcomeSheet.value = false
        _pendingCelebration.value = null
        notifyStreakChanged()
        com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
    }

    fun syncFromCloud(context: Context, remoteDates: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val localDates = prefs.getStringSet(KEY_ACTION_DATES, emptySet()) ?: emptySet()
        val merged = localDates.toMutableSet().apply { addAll(remoteDates) }
        prefs.edit().putStringSet(KEY_ACTION_DATES, merged).apply()
        notifyStreakChanged()
        com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
    }

    fun rebuildFromRoom(context: Context, activeDates: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_ACTION_DATES, activeDates).apply()
        notifyStreakChanged()
        com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
        android.util.Log.d("StreakManager", "rebuildFromRoom: ${activeDates.size} dates written to prefs")
    }

    fun syncStreakToDb(context: Context) {
        if (UserPreferences.isLogoutInProgress()) return
        val startEpoch = UserPreferences.authSessionEpoch.get()
        val appContext = context.applicationContext
        streakScope.launch {
            try {
                if (UserPreferences.isLogoutInProgress() || UserPreferences.authSessionEpoch.get() != startEpoch) {
                    return@launch
                }
                val user = com.clerk.api.Clerk.userFlow.value
                val userId = user?.id ?: "local_user"
                val dates = getActionDates(appContext)
                val dao = PiggyLedgerDatabase.getInstance(appContext).piggyLedgerDao()

                if (UserPreferences.isLogoutInProgress() || UserPreferences.authSessionEpoch.get() != startEpoch) {
                    return@launch
                }

                val existingRows = dao.getAllStreakDatesSync()
                val existingForUser = existingRows.filter { it.userId == userId }

                // GUARD: prefs empty + Room has active rows = pull hasn't populated prefs yet.
                // Wiping here would tombstone everything and push to the server. Bail out.
                if (dates.isEmpty()) {
                    val activeInRoom = existingForUser.filter { !it.is_deleted }
                    if (activeInRoom.isNotEmpty()) {
                        android.util.Log.w(
                            "StreakManager",
                            "syncStreakToDb: prefs empty but Room has ${activeInRoom.size} active rows — skipping"
                        )
                        return@launch
                    }
                }

                val now = System.currentTimeMillis()
                val existingById = existingForUser.associateBy { it.id }
                val toUpsert = dates.mapNotNull { dateStr ->
                    val id = "${userId}_$dateStr"
                    val existing = existingById[id]
                    if (existing == null || existing.is_deleted) {
                        StreakDateEntity(
                            id = id,
                            userId = userId,
                            dateStr = dateStr,
                            createdAt = existing?.createdAt ?: now,
                            updatedAt = now,
                            isSynced = false,
                            is_deleted = false
                        )
                    } else {
                        null
                    }
                }
                if (toUpsert.isNotEmpty()) {
                    dao.insertStreakDates(toUpsert)
                }

                // Tombstone Room rows whose dateStr left the prefs set.
                try {
                    for (row in existingForUser) {
                        if (!row.is_deleted && !dates.contains(row.dateStr)) {
                            dao.deleteStreakDateById(row.id, now)
                        }
                    }
                } catch (_e: Exception) {}

                if (!UserPreferences.isLogoutInProgress() && UserPreferences.authSessionEpoch.get() == startEpoch) {
                    com.oryno.piggy_ledger.service.SyncWorker.scheduleOneTime(appContext)
                }
            } catch (e: Exception) {
                android.util.Log.e("StreakManager", "Failed to sync streak dates to Room", e)
            }
        }
    }

    fun getStreakMessagesAsset(context: Context): String {
        val lang = (UserPreferences.getSavedAppLanguageSync(context) ?: Locale.getDefault().toLanguageTag())
            .lowercase(Locale.ROOT)
        return when {
            lang.startsWith("ar-eg") || lang.startsWith("ar_eg") -> "piggy_streak_messages_ar_eg.json"
            lang.startsWith("ar") -> "piggy_streak_messages_ar.json"
            else -> "piggy_streak_messages.json"
        }
    }

}
