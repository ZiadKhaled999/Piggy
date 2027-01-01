package com.oryno.piggy_ledger.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.ui.responsiveTitleSize
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import kotlin.math.cos
import kotlin.math.sin

object MinimalEmptyIcons {
    val Wallet: ImageVector get() = Icons.Rounded.AccountBalanceWallet
    val Flag: ImageVector get() = Icons.Rounded.Flag
    val Receipt: ImageVector get() = Icons.Rounded.ReceiptLong
    val Refresh: ImageVector get() = Icons.Rounded.Refresh
    val Verified: ImageVector get() = Icons.Rounded.Verified
    val TrendingUp: ImageVector get() = Icons.Rounded.TrendingUp
    val EventRepeat: ImageVector get() = Icons.Rounded.EventRepeat
    val PauseCircle: ImageVector get() = Icons.Rounded.PauseCircle
    val Inventory: ImageVector get() = Icons.Rounded.Inventory2
    val DoneAll: ImageVector get() = Icons.Rounded.DoneAll
    val Notifications: ImageVector get() = Icons.Rounded.NotificationsNone
    val Sparkle: ImageVector get() = Icons.Rounded.AutoAwesome
}

/**
 * Minimalist, calm, psychologically inviting empty state.
 * Uses soft breathing concentric rings, generous whitespace, warm fresh-start copy,
 * and an optional subtle action pill — designed to feel serene and motivating rather than barren.
 */
@Composable
fun MinimalEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    accentColor: Color = PinkPrimary,
    eyebrowText: String? = null,
    ctaLabel: String? = null,
    ctaIcon: ImageVector? = Icons.Rounded.Add,
    onCtaClick: (() -> Unit)? = null,
    ctaTestTag: String? = null,
    useDarkCta: Boolean = true,
    compact: Boolean = false
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val infiniteTransition = rememberInfiniteTransition(label = "empty_state_breath")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "empty_pulse"
    )
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "empty_orbit"
    )

    val emblemSize: Dp = if (compact) 76.dp else 112.dp
    val innerSize: Dp = if (compact) 46.dp else 62.dp
    val iconSize: Dp = if (compact) 21.dp else 26.dp

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(260)) +
            slideInVertically(animationSpec = tween(280, easing = FastOutSlowInEasing)) { it / 10 },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 16.dp else 28.dp, vertical = if (compact) 20.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Minimalist Breathing Orbital Emblem
            Box(
                modifier = Modifier.size(emblemSize),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(emblemSize)
                        .graphicsLayer {
                            val scale = 0.96f + (pulse * 0.06f)
                            scaleX = scale
                            scaleY = scale
                        }
                ) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = size.minDimension / 2f - 2.dp.toPx()
                    val midRadius = outerRadius * 0.78f

                    // Soft radial wash halo
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.11f + pulse * 0.05f),
                                accentColor.copy(alpha = 0.03f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = outerRadius
                        ),
                        center = center,
                        radius = outerRadius
                    )

                    // Whisper-quiet hairline dashed outer ring
                    drawCircle(
                        color = accentColor.copy(alpha = 0.22f),
                        radius = outerRadius * 0.96f,
                        center = center,
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f), phase = orbitAngle * 0.2f)
                        )
                    )

                    // Delicate inner hairline ring
                    drawCircle(
                        color = Color(0xFFE2E8F0).copy(alpha = 0.9f),
                        radius = midRadius,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Tiny orbiting spark dot for gentle life
                    val rad = Math.toRadians(orbitAngle.toDouble())
                    val dotX = center.x + (outerRadius * 0.96f * cos(rad)).toFloat()
                    val dotY = center.y + (outerRadius * 0.96f * sin(rad)).toFloat()
                    drawCircle(
                        color = accentColor.copy(alpha = 0.72f),
                        radius = if (compact) 2.5.dp.toPx() else 3.2.dp.toPx(),
                        center = Offset(dotX, dotY)
                    )
                }

                // Pure white floating icon disk
                Box(
                    modifier = Modifier
                        .size(innerSize)
                        .shadow(
                            elevation = if (compact) 6.dp else 12.dp,
                            shape = CircleShape,
                            ambientColor = accentColor.copy(alpha = 0.16f),
                            spotColor = Color(0xFF0F172A).copy(alpha = 0.10f)
                        )
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.dp, Color(0xFFF1F5F9), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 14.dp else 22.dp))

            if (!eyebrowText.isNullOrBlank()) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.08f)
                ) {
                    Text(
                        text = eyebrowText.uppercase(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        letterSpacing = 1.1.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Text(
                text = title,
                fontSize = if (compact) responsiveTitleSize(15.5f, title, minSp = 13.5f) else responsiveTitleSize(20f, title, minSp = 16.5f),
                fontWeight = FontWeight.SemiBold,
                color = NavyDark,
                letterSpacing = (-0.3).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 300.dp)
            )

            Spacer(modifier = Modifier.height(if (compact) 5.dp else 8.dp))

            Text(
                text = subtitle,
                fontSize = if (compact) 12.5.sp else 14.sp,
                fontWeight = FontWeight.Normal,
                color = TextLight,
                lineHeight = if (compact) 18.sp else 21.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = if (compact) 250.dp else 290.dp)
            )

            if (!ctaLabel.isNullOrBlank() && onCtaClick != null) {
                Spacer(modifier = Modifier.height(if (compact) 16.dp else 24.dp))
                Button(
                    onClick = onCtaClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (useDarkCta) Color(0xFF0F172A) else accentColor,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .then(if (ctaTestTag != null) Modifier.testTag(ctaTestTag) else Modifier)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (ctaIcon != null) {
                            Icon(
                                imageVector = ctaIcon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Text(
                            text = ctaLabel,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.1).sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Minimalist horizontal empty-state card tailored for compact dashboard slots (e.g. Goals row).
 */
@Composable
fun MinimalEmptyBannerCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = PinkPrimary
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFEAEFF5)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.09f))
                    .border(1.dp, accentColor.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NavyDark,
                    letterSpacing = (-0.2).sp
                )
                Text(
                    text = subtitle,
                    fontSize = 12.5.sp,
                    color = TextLight,
                    lineHeight = 17.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF8FAFC)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = NavyDark.copy(alpha = 0.65f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
