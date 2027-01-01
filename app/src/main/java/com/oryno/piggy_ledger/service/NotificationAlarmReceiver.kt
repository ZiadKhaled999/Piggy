package com.oryno.piggy_ledger.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.StreakManager
import com.oryno.piggy_ledger.ui.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class NotificationAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra(KEY_NOTIF_TYPE) ?: return
        val targetHour = intent.getIntExtra(KEY_TARGET_HOUR, 20)

        Log.d("NotificationAlarm", "Alarm triggered for type: $type at hour: $targetHour")

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (com.oryno.piggy_ledger.data.UserPreferences.getSavedAppLanguageSync(context).isNullOrBlank()) {
                    try {
                        val dsLang = com.oryno.piggy_ledger.data.UserPreferences(context).appLanguage.first()
                        if (!dsLang.isNullOrBlank()) {
                            com.oryno.piggy_ledger.data.UserPreferences.saveAppLanguageSync(context, dsLang)
                        }
                    } catch (_: Exception) { }
                }

                when (type) {
                    NotificationWorker.TYPE_EVENING_CHECK_IN,
                    NotificationWorker.TYPE_STREAK,
                    NotificationWorker.TYPE_GOAL,
                    NotificationWorker.TYPE_MOTIVATION -> {
                        EveningCheckInDispatcher.dispatch(context)
                    }
                    NotificationWorker.TYPE_DEADLINE -> {
                        LoanDeadlineNotifier.notifyOverdueLoans(
                            context = context,
                            minIntervalMs = java.util.concurrent.TimeUnit.HOURS.toMillis(3)
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("NotificationAlarm", "Error posting notification in receiver", e)
            } finally {
                // Reschedule only the consolidated evening check-in and deadline alarms.
                if (type == NotificationWorker.TYPE_EVENING_CHECK_IN || type == NotificationWorker.TYPE_DEADLINE) {
                    NotificationScheduler.scheduleNextAlarm(context, type, targetHour)
                }
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val KEY_NOTIF_TYPE = "key_notif_type"
        const val KEY_TARGET_HOUR = "key_target_hour"
    }
}
