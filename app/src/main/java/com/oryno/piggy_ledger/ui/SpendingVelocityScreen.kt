package com.oryno.piggy_ledger.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.ui.analytics.InsightsPeriodMode
import com.oryno.piggy_ledger.ui.analytics.SpendingVelocityMatrixData
import com.oryno.piggy_ledger.ui.analytics.SpendingVelocityShareHelper
import com.oryno.piggy_ledger.ui.analytics.VelocityBenchmarkMode
import com.oryno.piggy_ledger.ui.analytics.buildSpendingVelocityMatrixData
import com.oryno.piggy_ledger.ui.analytics.computeLitRows
import com.oryno.piggy_ledger.ui.analytics.dailyVelocityQuoteResId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun SpendingVelocityScreen(
    viewModel: PiggyLedgerViewModel,
    periodMode: InsightsPeriodMode,
    periodOffset: Int,
    accountId: String?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val userAccounts by viewModel.userAccounts.collectAsState()
    val allTransactionsRaw by viewModel.allAccountTransactions.collectAsState()
    val isPrivacyMode by viewModel.isPrivacyModeEnabled.collectAsState()
    val appCurrency by viewModel.appCurrency.collectAsState()
    val monthlyBudget by viewModel.monthlyBudget.collectAsState()

    var benchmarkMode by remember { mutableStateOf(VelocityBenchmarkMode.PRIOR_PERIOD) }
    var excludeTransfers by remember { mutableStateOf(true) }

    val validAccountIds = remember(userAccounts) { userAccounts.map { it.id }.toSet() }
    val selectedAccount = remember(userAccounts, accountId) {
        userAccounts.find { it.id == accountId }
    }
    val currencySymbol = remember(selectedAccount, appCurrency) {
        getCurrencySymbol(selectedAccount?.currency ?: appCurrency)
    }

    val scopedExpenses = remember(allTransactionsRaw, validAccountIds, accountId) {
        allTransactionsRaw.filter { tx ->
            !tx.is_deleted &&
                tx.amount < 0 &&
                validAccountIds.contains(tx.account_id) &&
                (accountId == null || tx.account_id == accountId)
        }
    }

    val matrixData = remember(scopedExpenses, periodMode, periodOffset, benchmarkMode, monthlyBudget, excludeTransfers) {
        buildSpendingVelocityMatrixData(
            expenses = scopedExpenses,
            mode = periodMode,
            offset = periodOffset,
            locale = Locale.getDefault(),
            benchmarkMode = benchmarkMode,
            monthlyBudget = monthlyBudget,
            allHistoricalExpenses = allTransactionsRaw,
            excludeTransfers = excludeTransfers
        )
    }

    var showShareModal by remember { mutableStateOf(false) }
    var shareBitmap by remember { mutableStateOf<Bitmap?>(null) }

    BackHandler { onBack() }

    SpendingVelocityContent(
        data = matrixData,
        currencySymbol = currencySymbol,
        isPrivacyMode = isPrivacyMode,
        onBack = onBack,
        benchmarkMode = benchmarkMode,
        onBenchmarkModeChange = { benchmarkMode = it },
        excludeTransfers = excludeTransfers,
        onExcludeTransfersChange = { excludeTransfers = it },
        onShareClick = {
            shareBitmap = SpendingVelocityShareHelper.createVelocityCardBitmap(
                context = context,
                data = matrixData,
                currencySymbol = currencySymbol,
                isPrivacyMode = isPrivacyMode
            )
            showShareModal = true
        }
    )

    if (showShareModal && shareBitmap != null) {
        SpendingVelocityShareModal(
            bitmap = shareBitmap!!,
            onDismiss = { showShareModal = false },
            onShareMessages = {
                SpendingVelocityShareHelper.shareToMessages(context, shareBitmap!!)
            },
            onSaveImage = {
                val saved = SpendingVelocityShareHelper.saveImageToGallery(context, shareBitmap!!)
                Toast.makeText(
                    context,
                    context.getString(
                        if (saved) R.string.velocity_saved_to_gallery else R.string.streak_failed_save_image
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            },
            onShareMore = {
                SpendingVelocityShareHelper.shareNativeImage(context, shareBitmap!!)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpendingVelocityContent(
    data: SpendingVelocityMatrixData,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    onBack: () -> Unit,
    onShareClick: () -> Unit,
    benchmarkMode: VelocityBenchmarkMode = VelocityBenchmarkMode.PRIOR_PERIOD,
    onBenchmarkModeChange: (VelocityBenchmarkMode) -> Unit = {},
    excludeTransfers: Boolean = true,
    onExcludeTransfersChange: (Boolean) -> Unit = {}
) {
    var selectedBucket by remember { mutableStateOf<Int?>(null) }

    val headlineStr = if (isPrivacyMode) {
        "••••"
    } else if (data.headlineAmount >= 100.0 || data.headlineAmount == 0.0 || data.headlineAmount % 1.0 == 0.0) {
        String.format(Locale.getDefault(), "%,.0f", data.headlineAmount)
    } else {
        String.format(Locale.getDefault(), "%,.2f", data.headlineAmount)
    }

    val subtitleLabel = if (data.isCurrentOngoingPeriod) {
        when (data.periodMode) {
            InsightsPeriodMode.WEEKLY -> stringResource(R.string.velocity_spent_this_week)
            InsightsPeriodMode.MONTHLY -> stringResource(R.string.velocity_spent_this_month)
            InsightsPeriodMode.YEARLY -> stringResource(R.string.velocity_spent_this_year)
        }
    } else {
        data.periodRangeLabel
    }

    val isNeutralQuote = data.benchmarkMode == VelocityBenchmarkMode.NONE || data.benchmarkFullTotal <= 0.0
    val dailyQuoteRes = remember { dailyVelocityQuoteResId() }
    val footerText = when {
        isNeutralQuote -> stringResource(dailyQuoteRes)
        data.activeTotalSoFar <= data.benchmarkTotalAtCutoff -> stringResource(R.string.velocity_spending_less)
        else -> stringResource(R.string.velocity_spending_more)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF161618))
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("spending_velocity_screen")
    ) {
        val isCompactW = maxWidth < 360.dp
        val isCompactH = maxHeight < 660.dp
        val widthScale = (maxWidth.value / 390f).coerceIn(0.68f, 1.18f)
        val lengthScale = when {
            headlineStr.length >= 11 -> 0.62f
            headlineStr.length >= 9 -> 0.72f
            headlineStr.length >= 7 -> 0.84f
            else -> 1f
        }
        val metricScale = widthScale * lengthScale

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isCompactW) 4.dp else 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with Back and Share action buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 8.dp, end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color(0xFF232326),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(if (isCompactW) 38.dp else 42.dp)
                        .testTag("velocity_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_icon),
                            tint = Color(0xFFE4E4E7),
                            modifier = Modifier.size(if (isCompactW) 18.dp else 20.dp)
                        )
                    }
                }

                Surface(
                    onClick = onShareClick,
                    shape = CircleShape,
                    color = Color(0xFF232326),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(if (isCompactW) 38.dp else 42.dp)
                        .testTag("velocity_share_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = stringResource(R.string.velocity_share_button),
                            tint = Color(0xFFE4E4E7),
                            modifier = Modifier.size(if (isCompactW) 17.dp else 19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactH) 6.dp else 10.dp))

            // Top Hero Display Metric: Selected period cumulative spend + period subtitle
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = Color(0xFFD4D4D8),
                            fontSize = (36f * metricScale).sp,
                            fontWeight = FontWeight.Normal
                        )
                    ) {
                        append(currencySymbol)
                    }
                    withStyle(
                        SpanStyle(
                            color = Color(0xFFFAFAFA),
                            fontSize = (58f * metricScale).sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        append(headlineStr)
                    }
                },
                letterSpacing = (-1.5).sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .piggyReplayMask()
                    .testTag("velocity_headline_amount")
            )

            Text(
                text = subtitleLabel,
                color = Color(0xFF9CA3AF),
                fontSize = (20f * widthScale).sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .testTag("velocity_headline_subtitle")
            )

            // Daily Burn & Projection Metrics Pill
            if (data.isCurrentOngoingPeriod && data.dailyBurnRate > 0.0) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF222226)
                    ) {
                        Text(
                            text = "${stringResource(R.string.velocity_daily_burn)}: $currencySymbol${String.format(Locale.getDefault(), "%,.0f", data.dailyBurnRate)}/d",
                            color = Color(0xFFD4D4D8),
                            fontSize = (11.5f * widthScale).coerceIn(9.5f, 13.5f).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .piggyReplayMask()
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF222226)
                    ) {
                        Text(
                            text = "${stringResource(R.string.velocity_projected_total)}: $currencySymbol${String.format(Locale.getDefault(), "%,.0f", data.projectedTotal)}",
                            color = Color(0xFFFFA26B),
                            fontSize = (11.5f * widthScale).coerceIn(9.5f, 13.5f).sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .piggyReplayMask()
                        )
                    }
                }
            }

            // Interactive Scrubber Tooltip Card when user taps/drags a bucket
            if (selectedBucket != null && selectedBucket!! in 0 until data.columnsCount) {
                val bIdx = selectedBucket!!
                val bDate = data.bucketDateRanges.getOrNull(bIdx) ?: ""
                val bLabel = data.bucketLabels.getOrNull(bIdx) ?: "${bIdx + 1}"
                val bSpend = data.bucketSpends.getOrNull(bIdx) ?: 0.0
                val bCum = data.activeCumulativeSeries.getOrNull(bIdx) ?: 0.0
                val bBench = data.benchmarkCumulativeSeries.getOrNull(bIdx) ?: 0.0
                val isPastActive = bIdx > data.activeCutoffIndex
                val cardTitleSp = (12.5f * widthScale).coerceIn(10f, 14.5f).sp
                val cardBodySp = (12f * widthScale).coerceIn(9.5f, 14f).sp
                val cardDeltaSp = (11f * widthScale).coerceIn(9f, 13f).sp

                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF202024),
                    border = BorderStroke(1.dp, Color(0xFF3B3B42)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 16.dp)
                        .testTag("velocity_scrubber_card")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${stringResource(R.string.velocity_scrubber_bucket)} $bLabel ($bDate)",
                                color = Color(0xFFFAFAFA),
                                fontSize = cardTitleSp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                            Surface(
                                onClick = { selectedBucket = null },
                                shape = CircleShape,
                                color = Color.Transparent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.close),
                                        tint = Color(0xFF9CA3AF),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isPastActive) "Spend: —" else "Spend: $currencySymbol${String.format(Locale.getDefault(), "%,.0f", bSpend)}",
                                    color = Color(0xFFD4D4D8),
                                    fontSize = cardBodySp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.piggyReplayMask(!isPastActive)
                                )
                                Text(
                                    text = if (isPastActive) "Cumulative: —" else "Total: $currencySymbol${String.format(Locale.getDefault(), "%,.0f", bCum)}",
                                    color = Color(0xFFFFA26B),
                                    fontSize = cardBodySp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.piggyReplayMask(!isPastActive)
                                )
                            }
                            if (data.benchmarkMode != VelocityBenchmarkMode.NONE && data.benchmarkFullTotal > 0.0) {
                                val delta = bCum - bBench
                                val isAhead = delta <= 0.0
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "Benchmark: $currencySymbol${String.format(Locale.getDefault(), "%,.0f", bBench)}",
                                        color = Color(0xFFA1A1AA),
                                        fontSize = cardBodySp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.piggyReplayMask()
                                    )
                                    if (!isPastActive) {
                                        Text(
                                            text = if (isAhead) "${stringResource(R.string.velocity_pace_ahead)} ($currencySymbol${String.format(Locale.getDefault(), "%,.0f", abs(delta))})" else "${stringResource(R.string.velocity_pace_behind)} (+$currencySymbol${String.format(Locale.getDefault(), "%,.0f", abs(delta))})",
                                            color = if (isAhead) Color(0xFF34D399) else Color(0xFFFF6626),
                                            fontSize = cardDeltaSp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.piggyReplayMask()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactH) 8.dp else 12.dp))

            // Cumulative Pixel-Matrix Chart Canvas filling main viewport
            PixelMatrixCumulativeChart(
                data = data,
                currencySymbol = currencySymbol,
                isPrivacyMode = isPrivacyMode,
                fontScale = widthScale,
                selectedBucket = selectedBucket,
                onSelectBucket = { selectedBucket = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("velocity_pixel_matrix_canvas")
            )

            Spacer(modifier = Modifier.height(if (isCompactH) 6.dp else 10.dp))

            // Bottom Comparison Insight Caption or Daily Motivational Quote
            Text(
                text = footerText,
                color = Color(0xFFA1A1AA),
                fontSize = ((if (isNeutralQuote) 13.5f else 18f) * widthScale).sp,
                lineHeight = ((if (isNeutralQuote) 18.5f else 22f) * widthScale).sp,
                fontWeight = FontWeight.Medium,
                maxLines = if (isNeutralQuote) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(bottom = if (isCompactH) 8.dp else 12.dp, start = 16.dp, end = 16.dp)
                    .testTag("velocity_footer_caption")
            )
        }
    }
}

@Composable
private fun PixelMatrixCumulativeChart(
    data: SpendingVelocityMatrixData,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    fontScale: Float = 1f,
    selectedBucket: Int? = null,
    onSelectBucket: (Int?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()

    val chartModifier = Modifier
        .pointerInput(data.columnsCount) {
            detectTapGestures(
                onTap = { offset ->
                    val cols = data.columnsCount.coerceAtLeast(1)
                    val rawSlotW = size.width / cols.toFloat()
                    val gap = (rawSlotW * 0.13f).coerceIn(1.4f * density, 2.2f * density)
                    val cellByW = ((size.width - gap * (cols - 1)) / cols.toFloat()).coerceAtLeast(1f)
                    val actualGridW = cols * cellByW + (cols - 1) * gap
                    val originLeft = (size.width - actualGridW) / 2f
                    val col = ((offset.x - originLeft) / (cellByW + gap)).toInt().coerceIn(0, cols - 1)
                    if (selectedBucket == col) onSelectBucket(null) else onSelectBucket(col)
                }
            )
        }
        .pointerInput(data.columnsCount) {
            detectDragGestures(
                onDragStart = { offset ->
                    val cols = data.columnsCount.coerceAtLeast(1)
                    val rawSlotW = size.width / cols.toFloat()
                    val gap = (rawSlotW * 0.13f).coerceIn(1.4f * density, 2.2f * density)
                    val cellByW = ((size.width - gap * (cols - 1)) / cols.toFloat()).coerceAtLeast(1f)
                    val actualGridW = cols * cellByW + (cols - 1) * gap
                    val originLeft = (size.width - actualGridW) / 2f
                    val col = ((offset.x - originLeft) / (cellByW + gap)).toInt().coerceIn(0, cols - 1)
                    onSelectBucket(col)
                },
                onDrag = { change, _ ->
                    change.consume()
                    val cols = data.columnsCount.coerceAtLeast(1)
                    val rawSlotW = size.width / cols.toFloat()
                    val gap = (rawSlotW * 0.13f).coerceIn(1.4f * density, 2.2f * density)
                    val cellByW = ((size.width - gap * (cols - 1)) / cols.toFloat()).coerceAtLeast(1f)
                    val actualGridW = cols * cellByW + (cols - 1) * gap
                    val originLeft = (size.width - actualGridW) / 2f
                    val col = ((change.position.x - originLeft) / (cellByW + gap)).toInt().coerceIn(0, cols - 1)
                    onSelectBucket(col)
                }
            )
        }

    val density = androidx.compose.ui.platform.LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()

        Canvas(modifier = Modifier.fillMaxSize().then(chartModifier)) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas

            val cw = size.width
            val ch = size.height
            val cols = data.columnsCount.coerceAtLeast(1)
            val labelHeadroom = (34f * fontScale).dp.toPx()
            val chartH = (ch - labelHeadroom).coerceAtLeast(1f)

            // Size square pixels across the full width with tight dark grid spacing (matching reference photo)
            val rawSlotW = cw / cols.toFloat()
            val gap = (rawSlotW * 0.13f).coerceIn(1.4.dp.toPx(), 2.2.dp.toPx())
            val cellByW = ((cw - gap * (cols - 1)) / cols.toFloat()).coerceAtLeast(1f)
            val rowsByHeight = ((chartH + gap) / (cellByW + gap)).toInt().coerceIn(18, 28)
            val rows = min(data.rowsCount.coerceAtLeast(22), rowsByHeight).coerceAtLeast(16)

            val cellSize = min(
                cellByW,
                (chartH - gap * (rows - 1)) / rows.toFloat()
            ).coerceAtLeast(1f)
            val actualGridW = cols * cellSize + (cols - 1) * gap
            val originLeft = (cw - actualGridW) / 2f
            val originBottom = ch
            val cornerR = (cellSize * 0.10f).coerceAtLeast(1.dp.toPx())

            // Warm ember-orange cumulative gradient (matching reference screenshot)
            val emberBase = Color(0xFF6E240B)
            val lowerOrange = Color(0xFFA63A11)
            val midOrange = Color(0xFFD94F15)
            val topBright = Color(0xFFFF6626)
            val peakHighlight = Color(0xFFFF451C)

            // Clearly visible charcoal-gray empty boxes for benchmark/pace silhouette
            val bgMatte = Color(0xFF161618)
            val benchBase = Color(0xFF2A2A2E)
            val benchTop = Color(0xFF37373C)

            val hasBenchmark = data.benchmarkMode != VelocityBenchmarkMode.NONE && data.benchmarkFullTotal > 0.0
            val benchRowsList = IntArray(cols) { col ->
                if (hasBenchmark) {
                    computeLitRows(data.benchmarkCumulativeSeries.getOrElse(col) { 0.0 }, data.maxScaleValue, rows)
                } else {
                    0
                }
            }
            val activeRowsList = IntArray(cols) { col ->
                if (col <= data.activeCutoffIndex) {
                    computeLitRows(data.activeCumulativeSeries.getOrElse(col) { 0.0 }, data.maxScaleValue, rows)
                } else 0
            }

            // Draw vertical highlight guide if a bucket is selected
            if (selectedBucket != null && selectedBucket in 0 until cols) {
                val selX = originLeft + selectedBucket * (cellSize + gap)
                drawRoundRect(
                    color = Color(0x2BFF9800),
                    topLeft = Offset(selX - gap / 4f, originBottom - rows * (cellSize + gap)),
                    size = Size(cellSize + gap / 2f, rows * (cellSize + gap)),
                    cornerRadius = CornerRadius(cornerR * 2, cornerR * 2)
                )
            }

            // 1. Draw visible gray empty boxes above active bars & across remaining period columns
            for (col in 0 until cols) {
                val cellX = originLeft + col * (cellSize + gap)
                val benchR = benchRowsList[col]
                val activeR = activeRowsList[col]
                if (benchR <= activeR) continue

                for (r in activeR until benchR) {
                    val cellBottom = originBottom - r * (cellSize + gap)
                    val cellTop = cellBottom - cellSize
                    val t = if (rows <= 1) 1f else r.toFloat() / (rows - 1).toFloat()
                    val bottomFadeAlpha = when (r) {
                        0 -> 0.38f
                        1 -> 0.72f
                        else -> 1f
                    }
                    val grayShade = lerp(benchBase, benchTop, t.pow(0.75f))
                    val finalGray = lerp(bgMatte, grayShade, bottomFadeAlpha)
                    drawRoundRect(
                        color = finalGray,
                        topLeft = Offset(cellX, cellTop),
                        size = Size(cellSize, cellSize),
                        cornerRadius = CornerRadius(cornerR, cornerR)
                    )
                }
            }

            // 2. Lit cumulative orange pixel columns + glowing peak highlight
            val cutoff = data.activeCutoffIndex.coerceIn(0, cols - 1)
            for (col in 0..cutoff) {
                val cellX = originLeft + col * (cellSize + gap)
                val litR = activeRowsList[col]
                for (r in 0 until litR) {
                    val cellBottom = originBottom - r * (cellSize + gap)
                    val cellTop = cellBottom - cellSize
                    val t = if (rows <= 1) 1f else r.toFloat() / (rows - 1).toFloat()
                    val rawOrange = when {
                        t < 0.30f -> lerp(emberBase, lowerOrange, t / 0.30f)
                        t < 0.68f -> lerp(lowerOrange, midOrange, (t - 0.30f) / 0.38f)
                        else -> lerp(midOrange, topBright, (t - 0.68f) / 0.32f)
                    }
                    val bottomFadeAlpha = when (r) {
                        0 -> 0.35f
                        1 -> 0.68f
                        else -> 1f
                    }
                    val cellColor = lerp(bgMatte, rawOrange, bottomFadeAlpha)

                    val isPeakTopCell = col == cutoff && r == litR - 1
                    if (isPeakTopCell) {
                        val center = Offset(cellX + cellSize / 2f, cellTop + cellSize / 2f)
                        val glowRadius = cellSize * 2.4f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xB8FF4500), Color.Transparent),
                                center = center,
                                radius = glowRadius
                            ),
                            center = center,
                            radius = glowRadius
                        )
                        drawRoundRect(
                            color = peakHighlight,
                            topLeft = Offset(cellX, cellTop),
                            size = Size(cellSize, cellSize),
                            cornerRadius = CornerRadius(cornerR, cornerR)
                        )
                    } else {
                        drawRoundRect(
                            color = cellColor,
                            topLeft = Offset(cellX, cellTop),
                            size = Size(cellSize, cellSize),
                            cornerRadius = CornerRadius(cornerR, cornerR)
                        )
                    }
                }
            }
        }

        // 3. Floating Benchmark ("Apr: $9,567") and Active ("May: $9,256") labels rendered as masked Compose Text
        if (w > 0f && h > 0f) {
            val cols = data.columnsCount.coerceAtLeast(1)
            val labelHeadroom = with(density) { (34f * fontScale).dp.toPx() }
            val chartH = (h - labelHeadroom).coerceAtLeast(1f)
            val rawSlotW = w / cols.toFloat()
            val gap = with(density) { (rawSlotW * 0.13f).coerceIn(1.4.dp.toPx(), 2.2.dp.toPx()) }
            val cellByW = ((w - gap * (cols - 1)) / cols.toFloat()).coerceAtLeast(1f)
            val rowsByHeight = ((chartH + gap) / (cellByW + gap)).toInt().coerceIn(18, 28)
            val rows = min(data.rowsCount.coerceAtLeast(22), rowsByHeight).coerceAtLeast(16)
            val cellSize = min(
                cellByW,
                (chartH - gap * (rows - 1)) / rows.toFloat()
            ).coerceAtLeast(1f)
            val actualGridW = cols * cellSize + (cols - 1) * gap
            val originLeft = (w - actualGridW) / 2f
            val originBottom = h

            val hasBenchmark = data.benchmarkMode != VelocityBenchmarkMode.NONE && data.benchmarkFullTotal > 0.0
            val benchRowsList = IntArray(cols) { col ->
                if (hasBenchmark) {
                    computeLitRows(data.benchmarkCumulativeSeries.getOrElse(col) { 0.0 }, data.maxScaleValue, rows)
                } else 0
            }
            val cutoff = data.activeCutoffIndex.coerceIn(0, cols - 1)
            val cutoffLitR = computeLitRows(data.activeCumulativeSeries.getOrElse(cutoff) { 0.0 }, data.maxScaleValue, rows)
            val peakCenter = if (cutoffLitR > 0) {
                val cellX = originLeft + cutoff * (cellSize + gap)
                val cellTop = originBottom - (cutoffLitR - 1) * (cellSize + gap) - cellSize
                Offset(cellX + cellSize / 2f, cellTop + cellSize / 2f)
            } else null

            val maxLabelWidthPx = actualGridW.roundToInt().coerceAtLeast(1)
            val benchStyle = TextStyle(
                color = Color(0xFF7A7A82),
                fontSize = (12.5f * fontScale).coerceIn(9.5f, 15f).sp,
                fontWeight = FontWeight.Medium
            )
            var benchLabelBounds: androidx.compose.ui.geometry.Rect? = null
            if (hasBenchmark) {
                val benchTotalStr = if (isPrivacyMode) "••••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", data.benchmarkFullTotal)}"
                val benchText = "${data.benchmarkLabelPrefix}: $benchTotalStr"
                val measuredBench = textMeasurer.measure(
                    text = benchText,
                    style = benchStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    constraints = androidx.compose.ui.unit.Constraints(maxWidth = maxLabelWidthPx)
                )
                val maxBenchCol = benchRowsList.indices.maxByOrNull { benchRowsList[it] } ?: (cols - 1)
                val benchTopY = with(density) {
                    (originBottom - benchRowsList[maxBenchCol] * (cellSize + gap) - measuredBench.size.height - 6.dp.toPx()).coerceAtLeast(0f)
                }
                val benchX = (originLeft + actualGridW - measuredBench.size.width)
                    .coerceIn(originLeft, (originLeft + actualGridW - measuredBench.size.width).coerceAtLeast(originLeft))
                benchLabelBounds = androidx.compose.ui.geometry.Rect(
                    left = benchX,
                    top = benchTopY,
                    right = benchX + measuredBench.size.width,
                    bottom = benchTopY + measuredBench.size.height
                )
                Text(
                    text = benchText,
                    style = benchStyle,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .offset { IntOffset(benchX.roundToInt(), benchTopY.roundToInt()) }
                        .widthIn(max = with(density) { actualGridW.toDp() })
                        .piggyReplayMask()
                )
            }

            val activeStyle = TextStyle(
                color = Color(0xFFD4D4D8),
                fontSize = (13f * fontScale).coerceIn(10f, 15.5f).sp,
                fontWeight = FontWeight.SemiBold
            )
            val activeTotalStr = if (isPrivacyMode) "••••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", data.activeTotalSoFar)}"
            val activeText = "${data.activeLabelPrefix}: $activeTotalStr"
            val measuredActive = textMeasurer.measure(
                text = activeText,
                style = activeStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = androidx.compose.ui.unit.Constraints(maxWidth = maxLabelWidthPx)
            )
            val rawPeakX = peakCenter?.x ?: (originLeft + cutoff * (cellSize + gap) + cellSize / 2f)
            var activeX = (rawPeakX - measuredActive.size.width / 2f)
                .coerceIn(originLeft, (originLeft + actualGridW - measuredActive.size.width).coerceAtLeast(originLeft))
            val rawPeakTopY = with(density) {
                (peakCenter?.y ?: originBottom) - cellSize / 2f - measuredActive.size.height - 8.dp.toPx()
            }
            val activeY = rawPeakTopY.coerceAtLeast(with(density) { 2.dp.toPx() })

            if (benchLabelBounds != null) {
                val activeRight = activeX + measuredActive.size.width
                val activeBottom = activeY + measuredActive.size.height
                val overlapsX = with(density) { activeRight > benchLabelBounds.left - 8.dp.toPx() && activeX < benchLabelBounds.right }
                val overlapsY = with(density) { activeBottom > benchLabelBounds.top - 4.dp.toPx() && activeY < benchLabelBounds.bottom + 4.dp.toPx() }
                if (overlapsX && overlapsY) {
                    activeX = with(density) {
                        (benchLabelBounds.left - measuredActive.size.width - 10.dp.toPx()).coerceAtLeast(originLeft)
                    }
                }
            }

            Text(
                text = activeText,
                style = activeStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .offset { IntOffset(activeX.roundToInt(), activeY.roundToInt()) }
                    .widthIn(max = with(density) { actualGridW.toDp() })
                    .piggyReplayMask()
            )
        }
    }
}

@Composable
fun SpendingVelocityShareModal(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onShareMessages: () -> Unit,
    onSaveImage: () -> Unit,
    onShareMore: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("velocity_share_modal"),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top area: centered rendered preview card matching Streak share modal
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val targetRatio = 1080f / 1350f
                    val maxCardW = maxWidth * 0.86f
                    val maxCardH = maxHeight * 0.96f
                    val cardW = if (maxCardW / targetRatio <= maxCardH) maxCardW else maxCardH * targetRatio
                    val cardH = cardW / targetRatio
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF161618),
                        shadowElevation = 16.dp,
                        modifier = Modifier.size(width = cardW, height = cardH)
                    ) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.velocity_share_preview),
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                                .piggyReplayMask()
                                .testTag("velocity_share_preview_image")
                        )
                    }
                }

                // Bottom White Share Sheet Card matching Streak sharing modal
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val sheetScale = (maxWidth.value / 390f).coerceIn(0.75f, 1.12f)
                    val actionCircleSize = (64f * sheetScale).coerceIn(48f, 68f).dp
                    val actionIconSize = (28f * sheetScale).coerceIn(22f, 30f).dp
                    val actionLabelSp = (13f * sheetScale).coerceIn(10.5f, 14f).sp

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp),
                        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                        color = Color.White
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val shareModalTitle = stringResource(R.string.velocity_share_modal_title)
                                Text(
                                    text = shareModalTitle,
                                    fontSize = responsiveTitleSize(20f, shareModalTitle),
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(36.dp)
                                        .background(Color(0xFFF1F5F9), CircleShape)
                                        .testTag("velocity_share_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.close),
                                        tint = Color(0xFF334155),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.Top
                            ) {
                                // Messages
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(actionCircleSize)
                                            .clip(CircleShape)
                                            .background(Color(0xFF22C55E))
                                            .clickable(onClick = onShareMessages)
                                            .testTag("velocity_share_messages_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Comment,
                                            contentDescription = stringResource(R.string.streak_share_messages),
                                            tint = Color.White,
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.streak_share_messages),
                                        fontSize = actionLabelSp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF475569),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                // Save Image
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(actionCircleSize)
                                            .clip(CircleShape)
                                            .background(Color(0xFFF1F5F9))
                                            .clickable(onClick = onSaveImage)
                                            .testTag("velocity_share_save_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowDownward,
                                            contentDescription = stringResource(R.string.streak_share_save_image),
                                            tint = Color(0xFF0F172A),
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.streak_share_save_image),
                                        fontSize = actionLabelSp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF475569),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                // More
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(actionCircleSize)
                                            .clip(CircleShape)
                                            .background(Color(0xFFF1F5F9))
                                            .clickable(onClick = onShareMore)
                                            .testTag("velocity_share_more_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreHoriz,
                                            contentDescription = stringResource(R.string.streak_share_more),
                                            tint = Color(0xFF0F172A),
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.streak_share_more),
                                        fontSize = actionLabelSp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF475569),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
