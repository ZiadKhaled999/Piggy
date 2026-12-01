package com.oryno.piggy_ledger.ui.paywall

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private data class FloatingBadgeItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val relX: Float,
    val relY: Float,
    val sizeDp: Float
)

/**
 * Type B: Floating Demo (no phone frame) with 4-5 bobbing objects on the gradient.
 * Auto-cycles gentle highlight when active, pauses when offscreen, and lets users tap
 * any floating object to select it with scale + glow feedback.
 */
@Composable
fun PaywallFloatingDemo(
    demoType: PaywallDemoType,
    isActive: Boolean,
    scaleFactor: Float,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val items = when (demoType) {
        PaywallDemoType.CUSTOM_CATEGORIES -> listOf(
            FloatingBadgeItem("coffee", stringResource(R.string.pw_float_coffee), Icons.Default.Coffee, Color(0xFFF59E0B), 0.18f, 0.22f, 68f),
            FloatingBadgeItem("travel", stringResource(R.string.pw_float_travel), Icons.Default.Flight, Color(0xFF38BDF8), 0.78f, 0.20f, 70f),
            FloatingBadgeItem("gaming", stringResource(R.string.pw_float_gaming), Icons.Default.SportsEsports, Color(0xFFA855F7), 0.50f, 0.48f, 80f),
            FloatingBadgeItem("fitness", stringResource(R.string.pw_float_fitness), Icons.Default.FitnessCenter, Color(0xFF10B981), 0.20f, 0.76f, 68f),
            FloatingBadgeItem("pets", stringResource(R.string.pw_float_pets), Icons.Default.Pets, Color(0xFFF43F5E), 0.78f, 0.74f, 68f)
        )
        else -> listOf(
            FloatingBadgeItem("indigo", stringResource(R.string.pw_float_indigo), Icons.Default.Palette, Color(0xFF6366F1), 0.24f, 0.25f, 74f),
            FloatingBadgeItem("crown", stringResource(R.string.pw_float_crown), Icons.Default.WorkspacePremium, Color(0xFFFBBF24), 0.74f, 0.24f, 76f),
            FloatingBadgeItem("rose", stringResource(R.string.pw_float_rose), Icons.Default.AutoAwesome, Color(0xFFF43F5E), 0.48f, 0.52f, 84f),
            FloatingBadgeItem("star", stringResource(R.string.pw_float_vip), Icons.Default.Star, Color(0xFF34D399), 0.28f, 0.78f, 70f)
        )
    }

    var selectedIndex by remember { mutableIntStateOf(2.coerceAtMost(items.lastIndex)) }
    var userInteracted by remember { mutableIntStateOf(0) }

    LaunchedEffect(isActive, userInteracted) {
        if (!isActive) return@LaunchedEffect
        while (isActive) {
            delay(2200L)
            selectedIndex = (selectedIndex + 1) % items.size
        }
    }

    val bobbingPhase = if (isActive) {
        val transition = rememberInfiniteTransition(label = "FloatingBob")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = androidx.compose.animation.core.LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "BobPhase"
        )
        phase
    } else {
        0f
    }

    BoxWithConstraints(
        modifier = modifier
            .size(width = (240f * scaleFactor).dp, height = (340f * scaleFactor).dp)
            .testTag(testTag)
    ) {
        val w = maxWidth
        val h = maxHeight

        items.forEachIndexed { idx, item ->
            val isSelected = idx == selectedIndex
            val objSize = (item.sizeDp * scaleFactor).dp
            val bobOffsetDp = (sin(bobbingPhase + idx * 1.3f) * 6f * scaleFactor).dp

            val itemScale by animateFloatAsState(
                targetValue = if (isSelected) 1.18f else 0.94f,
                animationSpec = spring(dampingRatio = 0.6f),
                label = "FloatScale$idx"
            )

            val centerX: Dp = w * item.relX - objSize / 2
            val centerY: Dp = h * item.relY - objSize / 2 + bobOffsetDp

            Box(
                modifier = Modifier
                    .offset(x = centerX, y = centerY)
                    .size(objSize)
                    .graphicsLayer {
                        scaleX = itemScale
                        scaleY = itemScale
                    }
                    .then(
                        if (isSelected) {
                            Modifier.shadow(
                                elevation = 18.dp,
                                shape = RoundedCornerShape(22.dp),
                                ambientColor = item.tint,
                                spotColor = item.tint
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = if (isSelected) {
                                listOf(item.tint.copy(alpha = 0.95f), Color(0xFF1E1B4B).copy(alpha = 0.9f))
                            } else {
                                listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.10f))
                            }
                        )
                    )
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.30f),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        selectedIndex = idx
                        userInteracted++
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(4.dp)
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = Color.White,
                        modifier = Modifier.size((24f * scaleFactor).dp)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.label,
                        color = Color.White,
                        fontSize = (10f * scaleFactor).sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }

                if (isSelected) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size((16f * scaleFactor).dp),
                        shape = CircleShape,
                        color = Color.White
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = item.tint,
                                modifier = Modifier.size((11f * scaleFactor).dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
