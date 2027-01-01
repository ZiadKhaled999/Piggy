package com.oryno.piggy_ledger.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.oryno.piggy_ledger.R
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val ACCOMPLISHMENT_CONFETTI_COLORS = listOf(
    Color(0xFFFF4081),
    Color(0xFF2ECC71),
    Color(0xFFFFCA28),
    Color(0xFF1CB5E0),
    Color(0xFFFF7043),
    Color(0xFF8B5CF6)
)

private const val CONFETTI_DURATION_SEC = 2.6f

private data class LightConfettiParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val width: Float,
    val height: Float,
    val color: Color,
    val rotation: Float,
    val vRotation: Float,
    val flipPhase: Float,
    val flipSpeed: Float,
    val swayFreq: Float,
    val swayAmp: Float,
    val isCircle: Boolean
)

/**
 * Ultra-minimalist bottom sheet shown when a user completes a savings goal
 * or finishes paying off a loan. Displays the Check Updates checkmark artwork
 * paired with a gentle, rocket-free confetti burst for an authentic "aha" moment.
 * Tapping "Next" routes to the Rate App screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccomplishmentBottomSheet(
    subtitle: String,
    onNext: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val density = LocalDensity.current
    var revealed by remember { mutableStateOf(false) }
    var showConfetti by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { revealed = true }

    val badgeScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "AccomplishmentBadgeScale"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        scrimColor = Color.Black.copy(alpha = 0.42f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFFE2E8F0)) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Subtle floating confetti burst above & around the checkmark (no rocket)
            if (showConfetti) {
                val offsetYPx = with(density) { (-180).dp.roundToPx() }
                Popup(
                    alignment = Alignment.TopCenter,
                    offset = IntOffset(0, offsetYPx),
                    properties = PopupProperties(
                        focusable = false,
                        clippingEnabled = false
                    )
                ) {
                    LightAccomplishmentConfetti(
                        onFinished = { showConfetti = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .padding(top = 6.dp, bottom = 28.dp)
                    .testTag("accomplishment_bottom_sheet"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .scale(badgeScale),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_update_checkmark),
                        contentDescription = stringResource(R.string.accomplishment_title),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(120.dp)
                            .scale(1.08f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.accomplishment_title),
                    color = Color(0xFF0F172A),
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = subtitle,
                    color = Color(0xFF64748B),
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = onNext,
                    shape = RoundedCornerShape(100.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0F172A),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("accomplishment_next_button")
                ) {
                    Text(
                        text = stringResource(R.string.accomplishment_next),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun LightAccomplishmentConfetti(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val dp1 = with(density) { 1.dp.toPx() }

        val particles = remember(widthPx, heightPx) {
            if (widthPx <= 0f || heightPx <= 0f) {
                emptyList()
            } else {
                val originX = widthPx * 0.5f
                val originY = heightPx * 0.62f
                List(34) { idx ->
                    val angle = (-Math.PI * (0.14 + Random.nextFloat() * 0.72)).toFloat()
                    val speed = (220f + Random.nextFloat() * 240f) * dp1
                    val isCircle = idx % 4 == 0
                    LightConfettiParticle(
                        x = originX + (Random.nextFloat() - 0.5f) * 32f * dp1,
                        y = originY + (Random.nextFloat() - 0.5f) * 14f * dp1,
                        vx = cos(angle) * speed * (0.68f + Random.nextFloat() * 0.4f),
                        vy = sin(angle) * speed,
                        width = (if (isCircle) 5.5f else (6f + Random.nextFloat() * 3.5f)) * dp1,
                        height = (if (isCircle) 5.5f else (3.2f + Random.nextFloat() * 2f)) * dp1,
                        color = ACCOMPLISHMENT_CONFETTI_COLORS[idx % ACCOMPLISHMENT_CONFETTI_COLORS.size],
                        rotation = Random.nextFloat() * 360f,
                        vRotation = (Random.nextFloat() - 0.5f) * 420f,
                        flipPhase = Random.nextFloat() * 6.28f,
                        flipSpeed = 5f + Random.nextFloat() * 5f,
                        swayFreq = 2.2f + Random.nextFloat() * 2f,
                        swayAmp = (12f + Random.nextFloat() * 14f) * dp1,
                        isCircle = isCircle
                    )
                }
            }
        }

        var elapsedSec by remember { mutableFloatStateOf(0f) }

        LaunchedEffect(particles) {
            if (particles.isEmpty()) return@LaunchedEffect
            var lastNanos = 0L
            while (isActive && elapsedSec < CONFETTI_DURATION_SEC) {
                withFrameNanos { frameNanos ->
                    if (lastNanos == 0L) {
                        lastNanos = frameNanos
                        return@withFrameNanos
                    }
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    lastNanos = frameNanos
                    elapsedSec += dt
                }
            }
            onFinished()
        }

        if (particles.isNotEmpty()) {
            val t = elapsedSec
            val gravity = 430f * dp1
            val drag = 0.88f
            val globalAlpha = (1f - ((t - 1.55f) / 0.95f).coerceIn(0f, 1f))

            Canvas(modifier = Modifier.fillMaxSize()) {
                particles.forEach { p ->
                    val effectiveT = t
                    val airDecay = kotlin.math.exp((-drag * effectiveT).toDouble()).toFloat()
                    val posX = p.x + p.vx * (1f - airDecay) / drag +
                        sin(effectiveT * p.swayFreq + p.flipPhase) * p.swayAmp * (effectiveT.coerceAtMost(1.2f) / 1.2f)
                    val posY = p.y + p.vy * (1f - airDecay) / drag + 0.5f * gravity * effectiveT * effectiveT
                    val flipScale = abs(cos(p.flipPhase + effectiveT * p.flipSpeed)).coerceAtLeast(0.22f)
                    val rot = p.rotation + p.vRotation * effectiveT

                    withTransform({
                        translate(left = posX, top = posY)
                        rotate(degrees = rot)
                    }) {
                        val drawColor = p.color.copy(alpha = globalAlpha * 0.92f)
                        if (p.isCircle) {
                            drawCircle(color = drawColor, radius = p.width * 0.5f)
                        } else {
                            val drawH = p.height * flipScale
                            drawRoundRect(
                                color = drawColor,
                                topLeft = Offset(-p.width * 0.5f, -drawH * 0.5f),
                                size = Size(p.width, drawH),
                                cornerRadius = CornerRadius(1.2f * dp1, 1.2f * dp1)
                            )
                        }
                    }
                }
            }
        }
    }
}
