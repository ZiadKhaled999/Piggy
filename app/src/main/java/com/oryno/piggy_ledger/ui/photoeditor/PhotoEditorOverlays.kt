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

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(cropBox, canvasSize, lockedRatio) {
                if (canvasSize.width <= 0f || canvasSize.height <= 0f) return@pointerInput
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val hit = hitTestCropHandle(
                            touch = startOffset,
                            box = cropBox,
                            cornerRadius = cornerTouchRadius,
                            edgeMargin = edgeTouchMargin
                        )
                        if (hit != CropDragHandle.NONE) {
                            activeHandle = hit
                            onCropDragStart()
                        }
                    },
                    onDragEnd = {
                        if (activeHandle != CropDragHandle.NONE) {
                            activeHandle = CropDragHandle.NONE
                            onCropDragEnd()
                        }
                    },
                    onDragCancel = {
                        if (activeHandle != CropDragHandle.NONE) {
                            activeHandle = CropDragHandle.NONE
                            onCropDragEnd()
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (activeHandle == CropDragHandle.NONE) return@detectDragGestures
                        change.consume()
                        val updated = resizeCropBox(
                            box = cropBox,
                            handle = activeHandle,
                            drag = dragAmount,
                            lockedRatio = lockedRatio,
                            minSize = minBoxSize,
                            minX = stageMargin,
                            minY = stageMargin,
                            maxX = (canvasSize.width - stageMargin).coerceAtLeast(stageMargin + minBoxSize),
                            maxY = (canvasSize.height - stageMargin).coerceAtLeast(stageMargin + minBoxSize)
                        )
                        onCropBoxChanged(updated)
                    }
                )
            }
    ) {
        if (cropBox.width <= 1f || cropBox.height <= 1f) return@Canvas

        val scrimColor = Color(0xFFFFF5F8).copy(alpha = 0.72f)
        val cb = cropBox

        // Frosted pink-mist outer scrim using EvenOdd path so rounded/circle hole stays crystal clear
        val scrimPath = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addRect(Rect(cb.left, cb.top, cb.right, cb.bottom))
        }
        drawPath(path = scrimPath, color = scrimColor, style = Fill)

        // Optional circular avatar preview ring inside the crop frame
        if (showCircleGuide) {
            val circleRadius = min(cb.width, cb.height) / 2f
            val circleCenter = Offset(cb.centerX, cb.centerY)
            val cornerFadePath = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(cb.left, cb.top, cb.right, cb.bottom))
                addOval(
                    Rect(
                        circleCenter.x - circleRadius,
                        circleCenter.y - circleRadius,
                        circleCenter.x + circleRadius,
                        circleCenter.y + circleRadius
                    )
                )
            }
            drawPath(
                path = cornerFadePath,
                color = Color(0xFFFFF5F8).copy(alpha = 0.42f),
                style = Fill
            )
            drawCircle(
                color = PinkPrimary.copy(alpha = 0.85f),
                radius = circleRadius,
                center = circleCenter,
                style = Stroke(
                    width = 1.75.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                )
            )
        }

        // Grid lines inside crop box
        val gridAlpha = if (showFineGrid || activeHandle != CropDragHandle.NONE) 0.65f else 0.35f
        val gridColor = Color.White.copy(alpha = gridAlpha)
        val gridShadow = NavyDark.copy(alpha = 0.14f)
        val gridStroke = 1.dp.toPx()

        val divisions = if (showFineGrid) 9 else 3
        val stepW = cb.width / divisions
        val stepH = cb.height / divisions
        for (i in 1 until divisions) {
            val isMajorThird = !showFineGrid || i % 3 == 0
            val lineAlpha = if (isMajorThird) gridAlpha else 0.25f
            val x = cb.left + stepW * i
            val y = cb.top + stepH * i
            drawLine(gridShadow, Offset(x, cb.top), Offset(x, cb.bottom), strokeWidth = gridStroke + 1f)
            drawLine(gridColor.copy(alpha = lineAlpha), Offset(x, cb.top), Offset(x, cb.bottom), strokeWidth = gridStroke)
            drawLine(gridShadow, Offset(cb.left, y), Offset(cb.right, y), strokeWidth = gridStroke + 1f)
            drawLine(gridColor.copy(alpha = lineAlpha), Offset(cb.left, y), Offset(cb.right, y), strokeWidth = gridStroke)
        }

        // Crisp border around crop frame
        drawRect(
            color = NavyDark.copy(alpha = 0.16f),
            topLeft = Offset(cb.left, cb.top),
            size = Size(cb.width, cb.height),
            style = Stroke(width = 2.dp.toPx())
        )
        drawRect(
            color = Color.White.copy(alpha = 0.94f),
            topLeft = Offset(cb.left, cb.top),
            size = Size(cb.width, cb.height),
            style = Stroke(width = 1.25.dp.toPx())
        )

        // Side midpoint pill bars
        val edgeBarLen = min(22.dp.toPx(), min(cb.width, cb.height) * 0.28f)
        val edgeBarStroke = 3.2.dp.toPx()
        val edgeBarShadow = NavyDark.copy(alpha = 0.22f)
        val midX = cb.centerX
        val midY = cb.centerY

        listOf(
            Offset(midX - edgeBarLen / 2f, cb.top) to Offset(midX + edgeBarLen / 2f, cb.top),
            Offset(midX - edgeBarLen / 2f, cb.bottom) to Offset(midX + edgeBarLen / 2f, cb.bottom),
            Offset(cb.left, midY - edgeBarLen / 2f) to Offset(cb.left, midY + edgeBarLen / 2f),
            Offset(cb.right, midY - edgeBarLen / 2f) to Offset(cb.right, midY + edgeBarLen / 2f)
        ).forEach { (start, end) ->
            drawLine(edgeBarShadow, start, end, strokeWidth = edgeBarStroke + 2f, cap = StrokeCap.Round)
            drawLine(Color.White, start, end, strokeWidth = edgeBarStroke, cap = StrokeCap.Round)
        }

        // Thick rounded L-shaped corner brackets matching Google Photos screenshots
        val bracketLen = min(24.dp.toPx(), min(cb.width, cb.height) * 0.34f)
        val bracketStroke = 4.2.dp.toPx()
        val cornerShadow = NavyDark.copy(alpha = 0.26f)

        fun drawCornerBracket(
            corner: Offset,
            dx: Float,
            dy: Float,
            isHighlighted: Boolean
        ) {
            val bracketPath = Path().apply {
                moveTo(corner.x + dx * bracketLen, corner.y)
                lineTo(corner.x, corner.y)
                lineTo(corner.x, corner.y + dy * bracketLen)
            }
            drawPath(
                path = bracketPath,
                color = cornerShadow,
                style = Stroke(width = bracketStroke + 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = bracketPath,
                color = if (isHighlighted) PinkPrimary else Color.White,
                style = Stroke(width = bracketStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        drawCornerBracket(Offset(cb.left, cb.top), 1f, 1f, activeHandle == CropDragHandle.TOP_LEFT)
        drawCornerBracket(Offset(cb.right, cb.top), -1f, 1f, activeHandle == CropDragHandle.TOP_RIGHT)
        drawCornerBracket(Offset(cb.left, cb.bottom), 1f, -1f, activeHandle == CropDragHandle.BOTTOM_LEFT)
        drawCornerBracket(Offset(cb.right, cb.bottom), -1f, -1f, activeHandle == CropDragHandle.BOTTOM_RIGHT)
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

    val loupePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }

    fun toScreen(norm: Offset): Offset = Offset(
        x = imageDisplayRect.left + norm.x * imageDisplayRect.width,
        y = imageDisplayRect.top + norm.y * imageDisplayRect.height
    )

    fun toNormalized(screen: Offset): Offset = Offset(
        x = ((screen.x - imageDisplayRect.left) / imageDisplayRect.width.coerceAtLeast(1f)).coerceIn(0.02f, 0.98f),
        y = ((screen.y - imageDisplayRect.top) / imageDisplayRect.height.coerceAtLeast(1f)).coerceIn(0.02f, 0.98f)
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(imageDisplayRect, quad) {
                if (imageDisplayRect.width <= 1f || imageDisplayRect.height <= 1f) return@pointerInput
                detectDragGestures(
                    onDragStart = { startOffset ->
                        var bestIdx = -1
                        var bestDist = Float.MAX_VALUE
                        for (i in 0..3) {
                            val pt = toScreen(quad.cornerAt(i))
                            val d = hypot((startOffset.x - pt.x).toDouble(), (startOffset.y - pt.y).toDouble()).toFloat()
                            if (d <= touchRadius && d < bestDist) {
                                bestDist = d
                                bestIdx = i
                            }
                        }
                        if (bestIdx >= 0) {
                            activeCorner = bestIdx
                            onQuadDragStart()
                        }
                    },
                    onDragEnd = {
                        if (activeCorner >= 0) {
                            activeCorner = -1
                            onQuadDragEnd()
                        }
                    },
                    onDragCancel = {
                        if (activeCorner >= 0) {
                            activeCorner = -1
                            onQuadDragEnd()
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (activeCorner < 0) return@detectDragGestures
                        change.consume()
                        val currentScreen = toScreen(quad.cornerAt(activeCorner))
                        val nextScreen = currentScreen + dragAmount
                        val clampedNorm = clampCornerAgainstOpposite(
                            index = activeCorner,
                            candidate = toNormalized(nextScreen),
                            quad = quad
                        )
                        onQuadChanged(quad.withCorner(activeCorner, clampedNorm))
                    }
                )
            }
    ) {
        if (imageDisplayRect.width <= 1f || imageDisplayRect.height <= 1f) return@Canvas

        val p0 = toScreen(quad.topLeft)
        val p1 = toScreen(quad.topRight)
        val p2 = toScreen(quad.bottomRight)
        val p3 = toScreen(quad.bottomLeft)

        val quadPath = Path().apply {
            moveTo(p0.x, p0.y)
            lineTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
            lineTo(p3.x, p3.y)
            close()
        }

        // Light mist scrim outside the perspective polygon
        val scrimPath = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addPath(quadPath)
        }
        drawPath(path = scrimPath, color = Color(0xFFFFF5F8).copy(alpha = 0.65f), style = Fill)

        // Subtle 3x3 perspective mesh lines inside the quad
        for (i in 1..2) {
            val t = i / 3f
            val topPt = lerpOffset(p0, p1, t)
            val botPt = lerpOffset(p3, p2, t)
            val leftPt = lerpOffset(p0, p3, t)
            val rightPt = lerpOffset(p1, p2, t)
            drawLine(Color.White.copy(alpha = 0.45f), topPt, botPt, strokeWidth = 1.dp.toPx())
            drawLine(Color.White.copy(alpha = 0.45f), leftPt, rightPt, strokeWidth = 1.dp.toPx())
        }

        // Quad outline
        drawPath(
            path = quadPath,
            color = NavyDark.copy(alpha = 0.22f),
            style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round)
        )
        drawPath(
            path = quadPath,
            color = Color.White,
            style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round)
        )

        // 4 Corner circular handles
        listOf(p0, p1, p2, p3).forEachIndexed { idx, pt ->
            val isDragging = activeCorner == idx
            val r = if (isDragging) handleRadius * 1.25f else handleRadius
            drawCircle(
                color = NavyDark.copy(alpha = 0.28f),
                radius = r + 2.dp.toPx(),
                center = pt
            )
            drawCircle(
                color = if (isDragging) PinkPrimary else Color.White,
                radius = r,
                center = pt
            )
            drawCircle(
                color = if (isDragging) Color.White else PinkPrimary,
                radius = r,
                center = pt,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        // Circular Magnifier Loupe with + crosshair while dragging a corner
        if (activeCorner in 0..3) {
            val normCorner = quad.cornerAt(activeCorner)
            val screenCorner = toScreen(normCorner)

            // Place loupe on opposite horizontal side near top of image/screen so finger never hides it
            val loupeX = if (screenCorner.x < size.width / 2f) {
                (size.width - loupeMargin - loupeRadius).coerceAtLeast(loupeMargin + loupeRadius)
            } else {
                (loupeMargin + loupeRadius).coerceAtMost(size.width - loupeMargin - loupeRadius)
            }
            val loupeY = (imageDisplayRect.top + loupeRadius + 8.dp.toPx())
                .coerceIn(loupeMargin + loupeRadius, size.height * 0.45f)
            val loupeCenter = Offset(loupeX, loupeY)

            val loupeOval = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = loupeCenter.x - loupeRadius,
                        top = loupeCenter.y - loupeRadius,
                        right = loupeCenter.x + loupeRadius,
                        bottom = loupeCenter.y + loupeRadius,
                        cornerRadius = CornerRadius(loupeRadius, loupeRadius)
                    )
                )
            }

            // Shadow behind loupe
            drawCircle(
                color = NavyDark.copy(alpha = 0.24f),
                radius = loupeRadius + 4.dp.toPx(),
                center = loupeCenter
            )
            drawCircle(
                color = Color(0xFF0F172A),
                radius = loupeRadius,
                center = loupeCenter
            )

            // Draw magnified bitmap pixels centered at dragged corner
            clipPath(loupeOval, clipOp = ClipOp.Intersect) {
                val zoomFactor = 2.6f
                val bmpFocusX = normCorner.x * bitmap.width
                val bmpFocusY = normCorner.y * bitmap.height
                val baseFit = min(
                    imageDisplayRect.width / bitmap.width.toFloat().coerceAtLeast(1f),
                    imageDisplayRect.height / bitmap.height.toFloat().coerceAtLeast(1f)
                )
                val totalLoupeScale = baseFit * zoomFactor

                val loupeMatrix = Matrix().apply {
                    postTranslate(-bmpFocusX, -bmpFocusY)
                    postScale(totalLoupeScale, totalLoupeScale)
                    postTranslate(loupeCenter.x, loupeCenter.y)
                }

                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawBitmap(bitmap, loupeMatrix, loupePaint)
                }

                // Crisp + crosshair inside loupe
                val crossLen = 14.dp.toPx()
                drawLine(
                    color = NavyDark.copy(alpha = 0.55f),
                    start = Offset(loupeCenter.x - crossLen, loupeCenter.y),
                    end = Offset(loupeCenter.x + crossLen, loupeCenter.y),
                    strokeWidth = 3.dp.toPx()
                )
                drawLine(
                    color = NavyDark.copy(alpha = 0.55f),
                    start = Offset(loupeCenter.x, loupeCenter.y - crossLen),
                    end = Offset(loupeCenter.x, loupeCenter.y + crossLen),
                    strokeWidth = 3.dp.toPx()
                )
                drawLine(
                    color = Color.White,
                    start = Offset(loupeCenter.x - crossLen, loupeCenter.y),
                    end = Offset(loupeCenter.x + crossLen, loupeCenter.y),
                    strokeWidth = 1.6.dp.toPx()
                )
                drawLine(
                    color = Color.White,
                    start = Offset(loupeCenter.x, loupeCenter.y - crossLen),
                    end = Offset(loupeCenter.x, loupeCenter.y + crossLen),
                    strokeWidth = 1.6.dp.toPx()
                )
            }

            // Loupe ring borders (White inner + PinkPrimary outer accent)
            drawCircle(
                color = PinkPrimary,
                radius = loupeRadius + 1.5.dp.toPx(),
                center = loupeCenter,
                style = Stroke(width = 3.dp.toPx())
            )
            drawCircle(
                color = Color.White,
                radius = loupeRadius,
                center = loupeCenter,
                style = Stroke(width = 2.dp.toPx())
            )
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
