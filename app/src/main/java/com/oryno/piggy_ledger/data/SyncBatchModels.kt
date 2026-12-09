package com.oryno.piggy_ledger.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class SyncChange(
    val table: String,
    val id: String = "",
    val op: String = "upsert",
    val updatedAt: Long = 0L,
    val deleted: Boolean = false,
    val data: JsonObject
)

@Serializable
data class PushRequest(
    val deviceId: String = "",
    val changes: List<SyncChange>
)

@Serializable
data class ChangeId(
    val table: String,
    val id: String
)

@Serializable
data class RejectedChange(
    val table: String,
    val id: String,
    val reason: String = "rejected"
)

@Serializable
data class PushResponse(
    val ok: Boolean = true,
    val serverTime: Long = 0L,
    val accepted: List<ChangeId> = emptyList(),
    val conflicts: List<SyncChange> = emptyList(),
    val rejected: List<RejectedChange> = emptyList(),
    val skipped: List<ChangeId> = emptyList()
)

@Serializable
data class PullResponse(
    val changes: List<SyncChange> = emptyList(),
    val checkpoint: Long = 0L,
    val hasMore: Boolean = false,
    val resetRequired: Boolean = false
)

@Serializable
enum class SyncRunStatus {
    IDLE,
    SYNCING,
    SUCCESS,
    OFFLINE,
    SIGNED_OUT,
    AUTH_ERROR,
    TRANSIENT_ERROR,
    PERMANENT_ERROR
}

@Serializable
data class SyncDiagnosticsSnapshot(
    val status: SyncRunStatus = SyncRunStatus.IDLE,
    val isSyncing: Boolean = false,
    val lastRunId: String = "",
    val lastRunAtMillis: Long = 0L,
    val lastSuccessAtMillis: Long = 0L,
    val lastDurationMs: Long = 0L,
    val checkpoint: Long = 0L,
    val deviceId: String = "",
    val userIdHash: String = "",
    val pushedAccepted: Int = 0,
    val conflictsApplied: Int = 0,
    val rejectedCount: Int = 0,
    val quarantinedOrphans: Int = 0,
    val pulledApplied: Int = 0,
    val pendingUnsyncedCount: Int = 0,
    val perTablePending: Map<String, Int> = emptyMap(),
    val needsFullResync: Boolean = false,
    val lastErrorMessage: String? = null
)
