package com.oryno.piggy_ledger.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.BackupExportOptions
import com.oryno.piggy_ledger.data.BackupHelper
import com.oryno.piggy_ledger.data.FullBackupData
import com.oryno.piggy_ledger.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

sealed class ImportState {
    object Idle : ImportState()
    object Scanning : ImportState()
    data class Preview(val backupData: FullBackupData) : ImportState()
    object Success : ImportState()
}

@Composable
fun BackupSettingsView(
    viewModel: PiggyLedgerViewModel,
    isPremium: Boolean,
    createJsonLauncher: androidx.activity.result.ActivityResultLauncher<String>,
    onBack: () -> Unit = {},
    onUpgradeClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isImportMode by remember { mutableStateOf(false) }
    var exportType by remember { mutableStateOf("JSON") }
    var importState by remember { mutableStateOf<ImportState>(ImportState.Idle) }

    val transactions by viewModel.allTransactions.collectAsStateWithLifecycle(initialValue = emptyList())

    var includePending by remember { mutableStateOf(true) }
    var includeBalances by remember { mutableStateOf(true) }
    var includeGoals by remember { mutableStateOf(true) }

    val exportOptions = BackupExportOptions(
        includePending = includePending,
        includeBalances = includeBalances,
        includeGoals = includeGoals
    )

    var isRestoring by remember { mutableStateOf(false) }

    val filteredJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            viewModel.exportData(options = exportOptions) { jsonString ->
                coroutineScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val stream = context.contentResolver.openOutputStream(it)
                                ?: throw IOException("Unable to open output stream")
                            stream.use { s -> s.write(jsonString.toByteArray()) }
                        }
                        ToastUtil.show(context, context.getString(R.string.export_success, "JSON"), android.widget.Toast.LENGTH_SHORT)
                    } catch (e: Exception) {
                        ToastUtil.show(
                            context,
                            context.getString(
                                R.string.export_failed,
                                UserFriendlyErrorMapper.toMessage(context, e, e.message, R.string.error_storage_access)
                            ),
                            android.widget.Toast.LENGTH_LONG
                        )
                    }
                }
            }
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let {
            viewModel.exportCSVData(options = exportOptions) { csvString ->
                coroutineScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val stream = context.contentResolver.openOutputStream(it)
                                ?: throw IOException("Unable to open output stream")
                            stream.use { s -> s.write(csvString.toByteArray()) }
                        }
                        ToastUtil.show(context, context.getString(R.string.export_success, "CSV"), android.widget.Toast.LENGTH_SHORT)
                    } catch (e: Exception) {
                        ToastUtil.show(
                            context,
                            context.getString(
                                R.string.export_failed,
                                UserFriendlyErrorMapper.toMessage(context, e, e.message, R.string.error_storage_access)
                            ),
                            android.widget.Toast.LENGTH_LONG
                        )
                    }
                }
            }
        }
    }

    val createExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.ms-excel")
    ) { uri ->
        uri?.let {
            viewModel.exportExcelData(options = exportOptions) { excelString ->
                coroutineScope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val stream = context.contentResolver.openOutputStream(it)
                                ?: throw IOException("Unable to open output stream")
                            stream.use { s -> s.write(excelString.toByteArray()) }
                        }
                        ToastUtil.show(context, context.getString(R.string.export_success, "EXCEL"), android.widget.Toast.LENGTH_SHORT)
                    } catch (e: Exception) {
                        ToastUtil.show(
                            context,
                            context.getString(
                                R.string.export_failed,
                                UserFriendlyErrorMapper.toMessage(context, e, e.message, R.string.error_storage_access)
                            ),
                            android.widget.Toast.LENGTH_LONG
                        )
                    }
                }
            }
        }
    }

    // Launcher for file import
    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { fileUri ->
            coroutineScope.launch {
                importState = ImportState.Scanning
                try {
                    val content = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(fileUri)?.use { stream ->
                            stream.bufferedReader().use { it.readText() }
                        } ?: throw IOException("Unable to open selected file")
                    }

                    // Smooth scanning animation delay
                    delay(1200)

                    if (content.isBlank()) {
                        ToastUtil.show(context, context.getString(R.string.error_import_empty), android.widget.Toast.LENGTH_LONG)
                        importState = ImportState.Idle
                        return@launch
                    }

                    val backupData = withContext(Dispatchers.IO) {
                        BackupHelper.parseBackupFile(content, exportType)
                    }
                    if (backupData.goals.isEmpty() &&
                        backupData.loans.isEmpty() &&
                        backupData.loanPayments.isEmpty() &&
                        backupData.accounts.isEmpty() &&
                        backupData.transactions.isEmpty() &&
                        backupData.accountTransactions.isEmpty() &&
                        backupData.pendingTransactions.isEmpty() &&
                        backupData.assets.isEmpty() &&
                        backupData.subscriptions.isEmpty() &&
                        backupData.journalEntries.isEmpty() &&
                        backupData.postings.isEmpty() &&
                        backupData.streakDates.isEmpty() &&
                        backupData.warnings.isEmpty()
                    ) {
                        ToastUtil.show(context, context.getString(R.string.error_import_no_entries), android.widget.Toast.LENGTH_LONG)
                        importState = ImportState.Idle
                    } else {
                        importState = ImportState.Preview(backupData)
                    }
                } catch (e: Exception) {
                    android.util.Log.e("BackupSettingsView", "Import file parse failed", e)
                    ToastUtil.show(
                        context,
                        context.getString(
                            R.string.import_failed_msg,
                            UserFriendlyErrorMapper.toMessage(context, e, e.message, R.string.error_corrupt_file)
                        ),
                        android.widget.Toast.LENGTH_LONG
                    )
                    importState = ImportState.Idle
                }
            }
        }
    }

    // Color requirements: Yellow for JSON, Green for Excel, Blue for CSV
    val headerBgColor by animateColorAsState(
        targetValue = when (exportType) {
            "JSON" -> Color(0xFFEAB308)  // Vibrant Warm Yellow
            "EXCEL" -> Color(0xFF10B981) // Vibrant Emerald Green
            "CSV" -> Color(0xFF2563EB)   // Vibrant Royal Blue
            else -> Color(0xFFEAB308)
        },
        animationSpec = tween(400),
        label = "HeaderColor"
    )

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Full-Bleed Dynamic Header Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBgColor)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    // Top Bar inside vibrant header banner
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 12.dp, end = 24.dp)
                    ) {
                        IconButton(onClick = {
                            if (isImportMode) {
                                if (importState is ImportState.Preview) {
                                    importState = ImportState.Idle
                                } else {
                                    isImportMode = false
                                    importState = ImportState.Idle
                                }
                            } else {
                                onBack()
                            }
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back_icon),
                                tint = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isImportMode) stringResource(R.string.import_data_title) else stringResource(R.string.backup_data_title),
                            fontSize = responsiveTextSize(20f, if (isImportMode) stringResource(R.string.import_data_title) else stringResource(R.string.backup_data_title), minSp = 15f),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Banner main content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = when {
                                isImportMode -> Icons.Default.CloudUpload
                                exportType == "JSON" -> Icons.Default.Code
                                exportType == "EXCEL" -> Icons.Default.TableChart
                                else -> Icons.Default.Article
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // BIG WHITE TEXT for JSON / EXCEL / CSV
                        Text(
                            text = exportType,
                            fontSize = responsiveTextSize(44f, exportType, minSp = 32f),
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 2.sp,
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = if (isImportMode) {
                                when (exportType) {
                                    "JSON" -> stringResource(R.string.import_json_subtitle)
                                    "EXCEL" -> stringResource(R.string.import_excel_subtitle)
                                    else -> stringResource(R.string.import_csv_subtitle)
                                }
                            } else {
                                when (exportType) {
                                    "JSON" -> stringResource(R.string.export_json_subtitle)
                                    "EXCEL" -> stringResource(R.string.export_excel_subtitle)
                                    else -> stringResource(R.string.export_csv_subtitle)
                                }
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.92f),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Bottom Fade-Out Blend Effect
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    headerBgColor.copy(alpha = 0f),
                                    headerBgColor.copy(alpha = 0.5f),
                                    Color.White
                                )
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Export / Import Mode Switcher (Import enabled now that atomic restore is fixed)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF1F5F9))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(false to R.string.backup_data_title, true to R.string.import_data_title).forEach { (targetImport, labelRes) ->
                    val selected = isImportMode == targetImport
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) Color.White else Color.Transparent)
                            .clickable {
                                isImportMode = targetImport
                                importState = ImportState.Idle
                            }
                            .testTag(if (targetImport) "backup_mode_import_tab" else "backup_mode_export_tab"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) NavyDark else TextLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Format Type Selector (Segmented Tabs)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("JSON", "CSV", "EXCEL").forEach { type ->
                    val isSelected = exportType == type

                    val tabBg = if (isSelected) headerBgColor else Color(0xFFF1F5F9)
                    val tabTextColor = if (isSelected) Color.White else TextLight

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(tabBg)
                            .then(
                                if (!isSelected) Modifier.border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(14.dp))
                                else Modifier
                            )
                            .clickable {
                                exportType = type
                                if (isImportMode) importState = ImportState.Idle
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = type,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = tabTextColor,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (!isImportMode) {
                // EXPORT MODE CONTENT
                Text(
                    text = stringResource(R.string.export_data_subtitle),
                    fontSize = 12.sp,
                    color = TextLight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                    lineHeight = 16.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Options List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp))
                ) {
                    ExportOptionRow(stringResource(R.string.export_include_pending), includePending) { includePending = it }
                    HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                    ExportOptionRow(stringResource(R.string.export_include_balances), includeBalances) { includeBalances = it }
                    HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                    ExportOptionRow(stringResource(R.string.export_include_goals), includeGoals) { includeGoals = it }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Spacer(modifier = Modifier.height(20.dp))

            } else {
                // IMPORT MODE CONTENT
                when (val state = importState) {
                    is ImportState.Idle -> {
                        ImportIdleView(
                            exportType = exportType,
                            onSelectFile = {
                                if (!isPremium) {
                                    onUpgradeClick()
                                } else {
                                    importFileLauncher.launch("*/*")
                                }
                            }
                        )
                    }
                    is ImportState.Scanning -> {
                        ImportScanningView()
                    }
                    is ImportState.Preview -> {
                        ImportPreviewCategorizedView(
                            data = state.backupData,
                            isRestoring = isRestoring,
                            onConfirmRestore = {
                                if (isRestoring) return@ImportPreviewCategorizedView
                                isRestoring = true
                                viewModel.restoreBackup(state.backupData) { success ->
                                    isRestoring = false
                                    if (success) {
                                        importState = ImportState.Success
                                        ToastUtil.show(context, context.getString(R.string.import_success_msg), android.widget.Toast.LENGTH_LONG)
                                    } else {
                                        ToastUtil.show(context, "Failed to restore backup data.", android.widget.Toast.LENGTH_LONG)
                                    }
                                }
                            },
                            onPickAnother = {
                                if (!isRestoring) {
                                    importState = ImportState.Idle
                                }
                            }
                        )
                    }
                    is ImportState.Success -> {
                        ImportSuccessView(
                            onDone = {
                                isImportMode = false
                                importState = ImportState.Idle
                            }
                        )
                    }
                }
            }

        } // End of scrollable column

        // Bottom Action Area (Export Mode Only)
        if (!isImportMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.export_found_transactions, transactions.size),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextLight,
                    letterSpacing = 0.8.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        if (!isPremium) {
                            onUpgradeClick()
                            return@Button
                        }

                        val dateStr = LocalDate.now().toString()
                        val baseName = "piggy_ledger_$dateStr"

                        when (exportType) {
                            "JSON" -> filteredJsonLauncher.launch("$baseName.json")
                            "CSV" -> createCsvLauncher.launch("$baseName.csv")
                            "EXCEL" -> createExcelLauncher.launch("$baseName.xls")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(50.dp),
                    shape = RoundedCornerShape(25.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PinkPrimary,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = stringResource(R.string.export_action),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
fun ImportIdleView(
    exportType: String,
    onSelectFile: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable { onSelectFile() },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFE2E8F0))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp, horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(PinkPrimary.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = PinkPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Upload $exportType Backup File",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = when (exportType) {
                        "JSON" -> "Select a .json backup file exported from Piggy Ledger."
                        "EXCEL" -> "Select an .xls Excel spreadsheet backup file."
                        else -> "Select a .csv backup file to restore."
                    },
                    fontSize = 13.sp,
                    color = TextLight,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onSelectFile,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary, contentColor = Color.White)
                ) {
                    Icon(imageVector = Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.select_backup_file),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ImportScanningView() {
    val infiniteTransition = rememberInfiniteTransition(label = "scanner")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .rotate(rotation)
                            .border(3.dp, Brush.sweepGradient(listOf(PinkPrimary, Color.Transparent, PinkPrimary)), CircleShape)
                    )
                    Icon(
                        imageVector = Icons.Default.DocumentScanner,
                        contentDescription = null,
                        tint = PinkPrimary,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(R.string.scanning_backup_file),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = stringResource(R.string.categorizing_data),
                    fontSize = 13.sp,
                    color = TextLight,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = PinkPrimary,
                    trackColor = Color(0xFFF1F5F9)
                )
            }
        }
    }
}

@Composable
fun ImportPreviewCategorizedView(
    data: FullBackupData,
    isRestoring: Boolean = false,
    onConfirmRestore: () -> Unit,
    onPickAnother: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.backup_contents_preview),
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = NavyDark,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (data.isLossy || data.ambiguousMatchCount > 0 || data.warnings.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .testTag("backup_lossy_warning"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFDE68A))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color(0xFFD97706),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.backup_legacy_lossy_warning, data.ambiguousMatchCount),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF92400E)
                        )
                        data.warnings.take(3).forEach { w ->
                            Text(
                                text = "• ${w.sheet}: ${w.message}",
                                fontSize = 11.sp,
                                color = Color(0xFFB45309)
                            )
                        }
                    }
                }
            }
        }

        // Categorized Breakdown List
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Category 1: Payoffs & Loans
            PreviewCategoryItem(
                title = stringResource(R.string.preview_payoffs_loans),
                icon = Icons.Default.Handshake,
                iconBg = Color(0xFF8B5CF6),
                primaryText = "${data.loans.size} Loans / Payoffs",
                secondaryText = if (data.loans.isNotEmpty()) {
                    "Contacts: " + data.loans.take(3).joinToString(", ") { it.contactName } +
                            (if (data.loans.size > 3) "..." else "") +
                            " • ${data.loanPayments.size} Payment Logs"
                } else {
                    "No loans found in backup"
                }
            )

            // Category 2: Accounts & Banks
            PreviewCategoryItem(
                title = stringResource(R.string.preview_accounts_banks),
                icon = Icons.Default.AccountBalance,
                iconBg = Color(0xFF3B82F6),
                primaryText = "${data.accounts.size} Accounts Registered",
                secondaryText = if (data.accounts.isNotEmpty()) {
                    "Accounts: " + data.accounts.take(3).joinToString(", ") { it.name } +
                            (if (data.accounts.size > 3) "..." else "") +
                            " • ${data.accountTransactions.size} Transactions"
                } else {
                    "No bank accounts found in backup"
                }
            )

            // Category 3: Savings Goals
            PreviewCategoryItem(
                title = stringResource(R.string.preview_goals_savings),
                icon = Icons.Default.Savings,
                iconBg = Color(0xFF10B981),
                primaryText = "${data.goals.size} Savings Goals",
                secondaryText = if (data.goals.isNotEmpty()) {
                    "Goals: " + data.goals.take(3).joinToString(", ") { it.name } +
                            (if (data.goals.size > 3) "..." else "") +
                            " • ${data.transactions.size} Deposits Logged"
                } else {
                    "No savings goals found in backup"
                }
            )

            // Category 4: Pending SMS & Streaks
            PreviewCategoryItem(
                title = stringResource(R.string.preview_pending_streaks),
                icon = Icons.Default.Sms,
                iconBg = Color(0xFFF59E0B),
                primaryText = "${data.pendingTransactions.size} Pending SMS Queue",
                secondaryText = "${data.streakDates.size} Active Streak Days Recorded • ${data.assets.size} Assets • ${data.subscriptions.size} Subscriptions"
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Confirmation Actions
        Button(
            onClick = onConfirmRestore,
            enabled = !isRestoring,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(25.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary, contentColor = Color.White)
        ) {
            if (isRestoring) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.confirm_restore_action),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onPickAnother,
            enabled = !isRestoring,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1))
        ) {
            Text(
                text = stringResource(R.string.choose_another_file),
                fontSize = 14.sp,
                color = TextLight,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun PreviewCategoryItem(
    title: String,
    icon: ImageVector,
    iconBg: Color,
    primaryText: String,
    secondaryText: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconBg,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = iconBg
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = secondaryText,
                    fontSize = 11.sp,
                    color = TextLight
                )
            }
        }
    }
}

@Composable
fun ImportSuccessView(
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF10B981).copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = stringResource(R.string.import_success_msg),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "Done / Return to Ledger",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ExportOptionRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            color = NavyDark,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PinkPrimary,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFCBD5E1),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}
