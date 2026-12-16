package com.oryno.piggy_ledger.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private object VaultTheme {
    val bg = Color(0xFF0E1113)
    val stroke = Color(0xFF0E1113)
    val pinkMain = Color(0xFFFF5CA8)
    val pinkLight = Color(0xFFFF8CC2)
    val pinkDark = Color(0xFFD83B84)
    val cream = Color(0xFFFCF7EE)
    val coinBg = Color(0xFFFFF0F7)
    val paperLine = Color(0xFF0E1113).copy(alpha = 0.14f)
    val doorHighlight = Color.White.copy(alpha = 0.25f)
    const val LINE_WIDTH = 4.5f
}

private const val STAGE1_DURATION_SEC = 1.3f
private const val TRANSITION_DURATION_SEC = 0.7f
private const val TOTAL_DURATION_SEC = STAGE1_DURATION_SEC + TRANSITION_DURATION_SEC

private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f

private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    return 1f + c3 * (t - 1f).pow(3) + c1 * (t - 1f).pow(2)
}

private fun buildRoundRectPath(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    tl: Float,
    tr: Float,
    br: Float,
    bl: Float
): Path = Path().apply {
    addRoundRect(
        RoundRect(
            left = x,
            top = y,
            right = x + w,
            bottom = y + h,
            topLeftCornerRadius = CornerRadius(tl, tl),
            topRightCornerRadius = CornerRadius(tr, tr),
            bottomRightCornerRadius = CornerRadius(br, br),
            bottomLeftCornerRadius = CornerRadius(bl, bl)
        )
    )
}

private fun buildRoundRectPath(x: Float, y: Float, w: Float, h: Float, r: Float): Path =
    buildRoundRectPath(x, y, w, h, r, r, r, r)

@Composable
fun PinkSafeVaultCanvas(
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    var replayTrigger by remember { mutableIntStateOf(0) }
    var elapsed by remember { mutableFloatStateOf(0f) }
    var closeProgress by remember { mutableFloatStateOf(0f) }
    var lockPop by remember { mutableFloatStateOf(0f) }
    var completed by remember { mutableStateOf(false) }

    val dollarPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#0E1113")
            textSize = 44f
            textAlign = Paint.Align.CENTER
            typeface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Typeface.create(Typeface.SANS_SERIF, 900, false)
            } else {
                Typeface.DEFAULT_BOLD
            }
        }
    }

    LaunchedEffect(replayTrigger) {
        elapsed = 0f
        closeProgress = 0f
        lockPop = 0f
        completed = false
        var lastFrameNanos = 0L

        while (!completed) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                }
                val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastFrameNanos = frameNanos

                elapsed += dt

                if (elapsed < STAGE1_DURATION_SEC) {
                    closeProgress = 0f
                    lockPop = 0f
                } else if (elapsed < TOTAL_DURATION_SEC) {
                    val rawTrans = (elapsed - STAGE1_DURATION_SEC) / TRANSITION_DURATION_SEC
                    closeProgress = easeInOutCubic(rawTrans.coerceIn(0f, 1f))
                    val lockT = ((rawTrans - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    lockPop = if (lockT > 0f) easeOutBack(lockT) else 0f
                } else {
                    elapsed = TOTAL_DURATION_SEC
                    closeProgress = 1f
                    lockPop = 1f
                    completed = true
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .background(VaultTheme.bg)
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Image
            ) {
                replayTrigger++
            }
            .testTag("biometric_vault_canvas")
    ) {
        drawRect(color = VaultTheme.bg)

        val widthDp = size.width / density
        val heightDp = size.height / density
        val cssScale = minOf(widthDp / 420f, heightDp / 340f, 1.35f) * 0.92f
        val scale = cssScale * density
        if (scale <= 0f) return@Canvas

        val openAmount = 1f - closeProgress
        val time = elapsed

        translate(left = size.width / 2f, top = size.height / 2f + 6f * scale) {
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero) {
                val safeW = 198f
                val safeH = 166f
                val safeX = -safeW / 2f - 14f
                val safeY = -safeH / 2f + 8f
                val cornerR = 30f

                // 1. Bottom Support Feet
                val footW = 34f
                val footH = 14f
                val footY = safeY + safeH - 4f
                val leftFootX = safeX + 32f
                val rightFootX = safeX + safeW - 32f - footW

                listOf(leftFootX, rightFootX).forEach { fx ->
                    val footPath = buildRoundRectPath(fx, footY, footW, footH, 2f, 2f, 8f, 8f)
                    drawPath(path = footPath, color = VaultTheme.pinkMain, style = Fill)
                    drawPath(path = footPath, color = VaultTheme.stroke, style = Stroke(width = VaultTheme.LINE_WIDTH))
                }

                // 2. Main Outer Vault Body
                val bodyPath = buildRoundRectPath(safeX, safeY, safeW, safeH, cornerR)
                drawPath(path = bodyPath, color = VaultTheme.pinkMain, style = Fill)
                drawPath(path = bodyPath, color = VaultTheme.stroke, style = Stroke(width = VaultTheme.LINE_WIDTH))

                // 3. Recessed Inner Vault Cavity
                val innerInset = 14f
                val innerX = safeX + innerInset
                val innerY = safeY + innerInset
                val innerW = safeW - innerInset * 2f
                val innerH = safeH - innerInset * 2f
                val innerR = 20f

                val cavityPath = buildRoundRectPath(innerX, innerY, innerW, innerH, innerR)
                drawPath(
                    path = cavityPath,
                    color = if (openAmount > 0.05f) VaultTheme.pinkDark else VaultTheme.pinkMain,
                    style = Fill
                )
                drawPath(path = cavityPath, color = VaultTheme.stroke, style = Stroke(width = 4f))

                // 4. Paper & Dollar Coin emerging from inside the open vault cavity
                drawVaultPaper(safeX, safeY, safeW, safeH, openAmount, time)
                drawPulledCoin(safeX, safeY, safeW, safeH, openAmount, time, dollarPaint)

                // 5. Vault Door (2.5D Open perspective -> Flat Closed)
                val doorScaleX = lerpF(0.84f, 1.0f, closeProgress)
                val doorW = innerW * doorScaleX
                val doorH = innerH
                val doorX = innerX
                val doorY = innerY
                val doorThickness = lerpF(12f, 0f, closeProgress)

                if (doorThickness > 0.4f) {
                    val sidePath = Path().apply {
                        moveTo(doorX + doorW - 14f, doorY)
                        lineTo(doorX + doorW - 14f + doorThickness, doorY + 2f)
                        quadraticTo(
                            doorX + doorW + doorThickness,
                            doorY + 4f,
                            doorX + doorW + doorThickness,
                            doorY + 20f
                        )
                        lineTo(doorX + doorW + doorThickness, doorY + doorH - 20f)
                        quadraticTo(
                            doorX + doorW + doorThickness,
                            doorY + doorH - 4f,
                            doorX + doorW - 14f + doorThickness,
                            doorY + doorH - 2f
                        )
                        lineTo(doorX + doorW - 14f, doorY + doorH)
                        close()
                    }
                    drawPath(path = sidePath, color = VaultTheme.pinkLight, style = Fill)
                    drawPath(
                        path = sidePath,
                        color = VaultTheme.stroke,
                        style = Stroke(width = 4f, join = StrokeJoin.Round)
                    )
                }

                // Front Door Panel
                val doorPath = buildRoundRectPath(doorX, doorY, doorW, doorH, innerR)
                drawPath(path = doorPath, color = VaultTheme.pinkMain, style = Fill)
                drawPath(path = doorPath, color = VaultTheme.stroke, style = Stroke(width = 4.2f))

                // Subtle top-left inner highlight on door
                drawLine(
                    color = VaultTheme.doorHighlight,
                    start = Offset(doorX + 16f, doorY + 7f),
                    end = Offset(doorX + doorW - 22f, doorY + 7f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )

                // 6. Left-Side Door Hinges
                val hingeW = 12f
                val hingeH = 26f
                val hingeX = doorX - hingeW / 2f
                val topHingeY = doorY + 24f
                val bottomHingeY = doorY + doorH - 24f - hingeH

                listOf(topHingeY, bottomHingeY).forEach { hy ->
                    val hingePath = buildRoundRectPath(hingeX, hy, hingeW, hingeH, 6f)
                    drawPath(path = hingePath, color = VaultTheme.pinkMain, style = Fill)
                    drawPath(path = hingePath, color = VaultTheme.stroke, style = Stroke(width = 3.8f))
                }

                // 7. Central Combination Dial
                val dialCenterX = doorX + doorW * lerpF(0.51f, 0.45f, closeProgress)
                val dialCenterY = doorY + doorH * lerpF(0.53f, 0.56f, closeProgress)
                drawCombinationDial(dialCenterX, dialCenterY, closeProgress, time)

                // 8. Stage 2 Padlock (bottom-right corner when closed)
                val padlockX = safeX + safeW - 16f
                val padlockY = safeY + safeH - 52f
                drawPadlock(padlockX, padlockY, lockPop)
            }
        }
    }
}

private fun DrawScope.drawVaultPaper(
    safeX: Float,
    safeY: Float,
    safeW: Float,
    safeH: Float,
    openAmount: Float,
    time: Float
) {
    if (openAmount <= 0.01f) return

    val floatBob = sin(time * 5.0f) * 3.5f * openAmount
    val pullCycle = (sin(time * 3.8f - 0.5f) * 0.5f + 0.5f) * 6f * openAmount
    val retractY = (1f - openAmount) * 62f
    val retractX = (1f - openAmount) * -18f
    val scaleShrink = lerpF(0.84f, 1.0f, openAmount)

    val baseX = safeX + safeW * 0.36f + retractX
    val baseY = safeY - 26f + floatBob + pullCycle + retractY

    clipRect(
        left = safeX + 12f,
        top = safeY - 120f,
        right = safeX + 12f + safeW + 120f,
        bottom = safeY - 120f + safeH + 80f
    ) {
        scale(
            scaleX = scaleShrink,
            scaleY = scaleShrink,
            pivot = Offset(baseX + 60f, baseY + 35f)
        ) {
            val paperPath = Path().apply {
                moveTo(baseX, baseY + 58f)
                quadraticTo(baseX + 6f, baseY, baseX + 46f, baseY)
                lineTo(baseX + 126f, baseY)
                quadraticTo(baseX + 130f, baseY + 5f, baseX + 120f, baseY + 16f)
                lineTo(baseX + 120f, baseY + 66f)
                lineTo(baseX, baseY + 66f)
                close()
            }
            drawPath(path = paperPath, color = VaultTheme.cream, style = Fill)
            drawPath(
                path = paperPath,
                color = VaultTheme.stroke,
                style = Stroke(width = VaultTheme.LINE_WIDTH, join = StrokeJoin.Round)
            )
            drawLine(
                color = VaultTheme.paperLine,
                start = Offset(baseX + 36f, baseY + 18f),
                end = Offset(baseX + 96f, baseY + 18f),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawPulledCoin(
    safeX: Float,
    safeY: Float,
    safeW: Float,
    safeH: Float,
    openAmount: Float,
    time: Float,
    dollarPaint: Paint
) {
    if (openAmount <= 0.01f) return

    val floatY = cos(time * 4.2f) * 4f * openAmount
    val pullCycle = (sin(time * 3.8f) * 0.5f + 0.5f) * 9f * openAmount
    val retractX = (1f - openAmount) * 76f
    val scaleShrink = lerpF(0.76f, 1.0f, openAmount)

    val coinR = 54f
    val coinX = safeX + safeW + 8f - pullCycle - retractX
    val coinY = safeY + safeH * 0.52f + floatY

    clipRect(
        left = safeX + 14f,
        top = safeY - 80f,
        right = safeX + 14f + safeW + 180f,
        bottom = safeY - 80f + safeH + 160f
    ) {
        translate(left = coinX, top = coinY) {
            scale(scaleX = scaleShrink, scaleY = scaleShrink, pivot = Offset.Zero) {
                val wobbleRad = sin(time * 3.5f) * 0.07f * openAmount
                val rotDeg = (-0.18f + wobbleRad) * (180f / PI.toFloat())
                rotate(degrees = rotDeg, pivot = Offset.Zero) {
                    drawCircle(color = VaultTheme.coinBg, radius = coinR, center = Offset.Zero, style = Fill)
                    drawCircle(
                        color = VaultTheme.stroke,
                        radius = coinR,
                        center = Offset.Zero,
                        style = Stroke(width = VaultTheme.LINE_WIDTH)
                    )

                    drawCircle(
                        color = VaultTheme.stroke,
                        radius = coinR - 10f,
                        center = Offset.Zero,
                        style = Stroke(
                            width = 2.6f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 7f, 22f, 7f), 0f)
                        )
                    )

                    drawIntoCanvas { canvas ->
                        val fm = dollarPaint.fontMetrics
                        val baselineY = 2f - (fm.ascent + fm.descent) / 2f
                        canvas.nativeCanvas.drawText("$", 0f, baselineY, dollarPaint)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCombinationDial(
    cx: Float,
    cy: Float,
    closeProgress: Float,
    time: Float
) {
    val stage1Pulse = sin(time * 6.5f) * 0.14f * (1f - closeProgress)
    val pointerAngleRad = lerpF(-0.52f, -2.38f, closeProgress) + stage1Pulse
    val pointerAngleDeg = pointerAngleRad * (180f / PI.toFloat())

    val outerR = 44f
    val innerR = 32f
    val knobR = 13f
    val notchHalfAngleDeg = 0.24f * (180f / PI.toFloat())

    translate(left = cx, top = cy) {
        rotate(degrees = pointerAngleDeg, pivot = Offset.Zero) {
            val dialOuterPath = Path().apply {
                arcTo(
                    rect = Rect(-outerR, -outerR, outerR, outerR),
                    startAngleDegrees = 180f + notchHalfAngleDeg,
                    sweepAngleDegrees = 360f - 2f * notchHalfAngleDeg,
                    forceMoveTo = false
                )
                lineTo(-outerR - 11f, 0f)
                close()
            }
            drawPath(path = dialOuterPath, color = VaultTheme.pinkMain, style = Fill)
            drawPath(
                path = dialOuterPath,
                color = VaultTheme.stroke,
                style = Stroke(width = 3.8f, join = StrokeJoin.Round)
            )

            drawCircle(color = VaultTheme.pinkLight, radius = innerR, center = Offset.Zero, style = Fill)
            drawCircle(color = VaultTheme.stroke, radius = innerR, center = Offset.Zero, style = Stroke(width = 3.2f))

            val tickCount = 8
            for (i in 0 until tickCount) {
                val angle = (i.toFloat() / tickCount) * (2f * PI.toFloat())
                val rStart = knobR + 5f
                val rEnd = innerR - 4f
                drawLine(
                    color = VaultTheme.stroke,
                    start = Offset(cos(angle) * rStart, sin(angle) * rStart),
                    end = Offset(cos(angle) * rEnd, sin(angle) * rEnd),
                    strokeWidth = 2.8f,
                    cap = StrokeCap.Round
                )
            }

            drawCircle(color = VaultTheme.pinkMain, radius = knobR, center = Offset.Zero, style = Fill)
            drawCircle(color = VaultTheme.stroke, radius = knobR, center = Offset.Zero, style = Stroke(width = 3.2f))
        }
    }
}

private fun DrawScope.drawPadlock(x: Float, y: Float, popScale: Float) {
    if (popScale <= 0.01f) return

    translate(left = x, top = y) {
        scale(scaleX = popScale, scaleY = popScale, pivot = Offset.Zero) {
            val bodyW = 94f
            val bodyH = 84f
            val bodyX = -bodyW / 2f
            val bodyY = -bodyH / 2f + 16f

            // 1. U-Shaped Shackle
            val shackleOuterW = 54f
            val shackleInnerW = 26f
            val shackleOuterR = shackleOuterW / 2f
            val shackleInnerR = shackleInnerW / 2f
            val shackleTopY = bodyY - 46f
            val shackleBottomY = bodyY + 6f
            val arcCenterY = shackleTopY + shackleOuterR

            val shacklePath = Path().apply {
                moveTo(-shackleOuterR, shackleBottomY)
                lineTo(-shackleOuterR, arcCenterY)
                arcTo(
                    rect = Rect(-shackleOuterR, arcCenterY - shackleOuterR, shackleOuterR, arcCenterY + shackleOuterR),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false
                )
                lineTo(shackleOuterR, shackleBottomY)
                lineTo(shackleInnerR, shackleBottomY)
                lineTo(shackleInnerR, arcCenterY)
                arcTo(
                    rect = Rect(-shackleInnerR, arcCenterY - shackleInnerR, shackleInnerR, arcCenterY + shackleInnerR),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = -180f,
                    forceMoveTo = false
                )
                lineTo(-shackleInnerR, shackleBottomY)
                close()
            }
            drawPath(path = shacklePath, color = VaultTheme.cream, style = Fill)
            drawPath(
                path = shacklePath,
                color = VaultTheme.stroke,
                style = Stroke(width = VaultTheme.LINE_WIDTH, join = StrokeJoin.Round)
            )

            // 2. Rounded Padlock Body
            val bodyPath = buildRoundRectPath(bodyX, bodyY, bodyW, bodyH, 24f)
            drawPath(path = bodyPath, color = VaultTheme.cream, style = Fill)
            drawPath(path = bodyPath, color = VaultTheme.stroke, style = Stroke(width = VaultTheme.LINE_WIDTH))

            // 3. Keyhole Cutout
            val khCenterY = bodyY + 31f
            val khR = 9.5f
            val stemTopY = khCenterY + 6.5f
            val stemBottomY = bodyY + 62f
            val stemTopHalfW = 5.5f
            val stemBottomHalfW = 11.5f

            val keyholePath = Path().apply {
                arcTo(
                    rect = Rect(-khR, khCenterY - khR, khR, khCenterY + khR),
                    startAngleDegrees = 0.72f * 180f,
                    sweepAngleDegrees = (2f - 0.72f + 0.28f) * 180f,
                    forceMoveTo = false
                )
                lineTo(stemBottomHalfW, stemBottomY)
                lineTo(-stemBottomHalfW, stemBottomY)
                lineTo(-stemTopHalfW, stemTopY)
                close()
            }
            drawPath(path = keyholePath, color = VaultTheme.pinkLight, style = Fill)
            drawPath(
                path = keyholePath,
                color = VaultTheme.stroke,
                style = Stroke(width = 3.2f, join = StrokeJoin.Round)
            )
        }
    }
}
