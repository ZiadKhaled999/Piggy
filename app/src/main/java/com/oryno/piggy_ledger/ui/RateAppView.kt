package com.oryno.piggy_ledger.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class StarRatingStep(
    val stars: Int,
    @StringRes val labelRes: Int,
    val isMegaStar: Boolean = false,
    val core: Color,
    val mid: Color,
    val edge: Color,
    val secCore: Color,
    val secMid: Color,
    val secEdge: Color,
    val sliderStart: Color,
    val sliderEnd: Color,
    val shadowColor: Color,
    val lobeRatio: Float
)

private val CanvasBg = Color(0xFFFAF9F8)
private val InkColor = Color(0xFF1A1A1A)
private val MutedColor = Color(0xFF8C8B89)
private val SubLabelMuted = Color(0xFF7D7C7A)
private val TrackBg = Color(0xFFEFEFEF)
private val MegaGreen = Color(0xFF16A34A)

private val RATING_STEPS = listOf(
    StarRatingStep(
        stars = 1,
        labelRes = R.string.rate_clone_step_1,
        core = Color(0xFFE12D39),
        mid = Color(0xFFF44336),
        edge = Color(0xFFFF8A80),
        secCore = Color(0xFFF44336),
        secMid = Color(0xFFFF7961),
        secEdge = Color(0xFFFFCDD2),
        sliderStart = Color(0xFFFF756B),
        sliderEnd = Color(0xFFE12D39),
        shadowColor = Color(0xFFE12D39),
        lobeRatio = 0.62f
    ),
    StarRatingStep(
        stars = 2,
        labelRes = R.string.rate_clone_step_2,
        core = Color(0xFFF04E23),
        mid = Color(0xFFFF6B3D),
        edge = Color(0xFFFFA07A),
        secCore = Color(0xFFFF6B3D),
        secMid = Color(0xFFFF9E80),
        secEdge = Color(0xFFFFD0C2),
        sliderStart = Color(0xFFFF936E),
        sliderEnd = Color(0xFFF04E23),
        shadowColor = Color(0xFFF04E23),
        lobeRatio = 0.64f
    ),
    StarRatingStep(
        stars = 3,
        labelRes = R.string.rate_clone_step_3,
        core = Color(0xFFF76B1C),
        mid = Color(0xFFFF8A3D),
        edge = Color(0xFFFFBE85),
        secCore = Color(0xFFFF8A3D),
        secMid = Color(0xFFFFB780),
        secEdge = Color(0xFFFFE0C2),
        sliderStart = Color(0xFFFFB074),
        sliderEnd = Color(0xFFF76B1C),
        shadowColor = Color(0xFFF76B1C),
        lobeRatio = 0.655f
    ),
    StarRatingStep(
        stars = 4,
        labelRes = R.string.rate_clone_step_4,
        core = Color(0xFFF59E0B),
        mid = Color(0xFFFBBF24),
        edge = Color(0xFFFDE68A),
        secCore = Color(0xFFFBBF24),
        secMid = Color(0xFFFCD34D),
        secEdge = Color(0xFFFEF3C7),
        sliderStart = Color(0xFFFCD34D),
        sliderEnd = Color(0xFFF59E0B),
        shadowColor = Color(0xFFF59E0B),
        lobeRatio = 0.665f
    ),
    StarRatingStep(
        stars = 5,
        labelRes = R.string.rate_clone_step_5,
        core = Color(0xFFFF8C00),
        mid = Color(0xFFFFA928),
        edge = Color(0xFFFFD98E),
        secCore = Color(0xFFFFB74D),
        secMid = Color(0xFFFFCC80),
        secEdge = Color(0xFFFFE5B4),
        sliderStart = Color(0xFFFFBE42),
        sliderEnd = Color(0xFFFF960C),
        shadowColor = Color(0xFFFF9E1B),
        lobeRatio = 0.675f
    ),
    StarRatingStep(
        stars = 5,
        labelRes = R.string.rate_clone_step_6,
        isMegaStar = true,
        core = Color(0xFF16A34A),
        mid = Color(0xFF22C55E),
        edge = Color(0xFF86EFAC),
        secCore = Color(0xFF22C55E),
        secMid = Color(0xFF4ADE80),
        secEdge = Color(0xFFBBF7D0),
        sliderStart = Color(0xFF4ADE80),
        sliderEnd = Color(0xFF16A34A),
        shadowColor = Color(0xFF16A34A),
        lobeRatio = 0.695f
    )
)

@Composable
fun RateAppView(
    onBack: () -> Unit,
    onNavigateToFeedback: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // Default step index 4 = "5 stars" / "Pleasant" matching the reference HTML
    var currentStep by remember { mutableIntStateOf(4) }
    var isDragging by remember { mutableStateOf(false) }
    var isMegaAnimating by remember { mutableStateOf(false) }
    var showMegaCurtain by remember { mutableStateOf(false) }
    var stepPulseActive by remember { mutableStateOf(false) }

    val megaRotation = remember { Animatable(0f) }
    val megaScale = remember { Animatable(1f) }

    BackHandler(enabled = !isMegaAnimating) {
        onBack()
    }

    val activeRating = RATING_STEPS[currentStep]

    // Pulse briefly whenever step changes
    LaunchedEffect(currentStep) {
        if (!activeRating.isMegaStar) {
            stepPulseActive = true
            delay(200)
            stepPulseActive = false
        }
    }

    val starWrapperScale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.03f
            stepPulseActive -> 1.038f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "StarWrapperScale"
    )

    val curtainAlpha by animateFloatAsState(
        targetValue = if (showMegaCurtain) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "MegaCurtainAlpha"
    )

    val starCountText = if (activeRating.stars == 1) {
        stringResource(R.string.rate_clone_star_singular)
    } else {
        stringResource(R.string.rate_clone_stars_plural, activeRating.stars)
    }
    val moodText = stringResource(activeRating.labelRes)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasBg)
            .testTag("rate_app_screen")
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val isCompactWidth = screenWidth < 360.dp
        val isCompactHeight = screenHeight < 640.dp

        val starSize: Dp = when {
            isCompactHeight -> 190.dp
            isCompactWidth -> 215.dp
            else -> 252.dp
        }
        val titleSize = if (isCompactWidth) 22.sp else 26.sp
        val subtitleSize = if (isCompactWidth) 12.5.sp else 13.5.sp
        val moodSize = if (isCompactWidth) 19.sp else 22.sp
        val horizontalPad = if (isCompactWidth) 18.dp else 24.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPad)
                .padding(top = if (isCompactHeight) 8.dp else 14.dp, bottom = if (isCompactHeight) 20.dp else 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar + Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    IconButton(
                        onClick = { if (!isMegaAnimating) onBack() },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(48.dp)
                            .testTag("rate_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_icon),
                            tint = InkColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 2.dp else 6.dp))

                Text(
                    text = stringResource(R.string.rate_app_title),
                    fontSize = titleSize,
                    lineHeight = (titleSize.value * 1.22f).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    color = InkColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

                Text(
                    text = stringResource(R.string.rate_clone_subtitle),
                    fontSize = subtitleSize,
                    lineHeight = (subtitleSize.value * 1.45f).sp,
                    color = MutedColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 280.dp)
                        .padding(horizontal = 4.dp)
                )
            }

            // Center Duo-Star Fluid Visualization + Star Count Pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(vertical = if (isCompactHeight) 14.dp else 20.dp)
            ) {
                DuoFluidStar(
                    rating = activeRating,
                    starSize = starSize,
                    wrapperScale = if (isMegaAnimating) megaScale.value else starWrapperScale,
                    megaRotation = if (isMegaAnimating) megaRotation.value else 0f,
                    isMegaAnimating = isMegaAnimating,
                    modifier = Modifier.zIndex(if (isMegaAnimating) 40f else 1f)
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

                Surface(
                    shape = CircleShape,
                    color = TrackBg.copy(alpha = 0.85f),
                    modifier = Modifier.testTag("rate_star_count_pill")
                ) {
                    Text(
                        text = starCountText,
                        fontSize = if (isCompactWidth) 12.sp else 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.15.sp,
                        color = SubLabelMuted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Bottom Controls: Animated Mood Label, Tactile Pill Slider, Submit Pill CTA
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = moodText,
                    transitionSpec = {
                        (fadeIn(tween(240)) + slideInVertically(tween(240)) { 8 } + scaleIn(initialScale = 0.96f, animationSpec = tween(240)))
                            .togetherWith(fadeOut(tween(120)))
                    },
                    label = "MoodLabelTransition"
                ) { text ->
                    Text(
                        text = text,
                        fontSize = moodSize,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        color = InkColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rate_mood_label")
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 16.dp else 22.dp))

                TactilePillRatingSlider(
                    steps = RATING_STEPS,
                    selectedIndex = currentStep,
                    enabled = !isMegaAnimating,
                    onDraggingChange = { isDragging = it },
                    onStepSelected = { newIndex ->
                        if (newIndex != currentStep) {
                            currentStep = newIndex
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.rate_clone_step_1),
                        fontSize = if (isCompactWidth) 10.5.sp else 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = SubLabelMuted
                    )
                    Text(
                        text = stringResource(R.string.rate_clone_extreme_right),
                        fontSize = if (isCompactWidth) 10.5.sp else 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = SubLabelMuted
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 20.dp else 28.dp))

                Button(
                    onClick = {
                        if (isMegaAnimating) return@Button
                        val selected = RATING_STEPS[currentStep]
                        PiggyAnalytics.trackEvent(
                            "user_rated_app",
                            mapOf(
                                "stars" to selected.stars,
                                "step_index" to currentStep,
                                "is_mega_star" to selected.isMegaStar
                            )
                        )

                        when {
                            selected.stars <= 3 -> {
                                PiggyAnalytics.trackEvent(
                                    "rate_app_routed",
                                    mapOf("destination" to "feedback", "stars" to selected.stars)
                                )
                                // 1 to 3 stars -> Feedback screen
                                onNavigateToFeedback()
                            }
                            selected.isMegaStar -> {
                                PiggyAnalytics.trackEvent(
                                    "rate_app_routed",
                                    mapOf("destination" to "play_store_mega", "stars" to selected.stars)
                                )
                                // Step 6 ("Bingo! Very pleasant"): Mega finale spin + green curtain -> Play Store
                                isMegaAnimating = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch {
                                    launch {
                                        megaRotation.snapTo(0f)
                                        megaRotation.animateTo(
                                            targetValue = 540f,
                                            animationSpec = keyframes {
                                                durationMillis = 1250
                                                190f at 440 using FastOutSlowInEasing
                                                540f at 1250 using FastOutSlowInEasing
                                            }
                                        )
                                    }
                                    launch {
                                        megaScale.snapTo(1f)
                                        megaScale.animateTo(
                                            targetValue = 7.5f,
                                            animationSpec = keyframes {
                                                durationMillis = 1250
                                                1.22f at 440 using FastOutSlowInEasing
                                                7.5f at 1250 using FastOutSlowInEasing
                                            }
                                        )
                                    }
                                    delay(900)
                                    showMegaCurtain = true
                                    delay(300)
                                    openPlayStore(context)
                                    delay(500)
                                    showMegaCurtain = false
                                    isMegaAnimating = false
                                    megaRotation.snapTo(0f)
                                    megaScale.snapTo(1f)
                                }
                            }
                            else -> {
                                PiggyAnalytics.trackEvent(
                                    "rate_app_routed",
                                    mapOf("destination" to "play_store", "stars" to selected.stars)
                                )
                                // 4 or 5 stars -> Play Store
                                ToastUtil.show(
                                    context,
                                    context.getString(R.string.rating_submitted_thanks),
                                    Toast.LENGTH_SHORT
                                )
                                openPlayStore(context)
                            }
                        }
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1C1C1C),
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCompactHeight) 50.dp else 54.dp)
                        .shadow(10.dp, CircleShape, spotColor = Color.Black.copy(alpha = 0.22f))
                        .testTag("rate_submit_button")
                ) {
                    Text(
                        text = stringResource(R.string.rate_clone_submit),
                        fontSize = if (isCompactWidth) 14.5.sp else 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.15).sp
                    )
                }
            }
        }

        // Full-Screen Emerald Curtain for the Mega 5-Star Finale
        if (curtainAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(50f)
                    .alpha(curtainAlpha)
                    .background(MegaGreen)
            )
        }
    }
}

@Composable
private fun DuoFluidStar(
    rating: StarRatingStep,
    starSize: Dp,
    wrapperScale: Float,
    megaRotation: Float,
    isMegaAnimating: Boolean,
    modifier: Modifier = Modifier
) {
    val transitionSpec = tween<Color>(durationMillis = 420, easing = FastOutSlowInEasing)
    val pCore by animateColorAsState(rating.core, transitionSpec, label = "pCore")
    val pMid by animateColorAsState(rating.mid, transitionSpec, label = "pMid")
    val pEdge by animateColorAsState(rating.edge, transitionSpec, label = "pEdge")
    val sCore by animateColorAsState(rating.secCore, transitionSpec, label = "sCore")
    val sMid by animateColorAsState(rating.secMid, transitionSpec, label = "sMid")
    val sEdge by animateColorAsState(rating.secEdge, transitionSpec, label = "sEdge")
    val shadowCol by animateColorAsState(rating.shadowColor, transitionSpec, label = "shadow")
    val lobeRatio by animateFloatAsState(
        targetValue = rating.lobeRatio,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "lobeRatio"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "StarAmbientFloat")
    val primaryFloatRot by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "primaryFloatRot"
    )
    val primaryFloatScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "primaryFloatScale"
    )
    val secondaryFloatRot by infiniteTransition.animateFloat(
        initialValue = 18f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "secondaryFloatRot"
    )
    val secondaryFloatScale by infiniteTransition.animateFloat(
        initialValue = 1.04f,
        targetValue = 0.98f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "secondaryFloatScale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(starSize)
            .graphicsLayer {
                scaleX = wrapperScale
                scaleY = wrapperScale
                rotationZ = megaRotation
            }
    ) {
        // Soft ambient radial aura behind star
        Box(
            modifier = Modifier
                .fillMaxSize(0.84f)
                .blur(26.dp)
                .alpha(0.36f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(pMid, Color.Transparent)
                    )
                )
        )

        // Subtle drop-shadow under primary star
        Box(
            modifier = Modifier
                .fillMaxSize(0.72f)
                .offset(y = 12.dp)
                .blur(22.dp)
                .alpha(0.24f)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(shadowCol, Color.Transparent)
                    )
                )
        )

        // Secondary Stacked Halo Star Layer (feathered & counter-rotating)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .blur(2.5.dp)
                .graphicsLayer {
                    if (!isMegaAnimating) {
                        rotationZ = secondaryFloatRot
                        scaleX = secondaryFloatScale
                        scaleY = secondaryFloatScale
                    }
                }
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension * 0.386f
            val innerR = size.minDimension * 0.38f * lobeRatio + size.minDimension * 0.02f
            val backPath = generateOrganicStarPath(
                cx = cx,
                cy = cy,
                outerRadius = outerR,
                innerRadius = innerR,
                points = 5,
                rotationOffset = (-PI / 2.0).toFloat() + 0.34f
            )
            drawPath(
                path = backPath,
                brush = Brush.radialGradient(
                    0.0f to sCore.copy(alpha = 0.70f),
                    0.65f to sMid.copy(alpha = 0.48f),
                    1.0f to sEdge.copy(alpha = 0.25f),
                    center = Offset(cx, cy),
                    radius = outerR * 1.15f
                )
            )
        }

        // Primary Foreground Fluid Star Layer
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (!isMegaAnimating) {
                        rotationZ = primaryFloatRot
                        scaleX = primaryFloatScale
                        scaleY = primaryFloatScale
                    }
                }
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension * 0.38f
            val innerR = outerR * lobeRatio
            val frontPath = generateOrganicStarPath(
                cx = cx,
                cy = cy,
                outerRadius = outerR,
                innerRadius = innerR,
                points = 5,
                rotationOffset = (-PI / 2.0).toFloat()
            )
            drawPath(
                path = frontPath,
                brush = Brush.radialGradient(
                    0.0f to pCore,
                    0.58f to pMid,
                    1.0f to pEdge.copy(alpha = 0.92f),
                    center = Offset(size.width * 0.47f, size.height * 0.55f),
                    radius = outerR * 1.18f
                )
            )
        }
    }
}

private fun generateOrganicStarPath(
    cx: Float,
    cy: Float,
    outerRadius: Float,
    innerRadius: Float,
    points: Int = 5,
    rotationOffset: Float = (-PI / 2.0).toFloat()
): Path {
    val totalSteps = 180
    val path = Path()
    for (i in 0..totalSteps) {
        val theta = (i.toFloat() / totalSteps) * (2f * PI.toFloat())
        val wave = cos(points * theta)
        val r = innerRadius + (outerRadius - innerRadius) * (0.5f + 0.5f * wave)
        val angle = theta + rotationOffset
        val x = cx + r * cos(angle)
        val y = cy + r * sin(angle)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

@Composable
private fun TactilePillRatingSlider(
    steps: List<StarRatingStep>,
    selectedIndex: Int,
    enabled: Boolean,
    onDraggingChange: (Boolean) -> Unit,
    onStepSelected: (Int) -> Unit
) {
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()

    val animatedProgress = remember { Animatable(selectedIndex.toFloat()) }
    var dragging by remember { mutableStateOf(false) }

    LaunchedEffect(selectedIndex) {
        if (!dragging) {
            animatedProgress.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val activeStep = steps[animatedProgress.value.roundToInt().coerceIn(0, steps.lastIndex)]
    val sliderStartColor by animateColorAsState(
        targetValue = activeStep.sliderStart,
        animationSpec = tween(350, easing = FastOutSlowInEasing),
        label = "sliderStart"
    )
    val sliderEndColor by animateColorAsState(
        targetValue = activeStep.sliderEnd,
        animationSpec = tween(350, easing = FastOutSlowInEasing),
        label = "sliderEnd"
    )

    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1.08f else 1f,
        animationSpec = tween(150),
        label = "thumbScale"
    )

    // 48dp minimum touch wrapper surrounding the 34dp visual pill track for accessibility
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("rate_tactile_slider")
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx() }
        val trackHeight = 34.dp
        val paddingPx = with(density) { 3.dp.toPx() }
        val thumbSize = 28.dp
        val thumbRadiusPx = with(density) { (thumbSize / 2).toPx() }
        val usableTravel = (trackWidthPx - (paddingPx * 2f) - (thumbRadiusPx * 2f)).coerceAtLeast(1f)

        val currentProgress = animatedProgress.value.coerceIn(0f, steps.lastIndex.toFloat())
        val ratio = currentProgress / steps.lastIndex.toFloat()
        val thumbCenterPx = paddingPx + thumbRadiusPx + (ratio * usableTravel)
        val fillWidthPx = (thumbCenterPx + thumbRadiusPx - paddingPx).coerceAtLeast(thumbRadiusPx * 2f)
        val fillWidthDp = with(density) { fillWidthPx.toDp() }
        val thumbOffsetX = with(density) { (thumbCenterPx - thumbRadiusPx).roundToInt() }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(CircleShape)
                .background(TrackBg)
                .pointerInput(enabled, trackWidthPx, usableTravel, isRtl) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val logicalX = if (isRtl) trackWidthPx - offset.x else offset.x
                        val rel = ((logicalX - paddingPx - thumbRadiusPx) / usableTravel).coerceIn(0f, 1f)
                        val targetIdx = (rel * steps.lastIndex).roundToInt().coerceIn(0, steps.lastIndex)
                        onStepSelected(targetIdx)
                        scope.launch {
                            animatedProgress.animateTo(
                                targetValue = targetIdx.toFloat(),
                                animationSpec = spring(
                                    dampingRatio = 0.62f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    }
                }
                .pointerInput(enabled, trackWidthPx, usableTravel, isRtl) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            onDraggingChange(true)
                            val logicalX = if (isRtl) trackWidthPx - offset.x else offset.x
                            val rel = ((logicalX - paddingPx - thumbRadiusPx) / usableTravel).coerceIn(0f, 1f)
                            val raw = rel * steps.lastIndex
                            scope.launch { animatedProgress.snapTo(raw) }
                            onStepSelected(raw.roundToInt().coerceIn(0, steps.lastIndex))
                        },
                        onDragEnd = {
                            dragging = false
                            onDraggingChange(false)
                            val targetIdx = animatedProgress.value.roundToInt().coerceIn(0, steps.lastIndex)
                            onStepSelected(targetIdx)
                            scope.launch {
                                animatedProgress.animateTo(
                                    targetValue = targetIdx.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = 0.62f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        },
                        onDragCancel = {
                            dragging = false
                            onDraggingChange(false)
                            val targetIdx = animatedProgress.value.roundToInt().coerceIn(0, steps.lastIndex)
                            scope.launch {
                                animatedProgress.animateTo(targetIdx.toFloat())
                            }
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val logicalX = if (isRtl) trackWidthPx - change.position.x else change.position.x
                            val rel = ((logicalX - paddingPx - thumbRadiusPx) / usableTravel).coerceIn(0f, 1f)
                            val raw = rel * steps.lastIndex
                            scope.launch { animatedProgress.snapTo(raw) }
                            onStepSelected(raw.roundToInt().coerceIn(0, steps.lastIndex))
                        }
                    )
                }
        ) {
            // Active Gradient Pill Fill with subtle inner glossy top highlight
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 3.dp)
                    .widthIn(min = 28.dp)
                    .size(width = fillWidthDp, height = 28.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(sliderStartColor, sliderEndColor)
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.25f))
                        .align(Alignment.TopCenter)
                )
            }

            // 6 Discrete Track Step Dots
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val dotRadius = 1.75.dp.toPx()
                for (i in steps.indices) {
                    val stepRatio = i.toFloat() / steps.lastIndex.toFloat()
                    val dotX = paddingPx + thumbRadiusPx + (stepRatio * usableTravel)
                    val drawX = if (isRtl) size.width - dotX else dotX
                    val dotColor = when {
                        i < currentProgress - 0.15f -> Color.Black.copy(alpha = 0.18f)
                        i > currentProgress + 0.15f -> Color(0xFFD5D4D2)
                        else -> Color.Transparent
                    }
                    if (dotColor != Color.Transparent) {
                        drawCircle(
                            color = dotColor,
                            radius = dotRadius,
                            center = Offset(drawX, cy)
                        )
                    }
                }
            }

            // Circular White Thumb with inner dot
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(thumbOffsetX, 0) }
                    .size(thumbSize)
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .shadow(6.dp, CircleShape, spotColor = Color.Black.copy(alpha = 0.18f))
                    .clip(CircleShape)
                    .background(Color.White)
            ) {
                Box(
                    modifier = Modifier
                        .size(3.5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFD6D4D0))
                )
            }
        }
    }
}

private fun openPlayStore(context: Context) {
    val packageName = context.packageName
    try {
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NO_HISTORY or
                    Intent.FLAG_ACTIVITY_NEW_DOCUMENT or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                    Intent.FLAG_ACTIVITY_NEW_TASK
            )
        }
        context.startActivity(marketIntent)
    } catch (_: Exception) {
        try {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        } catch (_: Exception) {
            ToastUtil.show(context, context.getString(R.string.could_not_open_playstore), Toast.LENGTH_SHORT)
        }
    }
}
