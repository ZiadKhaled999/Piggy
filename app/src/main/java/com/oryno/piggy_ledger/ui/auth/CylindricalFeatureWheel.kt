package com.oryno.piggy_ledger.ui.auth

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class WheelFeatureKind {
    SPEND,
    SAVE,
    BUDGET,
    TRACK,
    INVEST,
    PLAN
}

private data class WheelFeatureItem(
    val id: String,
    @StringRes val labelRes: Int,
    val kind: WheelFeatureKind
)

private val WHEEL_FEATURES = listOf(
    WheelFeatureItem(id = "spend", labelRes = R.string.auth_wheel_spend, kind = WheelFeatureKind.SPEND),
    WheelFeatureItem(id = "save", labelRes = R.string.auth_wheel_save, kind = WheelFeatureKind.SAVE),
    WheelFeatureItem(id = "budget", labelRes = R.string.auth_wheel_budget, kind = WheelFeatureKind.BUDGET),
    WheelFeatureItem(id = "track", labelRes = R.string.auth_wheel_track, kind = WheelFeatureKind.TRACK),
    WheelFeatureItem(id = "invest", labelRes = R.string.auth_wheel_invest, kind = WheelFeatureKind.INVEST),
    WheelFeatureItem(id = "plan", labelRes = R.string.auth_wheel_plan, kind = WheelFeatureKind.PLAN)
)

/**
 * Cloned 3D Cylindrical Wheel Text & Icon Reveal anchored on the leading screen edge
 * (left in LTR, right in RTL) with touch drag/swipe, tap-to-focus, auto-advance,
 * vertical alpha edge-dissolve mask, C-arc horizontal reveal shift, and big 3D vector icons.
 */
@Composable
fun CylindricalFeatureWheel(
    modifier: Modifier = Modifier,
    isCompactWidth: Boolean = false,
    isCompactHeight: Boolean = false
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val dirSign = if (isRtl) -1f else 1f
    val a11yDescription = stringResource(R.string.auth_wheel_a11y)

    val stageHeight: Dp = if (isCompactHeight) 256.dp else 324.dp
    val edgePadding: Dp = if (isCompactWidth) 16.dp else 22.dp
    val iconSize: Dp = if (isCompactWidth || isCompactHeight) 52.dp else 64.dp
    val labelSize: TextUnit = if (isCompactWidth || isCompactHeight) 40.sp else 50.sp
    val radiusDp: Dp = if (isCompactHeight) 134.dp else 170.dp
    val maxIconShiftDp: Dp = iconSize + if (isCompactWidth || isCompactHeight) 16.dp else 18.dp
    val rowHeight: Dp = if (isCompactHeight) 84.dp else 98.dp

    val radiusPx = with(density) { radiusDp.toPx() }
    val maxIconShiftPx = with(density) { maxIconShiftDp.toPx() }
    val iconEnterOffsetPx = with(density) { (-16).dp.toPx() }
    val dragDivisorPx = with(density) { (if (isCompactHeight) 70.dp else 80.dp).toPx() }
    val perspectivePx = with(density) { 1140.dp.toPx() }

    val itemCount = WHEEL_FEATURES.size
    val autoPlayIntervalMs = 2200L
    val angleStep = 0.48f // Radians (~27.5 deg)

    var currentPos by remember { mutableFloatStateOf(0f) }
    var targetPos by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Frame-rate independent physics + auto-advance loop matching 60/120fps requestAnimationFrame
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                val dtMs = if (lastNanos == 0L) {
                    16.6667f
                } else {
                    ((frameNanos - lastNanos) / 1_000_000f).coerceIn(1f, 64f)
                }
                lastNanos = frameNanos

                val nowMs = System.currentTimeMillis()
                if (!isDragging && nowMs - lastInteractionMs > autoPlayIntervalMs) {
                    targetPos = targetPos.roundToInt().toFloat() - 1f
                    lastInteractionMs = nowMs
                }

                val baseStiffness = if (isDragging) 0.35f else 0.11f
                val frames = dtMs / 16.6667f
                val alpha = 1f - (1f - baseStiffness).pow(frames)
                currentPos += (targetPos - currentPos) * alpha
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(stageHeight)
            .semantics { contentDescription = a11yDescription }
            .testTag("auth_feature_wheel")
            .pointerInput(dragDivisorPx) {
                detectVerticalDragGestures(
                    onDragStart = {
                        isDragging = true
                        lastInteractionMs = System.currentTimeMillis()
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        targetPos -= dragAmount / dragDivisorPx
                        lastInteractionMs = System.currentTimeMillis()
                    },
                    onDragEnd = {
                        isDragging = false
                        targetPos = targetPos.roundToInt().toFloat()
                        lastInteractionMs = System.currentTimeMillis()
                    },
                    onDragCancel = {
                        isDragging = false
                        targetPos = targetPos.roundToInt().toFloat()
                        lastInteractionMs = System.currentTimeMillis()
                    }
                )
            }
            // Dissolves top and bottom edges smoothly into the underlying canvas (matching CSS mask-image)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                clip = false
            }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.14f to Color.Black.copy(alpha = 0.28f),
                            0.30f to Color.Black,
                            0.70f to Color.Black,
                            0.86f to Color.Black.copy(alpha = 0.28f),
                            1.00f to Color.Transparent
                        )
                    ),
                    blendMode = BlendMode.DstIn
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        WHEEL_FEATURES.forEachIndexed { idx, item ->
            val d = getShortestWrappedDelta(idx, currentPos, itemCount)
            val absD = abs(d)
            val isVisible = absD <= 1.75f

            val theta = d * angleStep
            val translateY = sin(theta) * radiusPx
            val translateZ = (cos(theta) - 1f) * radiusPx * 0.85f
            val rotateXDeg = -theta * (180f / PI.toFloat())
            val perspectiveScale = (perspectivePx / (perspectivePx - translateZ)).coerceIn(0.65f, 1.15f)

            val focus = focusCurve(absD)
            val arcX = focus * maxIconShiftPx * dirSign
            val rowScale = (0.93f + 0.07f * focus) * perspectiveScale
            val rowOpacity = if (isVisible) {
                (0.24f + 0.76f * focus.pow(1.25f)).coerceIn(0f, 1f)
            } else {
                0f
            }

            // Crisp luminous white at center fading to soft rose-tinted silver on adjacent slots over thermal aurora
            val rVal = (218f + (255f - 218f) * focus).roundToInt().coerceIn(0, 255)
            val gVal = (198f + (255f - 198f) * focus).roundToInt().coerceIn(0, 255)
            val bVal = (210f + (255f - 210f) * focus).roundToInt().coerceIn(0, 255)
            val labelColor = Color(rVal, gVal, bVal)

            val iconProgress = ((focus - 0.15f) / 0.85f).coerceIn(0f, 1f)
            val iconScale = 0.45f + 0.55f * iconProgress
            val iconX = (1f - iconProgress) * iconEnterOffsetPx * dirSign
            val iconAlpha = iconProgress.pow(1.4f).coerceIn(0f, 1f)

            val interactionSource = remember { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .padding(start = edgePadding, end = edgePadding)
                    .height(rowHeight)
                    .graphicsLayer {
                        translationY = translateY
                        rotationX = rotateXDeg
                        cameraDistance = 24f
                        scaleX = rowScale
                        scaleY = rowScale
                        alpha = rowOpacity
                        clip = false
                        transformOrigin = TransformOrigin(if (isRtl) 1f else 0f, 0.5f)
                    }
                    .then(
                        if (isVisible) {
                            Modifier.clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                if (abs(targetPos - currentPos) < 0.08f) {
                                    val snappedTarget = targetPos.roundToInt()
                                    val diff = getShortestWrappedDelta(idx, snappedTarget.toFloat(), itemCount)
                                    targetPos = snappedTarget + diff
                                    lastInteractionMs = System.currentTimeMillis()
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
                    .testTag("auth_wheel_item_${item.id}"),
                contentAlignment = Alignment.CenterStart
            ) {
                // Big 3D Gradient Vector Icon revealed at focal center
                WheelFeatureIcon(
                    kind = item.kind,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(iconSize)
                        .graphicsLayer {
                            translationX = iconX
                            scaleX = iconScale
                            scaleY = iconScale
                            alpha = iconAlpha
                            clip = false
                        }
                )

                // Word Typography sliding cleanly on the C-arc to open room for the icon
                Text(
                    text = stringResource(item.labelRes),
                    color = labelColor,
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = labelSize,
                        fontWeight = FontWeight.SemiBold,
                        // Negative tracking squeezes joined Arabic/Egyptian glyphs and clips the
                        // final letter, so keep natural spacing for RTL scripts.
                        letterSpacing = if (isRtl) 0.sp else (-0.85).sp,
                        lineHeight = labelSize * 1.25f,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.35f * focus),
                            offset = Offset(0f, 3f),
                            blurRadius = 10f
                        )
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .graphicsLayer {
                            translationX = arcX
                            clip = false
                        }
                )
            }
        }
    }
}

private fun getShortestWrappedDelta(
    itemIndex: Int,
    wheelPosition: Float,
    itemCount: Int
): Float {
    var delta = (itemIndex - wheelPosition) % itemCount
    while (delta > itemCount / 2f) delta -= itemCount
    while (delta < -itemCount / 2f) delta += itemCount
    return delta
}

private fun focusCurve(absD: Float): Float {
    val t = (1f - absD / 0.82f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

@Composable
private fun WheelFeatureIcon(
    kind: WheelFeatureKind,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val s = size.minDimension / 32f
        when (kind) {
            WheelFeatureKind.SPEND -> {
                val cardRect = Rect(3f * s, 6.5f * s, 29f * s, 25.5f * s)
                val cardPath = Path().apply {
                    addRoundRect(RoundRect(cardRect, CornerRadius(4.5f * s, 4.5f * s)))
                }
                drawPath(
                    path = cardPath,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF9B8AFB),
                            0.5f to Color(0xFF7A5AF8),
                            1.0f to Color(0xFF5925DC)
                        ),
                        start = Offset(3f * s, 6f * s),
                        end = Offset(29f * s, 26f * s)
                    )
                )
                clipPath(cardPath) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFE9D7FE).copy(alpha = 0.95f),
                                Color(0xFFD6BBFB).copy(alpha = 0.85f)
                            ),
                            start = Offset(3f * s, 11f * s),
                            end = Offset(29f * s, 14f * s)
                        ),
                        topLeft = Offset(3f * s, 10.5f * s),
                        size = Size(26f * s, 3.2f * s)
                    )
                }
                val starPath = Path().apply {
                    moveTo(8.5f * s, 17.5f * s)
                    lineTo(9.25f * s, 19.05f * s)
                    lineTo(10.95f * s, 19.3f * s)
                    lineTo(9.72f * s, 20.5f * s)
                    lineTo(10.01f * s, 22.2f * s)
                    lineTo(8.5f * s, 21.4f * s)
                    lineTo(6.99f * s, 22.2f * s)
                    lineTo(7.28f * s, 20.5f * s)
                    lineTo(6.05f * s, 19.3f * s)
                    lineTo(7.75f * s, 19.05f * s)
                    close()
                }
                drawPath(
                    path = starPath,
                    color = Color.White.copy(alpha = 0.95f)
                )
            }

            WheelFeatureKind.SAVE -> {
                val shieldPath = Path().apply {
                    moveTo(16f * s, 4.8f * s)
                    cubicTo(16f * s, 4.8f * s, 8.5f * s, 7.4f * s, 6.5f * s, 8.1f * s)
                    cubicTo(5.9f * s, 8.3f * s, 5.5f * s, 8.9f * s, 5.5f * s, 9.5f * s)
                    lineTo(5.5f * s, 15.6f * s)
                    cubicTo(5.5f * s, 21.6f * s, 10.1f * s, 25.8f * s, 15.4f * s, 27.3f * s)
                    cubicTo(15.8f * s, 27.4f * s, 16.2f * s, 27.4f * s, 16.6f * s, 27.3f * s)
                    cubicTo(21.9f * s, 25.8f * s, 26.5f * s, 21.6f * s, 26.5f * s, 15.6f * s)
                    lineTo(26.5f * s, 9.5f * s)
                    cubicTo(26.5f * s, 8.9f * s, 26.1f * s, 8.3f * s, 25.5f * s, 8.1f * s)
                    cubicTo(23.5f * s, 7.4f * s, 16f * s, 4.8f * s, 16f * s, 4.8f * s)
                    close()
                }
                drawPath(
                    path = shieldPath,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF36BFFA),
                            0.55f to Color(0xFF0BA5EC),
                            1.0f to Color(0xFF026AA2)
                        ),
                        start = Offset(6f * s, 5f * s),
                        end = Offset(26f * s, 27f * s)
                    )
                )
            }

            WheelFeatureKind.BUDGET -> {
                val mainPie = Path().apply {
                    moveTo(14.8f * s, 6.2f * s)
                    cubicTo(9.3f * s, 6.8f * s, 5f * s, 11.4f * s, 5f * s, 17f * s)
                    cubicTo(5f * s, 23f * s, 9.8f * s, 27.8f * s, 15.8f * s, 27.8f * s)
                    cubicTo(21.4f * s, 27.8f * s, 26f * s, 23.5f * s, 26.6f * s, 18f * s)
                    lineTo(16.2f * s, 18f * s)
                    cubicTo(15.4f * s, 18f * s, 14.8f * s, 17.4f * s, 14.8f * s, 16.6f * s)
                    lineTo(14.8f * s, 6.2f * s)
                    close()
                }
                drawPath(
                    path = mainPie,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFF9C66), Color(0xFFF04438)),
                        start = Offset(5f * s, 5f * s),
                        end = Offset(27f * s, 27f * s)
                    )
                )

                val slicePath = Path().apply {
                    moveTo(17.6f * s, 4.4f * s)
                    lineTo(17.6f * s, 14.4f * s)
                    lineTo(27.6f * s, 14.4f * s)
                    cubicTo(27.1f * s, 9.2f * s, 22.8f * s, 4.9f * s, 17.6f * s, 4.4f * s)
                    close()
                }
                drawPath(
                    path = slicePath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFFDB022), Color(0xFFF79009)),
                        start = Offset(16f * s, 4f * s),
                        end = Offset(28f * s, 16f * s)
                    )
                )
            }

            WheelFeatureKind.TRACK -> {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF53B1FD),
                            0.55f to Color(0xFF2E90FA),
                            1.0f to Color(0xFF1570EF)
                        ),
                        start = Offset(5f * s, 4f * s),
                        end = Offset(27f * s, 28f * s)
                    ),
                    topLeft = Offset(6f * s, 4.5f * s),
                    size = Size(20f * s, 23f * s),
                    cornerRadius = CornerRadius(4.5f * s, 4.5f * s)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.95f),
                    topLeft = Offset(10.5f * s, 10.5f * s),
                    size = Size(11f * s, 2.4f * s),
                    cornerRadius = CornerRadius(1.2f * s, 1.2f * s)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.80f),
                    topLeft = Offset(10.5f * s, 15.2f * s),
                    size = Size(8f * s, 2.4f * s),
                    cornerRadius = CornerRadius(1.2f * s, 1.2f * s)
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.65f),
                    topLeft = Offset(10.5f * s, 19.9f * s),
                    size = Size(5.5f * s, 2.4f * s),
                    cornerRadius = CornerRadius(1.2f * s, 1.2f * s)
                )
            }

            WheelFeatureKind.INVEST -> {
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF32D583), Color(0xFF039855)),
                        start = Offset(4f * s, 6f * s),
                        end = Offset(28f * s, 26f * s)
                    ),
                    topLeft = Offset(4.5f * s, 6.5f * s),
                    size = Size(23f * s, 19f * s),
                    cornerRadius = CornerRadius(5f * s, 5f * s)
                )
                val trendPath = Path().apply {
                    moveTo(9.5f * s, 19.5f * s)
                    lineTo(14f * s, 15f * s)
                    lineTo(17f * s, 18f * s)
                    lineTo(22.5f * s, 12.5f * s)
                }
                drawPath(
                    path = trendPath,
                    color = Color.White,
                    style = Stroke(
                        width = 2.4f * s,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                val arrowHead = Path().apply {
                    moveTo(18.5f * s, 12.5f * s)
                    lineTo(22.5f * s, 12.5f * s)
                    lineTo(22.5f * s, 16.5f * s)
                }
                drawPath(
                    path = arrowHead,
                    color = Color.White,
                    style = Stroke(
                        width = 2.4f * s,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            WheelFeatureKind.PLAN -> {
                drawCircle(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFFF670C7),
                            0.60f to Color(0xFFEE46BC),
                            1.0f to Color(0xFFC11574)
                        ),
                        start = Offset(5f * s, 5f * s),
                        end = Offset(27f * s, 27f * s)
                    ),
                    radius = 11.5f * s,
                    center = Offset(16f * s, 16f * s)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = 6.8f * s,
                    center = Offset(16f * s, 16f * s),
                    style = Stroke(width = 2.2f * s)
                )
                drawCircle(
                    color = Color.White,
                    radius = 2.6f * s,
                    center = Offset(16f * s, 16f * s)
                )
            }
        }
    }
}
