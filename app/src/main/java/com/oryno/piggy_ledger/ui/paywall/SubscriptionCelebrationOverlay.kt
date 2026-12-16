package com.oryno.piggy_ledger.ui.paywall

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private const val CYCLE_DURATION_SEC = 4.2f
private const val LAUNCH_START_SEC = 0.30f
private const val IMPACT_TIME_SEC = 1.25f
private const val RAD_TO_DEG = (180.0 / PI).toFloat()

private val CONFETTI_COLORS = listOf(
    Color(0xFF1CB5E0),
    Color(0xFF2ECC71),
    Color(0xFFFF7043),
    Color(0xFFFFCA28),
    Color(0xFFFF4081),
    Color(0xFF2962FF)
)

private enum class RibbonType {
    LOOP, ARC, WAVE
}

private data class RocketSpark(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val color: Color,
    var life: Float,
    val maxLife: Float
)

private data class RocketShard(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val color: Color,
    val rot: Float,
    val vRot: Float
)

private data class ConfettiPiece(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val w: Float,
    val h: Float,
    val color: Color,
    val rot: Float,
    val vRot: Float,
    val flipPhase: Float,
    val flipSpeed: Float,
    val swayFreq: Float,
    val swayAmp: Float
)

private data class RibbonSpec(
    val type: RibbonType,
    val startX: Float,
    val startY: Float,
    val color: Color,
    val thicknessPx: Float,
    val scale: Float,
    val vx: Float,
    val vy: Float,
    val rot: Float,
    val vRot: Float
)

private fun easeOutExpo(t: Float): Float =
    if (t >= 1f) 1f else 1f - 2f.pow(-10f * t)

private fun easeInQuad(t: Float): Float = t * t

/**
 * Single-shot firecracker launch & confetti celebration overlay cloned from the
 * supplied celebration animation spec. Runs once from rocket launch through full
 * confetti & curly streamer fadeout without blocking touch events underneath.
 */
@Composable
fun SubscriptionCelebrationOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val latestOnFinished by rememberUpdatedState(onFinished)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("subscription_celebration_overlay")
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val launchEndY = maxOf(
            with(density) { 44.dp.toPx() },
            statusBarTopPx + with(density) { 18.dp.toPx() }
        )
        val dp1Px = with(density) { 1.dp.toPx() }

        val currentWidthPx by rememberUpdatedState(widthPx)
        val currentHeightPx by rememberUpdatedState(heightPx)
        val currentLaunchEndY by rememberUpdatedState(launchEndY)

        var elapsedSec by remember { mutableFloatStateOf(0f) }
        var celebrationTriggered by remember { mutableStateOf(false) }

        val rocketSparks = remember { mutableListOf<RocketSpark>() }
        val rocketShards = remember { mutableListOf<RocketShard>() }
        val confettiPieces = remember { mutableListOf<ConfettiPiece>() }
        val ribbons = remember { mutableListOf<RibbonSpec>() }

        val sparkTailPath = remember { Path() }
        val rocketBodyPath = remember { Path() }
        val rocketFinPath = remember { Path() }
        val rocketNosePath = remember { Path() }
        val rocketStripePath = remember { Path() }
        val rocketFusePath = remember { Path() }
        val shardPath = remember { Path() }
        val ribbonPath = remember { Path() }

        LaunchedEffect(widthPx > 0f && heightPx > 0f) {
            if (widthPx <= 0f || heightPx <= 0f) return@LaunchedEffect

            var lastFrameNanos = 0L
            while (isActive && elapsedSec < CYCLE_DURATION_SEC) {
                withFrameNanos { frameNanos ->
                    val dt = if (lastFrameNanos == 0L) {
                        0.016f
                    } else {
                        ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    }
                    lastFrameNanos = frameNanos

                    val nextElapsed = elapsedSec + dt
                    val w = currentWidthPx
                    val h = currentHeightPx
                    val endY = currentLaunchEndY

                    val swipeRaw = ((nextElapsed - LAUNCH_START_SEC) / (IMPACT_TIME_SEC - LAUNCH_START_SEC))
                        .coerceIn(0f, 1f)
                    val swipe = easeInQuad(swipeRaw)
                    val launchStartY = h + 90f * dp1Px
                    val rocketY = launchStartY + (endY - launchStartY) * swipe
                    val rocketWobble = if (swipeRaw > 0f && swipeRaw < 1f) {
                        sin(swipeRaw * PI.toFloat() * 5f) * (14f * dp1Px) * (1f - swipeRaw * 0.75f)
                    } else {
                        0f
                    }
                    val rocketX = w * 0.5f + rocketWobble

                    if (swipeRaw > 0.01f && swipeRaw < 0.99f) {
                        repeat(3) {
                            val sparkColor = when {
                                Random.nextFloat() < 0.5f -> Color(0xFFFFCA28)
                                Random.nextFloat() < 0.5f -> Color(0xFFFF4081)
                                else -> Color(0xFFFF7043)
                            }
                            rocketSparks.add(
                                RocketSpark(
                                    x = rocketX + (Random.nextFloat() - 0.5f) * 10f * dp1Px,
                                    y = rocketY + (18f + Random.nextFloat() * 8f) * dp1Px,
                                    vx = (Random.nextFloat() - 0.5f) * 95f * dp1Px,
                                    vy = (80f + Random.nextFloat() * 140f) * dp1Px,
                                    size = (2.2f + Random.nextFloat() * 3f) * dp1Px,
                                    color = sparkColor,
                                    life = 0f,
                                    maxLife = 0.25f + Random.nextFloat() * 0.22f
                                )
                            )
                        }
                    }

                    // Advance and prune active rocket sparks
                    var idx = rocketSparks.size - 1
                    while (idx >= 0) {
                        val sp = rocketSparks[idx]
                        sp.life += dt
                        if (sp.life >= sp.maxLife) {
                            rocketSparks.removeAt(idx)
                        } else {
                            sp.x += sp.vx * dt
                            sp.y += sp.vy * dt
                        }
                        idx--
                    }

                    // Spawn celebration confetti, detonation shards & curly streamers once at impact
                    if (nextElapsed >= IMPACT_TIME_SEC && !celebrationTriggered) {
                        celebrationTriggered = true
                        val originX = w * 0.5f
                        val originY = endY

                        rocketShards.clear()
                        confettiPieces.clear()
                        ribbons.clear()

                        val shardCount = 26
                        for (i in 0 until shardCount) {
                            val angle = ((PI * 2.0 * i) / shardCount + (Random.nextDouble() - 0.5) * 0.25).toFloat()
                            val speed = (190f + Random.nextFloat() * 440f) * dp1Px
                            val color = when (i % 3) {
                                0 -> Color(0xFFFF4081)
                                1 -> Color(0xFFFFCA28)
                                else -> Color(0xFF2962FF)
                            }
                            rocketShards.add(
                                RocketShard(
                                    x = originX,
                                    y = originY,
                                    vx = cos(angle) * speed,
                                    vy = sin(angle) * speed * 0.85f + 70f * dp1Px,
                                    size = (5f + Random.nextFloat() * 6f) * dp1Px,
                                    color = color,
                                    rot = Random.nextFloat() * (PI.toFloat() * 2f),
                                    vRot = (Random.nextFloat() - 0.5f) * 18f
                                )
                            )
                        }

                        for (i in 0 until 65) {
                            val angle = (PI * (0.06 + Random.nextDouble() * 0.88)).toFloat()
                            val speed = (220f + Random.nextFloat() * 580f) * dp1Px
                            val dirSign = if (Random.nextFloat() < 0.5f) 1f else -1f
                            confettiPieces.add(
                                ConfettiPiece(
                                    x = originX + (Random.nextFloat() - 0.5f) * 40f * dp1Px,
                                    y = originY + Random.nextFloat() * 14f * dp1Px,
                                    vx = cos(angle) * speed * dirSign,
                                    vy = sin(angle) * speed * (0.45f + Random.nextFloat() * 0.65f),
                                    w = (11f + Random.nextFloat() * 10f) * dp1Px,
                                    h = (6f + Random.nextFloat() * 6f) * dp1Px,
                                    color = CONFETTI_COLORS[i % CONFETTI_COLORS.size],
                                    rot = Random.nextFloat() * (PI.toFloat() * 2f),
                                    vRot = (Random.nextFloat() - 0.5f) * 12f,
                                    flipPhase = Random.nextFloat() * (PI.toFloat() * 2f),
                                    flipSpeed = 7f + Random.nextFloat() * 8f,
                                    swayFreq = 2.5f + Random.nextFloat() * 3f,
                                    swayAmp = (35f + Random.nextFloat() * 45f) * dp1Px
                                )
                            )
                        }

                        ribbons.addAll(
                            listOf(
                                RibbonSpec(
                                    type = RibbonType.LOOP,
                                    startX = w * 0.16f,
                                    startY = h * 0.14f,
                                    color = Color(0xFF1CB5E0),
                                    thicknessPx = 10f * dp1Px,
                                    scale = 1.0f,
                                    vx = -25f * dp1Px,
                                    vy = 80f * dp1Px,
                                    rot = 0f,
                                    vRot = 0.4f
                                ),
                                RibbonSpec(
                                    type = RibbonType.ARC,
                                    startX = w * 0.84f,
                                    startY = h * 0.12f,
                                    color = Color(0xFF2ECC71),
                                    thicknessPx = 14f * dp1Px,
                                    scale = 1.15f,
                                    vx = 30f * dp1Px,
                                    vy = 95f * dp1Px,
                                    rot = 0f,
                                    vRot = -0.35f
                                ),
                                RibbonSpec(
                                    type = RibbonType.WAVE,
                                    startX = w * 0.34f,
                                    startY = h * 0.08f,
                                    color = Color(0xFFFFCA28),
                                    thicknessPx = 9f * dp1Px,
                                    scale = 0.95f,
                                    vx = -15f * dp1Px,
                                    vy = 110f * dp1Px,
                                    rot = 0.2f,
                                    vRot = 0.6f
                                ),
                                RibbonSpec(
                                    type = RibbonType.LOOP,
                                    startX = w * 0.68f,
                                    startY = h * 0.17f,
                                    color = Color(0xFFFF7043),
                                    thicknessPx = 8.5f * dp1Px,
                                    scale = -0.9f,
                                    vx = 22f * dp1Px,
                                    vy = 85f * dp1Px,
                                    rot = -0.15f,
                                    vRot = -0.5f
                                ),
                                RibbonSpec(
                                    type = RibbonType.ARC,
                                    startX = w * 0.24f,
                                    startY = h * 0.22f,
                                    color = Color(0xFFFF4081),
                                    thicknessPx = 8f * dp1Px,
                                    scale = -0.85f,
                                    vx = -35f * dp1Px,
                                    vy = 120f * dp1Px,
                                    rot = 0.4f,
                                    vRot = 0.45f
                                ),
                                RibbonSpec(
                                    type = RibbonType.WAVE,
                                    startX = w * 0.76f,
                                    startY = h * 0.23f,
                                    color = Color(0xFF2962FF),
                                    thicknessPx = 9.5f * dp1Px,
                                    scale = 0.9f,
                                    vx = 28f * dp1Px,
                                    vy = 105f * dp1Px,
                                    rot = -0.3f,
                                    vRot = -0.45f
                                ),
                                RibbonSpec(
                                    type = RibbonType.LOOP,
                                    startX = w * 0.50f,
                                    startY = h * 0.11f,
                                    color = Color(0xFF2ECC71),
                                    thicknessPx = 8f * dp1Px,
                                    scale = 0.8f,
                                    vx = 10f * dp1Px,
                                    vy = 115f * dp1Px,
                                    rot = 0.1f,
                                    vRot = 0.55f
                                )
                            )
                        )
                    }

                    elapsedSec = nextElapsed
                }
            }

            if (elapsedSec >= CYCLE_DURATION_SEC) {
                latestOnFinished()
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val elapsed = elapsedSec
            val swipeRaw = ((elapsed - LAUNCH_START_SEC) / (IMPACT_TIME_SEC - LAUNCH_START_SEC))
                .coerceIn(0f, 1f)
            val swipe = easeInQuad(swipeRaw)

            val impactRaw = ((elapsed - IMPACT_TIME_SEC) / 0.38f).coerceIn(0f, 1f)
            val impactExpand = easeOutExpo(impactRaw)

            val popRaw = ((elapsed - (IMPACT_TIME_SEC - 0.04f)) / 0.14f).coerceIn(0f, 1f)
            val arrowPopScale = 1f + sin(popRaw * PI.toFloat()) * 0.65f
            val arrowAlpha = if (elapsed < IMPACT_TIME_SEC) {
                1f
            } else {
                (1f - (elapsed - IMPACT_TIME_SEC) / 0.08f).coerceIn(0f, 1f)
            }

            val launchStartY = h + 90f * dp1Px
            val rocketY = launchStartY + (launchEndY - launchStartY) * swipe
            val rocketWobble = if (swipeRaw > 0f && swipeRaw < 1f) {
                sin(swipeRaw * PI.toFloat() * 5f) * (14f * dp1Px) * (1f - swipeRaw * 0.75f)
            } else {
                0f
            }
            val rocketX = w * 0.5f + rocketWobble
            val rocketTilt = if (swipeRaw > 0f && swipeRaw < 1f) {
                cos(swipeRaw * PI.toFloat() * 5f) * 0.16f * (1f - swipeRaw * 0.5f)
            } else {
                0f
            }

            // 1. Render fading exhaust sparks
            for (i in 0 until rocketSparks.size) {
                val sp = rocketSparks[i]
                val lifeRatio = (1f - sp.life / sp.maxLife).coerceIn(0f, 1f)
                if (lifeRatio > 0.01f) {
                    drawCircle(
                        color = sp.color.copy(alpha = lifeRatio * 0.9f),
                        radius = sp.size * lifeRatio,
                        center = Offset(sp.x, sp.y)
                    )
                }
            }

            // 2. Short tapered pink-gold comet wake behind firecracker
            if (swipeRaw > 0.01f && swipeRaw < 1f && arrowAlpha > 0.05f) {
                val wakeLen = minOf(130f * dp1Px, (launchStartY - rocketY) * 0.65f)
                if (wakeLen > 8f * dp1Px) {
                    val wakeTopY = rocketY + 14f * dp1Px
                    val wakeBottomY = wakeTopY + wakeLen
                    sparkTailPath.reset()
                    sparkTailPath.moveTo(rocketX - 7f * dp1Px, wakeTopY)
                    sparkTailPath.lineTo(rocketX + 7f * dp1Px, wakeTopY)
                    sparkTailPath.lineTo(rocketX + 1.5f * dp1Px, wakeBottomY)
                    sparkTailPath.lineTo(rocketX - 1.5f * dp1Px, wakeBottomY)
                    sparkTailPath.close()

                    drawPath(
                        path = sparkTailPath,
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFFFF4081).copy(alpha = 0.75f * arrowAlpha),
                                0.45f to Color(0xFFFFA726).copy(alpha = 0.35f * arrowAlpha),
                                1.0f to Color.Transparent
                            ),
                            startY = wakeTopY,
                            endY = wakeBottomY
                        )
                    )
                }
            }

            // 3. Top-edge detonation flash
            if (impactRaw > 0f && impactRaw < 1f) {
                val flashAlpha = sin(impactRaw * PI.toFloat()) * 0.85f
                val glowRadius = maxOf(1f, w * (0.28f + 0.65f * impactExpand))
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFFFFE082).copy(alpha = flashAlpha),
                            0.5f to Color(0xFFFF4081).copy(alpha = flashAlpha * 0.45f),
                            1.0f to Color.Transparent
                        ),
                        center = Offset(w * 0.5f, launchEndY),
                        radius = glowRadius
                    ),
                    topLeft = Offset.Zero,
                    size = Size(w, h * 0.5f)
                )
            }

            // 4. Firecracker rocket itself
            if (arrowAlpha > 0.01f && arrowPopScale > 0.01f) {
                withTransform({
                    translate(left = rocketX, top = rocketY)
                    rotate(degrees = rocketTilt * RAD_TO_DEG, pivot = Offset.Zero)
                    scale(scaleX = arrowPopScale, scaleY = arrowPopScale, pivot = Offset.Zero)
                }) {
                    val bodyW = 20f * dp1Px
                    val bodyH = 42f * dp1Px
                    val cornerR = CornerRadius(5f * dp1Px, 5f * dp1Px)

                    // Soft shadow glow beneath rocket
                    drawRoundRect(
                        color = Color(0xFFFF4081).copy(alpha = 0.16f * arrowAlpha),
                        topLeft = Offset(-bodyW * 0.5f - 6f * dp1Px, -bodyH * 0.5f),
                        size = Size(bodyW + 12f * dp1Px, bodyH + 12f * dp1Px),
                        cornerRadius = CornerRadius(11f * dp1Px, 11f * dp1Px)
                    )
                    drawRoundRect(
                        color = Color(0xFFFF4081).copy(alpha = 0.28f * arrowAlpha),
                        topLeft = Offset(-bodyW * 0.5f - 2f * dp1Px, -bodyH * 0.5f + 4f * dp1Px),
                        size = Size(bodyW + 4f * dp1Px, bodyH + 4f * dp1Px),
                        cornerRadius = CornerRadius(7f * dp1Px, 7f * dp1Px)
                    )

                    // Clipped festive diagonal stripes on firecracker cylinder
                    rocketBodyPath.reset()
                    rocketBodyPath.addRoundRect(
                        RoundRect(
                            rect = Rect(-bodyW * 0.5f, -bodyH * 0.5f, bodyW * 0.5f, bodyH * 0.5f),
                            cornerRadius = cornerR
                        )
                    )
                    clipPath(rocketBodyPath) {
                        drawRect(
                            color = Color(0xFFFF1744).copy(alpha = arrowAlpha),
                            topLeft = Offset(-bodyW * 0.5f, -bodyH * 0.5f),
                            size = Size(bodyW, bodyH)
                        )

                        var sy = -bodyH
                        val syStep = 16f * dp1Px
                        val stripeEnd = bodyH * 1.5f
                        while (sy < stripeEnd) {
                            rocketStripePath.reset()
                            rocketStripePath.moveTo(-bodyW, sy)
                            rocketStripePath.lineTo(bodyW, sy - 10f * dp1Px)
                            rocketStripePath.lineTo(bodyW, sy - 3f * dp1Px)
                            rocketStripePath.lineTo(-bodyW, sy + 7f * dp1Px)
                            rocketStripePath.close()
                            drawPath(
                                path = rocketStripePath,
                                color = Color(0xFFFFCA28).copy(alpha = arrowAlpha)
                            )
                            sy += syStep
                        }
                    }

                    // Pointed gold nose cone
                    rocketNosePath.reset()
                    rocketNosePath.moveTo(0f, -bodyH * 0.5f - 16f * dp1Px)
                    rocketNosePath.lineTo(bodyW * 0.65f, -bodyH * 0.5f + 1f * dp1Px)
                    rocketNosePath.lineTo(-bodyW * 0.65f, -bodyH * 0.5f + 1f * dp1Px)
                    rocketNosePath.close()
                    drawPath(
                        path = rocketNosePath,
                        color = Color(0xFFFFCA28).copy(alpha = arrowAlpha)
                    )

                    // Left & right blue fins
                    rocketFinPath.reset()
                    rocketFinPath.moveTo(-bodyW * 0.5f, bodyH * 0.15f)
                    rocketFinPath.lineTo(-bodyW * 0.5f - 7f * dp1Px, bodyH * 0.5f + 3f * dp1Px)
                    rocketFinPath.lineTo(-bodyW * 0.5f, bodyH * 0.5f - 2f * dp1Px)
                    rocketFinPath.close()
                    drawPath(
                        path = rocketFinPath,
                        color = Color(0xFF2962FF).copy(alpha = arrowAlpha)
                    )

                    rocketFinPath.reset()
                    rocketFinPath.moveTo(bodyW * 0.5f, bodyH * 0.15f)
                    rocketFinPath.lineTo(bodyW * 0.5f + 7f * dp1Px, bodyH * 0.5f + 3f * dp1Px)
                    rocketFinPath.lineTo(bodyW * 0.5f, bodyH * 0.5f - 2f * dp1Px)
                    rocketFinPath.close()
                    drawPath(
                        path = rocketFinPath,
                        color = Color(0xFF2962FF).copy(alpha = arrowAlpha)
                    )

                    // Glowing fuse & spark star at tail
                    rocketFusePath.reset()
                    rocketFusePath.moveTo(0f, bodyH * 0.5f)
                    rocketFusePath.quadraticTo(
                        4f * dp1Px,
                        bodyH * 0.5f + 6f * dp1Px,
                        -2f * dp1Px,
                        bodyH * 0.5f + 11f * dp1Px
                    )
                    drawPath(
                        path = rocketFusePath,
                        color = Color(0xFFFFD54F).copy(alpha = arrowAlpha),
                        style = Stroke(width = 2.5f * dp1Px, cap = StrokeCap.Round)
                    )

                    val pulse = 0.8f + 0.2f * sin(elapsed * 45f)
                    val sparkCenter = Offset(-2f * dp1Px, bodyH * 0.5f + 11f * dp1Px)
                    drawCircle(
                        color = Color(0xFFFFF59D).copy(alpha = arrowAlpha),
                        radius = 5.5f * dp1Px * pulse,
                        center = sparkCenter
                    )
                    drawCircle(
                        color = Color(0xFFFF6F00).copy(alpha = arrowAlpha),
                        radius = 3f * dp1Px * pulse,
                        center = sparkCenter
                    )
                }
            }

            // 5. Celebratory confetti, firecracker shards & curly ribbons
            val timeSinceImpact = elapsed - IMPACT_TIME_SEC
            if (timeSinceImpact > 0f) {
                val t = timeSinceImpact
                val fadeOut = if (t > 2.0f) {
                    (1f - (t - 2.0f) / 0.65f).coerceIn(0f, 1f)
                } else {
                    1f
                }

                if (fadeOut > 0.005f) {
                    // Expanding shockwave ring at impact point
                    if (t < 0.5f) {
                        val ringP = easeOutExpo(t / 0.5f)
                        val ringAlpha = ((1f - t / 0.5f) * 0.75f * fadeOut).coerceIn(0f, 1f)
                        val ringStroke = (6f * (1f - t / 0.5f) + 1f) * dp1Px
                        val ringRadius = 18f * dp1Px + ringP * minOf(w, h) * 0.45f
                        drawCircle(
                            color = Color(0xFFFF4081).copy(alpha = ringAlpha),
                            radius = ringRadius,
                            center = Offset(w * 0.5f, launchEndY),
                            style = Stroke(width = ringStroke)
                        )
                    }

                    // 5a. Firecracker detonation shards
                    val shardGravity = 520f * dp1Px
                    for (i in 0 until rocketShards.size) {
                        val s = rocketShards[i]
                        val drag = 0.28f.pow(t)
                        val px = s.x + (s.vx * (1f - drag)) / 1.4f
                        val py = s.y + (s.vy * (1f - drag)) / 1.4f + 0.5f * shardGravity * t * t
                        val rotDeg = (s.rot + s.vRot * t) * RAD_TO_DEG
                        val scale = (1f - t / 0.95f).coerceIn(0f, 1f)

                        if (scale > 0.02f) {
                            withTransform({
                                translate(left = px, top = py)
                                rotate(degrees = rotDeg, pivot = Offset.Zero)
                                scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
                            }) {
                                shardPath.reset()
                                shardPath.moveTo(0f, -s.size)
                                shardPath.lineTo(s.size * 0.8f, s.size * 0.7f)
                                shardPath.lineTo(-s.size * 0.8f, s.size * 0.7f)
                                shardPath.close()
                                drawPath(
                                    path = shardPath,
                                    color = s.color.copy(alpha = fadeOut)
                                )
                            }
                        }
                    }

                    // 5b. Tumbling confetti rectangles
                    val gravity = 860f * dp1Px
                    val swayFactor = (t * 2f).coerceIn(0f, 1f)
                    for (i in 0 until confettiPieces.size) {
                        val p = confettiPieces[i]
                        val drag = 0.32f.pow(t)
                        val burstX = (p.vx * (1f - drag)) / 1.25f
                        val burstY = (p.vy * (1f - drag)) / 1.25f
                        val swayX = sin(t * p.swayFreq + p.flipPhase) * p.swayAmp * swayFactor

                        val px = p.x + burstX + swayX
                        val py = p.y + burstY + 0.5f * gravity * t * t
                        if (py > h + 40f * dp1Px) continue

                        val rotDeg = (p.rot + p.vRot * t) * RAD_TO_DEG
                        val flipScale = maxOf(0.15f, abs(cos(t * p.flipSpeed + p.flipPhase)))

                        withTransform({
                            translate(left = px, top = py)
                            rotate(degrees = rotDeg, pivot = Offset.Zero)
                            scale(scaleX = 1f, scaleY = flipScale, pivot = Offset.Zero)
                        }) {
                            drawRect(
                                color = p.color.copy(alpha = fadeOut),
                                topLeft = Offset(-p.w * 0.5f, -p.h * 0.5f),
                                size = Size(p.w, p.h)
                            )
                        }
                    }

                    // 5c. Celebratory curly ribbons & streamers
                    val ribbonProgress = easeOutExpo((t / 0.55f).coerceIn(0f, 1f))
                    if (ribbonProgress > 0.01f) {
                        val ribbonGravity = 620f * dp1Px
                        for (i in 0 until ribbons.size) {
                            val r = ribbons[i]
                            val rx = r.startX + r.vx * t
                            val ry = r.startY + r.vy * t + 0.5f * ribbonGravity * t * t
                            val rRotDeg = (r.rot + r.vRot * t) * RAD_TO_DEG
                            val sx = r.scale * ribbonProgress
                            val sy = abs(r.scale) * ribbonProgress

                            withTransform({
                                translate(left = rx, top = ry)
                                rotate(degrees = rRotDeg, pivot = Offset.Zero)
                                scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero)
                            }) {
                                ribbonPath.reset()
                                when (r.type) {
                                    RibbonType.LOOP -> {
                                        ribbonPath.moveTo(-75f * dp1Px, 10f * dp1Px)
                                        ribbonPath.cubicTo(
                                            -30f * dp1Px, 35f * dp1Px,
                                            25f * dp1Px, 18f * dp1Px,
                                            22f * dp1Px, -15f * dp1Px
                                        )
                                        ribbonPath.cubicTo(
                                            19f * dp1Px, -42f * dp1Px,
                                            -16f * dp1Px, -38f * dp1Px,
                                            -14f * dp1Px, -10f * dp1Px
                                        )
                                        ribbonPath.cubicTo(
                                            -12f * dp1Px, 18f * dp1Px,
                                            25f * dp1Px, 32f * dp1Px,
                                            65f * dp1Px, 26f * dp1Px
                                        )
                                    }

                                    RibbonType.ARC -> {
                                        ribbonPath.moveTo(-55f * dp1Px, -75f * dp1Px)
                                        ribbonPath.quadraticTo(
                                            -25f * dp1Px, 18f * dp1Px,
                                            85f * dp1Px, 58f * dp1Px
                                        )
                                    }

                                    RibbonType.WAVE -> {
                                        ribbonPath.moveTo(-60f * dp1Px, 0f)
                                        ribbonPath.cubicTo(
                                            -30f * dp1Px, -32f * dp1Px,
                                            -10f * dp1Px, 32f * dp1Px,
                                            20f * dp1Px, 0f
                                        )
                                        ribbonPath.cubicTo(
                                            45f * dp1Px, -26f * dp1Px,
                                            65f * dp1Px, 22f * dp1Px,
                                            85f * dp1Px, -4f * dp1Px
                                        )
                                    }
                                }
                                drawPath(
                                    path = ribbonPath,
                                    color = r.color.copy(alpha = fadeOut),
                                    style = Stroke(
                                        width = r.thicknessPx,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
