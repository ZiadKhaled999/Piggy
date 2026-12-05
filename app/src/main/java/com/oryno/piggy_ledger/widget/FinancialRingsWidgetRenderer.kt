package com.oryno.piggy_ledger.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object FinancialRingsWidgetRenderer {

    private const val CARD_BG: Int = 0xFF111214.toInt()
    private const val CARD_BORDER: Int = 0xFF232429.toInt()
    private const val TRACK_BG: Int = 0xFF1D1F24.toInt()
    private const val COLOR_YELLOW_INCOME: Int = 0xFFFACC15.toInt()
    private const val COLOR_GREEN_SAVINGS: Int = 0xFF4ADE80.toInt()
    private const val COLOR_RED_SPENDING: Int = 0xFFF43F5E.toInt()
    private const val WHITE_DISC: Int = 0xFFFFFFFF.toInt()
    private const val DARK_TEXT: Int = 0xFF111214.toInt()
    private const val PRIMARY_TEXT: Int = 0xFFF5F5F7.toInt()
    private const val SECONDARY_TEXT: Int = 0xFF8E929B.toInt()

    private const val MAX_BITMAP_BYTES: Long = 350_000L

    private data class MetricRowSpec(
        val iconKind: Int, // 0 = Income, 1 = Savings, 2 = Spending
        val accentColor: Int,
        val formattedAmount: String,
        val pct: Int,
        val label: String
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
        // Outer = Yellow (Income), Middle = Green (Savings), Inner = Red (Spending)
        drawProgressRing(
            canvas = canvas,
            cx = cx,
            cy = cy,
            radius = rOuter,
            strokeW = strokeW,
            cardHeight = hf,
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
            cardHeight = hf,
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
            cardHeight = hf,
            pct = snapshot.spendingPct,
            color = COLOR_RED_SPENDING,
            isRtl = snapshot.isRtl
        )

        // 5. White date circle on bottom-right (or bottom-left in RTL)
        val discShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = 0x55000000
        }
        canvas.drawCircle(cx, cy, rWhite + unit * 0.015f, discShadowPaint)

        val whiteDiscPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = WHITE_DISC
        }
        canvas.drawCircle(cx, cy, rWhite, whiteDiscPaint)

        drawDateInsideCircle(
            canvas = canvas,
            cx = cx,
            cy = cy,
            rWhite = rWhite,
            cardHeight = hf,
            dayNumber = snapshot.dayNumber,
            monthAbbrev = snapshot.monthAbbrev
        )

        // 6. Left-side 3 stacked metric rows (Right-side in RTL)
        val rows = listOf(
            MetricRowSpec(
                iconKind = 0,
                accentColor = COLOR_YELLOW_INCOME,
                formattedAmount = if (snapshot.isPrivacyMode) "••••" else WidgetUtils.formatWidgetAmount(snapshot.incomeAmount, snapshot.currencySymbol),
                pct = snapshot.incomePct,
                label = snapshot.incomeLabel
            ),
            MetricRowSpec(
                iconKind = 1,
                accentColor = COLOR_GREEN_SAVINGS,
                formattedAmount = if (snapshot.isPrivacyMode) "••••" else WidgetUtils.formatWidgetAmount(snapshot.savingsAmount, snapshot.currencySymbol),
                pct = snapshot.savingsPct,
                label = snapshot.savingsLabel
            ),
            MetricRowSpec(
                iconKind = 2,
                accentColor = COLOR_RED_SPENDING,
                formattedAmount = if (snapshot.isPrivacyMode) "••••" else WidgetUtils.formatWidgetAmount(snapshot.spendingAmount, snapshot.currencySymbol),
                pct = snapshot.spendingPct,
                label = snapshot.spendingLabel
            )
        )

        val outerRingExtent = rOuter + strokeW * 0.5f
        val sidePad = (wf * 0.055f).coerceAtLeast(10f * effectiveDensity)
        val ringClearanceGap = wf * 0.03f
        val columnLeft: Float
        val columnRight: Float
        if (snapshot.isRtl) {
            val ringRightEdge = cx + outerRingExtent
            columnLeft = (ringRightEdge + ringClearanceGap).coerceAtMost(wf * 0.54f)
            columnRight = wf - sidePad
        } else {
            val ringLeftEdge = cx - outerRingExtent
            columnLeft = sidePad
            columnRight = (ringLeftEdge - ringClearanceGap).coerceAtLeast(wf * 0.46f)
        }

        drawMetricRowsColumn(
            canvas = canvas,
            rows = rows,
            colLeft = columnLeft,
            colRight = columnRight,
            cardHeight = hf,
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

    private fun drawProgressRing(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        strokeW: Float,
        cardHeight: Float,
        pct: Int,
        color: Int,
        isRtl: Boolean
    ) {
        val clampedPct = pct.coerceIn(0, 100)
        val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

        val startAngle = if (!isRtl) 122f else 58f
        val maxSweep = 232f
        val fraction = clampedPct / 100f
        val sweep = if (!isRtl) fraction * maxSweep else -fraction * maxSweep

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokeW
            this.color = TRACK_BG
        }
        canvas.drawArc(arcRect, startAngle, if (!isRtl) maxSweep else -maxSweep, false, trackPaint)

        val effectiveSweep = if (!isRtl) {
            sweep.coerceAtLeast(if (clampedPct > 0) 2f else 0f)
        } else {
            sweep.coerceAtMost(if (clampedPct > 0) -2f else 0f)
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

        // Draw rounded cap percentage number ("0".."100") centered inside the tip cap
        val tipAngle = startAngle + sweep
        val tipRad = Math.toRadians(tipAngle.toDouble())
        val tipX = cx + radius * cos(tipRad).toFloat()
        val tipY = cy + radius * sin(tipRad).toFloat()

        val label = clampedPct.toString()
        val tipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = DARK_TEXT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = strokeW * if (label.length >= 3) 0.43f else 0.56f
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
        isRtl: Boolean
    ) {
        val availableWidth = (colRight - colLeft).coerceAtLeast(40f)
        val topPad = cardHeight * 0.115f
        val bottomPad = cardHeight * 0.115f
        val usableH = (cardHeight - topPad - bottomPad).coerceAtLeast(24f)
        val slotH = usableH / rows.size.toFloat()

        val iconRadius = (slotH * 0.34f).coerceIn(7f, cardHeight * 0.105f)
        val iconGap = (iconRadius * 0.80f).coerceAtLeast(6f)
        val textMaxWidth = (availableWidth - iconRadius * 2f - iconGap).coerceAtLeast(24f)

        val baseValueSize = (slotH * 0.42f).coerceIn(10f, cardHeight * 0.135f)
        val baseLabelSize = (slotH * 0.27f).coerceIn(7.5f, cardHeight * 0.085f)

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
            textSize = baseLabelSize
        }

        // Compute uniform value font size across all 3 rows so the stack looks crisp & balanced
        var uniformValueSize = baseValueSize
        for (row in rows) {
            val pctText = "${row.pct}%"
            var trialSize = uniformValueSize
            while (trialSize > baseValueSize * 0.60f) {
                valuePaint.textSize = trialSize
                pctPaint.textSize = trialSize * 0.72f
                val gapBetweenValueAndPct = trialSize * 0.35f
                val totalW = valuePaint.measureText(row.formattedAmount) +
                    gapBetweenValueAndPct +
                    pctPaint.measureText(pctText)
                if (totalW <= textMaxWidth) break
                trialSize *= 0.92f
            }
            if (trialSize < uniformValueSize) {
                uniformValueSize = trialSize
            }
        }
        valuePaint.textSize = uniformValueSize
        pctPaint.textSize = uniformValueSize * 0.72f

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

            // Draw Value + inline colored percentage on top line, label below
            val valFm = valuePaint.fontMetrics
            val lblFm = labelPaint.fontMetrics
            val valH = -valFm.ascent
            val lblH = -lblFm.ascent
            val lineGap = slotH * 0.08f
            val blockTop = rowCenterY - (valH + lineGap + lblH) * 0.5f
            val valBaseline = blockTop + valH
            val lblBaseline = valBaseline + lineGap + lblH

            canvas.drawText(row.formattedAmount, textAnchorX, valBaseline, valuePaint)

            val amountWidth = valuePaint.measureText(row.formattedAmount)
            val pctOffset = uniformValueSize * 0.35f
            val pctX = if (isRtl) {
                textAnchorX - amountWidth - pctOffset
            } else {
                textAnchorX + amountWidth + pctOffset
            }
            pctPaint.color = row.accentColor
            canvas.drawText("${row.pct}%", pctX, valBaseline, pctPaint)

            // Truncate or shrink label cleanly if narrow
            while (labelPaint.measureText(row.label) > textMaxWidth && labelPaint.textSize > baseLabelSize * 0.65f) {
                labelPaint.textSize *= 0.92f
            }
            canvas.drawText(row.label, textAnchorX, lblBaseline, labelPaint)
            labelPaint.textSize = baseLabelSize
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
