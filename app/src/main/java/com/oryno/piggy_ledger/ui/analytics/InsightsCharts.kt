package com.oryno.piggy_ledger.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import java.util.Locale
import kotlin.math.max

@Composable
fun SpentCapsuleBarChart(
    points: List<InsightsBarPoint>,
    avgValue: Double,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    compactMode: Boolean = false
) {
    if (points.isEmpty()) return

    val textMeasurer = rememberTextMeasurer()
    val avgPrefix = stringResource(R.string.insights_avg_prefix)
    val maxPoint = points.maxOfOrNull { it.value } ?: 0.0
    val yMax = max(maxPoint, avgValue).let { if (it <= 0.0) 100.0 else it * 1.15 }
    val isDenseMonthly = points.size > 14

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compactMode) 148.dp else 176.dp)
            .pointerInput(points, selectedIndex) {
                detectTapGestures { offset ->
                    val slotWidth = size.width.toFloat() / points.size.coerceAtLeast(1)
                    val tappedIdx = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                    onSelectIndex(if (selectedIndex == tappedIdx) null else tappedIdx)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val topPad = 8.dp.toPx()
        val bottomPad = 24.dp.toPx()
        val chartH = (h - topPad - bottomPad).coerceAtLeast(1f)

        val count = points.size
        val slotW = w / count.toFloat()
        val trackW = if (isDenseMonthly) {
            (slotW * 0.42f).coerceIn(3.dp.toPx(), 7.dp.toPx())
        } else {
            (slotW * 0.72f).coerceIn(10.dp.toPx(), 38.dp.toPx())
        }
        val cornerR = if (isDenseMonthly) trackW / 2f else 9.dp.toPx()

        points.forEachIndexed { idx, pt ->
            val left = idx * slotW + (slotW - trackW) / 2f

            drawRoundRect(
                color = InsightsPalette.BarTrack,
                topLeft = Offset(left, topPad),
                size = Size(trackW, chartH),
                cornerRadius = CornerRadius(cornerR, cornerR)
            )

            val ratio = (pt.value / yMax).toFloat().coerceIn(0f, 1f)
            val minSliver = if (pt.value > 0.0) {
                if (isDenseMonthly) 4.dp.toPx() else 6.dp.toPx()
            } else {
                if (!isDenseMonthly) 3.dp.toPx() else 0f
            }
            val barH = if (pt.value > 0.0) {
                max(ratio * chartH, minSliver)
            } else {
                minSliver
            }

            if (barH > 0f) {
                val barTop = topPad + chartH - barH
                val isSelected = selectedIndex == idx
                val fillColor = when {
                    isSelected -> InsightsPalette.BarSelected
                    pt.value > 0.0 -> InsightsPalette.BarFill
                    else -> InsightsPalette.BarFill.copy(alpha = 0.85f)
                }
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(left, barTop),
                    size = Size(trackW, barH),
                    cornerRadius = CornerRadius(cornerR, cornerR)
                )
            }

            if (pt.showAxisLabel) {
                val lblStyle = TextStyle(
                    fontSize = if (compactMode) 9.5.sp else 11.sp,
                    color = if (selectedIndex == idx) InsightsPalette.PrimaryText else InsightsPalette.SecondaryText,
                    fontWeight = if (selectedIndex == idx) FontWeight.Bold else FontWeight.Medium
                )
                val measured = textMeasurer.measure(pt.axisLabel, lblStyle)
                val lblX = (left + trackW / 2f - measured.size.width / 2f)
                    .coerceIn(0f, (w - measured.size.width).coerceAtLeast(0f))
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(lblX, topPad + chartH + 6.dp.toPx())
                )
            }
        }

        if (avgValue > 0.0) {
            val avgY = (topPad + chartH - ((avgValue / yMax).toFloat().coerceIn(0f, 1f) * chartH))
                .coerceIn(topPad + 12.dp.toPx(), topPad + chartH - 8.dp.toPx())

            drawLine(
                color = InsightsPalette.AvgLine,
                start = Offset(0f, avgY),
                end = Offset(w, avgY),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )

            val avgFormatted = if (isPrivacyMode) {
                "$avgPrefix $currencySymbol•••"
            } else {
                val formatted = if (avgValue >= 100) {
                    String.format(Locale.getDefault(), "%,.0f", avgValue)
                } else {
                    String.format(Locale.getDefault(), "%,.1f", avgValue)
                }
                "$avgPrefix $currencySymbol$formatted"
            }
            val badgeStyle = TextStyle(
                fontSize = if (compactMode) 9.sp else 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = InsightsPalette.SecondaryText
            )
            val measuredBadge = textMeasurer.measure(avgFormatted, badgeStyle)
            val padH = 8.dp.toPx()
            val padV = 3.dp.toPx()
            val badgeW = measuredBadge.size.width + padH * 2
            val badgeH = measuredBadge.size.height + padV * 2
            val badgeX = (w - badgeW - 2.dp.toPx()).coerceAtLeast(0f)
            val badgeY = (avgY - badgeH - 3.dp.toPx()).coerceAtLeast(topPad)

            drawRoundRect(
                color = InsightsPalette.AvgBadgeBg,
                topLeft = Offset(badgeX, badgeY),
                size = Size(badgeW, badgeH),
                cornerRadius = CornerRadius(badgeH / 2f, badgeH / 2f)
            )
            drawText(
                textLayoutResult = measuredBadge,
                topLeft = Offset(badgeX + padH, badgeY + padV)
            )
        }
    }
}

@Composable
fun IncomeNetDualBarChart(
    points: List<IncomeNetPoint>,
    modifier: Modifier = Modifier,
    compactMode: Boolean = false
) {
    if (points.isEmpty()) return

    val textMeasurer = rememberTextMeasurer()
    val maxVal = points.maxOfOrNull { max(it.income, it.spent) } ?: 0.0
    val yMax = if (maxVal <= 0.0) 100.0 else maxVal * 1.15

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compactMode) 82.dp else 92.dp)
    ) {
        val w = size.width
        val h = size.height
        val topPad = 4.dp.toPx()
        val bottomPad = 22.dp.toPx()
        val chartH = (h - topPad - bottomPad).coerceAtLeast(1f)

        val slotW = w / points.size.toFloat()
        val barW = (slotW * 0.24f).coerceIn(8.dp.toPx(), 13.dp.toPx())
        val gap = 3.dp.toPx()
        val minDotH = 4.dp.toPx()

        points.forEachIndexed { idx, pt ->
            val pairW = barW * 2 + gap
            val groupLeft = idx * slotW + (slotW - pairW) / 2f

            val incRatio = (pt.income / yMax).toFloat().coerceIn(0f, 1f)
            val incH = if (pt.income > 0.0) max(incRatio * chartH, 6.dp.toPx()) else minDotH
            val incColor = if (pt.income > 0.0) InsightsPalette.IncomeMint else InsightsPalette.IncomeMint.copy(alpha = 0.65f)
            drawRoundRect(
                color = incColor,
                topLeft = Offset(groupLeft, topPad + chartH - incH),
                size = Size(barW, incH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )

            val spRatio = (pt.spent / yMax).toFloat().coerceIn(0f, 1f)
            val spH = if (pt.spent > 0.0) max(spRatio * chartH, 6.dp.toPx()) else minDotH
            val spColor = when {
                pt.spent > 0.0 && pt.isCurrent -> InsightsPalette.BarFill
                pt.spent > 0.0 -> Color(0xFF4B5563)
                else -> InsightsPalette.NetMutedBar
            }
            drawRoundRect(
                color = spColor,
                topLeft = Offset(groupLeft + barW + gap, topPad + chartH - spH),
                size = Size(barW, spH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )

            val lblStyle = TextStyle(
                fontSize = if (compactMode) 9.sp else 10.5.sp,
                fontWeight = if (pt.isCurrent) FontWeight.Bold else FontWeight.Medium,
                color = if (pt.isCurrent) InsightsPalette.PrimaryText else InsightsPalette.SecondaryText
            )
            val measured = textMeasurer.measure(pt.label, lblStyle)
            val lblX = (idx * slotW + slotW / 2f - measured.size.width / 2f)
                .coerceIn(0f, (w - measured.size.width).coerceAtLeast(0f))
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(lblX, topPad + chartH + 6.dp.toPx())
            )
        }
    }
}

@Composable
fun SegmentedCategoryBar(
    categories: List<CategoryBreakdownItem>,
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty()) return

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val w = size.width
        val h = size.height
        val gap = 3.dp.toPx()
        val totalGaps = gap * (categories.size - 1).coerceAtLeast(0)
        val availW = (w - totalGaps).coerceAtLeast(1f)
        val totalAmount = categories.sumOf { it.amount }.coerceAtLeast(0.01)

        var cursorX = 0f
        categories.forEachIndexed { idx, item ->
            val rawW = ((item.amount / totalAmount) * availW).toFloat()
            val segW = if (idx == categories.lastIndex) {
                (w - cursorX).coerceAtLeast(4.dp.toPx())
            } else {
                rawW.coerceAtLeast(4.dp.toPx())
            }
            if (cursorX < w) {
                drawRoundRect(
                    color = item.color,
                    topLeft = Offset(cursorX, 0f),
                    size = Size(segW.coerceAtMost(w - cursorX), h),
                    cornerRadius = CornerRadius(h / 2f, h / 2f)
                )
            }
            cursorX += segW + gap
        }
    }
}

@Composable
fun CategoriesHalfCircleArc(
    categories: List<CategoryBreakdownItem>,
    totalSpent: Double,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    modifier: Modifier = Modifier
) {
    val totalStr = if (isPrivacyMode) {
        "••••"
    } else {
        String.format(Locale.getDefault(), "%,.2f", totalSpent)
    }
    val countLabel = if (categories.size == 1) {
        stringResource(R.string.insights_category_count_singular)
    } else {
        stringResource(R.string.insights_category_count_plural, categories.size)
    }

    Box(
        modifier = modifier.size(210.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            val strokePx = 18.dp.toPx()
            val startAngle = 140f
            val totalSweep = 260f

            if (categories.isEmpty() || totalSpent <= 0.0) {
                drawArc(
                    color = InsightsPalette.BarTrack,
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            } else if (categories.size == 1) {
                drawArc(
                    color = categories.first().color,
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            } else {
                val gapDeg = 6f
                val usableSweep = (totalSweep - gapDeg * (categories.size - 1)).coerceAtLeast(40f)
                val totalAmount = categories.sumOf { it.amount }.coerceAtLeast(0.01)
                var currentStart = startAngle
                categories.forEach { cat ->
                    val segSweep = ((cat.amount / totalAmount) * usableSweep).toFloat().coerceAtLeast(4f)
                    drawArc(
                        color = cat.color,
                        startAngle = currentStart,
                        sweepAngle = segSweep,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    currentStart += segSweep + gapDeg
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 10.dp)
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = InsightsPalette.CurrencyMuted, fontSize = 20.sp, fontWeight = FontWeight.Bold)) {
                        append(currencySymbol)
                    }
                    withStyle(SpanStyle(color = InsightsPalette.PrimaryText, fontSize = 26.sp, fontWeight = FontWeight.Bold)) {
                        append(totalStr)
                    }
                },
                maxLines = 1
            )
            Text(
                text = countLabel,
                color = InsightsPalette.SecondaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
