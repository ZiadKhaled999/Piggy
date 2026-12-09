package com.oryno.piggy_ledger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.SyncRunStatus
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SyncDiagnosticsView(
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val diagnostics by viewModel.syncDiagnostics.collectAsStateWithLifecycle()
    var showResyncConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshSyncDiagnostics()
    }

    val isSyncing = diagnostics.status == SyncRunStatus.SYNCING

    val (statusLabel, statusColor, statusBg, statusIcon) = when (diagnostics.status) {
        SyncRunStatus.SYNCING -> Quad(
            stringResource(R.string.sync_status_syncing),
            PinkPrimary,
            PinkPrimary.copy(alpha = 0.12f),
            Icons.Default.CloudSync
        )
        SyncRunStatus.SUCCESS -> Quad(
            stringResource(R.string.sync_status_success),
            Color(0xFF047857),
            Color(0xFFD1FAE5),
            Icons.Default.CloudDone
        )
        SyncRunStatus.SIGNED_OUT -> Quad(
            stringResource(R.string.sync_status_signed_out),
            Color(0xFF475569),
            Color(0xFFE2E8F0),
            Icons.Default.CloudOff
        )
        SyncRunStatus.OFFLINE -> Quad(
            stringResource(R.string.sync_status_offline),
            Color(0xFF475569),
            Color(0xFFE2E8F0),
            Icons.Default.CloudOff
        )
        SyncRunStatus.AUTH_ERROR -> Quad(
            stringResource(R.string.sync_status_auth_error),
            Color(0xFFB91C1C),
            Color(0xFFFEE2E2),
            Icons.Default.ErrorOutline
        )
        SyncRunStatus.TRANSIENT_ERROR -> Quad(
            stringResource(R.string.sync_status_transient_error),
            Color(0xFFB45309),
            Color(0xFFFEF3C7),
            Icons.Default.WarningAmber
        )
        SyncRunStatus.PERMANENT_ERROR -> Quad(
            stringResource(R.string.sync_status_permanent_error),
            Color(0xFFB91C1C),
            Color(0xFFFEE2E2),
            Icons.Default.ErrorOutline
        )
        SyncRunStatus.IDLE -> Quad(
            stringResource(R.string.sync_status_idle),
            Color(0xFF0369A1),
            Color(0xFFE0F2FE),
            Icons.Default.CloudSync
        )
    }

    val formattedLastSync = remember(diagnostics.lastRunAtMillis) {
        if (diagnostics.lastRunAtMillis <= 0L) null
        else SimpleDateFormat("MMM dd, yyyy • HH:mm:ss", Locale.getDefault())
            .format(Date(diagnostics.lastRunAtMillis))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("sync_diagnostics_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_icon),
                    tint = NavyDark
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.sync_diagnostics_title),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NavyDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Status Card
            Surface(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = statusBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = statusColor
                                    )
                                } else {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = statusLabel,
                                    color = statusColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.testTag("sync_status_badge")
                                )
                            }
                        }

                        if (diagnostics.lastDurationMs > 0L) {
                            Text(
                                text = stringResource(R.string.sync_duration_fmt, diagnostics.lastDurationMs),
                                fontSize = 12.sp,
                                color = TextLight,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.sync_last_synced_label),
                                fontSize = 12.sp,
                                color = TextLight
                            )
                            Text(
                                text = formattedLastSync ?: stringResource(R.string.sync_never_synced),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NavyDark
                            )
                        }
                    }

                    if (diagnostics.needsFullResync) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFEF3C7),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.sync_full_resync_flagged),
                                    fontSize = 12.sp,
                                    color = Color(0xFF92400E),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { viewModel.triggerCloudSync() },
                            enabled = !isSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("sync_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.sync_now_btn),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { showResyncConfirmDialog = true },
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("force_full_resync_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = NavyDark,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.sync_force_full_resync_btn),
                                color = NavyDark,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Key Metrics Card
            Surface(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .testTag("sync_metrics_card"),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SyncStatTile(
                            label = stringResource(R.string.sync_checkpoint_label),
                            value = "#${diagnostics.checkpoint}",
                            modifier = Modifier.weight(1f),
                            valueTag = "sync_checkpoint_value"
                        )
                        SyncStatTile(
                            label = stringResource(R.string.sync_pending_changes_label),
                            value = diagnostics.pendingUnsyncedCount.toString(),
                            highlight = diagnostics.pendingUnsyncedCount > 0,
                            modifier = Modifier.weight(1f),
                            valueTag = "sync_pending_count_value"
                        )
                    }
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    DiagnosticKeyValueRow(
                        label = stringResource(R.string.sync_device_id_label),
                        value = diagnostics.deviceId.ifBlank { "—" }.take(16),
                        mono = true
                    )
                    DiagnosticKeyValueRow(
                        label = stringResource(R.string.sync_user_hash_label),
                        value = diagnostics.userIdHash.ifBlank { "—" },
                        mono = true
                    )
                }
            }

            // Last Run Summary Card
            Surface(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.sync_last_run_summary_title),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark
                    )
                    DiagnosticKeyValueRow(
                        label = stringResource(R.string.sync_metric_pushed),
                        value = diagnostics.pushedAccepted.toString()
                    )
                    DiagnosticKeyValueRow(
                        label = stringResource(R.string.sync_metric_pulled),
                        value = diagnostics.pulledApplied.toString()
                    )
                    DiagnosticKeyValueRow(
                        label = stringResource(R.string.sync_metric_conflicts),
                        value = diagnostics.conflictsApplied.toString()
                    )
                    DiagnosticKeyValueRow(
                        label = stringResource(R.string.sync_metric_rejected),
                        value = diagnostics.rejectedCount.toString()
                    )
                    DiagnosticKeyValueRow(
                        label = stringResource(R.string.sync_metric_orphans),
                        value = diagnostics.quarantinedOrphans.toString()
                    )
                }
            }

            // Pending Breakdown by Table
            Surface(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.sync_pending_by_table_title),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark
                    )
                    if (diagnostics.perTablePending.isEmpty()) {
                        Text(
                            text = stringResource(R.string.sync_all_tables_synced),
                            fontSize = 13.sp,
                            color = Color(0xFF047857),
                            fontWeight = FontWeight.Medium
                        )
                    } else {
                        diagnostics.perTablePending.entries.forEachIndexed { idx, (table, count) ->
                            if (idx > 0) HorizontalDivider(color = Color(0xFFF1F5F9))
                            DiagnosticKeyValueRow(
                                label = table,
                                value = count.toString(),
                                mono = true
                            )
                        }
                    }
                }
            }

            // Last Error Card
            val err = diagnostics.lastErrorMessage
            if (!err.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.sync_last_error_title),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB91C1C)
                        )
                        Text(
                            text = err,
                            fontSize = 12.sp,
                            color = Color(0xFF7F1D1D),
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.testTag("sync_last_error_text")
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showResyncConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResyncConfirmDialog = false },
            modifier = Modifier.testTag("sync_resync_confirm_dialog"),
            title = {
                Text(
                    text = stringResource(R.string.sync_resync_dialog_title),
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.sync_resync_dialog_body),
                    color = TextLight,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResyncConfirmDialog = false
                        viewModel.forceFullResync()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
                    modifier = Modifier.testTag("confirm_full_resync_button")
                ) {
                    Text(stringResource(R.string.sync_resync_confirm_btn))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResyncConfirmDialog = false },
                    modifier = Modifier.testTag("cancel_full_resync_button")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

@Composable
private fun SyncStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    valueTag: String? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (highlight) PinkPrimary.copy(alpha = 0.08f) else Color(0xFFF8FAFC),
        border = BorderStroke(
            1.dp,
            if (highlight) PinkPrimary.copy(alpha = 0.25f) else Color(0xFFE2E8F0)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                color = TextLight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = if (highlight) PinkPrimary else NavyDark,
                modifier = if (valueTag != null) Modifier.testTag(valueTag) else Modifier
            )
        }
    }
}

@Composable
private fun DiagnosticKeyValueRow(
    label: String,
    value: String,
    mono: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = TextLight,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = NavyDark,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default
        )
    }
}
