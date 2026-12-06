package com.oryno.piggy_ledger.ui.goals

import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.oryno.piggy_ledger.R
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val HOLD_DURATION_MS = 650f
private val HiveCanvasBackground = Color(0xFFF6F5F1)
private val HiveProgressPink = Color(0xFFF13B5D)
private val HiveBaseBorderTrack = Color(0x14141414)
private val HiveInkDark = Color(0xFF161B26)
private val HiveCompletedEmerald = Color(0xFF05A66B)

@Composable
fun HabitHiveCanvas(
    columns: List<HiveColumn>,
    isPrivacyMode: Boolean,
    holdToOpenToastText: String,
    topClearancePx: Float,
    bottomClearancePx: Float,
    onOpenGoal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val baseJakartaTypeface = remember(context) {
        try {
            ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
    }
    val mediumTypeface = remember(baseJakartaTypeface) {
        Typeface.create(baseJakartaTypeface, Typeface.BOLD)
    }
    val boldTypeface = remember(baseJakartaTypeface) {
        Typeface.create(baseJakartaTypeface, Typeface.BOLD)
    }

    val columnsState by rememberUpdatedState(columns)
    val onOpenGoalState by rememberUpdatedState(onOpenGoal)
    val privacyState by rememberUpdatedState(isPrivacyMode)
    val toastMsgState by rememberUpdatedState(holdToOpenToastText)
    val topClearanceState by rememberUpdatedState(topClearancePx)
    val bottomClearanceState by rememberUpdatedState(bottomClearancePx)

    val minColIdx = remember(columns) { columns.minOfOrNull { it.colIndex } ?: 0 }
    val maxColIdx = remember(columns) { columns.maxOfOrNull { it.colIndex } ?: 0 }
    // Allow panning so any column (including 1st left/right neighbor) can be centered smoothly
    val minColOffset = remember(maxColIdx) { min(0f, -(maxColIdx - 1).toFloat()) }
    val maxColOffset = remember(minColIdx) { max(0f, (-minColIdx).toFloat()) }
    val minRowOffset = remember(columns) {
        val maxHexCount = columns.maxOfOrNull { it.hexes.size } ?: 0
        min(0f, -(maxHexCount - 2).toFloat())
    }
    val minColOffsetState by rememberUpdatedState(minColOffset)
    val maxColOffsetState by rememberUpdatedState(maxColOffset)
    val minRowOffsetState by rememberUpdatedState(minRowOffset)

    // Real-time physics simulation state
    var colOffset by remember { mutableFloatStateOf(0f) }
    var targetColOffset by remember { mutableFloatStateOf(0f) }
    var velocityX by remember { mutableFloatStateOf(0f) }

    var rowOffset by remember { mutableFloatStateOf(0f) }
    var targetRowOffset by remember { mutableFloatStateOf(0f) }
    var velocityY by remember { mutableFloatStateOf(0f) }

    var isDragging by remember { mutableStateOf(false) }

    // Press & hold state
    var pressedGoalId by remember { mutableStateOf<String?>(null) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var holdStartMs by remember { mutableLongStateOf(0L) }

    // Short-tap coaching toast inside canvas
    var toastText by remember { mutableStateOf("") }
    var toastTimer by remember { mutableFloatStateOf(0f) }
    var toastAlpha by remember { mutableFloatStateOf(0f) }

    var canvasSize by remember { mutableStateOf(Size.Zero) }
    var deltaSeconds by remember { mutableFloatStateOf(0.016f) }

    val physicsByGoalId = remember { mutableMapOf<String, HivePhysicsState>() }
    val renderedHitboxes = remember { mutableListOf<RenderedHexHitbox>() }

    // Keep targets clamped whenever column list changes
    LaunchedEffect(minColOffset, maxColOffset, minRowOffset) {
        targetColOffset = targetColOffset.coerceIn(minColOffset, maxColOffset)
        colOffset = colOffset.coerceIn(minColOffset - 0.3f, maxColOffset + 0.3f)
        targetRowOffset = targetRowOffset.coerceIn(minRowOffset, 0f)
        rowOffset = rowOffset.coerceIn(minRowOffset - 0.3f, 0.3f)
    }

    // 60fps spring, liquid-glass wobble & press-and-hold loop
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (isActive) {
            val frameNanos = awaitFrame()
            if (lastNanos == 0L) {
                lastNanos = frameNanos
                continue
            }
            val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastNanos = frameNanos
            deltaSeconds = dt
            val nowMs = frameNanos / 1_000_000L

            if (!isDragging) {
                val stiffness = 135f
                val damping = 19f
                val forceX = (targetColOffset - colOffset) * stiffness
                velocityX = (velocityX + forceX * dt) * exp(-damping * dt)
                colOffset += velocityX * dt

                if (abs(targetColOffset - colOffset) < 0.0005f && abs(velocityX) < 0.001f) {
                    colOffset = targetColOffset
                    velocityX = 0f
                }

                val forceY = (targetRowOffset - rowOffset) * stiffness
                velocityY = (velocityY + forceY * dt) * exp(-damping * dt)
                rowOffset += velocityY * dt

                if (abs(targetRowOffset - rowOffset) < 0.0005f && abs(velocityY) < 0.001f) {
                    rowOffset = targetRowOffset
                    velocityY = 0f
                }
            }

            val currentPressedId = pressedGoalId
            if (currentPressedId != null) {
                val prog = ((nowMs - holdStartMs).toFloat() / HOLD_DURATION_MS).coerceIn(0f, 1f)
                holdProgress = prog
                if (prog >= 1f) {
                    pressedGoalId = null
                    holdProgress = 0f
                    isDragging = false
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenGoalState(currentPressedId)
                }
            }

            if (toastTimer > 0f) {
                toastTimer -= dt
                toastAlpha = min(1f, toastTimer * 3f)
            } else if (toastAlpha > 0f) {
                toastAlpha = max(0f, toastAlpha - dt * 3f)
            }
        }
    }

    val dragSlopPx = with(density) { 8.dp.toPx() }
    val densityScale = density.density
    val maxEffectiveWidthPx = with(density) { 460.dp.toPx() }
    val maxBaseRadiusPx = with(density) { 118.dp.toPx() }

    fun computeLayout(w: Float, h: Float): HiveLayoutMetrics {
        val effectiveW = min(w, maxEffectiveWidthPx)
        val availableH = (h - topClearanceState - bottomClearanceState).coerceAtLeast(with(density) { 180.dp.toPx() })
        val baseRadius = minOf(
            effectiveW * 0.255f,
            availableH / 4.85f,
            maxBaseRadiusPx
        )
        val colSpacing = baseRadius * 1.84f
        val rowSpacing = baseRadius * 1.98f
        val centerX = w * 0.5f
        val baseAnchorX = centerX - effectiveW * 0.145f
        val honeycombSpanY = baseRadius * 4.72f
        val extraVSpace = (availableH - honeycombSpanY).coerceAtLeast(0f)
        val topAnchorY = topClearanceState + baseRadius * 1.02f + extraVSpace * 0.34f
        return HiveLayoutMetrics(
            effectiveW = effectiveW,
            baseRadius = baseRadius,
            colSpacing = colSpacing,
            rowSpacing = rowSpacing,
            baseAnchorX = baseAnchorX,
            topAnchorY = topAnchorY
        )
    }

    val currPaint = remember {
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
        }
    }
    val numPaint = remember {
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            isFakeBoldText = true
        }
    }
    val titlePaint = remember {
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
        }
    }
    val subPaint = remember {
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
        }
    }
    val toastBgPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#161B26")
            style = Paint.Style.FILL
        }
    }
    val toastTextPaint = remember {
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                coroutineScope {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitPointerEvent()
                            val firstChange = down.changes.firstOrNull { it.pressed } ?: continue
                            val startPos = firstChange.position
                            val startOffsetCol = colOffset
                            val startOffsetRow = rowOffset
                            val tracker = VelocityTracker()
                            tracker.addPosition(firstChange.uptimeMillis, startPos)

                            val hitNode = renderedHitboxes.asReversed().firstOrNull { box ->
                                hypot(startPos.x - box.centerX, startPos.y - box.centerY) <= box.radius * 0.92f
                            }?.node

                            isDragging = true
                            velocityX = 0f
                            velocityY = 0f
                            var draggedFar = false
                            var openedViaHold = false

                            if (hitNode != null) {
                                pressedGoalId = hitNode.goalId
                                holdStartMs = System.nanoTime() / 1_000_000L
                                holdProgress = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }

                            var lastPos = startPos
                            var lastTimeMs = firstChange.uptimeMillis

                            // Wait for pointer moves or lift
                            while (true) {
                                val event = awaitPointerEvent()
                                val activeChange = event.changes.firstOrNull { it.id == firstChange.id }
                                    ?: event.changes.firstOrNull()

                                if (activeChange == null || !activeChange.pressed) {
                                    // Pointer released
                                    if (pressedGoalId == null && hitNode != null && !draggedFar) {
                                        openedViaHold = true
                                    }
                                    if (!draggedFar && hitNode != null && !openedViaHold && pressedGoalId != null) {
                                        // User tapped briefly without holding full 650ms
                                        toastText = toastMsgState
                                        toastTimer = 2.1f
                                        toastAlpha = 1f
                                    }
                                    isDragging = false
                                    pressedGoalId = null
                                    holdProgress = 0f

                                    val velPx = tracker.calculateVelocity()
                                    val layout = computeLayout(canvasSize.width, canvasSize.height)
                                    if (layout.colSpacing > 1f) {
                                        velocityX = velPx.x / layout.colSpacing
                                        velocityY = velPx.y / layout.rowSpacing
                                    }

                                    val projectedCol = colOffset + velocityX * 0.16f
                                    targetColOffset = projectedCol.roundToInt().toFloat()
                                        .coerceIn(minColOffsetState, maxColOffsetState)

                                    val projectedRow = rowOffset + velocityY * 0.14f
                                    val snappedRow = (projectedRow * 2f).roundToInt() / 2f
                                    targetRowOffset = snappedRow.coerceIn(minRowOffsetState, 0f)
                                    break
                                }

                                val pos = activeChange.position
                                val dx = pos.x - startPos.x
                                val dy = pos.y - startPos.y

                                if (hypot(dx, dy) > dragSlopPx) {
                                    draggedFar = true
                                    if (pressedGoalId != null) {
                                        pressedGoalId = null
                                        holdProgress = 0f
                                    }
                                }

                                if (draggedFar) {
                                    activeChange.consume()
                                    tracker.addPosition(activeChange.uptimeMillis, pos)

                                    val layout = computeLayout(canvasSize.width, canvasSize.height)
                                    val rawCol = startOffsetCol + dx / layout.colSpacing.coerceAtLeast(1f)
                                    colOffset = when {
                                        rawCol < minColOffsetState -> minColOffsetState + (rawCol - minColOffsetState) * 0.28f
                                        rawCol > maxColOffsetState -> maxColOffsetState + (rawCol - maxColOffsetState) * 0.28f
                                        else -> rawCol
                                    }

                                    val rawRow = startOffsetRow + dy / layout.rowSpacing.coerceAtLeast(1f)
                                    rowOffset = when {
                                        rawRow < minRowOffsetState -> minRowOffsetState + (rawRow - minRowOffsetState) * 0.28f
                                        rawRow > 0f -> rawRow * 0.28f
                                        else -> rawRow
                                    }

                                    val dtMove = ((activeChange.uptimeMillis - lastTimeMs).coerceAtLeast(8L)) / 1000f
                                    velocityX = ((pos.x - lastPos.x) / layout.colSpacing.coerceAtLeast(1f)) / dtMove
                                    velocityY = ((pos.y - lastPos.y) / layout.rowSpacing.coerceAtLeast(1f)) / dtMove
                                }

                                lastPos = pos
                                lastTimeMs = activeChange.uptimeMillis
                            }
                        }
                    }
                }
            }
    ) {
        canvasSize = size
        val w = size.width
        val h = size.height

        // Warm off-white alabaster tone (#F6F5F1)
        drawRect(color = HiveCanvasBackground, size = size)

        val layout = computeLayout(w, h)
        renderedHitboxes.clear()

        val viewportLeft = (w - layout.effectiveW) * 0.5f
        val viewportRight = viewportLeft + layout.effectiveW
        val margin = layout.baseRadius * 0.72f
        val dt = deltaSeconds

        for (col in columnsState) {
            val relativeCol = col.colIndex + colOffset
            val colX = layout.baseAnchorX + relativeCol * layout.colSpacing

            if (colX < -layout.baseRadius * 2.2f || colX > w + layout.baseRadius * 2.2f) {
                continue
            }

            var edgeVis = 1f
            if (colX < viewportLeft + margin) {
                edgeVis = ((colX - (viewportLeft - margin * 0.85f)) / (margin * 1.85f)).coerceAtLeast(0f)
            } else if (colX > viewportRight - margin) {
                edgeVis = (((viewportRight + margin * 0.85f) - colX) / (margin * 1.85f)).coerceAtLeast(0f)
            }

            col.hexes.forEachIndexed { rowIdx, hex ->
                val hexRadius = layout.baseRadius * hex.radiusScale
                val staggerVal = if (col.staggerDown) 0.5f else 0f
                val verticalOffset = (rowIdx + staggerVal + rowOffset) * layout.rowSpacing
                val heroLift = if (col.colIndex == 0 && rowIdx == 0) -layout.baseRadius * 0.05f else 0f
                val hexY = layout.topAnchorY + verticalOffset + heroLift

                if (hexY < -layout.baseRadius * 2.2f || hexY > h + layout.baseRadius * 2.2f) {
                    return@forEachIndexed
                }

                val isThisPressed = pressedGoalId == hex.goalId
                val curHold = if (isThisPressed) holdProgress else 0f

                val phys = physicsByGoalId.getOrPut(hex.goalId) {
                    HivePhysicsState(
                        visualProgress = hex.targetProgressRatio,
                        prevEdgeVis = edgeVis
                    )
                }

                // Detect crossing the liquid boundary (~0.52 visibility) to trigger elastic droplet release wobble
                val threshold = 0.52f
                if ((phys.prevEdgeVis < threshold && edgeVis >= threshold) ||
                    (phys.prevEdgeVis >= threshold && edgeVis < threshold)
                ) {
                    phys.wobbleAmp = min(0.11f, 0.045f + abs(velocityX) * 0.025f)
                    phys.wobblePhase = 0f
                }
                phys.prevEdgeVis = edgeVis

                if (phys.wobbleAmp > 0.0005f) {
                    phys.wobblePhase += dt * 22f
                    phys.wobbleAmp *= exp(-6.5f * dt)
                } else {
                    phys.wobbleAmp = 0f
                }

                phys.visualProgress += (hex.targetProgressRatio - phys.visualProgress) * 0.14f

                val boundaryProximity = sin(edgeVis.coerceIn(0f, 1f) * PI.toFloat())
                val activePull = min(1f, abs(velocityX) * 0.42f)
                val tension = boundaryProximity * (0.35f + 0.65f * activePull)

                val wobbleOffset = phys.wobbleAmp * sin(phys.wobblePhase)
                val stretchX = (1f + tension * 0.13f + wobbleOffset).coerceAtLeast(0.55f)
                val stretchY = (1f / sqrt(stretchX)) * (1f - tension * 0.02f)

                val edgeSide = if (colX < w * 0.5f) -1f else 1f
                val stickyLagX = edgeSide * tension * hexRadius * 0.16f

                val pressScale = if (isThisPressed) 1f - 0.045f * sin(curHold * PI.toFloat() * 0.5f) else 1f
                val drawR = hexRadius * pressScale
                val cornerR = drawR * 0.25f

                val cardAlpha = (0.28f + 0.72f * edgeVis).coerceIn(0.20f, 1f)
                val textAlpha = ((edgeVis - 0.30f) / 0.45f).coerceIn(0f, 1f)

                withTransform({
                    translate(left = colX + stickyLagX, top = hexY)
                    scale(scaleX = stretchX, scaleY = stretchY, pivot = Offset.Zero)
                }) {
                    val mainHexPath = buildRoundedHexagonPath(0f, 0f, drawR, cornerR)
                    val colorStops = hex.gradient.map { it.stop to it.color.copy(alpha = it.color.alpha * cardAlpha) }.toTypedArray()

                    drawPath(
                        path = mainHexPath,
                        brush = Brush.linearGradient(
                            colorStops = colorStops,
                            start = Offset(-drawR * 0.2f, -drawR * 0.85f),
                            end = Offset(drawR * 0.2f, drawR * 0.85f)
                        )
                    )

                    // iOS Liquid Glass specular refraction sheen & meniscus rim when under edge tension
                    if (tension > 0.04f) {
                        val sheenClipPath = buildRoundedHexagonPath(0f, 0f, drawR - 1f * densityScale, cornerR)
                        clipPath(sheenClipPath) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    0f to Color.White.copy(alpha = 0.42f * tension * cardAlpha),
                                    0.45f to Color.White.copy(alpha = 0.12f * tension * cardAlpha),
                                    1f to Color.Transparent,
                                    start = Offset(edgeSide * drawR, -drawR * 0.7f),
                                    end = Offset(-edgeSide * drawR * 0.6f, drawR * 0.7f)
                                ),
                                topLeft = Offset(-drawR * 1.2f, -drawR * 1.2f),
                                size = Size(drawR * 2.4f, drawR * 2.4f)
                            )
                        }

                        val meniscusPath = buildRoundedHexagonPath(0f, 0f, drawR - 1.2f * densityScale, cornerR)
                        drawPath(
                            path = meniscusPath,
                            color = Color.White.copy(alpha = 0.65f * tension * cardAlpha),
                            style = Stroke(width = 2.4f * densityScale)
                        )
                    }

                    // Subtle base border track around every hive
                    val trackRadius = drawR - 1.6f * densityScale
                    val trackPath = buildRoundedHexagonPath(0f, 0f, trackRadius, cornerR)
                    drawPath(
                        path = trackPath,
                        color = HiveBaseBorderTrack.copy(alpha = HiveBaseBorderTrack.alpha * cardAlpha),
                        style = Stroke(width = 3f * densityScale)
                    )

                    // Animated progress border
                    val effectiveProgress = if (privacyState) 0f else phys.visualProgress
                    if (effectiveProgress > 0.005f) {
                        buildHexBorderProgressPath(0f, 0f, trackRadius, cornerR, effectiveProgress)?.let { progPath ->
                            drawPath(
                                path = progPath,
                                color = HiveProgressPink.copy(alpha = 0.58f * cardAlpha),
                                style = Stroke(
                                    width = 3.5f * densityScale,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    // Press-and-hold border loading ring
                    if (isThisPressed && curHold > 0.02f) {
                        buildHexBorderProgressPath(0f, 0f, trackRadius, cornerR, curHold)?.let { holdPath ->
                            drawPath(
                                path = holdPath,
                                color = HiveProgressPink.copy(alpha = cardAlpha),
                                style = Stroke(
                                    width = 4.0f * densityScale,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    // Inner content: Completed checkmark hero OR Currency + Amount, Goal Title, Subtitle
                    val finalTextAlpha = cardAlpha * textAlpha
                    if (finalTextAlpha > 0.02f) {
                        val alphaInt = (finalTextAlpha * 255).toInt().coerceIn(0, 255)
                        val maxTextWidth = hexRadius * 1.48f
                        val canvasNative = drawContext.canvas.nativeCanvas

                        if (hex.isTargetCompleted) {
                            // Completed target hive: Emerald circle + white checkmark, title, "100% DONE"
                            val circleCenterY = -hexRadius * 0.19f
                            val circleR = hexRadius * 0.27f

                            drawCircle(
                                color = HiveCompletedEmerald.copy(alpha = finalTextAlpha),
                                radius = circleR,
                                center = Offset(0f, circleCenterY)
                            )

                            val checkPath = Path().apply {
                                moveTo(-circleR * 0.36f, circleCenterY + circleR * 0.04f)
                                lineTo(-circleR * 0.07f, circleCenterY + circleR * 0.30f)
                                lineTo(circleR * 0.37f, circleCenterY - circleR * 0.24f)
                            }
                            drawPath(
                                path = checkPath,
                                color = Color.White.copy(alpha = finalTextAlpha),
                                style = Stroke(
                                    width = circleR * 0.20f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )

                            val titleFontSizePx = max(11f * densityScale, hexRadius * 0.145f)
                            titlePaint.typeface = boldTypeface
                            titlePaint.textSize = titleFontSizePx
                            titlePaint.color = android.graphics.Color.argb(alphaInt, 34, 41, 56)
                            val ellipsizedTitle = TextUtils.ellipsize(
                                hex.title,
                                titlePaint,
                                maxTextWidth,
                                TextUtils.TruncateAt.END
                            ).toString()
                            val titleCenterOffset = -(titlePaint.descent() + titlePaint.ascent()) * 0.5f
                            canvasNative.drawText(
                                ellipsizedTitle,
                                0f,
                                hexRadius * 0.25f + titleCenterOffset,
                                titlePaint
                            )

                            val subFontSizePx = max(9.5f * densityScale, hexRadius * 0.12f)
                            subPaint.typeface = boldTypeface
                            subPaint.textSize = subFontSizePx
                            subPaint.color = android.graphics.Color.argb(
                                alphaInt,
                                (hex.subColor.red * 255).toInt(),
                                (hex.subColor.green * 255).toInt(),
                                (hex.subColor.blue * 255).toInt()
                            )
                            val ellipsizedSub = TextUtils.ellipsize(
                                hex.subtitle,
                                subPaint,
                                maxTextWidth,
                                TextUtils.TruncateAt.END
                            ).toString()
                            val subCenterOffset = -(subPaint.descent() + subPaint.ascent()) * 0.5f
                            canvasNative.drawText(
                                ellipsizedSub,
                                0f,
                                hexRadius * 0.43f + subCenterOffset,
                                subPaint
                            )
                        } else {
                            // Standard hive: Currency prefix + formatted saved amount, goal title, subtitle
                            val currencyText = hex.currencyCode
                            val countText = if (privacyState) "••••" else formatAmountShort(hex.savedAmount)
                            val digitFactor = when {
                                countText.length >= 7 -> 0.21f
                                countText.length >= 6 -> 0.245f
                                countText.length >= 5 -> 0.285f
                                else -> 0.325f
                            }
                            val numFontSizePx = max(14f * densityScale, hexRadius * digitFactor)
                            val currFontSizePx = max(9.5f * densityScale, numFontSizePx * 0.48f)

                            currPaint.typeface = mediumTypeface
                            currPaint.textSize = currFontSizePx
                            currPaint.color = android.graphics.Color.argb(
                                (alphaInt * 0.58f).toInt().coerceIn(0, 255),
                                22, 27, 38
                            )

                            numPaint.typeface = boldTypeface
                            numPaint.textSize = numFontSizePx
                            numPaint.color = android.graphics.Color.argb(alphaInt, 22, 27, 38)

                            val currWidth = currPaint.measureText(currencyText)
                            val numWidth = numPaint.measureText(countText)
                            val gap = max(4f * densityScale, hexRadius * 0.045f)
                            val totalRowW = currWidth + gap + numWidth
                            val rowStartX = -totalRowW * 0.5f
                            val rowY = -hexRadius * 0.20f

                            // Center baseline alignment manually for crisp typography inside hexagon
                            val currCenterOffset = -(currPaint.descent() + currPaint.ascent()) * 0.5f
                            val numCenterOffset = -(numPaint.descent() + numPaint.ascent()) * 0.5f

                            canvasNative.drawText(
                                currencyText,
                                rowStartX,
                                rowY + numFontSizePx * 0.08f + currCenterOffset,
                                currPaint
                            )
                            canvasNative.drawText(
                                countText,
                                rowStartX + currWidth + gap,
                                rowY + numCenterOffset,
                                numPaint
                            )

                            // Title (truncated cleanly if long so it stays inside the hexagon)
                            val titleFontSizePx = max(11f * densityScale, hexRadius * 0.145f)
                            titlePaint.typeface = boldTypeface
                            titlePaint.textSize = titleFontSizePx
                            titlePaint.color = android.graphics.Color.argb(alphaInt, 22, 27, 38)
                            val ellipsizedTitle = TextUtils.ellipsize(
                                hex.title,
                                titlePaint,
                                maxTextWidth,
                                TextUtils.TruncateAt.END
                            ).toString()
                            val titleCenterOffset = -(titlePaint.descent() + titlePaint.ascent()) * 0.5f
                            canvasNative.drawText(
                                ellipsizedTitle,
                                0f,
                                hexRadius * 0.12f + titleCenterOffset,
                                titlePaint
                            )

                            // Subtitle ("Open Savings" or "66% • EGP 50,000")
                            val subFontSizePx = max(9f * densityScale, hexRadius * 0.11f)
                            subPaint.typeface = mediumTypeface
                            subPaint.textSize = subFontSizePx
                            subPaint.color = android.graphics.Color.argb(
                                alphaInt,
                                (hex.subColor.red * 255).toInt(),
                                (hex.subColor.green * 255).toInt(),
                                (hex.subColor.blue * 255).toInt()
                            )
                            val displaySub = if (privacyState) hex.maskedSubtitle else hex.subtitle
                            val ellipsizedSub = TextUtils.ellipsize(
                                displaySub,
                                subPaint,
                                maxTextWidth,
                                TextUtils.TruncateAt.END
                            ).toString()
                            val subCenterOffset = -(subPaint.descent() + subPaint.ascent()) * 0.5f
                            canvasNative.drawText(
                                ellipsizedSub,
                                0f,
                                hexRadius * 0.295f + subCenterOffset,
                                subPaint
                            )
                        }
                    }
                }

                renderedHitboxes.add(
                    RenderedHexHitbox(
                        node = hex,
                        centerX = colX,
                        centerY = hexY,
                        radius = hexRadius
                    )
                )
            }
        }

        // Draw subtle coaching toast pill inside canvas when user taps briefly instead of holding
        if (toastAlpha > 0.01f && toastText.isNotBlank()) {
            val pillW = min(260f * densityScale, w - 48f * densityScale)
            val pillH = 34f * densityScale
            val px = (w - pillW) * 0.5f
            val py = topClearanceState + 6f * densityScale

            toastBgPaint.alpha = (toastAlpha * 255).toInt().coerceIn(0, 255)
            toastTextPaint.alpha = (toastAlpha * 255).toInt().coerceIn(0, 255)
            toastTextPaint.typeface = mediumTypeface
            toastTextPaint.textSize = 12f * densityScale

            val nativeCanvas = drawContext.canvas.nativeCanvas
            nativeCanvas.drawRoundRect(
                px, py, px + pillW, py + pillH,
                17f * densityScale, 17f * densityScale,
                toastBgPaint
            )
            val textOffset = -(toastTextPaint.descent() + toastTextPaint.ascent()) * 0.5f
            nativeCanvas.drawText(
                toastText,
                w * 0.5f,
                py + pillH * 0.5f + textOffset,
                toastTextPaint
            )
        }
    }
}
