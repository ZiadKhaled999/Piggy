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
    val changes: List<SyncChange>,
    val source_fcm_token: String? = null
)

@Serializable
data class RegisterFcmTokenRequest(
    val fcm_token: String,
    val email: String? = null,
    val tier: String = "free",
    val language: String = "en",
    val country_code: String = "EG",
    val app_version: String? = null
)

@Serializable
data class RegisterFcmTokenResponse(
    val ok: Boolean = false
)

@Serializable
data class ClaimReferralRequest(
    val referral_code: String
)

@Serializable
data class ClaimReferralResponse(
    val status: String = "",
    val message: String? = null,
    val inviter_rewarded: Boolean = false
)

@Serializable
data class InvitedUserDto(
    val id: String = "",
    val name: String = "",
    val avatar_url: String? = null,
    val status: String = "pending",
    val created_at: String? = null
)

@Serializable
data class InvitedUsersResponse(
    val invited_users: List<InvitedUserDto> = emptyList(),
    val total_count: Int = 0,
    val referral_code: String? = null
)

@Serializable
data class NotificationCampaignDto(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "announcement",
    val deep_link: String? = null,
    val target_audience: String = "all",
    val target_country: String = "all",
    val target_language: String = "all",
    val expires_at: Long? = null,
    val createdAt: Long = 0L
)

@Serializable
data class NotificationHistoryResponse(
    val campaigns: List<NotificationCampaignDto> = emptyList()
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
    PERMANENT_ERROR,
    PARSE_ERROR
}

@Serializable
data class SyncRejectionInfo(
    val tableName: String,
    val rowId: String,
    val reason: String,
    val rejectedAt: Long
)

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
    val quarantinedRejectedCount: Int = 0,
    val syncRejections: List<SyncRejectionInfo> = emptyList(),
    val quarantinedOrphans: Int = 0,
    val pulledApplied: Int = 0,
    val pendingUnsyncedCount: Int = 0,
    val perTablePending: Map<String, Int> = emptyMap(),
    val needsFullResync: Boolean = false,
    val lastErrorMessage: String? = null
)
