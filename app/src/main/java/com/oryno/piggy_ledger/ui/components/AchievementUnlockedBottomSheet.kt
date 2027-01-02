package com.oryno.piggy_ledger.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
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
import com.oryno.piggy_ledger.data.AchievementBadgeState
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val BADGE_CONFETTI_COLORS = listOf(
    Color(0xFFF43F5E),
    Color(0xFFFF7A00),
    Color(0xFF10B981),
    Color(0xFF6366F1),
    Color(0xFFFBBF24),
    Color(0xFF38BDF8)
)

private data class BadgeConfettiPiece(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val w: Float,
    val h: Float,
    val color: Color,
    val rot: Float,
    val vRot: Float,
    val phase: Float,
    val isCircle: Boolean
)

/**
 * Minimalist celebration/detail bottom sheet for Achievements & Badges.
 * - When [isFreshUnlock] is true, plays a gentle confetti burst and displays celebratory framing.
 * - When opened from the Achievements tab grid, also previews progress for locked badges.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementUnlockedBottomSheet(
    badge: AchievementBadgeState,
    isFreshUnlock: Boolean,
    currencyCode: String = "EGP",
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val density = LocalDensity.current
    val palette = badge.definition.tone.palette()

    var revealed by remember(badge.definition.id) { mutableStateOf(false) }
    var showConfetti by remember(badge.definition.id, isFreshUnlock) { mutableStateOf(isFreshUnlock && badge.isUnlocked) }
    LaunchedEffect(badge.definition.id) { revealed = true }

    val medalScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.72f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "BadgeMedalScale"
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
            if (showConfetti) {
                val offsetYPx = with(density) { (-160).dp.roundToPx() }
                Popup(
                    alignment = Alignment.TopCenter,
                    offset = IntOffset(0, offsetYPx),
                    properties = PopupProperties(
                        focusable = false,
                        clippingEnabled = false
                    )
                ) {
                    BadgeUnlockConfetti(
                        onFinished = { showConfetti = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 6.dp, bottom = 26.dp)
                    .testTag("achievement_bottom_sheet"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val isMysteryLocked = badge.definition.isSurprise && !badge.isUnlocked

                // Category pill / unlock eyebrow
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = when {
                        badge.isUnlocked -> palette.softBg
                        isMysteryLocked -> Color(0xFFF3EFFE)
                        else -> Color(0xFFF1F5F9)
                    }
                ) {
                    Text(
                        text = if (isFreshUnlock && badge.isUnlocked) {
                            stringResource(R.string.ach_sheet_unlocked_eyebrow).uppercase(Locale.getDefault())
                        } else {
                            stringResource(badge.definition.category.labelRes).uppercase(Locale.getDefault())
                        },
                        color = when {
                            badge.isUnlocked -> palette.ink
                            isMysteryLocked -> Color(0xFF6D28D9)
                            else -> Color(0xFF64748B)
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                AchievementBadgeMedallion(
                    badge = badge,
                    size = 118.dp,
                    modifier = Modifier.scale(medalScale)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (isMysteryLocked) {
                        stringResource(R.string.ach_mystery_title)
                    } else {
                        stringResource(badge.definition.titleRes)
                    },
                    color = Color(0xFF0F172A),
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (isMysteryLocked) {
                        stringResource(R.string.ach_mystery_desc)
                    } else {
                        stringResource(badge.definition.descriptionRes)
                    },
                    color = Color(0xFF64748B),
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                // Finance-tailored spend target breakdown when applicable
                val dynTarget = badge.dynamicTargetAmount
                val dynSpent = badge.dynamicSpentAmount
                if (dynTarget != null && dynTarget > 0.0 && dynSpent != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF8FAFC)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = stringResource(
                                        if (badge.hasCustomBudget) R.string.ach_spend_source_budget
                                        else R.string.ach_spend_source_income
                                    ),
                                    color = Color(0xFF64748B),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = String.format(Locale.US, "%,.0f %s", dynTarget, currencyCode),
                                    color = Color(0xFF0F172A),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(R.string.ach_spend_this_month),
                                    color = Color(0xFF64748B),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = String.format(Locale.US, "%,.0f %s", dynSpent, currencyCode),
                                    color = if (dynSpent <= dynTarget) Color(0xFF059669) else Color(0xFFE11D48),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Status pill / Progress bar
                if (badge.isUnlocked) {
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = Color(0xFFECFDF5)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(Color(0xFF10B981), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.ach_badge_earned),
                                color = Color(0xFF047857),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else if (isMysteryLocked) {
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = Color(0xFFF3EFFE)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFF7C3AED),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.ach_mystery_sheet_hint),
                                color = Color(0xFF6D28D9),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.ach_progress_label),
                                color = Color(0xFF64748B),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${badge.currentValue} / ${badge.targetValue}",
                                color = Color(0xFF0F172A),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(100.dp))
                                .background(Color(0xFFE2E8F0))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(badge.progressFraction.coerceAtLeast(0.03f))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(palette.bottom)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(100.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0F172A),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("achievement_sheet_next_button")
                ) {
                    Text(
                        text = stringResource(
                            if (isFreshUnlock && badge.isUnlocked) R.string.ach_sheet_cta_awesome
                            else R.string.ach_sheet_cta_done
                        ),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun BadgeUnlockConfetti(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val dp1 = with(density) { 1.dp.toPx() }

        val pieces = remember(widthPx, heightPx) {
            if (widthPx <= 0f || heightPx <= 0f) emptyList()
            else {
                val ox = widthPx * 0.5f
                val oy = heightPx * 0.62f
                List(30) { idx ->
                    val angle = (-Math.PI * (0.15 + Random.nextFloat() * 0.70)).toFloat()
                    val speed = (200f + Random.nextFloat() * 230f) * dp1
                    val isCircle = idx % 4 == 0
                    BadgeConfettiPiece(
                        x = ox + (Random.nextFloat() - 0.5f) * 28f * dp1,
                        y = oy,
                        vx = cos(angle) * speed * (0.7f + Random.nextFloat() * 0.38f),
                        vy = sin(angle) * speed,
                        w = (if (isCircle) 5.5f else 6.5f + Random.nextFloat() * 3f) * dp1,
                        h = (if (isCircle) 5.5f else 3.2f + Random.nextFloat() * 1.8f) * dp1,
                        color = BADGE_CONFETTI_COLORS[idx % BADGE_CONFETTI_COLORS.size],
                        rot = Random.nextFloat() * 360f,
                        vRot = (Random.nextFloat() - 0.5f) * 400f,
                        phase = Random.nextFloat() * 6.28f,
                        isCircle = isCircle
                    )
                }
            }
        }

        var elapsedSec by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(pieces) {
            if (pieces.isEmpty()) return@LaunchedEffect
            var lastNanos = 0L
            while (isActive && elapsedSec < 2.2f) {
                withFrameNanos { nanos ->
                    if (lastNanos == 0L) {
                        lastNanos = nanos
                        return@withFrameNanos
                    }
                    elapsedSec += ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    lastNanos = nanos
                }
            }
            onFinished()
        }

        if (pieces.isNotEmpty()) {
            val t = elapsedSec
            val gravity = 440f * dp1
            val drag = 0.88f
            val alpha = (1f - ((t - 1.3f) / 0.85f).coerceIn(0f, 1f))
            Canvas(modifier = Modifier.fillMaxSize()) {
                pieces.forEach { p ->
                    val decay = kotlin.math.exp((-drag * t).toDouble()).toFloat()
                    val px = p.x + p.vx * (1f - decay) / drag
                    val py = p.y + p.vy * (1f - decay) / drag + 0.5f * gravity * t * t
                    val flip = abs(cos(p.phase + t * 6.5f)).coerceAtLeast(0.24f)
                    withTransform({
                        translate(left = px, top = py)
                        rotate(degrees = p.rot + p.vRot * t)
                    }) {
                        val c = p.color.copy(alpha = alpha * 0.92f)
                        if (p.isCircle) {
                            drawCircle(color = c, radius = p.w * 0.5f)
                        } else {
                            drawRoundRect(
                                color = c,
                                topLeft = Offset(-p.w * 0.5f, -p.h * flip * 0.5f),
                                size = Size(p.w, p.h * flip),
                                cornerRadius = CornerRadius(1.2f * dp1, 1.2f * dp1)
                            )
                        }
                    }
                }
            }
        }
    }
}
