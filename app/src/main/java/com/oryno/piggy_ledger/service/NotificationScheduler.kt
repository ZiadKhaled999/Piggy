package com.oryno.piggy_ledger.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

object NotificationScheduler {

    const val EVENING_CHECK_IN_HOUR = 20 // Single 8:00 PM priority check-in slot
    val DEADLINE_ALARM_HOURS = listOf(9, 14, 20) // 9:00 AM, 2:00 PM, 8:00 PM
    const val DEADLINE_PERIODIC_WORK_NAME = "deadline_reminder_periodic_6h"

    fun scheduleAll(context: Context) {
        // Retire legacy separate 18:00 / 19:00 / 20:00 schedules on upgrading installs.
        cancelLegacyEngagementSchedules(context)

        // 1. Schedule via WorkManager (Background periodic backup)
        scheduleWorkManager(context, NotificationWorker.TYPE_EVENING_CHECK_IN, EVENING_CHECK_IN_HOUR)
        scheduleDeadlineWorkManager(context) // Every 6 hours backup for overdue loans

        // 2. Schedule via AlarmManager (Guaranteed execution even when app is closed/killed)
        scheduleAlarm(context, NotificationWorker.TYPE_EVENING_CHECK_IN, EVENING_CHECK_IN_HOUR)
        DEADLINE_ALARM_HOURS.forEach { hour ->
            scheduleAlarm(context, NotificationWorker.TYPE_DEADLINE, hour)
        }
    }

    private fun cancelLegacyEngagementSchedules(context: Context) {
        val legacyTypes = listOf(
            NotificationWorker.TYPE_STREAK,
            NotificationWorker.TYPE_GOAL,
            NotificationWorker.TYPE_MOTIVATION
        )
        try {
            val wm = WorkManager.getInstance(context.applicationContext)
            legacyTypes.forEach { type -> wm.cancelUniqueWork(type) }
        } catch (e: Exception) {
            Log.w("NotificationScheduler", "Failed canceling legacy WorkManager reminders", e)
        }
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            listOf(2002, 2003).forEach { requestCode ->
                val intent = Intent(context, NotificationAlarmReceiver::class.java)
                val pi = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pi != null) {
                    alarmManager.cancel(pi)
                    pi.cancel()
                }
            }
        } catch (e: Exception) {
            Log.w("NotificationScheduler", "Failed canceling legacy engagement alarms", e)
        }
    }

    private fun scheduleWorkManager(context: Context, type: String, targetHour: Int) {
        // FIX(first-install-crash): this is called from MainActivity.onCreate with no
        // guard. A corrupt WorkManager DB (restored backup) must degrade to alarms
        // only, never crash the launch.
        try {
            val currentDate = Calendar.getInstance()
            val dueDate = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, targetHour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (before(currentDate)) {
                    add(Calendar.HOUR_OF_DAY, 24)
                }
            }

            val timeDiff = (dueDate.timeInMillis - currentDate.timeInMillis).coerceAtLeast(0L)

            val data = Data.Builder()
                .putString(NotificationWorker.KEY_NOTIF_TYPE, type)
                .build()

            val dailyWorkRequest = PeriodicWorkRequestBuilder<NotificationWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(timeDiff, TimeUnit.MILLISECONDS)
                .setInputData(data)
                .addTag(type)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                type,
                ExistingPeriodicWorkPolicy.KEEP,
                dailyWorkRequest
            )
        } catch (e: Exception) {
            Log.e("NotificationScheduler", "WorkManager schedule failed for $type, alarms still active", e)
        }
    }

    private fun scheduleDeadlineWorkManager(context: Context) {
        try {
            val data = Data.Builder()
                .putString(NotificationWorker.KEY_NOTIF_TYPE, NotificationWorker.TYPE_DEADLINE)
                .build()

            val periodicWorkRequest = PeriodicWorkRequestBuilder<NotificationWorker>(6, TimeUnit.HOURS)
                .setInputData(data)
                .addTag(NotificationWorker.TYPE_DEADLINE)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                DEADLINE_PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicWorkRequest
            )
        } catch (e: Exception) {
            Log.e("NotificationScheduler", "WorkManager periodic schedule failed for deadline reminders", e)
        }
    }

    fun alarmRequestCode(type: String, targetHour: Int): Int {
        return when (type) {
            NotificationWorker.TYPE_EVENING_CHECK_IN,
            NotificationWorker.TYPE_STREAK -> 2001
            NotificationWorker.TYPE_GOAL -> 2002
            NotificationWorker.TYPE_MOTIVATION -> 2003
            NotificationWorker.TYPE_DEADLINE -> when (targetHour) {
                9 -> 2004
                14 -> 2005
                20 -> 2006
                else -> 2004 + targetHour
            }
            else -> 2000
        }
    }

    fun scheduleAlarm(context: Context, type: String, targetHour: Int) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

            val intent = Intent(context, NotificationAlarmReceiver::class.java).apply {
                putExtra(NotificationAlarmReceiver.KEY_NOTIF_TYPE, type)
                putExtra(NotificationAlarmReceiver.KEY_TARGET_HOUR, targetHour)
            }

            val requestCode = alarmRequestCode(type, targetHour)

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, targetHour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (before(Calendar.getInstance())) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            }
            Log.d("NotificationScheduler", "Scheduled Alarm for $type at ${calendar.time}")
        } catch (e: Exception) {
            Log.e("NotificationScheduler", "Failed to schedule Alarm for $type", e)
        }
    }

    fun scheduleNextAlarm(context: Context, type: String, targetHour: Int) {
        scheduleAlarm(context, type, targetHour)
    }
}
