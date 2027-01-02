package com.oryno.piggy_ledger.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.StreakManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class SparkDot(
    val ox: Float,
    val oy: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val color: Color
)

/**
 * Full-screen celebratory streak experience triggered every time the user earns a new streak day
 * (including Day 1 on sign-up and every subsequent daily continuation).
 * Preserves the signature visual DNA of the first-day streak bottom sheet:
 * streak.json Lottie flame paired with the bold 3D orange gradient numeral,
 * warm ambient glow, a playful 7-day momentum strip, and a full-width black Next button
 * that returns the user right back where they were.
 */
@Composable
fun StreakCelebrationFullScreen(
    event: StreakManager.StreakCelebrationEvent,
    onNext: () -> Unit
) {
    val context = LocalContext.current
    val composition by rememberLottieComposition(LottieCompositionSpec.Asset("streak.json"))
    val lottieProgress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever
    )

    // Exact colors matching StreakWelcomeBottomSheet & assets/streak.json
    val flamePrimary = Color(0xFFFF3C00)
    val flameHighlight = Color(0xFFFF7A3A)
    val flameShadow = Color(0xFF9E2500)

    var revealed by remember(event.streakDays) { mutableStateOf(false) }
    var countUpStarted by remember(event.streakDays) { mutableStateOf(false) }
    LaunchedEffect(event.streakDays) {
        revealed = true
        delay(180)
        countUpStarted = true
    }

    val displayedNumber by animateIntAsState(
        targetValue = if (countUpStarted) event.streakDays else event.previousStreakDays.coerceAtLeast(if (event.isFirstDay) 0 else event.streakDays - 1),
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "StreakCountUp"
    )

    val heroScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.76f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "StreakHeroScale"
    )

    val pulseTransition = rememberInfiniteTransition(label = "StreakGlowPulse")
    val glowPulse by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "StreakGlowScale"
    )

    val actionDates = remember(event.streakDays) {
        StreakManager.getActionDates(context)
    }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val todayStr = remember { dateFormat.format(Calendar.getInstance().time) }
    val isArabic = Locale.getDefault().language.startsWith("ar")

    // Rolling 7-day momentum strip ending on today
    val weekDays = remember(actionDates, todayStr, isArabic) {
        val labelsAr = listOf("ح", "ن", "ث", "ر", "خ", "ج", "س")
        val labelsEn = listOf("S", "M", "T", "W", "T", "F", "S")
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        (0..6).map { idx ->
            val dStr = dateFormat.format(cal.time)
            val dowIdx = cal.get(Calendar.DAY_OF_WEEK) - 1
            val label = if (isArabic) labelsAr[dowIdx] else labelsEn[dowIdx]
            val done = actionDates.contains(dStr) || dStr == todayStr
            val isToday = idx == 6
            cal.add(Calendar.DAY_OF_YEAR, 1)
            Triple(label, done, isToday)
        }
    }

    Dialog(
        onDismissRequest = onNext,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        BackHandler(onBack = onNext)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFFFF8F3),
                            Color(0xFFFFEFE4)
                        )
                    )
                )
                .testTag("streak_celebration_full_screen")
        ) {
            val isCompactH = maxHeight < 660.dp
            val isCompactW = maxWidth < 360.dp

            // Subtle rising ember sparkles behind hero
            StreakSparkBurst(
                triggerKey = event.streakDays,
                modifier = Modifier.fillMaxSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = if (isCompactW) 20.dp else 28.dp)
                    .padding(top = 18.dp, bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top milestone eyebrow chip
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = when {
                        event.isFirstDay -> Color(0xFFFFF1E8)
                        event.isNewRecord -> Color(0xFFFFF7ED)
                        else -> Color(0xFFFFF1F2)
                    }
                ) {
                    Text(
                        text = stringResource(
                            when {
                                event.isFirstDay -> R.string.streak_celeb_chip_day1
                                event.isNewRecord -> R.string.streak_celeb_chip_record
                                else -> R.string.streak_celeb_chip_keep_going
                            }
                        ).uppercase(Locale.getDefault()),
                        color = when {
                            event.isFirstDay -> Color(0xFFEA580C)
                            event.isNewRecord -> Color(0xFFC2410C)
                            else -> Color(0xFFE11D48)
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // Hero Lottie Flame + 3D Numeral
                val glowSize = if (isCompactH) 210.dp else 260.dp
                val flameSize = if (isCompactH) 104.dp else 132.dp
                val numberSize = if (isCompactH) 90.sp else 112.sp

                Box(
                    modifier = Modifier
                        .size(glowSize)
                        .scale(heroScale),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(glowSize)
                            .scale(glowPulse)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFF7A00).copy(alpha = 0.28f),
                                        Color(0xFFFFB74D).copy(alpha = 0.14f),
                                        Color.Transparent
                                    )
                                ),
                                CircleShape
                            )
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (composition != null) {
                            LottieAnimation(
                                composition = composition,
                                progress = { lottieProgress },
                                modifier = Modifier.size(flameSize)
                            )
                        } else {
                            Text(
                                text = "🔥",
                                fontSize = if (isCompactH) 68.sp else 84.sp
                            )
                        }

                        Text(
                            text = displayedNumber.toString(),
                            style = TextStyle(
                                fontFamily = FontFamily.Default,
                                fontWeight = FontWeight.Bold,
                                fontSize = numberSize,
                                lineHeight = numberSize,
                                letterSpacing = (-3).sp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(flameHighlight, flamePrimary)
                                ),
                                shadow = Shadow(
                                    color = flameShadow.copy(alpha = 0.32f),
                                    offset = Offset(4f, 6f),
                                    blurRadius = 3f
                                )
                            ),
                            modifier = Modifier.testTag("streak_celebration_number")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactH) 10.dp else 16.dp))

                Text(
                    text = if (event.isFirstDay) {
                        stringResource(R.string.streak_welcome_title)
                    } else {
                        stringResource(R.string.streak_celeb_title, event.streakDays)
                    },
                    color = Color(0xFF0F172A),
                    fontSize = if (isCompactH) 25.sp else 29.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = when {
                        event.isFirstDay -> stringResource(R.string.streak_welcome_subtitle)
                        event.isNewRecord -> stringResource(R.string.streak_celeb_subtitle_record)
                        else -> stringResource(R.string.streak_celeb_subtitle_daily)
                    },
                    color = Color(0xFF64748B),
                    fontSize = if (isCompactW) 14.sp else 15.5.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 320.dp)
                )

                Spacer(modifier = Modifier.height(if (isCompactH) 22.dp else 32.dp))

                // Minimalist 7-Day Momentum Pill Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White.copy(alpha = 0.94f),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isCompactW) 10.dp else 16.dp,
                                vertical = if (isCompactH) 12.dp else 16.dp
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        weekDays.forEach { (label, done, isToday) ->
                            val dotSize = if (isCompactW) 30.dp else 34.dp
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(dotSize)
                                        .background(
                                            color = when {
                                                isToday -> flamePrimary
                                                done -> Color(0xFFFF7A3A)
                                                else -> Color(0xFFF1F5F9)
                                            },
                                            shape = CircleShape
                                        )
                                        .then(
                                            if (isToday) {
                                                Modifier.border(
                                                    width = 2.5.dp,
                                                    color = Color(0xFFFFC8A8),
                                                    shape = CircleShape
                                                )
                                            } else {
                                                Modifier
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (done) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(if (isCompactW) 15.dp else 17.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = label,
                                    color = if (isToday) flamePrimary else Color(0xFF64748B),
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1.15f))

                // Full-width black Next button returning the user right where they were
                Button(
                    onClick = onNext,
                    shape = RoundedCornerShape(100.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0F172A),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("streak_celebration_next_button")
                ) {
                    Text(
                        text = stringResource(R.string.streak_celeb_next_cta),
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun StreakSparkBurst(
    triggerKey: Int,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val sparkColors = remember {
        listOf(
            Color(0xFFFF5518),
            Color(0xFFFF9A3D),
            Color(0xFFFBBF24),
            Color(0xFFFB7185)
        )
    }

    BoxWithConstraints(modifier = modifier) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val dp1 = with(density) { 1.dp.toPx() }

        val sparks = remember(triggerKey, wPx, hPx) {
            if (wPx <= 0f || hPx <= 0f) emptyList()
            else {
                val cx = wPx * 0.5f
                val cy = hPx * 0.42f
                List(26) { idx ->
                    val angle = Random.nextFloat() * (2.0 * Math.PI).toFloat()
                    val speed = (95f + Random.nextFloat() * 195f) * dp1
                    SparkDot(
                        ox = cx + cos(angle) * 28f * dp1,
                        oy = cy + sin(angle) * 28f * dp1,
                        vx = cos(angle) * speed,
                        vy = sin(angle) * speed - 40f * dp1,
                        radius = (3f + Random.nextFloat() * 4.5f) * dp1,
                        color = sparkColors[idx % sparkColors.size]
                    )
                }
            }
        }

        var elapsed by remember(triggerKey) { mutableFloatStateOf(0f) }
        LaunchedEffect(sparks) {
            if (sparks.isEmpty()) return@LaunchedEffect
            var last = 0L
            while (isActive && elapsed < 2.2f) {
                withFrameNanos { nanos ->
                    if (last == 0L) {
                        last = nanos
                        return@withFrameNanos
                    }
                    elapsed += ((nanos - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    last = nanos
                }
            }
        }

        if (sparks.isNotEmpty() && elapsed < 2.2f) {
            val t = elapsed
            val fade = (1f - (t / 2.2f)).coerceIn(0f, 1f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                sparks.forEach { s ->
                    val x = s.ox + s.vx * t * 0.72f
                    val y = s.oy + s.vy * t * 0.72f + 120f * dp1 * t * t * 0.35f
                    drawCircle(
                        color = s.color.copy(alpha = fade * 0.75f),
                        radius = s.radius * (0.6f + 0.4f * fade),
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}
