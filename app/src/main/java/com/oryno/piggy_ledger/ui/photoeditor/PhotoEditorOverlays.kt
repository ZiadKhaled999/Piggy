package com.oryno.piggy_ledger.ui.photoeditor

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class CropDragHandle {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT_EDGE,
    RIGHT_EDGE,
    TOP_EDGE,
    BOTTOM_EDGE
}

/**
 * Interactive crop overlay featuring a light frosted pink-mist scrim,
 * 3x3 rule-of-thirds grid (plus 9x9 alignment grid while straightening),
 * optional circular profile avatar guide, and thick L-shaped corner brackets.
 */
@Composable
fun CropOverlayCanvas(
    cropBox: CropBoxRect,
    canvasSize: Size,
    lockedRatio: Float?,
    showCircleGuide: Boolean,
    showFineGrid: Boolean,
    onCropDragStart: () -> Unit,
    onCropBoxChanged: (CropBoxRect) -> Unit,
    onCropDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val cornerTouchRadius = with(density) { 30.dp.toPx() }
    val edgeTouchMargin = with(density) { 20.dp.toPx() }
    val minBoxSize = with(density) { 76.dp.toPx() }
    val stageMargin = with(density) { 16.dp.toPx() }

    var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }
    val currentCropBox by rememberUpdatedState(cropBox)
    val currentCanvasSize by rememberUpdatedState(canvasSize)
    val currentLockedRatio by rememberUpdatedState(lockedRatio)
    val currentOnCropDragStart by rememberUpdatedState(onCropDragStart)
    val currentOnCropBoxChanged by rememberUpdatedState(onCropBoxChanged)
    val currentOnCropDragEnd by rememberUpdatedState(onCropDragEnd)

    // Pre-allocated drawing objects reused every frame
    val scrimPath = remember { Path().apply { fillType = PathFillType.EvenOdd } }
    val cornerFadePath = remember { Path().apply { fillType = PathFillType.EvenOdd } }
    val bracketPath = remember { Path() }
    val scrimColor = remember { Color(0xFF0F172A).copy(alpha = 0.28f) }
    val cornerFadeColor = remember { Color(0xFF0F172A).copy(alpha = 0.26f) }
    val circleDashColor = remember { PinkPrimary.copy(alpha = 0.85f) }
    val gridShadowColor = remember { NavyDark.copy(alpha = 0.14f) }
    val frameShadowColor = remember { NavyDark.copy(alpha = 0.16f) }
    val frameWhiteColor = remember { Color.White.copy(alpha = 0.94f) }
    val edgeBarShadowColor = remember { NavyDark.copy(alpha = 0.22f) }
    val cornerShadowColor = remember { NavyDark.copy(alpha = 0.26f) }
    val dashStroke = remember(density) {
        Stroke(
            width = with(density) { 1.75.dp.toPx() },
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        )
    }
    val frameShadowStroke = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }) }
    val frameWhiteStroke = remember(density) { Stroke(width = with(density) { 1.25.dp.toPx() }) }
    val bracketStrokePx = with(density) { 4.2.dp.toPx() }
    val bracketShadowStroke = remember(bracketStrokePx) {
        Stroke(width = bracketStrokePx + 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
    val bracketMainStroke = remember(bracketStrokePx) {
        Stroke(width = bracketStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val cs = currentCanvasSize
                        if (cs.width <= 0f || cs.height <= 0f) return@detectDragGestures
                        val hit = hitTestCropHandle(
                            touch = startOffset,
                            box = currentCropBox,
                            cornerRadius = cornerTouchRadius,
                            edgeMargin = edgeTouchMargin
                        )
                        if (hit != CropDragHandle.NONE) {
                            activeHandle = hit
                            currentOnCropDragStart()
                        }
                    },
                    onDragEnd = {
                        if (activeHandle != CropDragHandle.NONE) {
                            activeHandle = CropDragHandle.NONE
                            currentOnCropDragEnd()
                        }
                    },
                    onDragCancel = {
                        if (activeHandle != CropDragHandle.NONE) {
                            activeHandle = CropDragHandle.NONE
                            currentOnCropDragEnd()
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (activeHandle == CropDragHandle.NONE) return@detectDragGestures
                        val cs = currentCanvasSize
                        if (cs.width <= 0f || cs.height <= 0f) return@detectDragGestures
                        change.consume()
                        val updated = resizeCropBox(
                            box = currentCropBox,
                            handle = activeHandle,
                            drag = dragAmount,
                            lockedRatio = currentLockedRatio,
                            minSize = minBoxSize,
                            minX = stageMargin,
                            minY = stageMargin,
                            maxX = (cs.width - stageMargin).coerceAtLeast(stageMargin + minBoxSize),
                            maxY = (cs.height - stageMargin).coerceAtLeast(stageMargin + minBoxSize)
                        )
                        currentOnCropBoxChanged(updated)
                    }
                )
            }
    ) {
        if (cropBox.width <= 1f || cropBox.height <= 1f) return@Canvas

        val cb = cropBox

        // Frosted pink-mist outer scrim using reused EvenOdd path
        scrimPath.reset()
        scrimPath.addRect(Rect(0f, 0f, size.width, size.height))
        scrimPath.addRect(Rect(cb.left, cb.top, cb.right, cb.bottom))
        drawPath(path = scrimPath, color = scrimColor, style = Fill)

        // Optional circular avatar preview ring inside the crop frame
        if (showCircleGuide) {
            val circleRadius = min(cb.width, cb.height) / 2f
            val circleCenter = Offset(cb.centerX, cb.centerY)
            cornerFadePath.reset()
            cornerFadePath.addRect(Rect(cb.left, cb.top, cb.right, cb.bottom))
            cornerFadePath.addOval(
                Rect(
                    circleCenter.x - circleRadius,
                    circleCenter.y - circleRadius,
                    circleCenter.x + circleRadius,
                    circleCenter.y + circleRadius
                )
            )
            drawPath(
                path = cornerFadePath,
                color = cornerFadeColor,
                style = Fill
            )
            drawCircle(
                color = circleDashColor,
                radius = circleRadius,
                center = circleCenter,
                style = dashStroke
            )
        }

        // Grid lines inside crop box
        val gridAlpha = if (showFineGrid || activeHandle != CropDragHandle.NONE) 0.65f else 0.35f
        val gridStroke = 1.dp.toPx()

        val divisions = if (showFineGrid) 9 else 3
        val stepW = cb.width / divisions
        val stepH = cb.height / divisions
        for (i in 1 until divisions) {
            val isMajorThird = !showFineGrid || i % 3 == 0
            val lineAlpha = if (isMajorThird) gridAlpha else 0.25f
            val lineColor = Color.White.copy(alpha = lineAlpha)
            val x = cb.left + stepW * i
            val y = cb.top + stepH * i
            drawLine(gridShadowColor, Offset(x, cb.top), Offset(x, cb.bottom), strokeWidth = gridStroke + 1f)
            drawLine(lineColor, Offset(x, cb.top), Offset(x, cb.bottom), strokeWidth = gridStroke)
            drawLine(gridShadowColor, Offset(cb.left, y), Offset(cb.right, y), strokeWidth = gridStroke + 1f)
            drawLine(lineColor, Offset(cb.left, y), Offset(cb.right, y), strokeWidth = gridStroke)
        }

        // Crisp border around crop frame
        val boxTopLeft = Offset(cb.left, cb.top)
        val boxSize = Size(cb.width, cb.height)
        drawRect(
            color = frameShadowColor,
            topLeft = boxTopLeft,
            size = boxSize,
            style = frameShadowStroke
        )
        drawRect(
            color = frameWhiteColor,
            topLeft = boxTopLeft,
            size = boxSize,
            style = frameWhiteStroke
        )

        // Side midpoint pill bars (zero list/pair allocation)
        val edgeBarLen = min(22.dp.toPx(), min(cb.width, cb.height) * 0.28f)
        val halfBar = edgeBarLen / 2f
        val edgeBarStroke = 3.2.dp.toPx()
        val edgeShadowStroke = edgeBarStroke + 2f
        val midX = cb.centerX
        val midY = cb.centerY

        drawLine(edgeBarShadowColor, Offset(midX - halfBar, cb.top), Offset(midX + halfBar, cb.top), edgeShadowStroke, StrokeCap.Round)
        drawLine(Color.White, Offset(midX - halfBar, cb.top), Offset(midX + halfBar, cb.top), edgeBarStroke, StrokeCap.Round)

        drawLine(edgeBarShadowColor, Offset(midX - halfBar, cb.bottom), Offset(midX + halfBar, cb.bottom), edgeShadowStroke, StrokeCap.Round)
        drawLine(Color.White, Offset(midX - halfBar, cb.bottom), Offset(midX + halfBar, cb.bottom), edgeBarStroke, StrokeCap.Round)

        drawLine(edgeBarShadowColor, Offset(cb.left, midY - halfBar), Offset(cb.left, midY + halfBar), edgeShadowStroke, StrokeCap.Round)
        drawLine(Color.White, Offset(cb.left, midY - halfBar), Offset(cb.left, midY + halfBar), edgeBarStroke, StrokeCap.Round)

        drawLine(edgeBarShadowColor, Offset(cb.right, midY - halfBar), Offset(cb.right, midY + halfBar), edgeShadowStroke, StrokeCap.Round)
        drawLine(Color.White, Offset(cb.right, midY - halfBar), Offset(cb.right, midY + halfBar), edgeBarStroke, StrokeCap.Round)

        // Thick rounded L-shaped corner brackets using reused Path and Stroke
        val bracketLen = min(24.dp.toPx(), min(cb.width, cb.height) * 0.34f)

        fun drawCornerBracket(x: Float, y: Float, dx: Float, dy: Float, isHighlighted: Boolean) {
            bracketPath.reset()
            bracketPath.moveTo(x + dx * bracketLen, y)
            bracketPath.lineTo(x, y)
            bracketPath.lineTo(x, y + dy * bracketLen)
            drawPath(path = bracketPath, color = cornerShadowColor, style = bracketShadowStroke)
            drawPath(path = bracketPath, color = if (isHighlighted) PinkPrimary else Color.White, style = bracketMainStroke)
        }

        drawCornerBracket(cb.left, cb.top, 1f, 1f, activeHandle == CropDragHandle.TOP_LEFT)
        drawCornerBracket(cb.right, cb.top, -1f, 1f, activeHandle == CropDragHandle.TOP_RIGHT)
        drawCornerBracket(cb.left, cb.bottom, 1f, -1f, activeHandle == CropDragHandle.BOTTOM_LEFT)
        drawCornerBracket(cb.right, cb.bottom, -1f, -1f, activeHandle == CropDragHandle.BOTTOM_RIGHT)
    }
}

/**
 * 4-Corner Perspective Keystone Overlay with draggable circular corner handles
 * and a live Circular Magnifier Loupe (`+` crosshair) matching Screenshot 2.
 */
@Composable
fun PerspectiveOverlayCanvas(
    bitmap: Bitmap,
    imageDisplayRect: Rect,
    quad: PerspectiveQuad,
    onQuadDragStart: () -> Unit,
    onQuadChanged: (PerspectiveQuad) -> Unit,
    onQuadDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val touchRadius = with(density) { 36.dp.toPx() }
    val handleRadius = with(density) { 9.dp.toPx() }
    val loupeRadius = with(density) { 56.dp.toPx() }
    val loupeMargin = with(density) { 20.dp.toPx() }

    var activeCorner by remember { mutableIntStateOf(-1) }
    val currentImageRect by rememberUpdatedState(imageDisplayRect)
    val currentQuad by rememberUpdatedState(quad)
    val currentOnQuadDragStart by rememberUpdatedState(onQuadDragStart)
    val currentOnQuadChanged by rememberUpdatedState(onQuadChanged)
    val currentOnQuadDragEnd by rememberUpdatedState(onQuadDragEnd)

    val loupePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val loupeMatrix = remember { Matrix() }
    val quadPath = remember { Path() }
    val scrimPath = remember { Path().apply { fillType = PathFillType.EvenOdd } }
    val loupeOval = remember { Path() }
    val scrimColor = remember { Color(0xFF0F172A).copy(alpha = 0.28f) }
    val meshColor = remember { Color.White.copy(alpha = 0.45f) }
    val quadShadowColor = remember { NavyDark.copy(alpha = 0.22f) }
    val handleShadowColor = remember { NavyDark.copy(alpha = 0.28f) }
    val loupeShadowColor = remember { NavyDark.copy(alpha = 0.24f) }
    val crossShadowColor = remember { NavyDark.copy(alpha = 0.55f) }
    val quadShadowStroke = remember(density) { Stroke(width = with(density) { 3.dp.toPx() }, join = StrokeJoin.Round) }
    val quadWhiteStroke = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }, join = StrokeJoin.Round) }
    val handleBorderStroke = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }) }
    val loupeOuterStroke = remember(density) { Stroke(width = with(density) { 3.dp.toPx() }) }
    val loupeInnerStroke = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }) }

    fun toScreen(rect: Rect, norm: Offset): Offset = Offset(
        x = rect.left + norm.x * rect.width,
        y = rect.top + norm.y * rect.height
    )

    fun toNormalized(rect: Rect, screen: Offset): Offset = Offset(
        x = ((screen.x - rect.left) / rect.width.coerceAtLeast(1f)).coerceIn(0.02f, 0.98f),
        y = ((screen.y - rect.top) / rect.height.coerceAtLeast(1f)).coerceIn(0.02f, 0.98f)
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val rect = currentImageRect
                        if (rect.width <= 1f || rect.height <= 1f) return@detectDragGestures
                        val q = currentQuad
                        var bestIdx = -1
                        var bestDist = Float.MAX_VALUE
                        for (i in 0..3) {
                            val pt = toScreen(rect, q.cornerAt(i))
                            val d = hypot((startOffset.x - pt.x).toDouble(), (startOffset.y - pt.y).toDouble()).toFloat()
                            if (d <= touchRadius && d < bestDist) {
                                bestDist = d
                                bestIdx = i
                            }
                        }
                        if (bestIdx >= 0) {
                            activeCorner = bestIdx
                            currentOnQuadDragStart()
                        }
                    },
                    onDragEnd = {
                        if (activeCorner >= 0) {
                            activeCorner = -1
                            currentOnQuadDragEnd()
                        }
                    },
                    onDragCancel = {
                        if (activeCorner >= 0) {
                            activeCorner = -1
                            currentOnQuadDragEnd()
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (activeCorner < 0) return@detectDragGestures
                        val rect = currentImageRect
                        if (rect.width <= 1f || rect.height <= 1f) return@detectDragGestures
                        change.consume()
                        val q = currentQuad
                        val currentScreen = toScreen(rect, q.cornerAt(activeCorner))
                        val nextScreen = currentScreen + dragAmount
                        val clampedNorm = clampCornerAgainstOpposite(
                            index = activeCorner,
                            candidate = toNormalized(rect, nextScreen),
                            quad = q
                        )
                        currentOnQuadChanged(q.withCorner(activeCorner, clampedNorm))
                    }
                )
            }
    ) {
        if (imageDisplayRect.width <= 1f || imageDisplayRect.height <= 1f) return@Canvas

        val p0 = toScreen(imageDisplayRect, quad.topLeft)
        val p1 = toScreen(imageDisplayRect, quad.topRight)
        val p2 = toScreen(imageDisplayRect, quad.bottomRight)
        val p3 = toScreen(imageDisplayRect, quad.bottomLeft)

        quadPath.reset()
        quadPath.moveTo(p0.x, p0.y)
        quadPath.lineTo(p1.x, p1.y)
        quadPath.lineTo(p2.x, p2.y)
        quadPath.lineTo(p3.x, p3.y)
        quadPath.close()

        // Light mist scrim outside the perspective polygon
        scrimPath.reset()
        scrimPath.addRect(Rect(0f, 0f, size.width, size.height))
        scrimPath.addPath(quadPath)
        drawPath(path = scrimPath, color = scrimColor, style = Fill)

        // Subtle 3x3 perspective mesh lines inside the quad
        val meshStroke = 1.dp.toPx()
        for (i in 1..2) {
            val t = i / 3f
            drawLine(meshColor, lerpOffset(p0, p1, t), lerpOffset(p3, p2, t), strokeWidth = meshStroke)
            drawLine(meshColor, lerpOffset(p0, p3, t), lerpOffset(p1, p2, t), strokeWidth = meshStroke)
        }

        // Quad outline
        drawPath(path = quadPath, color = quadShadowColor, style = quadShadowStroke)
        drawPath(path = quadPath, color = Color.White, style = quadWhiteStroke)

        // 4 Corner circular handles (zero list allocation)
        val shadowPad = 2.dp.toPx()
        fun drawHandle(idx: Int, pt: Offset) {
            val isDragging = activeCorner == idx
            val r = if (isDragging) handleRadius * 1.25f else handleRadius
            drawCircle(color = handleShadowColor, radius = r + shadowPad, center = pt)
            drawCircle(color = if (isDragging) PinkPrimary else Color.White, radius = r, center = pt)
            drawCircle(color = if (isDragging) Color.White else PinkPrimary, radius = r, center = pt, style = handleBorderStroke)
        }
        drawHandle(0, p0)
        drawHandle(1, p1)
        drawHandle(2, p2)
        drawHandle(3, p3)

        // Circular Magnifier Loupe with + crosshair while dragging a corner
        if (activeCorner in 0..3) {
            val normCorner = quad.cornerAt(activeCorner)
            val screenCorner = toScreen(imageDisplayRect, normCorner)

            val loupeX = if (screenCorner.x < size.width / 2f) {
                (size.width - loupeMargin - loupeRadius).coerceAtLeast(loupeMargin + loupeRadius)
            } else {
                (loupeMargin + loupeRadius).coerceAtMost(size.width - loupeMargin - loupeRadius)
            }
            val loupeY = (imageDisplayRect.top + loupeRadius + 8.dp.toPx())
                .coerceIn(loupeMargin + loupeRadius, size.height * 0.45f)
            val loupeCenter = Offset(loupeX, loupeY)

            loupeOval.reset()
            loupeOval.addRoundRect(
                RoundRect(
                    left = loupeCenter.x - loupeRadius,
                    top = loupeCenter.y - loupeRadius,
                    right = loupeCenter.x + loupeRadius,
                    bottom = loupeCenter.y + loupeRadius,
                    cornerRadius = CornerRadius(loupeRadius, loupeRadius)
                )
            )

            drawCircle(color = loupeShadowColor, radius = loupeRadius + 4.dp.toPx(), center = loupeCenter)
            drawCircle(color = Color(0xFF0F172A), radius = loupeRadius, center = loupeCenter)

            clipPath(loupeOval, clipOp = ClipOp.Intersect) {
                val zoomFactor = 2.6f
                val bmpFocusX = normCorner.x * bitmap.width
                val bmpFocusY = normCorner.y * bitmap.height
                val baseFit = min(
                    imageDisplayRect.width / bitmap.width.toFloat().coerceAtLeast(1f),
                    imageDisplayRect.height / bitmap.height.toFloat().coerceAtLeast(1f)
                )
                val totalLoupeScale = baseFit * zoomFactor

                loupeMatrix.reset()
                loupeMatrix.postTranslate(-bmpFocusX, -bmpFocusY)
                loupeMatrix.postScale(totalLoupeScale, totalLoupeScale)
                loupeMatrix.postTranslate(loupeCenter.x, loupeCenter.y)

                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawBitmap(bitmap, loupeMatrix, loupePaint)
                }

                val crossLen = 14.dp.toPx()
                val crossShadowStroke = 3.dp.toPx()
                val crossStroke = 1.6.dp.toPx()
                drawLine(crossShadowColor, Offset(loupeCenter.x - crossLen, loupeCenter.y), Offset(loupeCenter.x + crossLen, loupeCenter.y), crossShadowStroke)
                drawLine(crossShadowColor, Offset(loupeCenter.x, loupeCenter.y - crossLen), Offset(loupeCenter.x, loupeCenter.y + crossLen), crossShadowStroke)
                drawLine(Color.White, Offset(loupeCenter.x - crossLen, loupeCenter.y), Offset(loupeCenter.x + crossLen, loupeCenter.y), crossStroke)
                drawLine(Color.White, Offset(loupeCenter.x, loupeCenter.y - crossLen), Offset(loupeCenter.x, loupeCenter.y + crossLen), crossStroke)
            }

            drawCircle(color = PinkPrimary, radius = loupeRadius + 1.5.dp.toPx(), center = loupeCenter, style = loupeOuterStroke)
            drawCircle(color = Color.White, radius = loupeRadius, center = loupeCenter, style = loupeInnerStroke)
        }
    }
}

private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset =
    Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

private fun clampCornerAgainstOpposite(
    index: Int,
    candidate: Offset,
    quad: PerspectiveQuad
): Offset {
    val minGap = 0.18f
    return when (index) {
        0 -> Offset(
            x = candidate.x.coerceIn(0.02f, min(quad.topRight.x, quad.bottomRight.x) - minGap),
            y = candidate.y.coerceIn(0.02f, min(quad.bottomLeft.y, quad.bottomRight.y) - minGap)
        )
        1 -> Offset(
            x = candidate.x.coerceIn(max(quad.topLeft.x, quad.bottomLeft.x) + minGap, 0.98f),
            y = candidate.y.coerceIn(0.02f, min(quad.bottomLeft.y, quad.bottomRight.y) - minGap)
        )
        2 -> Offset(
            x = candidate.x.coerceIn(max(quad.topLeft.x, quad.bottomLeft.x) + minGap, 0.98f),
            y = candidate.y.coerceIn(max(quad.topLeft.y, quad.topRight.y) + minGap, 0.98f)
        )
        else -> Offset(
            x = candidate.x.coerceIn(0.02f, min(quad.topRight.x, quad.bottomRight.x) - minGap),
            y = candidate.y.coerceIn(max(quad.topLeft.y, quad.topRight.y) + minGap, 0.98f)
        )
    }
}

internal fun hitTestCropHandle(
    touch: Offset,
    box: CropBoxRect,
    cornerRadius: Float,
    edgeMargin: Float
): CropDragHandle {
    fun dist(x1: Float, y1: Float, x2: Float, y2: Float) =
        hypot((x1 - x2).toDouble(), (y1 - y2).toDouble()).toFloat()

    if (dist(touch.x, touch.y, box.left, box.top) <= cornerRadius) return CropDragHandle.TOP_LEFT
    if (dist(touch.x, touch.y, box.right, box.top) <= cornerRadius) return CropDragHandle.TOP_RIGHT
    if (dist(touch.x, touch.y, box.left, box.bottom) <= cornerRadius) return CropDragHandle.BOTTOM_LEFT
    if (dist(touch.x, touch.y, box.right, box.bottom) <= cornerRadius) return CropDragHandle.BOTTOM_RIGHT

    val inVertSpan = touch.y in (box.top + edgeMargin)..(box.bottom - edgeMargin)
    val inHorizSpan = touch.x in (box.left + edgeMargin)..(box.right - edgeMargin)

    if (inVertSpan && kotlin.math.abs(touch.x - box.left) <= edgeMargin) return CropDragHandle.LEFT_EDGE
    if (inVertSpan && kotlin.math.abs(touch.x - box.right) <= edgeMargin) return CropDragHandle.RIGHT_EDGE
    if (inHorizSpan && kotlin.math.abs(touch.y - box.top) <= edgeMargin) return CropDragHandle.TOP_EDGE
    if (inHorizSpan && kotlin.math.abs(touch.y - box.bottom) <= edgeMargin) return CropDragHandle.BOTTOM_EDGE

    return CropDragHandle.NONE
}

internal fun resizeCropBox(
    box: CropBoxRect,
    handle: CropDragHandle,
    drag: Offset,
    lockedRatio: Float?,
    minSize: Float,
    minX: Float,
    minY: Float,
    maxX: Float,
    maxY: Float
): CropBoxRect {
    if (lockedRatio == null) {
        return when (handle) {
            CropDragHandle.TOP_LEFT -> box.copy(
                left = (box.left + drag.x).coerceIn(minX, box.right - minSize),
                top = (box.top + drag.y).coerceIn(minY, box.bottom - minSize)
            )
            CropDragHandle.TOP_RIGHT -> box.copy(
                right = (box.right + drag.x).coerceIn(box.left + minSize, maxX),
                top = (box.top + drag.y).coerceIn(minY, box.bottom - minSize)
            )
            CropDragHandle.BOTTOM_LEFT -> box.copy(
                left = (box.left + drag.x).coerceIn(minX, box.right - minSize),
                bottom = (box.bottom + drag.y).coerceIn(box.top + minSize, maxY)
            )
            CropDragHandle.BOTTOM_RIGHT -> box.copy(
                right = (box.right + drag.x).coerceIn(box.left + minSize, maxX),
                bottom = (box.bottom + drag.y).coerceIn(box.top + minSize, maxY)
            )
            CropDragHandle.LEFT_EDGE -> box.copy(
                left = (box.left + drag.x).coerceIn(minX, box.right - minSize)
            )
            CropDragHandle.RIGHT_EDGE -> box.copy(
                right = (box.right + drag.x).coerceIn(box.left + minSize, maxX)
            )
            CropDragHandle.TOP_EDGE -> box.copy(
                top = (box.top + drag.y).coerceIn(minY, box.bottom - minSize)
            )
            CropDragHandle.BOTTOM_EDGE -> box.copy(
                bottom = (box.bottom + drag.y).coerceIn(box.top + minSize, maxY)
            )
            CropDragHandle.NONE -> box
        }
    }

    val minW = max(minSize, minSize * lockedRatio)
    val minH = minW / lockedRatio

    return when (handle) {
        CropDragHandle.TOP_LEFT -> {
            val anchorX = box.right
            val anchorY = box.bottom
            val maxW = min(anchorX - minX, (anchorY - minY) * lockedRatio)
            val candW = ((anchorX - (box.left + drag.x)) + (anchorY - (box.top + drag.y)) * lockedRatio) * 0.5f
            val w = candW.coerceIn(minW, max(minW, maxW))
            val h = w / lockedRatio
            CropBoxRect(anchorX - w, anchorY - h, anchorX, anchorY)
        }
        CropDragHandle.TOP_RIGHT -> {
            val anchorX = box.left
            val anchorY = box.bottom
            val maxW = min(maxX - anchorX, (anchorY - minY) * lockedRatio)
            val candW = (((box.right + drag.x) - anchorX) + (anchorY - (box.top + drag.y)) * lockedRatio) * 0.5f
            val w = candW.coerceIn(minW, max(minW, maxW))
            val h = w / lockedRatio
            CropBoxRect(anchorX, anchorY - h, anchorX + w, anchorY)
        }
        CropDragHandle.BOTTOM_LEFT -> {
            val anchorX = box.right
            val anchorY = box.top
            val maxW = min(anchorX - minX, (maxY - anchorY) * lockedRatio)
            val candW = ((anchorX - (box.left + drag.x)) + ((box.bottom + drag.y) - anchorY) * lockedRatio) * 0.5f
            val w = candW.coerceIn(minW, max(minW, maxW))
            val h = w / lockedRatio
            CropBoxRect(anchorX - w, anchorY, anchorX, anchorY + h)
        }
        CropDragHandle.BOTTOM_RIGHT -> {
            val anchorX = box.left
            val anchorY = box.top
            val maxW = min(maxX - anchorX, (maxY - anchorY) * lockedRatio)
            val candW = (((box.right + drag.x) - anchorX) + ((box.bottom + drag.y) - anchorY) * lockedRatio) * 0.5f
            val w = candW.coerceIn(minW, max(minW, maxW))
            val h = w / lockedRatio
            CropBoxRect(anchorX, anchorY, anchorX + w, anchorY + h)
        }
        CropDragHandle.LEFT_EDGE, CropDragHandle.RIGHT_EDGE -> {
            val deltaW = if (handle == CropDragHandle.RIGHT_EDGE) drag.x else -drag.x
            val cx = box.centerX
            val cy = box.centerY
            val maxWByX = min(cx - minX, maxX - cx) * 2f
            val maxWByY = min(cy - minY, maxY - cy) * 2f * lockedRatio
            val w = (box.width + deltaW * 2f).coerceIn(minW, max(minW, min(maxWByX, maxWByY)))
            val h = w / lockedRatio
            CropBoxRect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
        }
        CropDragHandle.TOP_EDGE, CropDragHandle.BOTTOM_EDGE -> {
            val deltaH = if (handle == CropDragHandle.BOTTOM_EDGE) drag.y else -drag.y
            val cx = box.centerX
            val cy = box.centerY
            val maxHByY = min(cy - minY, maxY - cy) * 2f
            val maxHByX = (min(cx - minX, maxX - cx) * 2f) / lockedRatio
            val h = (box.height + deltaH * 2f).coerceIn(minH, max(minH, min(maxHByX, maxHByY)))
            val w = h * lockedRatio
            CropBoxRect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
        }
        CropDragHandle.NONE -> box
    }
}
