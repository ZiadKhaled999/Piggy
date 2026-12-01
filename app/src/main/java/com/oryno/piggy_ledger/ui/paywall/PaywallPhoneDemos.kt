package com.oryno.piggy_ledger.ui.paywall

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Identical phone mockup frame used across every Type A slide (~220dp x 420dp, ~44dp radius).
 * Scales proportionally on very compact viewports via [scaleFactor] so CTA never clips.
 */
@Composable
fun PaywallPhoneFrame(
    scaleFactor: Float,
    accentColor: Color,
    isActive: Boolean,
    testTag: String,
    content: @Composable (tapPulseCount: Int, onTapDemo: () -> Unit) -> Unit
) {
    val frameWidth = (220f * scaleFactor).dp
    val frameHeight = (420f * scaleFactor).dp
    val outerRadius = (44f * scaleFactor).dp
    val innerRadius = (38f * scaleFactor).dp
    val bezelPadding = (6f * scaleFactor).dp

    var tapCount by remember { mutableIntStateOf(0) }
    val tapScale = remember { Animatable(1f) }
    val tapGlow = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val triggerTapFeedback: () -> Unit = {
        tapCount++
        scope.launch {
            launch {
                tapScale.snapTo(1f)
                tapScale.animateTo(1.035f, animationSpec = tween(120))
                tapScale.animateTo(1f, animationSpec = spring(dampingRatio = 0.55f))
            }
            launch {
                tapGlow.snapTo(1f)
                tapGlow.animateTo(0f, animationSpec = tween(550))
            }
        }
    }

    Box(
        modifier = Modifier
            .width(frameWidth)
            .height(frameHeight)
            .graphicsLayer {
                scaleX = tapScale.value
                scaleY = tapScale.value
            }
            .shadow(
                elevation = (18f * scaleFactor).dp,
                shape = RoundedCornerShape(outerRadius),
                spotColor = Color.Black.copy(alpha = 0.45f)
            )
            .clip(RoundedCornerShape(outerRadius))
            .background(Color(0xFF0B1120))
            .border(
                width = 2.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.32f + tapGlow.value * 0.35f),
                        Color(0xFF1E293B),
                        accentColor.copy(alpha = 0.45f + tapGlow.value * 0.45f)
                    )
                ),
                shape = RoundedCornerShape(outerRadius)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = triggerTapFeedback
            )
            .padding(bezelPadding)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(innerRadius))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF131B2E),
                            Color(0xFF0F172A)
                        )
                    )
                )
        ) {
            // Top-center camera dot (identical on all phone slides)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = (9f * scaleFactor).dp)
                    .size((9f * scaleFactor).dp)
                    .clip(CircleShape)
                    .background(Color(0xFF020617))
                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            )

            // Demo content below camera dot
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = (28f * scaleFactor).dp,
                        bottom = (14f * scaleFactor).dp,
                        start = (12f * scaleFactor).dp,
                        end = (12f * scaleFactor).dp
                    )
            ) {
                content(tapCount, triggerTapFeedback)
            }

            // Subtle tap glow flash overlay
            if (tapGlow.value > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(accentColor.copy(alpha = tapGlow.value * 0.14f))
                )
            }
        }
    }
}

@Composable
fun PaywallPhoneDemoContent(
    demoType: PaywallDemoType,
    accentColor: Color,
    isActive: Boolean,
    tapCount: Int
) {
    when (demoType) {
        PaywallDemoType.PIGGY_AI -> PiggyAiPhoneDemo(accentColor, isActive, tapCount)
        PaywallDemoType.UNLIMITED_ACCOUNTS -> UnlimitedAccountsPhoneDemo(accentColor, isActive, tapCount)
        PaywallDemoType.UNLIMITED_GOALS -> UnlimitedGoalsPhoneDemo(accentColor, isActive, tapCount)
        PaywallDemoType.UNLIMITED_LOANS -> UnlimitedLoansPhoneDemo(accentColor, isActive, tapCount)
        PaywallDemoType.DATA_EXPORT -> DataExportPhoneDemo(accentColor, isActive, tapCount)
        PaywallDemoType.ADVANCED_ANALYTICS -> AdvancedAnalyticsPhoneDemo(accentColor, isActive, tapCount)
        else -> Unit
    }
}

@Composable
private fun PiggyAiPhoneDemo(
    accentColor: Color,
    isActive: Boolean,
    tapCount: Int
) {
    val fullReply = stringResource(R.string.pw_demo_ai_reply)
    var revealedChars by remember(fullReply) { mutableIntStateOf(if (isActive) 0 else fullReply.length) }
    var wavePhase by remember { mutableStateOf(0f) }

    LaunchedEffect(isActive, tapCount, fullReply) {
        if (!isActive) {
            revealedChars = fullReply.length
            return@LaunchedEffect
        }
        while (isActive) {
            revealedChars = 0
            for (step in 0..8) {
                wavePhase = step * 0.7f
                delay(75L)
            }
            for (i in 1..fullReply.length) {
                revealedChars = i
                delay(30L)
            }
            delay(1300L)
        }
    }

    val waveBars = listOf(0.45f, 0.9f, 0.65f, 1.0f, 0.55f)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Fake mini header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                }
                Text("Piggy AI", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF10B981).copy(alpha = 0.2f)
            ) {
                Text("PRO ∞", color = Color(0xFF6EE7B7), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }

        // User prompt pill with waveform
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFEC4899).copy(alpha = 0.22f),
            border = BorderStroke(1.dp, Color(0xFFEC4899).copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(16.dp)
                ) {
                    waveBars.forEachIndexed { idx, base ->
                        val pulse = if (isActive && revealedChars == 0) {
                            (0.35f + 0.65f * kotlin.math.abs(kotlin.math.sin(wavePhase + idx)))
                        } else {
                            base * 0.55f
                        }
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .fillMaxHeight(pulse.coerceIn(0.25f, 1f))
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.pw_demo_ai_prompt),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // AI typed insight card
        Surface(
            modifier = Modifier.fillMaxWidth().weight(1f),
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFFF472B6), modifier = Modifier.size(13.dp))
                        Text(stringResource(R.string.pw_demo_ai_badge), color = Color(0xFFF9A8D4), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = fullReply.take(revealedChars) + if (isActive && revealedChars < fullReply.length) "▍" else "",
                        color = Color.White.copy(alpha = 0.94f),
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Mini summary chip inside phone
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.28f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.pw_demo_ai_metric_label), color = Color.White.copy(alpha = 0.8f), fontSize = 9.sp)
                        Text("+22%", color = Color(0xFF6EE7B7), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnlimitedAccountsPhoneDemo(
    accentColor: Color,
    isActive: Boolean,
    tapCount: Int
) {
    var expandedStep by remember { mutableIntStateOf(if (isActive) 0 else 2) }

    LaunchedEffect(isActive, tapCount) {
        if (!isActive) {
            expandedStep = 2
            return@LaunchedEffect
        }
        while (isActive) {
            expandedStep = 0
            delay(650L)
            expandedStep = 1
            delay(650L)
            expandedStep = 2
            delay(1400L)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.accounts_title), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (expandedStep > 0) Color(0xFF10B981).copy(alpha = 0.25f) else Color(0xFFF43F5E).copy(alpha = 0.25f)
            ) {
                Text(
                    text = if (expandedStep > 0) "∞ PRO" else "2 / 2",
                    color = if (expandedStep > 0) Color(0xFF6EE7B7) else Color(0xFFFDA4AF),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        DemoAccountRow("Main Bank", "$3,420", Icons.Default.AccountBalance, Color(0xFF3B82F6))
        DemoAccountRow("Cash Wallet", "$480", Icons.Default.Wallet, Color(0xFFEC4899))

        AnimatedVisibility(
            visible = expandedStep >= 1,
            enter = fadeIn(tween(350)) + scaleIn(initialScale = 0.92f)
        ) {
            DemoAccountRow("Travel Card", "$1,850", Icons.Default.CreditCard, accentColor)
        }

        AnimatedVisibility(
            visible = expandedStep >= 2,
            enter = fadeIn(tween(350)) + scaleIn(initialScale = 0.92f)
        ) {
            DemoAccountRow("Vault Savings", "$6,100", Icons.Default.Savings, Color(0xFF10B981))
        }
    }
}

@Composable
private fun DemoAccountRow(
    title: String,
    balance: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
            Text(title, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(balance, color = Color.White.copy(alpha = 0.9f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun UnlimitedGoalsPhoneDemo(
    accentColor: Color,
    isActive: Boolean,
    tapCount: Int
) {
    val progress = remember { Animatable(if (isActive) 0.3f else 1f) }
    var showComplete by remember { mutableStateOf(!isActive) }

    LaunchedEffect(isActive, tapCount) {
        if (!isActive) {
            progress.snapTo(1f)
            showComplete = true
            return@LaunchedEffect
        }
        while (isActive) {
            showComplete = false
            progress.snapTo(0.28f)
            progress.animateTo(1f, animationSpec = tween(1400, easing = FastOutSlowInEasing))
            showComplete = true
            delay(1300L)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.size(66.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 6.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.14f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = stroke)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(listOf(accentColor, Color(0xFFF43F5E), accentColor)),
                            startAngle = -90f,
                            sweepAngle = 360f * progress.value,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                    if (showComplete) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF6EE7B7), modifier = Modifier.size(24.dp))
                    } else {
                        Text("${(progress.value * 100).toInt()}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Text(stringResource(R.string.pw_demo_goal_name), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("$2,500 / $2,500", color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = if (showComplete) Color(0xFF10B981).copy(alpha = 0.24f) else accentColor.copy(alpha = 0.26f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
        ) {
            Text(
                text = stringResource(R.string.pw_demo_goal_unlocked),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UnlimitedLoansPhoneDemo(
    accentColor: Color,
    isActive: Boolean,
    tapCount: Int
) {
    var settled by remember { mutableStateOf(!isActive) }

    LaunchedEffect(isActive, tapCount) {
        if (!isActive) {
            settled = true
            return@LaunchedEffect
        }
        while (isActive) {
            settled = false
            delay(900L)
            settled = true
            delay(1600L)
        }
    }

    val knobAlign by animateFloatAsState(
        targetValue = if (settled) 1f else 0f,
        animationSpec = tween(320),
        label = "LoanToggleKnob"
    )
    val barFill by animateFloatAsState(
        targetValue = if (settled) 1f else 0.4f,
        animationSpec = tween(650),
        label = "LoanProgressBar"
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Alex M.", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(if (settled) "$0 left" else "$120 left", color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp)
                    }
                    // Animated toggle pill
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (settled) Color(0xFF10B981) else Color.White.copy(alpha = 0.25f))
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer { translationX = knobAlign * 16.dp.toPx() }
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(barFill)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (settled) Color(0xFF10B981) else accentColor)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = settled,
            enter = fadeIn() + scaleIn(initialScale = 0.9f)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF10B981).copy(alpha = 0.22f),
                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF6EE7B7), modifier = Modifier.size(14.dp))
                    Text(stringResource(R.string.pw_demo_loan_settled), color = Color(0xFF6EE7B7), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DataExportPhoneDemo(
    accentColor: Color,
    isActive: Boolean,
    tapCount: Int
) {
    val formats = listOf("CSV", "JSON", "XLS")
    val selectedFormat = formats[tapCount % formats.size]
    val progress = remember { Animatable(if (isActive) 0f else 1f) }
    var done by remember { mutableStateOf(!isActive) }

    LaunchedEffect(isActive, tapCount) {
        if (!isActive) {
            progress.snapTo(1f)
            done = true
            return@LaunchedEffect
        }
        while (isActive) {
            done = false
            progress.snapTo(0.05f)
            progress.animateTo(1f, animationSpec = tween(1300, easing = LinearEasing))
            done = true
            delay(1300L)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            formats.forEach { fmt ->
                val isFmt = fmt == selectedFormat
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = if (isFmt) accentColor else Color.White.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = fmt,
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 5.dp).fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Color.White.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = if (done) Icons.Default.DownloadDone else Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = if (done) Color(0xFF6EE7B7) else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (done) "piggy_${selectedFormat.lowercase()} ✓" else "Exporting $selectedFormat…",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (done) Color(0xFF10B981) else Color(0xFFEC4899))
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.pw_demo_export_ready),
            color = Color.White.copy(alpha = if (done) 0.9f else 0.45f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun AdvancedAnalyticsPhoneDemo(
    accentColor: Color,
    isActive: Boolean,
    tapCount: Int
) {
    var peakPhase by remember { mutableStateOf(!isActive) }

    LaunchedEffect(isActive, tapCount) {
        if (!isActive) {
            peakPhase = true
            return@LaunchedEffect
        }
        while (isActive) {
            peakPhase = false
            delay(400L)
            peakPhase = true
            delay(1900L)
        }
    }

    val targetHeights = if (peakPhase) listOf(0.42f, 0.65f, 0.52f, 0.88f, 0.98f) else listOf(0.18f, 0.22f, 0.20f, 0.25f, 0.28f)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.analytics_title), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF10B981).copy(alpha = 0.24f)) {
                Text("+18%", color = Color(0xFF6EE7B7), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.07f))
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            targetHeights.forEachIndexed { idx, ratio ->
                val animatedRatio by animateFloatAsState(
                    targetValue = ratio,
                    animationSpec = tween(durationMillis = 650 + idx * 70, easing = FastOutSlowInEasing),
                    label = "BarHeight$idx"
                )
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .fillMaxHeight(animatedRatio)
                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFFF43F5E), accentColor)
                            )
                        )
                )
            }
        }

        Text(
            text = stringResource(R.string.pw_demo_analytics_caption),
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
