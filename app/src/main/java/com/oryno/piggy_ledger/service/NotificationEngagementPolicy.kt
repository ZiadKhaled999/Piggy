package com.oryno.piggy_ledger.service

import android.content.Context
import android.util.Log
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.StreakManager
import com.oryno.piggy_ledger.data.SubscriptionEntity
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.ui.NotificationHelper
import com.oryno.piggy_ledger.ui.getCurrencySymbol
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Central gating, frequency-capping, recency-cooldown, and conversion-window policy
 * for non-transaction local notifications.
 */
object NotificationEngagementPolicy {

    private const val TAG = "NotifEngagementPolicy"
    private const val PREFS_NAME = "piggy_notification_engagement_prefs"

    private const val KEY_LAST_APP_OPEN_DAY = "last_app_open_epoch_day"
    private const val KEY_LAST_ACTION_DAY = "last_action_epoch_day"
    private const val KEY_LAST_EVENING_DISPATCH_DAY = "last_evening_dispatch_epoch_day"
    private const val KEY_LAST_FINANCIAL_ALERT_DAY = "last_financial_alert_epoch_day"
    private const val KEY_PAUSE_NOTICE_SENT = "pause_notice_sent_for_gap"
    private const val KEY_START_FRESH_SENT = "start_fresh_sent_for_gap"
    private const val KEY_MOTIVATION_HISTORY_JSON = "motivation_phrase_history_json"

    // 2-hour conversion attribution window state
    private const val KEY_LAST_SENT_TYPE = "last_sent_notif_type"
    private const val KEY_LAST_SENT_PHRASE_INDEX = "last_sent_phrase_index"
    private const val KEY_LAST_SENT_AT_MS = "last_sent_at_ms"
    private const val KEY_LAST_SENT_CONVERTED = "last_sent_converted"
    private const val KEY_CONV_STATS_JSON = "conv_stats_json"

    const val INACTIVITY_CUTOFF_DAYS = 7L
    const val MOTIVATION_COOLDOWN_DAYS = 14L
    const val CONVERSION_WINDOW_MS = 2L * 60L * 60L * 1000L // 2 hours

    private const val MILLIS_PER_DAY = 86_400_000L
    private const val UNSET_DAY = -1L

    /**
     * Converts a timestamp into a local-calendar epoch day (independent of UTC midnight shifts).
     */
    fun localEpochDay(millis: Long = System.currentTimeMillis()): Long {
        val local = Calendar.getInstance().apply { timeInMillis = millis }
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                local.get(Calendar.YEAR),
                local.get(Calendar.MONTH),
                local.get(Calendar.DAY_OF_MONTH),
                0, 0, 0
            )
        }
        return utc.timeInMillis / MILLIS_PER_DAY
    }

    internal fun parseActionDateToEpochDay(dateStr: String): Long? {
        return try {
            val utcFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            val parsed = utcFormat.parse(dateStr) ?: return null
            parsed.time / MILLIS_PER_DAY
        } catch (_: Exception) {
            null
        }
    }

    fun recordAppOpen(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = localEpochDay(nowMillis)
        prefs.edit()
            .putLong(KEY_LAST_APP_OPEN_DAY, today)
            // Opening the app ends the 7-day silent pause cycle so future gaps can pause cleanly again.
            .putBoolean(KEY_PAUSE_NOTICE_SENT, false)
            .apply()
    }

    fun recordUserAction(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        trigger: String = "action_logged"
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = localEpochDay(nowMillis)
        prefs.edit()
            .putLong(KEY_LAST_ACTION_DAY, today)
            .putBoolean(KEY_PAUSE_NOTICE_SENT, false)
            .putBoolean(KEY_START_FRESH_SENT, false)
            .apply()
        checkAndRecordConversion(context, nowMillis = nowMillis, trigger = trigger)
    }

    fun recordNoSpendConversion(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return checkAndRecordConversion(context, nowMillis = nowMillis, trigger = "no_spend_tap")
    }

    fun recordFinancialAlertSent(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_FINANCIAL_ALERT_DAY, localEpochDay(nowMillis))
            .apply()
    }

    fun hasFinancialAlertToday(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_LAST_FINANCIAL_ALERT_DAY, UNSET_DAY) == localEpochDay(nowMillis)
    }

    fun hasOpenedToday(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_LAST_APP_OPEN_DAY, UNSET_DAY) == localEpochDay(nowMillis)
    }

    fun hasLoggedToday(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loggedDay = prefs.getLong(KEY_LAST_ACTION_DAY, UNSET_DAY)
        return loggedDay == localEpochDay(nowMillis) || StreakManager.hasActionToday(context)
    }

    fun getLastActiveEpochDay(context: Context): Long? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val openDay = prefs.getLong(KEY_LAST_APP_OPEN_DAY, UNSET_DAY).takeIf { it != UNSET_DAY }
        val actionDay = prefs.getLong(KEY_LAST_ACTION_DAY, UNSET_DAY).takeIf { it != UNSET_DAY }
        val streakDay = StreakManager.getActionDates(context)
            .mapNotNull { parseActionDateToEpochDay(it) }
            .maxOrNull()
        return listOfNotNull(openDay, actionDay, streakDay).maxOrNull()
    }

    fun getDaysSinceLastOpenOrLog(context: Context, nowMillis: Long = System.currentTimeMillis()): Long {
        val lastActive = getLastActiveEpochDay(context) ?: return 0L
        val today = localEpochDay(nowMillis)
        return (today - lastActive).coerceAtLeast(0L)
    }

    fun hasEveningCheckInSentToday(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_LAST_EVENING_DISPATCH_DAY, UNSET_DAY) == localEpochDay(nowMillis)
    }

    fun markEveningCheckInSentToday(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_EVENING_DISPATCH_DAY, localEpochDay(nowMillis))
            .apply()
    }

    fun hasSentPauseNoticeThisGap(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_PAUSE_NOTICE_SENT, false)
    }

    fun markPauseNoticeSent(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PAUSE_NOTICE_SENT, true)
            .apply()
    }

    fun hasSentStartFreshThisGap(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_START_FRESH_SENT, false)
    }

    fun markStartFreshSent(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_START_FRESH_SENT, true)
            .apply()
    }

    // -------------------------------------------------------------------------
    // Motivation Phrase 14-Day Recency Cooldown
    // -------------------------------------------------------------------------

    fun pickMotivationPhraseIndex(
        context: Context,
        totalPhrases: Int,
        todayEpochDay: Long = localEpochDay(),
        cooldownDays: Long = MOTIVATION_COOLDOWN_DAYS,
        random: Random = Random.Default
    ): Int {
        if (totalPhrases <= 0) return -1
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_MOTIVATION_HISTORY_JSON, null)
        val history = parseHistoryJson(raw, totalPhrases)

        val chosen = selectPhraseIndex(
            history = history,
            totalPhrases = totalPhrases,
            todayEpochDay = todayEpochDay,
            cooldownDays = cooldownDays,
            random = random
        )
        if (chosen >= 0) {
            history[chosen] = todayEpochDay
            prefs.edit()
                .putString(KEY_MOTIVATION_HISTORY_JSON, serializeHistoryJson(history))
                .apply()
        }
        return chosen
    }

    internal fun selectPhraseIndex(
        history: Map<Int, Long>,
        totalPhrases: Int,
        todayEpochDay: Long,
        cooldownDays: Long = MOTIVATION_COOLDOWN_DAYS,
        random: Random = Random.Default
    ): Int {
        if (totalPhrases <= 0) return -1
        val eligible = (0 until totalPhrases).filter { idx ->
            val lastDay = history[idx]
            lastDay == null || (todayEpochDay - lastDay) >= cooldownDays
        }
        if (eligible.isNotEmpty()) {
            return eligible[random.nextInt(eligible.size)]
        }
        // Fallback if every phrase was sent inside the cooldown window: pick least-recently-used.
        return (0 until totalPhrases).minByOrNull { idx -> history[idx] ?: Long.MIN_VALUE } ?: 0
    }

    private fun parseHistoryJson(raw: String?, totalPhrases: Int): MutableMap<Int, Long> {
        val result = mutableMapOf<Int, Long>()
        if (raw.isNullOrBlank()) return result
        return try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val idx = key.toIntOrNull() ?: continue
                if (idx in 0 until totalPhrases) {
                    result[idx] = obj.optLong(key, UNSET_DAY)
                }
            }
            result
        } catch (_: Exception) {
            result
        }
    }

    private fun serializeHistoryJson(history: Map<Int, Long>): String {
        val obj = JSONObject()
        history.forEach { (idx, day) ->
            if (day >= 0L) {
                obj.put(idx.toString(), day)
            }
        }
        return obj.toString()
    }

    // -------------------------------------------------------------------------
    // Lightweight 2-Hour Conversion Window Tracking
    // -------------------------------------------------------------------------

    fun recordNotificationSent(
        context: Context,
        notifType: String,
        phraseIndex: Int = -1,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LAST_SENT_TYPE, notifType)
            .putInt(KEY_LAST_SENT_PHRASE_INDEX, phraseIndex)
            .putLong(KEY_LAST_SENT_AT_MS, nowMillis)
            .putBoolean(KEY_LAST_SENT_CONVERTED, false)
            .apply()

        incrementLocalStat(prefs, field = "sent", notifType = notifType, phraseIndex = phraseIndex)

        val props = mutableMapOf<String, Any?>("notif_type" to notifType)
        if (phraseIndex >= 0) props["phrase_index"] = phraseIndex
        PiggyAnalytics.trackEvent("notification_sent", props)
    }

    fun recordNotificationOpened(
        notifType: String,
        phraseIndex: Int = -1,
        source: String = "tap"
    ) {
        val props = mutableMapOf<String, Any?>(
            "notif_type" to notifType,
            "source" to source
        )
        if (phraseIndex >= 0) props["phrase_index"] = phraseIndex
        PiggyAnalytics.trackEvent("notification_opened", props)
    }

    fun isWithinConversionWindow(
        sentAtMs: Long,
        nowMillis: Long,
        alreadyConverted: Boolean,
        windowMs: Long = CONVERSION_WINDOW_MS
    ): Boolean {
        if (alreadyConverted || sentAtMs <= 0L) return false
        val elapsed = nowMillis - sentAtMs
        return elapsed in 0L..windowMs
    }

    fun checkAndRecordConversion(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        trigger: String = "action_logged"
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sentAtMs = prefs.getLong(KEY_LAST_SENT_AT_MS, 0L)
        val alreadyConverted = prefs.getBoolean(KEY_LAST_SENT_CONVERTED, true)
        val notifType = prefs.getString(KEY_LAST_SENT_TYPE, null)?.takeIf { it.isNotBlank() } ?: return false
        val phraseIndex = prefs.getInt(KEY_LAST_SENT_PHRASE_INDEX, -1)

        if (!isWithinConversionWindow(sentAtMs, nowMillis, alreadyConverted)) {
            return false
        }

        prefs.edit()
            .putBoolean(KEY_LAST_SENT_CONVERTED, true)
            .apply()

        val elapsedMs = (nowMillis - sentAtMs).coerceAtLeast(0L)
        incrementLocalStat(prefs, field = "converted", notifType = notifType, phraseIndex = phraseIndex)

        val props = mutableMapOf<String, Any?>(
            "notif_type" to notifType,
            "elapsed_ms" to elapsedMs,
            "trigger" to trigger
        )
        if (phraseIndex >= 0) props["phrase_index"] = phraseIndex
        PiggyAnalytics.trackEvent("notification_converted", props)
        return true
    }

    fun getConversionStatsJson(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CONV_STATS_JSON, "{}") ?: "{}"
    }

    private fun incrementLocalStat(
        prefs: android.content.SharedPreferences,
        field: String,
        notifType: String,
        phraseIndex: Int
    ) {
        try {
            val root = JSONObject(prefs.getString(KEY_CONV_STATS_JSON, "{}") ?: "{}")
            val byType = root.optJSONObject("by_type") ?: JSONObject()
            val typeObj = byType.optJSONObject(notifType) ?: JSONObject()
            typeObj.put(field, typeObj.optInt(field, 0) + 1)
            byType.put(notifType, typeObj)
            root.put("by_type", byType)

            if (phraseIndex >= 0) {
                val byPhrase = root.optJSONObject("by_phrase") ?: JSONObject()
                val pKey = phraseIndex.toString()
                val phraseObj = byPhrase.optJSONObject(pKey) ?: JSONObject()
                phraseObj.put(field, phraseObj.optInt(field, 0) + 1)
                byPhrase.put(pKey, phraseObj)
                root.put("by_phrase", byPhrase)
            }
            prefs.edit().putString(KEY_CONV_STATS_JSON, root.toString()).apply()
        } catch (_: Exception) { }
    }

    // -------------------------------------------------------------------------
    // Pure Evening Check-In Priority Decision Model (Unit-Testable)
    // -------------------------------------------------------------------------

    data class EveningInput(
        val daysSinceLastOpenOrLog: Long,
        val hasSentPauseNoticeThisGap: Boolean,
        val hasEveningSentToday: Boolean,
        val hasFinancialAlertTodayOrDue: Boolean,
        val currentStreak: Int,
        val hasLoggedToday: Boolean,
        val hasOpenedToday: Boolean,
        val consecutiveMissedDays: Int,
        val hasSentStartFreshThisGap: Boolean,
        val hasClosestIncompleteGoal: Boolean
    )

    sealed interface EveningDecision {
        data object Skip : EveningDecision
        data object SendPauseNotice : EveningDecision
        data object FinancialAlertPriority : EveningDecision
        data class SendStreakAtRisk(val currentStreak: Int) : EveningDecision
        data class SendStartFresh(val daysMissed: Int) : EveningDecision
        data object SendGoalReminder : EveningDecision
        data object SendMotivation : EveningDecision
    }

    fun evaluateEveningDecision(input: EveningInput): EveningDecision {
        // Priority 1: Real financial stakes always win over engagement nudges (even past Day 7 pause).
        if (input.hasFinancialAlertTodayOrDue) {
            return EveningDecision.FinancialAlertPriority
        }

        // At most one engagement notification per local calendar day.
        if (input.hasEveningSentToday) {
            return EveningDecision.Skip
        }

        // 7-day inactivity cutoff: pause 1001/1002/1003 and send one calm pause notice.
        if (input.daysSinceLastOpenOrLog >= INACTIVITY_CUTOFF_DAYS) {
            return if (!input.hasSentPauseNoticeThisGap) {
                EveningDecision.SendPauseNotice
            } else {
                EveningDecision.Skip
            }
        }

        // Priority 2a: Streak at risk BEFORE it breaks (active streak >= 2 and not logged today).
        if (input.currentStreak >= 2 && !input.hasLoggedToday && input.consecutiveMissedDays == 1) {
            return EveningDecision.SendStreakAtRisk(input.currentStreak)
        }

        // Priority 2b: Already missed 2..6 days — send one gentle "Start fresh" before Day 7 pause.
        if (input.consecutiveMissedDays in 2 until INACTIVITY_CUTOFF_DAYS.toInt() && !input.hasSentStartFreshThisGap) {
            return EveningDecision.SendStartFresh(input.consecutiveMissedDays)
        }

        // Priority 3: Closest incomplete goal.
        if (input.hasClosestIncompleteGoal) {
            return EveningDecision.SendGoalReminder
        }

        // Priority 4: Daily motivation ONLY if nothing above matched AND user hasn't opened or logged today.
        if (!input.hasLoggedToday && !input.hasOpenedToday) {
            return EveningDecision.SendMotivation
        }

        return EveningDecision.Skip
    }

    fun hasDueSubscriptionOrTrialToday(
        context: Context,
        subscriptions: List<SubscriptionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return subscriptions.any { sub ->
            if (sub.is_deleted || !sub.isActive || !sub.status.equals("ACTIVE", ignoreCase = true) || !sub.reminderEnabled) {
                return@any false
            }
            if (sub.autoDebit && sub.nextRenewalDate < nowMillis) {
                return@any false
            }
            val renewalLeadDays = DeadlineAndReminderUtils.getSubscriptionRenewalLeadDays(context, sub)
            val daysUntilRenewal = DeadlineAndReminderUtils.calendarDaysBetween(nowMillis, sub.nextRenewalDate)
            val renewalDue = daysUntilRenewal <= 0 ||
                daysUntilRenewal in renewalLeadDays ||
                (sub.reminderDailyRepeat && renewalLeadDays.any { daysUntilRenewal <= it })

            val trialDue = sub.hasFreeTrial &&
                sub.trialEndsAt > 0L &&
                DeadlineAndReminderUtils.isSubscriptionTrialReminderEnabled(context, sub.id) &&
                run {
                    val trialLeads = DeadlineAndReminderUtils.getSubscriptionTrialLeadDays(context, sub.id)
                    val daysUntilTrialEnd = DeadlineAndReminderUtils.calendarDaysBetween(nowMillis, sub.trialEndsAt)
                    daysUntilTrialEnd <= 0 || daysUntilTrialEnd in trialLeads
                }

            renewalDue || trialDue
        }
    }
}

/**
 * Single daily evening check-in dispatcher shared by AlarmManager and WorkManager backup.
 * Guarantees at most one engagement notification per day using [NotificationEngagementPolicy].
 */
object EveningCheckInDispatcher {

    private const val TAG = "EveningCheckInDispatch"
    private val dispatchMutex = Mutex()

    suspend fun dispatch(context: Context) = dispatchMutex.withLock {
        try {
            if (UserPreferences.getSavedAppLanguageSync(context).isNullOrBlank()) {
                try {
                    val dsLang = UserPreferences(context).appLanguage.first()
                    if (!dsLang.isNullOrBlank()) {
                        UserPreferences.saveAppLanguageSync(context, dsLang)
                    }
                } catch (_: Exception) { }
            }

            val now = System.currentTimeMillis()
            val db = PiggyLedgerDatabase.getInstance(context)
            val dao = db.piggyLedgerDao()

            val allLoans = dao.getAllLoansSync()
            val allPayments = dao.getAllLoanPaymentsSync()
            val overdueLoans = DeadlineAndReminderUtils.filterOverdueLoansWithRemaining(allLoans, allPayments, now)
            val hasOverdueLoan = overdueLoans.isNotEmpty()

            val subscriptions = dao.getAllSubscriptionsSyncFull()
            val hasDueSubOrTrial = NotificationEngagementPolicy.hasDueSubscriptionOrTrialToday(context, subscriptions, now)

            val hasFinancialAlert = hasOverdueLoan ||
                hasDueSubOrTrial ||
                NotificationEngagementPolicy.hasFinancialAlertToday(context, now)

            val goals = dao.getActiveGoalsSync()
            val transactions = dao.getActiveTransactionsSync()
            val closestGoalPair = NotificationHelper.findClosestIncompleteGoal(goals, transactions)

            val input = NotificationEngagementPolicy.EveningInput(
                daysSinceLastOpenOrLog = NotificationEngagementPolicy.getDaysSinceLastOpenOrLog(context, now),
                hasSentPauseNoticeThisGap = NotificationEngagementPolicy.hasSentPauseNoticeThisGap(context),
                hasEveningSentToday = NotificationEngagementPolicy.hasEveningCheckInSentToday(context, now),
                hasFinancialAlertTodayOrDue = hasFinancialAlert,
                currentStreak = StreakManager.getStreak(context),
                hasLoggedToday = NotificationEngagementPolicy.hasLoggedToday(context, now),
                hasOpenedToday = NotificationEngagementPolicy.hasOpenedToday(context, now),
                consecutiveMissedDays = StreakManager.getConsecutiveMissedDays(context),
                hasSentStartFreshThisGap = NotificationEngagementPolicy.hasSentStartFreshThisGap(context),
                hasClosestIncompleteGoal = closestGoalPair != null
            )

            val decision = NotificationEngagementPolicy.evaluateEveningDecision(input)
            val notificationHelper = NotificationHelper(context)

            when (decision) {
                is NotificationEngagementPolicy.EveningDecision.FinancialAlertPriority -> {
                    if (hasOverdueLoan) {
                        LoanDeadlineNotifier.notifyOverdueLoans(
                            context = context,
                            minIntervalMs = TimeUnit.HOURS.toMillis(3)
                        )
                    }
                    // Skip engagement notifications tonight so financial alerts own the evening slot.
                    NotificationEngagementPolicy.markEveningCheckInSentToday(context, now)
                }

                is NotificationEngagementPolicy.EveningDecision.SendPauseNotice -> {
                    notificationHelper.showRemindersPausedNotification()
                    NotificationEngagementPolicy.markPauseNoticeSent(context)
                    NotificationEngagementPolicy.markEveningCheckInSentToday(context, now)
                }

                is NotificationEngagementPolicy.EveningDecision.SendStreakAtRisk -> {
                    notificationHelper.showStreakWarningNotification(
                        currentStreak = decision.currentStreak,
                        isStartFresh = false
                    )
                    NotificationEngagementPolicy.markEveningCheckInSentToday(context, now)
                }

                is NotificationEngagementPolicy.EveningDecision.SendStartFresh -> {
                    notificationHelper.showStreakWarningNotification(
                        daysMissed = decision.daysMissed,
                        isStartFresh = true
                    )
                    NotificationEngagementPolicy.markStartFreshSent(context)
                    NotificationEngagementPolicy.markEveningCheckInSentToday(context, now)
                }

                is NotificationEngagementPolicy.EveningDecision.SendGoalReminder -> {
                    val goalPair = closestGoalPair ?: return@withLock
                    val amountLeft = goalPair.first.targetAmount - goalPair.second
                    val currencyCode = try {
                        UserPreferences(context).appCurrency.first()
                    } catch (_: Exception) {
                        "EGP"
                    }
                    val currencySymbol = getCurrencySymbol(currencyCode)
                    val amountStr = String.format(Locale.US, "%s%.2f", currencySymbol, amountLeft)
                    notificationHelper.showGoalReminderNotification(goalPair.first.name, amountStr)
                    NotificationEngagementPolicy.markEveningCheckInSentToday(context, now)
                }

                is NotificationEngagementPolicy.EveningDecision.SendMotivation -> {
                    val (phraseIndex, quote) = NotificationHelper.getNextMotivationQuote(context)
                    if (quote.isNotBlank()) {
                        notificationHelper.showMotivationNotification(quote, phraseIndex = phraseIndex)
                        NotificationEngagementPolicy.markEveningCheckInSentToday(context, now)
                    }
                }

                is NotificationEngagementPolicy.EveningDecision.Skip -> {
                    Log.d(TAG, "Evening check-in skipped for today")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to dispatch evening check-in", e)
        }
    }
}
