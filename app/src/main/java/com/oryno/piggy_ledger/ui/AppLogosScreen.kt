package com.oryno.piggy_ledger.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.ui.paywall.PaywallFeatureIds
import com.oryno.piggy_ledger.ui.paywall.PaywallReason
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private enum class PageTransitionState {
    WHEEL,
    OPENING,
    PAGE,
    CLOSING
}

private data class SplashDroplet(
    val angle: Float,
    val dist: Float,
    val speed: Float,
    val gravity: Float,
    val radius: Float
)

@Composable
fun AppLogosScreen(
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit
) {
    val isPremium by viewModel.isPremium.collectAsStateWithLifecycle()
    val savedIconKey by viewModel.selectedAppIcon.collectAsStateWithLifecycle()
    val context = LocalContext.current

    BackHandler { onBack() }

    AppLogosContent(
        isPremium = isPremium,
        currentIconKey = savedIconKey,
        onBack = onBack,
        onApplyIcon = { iconKey ->
            PiggyAnalytics.trackEvent(
                "app_logo_apply_clicked",
                mapOf("icon_key" to iconKey, "is_premium" to isPremium)
            )
            if (!isPremium) {
                PiggyAnalytics.trackEvent(
                    "app_logo_paywall_triggered",
                    mapOf("icon_key" to iconKey)
                )
                viewModel.openPaywall(
                    startFeatureId = PaywallFeatureIds.PRO_THEMES,
                    reason = PaywallReason.GATED_TAP
                )
            } else {
                PiggyAnalytics.trackEvent(
                    "app_logo_applied",
                    mapOf("icon_key" to iconKey)
                )
                viewModel.setSelectedAppIcon(iconKey)
                Toast.makeText(
                    context,
                    context.getString(R.string.app_logos_saved_restart),
                    Toast.LENGTH_SHORT
                ).show()
                AppIconHelper.applyAppIcon(context, iconKey, restart = true)
            }
        }
    )
}

@Composable
fun AppLogosContent(
    isPremium: Boolean,
    currentIconKey: String,
    onBack: () -> Unit,
    onApplyIcon: (String) -> Unit
) {
    val icons = AppIconHelper.AVAILABLE_ICONS
    val initialIndex = remember(currentIconKey) {
        icons.indexOfFirst { it.key == currentIconKey }.coerceAtLeast(0)
    }

    var scrollPos by remember(initialIndex) { mutableFloatStateOf(initialIndex.toFloat()) }
    var targetScrollPos by remember(initialIndex) { mutableFloatStateOf(initialIndex.toFloat()) }
    var velocity by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var activePulse by remember { mutableFloatStateOf(0f) }

    var pageTransitionState by remember { mutableStateOf(PageTransitionState.WHEEL) }
    var pageProgress by remember { mutableFloatStateOf(0f) }
    var selectedLogoIndex by remember(initialIndex) { mutableIntStateOf(initialIndex) }
    var splashDroplets by remember { mutableStateOf<List<SplashDroplet>>(emptyList()) }

    BackHandler(enabled = pageTransitionState != PageTransitionState.WHEEL) {
        pageTransitionState = PageTransitionState.CLOSING
    }

    val needsPhysicsFrame =
        activePulse > 0f ||
            pageTransitionState == PageTransitionState.OPENING ||
            pageTransitionState == PageTransitionState.CLOSING ||
            (!isDragging && pageTransitionState == PageTransitionState.WHEEL &&
                (abs(velocity) > 0.001f || abs(targetScrollPos - scrollPos) > 0.0005f))

    LaunchedEffect(needsPhysicsFrame) {
        if (!needsPhysicsFrame) {
            if (!isDragging && pageTransitionState == PageTransitionState.WHEEL && abs(velocity) <= 0.001f) {
                scrollPos = targetScrollPos
            }
            return@LaunchedEffect
        }
        var lastFrameNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                val dt = if (lastFrameNanos == 0L) {
                    0.016f
                } else {
                    ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                }
                lastFrameNanos = frameNanos

                if (activePulse > 0f) {
                    activePulse = maxOf(0f, activePulse - dt * 1.9f)
                }

                when (pageTransitionState) {
                    PageTransitionState.OPENING -> {
                        pageProgress = minOf(1f, pageProgress + dt * 1.45f)
                        if (pageProgress >= 1f) {
                            pageTransitionState = PageTransitionState.PAGE
                        }
                    }

                    PageTransitionState.CLOSING -> {
                        pageProgress = maxOf(0f, pageProgress - dt * 1.75f)
                        if (pageProgress <= 0f) {
                            pageTransitionState = PageTransitionState.WHEEL
                        }
                    }

                    PageTransitionState.WHEEL,
                    PageTransitionState.PAGE -> Unit
                }

                if (!isDragging && pageTransitionState == PageTransitionState.WHEEL) {
                    if (abs(velocity) > 0.001f) {
                        targetScrollPos += velocity * dt
                        velocity *= 0.08f.pow(dt)
                        if (abs(velocity) < 0.04f) {
                            velocity = 0f
                            targetScrollPos = targetScrollPos.roundToInt().toFloat()
                        }
                    }
                    scrollPos += (targetScrollPos - scrollPos) * minOf(1f, dt * 10f)
                    if (abs(velocity) <= 0.001f && abs(targetScrollPos - scrollPos) <= 0.0005f) {
                        scrollPos = targetScrollPos
                    }
                }
            }
        }
    }

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val statusBarTopDp = with(density) { statusBarTopPx.toDp() }
    val navBarBottomDp = with(density) { navBarBottomPx.toDp() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFAF8FA))
            .testTag("app_logos_screen")
    ) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val widthPx = with(density) { screenWidth.toPx() }
        val heightPx = with(density) { screenHeight.toPx() }

        val centerX = widthPx / 2f
        val centerY = heightPx * 0.47f
        val baseRadiusPx = minOf(widthPx * 0.36f, heightPx * 0.195f, with(density) { 152.dp.toPx() })
        val verticalStepPx = baseRadiusPx * 2.52f

        val edgePullEase = if (pageProgress < 0.5f) {
            4f * pageProgress * pageProgress * pageProgress
        } else {
            1f - (-2f * pageProgress + 2f).pow(3) / 2f
        }

        fun openSelectedLogoPage() {
            if (pageTransitionState != PageTransitionState.WHEEL) return
            val snappedIdx = scrollPos.roundToInt()
            scrollPos = snappedIdx.toFloat()
            targetScrollPos = snappedIdx.toFloat()
            selectedLogoIndex = snappedIdx
            val selectedIcon = icons[wrapIndex(snappedIdx, icons.size)]
            PiggyAnalytics.trackEvent(
                "app_logo_preview_opened",
                mapOf("icon_key" to selectedIcon.key)
            )
            splashDroplets = spawnLiquidOilDroplets(baseRadiusPx, density.density)
            pageTransitionState = PageTransitionState.OPENING
        }

        // Layer 1: Screen 1 parallax wheel canvas (background gradient + mist-pink edge circles)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("app_logos_options_row")
                .pointerInput(verticalStepPx, centerX, centerY, baseRadiusPx) {
                    var lastDragTimeNanos = 0L
                    detectVerticalDragGestures(
                        onDragStart = {
                            if (pageTransitionState != PageTransitionState.WHEEL) return@detectVerticalDragGestures
                            isDragging = true
                            velocity = 0f
                            lastDragTimeNanos = System.nanoTime()
                        },
                        onVerticalDrag = { change, dragAmount ->
                            if (!isDragging || pageTransitionState != PageTransitionState.WHEEL) {
                                return@detectVerticalDragGestures
                            }
                            change.consume()
                            scrollPos -= dragAmount / verticalStepPx
                            targetScrollPos = scrollPos
                            val nowNanos = System.nanoTime()
                            val stepDt = maxOf(0.008f, (nowNanos - lastDragTimeNanos) / 1_000_000_000f)
                            velocity = -(dragAmount / verticalStepPx) / stepDt
                            lastDragTimeNanos = nowNanos
                        },
                        onDragEnd = {
                            if (!isDragging) return@detectVerticalDragGestures
                            isDragging = false
                            if (pageTransitionState == PageTransitionState.WHEEL) {
                                targetScrollPos = (scrollPos + velocity * 0.18f).roundToInt().toFloat()
                                velocity = 0f
                            }
                        },
                        onDragCancel = {
                            if (!isDragging) return@detectVerticalDragGestures
                            isDragging = false
                            if (pageTransitionState == PageTransitionState.WHEEL) {
                                targetScrollPos = (scrollPos + velocity * 0.18f).roundToInt().toFloat()
                                velocity = 0f
                            }
                        }
                    )
                }
                .pointerInput(centerX, centerY, baseRadiusPx, verticalStepPx) {
                    detectTapGestures { pt ->
                        if (pageTransitionState != PageTransitionState.WHEEL) return@detectTapGestures
                        val distCenter = hypot(pt.x - centerX, pt.y - centerY)
                        if (distCenter <= baseRadiusPx * 1.15f) {
                            openSelectedLogoPage()
                        } else if (
                            pt.y > centerY + baseRadiusPx * 0.95f &&
                            pt.y < centerY + verticalStepPx + baseRadiusPx * 1.2f
                        ) {
                            targetScrollPos = scrollPos.roundToInt().toFloat() + 1f
                        } else if (pt.y < centerY - baseRadiusPx * 0.95f) {
                            targetScrollPos = scrollPos.roundToInt().toFloat() - 1f
                        } else {
                            targetScrollPos = scrollPos.roundToInt().toFloat()
                        }
                    }
                }
        ) {
            val pullEdgeBaseOffsetPx = with(density) { 48.dp.toPx() }
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Background vertical gradient matching HTML (#FDFBFC -> #FAF8FA -> #FDF4F8)
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFFFDFBFC),
                            0.5f to Color(0xFFFAF8FA),
                            1.0f to Color(0xFFFDF4F8)
                        )
                    )
                )

                // Counter-scrolling mist-pink circles peeking on left & right edges
                val edgeSpacing = verticalStepPx * 0.88f
                val counterShift = (scrollPos * edgeSpacing) % edgeSpacing
                val edgeRadius = baseRadiusPx * 0.86f
                val pullOffset = edgePullEase * (edgeRadius * 1.45f + pullEdgeBaseOffsetPx)

                for (row in -2..2) {
                    val ey = centerY + row * edgeSpacing + counterShift

                    val leftX = -edgeRadius * 0.62f - pullOffset
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFFFFF1F6).copy(alpha = 0.95f),
                                0.55f to Color(0xFFFCE7F3).copy(alpha = 0.82f),
                                1.0f to Color(0xFFF9A8D4).copy(alpha = 0.36f)
                            ),
                            center = Offset(leftX + edgeRadius * 0.25f, ey - edgeRadius * 0.14f),
                            radius = edgeRadius
                        ),
                        radius = edgeRadius,
                        center = Offset(leftX, ey)
                    )

                    val rightX = size.width + edgeRadius * 0.62f + pullOffset
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFFFFF1F6).copy(alpha = 0.95f),
                                0.55f to Color(0xFFFCE7F3).copy(alpha = 0.82f),
                                1.0f to Color(0xFFF9A8D4).copy(alpha = 0.36f)
                            ),
                            center = Offset(rightX - edgeRadius * 0.25f, ey - edgeRadius * 0.14f),
                            radius = edgeRadius
                        ),
                        radius = edgeRadius,
                        center = Offset(rightX, ey)
                    )
                }
            }

            // Layer 2: Center vertical parallax wheel of real Piggy Ledger app logo drawables
            val baseIdx = floor(scrollPos).toInt()
            val frac = scrollPos - baseIdx
            val shadowOffsetPx = with(density) { 10.dp.toPx() }

            for (offset in -2..2) {
                val virtualIdx = baseIdx + offset
                val wrappedIdx = wrapIndex(virtualIdx, icons.size)
                val option = icons[wrappedIdx]
                val relPos = offset - frac
                val cy = centerY + relPos * verticalStepPx

                val distFromCenter = abs(relPos)
                val focusFactor = maxOf(0f, 1f - distFromCenter * 0.85f)
                var scale = 0.90f + 0.10f * focusFactor
                if (distFromCenter < 0.35f && activePulse > 0f) {
                    scale += sin(activePulse * PI.toFloat()) * 0.045f
                }
                val rPx = baseRadiusPx * scale
                val nonCenterAlpha = if (distFromCenter > 0.35f) {
                    maxOf(0f, 1f - edgePullEase * 1.4f)
                } else {
                    1f
                }

                if (nonCenterAlpha <= 0.01f) continue

                val rDp = with(density) { rPx.toDp() }
                val diameterDp = rDp * 2f

                // Soft circular floor shadow underneath each logo circle
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (centerX - rPx).roundToInt(),
                                y = (cy + shadowOffsetPx * focusFactor - rPx).roundToInt()
                            )
                        }
                        .size(diameterDp)
                        .graphicsLayer { alpha = nonCenterAlpha }
                        .clip(CircleShape)
                        .background(Color(0xFF111827).copy(alpha = 0.04f + 0.05f * focusFactor))
                )

                // Circular white logo card with real app icon image
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (centerX - rPx).roundToInt(),
                                y = (cy - rPx).roundToInt()
                            )
                        }
                        .size(diameterDp)
                        .graphicsLayer { alpha = nonCenterAlpha }
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(
                            interactionSource = remember(option.key) { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button
                        ) {
                            if (pageTransitionState != PageTransitionState.WHEEL) return@clickable
                            when {
                                abs(relPos) < 0.35f -> openSelectedLogoPage()
                                relPos >= 0.35f -> targetScrollPos = scrollPos.roundToInt().toFloat() + 1f
                                else -> targetScrollPos = scrollPos.roundToInt().toFloat() - 1f
                            }
                        }
                        .testTag("app_logo_option_${option.key}"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = option.drawableRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }
        }

        // Layer 3: Top header overlay (fades out during Screen 2 splash transition)
        if (edgePullEase < 0.98f) {
            val headerAlpha = (1f - edgePullEase).coerceIn(0f, 1f)
            val topFadeHeightPx = statusBarTopPx + with(density) { 104.dp.toPx() }
            val domeCenterY = statusBarTopPx - with(density) { 20.dp.toPx() }
            val domeRadiusPx = with(density) { 140.dp.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusBarTopDp + 112.dp)
                    .graphicsLayer { alpha = headerAlpha }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0xFFFAF9FB).copy(alpha = 0.96f),
                                0.72f to Color(0xFFFAF9FB).copy(alpha = 0.72f),
                                1.00f to Color(0xFFFAF9FB).copy(alpha = 0.00f)
                            ),
                            startY = 0f,
                            endY = topFadeHeightPx
                        ),
                        size = androidx.compose.ui.geometry.Size(size.width, topFadeHeightPx)
                    )

                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFFFCE7F3).copy(alpha = 0.75f),
                                1.0f to Color(0xFFFCE7F3).copy(alpha = 0.0f)
                            ),
                            center = Offset(centerX, domeCenterY),
                            radius = domeRadiusPx
                        ),
                        radius = domeRadiusPx,
                        center = Offset(centerX, domeCenterY)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = statusBarTopDp + 24.dp, start = 60.dp, end = 60.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val appLogosTitle = stringResource(R.string.big_logo_logos)
                    Text(
                        text = appLogosTitle,
                        color = Color(0xFF111827),
                        fontSize = responsiveTitleSize(18f, appLogosTitle),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("app_logos_wheel_title")
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.app_logos_wheel_subtitle),
                        color = Color(0xFF6B7280),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("app_logos_wheel_subtitle")
                    )
                }
            }
        }

        // Layer 4: Liquid Oil Splash Transition & Screen 2 (Phone Preview + PinkLightStromalBackground mist)
        if (pageProgress > 0.001f) {
            val activeLogo = icons[wrapIndex(selectedLogoIndex, icons.size)]
            val waveAmpPx = with(density) { 34.dp.toPx() }
            val gravityScoopYPx = with(density) { 46.dp.toPx() }
            val ringStrokePx = with(density) { 6.dp.toPx() }
            val splashPath = remember { Path() }

            buildLiquidOilSplashPath(
                path = splashPath,
                cx = centerX,
                cy = centerY,
                baseRadius = baseRadiusPx,
                t = pageProgress,
                canvasWidth = widthPx,
                canvasHeight = heightPx,
                waveAmpPx = waveAmpPx,
                gravityScoopYPx = gravityScoopYPx
            )

            // Soft pink shadow halo behind expanding splash
            if (pageProgress < 0.999f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawPath(
                        path = splashPath,
                        color = Color(0xFFEC4899).copy(alpha = 0.16f * (1f - pageProgress * 0.6f))
                    )
                }
            }

            // Screen 2 container clipped by the organic 64-lobe liquid splash path,
            // hosting the current App Logos screen's PinkLightStromalBackground (top & middle-bottom mist)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        if (pageProgress < 0.999f) {
                            clipPath(splashPath) {
                                this@drawWithContent.drawContent()
                            }
                        } else {
                            drawContent()
                        }
                    }
            ) {
                PinkLightStromalBackground(modifier = Modifier.fillMaxSize())

                val contentReveal = ((pageProgress - 0.48f) / 0.52f).coerceIn(0f, 1f)
                if (contentReveal > 0.01f) {
                    val contentEase = 1f - (1f - contentReveal).pow(3)
                    val slideYDp = 28.dp * (1f - contentEase)
                    val slideYPx = with(density) { slideYDp.toPx() }

                    val rawPhoneW = minOf(screenWidth - 132.dp, 192.dp)
                    val rawPhoneH = rawPhoneW * 2.04f
                    val maxAllowedH = screenHeight * 0.52f
                    val phoneH = if (rawPhoneH > maxAllowedH) maxAllowedH else rawPhoneH
                    val phoneW = if (rawPhoneH > maxAllowedH) phoneH / 2.04f else rawPhoneW
                    val mockupTopY = maxOf(statusBarTopDp + 52.dp, screenHeight * 0.088f)
                    val phoneBottomY = mockupTopY + phoneH + slideYDp

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = contentEase }
                    ) {
                        // Soft radial pink aura behind the phone mockup
                        val phoneWPx = with(density) { phoneW.toPx() }
                        val phoneHPx = with(density) { phoneH.toPx() }
                        val phoneTopYPx = with(density) { (mockupTopY + slideYDp).toPx() }
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val auraCenter = Offset(centerX, phoneTopYPx + phoneHPx * 0.45f)
                            val auraRadius = phoneWPx * 0.95f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color(0xFFEC4899).copy(alpha = 0.14f),
                                        0.65f to Color(0xFFFCE7F3).copy(alpha = 0.30f),
                                        1.0f to Color.Transparent
                                    ),
                                    center = auraCenter,
                                    radius = auraRadius
                                ),
                                radius = auraRadius,
                                center = auraCenter
                            )
                        }

                        // Cloned Phone Mockup with 3x4 app grid and selected icon highlighted at (row=1, col=1)
                        PhoneHomeScreenMockup(
                            selectedLogoDrawableRes = activeLogo.drawableRes,
                            phoneW = phoneW,
                            phoneH = phoneH,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = mockupTopY + slideYDp)
                        )

                        // Preview Title & Subtitle below Phone Mockup (moved ~100px down with bolder subtitle)
                        val titleDownshiftDp = with(density) { 100f.toDp() }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = phoneBottomY + 12.dp + titleDownshiftDp)
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.app_logos_preview_title),
                                color = Color(0xFF111827),
                                fontSize = 18.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("app_logos_title")
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.app_logos_wheel_subtitle),
                                color = Color(0xFF374151),
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("app_logos_subtitle")
                            )
                        }

                        // Cloned Pill Button UI executing the real app's save/apply logic
                        val btnW = minOf(screenWidth - 48.dp, 340.dp)
                        Surface(
                            onClick = {
                                if (pageTransitionState == PageTransitionState.PAGE ||
                                    pageTransitionState == PageTransitionState.OPENING
                                ) {
                                    onApplyIcon(activeLogo.key)
                                }
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = navBarBottomDp + 26.dp)
                                .graphicsLayer { translationY = slideYPx * 0.4f }
                                .width(btnW)
                                .height(54.dp)
                                .testTag("app_logos_save_button"),
                            shape = RoundedCornerShape(27.dp),
                            color = Color(0xFF111827),
                            contentColor = Color.White,
                            shadowElevation = 10.dp
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.app_logos_save_cta),
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Splash outer pink crest stroke + 26 flying liquid droplets
            if (pageProgress < 0.88f) {
                val popEase = 1f - (1f - minOf(1f, pageProgress * 1.35f)).pow(3)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (pageProgress < 0.85f) {
                        drawPath(
                            path = splashPath,
                            color = Color(0xFFFCE7F3).copy(alpha = (1f - pageProgress / 0.85f) * 0.9f),
                            style = Stroke(width = ringStrokePx)
                        )
                    }

                    val dropAlpha = (1f - maxOf(0f, (pageProgress - 0.55f) / 0.33f)).coerceIn(0f, 1f)
                    if (dropAlpha > 0.01f) {
                        for (sp in splashDroplets) {
                            val travel = sp.dist + sp.speed * popEase
                            val dx = centerX + cos(sp.angle) * travel
                            val dy = centerY + sin(sp.angle) * travel + 0.5f * sp.gravity * (pageProgress * pageProgress)
                            val dr = sp.radius * (1f - pageProgress * 0.45f)
                            if (dr > 0.5f) {
                                drawCircle(
                                    color = Color(0xFFEC4899).copy(alpha = 0.18f * dropAlpha),
                                    radius = dr + 2f,
                                    center = Offset(dx, dy + 2f)
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = dropAlpha),
                                    radius = dr,
                                    center = Offset(dx, dy)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top-left persistent back chevron matching HTML (24, 26) across both Wheel and Preview screens
        Box(
            modifier = Modifier
                .offset(x = 12.dp, y = statusBarTopDp + 20.dp)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button
                ) {
                    if (pageTransitionState == PageTransitionState.PAGE ||
                        pageTransitionState == PageTransitionState.OPENING
                    ) {
                        pageTransitionState = PageTransitionState.CLOSING
                    } else {
                        onBack()
                    }
                }
                .testTag("app_logos_back_button"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(36.dp)
                    .graphicsLayer {
                        if (isRtl) scaleX = -1f
                    }
            ) {
                val s = size.minDimension / 36f
                val chevron = Path().apply {
                    moveTo(14f * s, 10f * s)
                    lineTo(6f * s, 18f * s)
                    lineTo(14f * s, 26f * s)
                }
                drawPath(
                    path = chevron,
                    color = Color(0xFF111827),
                    style = Stroke(
                        width = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@Composable
private fun PhoneHomeScreenMockup(
    selectedLogoDrawableRes: Int,
    phoneW: androidx.compose.ui.unit.Dp,
    phoneH: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val bezelR = phoneW * 0.16f
    val inset = 5.dp
    val scrW = phoneW - inset * 2
    val scrH = phoneH - inset * 2
    val scrR = maxOf(12.dp, bezelR - 4.dp)

    val cols = 3
    val rows = 4
    val padX = 14.dp
    val gapX = 10.dp
    val gapY = 12.dp
    val gridW = scrW - padX * 2
    val iconSize = floor(((gridW - gapX * (cols - 1)) / cols).value).dp
    val iconR = iconSize * 0.26f
    val totalGridH = iconSize * rows + gapY * (rows - 1)
    val gridTopOffset = 26.dp + maxOf(4.dp, (scrH - 52.dp - totalGridH) * 0.25f)

    Box(
        modifier = modifier
            .size(width = phoneW, height = phoneH)
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(bezelR),
                spotColor = Color(0xFF111827).copy(alpha = 0.35f)
            )
            .clip(RoundedCornerShape(bezelR))
            .background(Color(0xFF18181B))
            .padding(inset)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(scrR))
                .background(Color(0xFFF4F4F6))
        ) {
            // Dynamic Island pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .width(phoneW * 0.32f)
                    .height(9.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF18181B))
            )

            // 3x4 app icon grid with selected app icon at row 1, col 1
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = gridTopOffset, start = padX, end = padX),
                verticalArrangement = Arrangement.spacedBy(gapY),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (r in 0 until rows) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gapX),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (c in 0 until cols) {
                            val isSelected = r == 1 && c == 1
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(iconSize)
                                        .shadow(
                                            elevation = 4.dp,
                                            shape = RoundedCornerShape(iconR),
                                            spotColor = Color(0xFFEC4899).copy(alpha = 0.5f)
                                        )
                                        .clip(RoundedCornerShape(iconR))
                                        .background(Color.White)
                                        .border(1.5.dp, Color(0xFFEC4899), RoundedCornerShape(iconR))
                                        .testTag("app_logos_hero_preview"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = selectedLogoDrawableRes),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(iconR))
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(iconSize)
                                        .clip(RoundedCornerShape(iconR))
                                        .background(Color(0xFFDCDFE5))
                                )
                            }
                        }
                    }
                }
            }

            // Bottom home indicator bar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.5.dp)
                    .width(phoneW * 0.36f)
                    .height(3.5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFA1A1AA))
            )
        }
    }
}

private fun wrapIndex(idx: Int, length: Int): Int {
    return ((idx % length) + length) % length
}

private fun spawnLiquidOilDroplets(r: Float, densityScale: Float): List<SplashDroplet> {
    val count = 26
    val rng = Random(System.nanoTime())
    return List(count) { i ->
        val angle = (i.toFloat() / count) * (2f * PI.toFloat()) + (rng.nextFloat() - 0.5f) * 0.25f
        val speed = r * (0.9f + rng.nextFloat() * 1.45f)
        SplashDroplet(
            angle = angle,
            dist = r * (0.65f + rng.nextFloat() * 0.25f),
            speed = speed,
            gravity = (340f + rng.nextFloat() * 240f) * densityScale,
            radius = (5f + rng.nextFloat() * 12f) * densityScale
        )
    }
}

private fun buildLiquidOilSplashPath(
    path: Path,
    cx: Float,
    cy: Float,
    baseRadius: Float,
    t: Float,
    canvasWidth: Float,
    canvasHeight: Float,
    waveAmpPx: Float,
    gravityScoopYPx: Float
) {
    path.reset()
    val floodEase = if (t < 0.5f) {
        4f * t * t * t
    } else {
        1f - (-2f * t + 2f).pow(3) / 2f
    }
    val maxCoverR = hypot(canvasWidth, canvasHeight) * 1.15f
    val currentR = baseRadius + (maxCoverR - baseRadius) * floodEase
    val waveAmp = sin(minOf(1f, t * 1.15f) * PI.toFloat()) * waveAmpPx
    val gravityScoopY = sin(minOf(1f, t) * PI.toFloat()) * gravityScoopYPx

    val lobes = 64
    for (i in 0..lobes) {
        val theta = (i.toFloat() / lobes) * (2f * PI.toFloat())
        val downwardPull = maxOf(0f, sin(theta)) * waveAmp * 1.35f
        val harmonicRipple =
            sin(theta * 5f + t * 9f) * (waveAmp * 0.42f) +
                cos(theta * 3f - t * 6f) * (waveAmp * 0.35f)
        val rad = currentR + downwardPull + harmonicRipple
        val px = cx + cos(theta) * rad
        val py = cy + gravityScoopY + sin(theta) * rad
        if (i == 0) {
            path.moveTo(px, py)
        } else {
            path.lineTo(px, py)
        }
    }
    path.close()
}
