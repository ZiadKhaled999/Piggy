package com.oryno.piggy_ledger.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.StreakManager
import com.oryno.piggy_ledger.ui.NotificationHelper

class NotificationWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Ensure synchronous language preference is populated from DataStore if needed
        if (com.oryno.piggy_ledger.data.UserPreferences.getSavedAppLanguageSync(context).isNullOrBlank()) {
            try {
                val dsLang = com.oryno.piggy_ledger.data.UserPreferences(context).appLanguage.first()
                if (!dsLang.isNullOrBlank()) {
                    com.oryno.piggy_ledger.data.UserPreferences.saveAppLanguageSync(context, dsLang)
                }
            } catch (_: Exception) { }
        }

        val type = inputData.getString(KEY_NOTIF_TYPE) ?: return Result.success()

        when (type) {
            TYPE_EVENING_CHECK_IN,
            TYPE_STREAK,
            TYPE_GOAL,
            TYPE_MOTIVATION -> {
                EveningCheckInDispatcher.dispatch(context)
            }
            TYPE_DEADLINE -> {
                LoanDeadlineNotifier.notifyOverdueLoans(
                    context = context,
                    minIntervalMs = java.util.concurrent.TimeUnit.HOURS.toMillis(4)
                )
            }
        }

        return Result.success()
    }

    companion object {
        const val KEY_NOTIF_TYPE = "notif_type"
        const val TYPE_EVENING_CHECK_IN = "evening_check_in"
        const val TYPE_STREAK = "streak_warning"
        const val TYPE_GOAL = "goal_reminder"
        const val TYPE_MOTIVATION = "motivation"
        const val TYPE_DEADLINE = "deadline_reminder"
    }
}
