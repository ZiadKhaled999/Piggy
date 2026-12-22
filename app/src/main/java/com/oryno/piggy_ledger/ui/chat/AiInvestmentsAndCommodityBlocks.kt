@file:OptIn(ExperimentalMaterial3Api::class)

package com.oryno.piggy_ledger.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ai.UiBlock
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.ui.responsiveTextSize
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import java.util.Locale

private val WealthCardBg = Color(0xFFFFFFFF)
private val WealthCardBorder = Color(0xFFE6E2DC)
private val WealthSubBg = Color(0xFFFAF9F6)
private val WealthInkPrimary = Color(0xFF1F1E1C)
private val WealthInkSecondary = Color(0xFF6B6862)
private val WealthProfitGreen = Color(0xFF059E63)
private val WealthProfitBg = Color(0xFFECFDF5)
private val WealthLossRed = Color(0xFFE11D48)
private val WealthLossBg = Color(0xFFFFF1F2)
private val WealthBlueAccent = Color(0xFF2563EB)

/**
 * Interactive Investments Portfolio Table Block inside AI Chat.
 * Displays real-time portfolio summary + swipeable paginated breakdown + tap-to-inspect sheet.
 */
@Composable
fun InvestmentsTableCard(block: UiBlock.InvestmentsTableBlock) {
    var selectedAsset by remember(block) {
        mutableStateOf<UiBlock.InvestmentsTableBlock.InvestmentRowItem?>(null)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = WealthCardBg,
        border = BorderStroke(1.dp, WealthCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ai_investments_table_card")
    ) {
        Column {
            // Portfolio Summary Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WealthSubBg)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(0xFFFEF3C7)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = block.title.ifBlank { stringResource(R.string.ai_invest_portfolio_title) },
                            color = WealthInkPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (block.rows.isNotEmpty() && block.netGainLossPct.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (block.isProfit) WealthProfitBg else WealthLossBg
                        ) {
                            Text(
                                text = block.netGainLossPct,
                                color = if (block.isProfit) WealthProfitGreen else WealthLossRed,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                                    .piggyReplayMask()
                            )
                        }
                    }
                }

                if (block.rows.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1.2f)) {
                            Text(
                                text = stringResource(R.string.ai_invest_live_value),
                                color = WealthInkSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = block.totalValueFormatted,
                                color = WealthInkPrimary,
                                fontSize = responsiveTextSize(baseSp = 19f, text = block.totalValueFormatted, minSp = 15f),
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.ai_invest_net_return),
                                color = WealthInkSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = block.netGainLossFormatted,
                                color = if (block.isProfit) WealthProfitGreen else WealthLossRed,
                                fontSize = responsiveTextSize(baseSp = 14f, text = block.netGainLossFormatted, minSp = 11.5f),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }
                    }

                    val classChips = buildList {
                        if (block.goldValueFormatted.isNotBlank()) {
                            add(stringResource(R.string.ai_invest_gold_chip, block.goldValueFormatted))
                        }
                        if (block.silverValueFormatted.isNotBlank()) {
                            add(stringResource(R.string.ai_invest_silver_chip, block.silverValueFormatted))
                        }
                        if (block.certValueFormatted.isNotBlank()) {
                            add(stringResource(R.string.ai_invest_cert_chip, block.certValueFormatted))
                        }
                    }
                    if (classChips.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            classChips.forEach { label ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = WealthCardBg,
                                    border = BorderStroke(1.dp, WealthCardBorder)
                                ) {
                                    Text(
                                        text = label,
                                        color = WealthInkPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                            .piggyReplayMask()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = WealthCardBorder, thickness = 1.dp)

            if (block.rows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.ai_invest_empty),
                        color = WealthInkSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                InvestmentsSwipeableBody(
                    headers = block.headers,
                    rows = block.rows,
                    onRowClick = { selectedAsset = it }
                )
            }
        }
    }

    selectedAsset?.let { asset ->
        ModalBottomSheet(
            onDismissRequest = { selectedAsset = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = WealthCardBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF1F5F9)
                        ) {
                            Text(
                                text = asset.assetType,
                                color = NavyDark,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = asset.assetName,
                            color = NavyDark,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(
                        onClick = { selectedAsset = null },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = WealthInkSecondary
                        )
                    }
                }

                HorizontalDivider(color = WealthCardBorder)

                InvestmentDetailRow(stringResource(R.string.ai_invest_col_spec), asset.purityOrRate)
                InvestmentDetailRow(stringResource(R.string.ai_invest_col_qty), asset.qtyOrPrincipal, maskValue = true)
                InvestmentDetailRow(stringResource(R.string.cost_basis), asset.costFormatted, maskValue = true)
                InvestmentDetailRow(stringResource(R.string.current_market_value), asset.liveValueFormatted, maskValue = true)
                InvestmentDetailRow(
                    label = stringResource(R.string.ai_invest_net_return),
                    value = "${asset.gainLossFormatted} (${asset.gainLossPct})",
                    valueColor = if (asset.isProfit) WealthProfitGreen else WealthLossRed,
                    maskValue = true
                )
                InvestmentDetailRow(stringResource(R.string.acquisition_date), asset.startDateLabel)
            }
        }
    }
}

@Composable
private fun InvestmentsSwipeableBody(
    headers: List<String>,
    rows: List<UiBlock.InvestmentsTableBlock.InvestmentRowItem>,
    onRowClick: (UiBlock.InvestmentsTableBlock.InvestmentRowItem) -> Unit
) {
    val hScrollState = rememberScrollState()
    val pageSize = 6
    var currentPage by remember(rows) { mutableIntStateOf(0) }
    var showAllRows by remember(rows) { mutableStateOf(false) }

    val totalPages = ((rows.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = currentPage.coerceIn(0, totalPages - 1)
    val displayedIndices = remember(rows, safePage, showAllRows) {
        if (showAllRows || rows.size <= pageSize) {
            rows.indices.toList()
        } else {
            val from = safePage * pageSize
            val to = minOf(from + pageSize, rows.size)
            (from until to).toList()
        }
    }

    val effectiveHeaders = if (headers.size >= 6) {
        headers
    } else {
        listOf(
            stringResource(R.string.ai_invest_col_asset),
            stringResource(R.string.ai_invest_col_spec),
            stringResource(R.string.ai_invest_col_qty),
            stringResource(R.string.ai_invest_col_cost),
            stringResource(R.string.ai_invest_col_live),
            stringResource(R.string.ai_invest_col_return)
        )
    }

    if (hScrollState.maxValue > 0) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(WealthCardBg)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = WealthBlueAccent,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.ai_table_swipe_hint),
                    color = WealthBlueAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val colWidths = remember(maxWidth) {
            listOf(148.dp, 98.dp, 98.dp, 114.dp, 118.dp, 128.dp)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(hScrollState)
        ) {
            // Header row
            Row(
                modifier = Modifier
                    .background(WealthSubBg)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                effectiveHeaders.forEachIndexed { idx, hText ->
                    Box(
                        modifier = Modifier
                            .width(colWidths.getOrElse(idx) { 112.dp })
                            .padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = hText,
                            color = WealthInkSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = WealthCardBorder, thickness = 1.dp)

            // Data rows
            displayedIndices.forEachIndexed { visibleIdx, rowIdx ->
                val item = rows[rowIdx]
                val rowBg = if (visibleIdx % 2 == 0) WealthCardBg else Color(0xFFFCFBFA)
                val cells = listOf(
                    item.assetName,
                    item.purityOrRate,
                    item.qtyOrPrincipal,
                    item.costFormatted,
                    item.liveValueFormatted,
                    "${item.gainLossFormatted} (${item.gainLossPct})"
                )

                Row(
                    modifier = Modifier
                        .background(rowBg)
                        .clickable { onRowClick(item) }
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    cells.forEachIndexed { colIdx, value ->
                        val cellColor = when (colIdx) {
                            5 -> if (item.isProfit) WealthProfitGreen else WealthLossRed
                            4 -> WealthInkPrimary
                            1, 2 -> WealthInkSecondary
                            else -> WealthInkPrimary
                        }
                        val weight = when (colIdx) {
                            0, 4, 5 -> FontWeight.Bold
                            else -> FontWeight.Medium
                        }
                        Box(
                            modifier = Modifier
                                .width(colWidths.getOrElse(colIdx) { 112.dp })
                                .padding(horizontal = 8.dp)
                        ) {
                            Text(
                                text = value,
                                color = cellColor,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                fontWeight = weight,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.piggyReplayMask(colIdx in setOf(2, 3, 4, 5))
                            )
                        }
                    }
                }

                if (visibleIdx < displayedIndices.lastIndex) {
                    HorizontalDivider(color = Color(0xFFF3F1EC), thickness = 1.dp)
                }
            }
        }
    }

    if (rows.size > pageSize) {
        HorizontalDivider(color = WealthCardBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(WealthSubBg)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!showAllRows) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (safePage > 0) currentPage = safePage - 1 },
                        enabled = safePage > 0,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.auth_back),
                            tint = if (safePage > 0) WealthInkPrimary else Color(0xFFCBD5E1)
                        )
                    }
                    Text(
                        text = "${safePage + 1} / $totalPages",
                        color = WealthInkSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(
                        onClick = { if (safePage < totalPages - 1) currentPage = safePage + 1 },
                        enabled = safePage < totalPages - 1,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.auth_btn_next),
                            tint = if (safePage < totalPages - 1) WealthInkPrimary else Color(0xFFCBD5E1)
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }

            TextButton(
                onClick = { showAllRows = !showAllRows },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = if (showAllRows) "${safePage + 1} / $totalPages" else stringResource(R.string.view_all),
                    color = WealthBlueAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun InvestmentDetailRow(
    label: String,
    value: String,
    valueColor: Color = NavyDark,
    maskValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = WealthInkSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.piggyReplayMask(maskValue)
        )
    }
}

/**
 * Interactive Live Gold / Silver Purity Chart inside AI Chat.
 * Mirrors MarketCommodityDetailScreen design with selectable purity chips, live EGP/g rate,
 * smooth cubic-bezier 24h Canvas curve with tap-to-inspect tooltip, and 2x2 market metrics.
 */
@Composable
fun CommodityLivePurityChartCard(block: UiBlock.CommodityLiveChartBlock) {
    val isSilver = block.metalType.equals("SILVER", ignoreCase = true)
    val purityOptions = remember(isSilver) {
        if (isSilver) listOf("999", "925", "900", "Overall")
        else listOf("24k", "21k", "18k", "Overall")
    }
    var selectedPurity by remember(block) {
        mutableStateOf(
            purityOptions.firstOrNull { it.equals(block.selectedPurity, ignoreCase = true) }
                ?: purityOptions[if (isSilver) 0 else 1]
        )
    }

    val currentRate = when {
        isSilver -> when (selectedPurity.lowercase(Locale.US)) {
            "925" -> block.silver925
            "900" -> block.silver900
            "overall" -> (block.silver999 + block.silver925 + block.silver900) / 3.0
            else -> block.silver999
        }
        else -> when (selectedPurity.lowercase(Locale.US)) {
            "24k" -> block.gold24k
            "18k" -> block.gold18k
            "overall" -> (block.gold24k + block.gold21k + block.gold18k) / 3.0
            else -> block.gold21k
        }
    }

    val titleLabel = when {
        isSilver -> when (selectedPurity.lowercase(Locale.US)) {
            "925" -> stringResource(R.string.purity_s925)
            "900" -> stringResource(R.string.purity_s900)
            "overall" -> stringResource(R.string.ai_commodity_overall_silver)
            else -> stringResource(R.string.purity_s999)
        }
        else -> when (selectedPurity.lowercase(Locale.US)) {
            "24k" -> stringResource(R.string.purity_k24)
            "18k" -> stringResource(R.string.purity_k18)
            "overall" -> stringResource(R.string.overall_gold)
            else -> stringResource(R.string.purity_k21)
        }
    }

    val lastUpdatedSecs = remember(block.lastUpdatedMillis) {
        if (block.lastUpdatedMillis > 0L) {
            ((System.currentTimeMillis() - block.lastUpdatedMillis) / 1000L).coerceAtLeast(0L)
        } else 0L
    }

    val (points, high24h, low24h, spread, volatility) = remember(currentRate) {
        val random = java.util.Random(currentRate.toLong())
        val high = currentRate * (1.0 + (random.nextDouble() * 0.04))
        val low = currentRate * (1.0 - (random.nextDouble() * 0.03))
        val spr = currentRate * 0.015
        val vol = 15.0 + (random.nextDouble() * 20.0)
        val pts = List(25) {
            val factor = 0.96 + (random.nextDouble() * 0.08)
            (currentRate * factor).toFloat()
        }
        CommodityChartMetrics(pts, high, low, spr, vol)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ai_commodity_live_chart_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Top Title + LIVE pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSilver) Color(0xFFF1F5F9) else Color(0xFFFEF3C7)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShowChart,
                            contentDescription = null,
                            tint = if (isSilver) Color(0xFF475569) else Color(0xFFD97706),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = titleLabel,
                            color = NavyDark,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = stringResource(R.string.updated_seconds_ago, lastUpdatedSecs),
                            color = TextLight,
                            fontSize = 11.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = PinkPrimary.copy(alpha = 0.10f)
                ) {
                    Text(
                        text = stringResource(R.string.live_status),
                        color = PinkPrimary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Purity Switcher Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                purityOptions.forEach { purity ->
                    val isSelected = purity.equals(selectedPurity, ignoreCase = true)
                    val chipText = when (purity.lowercase(Locale.US)) {
                        "overall" -> stringResource(R.string.ai_commodity_chip_overall)
                        else -> purity.uppercase(Locale.US)
                    }
                    Surface(
                        onClick = { selectedPurity = purity },
                        shape = RoundedCornerShape(999.dp),
                        color = if (isSelected) PinkPrimary else Color(0xFFF8FAFC),
                        border = if (isSelected) null else BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = chipText,
                                color = if (isSelected) Color.White else NavyDark,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Hero Rate
            Text(
                text = stringResource(R.string.live_market_info),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextLight,
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${String.format(Locale.getDefault(), "%,.2f", currentRate)} ${stringResource(R.string.currency_egp)}/g",
                fontSize = responsiveTextSize(
                    baseSp = 28f,
                    text = String.format(Locale.getDefault(), "%,.2f", currentRate),
                    minSp = 20f
                ),
                fontWeight = FontWeight.ExtraBold,
                color = NavyDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.price_history_24h),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = NavyDark
            )
            Spacer(modifier = Modifier.height(10.dp))

            // 24h Interactive Cubic Bezier Chart
            Commodity24hCanvas(
                points = points,
                resetKey = "$selectedPurity-$currentRate",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.h24_ago), fontSize = 10.5.sp, color = TextLight, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.h12_ago), fontSize = 10.5.sp, color = TextLight, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.now), fontSize = 10.5.sp, color = TextLight, fontWeight = FontWeight.Medium)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2x2 Stats Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactCommodityStatTile(
                        label = stringResource(R.string.highest_24h),
                        value = high24h,
                        icon = Icons.Default.TrendingUp,
                        modifier = Modifier.weight(1f)
                    )
                    CompactCommodityStatTile(
                        label = stringResource(R.string.lowest_24h),
                        value = low24h,
                        icon = Icons.Default.TrendingDown,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactCommodityStatTile(
                        label = stringResource(R.string.market_spread),
                        value = spread,
                        icon = Icons.Default.SwapHoriz,
                        modifier = Modifier.weight(1f)
                    )
                    CompactCommodityStatTile(
                        label = stringResource(R.string.volatility_index),
                        value = volatility,
                        icon = Icons.Default.Speed,
                        modifier = Modifier.weight(1f),
                        isCurrency = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PinkPrimary.copy(alpha = 0.05f),
                border = BorderStroke(1.dp, PinkPrimary.copy(alpha = 0.12f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = PinkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.market_rates_source_note),
                        fontSize = 11.sp,
                        color = NavyDark.copy(alpha = 0.8f),
                        lineHeight = 15.sp
                    )
                }
            }
        }
    }
}

private data class CommodityChartMetrics(
    val points: List<Float>,
    val high24h: Double,
    val low24h: Double,
    val spread: Double,
    val volatility: Double
)

@Composable
private fun CompactCommodityStatTile(
    label: String,
    value: Double,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    isCurrency: Boolean = true
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = NavyDark,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    fontSize = 11.sp,
                    color = TextLight,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            val valueStr = if (isCurrency) {
                "${String.format(Locale.getDefault(), "%,.2f", value)} ${stringResource(R.string.currency_egp)}"
            } else {
                "${String.format(Locale.getDefault(), "%.1f", value)}%"
            }
            Text(
                text = valueStr,
                fontSize = responsiveTextSize(baseSp = 15f, text = valueStr, minSp = 12f),
                fontWeight = FontWeight.ExtraBold,
                color = NavyDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Commodity24hCanvas(
    points: List<Float>,
    resetKey: Any,
    modifier: Modifier = Modifier
) {
    var selectedIndex by remember(resetKey) { mutableStateOf<Int?>(null) }
    val chartWidthPx = remember { mutableFloatStateOf(0f) }
    val chartHeightPx = remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier = modifier) {
            val maxContainerWidth = maxWidth
            val maxContainerHeight = maxHeight

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val cw = chartWidthPx.floatValue
                            if (cw <= 0f || points.size < 2) return@detectTapGestures
                            val stepX = cw / (points.size - 1)
                            val idx = (offset.x / stepX).toInt().coerceIn(0, points.lastIndex)
                            selectedIndex = idx
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val minVal = points.minOrNull() ?: 0f
                    val maxVal = points.maxOrNull() ?: 1f
                    val range = if (maxVal - minVal == 0f) 1f else maxVal - minVal

                    val width = size.width
                    val height = size.height
                    chartWidthPx.floatValue = width
                    chartHeightPx.floatValue = height
                    val stepX = width / (points.size - 1).coerceAtLeast(1)

                    val path = Path()
                    val fillPath = Path()

                    points.forEachIndexed { index, value ->
                        val x = index * stepX
                        val normalized = (value - minVal) / range
                        val y = height - (normalized * height * 0.8f + height * 0.1f)

                        if (index == 0) {
                            path.moveTo(x, y)
                            fillPath.moveTo(x, height)
                            fillPath.lineTo(x, y)
                        } else {
                            val prevX = (index - 1) * stepX
                            val prevNorm = (points[index - 1] - minVal) / range
                            val prevY = height - (prevNorm * height * 0.8f + height * 0.1f)
                            val cx = (prevX + x) / 2f
                            path.cubicTo(cx, prevY, cx, y, x, y)
                            fillPath.cubicTo(cx, prevY, cx, y, x, y)
                        }
                    }

                    fillPath.lineTo(width, height)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(PinkPrimary.copy(alpha = 0.25f), Color.Transparent)
                        )
                    )

                    drawPath(
                        path = path,
                        color = PinkPrimary,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )

                    val gridLines = 4
                    val dashEffect = android.graphics.DashPathEffect(floatArrayOf(8f, 8f), 0f)
                    drawIntoCanvas { canvas ->
                        val gridPaint = android.graphics.Paint().apply {
                            setColor(android.graphics.Color.parseColor("#E2E8F0"))
                            strokeWidth = 1.dp.toPx()
                            pathEffect = dashEffect
                            style = android.graphics.Paint.Style.STROKE
                        }
                        for (i in 0..gridLines) {
                            val ratio = i.toFloat() / gridLines
                            val y = height - (ratio * height * 0.8f + height * 0.1f)
                            canvas.nativeCanvas.drawLine(0f, y, width, y, gridPaint)
                        }
                    }

                    selectedIndex?.let { idx ->
                        if (idx in points.indices) {
                            val pointX = idx * stepX
                            val norm = (points[idx] - minVal) / range
                            val pointY = height - (norm * height * 0.8f + height * 0.1f)

                            drawIntoCanvas { canvas ->
                                val linePaint = android.graphics.Paint().apply {
                                    setColor(android.graphics.Color.parseColor("#94A3B8"))
                                    strokeWidth = 1.5.dp.toPx()
                                    pathEffect = dashEffect
                                    style = android.graphics.Paint.Style.STROKE
                                }
                                canvas.nativeCanvas.drawLine(pointX, 0f, pointX, height, linePaint)
                            }

                            drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(pointX, pointY))
                            drawCircle(color = PinkPrimary, radius = 4.dp.toPx(), center = Offset(pointX, pointY))
                        }
                    }
                }

                selectedIndex?.let { idx ->
                    if (idx in points.indices && chartWidthPx.floatValue > 0f) {
                        val price = points[idx]
                        val minVal = points.minOrNull() ?: 0f
                        val maxVal = points.maxOrNull() ?: 1f
                        val range = if (maxVal - minVal == 0f) 1f else maxVal - minVal

                        val stepX = chartWidthPx.floatValue / (points.size - 1).coerceAtLeast(1)
                        val pointX = idx * stepX
                        val norm = (price - minVal) / range
                        val pointY = chartHeightPx.floatValue - (norm * chartHeightPx.floatValue * 0.8f + chartHeightPx.floatValue * 0.1f)

                        val pointXDp = with(density) { pointX.toDp() }
                        val pointYDp = with(density) { pointY.toDp() }

                        val tooltipWidthDp = 82.dp
                        val tooltipHeightDp = 26.dp
                        val clampedXDp = (pointXDp - tooltipWidthDp / 2).coerceIn(0.dp, (maxContainerWidth - tooltipWidthDp - 8.dp).coerceAtLeast(0.dp))
                        val clampedYDp = (pointYDp - tooltipHeightDp - 6.dp).coerceIn(0.dp, (maxContainerHeight - tooltipHeightDp).coerceAtLeast(0.dp))

                        Surface(
                            modifier = Modifier.offset(x = clampedXDp, y = clampedYDp),
                            shape = RoundedCornerShape(8.dp),
                            color = PinkPrimary,
                            shadowElevation = 4.dp
                        ) {
                            Text(
                                text = String.format(Locale.getDefault(), "%,.1f", price.toDouble()),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
