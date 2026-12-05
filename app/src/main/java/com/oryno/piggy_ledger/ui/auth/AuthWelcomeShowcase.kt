package com.oryno.piggy_ledger.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.oryno.piggy_ledger.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class GrainPoint(
    val nx: Float,
    val ny: Float,
    val radiusPx: Float,
    val alpha: Float
)

@Composable
fun AuthWelcomeShowcase(
    onGetStartedClick: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    // Keep top status bar icons light over the dark/pink top while bottom nav bar icons are dark over white
    DisposableEffect(view) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        if (controller != null) {
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = true
        }
        onDispose {
            if (controller != null) {
                if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
                if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
            }
        }
    }

    var contentVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        contentVisible = true
    }

    val density = LocalDensity.current
    var rootTopY by remember { mutableStateOf(0f) }
    var rootHeightPx by remember { mutableStateOf(0f) }
    var heroTitleTopY by remember { mutableStateOf<Float?>(null) }

    val whiteTransitionStartFraction by remember(rootTopY, rootHeightPx, heroTitleTopY, density) {
        androidx.compose.runtime.derivedStateOf {
            val h = rootHeightPx
            val titleY = heroTitleTopY
            if (h > 0f && titleY != null) {
                val gapAboveHeadingPx = with(density) { 4.dp.toPx() }
                ((titleY - rootTopY - gapAboveHeadingPx) / h).coerceIn(0.48f, 0.84f)
            } else {
                0.68f
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .onGloballyPositioned { coords ->
                rootTopY = coords.positionInRoot().y
                rootHeightPx = coords.size.height.toFloat()
            }
    ) {
        val isCompactWidth = maxWidth < 360.dp
        val isCompactHeight = maxHeight < 640.dp
        val isWideScreen = maxWidth >= 600.dp

        PinkStromalBackground(
            whiteSolidFraction = whiteTransitionStartFraction,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = if (isCompactHeight) 14.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val horizontalPad = if (isCompactWidth) 18.dp else 24.dp

            // Top-center Brand Launcher Logo + "Piggy Ledger"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad)
                    .padding(top = 6.dp)
                    .testTag("auth_brand_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.lchr_logo_fit),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier
                        .size(if (isCompactWidth) 30.dp else 34.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    color = Color.White,
                    fontSize = if (isCompactWidth) 17.sp else 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp
                )
            }

            Spacer(modifier = Modifier.weight(0.58f))

            // Interactive 3D Cylindrical Wheel Text & Icon Reveal anchored on screen edge (LTR/RTL)
            CylindricalFeatureWheel(
                isCompactWidth = isCompactWidth,
                isCompactHeight = isCompactHeight,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.weight(0.42f))

            // Lower third hero copy over white + smoky pink thermal floor
            Column(
                modifier = Modifier
                    .padding(horizontal = horizontalPad)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val titleSize = when {
                    isCompactWidth -> 28.sp
                    isWideScreen -> 38.sp
                    else -> 32.sp
                }
                val titleLineHeight = when {
                    isCompactWidth -> 34.sp
                    isWideScreen -> 44.sp
                    else -> 38.sp
                }
                val subtitleSize = when {
                    isCompactWidth -> 14.5.sp
                    isWideScreen -> 17.sp
                    else -> 15.5.sp
                }
                val subtitleLineHeight = when {
                    isCompactWidth -> 21.sp
                    isWideScreen -> 25.sp
                    else -> 23.sp
                }

                val entranceEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
                AnimatedVisibility(
                    visible = contentVisible,
                    enter = fadeIn(tween(durationMillis = 650, easing = entranceEasing)) +
                        slideInVertically(
                            initialOffsetY = { it / 4 },
                            animationSpec = tween(durationMillis = 650, easing = entranceEasing)
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .testTag("auth_hero_message"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Bold Motivating Title
                        Text(
                            text = stringResource(R.string.auth_hero_single_title),
                            color = Color(0xFF0F172A),
                            fontSize = titleSize,
                            lineHeight = titleLineHeight,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.6).sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    heroTitleTopY = coords.positionInRoot().y
                                }
                                .testTag("auth_hero_title")
                        )

                        Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 12.dp))

                        // Bold Crisp Motivating Subtitle
                        Text(
                            text = stringResource(R.string.auth_hero_single_subtitle),
                            color = Color(0xFF334155),
                            fontSize = subtitleSize,
                            lineHeight = subtitleLineHeight,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("auth_hero_subtitle")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 16.dp else 24.dp))

            // Single Get Started Pill Button (opens Sign Up / Sign In bottom sheet)
            val buttonHeight = if (isCompactHeight) 54.dp else 58.dp
            Surface(
                onClick = onGetStartedClick,
                modifier = Modifier
                    .padding(horizontal = horizontalPad)
                    .widthIn(max = 500.dp)
                    .fillMaxWidth()
                    .height(buttonHeight)
                    .padding(bottom = 2.dp)
                    .testTag("auth_welcome_get_started_button"),
                shape = CircleShape,
                color = Color(0xFF141219),
                contentColor = Color.White,
                border = BorderStroke(1.dp, Color(0xFF272430)),
                shadowElevation = 4.dp
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.auth_get_started),
                        fontSize = if (isCompactWidth) 15.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Pink stromal aurora background matching the reference diagonal luminous beam aesthetic,
 * blending smoothly into a luminous white lower half where wobbling smoky pink thermal plumes
 * curl and drift organically.
 */
@Composable
fun PinkStromalBackground(
    modifier: Modifier = Modifier,
    whiteSolidFraction: Float = 0.68f
) {
    val transition = rememberInfiniteTransition(label = "pinkStromalTransition")

    val phaseA by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "stromalPhaseA"
    )
    val phaseB by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "stromalPhaseB"
    )
    val phaseC by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 17600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "stromalPhaseC"
    )
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stromalBreath"
    )

    val grainPoints = remember {
        val rng = Random(20261202)
        List(750) {
            GrainPoint(
                nx = rng.nextFloat(),
                ny = rng.nextFloat(),
                radiusPx = 0.7f + rng.nextFloat() * 1.1f,
                alpha = 0.025f + rng.nextFloat() * 0.045f
            )
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val baseDim = maxOf(w, h)

        // Deep dark atmospheric base for the upper thermal visual beam
        drawRect(color = Color(0xFF030205))

        // Layer 1: Wide outer magenta/crimson stromal envelope sweeping upper-right -> lower-left-center
        val outerDriftX = sin(phaseA) * w * 0.06f
        val outerDriftY = cos(phaseB) * h * 0.04f
        val outerCenter = Offset(w * 0.56f + outerDriftX, h * 0.29f + outerDriftY)

        withTransform({
            rotate(degrees = -28f + sin(phaseB) * 4f, pivot = outerCenter)
            scale(scaleX = 0.80f, scaleY = 1.46f, pivot = outerCenter)
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFF4D8D).copy(alpha = 0.78f + 0.08f * breath),
                        0.32f to Color(0xFFF43F5E).copy(alpha = 0.64f),
                        0.60f to Color(0xFF9D174D).copy(alpha = 0.42f),
                        0.82f to Color(0xFF3B0721).copy(alpha = 0.18f),
                        1.0f to Color.Transparent
                    ),
                    center = outerCenter,
                    radius = baseDim * 0.64f
                ),
                center = outerCenter,
                radius = baseDim * 0.64f
            )
        }

        // Layer 2: Upper-right bright rising plume flowing upward along the diagonal channel
        val upperCenter = Offset(
            x = w * 0.68f + cos(phaseA) * w * 0.07f,
            y = h * 0.13f + sin(phaseA) * h * 0.05f
        )
        withTransform({
            rotate(degrees = -24f + cos(phaseA) * 5f, pivot = upperCenter)
            scale(scaleX = 0.68f, scaleY = 1.34f, pivot = upperCenter)
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFFB3CE).copy(alpha = 0.80f),
                        0.28f to Color(0xFFFF5C97).copy(alpha = 0.56f),
                        0.62f to Color(0xFFBE185D).copy(alpha = 0.28f),
                        1.0f to Color.Transparent
                    ),
                    center = upperCenter,
                    radius = baseDim * 0.46f
                ),
                center = upperCenter,
                radius = baseDim * 0.46f
            )
        }

        // Layer 3: Luminous blush-white & soft rose core bloom (center of the diagonal wave)
        val coreCenter = Offset(
            x = w * 0.48f + sin(phaseB) * w * 0.08f,
            y = h * 0.37f + cos(phaseA) * h * 0.04f
        )
        withTransform({
            rotate(degrees = -32f + sin(phaseA) * 6f, pivot = coreCenter)
            scale(scaleX = 0.70f, scaleY = 1.24f, pivot = coreCenter)
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFFEEF4).copy(alpha = 0.88f + 0.08f * breath),
                        0.22f to Color(0xFFFFBDD6).copy(alpha = 0.78f),
                        0.48f to Color(0xFFFF5C97).copy(alpha = 0.54f),
                        0.76f to Color(0xFF831843).copy(alpha = 0.22f),
                        1.0f to Color.Transparent
                    ),
                    center = coreCenter,
                    radius = baseDim * (0.42f + 0.03f * breath)
                ),
                center = coreCenter,
                radius = baseDim * (0.42f + 0.03f * breath)
            )
        }

        // Layer 4: Secondary diagonal drift filament near left-mid flank for organic stromal motion
        val flankCenter = Offset(
            x = w * 0.24f + cos(phaseB) * w * 0.07f,
            y = h * 0.32f + sin(phaseB) * h * 0.05f
        )
        withTransform({
            rotate(degrees = -22f, pivot = flankCenter)
            scale(scaleX = 0.76f, scaleY = 1.24f, pivot = flankCenter)
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFB7185).copy(alpha = 0.44f),
                        0.45f to Color(0xFF9D174D).copy(alpha = 0.24f),
                        1.0f to Color.Transparent
                    ),
                    center = flankCenter,
                    radius = baseDim * 0.35f
                ),
                center = flankCenter,
                radius = baseDim * 0.35f
            )
        }

        // Smooth top-center dark corner shield behind centered logo + brand title
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF030205).copy(alpha = 0.72f),
                    0.55f to Color(0xFF030205).copy(alpha = 0.28f),
                    1.0f to Color.Transparent
                ),
                center = Offset(w * 0.5f, 0f),
                radius = w * 0.72f
            )
        )

        // Subtle atmospheric film grain across the upper two-thirds pink stromal region
        for (pt in grainPoints) {
            if (pt.ny <= whiteSolidFraction) {
                drawCircle(
                    color = Color(0xFFFFEBF2).copy(alpha = pt.alpha),
                    radius = pt.radiusPx,
                    center = Offset(pt.nx * w, pt.ny * h)
                )
            }
        }

        // White misty transition ending ~4dp above the hero heading so thermal pink fills the upper ~2/3
        val solidStart = whiteSolidFraction.coerceIn(0.48f, 0.84f)
        val fadeBand = (76.dp.toPx() / h.coerceAtLeast(1f)).coerceIn(0.06f, 0.16f)
        val transparentEnd = (solidStart - fadeBand).coerceAtLeast(0.35f)
        val midBlushStop = (transparentEnd + (solidStart - transparentEnd) * 0.52f)
        val nearWhiteStop = (transparentEnd + (solidStart - transparentEnd) * 0.85f)

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    transparentEnd to Color.Transparent,
                    midBlushStop to Color(0xFFFFEFF5).copy(alpha = 0.62f),
                    nearWhiteStop to Color(0xFFFFFFFF).copy(alpha = 0.94f),
                    solidStart to Color.White,
                    1.0f to Color.White
                )
            )
        )

        // Wobbling Pink Thermal Smoke Leaks curling through the white lower third section
        val smokeLeftCenter = Offset(
            x = w * (0.24f + 0.14f * sin(phaseA) + 0.06f * cos(phaseC * 2f)),
            y = h * (0.70f + 0.04f * cos(phaseB) + 0.025f * sin(phaseA * 2f))
        )
        withTransform({
            rotate(degrees = -18f + 16f * sin(phaseC), pivot = smokeLeftCenter)
            scale(
                scaleX = 1.25f + 0.18f * sin(phaseB * 2f),
                scaleY = 0.78f + 0.14f * cos(phaseA),
                pivot = smokeLeftCenter
            )
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFF5C97).copy(alpha = 0.24f + 0.04f * breath),
                        0.40f to Color(0xFFFF9EC2).copy(alpha = 0.18f),
                        0.72f to Color(0xFFFFD6E5).copy(alpha = 0.11f),
                        1.0f to Color.Transparent
                    ),
                    center = smokeLeftCenter,
                    radius = baseDim * 0.34f
                ),
                center = smokeLeftCenter,
                radius = baseDim * 0.34f
            )
        }

        val smokeRightCenter = Offset(
            x = w * (0.76f + 0.12f * cos(phaseB) + 0.05f * sin(phaseA * 2f)),
            y = h * (0.69f + 0.05f * sin(phaseC * 2f) + 0.02f * cos(phaseB))
        )
        withTransform({
            rotate(degrees = 24f + 18f * cos(phaseA), pivot = smokeRightCenter)
            scale(
                scaleX = 1.18f + 0.16f * cos(phaseC * 2f),
                scaleY = 0.82f + 0.14f * sin(phaseB),
                pivot = smokeRightCenter
            )
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFF43F5E).copy(alpha = 0.21f + 0.04f * breath),
                        0.42f to Color(0xFFFF85B3).copy(alpha = 0.16f),
                        0.75f to Color(0xFFFFCFE1).copy(alpha = 0.10f),
                        1.0f to Color.Transparent
                    ),
                    center = smokeRightCenter,
                    radius = baseDim * 0.32f
                ),
                center = smokeRightCenter,
                radius = baseDim * 0.32f
            )
        }

        val smokeCenterMist = Offset(
            x = w * (0.50f + 0.17f * sin(phaseC) + 0.05f * cos(phaseA * 2f)),
            y = h * (0.77f + 0.05f * sin(phaseA + phaseB))
        )
        withTransform({
            rotate(degrees = 10f + 22f * sin(phaseB), pivot = smokeCenterMist)
            scale(
                scaleX = 1.38f + 0.20f * sin(phaseA),
                scaleY = 0.72f + 0.15f * cos(phaseC * 2f),
                pivot = smokeCenterMist
            )
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFF7AA8).copy(alpha = 0.19f),
                        0.45f to Color(0xFFFFB8D2).copy(alpha = 0.14f),
                        0.80f to Color(0xFFFFE5EF).copy(alpha = 0.08f),
                        1.0f to Color.Transparent
                    ),
                    center = smokeCenterMist,
                    radius = baseDim * 0.30f
                ),
                center = smokeCenterMist,
                radius = baseDim * 0.30f
            )
        }

        val smokeLowerLeftWisp = Offset(
            x = w * (0.20f + 0.12f * cos(phaseA * 1.5f)),
            y = h * (0.87f + 0.04f * cos(phaseB * 2f))
        )
        withTransform({
            rotate(degrees = -26f + 15f * cos(phaseB), pivot = smokeLowerLeftWisp)
            scale(scaleX = 1.3f, scaleY = 0.70f, pivot = smokeLowerLeftWisp)
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFB7185).copy(alpha = 0.16f),
                        0.55f to Color(0xFFFFC2D9).copy(alpha = 0.10f),
                        1.0f to Color.Transparent
                    ),
                    center = smokeLowerLeftWisp,
                    radius = baseDim * 0.25f
                ),
                center = smokeLowerLeftWisp,
                radius = baseDim * 0.25f
            )
        }

        val smokeLowerRightWisp = Offset(
            x = w * (0.82f + 0.10f * sin(phaseB * 1.4f)),
            y = h * (0.86f + 0.04f * sin(phaseC * 2f))
        )
        withTransform({
            rotate(degrees = 20f + 16f * sin(phaseA), pivot = smokeLowerRightWisp)
            scale(scaleX = 1.25f, scaleY = 0.72f, pivot = smokeLowerRightWisp)
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFF4D8D).copy(alpha = 0.15f),
                        0.55f to Color(0xFFFFBBD4).copy(alpha = 0.09f),
                        1.0f to Color.Transparent
                    ),
                    center = smokeLowerRightWisp,
                    radius = baseDim * 0.24f
                ),
                center = smokeLowerRightWisp,
                radius = baseDim * 0.24f
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
