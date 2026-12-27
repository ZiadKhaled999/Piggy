package com.oryno.piggy_ledger.ui
import android.widget.Toast
import androidx.compose.ui.res.painterResource

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import com.oryno.piggy_ledger.R
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import com.patrykandpatrick.vico.core.component.shape.Shapes
import com.oryno.piggy_ledger.data.Transaction
import kotlinx.coroutines.launch
import com.oryno.piggy_ledger.ui.theme.PinkAccent
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.patrykandpatrick.vico.compose.axis.horizontal.rememberBottomAxis
import com.patrykandpatrick.vico.compose.axis.vertical.rememberStartAxis
import com.patrykandpatrick.vico.compose.chart.Chart
import com.patrykandpatrick.vico.compose.chart.column.columnChart
import com.patrykandpatrick.vico.compose.chart.scroll.rememberChartScrollSpec
import com.patrykandpatrick.vico.compose.component.lineComponent
import com.patrykandpatrick.vico.compose.component.textComponent
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI
import com.patrykandpatrick.vico.core.formatter.ValueFormatter
import com.patrykandpatrick.vico.core.chart.values.ChartValues
import com.patrykandpatrick.vico.core.axis.AxisPosition
import com.patrykandpatrick.vico.core.axis.formatter.AxisValueFormatter
import com.patrykandpatrick.vico.core.chart.draw.ChartDrawContext
import com.patrykandpatrick.vico.core.chart.line.LineChart
import com.patrykandpatrick.vico.core.entry.ChartEntryModelProducer
import com.patrykandpatrick.vico.core.chart.dimensions.HorizontalDimensions
import android.graphics.RectF
import android.graphics.Path
import com.patrykandpatrick.vico.core.entry.entryOf
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GoalDetailScreen(
    goalId: String,
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val goals by viewModel.goals.collectAsState()
    val isPrivacyMode by viewModel.isPrivacyModeEnabled.collectAsState()
    val appCurrency by viewModel.appCurrency.collectAsState()
    val currencySymbol = getCurrencySymbol(appCurrency)
    val goal = goals.find { it.id == goalId }
    val allTransactions by viewModel.allTransactions.collectAsState()
    val transactions = remember(allTransactions, goalId) {
        allTransactions.filter { it.goalId == goalId }
    }
    
    val clipboardManager = LocalClipboardManager.current
    var showDepositDialog by remember { mutableStateOf(false) }
    var showDeleteGoalSheet by remember { mutableStateOf(false) }
    var confirmDeleteNameInput by remember { mutableStateOf("") }
    val deleteSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberLazyListState()
    
    if (goal == null) {
        androidx.activity.compose.BackHandler(onBack = onBack)
        Scaffold(
            containerColor = Color(0xFFF8FAFC),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.goal_details_title),
                            fontWeight = FontWeight.Bold,
                            color = NavyDark
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back_icon),
                                tint = NavyDark
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF8FAFC))
                )
            }
        ) { missingPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(missingPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.goal_not_found_message),
                    fontSize = 15.sp,
                    color = TextLight,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                ) {
                    Text(stringResource(R.string.go_back), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        return
    }

    val savedAmount = transactions.sumOf { it.amount }
    val progress = if (goal.targetAmount > 0) (savedAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
    
    val dateFormatter = remember { SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()) }
    val establishedDate = remember(goal.createdAt) { dateFormatter.format(Date(goal.createdAt)) }

    val now = System.currentTimeMillis()
    val daysRunning = TimeUnit.MILLISECONDS.toDays((now - goal.createdAt).coerceAtLeast(0L)).coerceAtLeast(1L)

    val avgDaily = savedAmount / daysRunning
    val remaining = (goal.targetAmount - savedAmount).coerceAtLeast(0.0)
    val estDaysToComplete = when {
        remaining <= 0.0001 -> 0
        avgDaily > 0.0 -> kotlin.math.ceil(remaining / avgDaily).toInt().coerceAtLeast(1)
        else -> null
    }

    val estCompletionDate = if (estDaysToComplete != null) {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, estDaysToComplete)
        dateFormatter.format(calendar.time)
    } else "N/A"

    val shortDateFormatter = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val startDateFormatted = remember(goal.createdAt) { shortDateFormatter.format(Date(goal.createdAt)) }
    val endDateFormatted = if (estDaysToComplete != null && estDaysToComplete > 0) {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, estDaysToComplete)
        shortDateFormatter.format(calendar.time)
    } else {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = goal.createdAt
        calendar.add(Calendar.DAY_OF_MONTH, 30)
        shortDateFormatter.format(calendar.time)
    }

    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top App Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = if (scrollState.firstVisibleItemIndex > 0) 3.dp else 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back_icon),
                        tint = NavyDark
                    )
                }

                val isScrolledPast = scrollState.firstVisibleItemIndex > 0
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isScrolledPast) goal.name else stringResource(R.string.budgeting_title),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        color = if (isScrolledPast) NavyDark else TextLight,
                        fontSize = if (isScrolledPast) 16.sp else 13.sp,
                        letterSpacing = if (isScrolledPast) 0.sp else 1.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask(isScrolledPast)
                    )
                    if (isScrolledPast) {
                        Text(
                            text = if (isPrivacyMode) "$currencySymbol••••••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", savedAmount)} / $currencySymbol${String.format(Locale.getDefault(), "%,.0f", goal.targetAmount)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PinkPrimary,
                            modifier = Modifier.piggyReplayMask()
                        )
                    }
                }

                IconButton(
                    onClick = { viewModel.togglePrivacyMode(context) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("goal_detail_privacy_toggle")
                ) {
                    Icon(
                        painter = if (isPrivacyMode) painterResource(id = R.drawable.ic_eye_closed) else painterResource(id = R.drawable.ic_eye_open),
                        contentDescription = stringResource(R.string.toggle_privacy_desc),
                        tint = NavyDark,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = {
                        confirmDeleteNameInput = ""
                        showDeleteGoalSheet = true
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_goal_button")
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_chat_delete),
                        contentDescription = stringResource(R.string.delete_goal_title),
                        tint = Color(0xFFEF4444),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Scrollable Content
        LazyColumn(
            state = scrollState,
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                // Header & Circular Progress Chart Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.total_balance_label),
                            color = TextLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (savedAmount > goal.targetAmount && goal.targetAmount > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isPrivacyMode) stringResource(R.string.amount_extra_simple, "$currencySymbol••••••")
                                       else stringResource(R.string.amount_extra_simple, "$currencySymbol${String.format(Locale.getDefault(), "%,.2f", savedAmount - goal.targetAmount)}"),
                                color = PinkPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    CircularGoalProgress(
                        savedAmount = savedAmount,
                        targetAmount = goal.targetAmount,
                        currencySymbol = currencySymbol,
                        isPrivacyMode = isPrivacyMode,
                        startDateFormatted = startDateFormatted,
                        endDateFormatted = endDateFormatted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFFE2E8F0))
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.your_budget_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = NavyDark)

                            if (goal.targetAmount > 0.0) {
                                val isCompleted = savedAmount >= goal.targetAmount
                                Surface(
                                    color = if (isCompleted) androidx.compose.ui.graphics.Color(0xFFDCFCE7) else androidx.compose.ui.graphics.Color(0xFFE0E7FF),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text(
                                        text = if (isCompleted) stringResource(R.string.completed_status) else stringResource(R.string.in_progress_status),
                                        color = if (isCompleted) androidx.compose.ui.graphics.Color(0xFF15803D) else androidx.compose.ui.graphics.Color(0xFF4338CA),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFFE2E8F0))
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                if (goal.targetAmount <= 0.0 || savedAmount < goal.targetAmount) {
                                    Button(
                                        onClick = { showDepositDialog = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.add_deposit), fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = PinkAccent.copy(alpha = 0.2f)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PinkAccent)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(stringResource(R.string.goal_completed_msg), color = PinkAccent, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }

            stickyHeader {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                            .height(48.dp)
                            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(24.dp))
                            .border(1.dp, androidx.compose.ui.graphics.Color(0xFFE2E8F0), RoundedCornerShape(24.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TabButton(text = stringResource(R.string.overview_tab), isSelected = selectedTab == 0, onClick = { selectedTab = 0 }, modifier = Modifier.weight(1f))
                        TabButton(text = stringResource(R.string.history_tab), isSelected = selectedTab == 1, onClick = { selectedTab = 1 }, modifier = Modifier.weight(1f))
                    }
                }
            }

            if (selectedTab == 0) {
                overviewContent(
                    goal = goal,
                    daysRunning = daysRunning,
                    avgDaily = avgDaily,
                    estCompletionDate = estCompletionDate,
                    establishedDate = establishedDate,
                    savedAmount = savedAmount,
                    isPrivacyMode = isPrivacyMode,
                    currencySymbol = currencySymbol
                )
            } else {
                transactionsContent(transactions = transactions, isPrivacyMode = isPrivacyMode, currencySymbol = currencySymbol)
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
    
    if (showDepositDialog) {
        DepositBottomSheet(
            goal = goal,
            currentSavedAmount = savedAmount,
            currencySymbol = currencySymbol,
            onConfirm = { amount, depositNote ->
                viewModel.addTransaction(goalId, amount, depositNote)
                com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.toast_savings_added), Toast.LENGTH_SHORT)
            },
            onDismiss = { showDepositDialog = false }
        )
    }

    if (showDeleteGoalSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showDeleteGoalSheet = false
                confirmDeleteNameInput = ""
            },
            sheetState = deleteSheetState,
            containerColor = Color.White,
            dragHandle = { BottomSheetDefaults.DragHandle(color = NavyDark.copy(alpha = 0.2f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.delete_goal_title),
                    fontSize = responsiveTextSize(24f, stringResource(R.string.delete_goal_title), minSp = 18f),
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = goal.name,
                        fontSize = responsiveTextSize(20f, goal.name, minSp = 15f),
                        fontWeight = FontWeight.SemiBold,
                        color = PinkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask()
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(goal.name))
                            com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.copied), Toast.LENGTH_SHORT)
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.sub_copy_name),
                            tint = PinkPrimary.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.delete_goal_warning),
                    fontSize = 14.sp,
                    color = TextLight,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = stringResource(R.string.delete_goal_confirm_hint),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = NavyDark,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = confirmDeleteNameInput,
                    onValueChange = { confirmDeleteNameInput = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .piggyReplayMask()
                        .piggyAutocaptureIgnore()
                        .testTag("delete_goal_confirm_input"),
                    placeholder = { Text(stringResource(R.string.delete_goal_confirm_placeholder)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PinkPrimary,
                        unfocusedBorderColor = NavyDark.copy(alpha = 0.1f)
                    ),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(28.dp))

                val canDelete = confirmDeleteNameInput.trim() == goal.name.trim()

                Button(
                    onClick = {
                        viewModel.deleteGoal(goal.id)
                        com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.toast_goal_deleted), Toast.LENGTH_SHORT)
                        showDeleteGoalSheet = false
                        confirmDeleteNameInput = ""
                        onBack()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirm_delete_goal_button"),
                    enabled = canDelete,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF4D4D),
                        disabledContainerColor = Color(0xFFFF4D4D).copy(alpha = 0.3f)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.delete_button),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

fun LazyListScope.overviewContent(
    goal: com.oryno.piggy_ledger.data.Goal,
    daysRunning: Long,
    avgDaily: Double,
    estCompletionDate: String,
    establishedDate: String,
    savedAmount: Double,
    isPrivacyMode: Boolean,
    currencySymbol: String = "$"
) {
    item {
        val isGoalReached = savedAmount >= goal.targetAmount && goal.targetAmount > 0
        val avgDailyValue = if (isPrivacyMode) {
            "$currencySymbol••••••"
        } else {
            "$currencySymbol${String.format(Locale.getDefault(), "%.2f", avgDaily)}"
        }
        val estCompletionValue = when {
            isPrivacyMode -> "••••••"
            isGoalReached -> stringResource(R.string.goal_reached_success)
            else -> estCompletionDate
        }
        val estCompletionColor = if (!isPrivacyMode && isGoalReached) PinkAccent else Color(0xFF111827)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .testTag("goal_overview_info_card"),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFFF7F9FC)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            ) {
                GoalOverviewInfoRow(
                    label = stringResource(R.string.established_date_label),
                    value = establishedDate
                )
                HorizontalDivider(
                    color = Color(0xFFE2E8F0).copy(alpha = 0.65f),
                    thickness = 1.dp
                )
                GoalOverviewInfoRow(
                    label = stringResource(R.string.days_since_start_label),
                    value = stringResource(R.string.days_count, daysRunning)
                )
                HorizontalDivider(
                    color = Color(0xFFE2E8F0).copy(alpha = 0.65f),
                    thickness = 1.dp
                )
                GoalOverviewInfoRow(
                    label = stringResource(R.string.avg_daily_saving_label),
                    value = avgDailyValue,
                    maskValue = true
                )
                HorizontalDivider(
                    color = Color(0xFFE2E8F0).copy(alpha = 0.65f),
                    thickness = 1.dp
                )
                GoalOverviewInfoRow(
                    label = stringResource(R.string.est_completion_date_label),
                    value = estCompletionValue,
                    valueColor = estCompletionColor
                )
            }
        }
    }
}

@Composable
private fun GoalOverviewInfoRow(
    label: String,
    value: String,
    valueColor: Color = Color(0xFF111827),
    maskValue: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Normal,
            color = Color(0xFF64748B),
            lineHeight = 19.sp,
            modifier = Modifier
                .weight(0.46f)
                .padding(end = 12.dp)
        )
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(0.54f)
                .piggyReplayMask(maskValue)
        )
    }
}

@Composable
fun ProgressContent(
    transactions: List<Transaction>,
    goal: com.oryno.piggy_ledger.data.Goal,
    isPrivacyMode: Boolean = false,
    currencySymbol: String = "$"
) {
    val context = LocalContext.current
    if (transactions.isEmpty()) {
        EmptyState(message = stringResource(R.string.start_saving_msg))
        return
    }

    val pagerState = rememberPagerState(pageCount = { 2 })
    val chartColors = listOf(
        Color(0xFF6366F1), // Indigo
        Color(0xFF8B5CF6), // Purple
        Color(0xFFEC4899), // Pink
        Color(0xFFF59E0B), // Amber
        Color(0xFF10B981), // Emerald
        Color(0xFF3B82F6), // Blue
        Color(0xFFF43F5E)  // Rose
    )

    val totalSaved = transactions.sumOf { it.amount }

    val depositData = remember(transactions) {
        transactions.map { it.amount }
    }
    
    val maxDeposit = remember(depositData) {
        depositData.maxOrNull()?.toFloat() ?: 0f
    }

    val barChartEntryModelProducer = remember(depositData) {
        // Create entries for each deposit
        val entries = depositData.mapIndexed { index, value ->
            listOf(entryOf(index.toFloat(), value.toFloat()))
        }
        ChartEntryModelProducer(entries)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(stringResource(R.string.savings_challenge_title), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF334155))
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isPrivacyMode) "$currencySymbol••••••" else "$currencySymbol${String.format("%.0f", totalSaved)}",
                    fontSize = responsiveTextSize(
                        baseSp = 28f,
                        text = if (isPrivacyMode) "••••••" else String.format("%.0f", totalSaved),
                        minSp = 20f
                    ),
                    fontWeight = FontWeight.Black,
                    color = NavyDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.piggyReplayMask()
                )
            }
            
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF1F5F9))
                    .padding(4.dp)
            ) {
                val coroutineScope = rememberCoroutineScope()
                IconButton(
                    onClick = { 
                        coroutineScope.launch { pagerState.animateScrollToPage(0) }
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .background(if (pagerState.currentPage == 0) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Default.Timeline, contentDescription = stringResource(R.string.bar_chart_desc), tint = if (pagerState.currentPage == 0) NavyDark else TextLight, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { 
                        coroutineScope.launch { pagerState.animateScrollToPage(1) }
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .background(if (pagerState.currentPage == 1) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Default.Info, contentDescription = stringResource(R.string.polar_chart_desc), tint = if (pagerState.currentPage == 1) NavyDark else TextLight, modifier = Modifier.size(20.dp))
                }
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
        ) { page ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (page == 0) {
                    Chart(
                        modifier = Modifier.fillMaxSize(),
                        chart = columnChart(
                            columns = chartColors.map { color ->
                                lineComponent(
                                    color = color,
                                    thickness = if (depositData.size > 8) 16.dp else 32.dp,
                                    shape = Shapes.roundedCornerShape(allPercent = 40)
                                )
                            },
                            spacing = if (depositData.size > 8) 6.dp else 10.dp,
                            dataLabel = axisLabelComponent(
                                color = PinkPrimary,
                                textSize = 9.sp,
                                fontWeight = FontWeight.Black
                            ),
                            dataLabelValueFormatter = object : ValueFormatter {
                                override fun formatValue(value: Float, chartValues: ChartValues): CharSequence {
                                    return if (value > 0f && value >= maxDeposit) context.getString(R.string.max_label) else ""
                                }
                            }
                        ),
                        chartModelProducer = barChartEntryModelProducer,
                        startAxis = null,
                        bottomAxis = rememberBottomAxis(
                            label = axisLabelComponent(
                                color = TextLight.copy(alpha = 0.6f),
                                textSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            valueFormatter = { value, _ -> 
                                if (depositData.size > 10) "" else "D${value.toInt() + 1}"
                            },
                            guideline = null
                        ),
                        isZoomEnabled = false,
                        chartScrollSpec = rememberChartScrollSpec(isScrollEnabled = depositData.size > 7)
                    )
                } else {
                    PolarAreaChart(
                        data = depositData,
                        labels = depositData.mapIndexed { index, _ -> "D${index + 1}" },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Pager Indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(2) { iteration ->
                val color = if (pagerState.currentPage == iteration) NavyDark else Color.LightGray
                Box(
                    modifier = Modifier
                        .padding(2.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(color)
                        .size(6.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(stringResource(R.string.milestones_title), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = NavyDark)
        Spacer(modifier = Modifier.height(8.dp))
        Text(stringResource(R.string.contributions_count_msg, transactions.size), fontSize = 14.sp, color = TextLight)
    }
}

@Composable
fun PolarAreaChart(
    data: List<Double>,
    labels: List<String>,
    modifier: Modifier = Modifier
) {
    val maxVal = remember(data) { data.maxOrNull()?.toFloat()?.coerceAtLeast(1f) ?: 1f }
    val colors = listOf(
        NavyDark,
        Color(0xFF6366F1),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899),
        Color(0xFFF59E0B),
        Color(0xFF10B981),
        Color(0xFF3B82F6)
    )

    androidx.compose.foundation.Canvas(modifier = modifier) {
        val center = center
        val maxRadius = size.minDimension / 2.2f
        val anglePerSlice = 360f / data.size

        data.forEachIndexed { index, value ->
            val radius = (value.toFloat() / maxVal) * maxRadius + (maxRadius * 0.1f) // Ensure min radius
            val startAngle = index * anglePerSlice - 90f
            
            drawArc(
                color = colors[index % colors.size].copy(alpha = 0.8f),
                startAngle = startAngle,
                sweepAngle = anglePerSlice - 2f, // Gap between slices
                useCenter = true,
                topLeft = androidx.compose.ui.geometry.Offset(center.x - radius, center.y - radius),
                size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2)
            )

            // Draw labels
            val textAngle = (startAngle + anglePerSlice / 2) * (PI / 180f).toFloat()
            val labelRadius = maxRadius + 20.dp.toPx()
            val x = center.x + cos(textAngle) * labelRadius
            val y = center.y + sin(textAngle) * labelRadius

            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint().apply {
                    setColor(android.graphics.Color.GRAY)
                    textSize = 10.sp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                }
                canvas.nativeCanvas.drawText(labels[index], x, y, paint)
            }
        }
        
        // Draw concentric circles for scale
        for (i in 1..3) {
            val r = (maxRadius / 3) * i
            drawCircle(
                color = Color.LightGray.copy(alpha = 0.3f),
                radius = r,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
            )
        }
    }
}

@Composable
fun axisLabelComponent(
    color: Color,
    textSize: androidx.compose.ui.unit.TextUnit,
    fontWeight: FontWeight
) = com.patrykandpatrick.vico.compose.component.textComponent(
    color = color,
    textSize = textSize,
    typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, fontWeight.weight)
)

fun LazyListScope.transactionsContent(transactions: List<Transaction>, isPrivacyMode: Boolean, currencySymbol: String = "$") {
    if (transactions.isEmpty()) {
        item {
            EmptyState(message = stringResource(R.string.no_contributions_msg))
        }
        return
    }

    items(transactions.sortedByDescending { it.timestamp }) { tx ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(PinkAccent.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.CallMade,
                        contentDescription = null,
                        tint = PinkAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val noteText = tx.note.trim().takeIf { it.isNotBlank() } ?: stringResource(R.string.deposit_tx_note)
                    Text(
                        text = noteText,
                        fontWeight = FontWeight.SemiBold,
                        color = NavyDark,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask(tx.note.isNotBlank())
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val txDate = remember(tx.timestamp) {
                        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(tx.timestamp))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = txDate,
                            color = TextLight,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "|",
                            color = TextLight.copy(alpha = 0.6f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Light
                        )
                        val amountFormatted = String.format(Locale.getDefault(), "%,.2f", tx.amount)
                        val amountStr = if (isPrivacyMode) "+$currencySymbol••••••" else "+$currencySymbol$amountFormatted"
                        Text(
                            text = amountStr,
                            color = PinkAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.piggyReplayMask()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyState(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.List, contentDescription = null, tint = TextLight.copy(alpha = 0.5f), modifier = Modifier.size(32.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(message, color = TextLight, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun TabButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val responsive = rememberResponsiveSpec()
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isSelected) Color.White else Color.Transparent)
            .then(
                if (isSelected) Modifier.border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(20.dp))
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = responsive.sp(12f, min = 10f),
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) NavyDark else TextLight,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CircularGoalProgress(
    savedAmount: Double,
    targetAmount: Double,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    startDateFormatted: String = "Aug 1",
    endDateFormatted: String = "Aug 15",
    modifier: Modifier = Modifier
) {
    val progress = if (targetAmount > 0) (savedAmount / targetAmount).toFloat().coerceIn(0f, 1f) else 1f

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                // Wide, tactile, modern arc width (chunky like the uploaded reference)
                val strokeWidth = 36.dp.toPx()
                val diameter = (size.minDimension - strokeWidth - 8.dp.toPx()).coerceAtLeast(10f)
                val radius = diameter / 2f
                val centerOffset = Offset(size.width / 2f, size.height / 2f)
                val arcTopLeft = Offset(centerOffset.x - radius, centerOffset.y - radius)
                val arcSize = Size(diameter, diameter)

                val startAngle = 135f
                val totalSweep = 270f

                // 1. Soft uncompleted background track (Piggy Rose tint)
                drawArc(
                    color = PinkPrimary.copy(alpha = 0.15f),
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // 2. Subtle dots along the uncompleted part of the track
                val totalDots = 10
                for (i in 1 until totalDots) {
                    val dotFraction = i.toFloat() / totalDots
                    // Only draw dots ahead of current progress so they don't collide with the knob
                    if (dotFraction > progress + 0.05f && dotFraction < 0.98f) {
                        val dotAngleDeg = startAngle + totalSweep * dotFraction
                        val dotAngleRad = Math.toRadians(dotAngleDeg.toDouble())
                        val dotX = centerOffset.x + radius * cos(dotAngleRad).toFloat()
                        val dotY = centerOffset.y + radius * sin(dotAngleRad).toFloat()

                        drawCircle(
                            color = Color(0xFFFDA4AF),
                            radius = 3.5.dp.toPx(),
                            center = Offset(dotX, dotY)
                        )
                    }
                }

                // 3. Completed progress arc with signature Piggy Pink gradient
                // From deep velvety rose -> radiant Piggy Pink -> bright luminous coral-rose tip
                if (progress > 0.005f) {
                    val activeSweep = (totalSweep * progress).coerceIn(0.1f, totalSweep)

                    // Rotate canvas so 0° aligns with startAngle (135°)
                    rotate(degrees = startAngle, pivot = centerOffset) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.00f to Color(0xFF9F1239), // Deep Velvet Rose at start
                                0.22f to Color(0xFFBE123C), // Crimson Rose
                                0.45f to Color(0xFFE11D48), // Rich Rose
                                0.62f to Color(0xFFF43F5E), // Signature PinkPrimary
                                0.75f to Color(0xFFFB7185), // Luminous Coral-Rose at tip
                                1.00f to Color(0xFF9F1239),
                                center = centerOffset
                            ),
                            startAngle = 0f,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }

                    // 4. Floating white indicator knob at the tip of the progress arc
                    val knobAngleDeg = startAngle + activeSweep
                    val knobAngleRad = Math.toRadians(knobAngleDeg.toDouble())
                    val knobX = centerOffset.x + radius * cos(knobAngleRad).toFloat()
                    val knobY = centerOffset.y + radius * sin(knobAngleRad).toFloat()
                    val knobRadius = 15.dp.toPx()

                    // Ambient drop shadow under white knob
                    drawCircle(
                        color = Color(0x35000000),
                        radius = knobRadius + 2.dp.toPx(),
                        center = Offset(knobX, knobY + 2.dp.toPx())
                    )
                    // Crisp white knob
                    drawCircle(
                        color = Color.White,
                        radius = knobRadius,
                        center = Offset(knobX, knobY)
                    )
                }
            }

            // Center Text: Big bold amount & "Available now"
            // Dynamic font sizing prevents overlapping the circular chart as amounts scale up (1 vs 100 vs 1000+)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 42.dp)
            ) {
                val formattedAmount = if (isPrivacyMode) {
                    "$currencySymbol••••••"
                } else {
                    "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", savedAmount)}"
                }
                val amountFontSize = when {
                    formattedAmount.length <= 4 -> 36.sp
                    formattedAmount.length <= 6 -> 30.sp
                    formattedAmount.length <= 8 -> 25.sp
                    formattedAmount.length <= 11 -> 20.sp
                    formattedAmount.length <= 14 -> 17.sp
                    else -> 14.sp
                }
                Text(
                    text = formattedAmount,
                    fontSize = amountFontSize,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.piggyReplayMask()
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.available_now),
                    fontSize = 13.sp,
                    color = TextLight,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Date labels below left and right terminals of the horseshoe
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = startDateFormatted,
                fontSize = 13.sp,
                color = TextLight,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = endDateFormatted,
                fontSize = 13.sp,
                color = TextLight,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
