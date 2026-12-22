package com.oryno.piggy_ledger.service

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.clerk.api.session.GetTokenOptions
import com.clerk.api.session.fetchToken
import com.oryno.piggy_ledger.data.SyncRunStatus
import com.oryno.piggy_ledger.data.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val prefs: SharedPreferences by lazy {
        applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override suspend fun doWork(): Result {
        if (Clerk.userFlow.value == null) return Result.success()

        return try {
            val authHeader = getValidAuthHeader()
            if (authHeader == null) {
                Log.w(TAG, "No valid auth header after refresh, user likely signed out")
                return Result.failure()
            }

            val outcome = SyncManager(applicationContext).syncAllDetailed(authHeader)
            when {
                outcome.ok -> {
                    prefs.edit().putBoolean(KEY_NEEDS_FULL_RESYNC, false).apply()
                    Result.success()
                }
                outcome.status == SyncRunStatus.SIGNED_OUT -> Result.success()
                else -> handleSyncFailure(outcome)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "syncAll() threw, attempt $runAttemptCount", e)
            handleExceptionFailure(e)
        }
    }

    private suspend fun getValidAuthHeader(): String? {
        val session = Clerk.sessionFlow.value ?: return null

        var result = session.fetchToken(GetTokenOptions())
        if (result is ClerkResult.Success && !result.value.jwt.isNullOrEmpty()) {
            return "Bearer ${result.value.jwt}"
        }

        Log.i(TAG, "Token expired, attempting force refresh")
        try {
            result = session.fetchToken(GetTokenOptions(skipCache = true))
            if (result is ClerkResult.Success && !result.value.jwt.isNullOrEmpty()) {
                Log.i(TAG, "Token force-refreshed successfully")
                return "Bearer ${result.value.jwt}"
            }
            Log.w(TAG, "Force refresh returned no token: ${result::class.simpleName}")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Force refresh threw", e)
        }
        return null
    }

    internal fun handleSyncFailure(outcome: SyncExecutionResult): Result =
        resolveOutcomeFailure(prefs, outcome, runAttemptCount)

    internal fun handleExceptionFailure(e: Exception): Result =
        resolveExceptionFailure(prefs, e, runAttemptCount)

    private fun isTransientException(e: Exception): Boolean =
        Companion.isTransientException(e)

    companion object {
        private const val TAG = "SyncWorker"
        private const val PREFS_NAME = "sync_state"
        private const val KEY_NEEDS_FULL_RESYNC = "needs_full_resync"
        private const val MAX_RETRY_ATTEMPTS = 8
        const val UNIQUE_ONE_TIME = "piggy-sync"
        const val UNIQUE_PERIODIC = "SyncPeriodic"

        internal fun isParseException(t: Throwable): Boolean {
            return generateSequence(t) { it.cause }.any { cause ->
                cause is kotlinx.serialization.SerializationException ||
                    cause is io.ktor.serialization.ContentConvertException
            }
        }

        internal fun isTransientException(e: Exception): Boolean {
            val message = e.message?.lowercase() ?: ""
            return e is java.io.IOException
                || e is java.net.SocketTimeoutException
                || e is java.net.UnknownHostException
                || message.contains("500")
                || message.contains("502")
                || message.contains("503")
                || message.contains("504")
                || message.contains("404")
                || message.contains("timeout")
                || message.contains("connection")
        }

        internal fun resolveOutcomeFailure(
            prefs: SharedPreferences,
            outcome: SyncExecutionResult,
            attemptCount: Int
        ): Result {
            if (outcome.status == SyncRunStatus.PARSE_ERROR) {
                Log.e(TAG, "Parse error during sync (${outcome.errorMessage}); failing without resync or retry")
                return Result.failure()
            }

            if (attemptCount >= MAX_RETRY_ATTEMPTS) {
                Log.w(TAG, "sync failed $MAX_RETRY_ATTEMPTS times, capping retries and flagging full resync")
                prefs.edit().putBoolean(KEY_NEEDS_FULL_RESYNC, true).apply()
                return Result.failure()
            }

            return if (outcome.isTransientFailure) {
                Log.w(TAG, "Transient failure (${outcome.status}, attempt $attemptCount), retrying with backoff")
                Result.retry()
            } else {
                Log.w(TAG, "Non-transient failure (${outcome.status}, attempt $attemptCount), failing fast")
                if (outcome.status == SyncRunStatus.PERMANENT_ERROR) {
                    prefs.edit().putBoolean(KEY_NEEDS_FULL_RESYNC, true).apply()
                }
                Result.failure()
            }
        }

        internal fun resolveExceptionFailure(
            prefs: SharedPreferences,
            e: Exception,
            attemptCount: Int
        ): Result {
            if (isParseException(e)) {
                Log.e(TAG, "Parse exception during sync; failing without resync or retry", e)
                return Result.failure()
            }
            if (attemptCount >= MAX_RETRY_ATTEMPTS) {
                prefs.edit().putBoolean(KEY_NEEDS_FULL_RESYNC, true).apply()
                return Result.failure()
            }
            return if (isTransientException(e)) Result.retry() else {
                prefs.edit().putBoolean(KEY_NEEDS_FULL_RESYNC, true).apply()
                Result.failure()
            }
        }

        private val immediateScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var pendingCoalescedJob: Job? = null
        @Volatile
        private var pendingDelayPhase: Boolean = false
        @Volatile
        private var pendingResyncRequested: Boolean = false
        private val jobLock = Any()

        private fun syncConstraints() = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        /**
         * Primary entry point after any local write or lifecycle trigger:
         * 1. Enqueues expedited WorkManager (`piggy-sync`, APPEND_OR_REPLACE, CONNECTED)
         *    so even if the app is backgrounded or offline right now, Android guarantees delivery.
         * 2. If network is currently available AND user is authenticated, also triggers an
         *    in-process immediate sync (short 150ms coalesce for multi-row writes) so online
         *    devices sync in sub-second latency without waiting for WorkManager's scheduler.
         */
        fun scheduleOneTime(context: Context) {
            val appCtx = context.applicationContext ?: context
            try {
                val req = OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(syncConstraints())
                    .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(appCtx).enqueueUniqueWork(
                    UNIQUE_ONE_TIME,
                    ExistingWorkPolicy.APPEND_OR_REPLACE,
                    req
                )
            } catch (e: Exception) {
                Log.w(TAG, "SyncWork enqueue skipped/failed (e.g. unit test or stopped WM): ${e.message}")
            }
            triggerImmediateCoalesced(appCtx, delayMs = 150L)
        }

        /**
         * Zero-delay immediate sync used when ConnectivityManager detects internet came online
         * or when user taps "Sync Now". Runs SyncManager directly AND schedules expedited WorkManager
         * fallback in case the OS suspends the process mid-flight.
         */
        fun triggerInstantOnConnectivity(context: Context) {
            val appCtx = context.applicationContext ?: context
            try {
                val req = OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(syncConstraints())
                    .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(appCtx).enqueueUniqueWork(
                    UNIQUE_ONE_TIME,
                    ExistingWorkPolicy.APPEND_OR_REPLACE,
                    req
                )
            } catch (e: Exception) {
                Log.w(TAG, "Connectivity WorkManager enqueue failed: ${e.message}")
            }
            triggerImmediateCoalesced(appCtx, delayMs = 0L)
        }

        private fun triggerImmediateCoalesced(appContext: Context, delayMs: Long) {
            if (!isOnlineAndPossiblyAuthed(appContext)) {
                immediateScope.launch {
                    SyncManager.refreshPendingDiagnostics(appContext)
                }
                return
            }
            synchronized(jobLock) {
                val existing = pendingCoalescedJob
                if (existing != null && existing.isActive) {
                    if (pendingDelayPhase) {
                        existing.cancel()
                    } else {
                        pendingResyncRequested = true
                        return
                    }
                }
                pendingResyncRequested = false
                pendingDelayPhase = delayMs > 0L
                pendingCoalescedJob = immediateScope.launch {
                    try {
                        if (delayMs > 0L) delay(delayMs)
                        pendingDelayPhase = false
                        do {
                            pendingResyncRequested = false
                            // Refresh pending count immediately
                            SyncManager.refreshPendingDiagnostics(appContext)
                            // If Clerk session isn't initialized quite yet on cold boot/reconnect, wait briefly once
                            if (Clerk.userFlow.value == null && UserPreferences.getAuthenticatedSync(appContext)) {
                                delay(400L)
                            }
                            if (Clerk.userFlow.value != null) {
                                SyncManager(appContext).syncAll()
                            }
                        } while (synchronized(jobLock) {
                            val again = pendingResyncRequested
                            pendingResyncRequested = false
                            again
                        })
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        Log.w(TAG, "Immediate sync skipped/failed: ${t::class.simpleName}")
                    } finally {
                        pendingDelayPhase = false
                    }
                }
            }
        }

        private fun isOnlineAndPossiblyAuthed(context: Context): Boolean {
            val authed = try {
                Clerk.userFlow.value != null || UserPreferences.getAuthenticatedSync(context)
            } catch (_: Throwable) {
                false
            }
            if (!authed) return false

            return try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return false
                val network = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(network) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } catch (_: Throwable) {
                false
            }
        }

        fun schedulePeriodic(context: Context) {
            val appCtx = context.applicationContext ?: context
            try {
                val req = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
                    .setConstraints(syncConstraints())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                    .build()
                WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
                    UNIQUE_PERIODIC,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    req
                )
            } catch (e: Exception) {
                Log.e(TAG, "SyncPeriodic schedule failed", e)
            }
        }

        fun cancelAll(context: Context) {
            val appCtx = context.applicationContext ?: context
            synchronized(jobLock) {
                pendingResyncRequested = false
                pendingDelayPhase = false
                pendingCoalescedJob?.cancel()
                pendingCoalescedJob = null
            }
            try {
                WorkManager.getInstance(appCtx).cancelUniqueWork(UNIQUE_ONE_TIME)
                WorkManager.getInstance(appCtx).cancelUniqueWork(UNIQUE_PERIODIC)
            } catch (e: Exception) {
                Log.e(TAG, "SyncWork cancel failed", e)
            }
        }

        fun needsFullResync(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_NEEDS_FULL_RESYNC, false)
        }

        fun flagFullResync(context: Context) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_NEEDS_FULL_RESYNC, true).apply()
        }

        fun clearFullResyncFlag(context: Context) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_NEEDS_FULL_RESYNC, false).apply()
        }
    }
}
