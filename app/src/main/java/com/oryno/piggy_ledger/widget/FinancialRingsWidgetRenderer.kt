package com.oryno.piggy_ledger.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object FinancialRingsWidgetRenderer {

    private const val CARD_BG: Int = 0xFFFFFFFF.toInt()
    private const val CARD_BORDER: Int = 0xFFE2E8F0.toInt()
    private const val TRACK_BG: Int = 0xFFCBD5E1.toInt()
    private const val TRACK_TIP_TEXT: Int = 0xFF334155.toInt()
    private const val COLOR_YELLOW_INCOME: Int = 0xFFEAB308.toInt()
    private const val COLOR_GREEN_SAVINGS: Int = 0xFF16A34A.toInt()
    private const val COLOR_RED_SPENDING: Int = 0xFFF43F5E.toInt()
    private const val WHITE_DISC: Int = 0xFFFFFFFF.toInt()
    private const val DARK_TEXT: Int = 0xFF0F172A.toInt()
    private const val PRIMARY_TEXT: Int = 0xFF0F172A.toInt()
    private const val SECONDARY_TEXT: Int = 0xFF64748B.toInt()

    private const val MAX_BITMAP_BYTES: Long = 350_000L

    private data class MetricRowSpec(
        val iconKind: Int, // 0 = Income, 1 = Savings, 2 = Spending
        val accentColor: Int,
        val formattedAmount: String,
        val pct: Int,
        val showPct: Boolean,
        val label: String
    )

    internal data class VisibleArcSpan(
        val startAngleDeg: Float,
        val sweepAngleDeg: Float
    )

    fun render(
        snapshot: FinancialRingsSnapshot,
        widthPx: Int,
        heightPx: Int,
        density: Float,
        maxBitmapBytes: Long = MAX_BITMAP_BYTES
    ): Bitmap {
        val safeW = widthPx.coerceAtLeast(120)
        val safeH = heightPx.coerceAtLeast(64)
        val safeMaxBytes = maxBitmapBytes.coerceAtLeast(64_000L)

        val requestedBytes = safeW.toLong() * safeH.toLong() * 4L
        val scale = if (requestedBytes > safeMaxBytes) {
            sqrt(safeMaxBytes.toDouble() / requestedBytes.toDouble()).toFloat()
        } else {
            1f
        }

        val w = (safeW * scale).roundToInt().coerceAtLeast(96)
        val h = (safeH * scale).roundToInt().coerceAtLeast(52)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val effectiveDensity = density.coerceAtLeast(0.5f) * scale

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Rounded obsidian card clipped cleanly so concentric rings & white disc hug the edges seamlessly
        val cornerRadius = minOf(wf, hf) * 0.165f
        val cardRect = RectF(0f, 0f, wf, hf)
        val cardPath = Path().apply {
            addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW)
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = CARD_BG
        }
        canvas.drawPath(cardPath, bgPaint)

        canvas.save()
        canvas.clipPath(cardPath)

        // 2. Geometry for concentric rings & white date disc (bottom-right in LTR, bottom-left in RTL)
        val unit = minOf(hf, (wf * 0.50f) / 1.02f)
        val rWhite = unit * 0.255f
        val strokeW = unit * 0.112f
        val ringGap = unit * 0.022f

        val rInner = rWhite + unit * 0.032f + strokeW * 0.5f
        val rMiddle = rInner + strokeW + ringGap
        val rOuter = rMiddle + strokeW + ringGap

        val cx = if (snapshot.isRtl) {
            unit * 0.305f
        } else {
            wf - unit * 0.305f
        }
        val cy = hf - unit * 0.225f

        // 3. Draw 3 colored progress arcs + background track arcs + rounded tip pill numbers
        // Each ring's 0%..100% maps strictly to its visible arc span inside the card edges
        // Outer = Yellow (Income), Middle = Green (Savings), Inner = Red (Spending)
        drawProgressRing(
            canvas = canvas,
            cx = cx,
            cy = cy,
            radius = rOuter,
            strokeW = strokeW,
            cardWidth = wf,
            cardHeight = hf,
            cornerRadius = cornerRadius,
            pct = snapshot.incomePct,
            color = COLOR_YELLOW_INCOME,
            isRtl = snapshot.isRtl
        )
        drawProgressRing(
            canvas = canvas,
            cx = cx,
            cy = cy,
            radius = rMiddle,
            strokeW = strokeW,
            cardWidth = wf,
            cardHeight = hf,
            cornerRadius = cornerRadius,
            pct = snapshot.savingsPct,
            color = COLOR_GREEN_SAVINGS,
            isRtl = snapshot.isRtl
        )
        drawProgressRing(
            canvas = canvas,
            cx = cx,
            cy = cy,
            radius = rInner,
            strokeW = strokeW,
            cardWidth = wf,
            cardHeight = hf,
            cornerRadius = cornerRadius,
            pct = snapshot.spendingPct,
            color = COLOR_RED_SPENDING,
            isRtl = snapshot.isRtl
        )

        // 5. White date circle on bottom-right (or bottom-left in RTL)
        val discShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0x1A000000
        }
        canvas.drawCircle(cx, cy, rWhite + unit * 0.015f, discShadowPaint)

        val whiteDiscPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = WHITE_DISC
        }
        canvas.drawCircle(cx, cy, rWhite, whiteDiscPaint)

        val discBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (1f * effectiveDensity).coerceAtLeast(1f)
            color = CARD_BORDER
        }
        canvas.drawCircle(cx, cy, rWhite, discBorderPaint)

        drawDateInsideCircle(
            canvas = canvas,
            cx = cx,
            cy = cy,
            rWhite = rWhite,
            cardHeight = hf,
            dayNumber = snapshot.dayNumber,
            monthAbbrev = snapshot.monthAbbrev
        )

        // 6. Left-side 3 stacked metric rows (Right-side in RTL) — numbers only, no currency symbols or letters
        val rows = listOf(
            MetricRowSpec(
                iconKind = 0,
                accentColor = COLOR_YELLOW_INCOME,
                formattedAmount = if (snapshot.isPrivacyMode) "••••" else WidgetUtils.formatWidgetNumber(snapshot.incomeAmount),
                pct = snapshot.incomePct,
                showPct = kotlin.math.abs(snapshot.incomeAmount) > 0.0,
                label = snapshot.incomeLabel
            ),
            MetricRowSpec(
                iconKind = 1,
                accentColor = COLOR_GREEN_SAVINGS,
                formattedAmount = if (snapshot.isPrivacyMode) "••••" else WidgetUtils.formatWidgetNumber(snapshot.savingsAmount),
                pct = snapshot.savingsPct,
                showPct = kotlin.math.abs(snapshot.savingsAmount) > 0.0,
                label = snapshot.savingsLabel
            ),
            MetricRowSpec(
                iconKind = 2,
                accentColor = COLOR_RED_SPENDING,
                formattedAmount = if (snapshot.isPrivacyMode) "••••" else WidgetUtils.formatWidgetNumber(snapshot.spendingAmount),
                pct = snapshot.spendingPct,
                showPct = kotlin.math.abs(snapshot.spendingAmount) > 0.0,
                label = snapshot.spendingLabel
            )
        )

        val outerRingExtent = rOuter + strokeW * 0.5f
        val sidePad = (wf * 0.055f).coerceAtLeast(8f * effectiveDensity)
        val ringClearanceGap = (wf * 0.035f).coerceAtLeast(6f * effectiveDensity)
        val columnLeft: Float
        val columnRight: Float
        if (snapshot.isRtl) {
            val ringRightEdge = cx + outerRingExtent
            columnLeft = (ringRightEdge + ringClearanceGap).coerceAtMost((wf - sidePad - 24f).coerceAtLeast(sidePad))
            columnRight = wf - sidePad
        } else {
            val ringLeftEdge = cx - outerRingExtent
            columnLeft = sidePad
            columnRight = (ringLeftEdge - ringClearanceGap).coerceAtLeast(columnLeft + 24f)
        }

        drawMetricRowsColumn(
            canvas = canvas,
            rows = rows,
            colLeft = columnLeft,
            colRight = columnRight,
            cardHeight = hf,
            effectiveDensity = effectiveDensity,
            isRtl = snapshot.isRtl
        )

        canvas.restore()

        // 7. Subtle outer hairline stroke
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (0.9f * effectiveDensity).coerceAtLeast(1f)
            color = CARD_BORDER
        }
        val inset = borderPaint.strokeWidth * 0.5f
        canvas.drawRoundRect(
            inset,
            inset,
            wf - inset,
            hf - inset,
            cornerRadius,
            cornerRadius,
            borderPaint
        )

        return bitmap
    }

    internal fun computeVisibleArcSpan(
        cx: Float,
        cy: Float,
        radius: Float,
        strokeW: Float,
        cardWidth: Float,
        cardHeight: Float,
        cornerRadius: Float,
        isRtl: Boolean
    ): VisibleArcSpan {
        val margin = strokeW * 0.58f
        val stepDeg = 0.5f
        val totalSteps = 720
        val dir = if (!isRtl) 1f else -1f

        var inRun = false
        var runStartAngle = 0f
        var bestStartAngle = if (!isRtl) 160f else 20f
        var bestSweepAbs = 0f

        for (i in 0..totalSteps) {
            val angle = 90f + dir * (i * stepDeg)
            val rad = Math.toRadians(angle.toDouble())
            val x = cx + radius * cos(rad).toFloat()
            val y = cy + radius * sin(rad).toFloat()
            val inside = isPointInsideSafeRoundedCard(
                x = x,
                y = y,
                cardWidth = cardWidth,
                cardHeight = cardHeight,
                cornerRadius = cornerRadius,
                margin = margin
            )
            if (inside) {
                if (!inRun) {
                    inRun = true
                    runStartAngle = angle
                }
                val sweepAbs = kotlin.math.abs(angle - runStartAngle)
                if (sweepAbs > bestSweepAbs) {
                    bestSweepAbs = sweepAbs
                    bestStartAngle = runStartAngle
                }
            } else {
                inRun = false
            }
        }

        if (bestSweepAbs < 12f) {
            return VisibleArcSpan(
                startAngleDeg = if (!isRtl) 158f else 22f,
                sweepAngleDeg = if (!isRtl) 136f else -136f
            )
        }

        return VisibleArcSpan(
            startAngleDeg = bestStartAngle,
            sweepAngleDeg = dir * bestSweepAbs
        )
    }

    private fun isPointInsideSafeRoundedCard(
        x: Float,
        y: Float,
        cardWidth: Float,
        cardHeight: Float,
        cornerRadius: Float,
        margin: Float
    ): Boolean {
        if (x < margin || x > cardWidth - margin || y < margin || y > cardHeight - margin) {
            return false
        }
        val innerR = (cornerRadius - margin).coerceAtLeast(0f)
        val innerRSq = innerR * innerR
        if (x < cornerRadius && y < cornerRadius) {
            val dx = x - cornerRadius
            val dy = y - cornerRadius
            if (dx * dx + dy * dy > innerRSq) return false
        }
        if (x > cardWidth - cornerRadius && y < cornerRadius) {
            val dx = x - (cardWidth - cornerRadius)
            val dy = y - cornerRadius
            if (dx * dx + dy * dy > innerRSq) return false
        }
        if (x > cardWidth - cornerRadius && y > cardHeight - cornerRadius) {
            val dx = x - (cardWidth - cornerRadius)
            val dy = y - (cardHeight - cornerRadius)
            if (dx * dx + dy * dy > innerRSq) return false
        }
        if (x < cornerRadius && y > cardHeight - cornerRadius) {
            val dx = x - cornerRadius
            val dy = y - (cardHeight - cornerRadius)
            if (dx * dx + dy * dy > innerRSq) return false
        }
        return true
    }

    private fun drawProgressRing(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        strokeW: Float,
        cardWidth: Float,
        cardHeight: Float,
        cornerRadius: Float,
        pct: Int,
        color: Int,
        isRtl: Boolean
    ) {
        val clampedPct = pct.coerceIn(0, 100)
        val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

        val visibleSpan = computeVisibleArcSpan(
            cx = cx,
            cy = cy,
            radius = radius,
            strokeW = strokeW,
            cardWidth = cardWidth,
            cardHeight = cardHeight,
            cornerRadius = cornerRadius,
            isRtl = isRtl
        )

        val startAngle = visibleSpan.startAngleDeg
        val visibleSweep = visibleSpan.sweepAngleDeg
        val dir = if (!isRtl) 1f else -1f

        // Background track bleeds cleanly past clipped borders while 0%..100% progress fills only the visible span
        val trackBleed = 32f
        val trackStart = startAngle - dir * trackBleed
        val trackSweep = visibleSweep + dir * (trackBleed * 2f)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            this.color = TRACK_BG
        }
        canvas.drawArc(arcRect, trackStart, trackSweep, false, trackPaint)

        val fraction = clampedPct / 100f
        val progressSweep = visibleSweep * fraction
        val effectiveSweep = if (clampedPct > 0) {
            if (!isRtl) progressSweep.coerceAtLeast(0.5f) else progressSweep.coerceAtMost(-0.5f)
        } else {
            0f
        }

        if (effectiveSweep != 0f) {
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = Paint.Cap.ROUND
                this.color = color
            }
            canvas.drawArc(arcRect, startAngle, effectiveSweep, false, arcPaint)
        }

        // Rounded cap percentage number ("0".."100") centered at the progress tip inside visible bounds
        val tipAngle = startAngle + progressSweep
        val tipRad = Math.toRadians(tipAngle.toDouble())
        val tipX = cx + radius * cos(tipRad).toFloat()
        val tipY = cy + radius * sin(tipRad).toFloat()

        val label = clampedPct.toString()
        val tipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = if (clampedPct > 0) DARK_TEXT else TRACK_TIP_TEXT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = strokeW * if (label.length >= 3) 0.43f else 0.56f
        }
        while (tipTextPaint.measureText(label) > strokeW * 0.82f && tipTextPaint.textSize > 4f) {
            tipTextPaint.textSize *= 0.92f
        }
        val fm = tipTextPaint.fontMetrics
        val baseline = tipY - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(label, tipX, baseline, tipTextPaint)
    }

    private fun drawDateInsideCircle(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rWhite: Float,
        cardHeight: Float,
        dayNumber: String,
        monthAbbrev: String
    ) {
        // Because the white disc touches/slightly overflows bottom edge, center text inside visible disc area
        val visibleBottom = minOf(cy + rWhite, cardHeight - rWhite * 0.08f)
        val discCenterY = ((cy - rWhite) + visibleBottom) * 0.5f
        val availableWidth = rWhite * 1.56f

        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_TEXT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = rWhite * 0.78f
        }
        val monthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_TEXT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = rWhite * 0.36f
        }
        while (monthPaint.measureText(monthAbbrev) > availableWidth && monthPaint.textSize > rWhite * 0.20f) {
            monthPaint.textSize *= 0.9f
        }

        val dayFm = dayPaint.fontMetrics
        val monthFm = monthPaint.fontMetrics
        val dayHeight = -dayFm.ascent
        val monthHeight = -monthFm.ascent
        val gap = rWhite * 0.14f
        val totalH = dayHeight + gap + monthHeight

        val topY = discCenterY - totalH * 0.5f
        val dayBaseline = topY + dayHeight
        val monthBaseline = dayBaseline + gap + monthHeight

        canvas.drawText(dayNumber, cx, dayBaseline, dayPaint)
        canvas.drawText(monthAbbrev, cx, monthBaseline, monthPaint)
    }

    private fun drawMetricRowsColumn(
        canvas: Canvas,
        rows: List<MetricRowSpec>,
        colLeft: Float,
        colRight: Float,
        cardHeight: Float,
        effectiveDensity: Float,
        isRtl: Boolean
    ) {
        val availableWidth = (colRight - colLeft).coerceAtLeast(24f)
        val topPad = cardHeight * 0.11f
        val bottomPad = cardHeight * 0.11f
        val usableH = (cardHeight - topPad - bottomPad).coerceAtLeast(24f)
        val slotH = usableH / rows.size.toFloat()

        // Scale proportionally with BOTH height and available column width so tall/narrow or small cards stay balanced
        val responsiveSlot = minOf(slotH, availableWidth * 0.54f)
        val minIconR = 5f * effectiveDensity
        val maxIconR = minOf(cardHeight * 0.105f, availableWidth * 0.16f).coerceAtLeast(minIconR)
        val iconRadius = (responsiveSlot * 0.34f).coerceIn(minIconR, maxIconR)
        val iconGap = (iconRadius * 0.72f).coerceAtLeast(4f * effectiveDensity)
        val textMaxWidth = (availableWidth - iconRadius * 2f - iconGap).coerceAtLeast(16f)

        val minValueSize = (5.5f * effectiveDensity).coerceAtLeast(6f)
        val maxValueSize = (cardHeight * 0.135f).coerceAtLeast(minValueSize)
        val baseValueSize = (responsiveSlot * 0.42f).coerceIn(minValueSize, maxValueSize)

        val minLabelSize = (5f * effectiveDensity).coerceAtLeast(5.5f)
        val maxLabelSize = (cardHeight * 0.085f).coerceAtLeast(minLabelSize)
        val baseLabelSize = (responsiveSlot * 0.27f).coerceIn(minLabelSize, maxLabelSize)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PRIMARY_TEXT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = if (isRtl) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = if (isRtl) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SECONDARY_TEXT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = if (isRtl) Paint.Align.RIGHT else Paint.Align.LEFT
        }

        // Compute responsive per-row value font size (shrinks progressively on 5+, 6+, 7+ digit amounts and tight widths)
        val rowValueSizes = FloatArray(rows.size) { idx ->
            val row = rows[idx]
            val digitCount = row.formattedAmount.count { it.isDigit() }
            val lengthScale = when {
                digitCount <= 4 -> 1.00f
                digitCount == 5 -> 0.90f
                digitCount == 6 -> 0.80f
                digitCount == 7 -> 0.71f
                else -> 0.63f
            }
            var trialSize = (baseValueSize * lengthScale).coerceAtLeast(minValueSize)
            val pctText = "${row.pct}%"
            while (trialSize > minValueSize) {
                valuePaint.textSize = trialSize
                pctPaint.textSize = trialSize * 0.72f
                val totalW = if (row.showPct) {
                    val gapBetweenValueAndPct = trialSize * 0.30f
                    valuePaint.measureText(row.formattedAmount) +
                        gapBetweenValueAndPct +
                        pctPaint.measureText(pctText)
                } else {
                    valuePaint.measureText(row.formattedAmount)
                }
                if (totalW <= textMaxWidth) break
                trialSize *= 0.92f
            }
            trialSize.coerceAtLeast(minValueSize)
        }

        // Keep short numbers consistent with each other while allowing long 5-7+ figure rows to scale down cleanly
        val baselineShortSize = rowValueSizes.filterIndexed { i, _ ->
            rows[i].formattedAmount.count { it.isDigit() } <= 4
        }.minOrNull() ?: rowValueSizes.minOrNull() ?: baseValueSize

        for (i in rows.indices) {
            val row = rows[i]
            val rowCenterY = topPad + slotH * (i + 0.5f)
            val iconCx = if (isRtl) colRight - iconRadius else colLeft + iconRadius
            val textAnchorX = if (isRtl) {
                iconCx - iconRadius - iconGap
            } else {
                iconCx + iconRadius + iconGap
            }

            drawRowIcon(
                canvas = canvas,
                cx = iconCx,
                cy = rowCenterY,
                radius = iconRadius,
                iconKind = row.iconKind,
                accentColor = row.accentColor
            )

            val rowValSize = minOf(rowValueSizes[i], baselineShortSize)
            valuePaint.textSize = rowValSize
            pctPaint.textSize = rowValSize * 0.72f

            var rowLabelSize = baseLabelSize
            labelPaint.textSize = rowLabelSize
            while (labelPaint.measureText(row.label) > textMaxWidth && rowLabelSize > minLabelSize) {
                rowLabelSize *= 0.92f
                labelPaint.textSize = rowLabelSize
            }

            // Draw Value + inline colored percentage on top line, label below
            val valFm = valuePaint.fontMetrics
            val lblFm = labelPaint.fontMetrics
            val valH = -valFm.ascent
            val lblH = -lblFm.ascent
            val lineGap = minOf(slotH, responsiveSlot) * 0.09f
            val blockTop = rowCenterY - (valH + lineGap + lblH) * 0.5f
            val valBaseline = blockTop + valH
            val lblBaseline = valBaseline + lineGap + lblH

            canvas.drawText(row.formattedAmount, textAnchorX, valBaseline, valuePaint)

            if (row.showPct) {
                val amountWidth = valuePaint.measureText(row.formattedAmount)
                val pctOffset = rowValSize * 0.30f
                val pctX = if (isRtl) {
                    textAnchorX - amountWidth - pctOffset
                } else {
                    textAnchorX + amountWidth + pctOffset
                }
                pctPaint.color = row.accentColor
                canvas.drawText("${row.pct}%", pctX, valBaseline, pctPaint)
            }

            canvas.drawText(row.label, textAnchorX, lblBaseline, labelPaint)
        }
    }

    private fun drawRowIcon(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        iconKind: Int,
        accentColor: Int
    ) {
        // Subtle glowing circular backdrop matching reference widget icon style
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = (0x24 shl 24) or (accentColor and 0x00FFFFFF)
        }
        canvas.drawCircle(cx, cy, radius, bgPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (radius * 0.22f).coerceAtLeast(1.4f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = accentColor
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = accentColor
        }

        val r = radius * 0.52f
        when (iconKind) {
            0 -> {
                // Income (Yellow): clean upward-right trend arrow
                val path = Path().apply {
                    moveTo(cx - r * 0.72f, cy + r * 0.55f)
                    lineTo(cx + r * 0.55f, cy - r * 0.55f)
                    moveTo(cx - r * 0.10f, cy - r * 0.55f)
                    lineTo(cx + r * 0.55f, cy - r * 0.55f)
                    lineTo(cx + r * 0.55f, cy + r * 0.10f)
                }
                canvas.drawPath(path, strokePaint)
            }
            1 -> {
                // Savings (Green): crisp piggy/coin vault shield or double upward chevron + coin dot
                canvas.drawCircle(cx, cy, r * 0.78f, strokePaint)
                val inner = Path().apply {
                    moveTo(cx, cy - r * 0.36f)
                    lineTo(cx, cy + r * 0.36f)
                    moveTo(cx - r * 0.36f, cy)
                    lineTo(cx + r * 0.36f, cy)
                }
                canvas.drawPath(inner, strokePaint)
            }
            else -> {
                // Spending (Red): crisp downward-right spend flame/arrow
                val path = Path().apply {
                    moveTo(cx - r * 0.72f, cy - r * 0.55f)
                    lineTo(cx + r * 0.55f, cy + r * 0.55f)
                    moveTo(cx - r * 0.10f, cy + r * 0.55f)
                    lineTo(cx + r * 0.55f, cy + r * 0.55f)
                    lineTo(cx + r * 0.55f, cy - r * 0.10f)
                }
                canvas.drawPath(path, strokePaint)
                canvas.drawCircle(cx - r * 0.72f, cy - r * 0.55f, strokePaint.strokeWidth * 0.45f, fillPaint)
            }
        }
    }
}
