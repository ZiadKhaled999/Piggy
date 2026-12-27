package com.oryno.piggy_ledger.service

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.clerk.api.session.GetTokenOptions
import com.clerk.api.session.fetchToken
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.data.AiChatMessage
import com.oryno.piggy_ledger.data.AiConversation
import com.oryno.piggy_ledger.data.ApiClient
import com.oryno.piggy_ledger.data.ApiSyncResult
import com.oryno.piggy_ledger.data.AssetEntity
import com.oryno.piggy_ledger.data.ChangeId
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.data.JournalEntryEntity
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanPayment
import com.oryno.piggy_ledger.data.OnboardingAnswer
import com.oryno.piggy_ledger.data.PendingTransaction
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.PostingEntity
import com.oryno.piggy_ledger.data.PullResponse
import com.oryno.piggy_ledger.data.PushRequest
import com.oryno.piggy_ledger.data.PushResponse
import com.oryno.piggy_ledger.data.StreakDateEntity
import com.oryno.piggy_ledger.data.StreakManager
import com.oryno.piggy_ledger.data.SubscriptionEntity
import com.oryno.piggy_ledger.data.SyncChange
import com.oryno.piggy_ledger.data.SyncCheckpointStore
import com.oryno.piggy_ledger.data.SyncDiagnosticsSnapshot
import com.oryno.piggy_ledger.data.SyncRejectionEntity
import com.oryno.piggy_ledger.data.SyncRejectionInfo
import com.oryno.piggy_ledger.data.SyncRunStatus
import com.oryno.piggy_ledger.data.SystemAccountsHelper
import com.oryno.piggy_ledger.data.Transaction
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.data.UserPreferencesEntity
import com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider
import com.oryno.piggy_ledger.widget.HeatmapWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import io.ktor.serialization.ContentConvertException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.security.MessageDigest
import java.util.UUID

interface SyncTransport {
    suspend fun push(authHeader: String, request: PushRequest): ApiSyncResult<PushResponse>
    suspend fun pull(authHeader: String, since: Long, limit: Int): ApiSyncResult<PullResponse>
}

object KtorSyncTransport : SyncTransport {
    override suspend fun push(authHeader: String, request: PushRequest): ApiSyncResult<PushResponse> =
        ApiClient.pushDetailed(authHeader, request)

    override suspend fun pull(authHeader: String, since: Long, limit: Int): ApiSyncResult<PullResponse> =
        ApiClient.pullDetailed(authHeader, since, limit)
}

interface SyncAuthProvider {
    fun currentUserId(): String?
    suspend fun fetchAuthHeader(forceRefresh: Boolean = false): String?
}

object ClerkSyncAuthProvider : SyncAuthProvider {
    override fun currentUserId(): String? = try {
        Clerk.userFlow.value?.id
    } catch (_: Throwable) {
        null
    }

    override suspend fun fetchAuthHeader(forceRefresh: Boolean): String? {
        return try {
            val session = Clerk.sessionFlow.value ?: return null
            val opts = if (forceRefresh) GetTokenOptions(skipCache = true) else GetTokenOptions()
            val result = session.fetchToken(opts)
            if (result is ClerkResult.Success && !result.value.jwt.isNullOrEmpty()) {
                "Bearer ${result.value.jwt}"
            } else {
                null
            }
        } catch (t: Throwable) {
            Log.w("SyncManager", "fetchAuthHeader(forceRefresh=$forceRefresh) failed", t)
            null
        }
    }
}

data class SyncExecutionResult(
    val ok: Boolean,
    val status: SyncRunStatus,
    val isTransientFailure: Boolean = false,
    val errorMessage: String? = null,
    val pushedAccepted: Int = 0,
    val conflictsApplied: Int = 0,
    val rejectedCount: Int = 0,
    val quarantinedOrphans: Int = 0,
    val pulledApplied: Int = 0
)

class SyncManager(
    private val context: Context,
    private val database: PiggyLedgerDatabase = PiggyLedgerDatabase.getInstance(context),
    private val transport: SyncTransport = KtorSyncTransport,
    private val authProvider: SyncAuthProvider = ClerkSyncAuthProvider,
    private val checkpointStore: SyncCheckpointStore = SyncCheckpointStore(context),
    private val applyUserPreferencesToStore: suspend (UserPreferencesEntity) -> Unit = { entity ->
        UserPreferences(context).applyFromEntity(entity)
    },
    private val rebuildStreaksInPrefs: (Set<String>) -> Unit = { activeDates ->
        StreakManager.rebuildFromRoom(context, activeDates)
    },
    private val refreshWidgets: () -> Unit = {
        try {
            HeatmapWidgetProvider.triggerUpdate(context)
            FinancialRingsWidgetProvider.triggerUpdate(context)
        } catch (_: Exception) {
        }
    },
    private val manageResyncPrefs: Boolean = true
) {

    companion object {
        private const val TAG = "PiggySync"
        private val syncMutex = Mutex()
        internal const val BATCH_SIZE = 500

        suspend fun <T> withSyncLock(block: suspend () -> T): T = syncMutex.withLock { block() }
        internal const val MAX_BATCH_BYTES = 4_500_000 // ~4.5 MB safety margin under 5 MB limit
        private const val MAX_PUSH_ROUNDS = 50
        private const val MAX_PULL_ROUNDS = 200

        private val SYSTEM_TEMPLATE_IDS = setOf(
            SystemAccountsHelper.SYS_UNCAT_EXPENSE_ID,
            SystemAccountsHelper.SYS_UNCAT_INCOME_ID,
            SystemAccountsHelper.SYS_OPENING_BALANCE_ID
        )

        val PARENT_BEFORE_CHILD_TABLES = listOf(
            "onboarding_answers",
            "user_preferences",
            "streak_dates",
            "goals",
            "accounts",
            "loans",
            "assets",
            "subscriptions",
            "journal_entries",
            "transactions",
            "loan_payments",
            "account_transactions",
            "pending_transactions",
            "postings",
            "ai_conversations",
            "ai_chat_messages"
        )

        private val _diagnosticsFlow = MutableStateFlow(SyncDiagnosticsSnapshot())
        val diagnosticsFlow: StateFlow<SyncDiagnosticsSnapshot> = _diagnosticsFlow.asStateFlow()

        fun initializeDiagnostics(context: Context) {
            val loaded = SyncCheckpointStore(context).loadDiagnostics()
            _diagnosticsFlow.value = loaded.copy(
                needsFullResync = SyncWorker.needsFullResync(context)
            )
        }

        suspend fun refreshPendingDiagnostics(context: Context) {
            withContext(Dispatchers.IO) {
                try {
                    val dao = PiggyLedgerDatabase.getInstance(context).piggyLedgerDao()
                    val store = SyncCheckpointStore(context)
                    val userId = ClerkSyncAuthProvider.currentUserId()
                    val current = if (_diagnosticsFlow.value.lastRunId.isBlank() && _diagnosticsFlow.value.lastRunAtMillis == 0L) {
                        store.loadDiagnostics()
                    } else {
                        _diagnosticsFlow.value
                    }
                    val counts = dao.getUnsyncedCountByTable()
                    val rejections = dao.getAllSyncRejectionsSync()
                    val updated = current.copy(
                        deviceId = store.getDeviceId(),
                        checkpoint = if (!userId.isNullOrBlank()) store.get(userId) else 0L,
                        userIdHash = userId?.let { hashUserId(it) } ?: current.userIdHash,
                        quarantinedRejectedCount = rejections.size,
                        syncRejections = rejections.map {
                            SyncRejectionInfo(it.tableName, it.rowId, it.reason, it.rejectedAt)
                        },
                        pendingUnsyncedCount = counts.values.sum(),
                        perTablePending = counts,
                        needsFullResync = SyncWorker.needsFullResync(context)
                    )
                    _diagnosticsFlow.value = updated
                    store.saveDiagnostics(updated)
                } catch (e: Exception) {
                    Log.w(TAG, "refreshPendingDiagnostics failed", e)
                }
            }
        }

        fun updateDiagnosticsOnLogout(context: Context) {
            val store = SyncCheckpointStore(context)
            val reset = SyncDiagnosticsSnapshot(
                status = SyncRunStatus.SIGNED_OUT,
                deviceId = store.getDeviceId()
            )
            _diagnosticsFlow.value = reset
            store.saveDiagnostics(reset)
        }

        internal fun hashUserId(userId: String): String {
            return try {
                val digest = MessageDigest.getInstance("SHA-256").digest(userId.toByteArray())
                digest.take(6).joinToString("") { "%02x".format(it) }
            } catch (_: Exception) {
                userId.take(6)
            }
        }
    }

    private val dao = database.piggyLedgerDao()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    suspend fun syncAll(): Boolean = syncAllDetailed(null, forceFullResync = false).ok

    suspend fun syncAll(prefetchedAuthHeader: String?): Boolean =
        syncAllDetailed(prefetchedAuthHeader, forceFullResync = false).ok

    suspend fun forceFullResync(prefetchedAuthHeader: String? = null): SyncExecutionResult =
        syncAllDetailed(prefetchedAuthHeader, forceFullResync = true)

    suspend fun syncAllDetailed(
        prefetchedAuthHeader: String? = null,
        forceFullResync: Boolean = false
    ): SyncExecutionResult = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val startMs = System.currentTimeMillis()
            val runId = UUID.randomUUID().toString().take(8)
            val deviceId = checkpointStore.getDeviceId()
            val userId = authProvider.currentUserId()

            if (userId.isNullOrBlank()) {
                val res = SyncExecutionResult(
                    ok = false,
                    status = SyncRunStatus.SIGNED_OUT,
                    isTransientFailure = false,
                    errorMessage = "Not signed in"
                )
                publishDiagnostics(
                    runId = runId,
                    userId = null,
                    deviceId = deviceId,
                    startMs = startMs,
                    result = res,
                    isSyncing = false
                )
                return@withContext res
            }

            val resolvedAuth = prefetchedAuthHeader?.takeIf { it.isNotBlank() }
                ?: authProvider.fetchAuthHeader(forceRefresh = false)?.takeIf { it.isNotBlank() }
                ?: authProvider.fetchAuthHeader(forceRefresh = true)?.takeIf { it.isNotBlank() }
            if (resolvedAuth == null) {
                val res = SyncExecutionResult(
                    ok = false,
                    status = SyncRunStatus.AUTH_ERROR,
                    isTransientFailure = false,
                    errorMessage = "Missing valid authentication token"
                )
                publishDiagnostics(
                    runId = runId,
                    userId = userId,
                    deviceId = deviceId,
                    startMs = startMs,
                    result = res,
                    isSyncing = false
                )
                return@withContext res
            }
            var currentAuth: String = resolvedAuth

            publishSyncingState(runId, userId, deviceId)

            var pushedAccepted = 0
            var conflictsApplied = 0
            var rejectedCount = 0
            var quarantinedOrphans = 0
            var pulledApplied = 0

            try {
                // Ensure any rows written offline/pre-login belong to the active user
                dao.assignUserIdToAllUnownedRows(userId)

                // FR-7: Quarantine orphaned child rows before pushing
                quarantinedOrphans = quarantineOrphans()

                val wantsFullResync = forceFullResync ||
                    (manageResyncPrefs && SyncWorker.needsFullResync(context))

                // FR-10: Always push pending local changes BEFORE clearing local synced rows
                val pushOutcome = pushAllPending(
                    initialAuth = currentAuth,
                    deviceId = deviceId
                )
                currentAuth = pushOutcome.latestAuth
                pushedAccepted += pushOutcome.acceptedCount
                conflictsApplied += pushOutcome.conflictsCount
                rejectedCount += pushOutcome.rejectedCount

                if (!pushOutcome.ok) {
                    val res = SyncExecutionResult(
                        ok = false,
                        status = pushOutcome.status,
                        isTransientFailure = pushOutcome.isTransient,
                        errorMessage = pushOutcome.errorMessage,
                        pushedAccepted = pushedAccepted,
                        conflictsApplied = conflictsApplied,
                        rejectedCount = rejectedCount,
                        quarantinedOrphans = quarantinedOrphans,
                        pulledApplied = 0
                    )
                    publishDiagnostics(runId, userId, deviceId, startMs, res, isSyncing = false)
                    return@withContext res
                }

                var shouldPerformReset = wantsFullResync
                var didFullResync = false
                if (shouldPerformReset) {
                    prepareFullResync(userId)
                    didFullResync = true
                    shouldPerformReset = false
                }

                // FR-2 & FR-10: Pull loop
                var pullRounds = 0
                var pullComplete = false
                while (pullRounds < MAX_PULL_ROUNDS) {
                    pullRounds++
                    val sinceCheckpoint = checkpointStore.get(userId)
                    val isFirstSync = sinceCheckpoint == 0L

                    val pullRes = executePullWithAuthRetry(currentAuth, sinceCheckpoint, BATCH_SIZE)
                    currentAuth = pullRes.second
                    when (val result = pullRes.first) {
                        is ApiSyncResult.Success -> {
                            val pull = result.data
                            if (pull.resetRequired && !didFullResync) {
                                Log.w(TAG, "[$runId] Server requested resetRequired=true; executing FR-10 full resync")
                                didFullResync = true
                                // Safety: push any newly created unsynced rows first, abort if push fails
                                val preResetPush = pushAllPending(currentAuth, deviceId)
                                currentAuth = preResetPush.latestAuth
                                pushedAccepted += preResetPush.acceptedCount
                                conflictsApplied += preResetPush.conflictsCount
                                rejectedCount += preResetPush.rejectedCount
                                if (!preResetPush.ok) {
                                    val res = SyncExecutionResult(
                                        ok = false,
                                        status = preResetPush.status,
                                        isTransientFailure = preResetPush.isTransient,
                                        errorMessage = preResetPush.errorMessage,
                                        pushedAccepted = pushedAccepted,
                                        conflictsApplied = conflictsApplied,
                                        rejectedCount = rejectedCount,
                                        quarantinedOrphans = quarantinedOrphans,
                                        pulledApplied = pulledApplied
                                    )
                                    publishDiagnostics(runId, userId, deviceId, startMs, res, isSyncing = false)
                                    return@withContext res
                                }
                                prepareFullResync(userId)
                                continue
                            }

                            var prefsToApply: UserPreferencesEntity? = null
                            var rebuiltStreakDates: Set<String>? = null

                            database.withTransaction {
                                val applySummary = applyRemote(pull.changes, isFirstSync)
                                prefsToApply = applySummary.userPrefsApplied
                                rebuiltStreakDates = applySummary.streakDatesActive
                            }
                            // FR-2: Save checkpoint ONLY after batch commits in Room transaction
                            checkpointStore.put(userId, pull.checkpoint)

                            prefsToApply?.let {
                                try {
                                    applyUserPreferencesToStore(it)
                                } catch (e: Exception) {
                                    Log.w(TAG, "[$runId] applyUserPreferencesToStore failed", e)
                                }
                            }
                            rebuiltStreakDates?.let {
                                try {
                                    rebuildStreaksInPrefs(it)
                                } catch (e: Exception) {
                                    Log.w(TAG, "[$runId] rebuildStreaksInPrefs failed", e)
                                }
                            }

                            pulledApplied += pull.changes.size
                            if (!pull.hasMore) {
                                pullComplete = true
                                break
                            }
                        }
                        is ApiSyncResult.HttpError -> {
                            val status = when {
                                result.code == 401 || result.code == 403 -> SyncRunStatus.AUTH_ERROR
                                result.isTransient -> SyncRunStatus.TRANSIENT_ERROR
                                else -> SyncRunStatus.PERMANENT_ERROR
                            }
                            val res = SyncExecutionResult(
                                ok = false,
                                status = status,
                                isTransientFailure = result.isTransient,
                                errorMessage = result.message,
                                pushedAccepted = pushedAccepted,
                                conflictsApplied = conflictsApplied,
                                rejectedCount = rejectedCount,
                                quarantinedOrphans = quarantinedOrphans,
                                pulledApplied = pulledApplied
                            )
                            publishDiagnostics(runId, userId, deviceId, startMs, res, isSyncing = false)
                            return@withContext res
                        }
                        is ApiSyncResult.ParseError -> {
                            val res = SyncExecutionResult(
                                ok = false,
                                status = SyncRunStatus.PARSE_ERROR,
                                isTransientFailure = false,
                                errorMessage = result.message,
                                pushedAccepted = pushedAccepted,
                                conflictsApplied = conflictsApplied,
                                rejectedCount = rejectedCount,
                                quarantinedOrphans = quarantinedOrphans,
                                pulledApplied = pulledApplied
                            )
                            publishDiagnostics(runId, userId, deviceId, startMs, res, isSyncing = false)
                            return@withContext res
                        }
                        is ApiSyncResult.NetworkError -> {
                            val res = SyncExecutionResult(
                                ok = false,
                                status = SyncRunStatus.TRANSIENT_ERROR,
                                isTransientFailure = true,
                                errorMessage = result.message,
                                pushedAccepted = pushedAccepted,
                                conflictsApplied = conflictsApplied,
                                rejectedCount = rejectedCount,
                                quarantinedOrphans = quarantinedOrphans,
                                pulledApplied = pulledApplied
                            )
                            publishDiagnostics(runId, userId, deviceId, startMs, res, isSyncing = false)
                            return@withContext res
                        }
                    }
                }

                if (!pullComplete) {
                    Log.w(TAG, "[$runId] Pull reached MAX_PULL_ROUNDS=$MAX_PULL_ROUNDS with remaining changes")
                    val res = SyncExecutionResult(
                        ok = false,
                        status = SyncRunStatus.TRANSIENT_ERROR,
                        isTransientFailure = true,
                        errorMessage = "Sync pull limit reached with remaining changes",
                        pushedAccepted = pushedAccepted,
                        conflictsApplied = conflictsApplied,
                        rejectedCount = rejectedCount,
                        quarantinedOrphans = quarantinedOrphans,
                        pulledApplied = pulledApplied
                    )
                    publishDiagnostics(runId, userId, deviceId, startMs, res, isSyncing = false)
                    return@withContext res
                }

                if (manageResyncPrefs) {
                    SyncWorker.clearFullResyncFlag(context)
                }
                if (pushedAccepted > 0 || conflictsApplied > 0 || pulledApplied > 0) {
                    refreshWidgets()
                }
                if (transport === KtorSyncTransport) {
                    try {
                        FcmTokenManager.syncTokenWithBackendIfSignedIn(context)
                    } catch (_: Throwable) {
                    }
                }

                val res = SyncExecutionResult(
                    ok = true,
                    status = SyncRunStatus.SUCCESS,
                    isTransientFailure = false,
                    errorMessage = null,
                    pushedAccepted = pushedAccepted,
                    conflictsApplied = conflictsApplied,
                    rejectedCount = rejectedCount,
                    quarantinedOrphans = quarantinedOrphans,
                    pulledApplied = pulledApplied
                )
                publishDiagnostics(runId, userId, deviceId, startMs, res, isSyncing = false)
                Log.i(
                    TAG,
                    "[$runId] Sync complete user=${hashUserId(userId)} pushed=$pushedAccepted " +
                        "conflicts=$conflictsApplied rejected=$rejectedCount quarantined=$quarantinedOrphans " +
                        "pulled=$pulledApplied ck=${checkpointStore.get(userId)} dur=${System.currentTimeMillis() - startMs}ms"
                )
                res
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "[$runId] Sync threw exception: ${e.message}", e)
                val parseErr = generateSequence(e as Throwable?) { it.cause }.any {
                    it is SerializationException || it is ContentConvertException
                }
                val transient = !parseErr && (
                    e is java.io.IOException ||
                        e is java.net.SocketTimeoutException ||
                        e is java.net.UnknownHostException
                    )
                val status = when {
                    parseErr -> SyncRunStatus.PARSE_ERROR
                    transient -> SyncRunStatus.TRANSIENT_ERROR
                    else -> SyncRunStatus.PERMANENT_ERROR
                }
                val res = SyncExecutionResult(
                    ok = false,
                    status = status,
                    isTransientFailure = transient,
                    errorMessage = com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.toMessage(
                        context = context,
                        throwable = e,
                        rawMessage = e.message
                    ),
                    pushedAccepted = pushedAccepted,
                    conflictsApplied = conflictsApplied,
                    rejectedCount = rejectedCount,
                    quarantinedOrphans = quarantinedOrphans,
                    pulledApplied = pulledApplied
                )
                publishDiagnostics(runId, userId, deviceId, startMs, res, isSyncing = false)
                res
            }
        }
    }

    private data class PushLoopOutcome(
        val ok: Boolean,
        val latestAuth: String,
        val status: SyncRunStatus = SyncRunStatus.SUCCESS,
        val isTransient: Boolean = false,
        val errorMessage: String? = null,
        val acceptedCount: Int = 0,
        val conflictsCount: Int = 0,
        val rejectedCount: Int = 0
    )

    private suspend fun pushAllPending(
        initialAuth: String,
        deviceId: String
    ): PushLoopOutcome {
        var currentAuth = initialAuth
        var acceptedTotal = 0
        var conflictsTotal = 0
        var rejectedTotal = 0
        var maxItemsPerBatch = BATCH_SIZE
        var round = 0

        while (round < MAX_PUSH_ROUNDS) {
            round++
            val chunk = collectUnsyncedChunk(maxItemsPerBatch, MAX_BATCH_BYTES)
            val batch = chunk.changes
            if (batch.isEmpty()) {
                return PushLoopOutcome(
                    ok = true,
                    latestAuth = currentAuth,
                    acceptedCount = acceptedTotal,
                    conflictsCount = conflictsTotal,
                    rejectedCount = rejectedTotal
                )
            }

            val sourceFcmToken = FcmTokenManager.getCachedTokenSync(context)
            val req = PushRequest(
                deviceId = deviceId,
                changes = batch,
                source_fcm_token = sourceFcmToken
            )
            val (result, updatedAuth) = executePushWithAuthRetry(currentAuth, req)
            currentAuth = updatedAuth

            when (result) {
                is ApiSyncResult.Success -> {
                    val resp = result.data
                    val acceptedList = resp.accepted + resp.skipped
                    val rejectedList = resp.rejected.map { ChangeId(it.table, it.id) }

                    var conflictPrefs: UserPreferencesEntity? = null
                    var conflictStreaks: Set<String>? = null

                    database.withTransaction {
                        if (acceptedList.isNotEmpty()) {
                            markAccepted(acceptedList, chunk.rawUpdatedAtByKey)
                        }
                        if (resp.rejected.isNotEmpty()) {
                            if (com.oryno.piggy_ledger.BuildConfig.DEBUG) {
                                Log.w(TAG, "Push rejected ${resp.rejected.size} rows: ${resp.rejected.take(5)}")
                            } else {
                                Log.w(TAG, "Push rejected ${resp.rejected.size} rows (tables=${resp.rejected.map { it.table }.distinct().take(5)})")
                            }
                            val now = System.currentTimeMillis()
                            val rejections = resp.rejected.map { rej ->
                                val rawUpdatedAt = chunk.rawUpdatedAtByKey[rej.table to rej.id] ?: 0L
                                SyncRejectionEntity(
                                    tableName = rej.table,
                                    rowId = rej.id,
                                    rejectedUpdatedAt = rawUpdatedAt,
                                    reason = rej.reason,
                                    rejectedAt = now
                                )
                            }
                            dao.upsertSyncRejections(rejections)
                        }
                        if (resp.conflicts.isNotEmpty()) {
                            val summary = applyConflicts(resp.conflicts)
                            conflictPrefs = summary.userPrefsApplied
                            conflictStreaks = summary.streakDatesActive
                            resp.conflicts.forEach { dao.deleteSyncRejection(it.table, it.id) }
                        }
                    }

                    conflictPrefs?.let {
                        try {
                            applyUserPreferencesToStore(it)
                        } catch (_: Exception) {
                        }
                    }
                    conflictStreaks?.let {
                        try {
                            rebuildStreaksInPrefs(it)
                        } catch (_: Exception) {
                        }
                    }

                    acceptedTotal += acceptedList.size
                    conflictsTotal += resp.conflicts.size
                    rejectedTotal += rejectedList.size

                    val progress = acceptedList.size + rejectedList.size + resp.conflicts.size
                    if (progress == 0) {
                        Log.w(TAG, "Push made 0 progress for ${batch.size} items; stopping push loop")
                        return PushLoopOutcome(
                            ok = false,
                            latestAuth = currentAuth,
                            status = SyncRunStatus.PERMANENT_ERROR,
                            isTransient = false,
                            errorMessage = "Server returned empty progress for ${batch.size} changes",
                            acceptedCount = acceptedTotal,
                            conflictsCount = conflictsTotal,
                            rejectedCount = rejectedTotal
                        )
                    }
                }
                is ApiSyncResult.HttpError -> {
                    if (result.code == 413 && batch.size > 1) {
                        maxItemsPerBatch = (batch.size / 2).coerceAtLeast(1)
                        Log.w(TAG, "HTTP 413 payload too large, halving batch limit to $maxItemsPerBatch")
                        continue
                    }
                    val status = when {
                        result.code == 401 || result.code == 403 -> SyncRunStatus.AUTH_ERROR
                        result.isTransient -> SyncRunStatus.TRANSIENT_ERROR
                        else -> SyncRunStatus.PERMANENT_ERROR
                    }
                    return PushLoopOutcome(
                        ok = false,
                        latestAuth = currentAuth,
                        status = status,
                        isTransient = result.isTransient,
                        errorMessage = result.message,
                        acceptedCount = acceptedTotal,
                        conflictsCount = conflictsTotal,
                        rejectedCount = rejectedTotal
                    )
                }
                is ApiSyncResult.ParseError -> {
                    return PushLoopOutcome(
                        ok = false,
                        latestAuth = currentAuth,
                        status = SyncRunStatus.PARSE_ERROR,
                        isTransient = false,
                        errorMessage = result.message,
                        acceptedCount = acceptedTotal,
                        conflictsCount = conflictsTotal,
                        rejectedCount = rejectedTotal
                    )
                }
                is ApiSyncResult.NetworkError -> {
                    return PushLoopOutcome(
                        ok = false,
                        latestAuth = currentAuth,
                        status = SyncRunStatus.TRANSIENT_ERROR,
                        isTransient = true,
                        errorMessage = result.message,
                        acceptedCount = acceptedTotal,
                        conflictsCount = conflictsTotal,
                        rejectedCount = rejectedTotal
                    )
                }
            }
        }

        return PushLoopOutcome(
            ok = false,
            latestAuth = currentAuth,
            status = SyncRunStatus.TRANSIENT_ERROR,
            isTransient = true,
            errorMessage = "Exceeded max push rounds ($MAX_PUSH_ROUNDS)",
            acceptedCount = acceptedTotal,
            conflictsCount = conflictsTotal,
            rejectedCount = rejectedTotal
        )
    }

    private suspend fun executePushWithAuthRetry(
        authHeader: String,
        request: PushRequest
    ): Pair<ApiSyncResult<PushResponse>, String> {
        val first = transport.push(authHeader, request)
        if (first is ApiSyncResult.HttpError && first.code == 401) {
            val refreshed = authProvider.fetchAuthHeader(forceRefresh = true)
            if (!refreshed.isNullOrBlank()) {
                return transport.push(refreshed, request) to refreshed
            }
        }
        return first to authHeader
    }

    private suspend fun executePullWithAuthRetry(
        authHeader: String,
        since: Long,
        limit: Int
    ): Pair<ApiSyncResult<PullResponse>, String> {
        val first = transport.pull(authHeader, since, limit)
        if (first is ApiSyncResult.HttpError && first.code == 401) {
            val refreshed = authProvider.fetchAuthHeader(forceRefresh = true)
            if (!refreshed.isNullOrBlank()) {
                return transport.pull(refreshed, since, limit) to refreshed
            }
        }
        return first to authHeader
    }

    private suspend fun prepareFullResync(userId: String) {
        checkpointStore.put(userId, 0L)
        database.withTransaction {
            dao.deleteSyncedRowsForFullResync()
        }
        val remainingStreaks = dao.getAllStreakDatesSync()
            .filter { !it.is_deleted }
            .map { it.dateStr }
            .toSet()
        try {
            rebuildStreaksInPrefs(remainingStreaks)
        } catch (_: Exception) {
        }
    }

    /**
     * FR-7: Quarantine child rows whose parent is missing locally (or tombstoned for non-deleted children)
     * so broken local references never cause endless server FK rejections.
     */
    internal suspend fun quarantineOrphans(): Int {
        var count = 0
        database.withTransaction {
            val goalsById = dao.getAllGoalsSync().associateBy { it.id }
            val loansById = dao.getAllLoansSync().associateBy { it.id }
            val accountsById = dao.getAllAccountsSync().associateBy { it.id }
            val convsById = dao.getAllAiConversationsSync().associateBy { it.id }
            val journalsById = dao.getAllJournalEntriesSync().associateBy { it.id }

            val orphanTxIds = dao.getUnsyncedTransactions()
                .filter { tx ->
                    val parent = goalsById[tx.goalId]
                    parent == null || (!tx.is_deleted && parent.is_deleted)
                }
                .map { it.id }
                .toSet()
            if (orphanTxIds.isNotEmpty()) {
                Log.w(TAG, "Quarantining ${orphanTxIds.size} orphan transactions")
                dao.markTransactionsSynced(orphanTxIds)
                count += orphanTxIds.size
            }

            val orphanLoanPaymentIds = dao.getUnsyncedLoanPayments()
                .filter { lp ->
                    val parent = loansById[lp.loanId]
                    parent == null || (!lp.is_deleted && parent.is_deleted)
                }
                .map { it.id }
                .toSet()
            if (orphanLoanPaymentIds.isNotEmpty()) {
                Log.w(TAG, "Quarantining ${orphanLoanPaymentIds.size} orphan loan_payments")
                dao.markLoanPaymentsSynced(orphanLoanPaymentIds)
                count += orphanLoanPaymentIds.size
            }

            val orphanAcctTxIds = dao.getUnsyncedAccountTransactions()
                .filter { at ->
                    val parent = accountsById[at.account_id]
                    parent == null || (!at.is_deleted && parent.is_deleted)
                }
                .map { it.id }
                .toSet()
            if (orphanAcctTxIds.isNotEmpty()) {
                Log.w(TAG, "Quarantining ${orphanAcctTxIds.size} orphan account_transactions")
                dao.markAccountTransactionsSynced(orphanAcctTxIds)
                count += orphanAcctTxIds.size
            }

            val orphanPostingIds = dao.getUnsyncedPostings()
                .filter { p ->
                    val parent = journalsById[p.journalEntryId]
                    parent == null || (!p.is_deleted && parent.is_deleted)
                }
                .map { it.id }
                .toSet()
            if (orphanPostingIds.isNotEmpty()) {
                Log.w(TAG, "Quarantining ${orphanPostingIds.size} orphan postings")
                dao.markPostingsSynced(orphanPostingIds)
                count += orphanPostingIds.size
            }

            val orphanMessageIds = dao.getUnsyncedAiChatMessages()
                .filter { msg ->
                    val parent = convsById[msg.conversationId]
                    parent == null || (!msg.is_deleted && parent.is_deleted)
                }
                .map { it.id }
                .toSet()
            if (orphanMessageIds.isNotEmpty()) {
                Log.w(TAG, "Quarantining ${orphanMessageIds.size} orphan ai_chat_messages")
                dao.markAiChatMessagesSynced(orphanMessageIds)
                count += orphanMessageIds.size
            }
        }
        return count
    }

    private data class CollectedChunk(
        val changes: List<SyncChange>,
        val rawUpdatedAtByKey: Map<Pair<String, String>, Long>
    )

    /**
     * FR-1 & FR-8: Collect unsynced rows strictly in parent-before-child order,
     * capped by both [maxItems] (default 500) and [maxBytes] (under 5 MB).
     * Skips rows quarantined in [SyncRejectionEntity] only while their updatedAt matches [rejectedUpdatedAt].
     */
    private suspend fun collectUnsyncedChunk(maxItems: Int, maxBytes: Int): CollectedChunk {
        val out = ArrayList<SyncChange>(maxItems.coerceAtMost(BATCH_SIZE))
        val rawUpdatedAtByKey = LinkedHashMap<Pair<String, String>, Long>()
        val rejectionsByKey = dao.getAllSyncRejectionsSync().associateBy { it.tableName to it.rowId }
        var runningBytes = 128 // envelope overhead

        suspend fun <T> appendTable(
            table: String,
            items: List<T>,
            ser: KSerializer<T>,
            idOf: (T) -> String,
            updatedAtOf: (T) -> Long,
            deletedOf: (T) -> Boolean,
            normalizeUpdatedAt: suspend (String, Long) -> Int
        ): Boolean {
            for (item in items) {
                if (out.size >= maxItems) return false
                val itemId = idOf(item)
                val rawUpdatedAt = updatedAtOf(item)
                val rejection = rejectionsByKey[table to itemId]
                if (rejection != null && rejection.rejectedUpdatedAt == rawUpdatedAt) {
                    continue
                }
                val ts = if (rawUpdatedAt > 0L) {
                    rawUpdatedAt
                } else {
                    val now = System.currentTimeMillis()
                    normalizeUpdatedAt(itemId, now)
                    now
                }
                val rawObj = json.encodeToJsonElement(ser, item) as JsonObject
                val obj = if (rawUpdatedAt <= 0L) {
                    kotlinx.serialization.json.JsonObject(
                        rawObj.toMutableMap().apply { put("updatedAt", kotlinx.serialization.json.JsonPrimitive(ts)) }
                    )
                } else rawObj
                val deleted = deletedOf(item)
                val change = SyncChange(
                    table = table,
                    id = itemId,
                    op = if (deleted) "delete" else "upsert",
                    updatedAt = ts,
                    deleted = deleted,
                    data = obj
                )
                val approxBytes = json.encodeToString(SyncChange.serializer(), change).toByteArray().size + 2
                if (out.isNotEmpty() && runningBytes + approxBytes > maxBytes) {
                    return false
                }
                out += change
                rawUpdatedAtByKey[table to itemId] = ts
                runningBytes += approxBytes
            }
            return true
        }

        // Strict FR-8 Parent-Before-Child Order across all 16 synced tables
        if (!appendTable("onboarding_answers", dao.getUnsyncedOnboardingAnswers(), OnboardingAnswer.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeOnboardingAnswerUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("user_preferences", dao.getUnsyncedUserPreferences().filter { it.userId != "local_user" }, UserPreferencesEntity.serializer(), { it.userId }, { it.updatedAt }, { it.is_deleted }, dao::normalizeUserPreferencesUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("streak_dates", dao.getUnsyncedStreakDates(), StreakDateEntity.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeStreakDateUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("goals", dao.getUnsyncedGoals(), Goal.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeGoalUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("accounts", dao.getUnsyncedAccounts().filterNot { it.isSystemAccount && it.id in SYSTEM_TEMPLATE_IDS }, Account.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeAccountUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("loans", dao.getUnsyncedLoans(), Loan.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeLoanUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("assets", dao.getUnsyncedAssets(), AssetEntity.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeAssetUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("subscriptions", dao.getUnsyncedSubscriptions(), SubscriptionEntity.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeSubscriptionUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("journal_entries", dao.getUnsyncedJournalEntries(), JournalEntryEntity.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeJournalEntryUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("transactions", dao.getUnsyncedTransactions(), Transaction.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeTransactionUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("loan_payments", dao.getUnsyncedLoanPayments(), LoanPayment.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeLoanPaymentUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("account_transactions", dao.getUnsyncedAccountTransactions(), AccountTransaction.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeAccountTransactionUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("pending_transactions", dao.getUnsyncedPendingTransactions(), PendingTransaction.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizePendingTransactionUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("postings", dao.getUnsyncedPostings(), PostingEntity.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizePostingUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        if (!appendTable("ai_conversations", dao.getUnsyncedAiConversations(), AiConversation.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeAiConversationUpdatedAt)) return CollectedChunk(out, rawUpdatedAtByKey)
        appendTable("ai_chat_messages", dao.getUnsyncedAiChatMessages(), AiChatMessage.serializer(), { it.id }, { it.updatedAt }, { it.is_deleted }, dao::normalizeAiChatMessageUpdatedAt)

        return CollectedChunk(out, rawUpdatedAtByKey)
    }

    private suspend fun markAccepted(
        accepted: List<ChangeId>,
        rawUpdatedAtByKey: Map<Pair<String, String>, Long>
    ) {
        accepted.forEach { changeId ->
            val table = changeId.table
            val id = changeId.id
            val pushedAt = rawUpdatedAtByKey[table to id] ?: return@forEach
            val updated = when (table) {
                "onboarding_answers" -> dao.markOnboardingAnswerSyncedIfUnchanged(id, pushedAt)
                "user_preferences" -> {
                    val count = dao.markUserPreferencesSyncedIfUnchanged(id, pushedAt)
                    if (count == 1) {
                        dao.deleteUserPreferencesByUserId("local_user")
                    }
                    count
                }
                "streak_dates" -> dao.markStreakDateSyncedIfUnchanged(id, pushedAt)
                "goals" -> dao.markGoalSyncedIfUnchanged(id, pushedAt)
                "accounts" -> dao.markAccountSyncedIfUnchanged(id, pushedAt)
                "loans" -> dao.markLoanSyncedIfUnchanged(id, pushedAt)
                "assets" -> dao.markAssetSyncedIfUnchanged(id, pushedAt)
                "subscriptions" -> dao.markSubscriptionSyncedIfUnchanged(id, pushedAt)
                "journal_entries" -> dao.markJournalEntrySyncedIfUnchanged(id, pushedAt)
                "postings" -> dao.markPostingSyncedIfUnchanged(id, pushedAt)
                "transactions" -> dao.markTransactionSyncedIfUnchanged(id, pushedAt)
                "loan_payments" -> dao.markLoanPaymentSyncedIfUnchanged(id, pushedAt)
                "account_transactions" -> dao.markAccountTransactionSyncedIfUnchanged(id, pushedAt)
                "pending_transactions" -> dao.markPendingTransactionSyncedIfUnchanged(id, pushedAt)
                "ai_conversations" -> dao.markAiConversationSyncedIfUnchanged(id, pushedAt)
                "ai_chat_messages" -> dao.markAiChatMessageSyncedIfUnchanged(id, pushedAt)
                else -> 0
            }
            if (updated > 0) {
                dao.deleteSyncRejectionIfVersion(table, id, pushedAt)
            }
        }
    }

    private data class ApplySummary(
        val userPrefsApplied: UserPreferencesEntity? = null,
        val streakDatesActive: Set<String>? = null
    )

    /**
     * FR-4: Server won LWW conflict resolution. Always apply the server row with isSynced = true
     * so the client converges cleanly and never enters an infinite conflict loop.
     */
    private suspend fun applyConflicts(conflicts: List<SyncChange>): ApplySummary {
        var appliedPrefs: UserPreferencesEntity? = null
        var rebuiltStreaks: Set<String>? = null

        val grouped = conflicts.groupBy { it.table }
        val orderedKeys = PARENT_BEFORE_CHILD_TABLES.filter { grouped.containsKey(it) } +
            grouped.keys.filter { it !in PARENT_BEFORE_CHILD_TABLES }

        orderedKeys.forEach { table ->
            val list = grouped[table] ?: return@forEach
            when (table) {
                "onboarding_answers" -> dao.insertOnboardingAnswers(
                    list.map { json.decodeFromJsonElement(OnboardingAnswer.serializer(), it.data).copy(isSynced = true) }
                )
                "user_preferences" -> list.forEach {
                    val e = json.decodeFromJsonElement(UserPreferencesEntity.serializer(), it.data).copy(isSynced = true)
                    dao.insertUserPreferences(e)
                    appliedPrefs = e
                }
                "streak_dates" -> {
                    dao.insertStreakDates(
                        list.map { json.decodeFromJsonElement(StreakDateEntity.serializer(), it.data).copy(isSynced = true) }
                    )
                    rebuiltStreaks = dao.getAllStreakDatesSync()
                        .filter { !it.is_deleted }
                        .map { it.dateStr }
                        .toSet()
                }
                "goals" -> dao.insertGoals(
                    list.map { json.decodeFromJsonElement(Goal.serializer(), it.data).copy(isSynced = true) }
                )
                "accounts" -> dao.insertAccounts(
                    list.map { json.decodeFromJsonElement(Account.serializer(), it.data).copy(isSynced = true) }
                )
                "loans" -> dao.insertLoans(
                    list.map { json.decodeFromJsonElement(Loan.serializer(), it.data).copy(isSynced = true) }
                )
                "assets" -> dao.insertAssets(
                    list.map { json.decodeFromJsonElement(AssetEntity.serializer(), it.data).copy(isSynced = true) }
                )
                "subscriptions" -> dao.insertSubscriptions(
                    list.map { json.decodeFromJsonElement(SubscriptionEntity.serializer(), it.data).copy(isSynced = true) }
                )
                "journal_entries" -> dao.insertJournalEntries(
                    list.map { json.decodeFromJsonElement(JournalEntryEntity.serializer(), it.data).copy(isSynced = true) }
                )
                "postings" -> dao.insertPostings(
                    list.map { json.decodeFromJsonElement(PostingEntity.serializer(), it.data).copy(isSynced = true) }
                )
                "transactions" -> dao.insertTransactions(
                    list.map { json.decodeFromJsonElement(Transaction.serializer(), it.data).copy(isSynced = true) }
                )
                "loan_payments" -> dao.insertLoanPayments(
                    list.map { json.decodeFromJsonElement(LoanPayment.serializer(), it.data).copy(isSynced = true) }
                )
                "account_transactions" -> dao.insertAccountTransactions(
                    list.map { json.decodeFromJsonElement(AccountTransaction.serializer(), it.data).copy(isSynced = true) }
                )
                "pending_transactions" -> dao.insertPendingTransactions(
                    list.map { json.decodeFromJsonElement(PendingTransaction.serializer(), it.data).copy(isSynced = true) }
                )
                "ai_conversations" -> dao.insertAiConversations(
                    list.map { json.decodeFromJsonElement(AiConversation.serializer(), it.data).copy(isSynced = true) }
                )
                "ai_chat_messages" -> dao.insertAiChatMessages(
                    list.map { json.decodeFromJsonElement(AiChatMessage.serializer(), it.data).copy(isSynced = true) }
                )
            }
        }
        return ApplySummary(userPrefsApplied = appliedPrefs, streakDatesActive = rebuiltStreaks)
    }

    private suspend fun applyRemote(changes: List<SyncChange>, isFirstSync: Boolean): ApplySummary {
        var appliedPrefs: UserPreferencesEntity? = null
        var rebuiltStreaks: Set<String>? = null

        val grouped = changes.groupBy { it.table }
        val orderedKeys = PARENT_BEFORE_CHILD_TABLES.filter { grouped.containsKey(it) } +
            grouped.keys.filter { it !in PARENT_BEFORE_CHILD_TABLES }

        orderedKeys.forEach { table ->
            val list = grouped[table] ?: return@forEach
            when (table) {
                "onboarding_answers" -> {
                    val toInsert = mergeList(
                        remote = list.map { decodeChange(OnboardingAnswer.serializer(), it) },
                        local = dao.getAllOnboardingAnswersSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertOnboardingAnswers(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "user_preferences" -> list.forEach { change ->
                    val remote = json.decodeFromJsonElement(UserPreferencesEntity.serializer(), change.data)
                    val effective = if (change.deleted) remote.copy(is_deleted = true) else remote
                    val local = dao.getUserPreferencesByUserId(effective.userId)
                    // FR-5: Never overwrite dirty local preferences during pull
                    val shouldApply = local == null ||
                        (local.isSynced && (isFirstSync || effective.updatedAt > local.updatedAt))
                    if (shouldApply) {
                        val synced = effective.copy(isSynced = true)
                        dao.insertUserPreferences(synced)
                        dao.deleteSyncRejection(table, synced.userId)
                        appliedPrefs = synced
                    }
                }
                "streak_dates" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(StreakDateEntity.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllStreakDatesSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertStreakDates(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                    rebuiltStreaks = dao.getAllStreakDatesSync()
                        .filter { !it.is_deleted }
                        .map { it.dateStr }
                        .toSet()
                }
                "goals" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(Goal.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllGoalsSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertGoals(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "accounts" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(Account.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllAccountsSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertAccounts(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "loans" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(Loan.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllLoansSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertLoans(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "assets" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(AssetEntity.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllAssetsSyncFull(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertAssets(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "subscriptions" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(SubscriptionEntity.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllSubscriptionsSyncFull(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertSubscriptions(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "journal_entries" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(JournalEntryEntity.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllJournalEntriesSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertJournalEntries(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "transactions" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(Transaction.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllTransactionsSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertTransactions(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "loan_payments" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(LoanPayment.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllLoanPaymentsSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertLoanPayments(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "account_transactions" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(AccountTransaction.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllAccountTransactionsSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertAccountTransactions(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "pending_transactions" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(PendingTransaction.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllPendingTransactionsSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertPendingTransactions(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "postings" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(PostingEntity.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllPostingsSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertPostings(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "ai_conversations" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(AiConversation.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllAiConversationsSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertAiConversations(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
                "ai_chat_messages" -> {
                    val toInsert = mergeList(
                        remote = list.map { change ->
                            val decoded = json.decodeFromJsonElement(AiChatMessage.serializer(), change.data)
                            if (change.deleted) decoded.copy(is_deleted = true) else decoded
                        },
                        local = dao.getAllAiChatMessagesSync(),
                        id = { it.id }, updatedAt = { it.updatedAt }, isSynced = { it.isSynced },
                        withSynced = { it.copy(isSynced = true) }
                    )
                    if (toInsert.isNotEmpty()) {
                        dao.insertAiChatMessages(toInsert)
                        toInsert.forEach { dao.deleteSyncRejection(table, it.id) }
                    }
                }
            }
        }

        return ApplySummary(userPrefsApplied = appliedPrefs, streakDatesActive = rebuiltStreaks)
    }

    private fun decodeChange(ser: KSerializer<OnboardingAnswer>, change: SyncChange): OnboardingAnswer {
        val decoded = json.decodeFromJsonElement(ser, change.data)
        return if (change.deleted) decoded.copy(is_deleted = true) else decoded
    }

    private fun <T> mergeList(
        remote: List<T>,
        local: List<T>,
        id: (T) -> String,
        updatedAt: (T) -> Long,
        isSynced: (T) -> Boolean,
        withSynced: (T) -> T
    ): List<T> {
        val localMap = local.associateBy(id)
        return remote.filter { r ->
            val l = localMap[id(r)]
            l == null || (isSynced(l) && updatedAt(r) > updatedAt(l))
        }.map(withSynced)
    }

    private suspend fun publishSyncingState(runId: String, userId: String, deviceId: String) {
        val counts = dao.getUnsyncedCountByTable()
        val rejections = dao.getAllSyncRejectionsSync()
        val prev = _diagnosticsFlow.value
        val next = prev.copy(
            status = SyncRunStatus.SYNCING,
            isSyncing = true,
            lastRunId = runId,
            deviceId = deviceId,
            userIdHash = hashUserId(userId),
            checkpoint = checkpointStore.get(userId),
            quarantinedRejectedCount = rejections.size,
            syncRejections = rejections.map {
                SyncRejectionInfo(it.tableName, it.rowId, it.reason, it.rejectedAt)
            },
            pendingUnsyncedCount = counts.values.sum(),
            perTablePending = counts,
            needsFullResync = manageResyncPrefs && SyncWorker.needsFullResync(context),
            lastErrorMessage = null
        )
        _diagnosticsFlow.value = next
    }

    private suspend fun publishDiagnostics(
        runId: String,
        userId: String?,
        deviceId: String,
        startMs: Long,
        result: SyncExecutionResult,
        isSyncing: Boolean
    ) {
        val now = System.currentTimeMillis()
        val counts = try {
            dao.getUnsyncedCountByTable()
        } catch (_: Exception) {
            emptyMap()
        }
        val rejections = try {
            dao.getAllSyncRejectionsSync()
        } catch (_: Exception) {
            emptyList()
        }
        val prev = _diagnosticsFlow.value
        val next = SyncDiagnosticsSnapshot(
            status = result.status,
            isSyncing = isSyncing,
            lastRunId = runId,
            lastRunAtMillis = now,
            lastSuccessAtMillis = if (result.ok) now else prev.lastSuccessAtMillis,
            lastDurationMs = (now - startMs).coerceAtLeast(0L),
            checkpoint = if (!userId.isNullOrBlank()) checkpointStore.get(userId) else 0L,
            deviceId = deviceId,
            userIdHash = userId?.let { hashUserId(it) } ?: "",
            pushedAccepted = result.pushedAccepted,
            conflictsApplied = result.conflictsApplied,
            rejectedCount = result.rejectedCount,
            quarantinedRejectedCount = rejections.size,
            syncRejections = rejections.map {
                SyncRejectionInfo(it.tableName, it.rowId, it.reason, it.rejectedAt)
            },
            quarantinedOrphans = result.quarantinedOrphans,
            pulledApplied = result.pulledApplied,
            pendingUnsyncedCount = counts.values.sum(),
            perTablePending = counts,
            needsFullResync = manageResyncPrefs && SyncWorker.needsFullResync(context),
            lastErrorMessage = result.errorMessage
        )
        _diagnosticsFlow.value = next
        checkpointStore.saveDiagnostics(next)
    }

    @Deprecated("Deletes are tombstones in the batch push")
    suspend fun deleteFromCloud(table: String, id: String): Boolean = true
}
