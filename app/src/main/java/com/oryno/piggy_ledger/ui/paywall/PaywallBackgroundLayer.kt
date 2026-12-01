package com.oryno.piggy_ledger.ui.paywall

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Layer 1: Full-bleed gradient backdrop behind the visual pager.
 * Crossfades colors smoothly between adjacent slides and shifts subtle patterns
 * in the opposite direction of the swipe for parallax depth.
 */
@Composable
fun PaywallBackgroundLayer(
    slides: List<PaywallSlideSpec>,
    currentPage: Int,
    currentPageOffsetFraction: Float,
    modifier: Modifier = Modifier
) {
    if (slides.isEmpty()) return

    val continuousPage = (currentPage + currentPageOffsetFraction)
        .coerceIn(0f, (slides.size - 1).toFloat())
    val lowerIndex = floor(continuousPage).toInt().coerceIn(0, slides.lastIndex)
    val upperIndex = (lowerIndex + 1).coerceIn(0, slides.lastIndex)
    val blend = (continuousPage - lowerIndex).coerceIn(0f, 1f)

    val fromBg = slides[lowerIndex].background
    val toBg = slides[upperIndex].background

    val startColor = lerp(fromBg.gradientStart, toBg.gradientStart, blend)
    val midColor = lerp(fromBg.gradientMid, toBg.gradientMid, blend)
    val endColor = lerp(fromBg.gradientEnd, toBg.gradientEnd, blend)

    Canvas(modifier = modifier.fillMaxSize()) {
        // Primary cohesive multi-stop diagonal gradient
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(startColor, midColor, endColor),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
        )

        // Subtle luminous top-center ambient glow behind the phone/floating stage
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.5f, size.height * 0.36f),
                radius = size.maxDimension * 0.55f
            ),
            radius = size.maxDimension * 0.55f,
            center = Offset(size.width * 0.5f, size.height * 0.36f)
        )

        val parallaxDistance = 56.dp.toPx()

        // Crossfade patterns and shift opposite to swipe direction (-fraction)
        val fromAlpha = 1f - blend
        if (fromAlpha > 0.02f) {
            val fromShiftX = -blend * parallaxDistance
            drawDecorativeShapes(seed = fromBg.decorativeSeed, alpha = fromAlpha, shiftX = fromShiftX * 0.65f)
            drawPatternLayer(pattern = fromBg.pattern, alpha = fromAlpha, shiftX = fromShiftX)
        }

        val toAlpha = blend
        if (upperIndex != lowerIndex && toAlpha > 0.02f) {
            val toShiftX = (1f - blend) * parallaxDistance
            drawDecorativeShapes(seed = toBg.decorativeSeed, alpha = toAlpha, shiftX = toShiftX * 0.65f)
            drawPatternLayer(pattern = toBg.pattern, alpha = toAlpha, shiftX = toShiftX)
        }
    }
}

private fun DrawScope.drawDecorativeShapes(
    seed: Int,
    alpha: Float,
    shiftX: Float
) {
    val w = size.width
    val h = size.height
    val phase = seed * 0.85f
    val circleColor = Color.White.copy(alpha = 0.08f * alpha)

    drawCircle(
        color = circleColor,
        radius = w * 0.22f,
        center = Offset(w * 0.14f + shiftX + sin(phase) * 14f, h * 0.18f)
    )
    drawCircle(
        color = circleColor,
        radius = w * 0.16f,
        center = Offset(w * 0.88f + shiftX * 1.2f, h * 0.28f + cos(phase) * 16f)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.06f * alpha),
        radius = w * 0.12f,
        center = Offset(w * 0.22f + shiftX * 0.8f, h * 0.78f)
    )
}

private fun DrawScope.drawPatternLayer(
    pattern: PaywallPattern,
    alpha: Float,
    shiftX: Float
) {
    if (pattern == PaywallPattern.NONE) return

    val w = size.width
    val h = size.height
    val points = listOf(
        Offset(0.10f, 0.14f),
        Offset(0.24f, 0.27f),
        Offset(0.12f, 0.48f),
        Offset(0.22f, 0.68f),
        Offset(0.86f, 0.16f),
        Offset(0.76f, 0.34f),
        Offset(0.89f, 0.54f),
        Offset(0.78f, 0.74f),
        Offset(0.48f, 0.10f),
        Offset(0.56f, 0.84f)
    )

    val tint = Color.White.copy(alpha = 0.14f * alpha)
    val softTint = Color.White.copy(alpha = 0.09f * alpha)

    points.forEachIndexed { idx, rel ->
        val center = Offset(w * rel.x + shiftX, h * rel.y)
        val itemSize = (10f + (idx % 3) * 4f).dp.toPx()
        val color = if (idx % 2 == 0) tint else softTint

        when (pattern) {
            PaywallPattern.STARS -> drawFourPointStar(center, itemSize * 0.65f, color)
            PaywallPattern.SPARKLES -> {
                drawFourPointStar(center, itemSize * 0.5f, color)
                drawCircle(color = color, radius = 2.dp.toPx(), center = center + Offset(itemSize * 0.65f, -itemSize * 0.45f))
            }
            PaywallPattern.GEARS -> drawGearOutline(center, itemSize * 0.55f, color, rotationDeg = idx * 22f)
            PaywallPattern.COINS -> drawCoinOutline(center, itemSize * 0.5f, color)
            PaywallPattern.CHART_GRID -> drawMiniChartGlyph(center, itemSize * 0.75f, color)
            PaywallPattern.NONE -> Unit
        }
    }
}

private fun DrawScope.drawFourPointStar(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.32f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawGearOutline(
    center: Offset,
    radius: Float,
    color: Color,
    rotationDeg: Float
) {
    rotate(degrees = rotationDeg, pivot = center) {
        drawCircle(
            color = color,
            radius = radius * 0.62f,
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawCircle(
            color = color,
            radius = radius * 0.24f,
            center = center
        )
        val teeth = 6
        for (i in 0 until teeth) {
            val angle = (2 * PI * i / teeth).toFloat()
            val start = Offset(
                center.x + cos(angle) * radius * 0.68f,
                center.y + sin(angle) * radius * 0.68f
            )
            val end = Offset(
                center.x + cos(angle) * radius * 0.95f,
                center.y + sin(angle) * radius * 0.95f
            )
            drawLine(
                color = color,
                start = start,
                end = end,
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawCoinOutline(center: Offset, radius: Float, color: Color) {
    drawCircle(
        color = color,
        radius = radius,
        center = center,
        style = Stroke(width = 1.6.dp.toPx())
    )
    drawCircle(
        color = color.copy(alpha = color.alpha * 0.7f),
        radius = radius * 0.58f,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )
}

private fun DrawScope.drawMiniChartGlyph(center: Offset, width: Float, color: Color) {
    val barW = width * 0.22f
    val heights = listOf(0.45f, 0.85f, 0.62f)
    heights.forEachIndexed { idx, hRatio ->
        val barH = width * hRatio
        val x = center.x - width * 0.45f + idx * (barW + width * 0.12f)
        val y = center.y + width * 0.4f - barH
        drawRoundRect(
            color = color,
            topLeft = Offset(x, y),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }
}
