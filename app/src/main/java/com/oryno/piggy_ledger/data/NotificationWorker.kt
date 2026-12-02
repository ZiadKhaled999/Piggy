package com.oryno.piggy_ledger.data

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class NotificationWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        Log.d("NotificationWorker", "Running scheduled notification check...")
        return try {
            val isPremium = NotificationRemoteManager.resolveIsPremium(context)
            val success = NotificationRemoteManager.fetchAndShowNotifications(context, isPremium)
            if (success) Result.success() else Result.retry()
        } catch (e: Exception) {
            Log.e("NotificationWorker", "Error in worker", e)
            Result.retry()
        }
    }
}
