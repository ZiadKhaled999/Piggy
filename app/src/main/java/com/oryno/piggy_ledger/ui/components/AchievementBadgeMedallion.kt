package com.oryno.piggy_ledger.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.data.AchievementBadgeState
import com.oryno.piggy_ledger.data.AchievementGlyph
import com.oryno.piggy_ledger.data.AchievementTone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class BadgeTonePalette(
    val top: Color,
    val bottom: Color,
    val rim: Color,
    val metalDark: Color,
    val metalLight: Color,
    val softBg: Color,
    val ink: Color,
    val coreHighlight: Color
)

fun AchievementTone.palette(): BadgeTonePalette = when (this) {
    AchievementTone.FLAME -> BadgeTonePalette(
        top = Color(0xFFFF8F4C),
        bottom = Color(0xFFF03E00),
        rim = Color(0xFFFFCCA8),
        metalDark = Color(0xFFC23200),
        metalLight = Color(0xFFFFEAD9),
        softBg = Color(0xFFFFF3EB),
        ink = Color(0xFFC2410C),
        coreHighlight = Color(0xFFFFDF80)
    )
    AchievementTone.ROSE -> BadgeTonePalette(
        top = Color(0xFFFB6F8C),
        bottom = Color(0xFFCF1543),
        rim = Color(0xFFFEC8D3),
        metalDark = Color(0xFF9F1239),
        metalLight = Color(0xFFFFE4EA),
        softBg = Color(0xFFFFF1F4),
        ink = Color(0xFFBE123C),
        coreHighlight = Color(0xFFFFDBE3)
    )
    AchievementTone.EMERALD -> BadgeTonePalette(
        top = Color(0xFF34D399),
        bottom = Color(0xFF047857),
        rim = Color(0xFFA7F3D0),
        metalDark = Color(0xFF065F46),
        metalLight = Color(0xFFD1FAE5),
        softBg = Color(0xFFECFDF5),
        ink = Color(0xFF047857),
        coreHighlight = Color(0xFFC7FCE2)
    )
    AchievementTone.INDIGO -> BadgeTonePalette(
        top = Color(0xFF818CF8),
        bottom = Color(0xFF4338CA),
        rim = Color(0xFFC7D2FE),
        metalDark = Color(0xFF312E81),
        metalLight = Color(0xFFE0E7FF),
        softBg = Color(0xFFEEF2FF),
        ink = Color(0xFF3730A3),
        coreHighlight = Color(0xFFE0E7FF)
    )
    AchievementTone.AMBER -> BadgeTonePalette(
        top = Color(0xFFFCD34D),
        bottom = Color(0xFFB45309),
        rim = Color(0xFFFDE68A),
        metalDark = Color(0xFF92400E),
        metalLight = Color(0xFFFEF3C7),
        softBg = Color(0xFFFFFBEB),
        ink = Color(0xFFB45309),
        coreHighlight = Color(0xFFFFFBEB)
    )
    AchievementTone.SKY -> BadgeTonePalette(
        top = Color(0xFF38BDF8),
        bottom = Color(0xFF0369A1),
        rim = Color(0xFFBAE6FD),
        metalDark = Color(0xFF0C4A6E),
        metalLight = Color(0xFFE0F2FE),
        softBg = Color(0xFFF0F9FF),
        ink = Color(0xFF0369A1),
        coreHighlight = Color(0xFFE0F2FE)
    )
}

/**
 * Precision-crafted multi-layered metallic enamel badge medallion.
 * Each achievement category uses its own bespoke silhouette & hand-drawn vector crest
 * (star-rosette for streaks, faceted hexagon/octagon for goals, heraldic shield for payoffs,
 * milled coin for accounts, beveled kite shield for spending) with engraved detail rings,
 * specular glass sheen, and brushed-slate locked state.
 */
@Composable
fun AchievementBadgeMedallion(
    badge: AchievementBadgeState,
    size: Dp = 68.dp,
    modifier: Modifier = Modifier
) {
    val palette = badge.definition.tone.palette()
    val unlocked = badge.isUnlocked
    val isMysteryLocked = badge.definition.isSurprise && !unlocked
    val glyph = badge.definition.glyph
    val tier = badge.definition.tierLabel

    val rimLight = when {
        unlocked -> palette.metalLight
        isMysteryLocked -> Color(0xFFF7F5FF)
        else -> Color(0xFFF1F5F9)
    }
    val rimDark = when {
        unlocked -> palette.metalDark
        isMysteryLocked -> Color(0xFFD0C7F2)
        else -> Color(0xFFCBD5E1)
    }
    val enamelTop = when {
        unlocked -> palette.top
        isMysteryLocked -> Color(0xFFF0EBFF)
        else -> Color(0xFFE8EDF3)
    }
    val enamelBottom = when {
        unlocked -> palette.bottom
        isMysteryLocked -> Color(0xFFDFD7FC)
        else -> Color(0xFFD5DCE6)
    }
    val emblemPrimary = when {
        unlocked -> Color.White
        isMysteryLocked -> Color(0xFF7C3AED).copy(alpha = 0.72f)
        else -> Color(0xFF94A3B8)
    }
    val emblemAccent = when {
        unlocked -> palette.coreHighlight
        isMysteryLocked -> Color(0xFFA78BFA).copy(alpha = 0.75f)
        else -> Color(0xFFAEB9C9)
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val d = minOf(w, h)

            // 1. Subtle ground glow / shadow anchor
            drawCircle(
                brush = Brush.radialGradient(
                    colors = when {
                        unlocked -> listOf(
                            palette.bottom.copy(alpha = 0.24f),
                            palette.top.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                        isMysteryLocked -> listOf(
                            Color(0xFF8B5CF6).copy(alpha = 0.14f),
                            Color.Transparent
                        )
                        else -> listOf(
                            Color(0xFF0F172A).copy(alpha = 0.06f),
                            Color.Transparent
                        )
                    },
                    center = Offset(cx, cy + d * 0.05f),
                    radius = d * 0.50f
                ),
                radius = d * 0.50f,
                center = Offset(cx, cy + d * 0.05f)
            )

            // 2. Outer metallic silhouette path per badge type
            val outerPath = when (glyph) {
                AchievementGlyph.FLAME -> buildStarRosettePath(cx, cy, d * 0.44f, d * 0.395f, 12)
                AchievementGlyph.GOAL_TARGET,
                AchievementGlyph.GOAL_SPRINT -> buildRegularPolygonPath(cx, cy, d * 0.43f, sides = 6, cornerBias = 0.14f)
                AchievementGlyph.LOAN_PAYOFF,
                AchievementGlyph.SHIELD_BUDGET -> buildHeraldicShieldPath(cx, cy, d * 0.80f, d * 0.86f)
                AchievementGlyph.GIFT_INVITE -> buildStarRosettePath(cx, cy, d * 0.435f, d * 0.385f, 8)
                AchievementGlyph.WALLET_BANK,
                AchievementGlyph.LEDGER_SPARK -> Path().apply {
                    addOval(
                        androidx.compose.ui.geometry.Rect(
                            left = cx - d * 0.42f,
                            top = cy - d * 0.42f,
                            right = cx + d * 0.42f,
                            bottom = cy + d * 0.42f
                        )
                    )
                }
            }

            // Beveled outer metal frame
            drawPath(
                path = outerPath,
                brush = Brush.linearGradient(
                    colors = listOf(rimLight, enamelTop, rimDark),
                    start = Offset(cx - d * 0.35f, cy - d * 0.42f),
                    end = Offset(cx + d * 0.35f, cy + d * 0.44f)
                )
            )
            drawPath(
                path = outerPath,
                color = if (unlocked) rimDark.copy(alpha = 0.42f) else rimDark.copy(alpha = 0.48f),
                style = Stroke(width = d * 0.018f, join = StrokeJoin.Round, cap = StrokeCap.Round)
            )

            // 3. Recessed inner enamel face
            val innerScale = 0.83f
            val innerPath = when (glyph) {
                AchievementGlyph.FLAME -> buildStarRosettePath(cx, cy, d * 0.44f * innerScale, d * 0.395f * innerScale, 12)
                AchievementGlyph.GOAL_TARGET,
                AchievementGlyph.GOAL_SPRINT -> buildRegularPolygonPath(cx, cy, d * 0.43f * innerScale, sides = 6, cornerBias = 0.14f)
                AchievementGlyph.LOAN_PAYOFF,
                AchievementGlyph.SHIELD_BUDGET -> buildHeraldicShieldPath(cx, cy, d * 0.80f * innerScale, d * 0.86f * innerScale)
                AchievementGlyph.GIFT_INVITE -> buildStarRosettePath(cx, cy, d * 0.435f * innerScale, d * 0.385f * innerScale, 8)
                AchievementGlyph.WALLET_BANK,
                AchievementGlyph.LEDGER_SPARK -> Path().apply {
                    addOval(
                        androidx.compose.ui.geometry.Rect(
                            left = cx - d * 0.35f,
                            top = cy - d * 0.35f,
                            right = cx + d * 0.35f,
                            bottom = cy + d * 0.35f
                        )
                    )
                }
            }

            // Milled coin precision tick marks on circular medallions
            if (glyph == AchievementGlyph.WALLET_BANK || glyph == AchievementGlyph.LEDGER_SPARK) {
                val ticks = 28
                val rOuter = d * 0.402f
                val rInner = d * 0.368f
                val tickColor = if (unlocked) Color.White.copy(alpha = 0.55f) else Color(0xFF94A3B8).copy(alpha = 0.45f)
                for (i in 0 until ticks) {
                    val a = (i.toFloat() / ticks.toFloat()) * (2f * PI.toFloat())
                    drawLine(
                        color = tickColor,
                        start = Offset(cx + cos(a) * rInner, cy + sin(a) * rInner),
                        end = Offset(cx + cos(a) * rOuter, cy + sin(a) * rOuter),
                        strokeWidth = d * 0.012f,
                        cap = StrokeCap.Round
                    )
                }
            }

            drawPath(
                path = innerPath,
                brush = Brush.verticalGradient(
                    colors = listOf(enamelTop, enamelBottom),
                    startY = cy - d * 0.36f,
                    endY = cy + d * 0.38f
                )
            )

            // Crisp hairline engraved inner bezel
            drawPath(
                path = innerPath,
                color = if (unlocked) Color.White.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.72f),
                style = Stroke(width = d * 0.015f, join = StrokeJoin.Round)
            )

            // 4. Diagonal glass specular sheen clipped inside inner enamel
            clipPath(innerPath) {
                rotate(degrees = -28f, pivot = Offset(cx, cy)) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (unlocked) 0.28f else 0.36f),
                                Color.White.copy(alpha = 0.02f)
                            ),
                            startY = cy - d * 0.45f,
                            endY = cy - d * 0.04f
                        ),
                        topLeft = Offset(cx - d * 0.55f, cy - d * 0.48f),
                        size = Size(d * 1.1f, d * 0.44f)
                    )
                }
                // Subtle bottom-edge internal rim bounce light
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (unlocked) 0.20f else 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy + d * 0.30f),
                        radius = d * 0.28f
                    ),
                    radius = d * 0.28f,
                    center = Offset(cx, cy + d * 0.30f)
                )
            }

            // 5. Hand-crafted bespoke inner emblem (or mystery question crest when locked surprise)
            val emblemCenterY = if (glyph == AchievementGlyph.FLAME && tier != null && !isMysteryLocked) cy - d * 0.055f else cy
            val emblemScale = d * 0.36f

            if (isMysteryLocked) {
                drawMysterySurpriseCrest(
                    cx = cx,
                    cy = cy,
                    s = emblemScale,
                    primary = emblemPrimary,
                    accent = emblemAccent
                )
            } else {
                when (glyph) {
                    AchievementGlyph.FLAME -> drawPrecisionFlameCrest(
                        cx = cx,
                        cy = emblemCenterY,
                        s = emblemScale * 0.96f,
                        primary = emblemPrimary,
                        accent = emblemAccent
                    )
                    AchievementGlyph.GOAL_TARGET -> drawPrecisionTargetCrest(
                        cx = cx,
                        cy = cy,
                        s = emblemScale,
                        primary = emblemPrimary,
                        accent = emblemAccent
                    )
                    AchievementGlyph.GOAL_SPRINT -> drawPrecisionSprintBoltCrest(
                        cx = cx,
                        cy = cy,
                        s = emblemScale,
                        primary = emblemPrimary,
                        accent = emblemAccent
                    )
                    AchievementGlyph.LOAN_PAYOFF -> drawPrecisionPayoffCrest(
                        cx = cx,
                        cy = cy - d * 0.015f,
                        s = emblemScale,
                        primary = emblemPrimary,
                        accent = emblemAccent
                    )
                    AchievementGlyph.WALLET_BANK -> drawPrecisionBankCrest(
                        cx = cx,
                        cy = cy,
                        s = emblemScale,
                        primary = emblemPrimary,
                        accent = emblemAccent
                    )
                    AchievementGlyph.SHIELD_BUDGET -> drawPrecisionBudgetShieldCrest(
                        cx = cx,
                        cy = cy - d * 0.015f,
                        s = emblemScale,
                        primary = emblemPrimary,
                        accent = emblemAccent
                    )
                    AchievementGlyph.LEDGER_SPARK -> drawPrecisionSparkCrest(
                        cx = cx,
                        cy = cy,
                        s = emblemScale,
                        primary = emblemPrimary,
                        accent = emblemAccent
                    )
                    AchievementGlyph.GIFT_INVITE -> drawPrecisionGiftCrest(
                        cx = cx,
                        cy = cy,
                        s = emblemScale,
                        primary = emblemPrimary,
                        accent = emblemAccent
                    )
                }
            }
        }

        // Precision engraved day pill at the base of Streak badges (hidden on locked mystery badges)
        if (glyph == AchievementGlyph.FLAME && tier != null && !isMysteryLocked) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = (size * 0.03f))
                    .background(
                        color = if (unlocked) Color.White else Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(100.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = if (unlocked) palette.rim else Color(0xFFCBD5E1),
                        shape = RoundedCornerShape(100.dp)
                    )
                    .padding(horizontal = (size * 0.11f).coerceAtLeast(6.dp), vertical = 1.5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tier,
                    color = if (unlocked) palette.ink else Color(0xFF64748B),
                    fontSize = (size.value * 0.145f).coerceIn(8.5f, 15f).sp,
                    lineHeight = (size.value * 0.15f).coerceIn(9f, 16f).sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.2).sp
                )
            }
        }

        // Crisp indicator pin (sparkle for surprise mysteries, subtle lock for regular locked badges)
        if (!unlocked) {
            val pinSize = (size * 0.28f).coerceIn(17.dp, 28.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-1).dp)
                    .size(pinSize)
                    .background(
                        color = if (isMysteryLocked) Color(0xFFF5F3FF) else Color.White,
                        shape = CircleShape
                    )
                    .border(
                        width = 1.dp,
                        color = if (isMysteryLocked) Color(0xFFDDD6FE) else Color(0xFFE2E8F0),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isMysteryLocked) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (isMysteryLocked) Color(0xFF7C3AED) else Color(0xFF64748B),
                    modifier = Modifier.size(pinSize * 0.54f)
                )
            }
        }
    }
}

private fun buildStarRosettePath(cx: Float, cy: Float, outerR: Float, innerR: Float, points: Int): Path {
    val path = Path()
    val steps = points * 2
    for (i in 0 until steps) {
        val angle = (i.toFloat() / steps) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
        val r = if (i % 2 == 0) outerR else innerR
        val x = cx + cos(angle) * r
        val y = cy + sin(angle) * r
        if (i == 0) {
            path.moveTo(x, y)
        } else {
            val prevAngle = ((i - 1).toFloat() / steps) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
            val midAngle = (prevAngle + angle) / 2f
            val ctrlR = (outerR + innerR) * 0.525f
            path.quadraticTo(cx + cos(midAngle) * ctrlR, cy + sin(midAngle) * ctrlR, x, y)
        }
    }
    path.close()
    return path
}

private fun buildRegularPolygonPath(
    cx: Float,
    cy: Float,
    radius: Float,
    sides: Int,
    cornerBias: Float
): Path {
    val vertices = List(sides) { idx ->
        val angle = (idx.toFloat() / sides) * (2f * PI.toFloat()) - (PI.toFloat() / 2f)
        Offset(cx + cos(angle) * radius, cy + sin(angle) * radius)
    }
    val path = Path()
    for (i in vertices.indices) {
        val prev = vertices[(i - 1 + sides) % sides]
        val curr = vertices[i]
        val next = vertices[(i + 1) % sides]
        val start = Offset(
            curr.x + (prev.x - curr.x) * cornerBias,
            curr.y + (prev.y - curr.y) * cornerBias
        )
        val end = Offset(
            curr.x + (next.x - curr.x) * cornerBias,
            curr.y + (next.y - curr.y) * cornerBias
        )
        if (i == 0) path.moveTo(start.x, start.y) else path.lineTo(start.x, start.y)
        path.quadraticTo(curr.x, curr.y, end.x, end.y)
    }
    path.close()
    return path
}

private fun buildHeraldicShieldPath(cx: Float, cy: Float, width: Float, height: Float): Path {
    val halfW = width * 0.5f
    val top = cy - height * 0.48f
    val shoulderY = cy - height * 0.36f
    val midY = cy + height * 0.04f
    val tipY = cy + height * 0.50f
    return Path().apply {
        moveTo(cx, top)
        cubicTo(
            cx + halfW * 0.46f, top,
            cx + halfW * 0.78f, shoulderY,
            cx + halfW * 0.94f, shoulderY + height * 0.04f
        )
        lineTo(cx + halfW * 0.92f, midY)
        cubicTo(
            cx + halfW * 0.88f, cy + height * 0.28f,
            cx + halfW * 0.42f, cy + height * 0.40f,
            cx, tipY
        )
        cubicTo(
            cx - halfW * 0.42f, cy + height * 0.40f,
            cx - halfW * 0.88f, cy + height * 0.28f,
            cx - halfW * 0.92f, midY
        )
        lineTo(cx - halfW * 0.94f, shoulderY + height * 0.04f)
        cubicTo(
            cx - halfW * 0.78f, shoulderY,
            cx - halfW * 0.46f, top,
            cx, top
        )
        close()
    }
}

private fun DrawScope.drawPrecisionFlameCrest(cx: Float, cy: Float, s: Float, primary: Color, accent: Color) {
    val outer = Path().apply {
        moveTo(cx + s * 0.05f, cy - s * 0.62f)
        cubicTo(cx + s * 0.42f, cy - s * 0.24f, cx + s * 0.54f, cy + s * 0.05f, cx + s * 0.44f, cy + s * 0.32f)
        cubicTo(cx + s * 0.36f, cy + s * 0.54f, cx + s * 0.16f, cy + s * 0.62f, cx, cy + s * 0.62f)
        cubicTo(cx - s * 0.22f, cy + s * 0.62f, cx - s * 0.46f, cy + s * 0.46f, cx - s * 0.48f, cy + s * 0.18f)
        cubicTo(cx - s * 0.50f, cy - s * 0.08f, cx - s * 0.30f, cy - s * 0.28f, cx - s * 0.20f, cy - s * 0.34f)
        cubicTo(cx - s * 0.22f, cy - s * 0.18f, cx - s * 0.10f, cy - s * 0.14f, cx - s * 0.08f, cy - s * 0.28f)
        cubicTo(cx - s * 0.05f, cy - s * 0.44f, cx - s * 0.02f, cy - s * 0.54f, cx + s * 0.05f, cy - s * 0.62f)
        close()
    }
    drawPath(outer, color = primary)

    val core = Path().apply {
        moveTo(cx + s * 0.02f, cy - s * 0.08f)
        cubicTo(cx + s * 0.20f, cy + s * 0.08f, cx + s * 0.24f, cy + s * 0.28f, cx + s * 0.16f, cy + s * 0.42f)
        cubicTo(cx + s * 0.10f, cy + s * 0.52f, cx - s * 0.08f, cy + s * 0.52f, cx - s * 0.16f, cy + s * 0.40f)
        cubicTo(cx - s * 0.24f, cy + s * 0.26f, cx - s * 0.14f, cy + s * 0.06f, cx + s * 0.02f, cy - s * 0.08f)
        close()
    }
    drawPath(core, color = accent.copy(alpha = 0.88f))
}

private fun DrawScope.drawPrecisionTargetCrest(cx: Float, cy: Float, s: Float, primary: Color, accent: Color) {
    val strokeW = s * 0.11f
    drawCircle(color = primary, radius = s * 0.50f, center = Offset(cx, cy), style = Stroke(width = strokeW))
    drawCircle(color = accent.copy(alpha = 0.85f), radius = s * 0.28f, center = Offset(cx, cy), style = Stroke(width = strokeW * 0.8f))
    drawCircle(color = primary, radius = s * 0.11f, center = Offset(cx, cy))
    // Diagonal arrow shaft
    drawLine(
        color = primary,
        start = Offset(cx + s * 0.06f, cy - s * 0.06f),
        end = Offset(cx + s * 0.52f, cy - s * 0.52f),
        strokeWidth = strokeW * 0.72f,
        cap = StrokeCap.Round
    )
    // Arrow fletching
    drawLine(
        color = accent,
        start = Offset(cx + s * 0.36f, cy - s * 0.36f),
        end = Offset(cx + s * 0.36f, cy - s * 0.55f),
        strokeWidth = strokeW * 0.55f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = accent,
        start = Offset(cx + s * 0.36f, cy - s * 0.36f),
        end = Offset(cx + s * 0.55f, cy - s * 0.36f),
        strokeWidth = strokeW * 0.55f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawPrecisionSprintBoltCrest(cx: Float, cy: Float, s: Float, primary: Color, accent: Color) {
    val bolt = Path().apply {
        moveTo(cx + s * 0.12f, cy - s * 0.58f)
        lineTo(cx - s * 0.34f, cy + s * 0.04f)
        lineTo(cx + s * 0.02f, cy + s * 0.04f)
        lineTo(cx - s * 0.14f, cy + s * 0.58f)
        lineTo(cx + s * 0.34f, cy - s * 0.06f)
        lineTo(cx - s * 0.02f, cy - s * 0.06f)
        close()
    }
    drawPath(bolt, color = primary)
    drawLine(
        color = accent.copy(alpha = 0.85f),
        start = Offset(cx - s * 0.44f, cy - s * 0.24f),
        end = Offset(cx - s * 0.26f, cy - s * 0.24f),
        strokeWidth = s * 0.075f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = accent.copy(alpha = 0.85f),
        start = Offset(cx + s * 0.26f, cy + s * 0.22f),
        end = Offset(cx + s * 0.44f, cy + s * 0.22f),
        strokeWidth = s * 0.075f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawPrecisionPayoffCrest(cx: Float, cy: Float, s: Float, primary: Color, accent: Color) {
    val strokeW = s * 0.12f
    // Subtle laurel wings
    drawArc(
        color = accent.copy(alpha = 0.78f),
        startAngle = 128f,
        sweepAngle = 82f,
        useCenter = false,
        topLeft = Offset(cx - s * 0.56f, cy - s * 0.48f),
        size = Size(s * 1.12f, s * 0.96f),
        style = Stroke(width = s * 0.075f, cap = StrokeCap.Round)
    )
    drawArc(
        color = accent.copy(alpha = 0.78f),
        startAngle = -30f,
        sweepAngle = 82f,
        useCenter = false,
        topLeft = Offset(cx - s * 0.56f, cy - s * 0.48f),
        size = Size(s * 1.12f, s * 0.96f),
        style = Stroke(width = s * 0.075f, cap = StrokeCap.Round)
    )
    val check = Path().apply {
        moveTo(cx - s * 0.30f, cy + s * 0.02f)
        lineTo(cx - s * 0.08f, cy + s * 0.26f)
        lineTo(cx + s * 0.34f, cy - s * 0.24f)
    }
    drawPath(check, color = primary, style = Stroke(width = strokeW * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawPrecisionBankCrest(cx: Float, cy: Float, s: Float, primary: Color, accent: Color) {
    // Classical pediment triangle
    val roof = Path().apply {
        moveTo(cx, cy - s * 0.46f)
        lineTo(cx + s * 0.50f, cy - s * 0.16f)
        lineTo(cx - s * 0.50f, cy - s * 0.16f)
        close()
    }
    drawPath(roof, color = primary)
    drawCircle(color = accent, radius = s * 0.06f, center = Offset(cx, cy - s * 0.28f))

    // 3 architectural pillars
    val pillarW = s * 0.13f
    val pillarH = s * 0.42f
    val pillarTop = cy - s * 0.10f
    listOf(-0.30f, 0f, 0.30f).forEach { ox ->
        drawRoundRect(
            color = primary.copy(alpha = 0.95f),
            topLeft = Offset(cx + s * ox - pillarW / 2f, pillarTop),
            size = Size(pillarW, pillarH),
            cornerRadius = CornerRadius(s * 0.03f, s * 0.03f)
        )
    }
    // Base plinth
    drawRoundRect(
        color = primary,
        topLeft = Offset(cx - s * 0.50f, cy + s * 0.36f),
        size = Size(s * 1.00f, s * 0.12f),
        cornerRadius = CornerRadius(s * 0.04f, s * 0.04f)
    )
}

private fun DrawScope.drawPrecisionBudgetShieldCrest(cx: Float, cy: Float, s: Float, primary: Color, accent: Color) {
    val diamond = Path().apply {
        moveTo(cx, cy - s * 0.46f)
        lineTo(cx + s * 0.36f, cy)
        lineTo(cx, cy + s * 0.46f)
        lineTo(cx - s * 0.36f, cy)
        close()
    }
    drawPath(diamond, color = accent.copy(alpha = 0.35f))
    drawPath(diamond, color = primary, style = Stroke(width = s * 0.09f, join = StrokeJoin.Round))
    val star = Path().apply {
        moveTo(cx, cy - s * 0.26f)
        quadraticTo(cx, cy, cx + s * 0.24f, cy)
        quadraticTo(cx, cy, cx, cy + s * 0.26f)
        quadraticTo(cx, cy, cx - s * 0.24f, cy)
        quadraticTo(cx, cy, cx, cy - s * 0.26f)
        close()
    }
    drawPath(star, color = primary)
}

private fun DrawScope.drawPrecisionSparkCrest(cx: Float, cy: Float, s: Float, primary: Color, accent: Color) {
    val mainStar = Path().apply {
        moveTo(cx, cy - s * 0.54f)
        quadraticTo(cx, cy, cx + s * 0.48f, cy)
        quadraticTo(cx, cy, cx, cy + s * 0.54f)
        quadraticTo(cx, cy, cx - s * 0.48f, cy)
        quadraticTo(cx, cy, cx, cy - s * 0.54f)
        close()
    }
    drawPath(mainStar, color = primary)
    val miniStarX = cx + s * 0.34f
    val miniStarY = cy - s * 0.34f
    val mini = s * 0.17f
    val accentStar = Path().apply {
        moveTo(miniStarX, miniStarY - mini)
        quadraticTo(miniStarX, miniStarY, miniStarX + mini, miniStarY)
        quadraticTo(miniStarX, miniStarY, miniStarX, miniStarY + mini)
        quadraticTo(miniStarX, miniStarY, miniStarX - mini, miniStarY)
        quadraticTo(miniStarX, miniStarY, miniStarX, miniStarY - mini)
        close()
    }
    drawPath(accentStar, color = accent)
}

private fun DrawScope.drawPrecisionGiftCrest(cx: Float, cy: Float, s: Float, primary: Color, accent: Color) {
    val boxTop = cy - s * 0.12f
    val boxBottom = cy + s * 0.48f
    val boxLeft = cx - s * 0.42f
    val boxRight = cx + s * 0.42f
    // Gift box base
    drawRoundRect(
        color = primary.copy(alpha = 0.95f),
        topLeft = Offset(boxLeft, boxTop),
        size = Size(boxRight - boxLeft, boxBottom - boxTop),
        cornerRadius = CornerRadius(s * 0.10f, s * 0.10f)
    )
    // Gift lid bar
    drawRoundRect(
        color = primary,
        topLeft = Offset(cx - s * 0.48f, cy - s * 0.28f),
        size = Size(s * 0.96f, s * 0.19f),
        cornerRadius = CornerRadius(s * 0.08f, s * 0.08f)
    )
    // Center vertical ribbon
    drawRect(
        color = accent,
        topLeft = Offset(cx - s * 0.085f, cy - s * 0.28f),
        size = Size(s * 0.17f, boxBottom - (cy - s * 0.28f))
    )
    // Left & right ribbon bow loops
    val bowStroke = Stroke(width = s * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val leftBow = Path().apply {
        moveTo(cx, cy - s * 0.28f)
        cubicTo(cx - s * 0.10f, cy - s * 0.56f, cx - s * 0.44f, cy - s * 0.52f, cx - s * 0.32f, cy - s * 0.31f)
        cubicTo(cx - s * 0.24f, cy - s * 0.22f, cx - s * 0.08f, cy - s * 0.26f, cx, cy - s * 0.28f)
    }
    val rightBow = Path().apply {
        moveTo(cx, cy - s * 0.28f)
        cubicTo(cx + s * 0.10f, cy - s * 0.56f, cx + s * 0.44f, cy - s * 0.52f, cx + s * 0.32f, cy - s * 0.31f)
        cubicTo(cx + s * 0.24f, cy - s * 0.22f, cx + s * 0.08f, cy - s * 0.26f, cx, cy - s * 0.28f)
    }
    drawPath(leftBow, color = primary, style = bowStroke)
    drawPath(rightBow, color = primary, style = bowStroke)
}

private fun DrawScope.drawMysterySurpriseCrest(cx: Float, cy: Float, s: Float, primary: Color, accent: Color) {
    // Soft question-mark arc + dot with tiny twin sparkles
    val strokeW = s * 0.15f
    val qArc = Path().apply {
        moveTo(cx - s * 0.20f, cy - s * 0.22f)
        cubicTo(
            cx - s * 0.20f, cy - s * 0.52f,
            cx + s * 0.28f, cy - s * 0.52f,
            cx + s * 0.24f, cy - s * 0.18f
        )
        cubicTo(
            cx + s * 0.20f, cy - s * 0.02f,
            cx, cy + s * 0.02f,
            cx, cy + s * 0.18f
        )
    }
    drawPath(qArc, color = primary, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(color = primary, radius = strokeW * 0.58f, center = Offset(cx, cy + s * 0.40f))

    // Delicate sparkle star at top-right
    val sx = cx + s * 0.38f
    val sy = cy - s * 0.34f
    val sr = s * 0.14f
    val sparkle = Path().apply {
        moveTo(sx, sy - sr)
        quadraticTo(sx, sy, sx + sr, sy)
        quadraticTo(sx, sy, sx, sy + sr)
        quadraticTo(sx, sy, sx - sr, sy)
        quadraticTo(sx, sy, sx, sy - sr)
        close()
    }
    drawPath(sparkle, color = accent)
}
