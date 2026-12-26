package com.oryno.piggy_ledger.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.oryno.piggy_ledger.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Exact color tokens cloned from Scooped_Vivid_Pink_Card_Mist_0f6753d7.html
private val CarouselBg = Color(0xFFFFFFFF)
private val CarouselCardSurface = Color(0xFFF8F9FB)
private val CarouselIconTile = Color(0xFFEFF1F5)
private val CarouselOnSurface = Color(0xFF181A1F)
private val CarouselOnSurfaceVariant = Color(0xFF6E737D)
private val CarouselPillBg = Color(0xFFE4E7ED)
private val CarouselPillBorder = Color(0xFFD8DCE4)
private val CarouselPillText = Color(0xFFDC2626)
private val CarouselOutline = Color(0xFF181A1F).copy(alpha = 0.06f)
private val CarouselEmblemPink = Color(0xFFDB2777)
private val CarouselMistPink = Color(0xFFEC4899)
private val CarouselDotInactive = Color(0xFFD5D9E0)
private val CarouselTimerTrack = Color(0xFFE3E6EC)
private val CarouselChevronMuted = Color(0xFF8A909A)

private const val SLIDE_COUNT = 3
private const val HERO_RATIO = 0.80f
private const val AUTO_ADVANCE_MS = 3500f
private const val SPRING_STIFFNESS = 148f
private const val SPRING_DAMPING = 22f

private val ClockRingEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val ClockSweepEasing = CubicBezierEasing(0.34f, 1.36f, 0.24f, 1f)
private val EyeBlinkEasing = CubicBezierEasing(0.34f, 1.36f, 0.24f, 1f)
private val EyeSlashEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val SmoothEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

private enum class SecurityEmblemType { CLOCK, BIOMETRIC, EYE }

private data class SecuritySlideItem(
    val index: Int,
    val title: String,
    val description: String,
    val statusText: String,
    val icon: ImageVector,
    val emblemType: SecurityEmblemType,
    val testTag: String,
    val onClick: () -> Unit
)

private data class SlotGeometry(
    val yPx: Float,
    val heightPx: Float,
    val heroHeightPx: Float,
    val smallHeightPx: Float,
    val zIndex: Float,
    val alpha: Float,
    val scale: Float
)

private fun getSlotOffset(slideIndex: Int, pos: Float): Float {
    val raw = ((slideIndex - pos) % SLIDE_COUNT + SLIDE_COUNT) % SLIDE_COUNT
    return if (raw >= SLIDE_COUNT - 0.5f) raw - SLIDE_COUNT else raw
}

private fun smoothstep(rawT: Float): Float {
    val t = rawT.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun computeSlotGeometry(offset: Float, containerHeightPx: Float, gapPx: Float): SlotGeometry {
    val totalGaps = gapPx * (SLIDE_COUNT - 1)
    val usableH = max(200f, containerHeightPx - totalGaps)
    val heroH = usableH * HERO_RATIO
    val smallH = (usableH * (1f - HERO_RATIO)) / (SLIDE_COUNT - 1)

    return when {
        offset <= 0f -> {
            val t = smoothstep(-offset)
            val h = heroH + (smallH - heroH) * t
            val y = -(smallH + gapPx) * t
            val z = 10f - (t * 5f).roundToInt()
            SlotGeometry(
                yPx = y,
                heightPx = h,
                heroHeightPx = heroH,
                smallHeightPx = smallH,
                zIndex = z,
                alpha = 1f - t * 0.28f,
                scale = 1f - t * 0.015f
            )
        }
        offset <= 1f -> {
            val t = smoothstep(offset)
            val h = heroH + (smallH - heroH) * t
            val y = (heroH + gapPx) * t
            val z = if (offset < 0.5f) 12f else 9f
            SlotGeometry(
                yPx = y,
                heightPx = h,
                heroHeightPx = heroH,
                smallHeightPx = smallH,
                zIndex = z,
                alpha = 1f,
                scale = 1f
            )
        }
        else -> {
            val t = smoothstep(min(1f, offset - 1f))
            val y1 = heroH + gapPx
            val y2 = heroH + gapPx + smallH + gapPx
            val y = y1 + (y2 - y1) * t
            val wrapFade = if (offset > 1.65f) max(0f, 1f - (offset - 1.65f) / 0.35f) else 1f
            SlotGeometry(
                yPx = y,
                heightPx = smallH,
                heroHeightPx = heroH,
                smallHeightPx = smallH,
                zIndex = 6f,
                alpha = wrapFade,
                scale = 1f
            )
        }
    }
}

@Composable
fun SecurityCarouselContent(
    isBiometricEnabled: Boolean,
    isScreenshotProtected: Boolean,
    lockTimeoutSeconds: Long,
    onNavigateToTimeout: () -> Unit,
    onNavigateToBiometric: () -> Unit,
    onNavigateToScreenProtection: () -> Unit,
    modifier: Modifier = Modifier,
    autoAdvanceEnabled: Boolean = true
) {
    val enabledText = stringResource(R.string.security_status_enabled)
    val disabledText = stringResource(R.string.security_status_disabled)

    val slides = listOf(
        SecuritySlideItem(
            index = 0,
            title = stringResource(R.string.lock_timeout),
            description = stringResource(R.string.lock_timeout_desc),
            statusText = formatTimeout(lockTimeoutSeconds),
            icon = Icons.Outlined.Schedule,
            emblemType = SecurityEmblemType.CLOCK,
            testTag = "security_lock_timeout_card",
            onClick = onNavigateToTimeout
        ),
        SecuritySlideItem(
            index = 1,
            title = stringResource(R.string.biometric_lock),
            description = stringResource(R.string.biometric_lock_desc),
            statusText = if (isBiometricEnabled) enabledText else disabledText,
            icon = Icons.Default.Fingerprint,
            emblemType = SecurityEmblemType.BIOMETRIC,
            testTag = "security_biometric_lock_card",
            onClick = onNavigateToBiometric
        ),
        SecuritySlideItem(
            index = 2,
            title = stringResource(R.string.screenshot_protection),
            description = stringResource(R.string.screenshot_protection_desc),
            statusText = if (isScreenshotProtected) enabledText else disabledText,
            icon = Icons.Outlined.VisibilityOff,
            emblemType = SecurityEmblemType.EYE,
            testTag = "security_screen_protection_card",
            onClick = onNavigateToScreenProtection
        )
    )

    var currentPos by remember { mutableFloatStateOf(0f) }
    var targetPos by remember { mutableFloatStateOf(0f) }
    var velocity by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragStartPos by remember { mutableFloatStateOf(0f) }
    var dragVelocitySlides by remember { mutableFloatStateOf(0f) }
    var lastDragNanos by remember { mutableStateOf(0L) }
    var activeSlideIndex by remember { mutableIntStateOf(0) }
    var springRunToken by remember { mutableIntStateOf(0) }
    var timerResetToken by remember { mutableIntStateOf(0) }
    val timerProgressAnim = remember { Animatable(0f) }

    val triggerSpring: (Float) -> Unit = { newTarget ->
        targetPos = newTarget
        val nextActive = ((newTarget.roundToInt() % SLIDE_COUNT) + SLIDE_COUNT) % SLIDE_COUNT
        activeSlideIndex = nextActive
        springRunToken++
        timerResetToken++
    }

    // Demand-driven 60/120fps M3 Expressive spring settler: runs only while moving, zero idle churn
    LaunchedEffect(springRunToken, isDragging) {
        if (isDragging) return@LaunchedEffect
        var prevNanos = 0L
        while (true) {
            var settled = false
            withFrameNanos { nowNanos ->
                if (prevNanos == 0L) {
                    prevNanos = nowNanos
                    return@withFrameNanos
                }
                val dt = ((nowNanos - prevNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                prevNanos = nowNanos

                val displacement = targetPos - currentPos
                val springForce = displacement * SPRING_STIFFNESS
                val dampingForce = -velocity * SPRING_DAMPING
                velocity += (springForce + dampingForce) * dt
                currentPos += velocity * dt

                if (abs(displacement) < 0.0008f && abs(velocity) < 0.0008f) {
                    currentPos = targetPos
                    velocity = 0f
                    settled = true
                }
            }
            if (settled) break
        }
    }

    // Smooth GPU-driven 3.5s auto-advance timer bar per active card
    LaunchedEffect(activeSlideIndex, isDragging, timerResetToken, autoAdvanceEnabled) {
        timerProgressAnim.snapTo(0f)
        if (!autoAdvanceEnabled || isDragging) return@LaunchedEffect
        timerProgressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = AUTO_ADVANCE_MS.toInt(), easing = { it })
        )
        if (!isDragging) {
            triggerSpring(targetPos.roundToInt() + 1f)
        }
    }

    val timerProgress = timerProgressAnim.value

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(CarouselBg)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        val stageMaxWidth = maxWidth
        val stageMaxHeight = maxHeight
        val isCompactScreen = stageMaxWidth <= 400.dp || stageMaxHeight <= 620.dp
        val cardRadius = if (isCompactScreen) 24.dp else 28.dp
        val heroPadding = if (isCompactScreen) 22.dp else 28.dp
        val emblemDiscSize = if (isCompactScreen) 175.dp else 220.dp
        val emblemIconSize = if (isCompactScreen) 128.dp else 148.dp
        val gapDp = 10.dp
        val density = LocalDensity.current
        val gapPx = with(density) { gapDp.toPx() }
        val maxStageHeight = if (isCompactScreen) 540.dp else 610.dp
        val stageGap = if (isCompactScreen) 14.dp else 16.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = if (isCompactScreen) 4.dp else 12.dp)
                .padding(top = 6.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(minOf(stageMaxHeight - 20.dp, maxStageHeight).coerceAtLeast(360.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(stageGap)
            ) {
                // Vertical Carousel Viewport
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(cardRadius))
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    isDragging = true
                                    velocity = 0f
                                    dragStartPos = currentPos
                                    dragVelocitySlides = 0f
                                    lastDragNanos = System.nanoTime()
                                },
                                onDragCancel = {
                                    isDragging = false
                                    triggerSpring(dragStartPos.roundToInt().toFloat())
                                },
                                onDragEnd = {
                                    isDragging = false
                                    val movedSlides = currentPos - dragStartPos
                                    velocity = dragVelocitySlides
                                    val nextTarget = when {
                                        movedSlides > 0.16f || dragVelocitySlides > 0.65f ->
                                            floor(dragStartPos) + 1f
                                        movedSlides < -0.16f || dragVelocitySlides < -0.65f ->
                                            ceil(dragStartPos) - 1f
                                        else -> dragStartPos.roundToInt().toFloat()
                                    }
                                    triggerSpring(nextTarget)
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    val now = System.nanoTime()
                                    val dragScale = (size.height * 0.58f).coerceAtLeast(180f)
                                    val deltaSlides = -dragAmount / dragScale
                                    val dtSec = ((now - lastDragNanos) / 1_000_000_000f).coerceAtLeast(0.008f)
                                    dragVelocitySlides = deltaSlides / dtSec
                                    currentPos += deltaSlides
                                    lastDragNanos = now
                                }
                            )
                        }
                ) {
                    val containerHeightPx = with(density) { maxHeight.toPx() }
                    val shape = RoundedCornerShape(cardRadius)

                    slides.forEach { slide ->
                        val offset = getSlotOffset(slide.index, currentPos)
                        val geometry = computeSlotGeometry(offset, containerHeightPx, gapPx)
                        val expansionRatio = ((geometry.heightPx - geometry.smallHeightPx) /
                            max(1f, geometry.heroHeightPx - geometry.smallHeightPx)).coerceIn(0f, 1f)
                        val heroOpacity = ((expansionRatio - 0.42f) / 0.42f).coerceIn(0f, 1f)
                        val compressedOpacity = ((0.45f - expansionRatio) / 0.35f).coerceIn(0f, 1f)
                        val isActive = slide.index == activeSlideIndex

                        SecurityCarouselSlideCard(
                            slide = slide,
                            shape = shape,
                            heroPadding = heroPadding,
                            emblemDiscSize = emblemDiscSize,
                            emblemIconSize = emblemIconSize,
                            geometry = geometry,
                            offset = offset,
                            expansionRatio = expansionRatio,
                            heroOpacity = heroOpacity,
                            compressedOpacity = compressedOpacity,
                            isActive = isActive,
                            timerProgress = if (isActive) timerProgress else 0f,
                            onCardClick = {
                                val snappedOffset = getSlotOffset(slide.index, targetPos.roundToInt().toFloat())
                                if (abs(snappedOffset) > 0.1f) {
                                    triggerSpring(targetPos.roundToInt() + snappedOffset)
                                } else {
                                    slide.onClick()
                                }
                            },
                            onChevronClick = { slide.onClick() }
                        )
                    }
                }

                // Minimalist Bottom Pagination Pill
                Surface(
                    shape = CircleShape,
                    color = CarouselCardSurface,
                    border = BorderStroke(1.dp, CarouselOutline),
                    modifier = Modifier.testTag("security_carousel_pagination")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0 until SLIDE_COUNT) {
                            val isDotActive = i == activeSlideIndex
                            val dotWidth by animateDpAsState(
                                targetValue = if (isDotActive) 26.dp else 8.dp,
                                animationSpec = tween(durationMillis = 420, easing = ClockSweepEasing),
                                label = "securityDotWidth"
                            )
                            val dotColor by animateColorAsState(
                                targetValue = if (isDotActive) CarouselOnSurface else CarouselDotInactive,
                                animationSpec = tween(durationMillis = 280),
                                label = "securityDotColor"
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        role = Role.Tab
                                    ) {
                                        val currentIdx = ((targetPos.roundToInt() % SLIDE_COUNT) + SLIDE_COUNT) % SLIDE_COUNT
                                        var diff = i - currentIdx
                                        if (diff < 0) diff += SLIDE_COUNT
                                        triggerSpring(targetPos.roundToInt() + diff.toFloat())
                                    }
                                    .padding(vertical = 6.dp)
                                    .testTag("security_carousel_dot_$i")
                                    .semantics {
                                        contentDescription = slides[i].title
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(dotWidth)
                                        .height(5.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                            }
                        }
                    }
                }

                // Subtle Swipe Guidance Caption
                val hintFontSp = (stageMaxWidth.value * 0.029f).coerceIn(10f, 13f)
                Text(
                    text = stringResource(R.string.security_carousel_swipe_hint),
                    color = CarouselOnSurfaceVariant,
                    fontSize = hintFontSp.sp,
                    lineHeight = (hintFontSp * 1.4f).sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.01.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SecurityCarouselSlideCard(
    slide: SecuritySlideItem,
    shape: RoundedCornerShape,
    heroPadding: androidx.compose.ui.unit.Dp,
    emblemDiscSize: androidx.compose.ui.unit.Dp,
    emblemIconSize: androidx.compose.ui.unit.Dp,
    geometry: SlotGeometry,
    offset: Float,
    expansionRatio: Float,
    heroOpacity: Float,
    compressedOpacity: Float,
    isActive: Boolean,
    timerProgress: Float,
    onCardClick: () -> Unit,
    onChevronClick: () -> Unit
) {
    val density = LocalDensity.current
    val parallaxY = with(density) { (offset * 24f).dp.toPx() }
    val heroShiftY = with(density) { ((1f - heroOpacity) * 10f).dp.toPx() }
    val emblemScale = 0.86f + expansionRatio * 0.18f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(geometry.zIndex)
            .layout { measurable, constraints ->
                val exactHeight = geometry.heightPx.roundToInt().coerceAtLeast(1)
                val placeable = measurable.measure(
                    Constraints(
                        minWidth = constraints.maxWidth,
                        maxWidth = constraints.maxWidth,
                        minHeight = exactHeight,
                        maxHeight = exactHeight
                    )
                )
                layout(placeable.width, exactHeight) {
                    placeable.placeRelative(0, geometry.yPx.roundToInt())
                }
            }
            .graphicsLayer {
                scaleX = geometry.scale
                scaleY = geometry.scale
                alpha = geometry.alpha
            }
            .clip(shape)
            .background(CarouselCardSurface, shape)
            .border(1.dp, CarouselOutline, shape)
            .clickable(onClick = onCardClick)
            .testTag(slide.testTag)
    ) {
        // Compressed Row (visible in the 20% squished zone)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = compressedOpacity }
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(CarouselIconTile),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = slide.icon,
                        contentDescription = null,
                        tint = CarouselOnSurface,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = slide.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CarouselOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CarouselPillBg)
                        .border(1.dp, CarouselPillBorder, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = slide.statusText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CarouselPillText,
                        maxLines = 1
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = CarouselChevronMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Expanded Hero Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = heroOpacity
                    translationY = heroShiftY
                }
        ) {
            // Scooped Vivid Pink Atmospheric Mist Wash (smooth GPU multi-stop gradients)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = parallaxY * 0.4f
                    }
            ) {
                drawScoopedPinkMistWash()
            }

            // Centered Pink Animated Emblem Watermark
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 52.dp)
                    .graphicsLayer {
                        translationY = parallaxY
                        scaleX = emblemScale
                        scaleY = emblemScale
                        alpha = 0.72f
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.size(emblemDiscSize),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedSecurityEmblem(
                        type = slide.emblemType,
                        isActive = isActive,
                        modifier = Modifier.size(emblemIconSize)
                    )
                }
            }

            // Foreground Hero Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(heroPadding),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Row: Status Pill aligned to end
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CarouselPillBg)
                            .border(1.dp, CarouselPillBorder, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = slide.statusText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.15).sp,
                            color = CarouselPillText,
                            maxLines = 1
                        )
                    }
                }

                // Bottom Row: Title & Description + Chevron & Per-Card Timer Track
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = slide.title,
                            fontSize = responsiveTitleSize(22f, slide.title, minSp = 18f, maxSp = 23f),
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.4).sp,
                            lineHeight = 27.sp,
                            color = CarouselOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = slide.description,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = CarouselOnSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onChevronClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = slide.title,
                                tint = CarouselOnSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Per-card auto-advance timer track (56dp x 4dp)
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(CarouselTimerTrack)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(timerProgress)
                                    .clip(CircleShape)
                                    .background(CarouselOnSurface)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawScoopedPinkMistWash() {
    val w = size.width
    val h = size.height
    val center = Offset(w * 0.50f, h * 0.36f)
    val baseRadius = max(w, h) * 0.56f

    // Soft elliptical vivid-pink radial mist (feathered to zero)
    withTransform({
        scale(scaleX = 1.18f, scaleY = 0.88f, pivot = center)
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to CarouselMistPink.copy(alpha = 0.17f),
                0.38f to CarouselEmblemPink.copy(alpha = 0.10f),
                0.70f to CarouselEmblemPink.copy(alpha = 0.03f),
                1.0f to Color.Transparent,
                center = center,
                radius = baseRadius
            ),
            radius = baseRadius,
            center = center
        )
    }

    // Soft vertical atmospheric scoop matching the HTML linear gradient wash
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to CarouselMistPink.copy(alpha = 0.04f),
            0.52f to CarouselEmblemPink.copy(alpha = 0.09f),
            0.78f to CarouselEmblemPink.copy(alpha = 0.03f),
            1.0f to Color.Transparent,
            startY = 0f,
            endY = h
        ),
        size = Size(w, h)
    )
}

@Composable
private fun AnimatedSecurityEmblem(
    type: SecurityEmblemType,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    when (type) {
        SecurityEmblemType.CLOCK -> AnimatedClockEmblem(isActive = isActive, modifier = modifier)
        SecurityEmblemType.BIOMETRIC -> AnimatedBiometricEmblem(isActive = isActive, modifier = modifier)
        SecurityEmblemType.EYE -> AnimatedEyeEmblem(isActive = isActive, modifier = modifier)
    }
}

@Composable
private fun AnimatedClockEmblem(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val ringProgress = remember { Animatable(0f) }
    val minuteProgress = remember { Animatable(0f) }
    val hourProgress = remember { Animatable(0f) }

    LaunchedEffect(isActive) {
        if (isActive) {
            ringProgress.snapTo(0f)
            minuteProgress.snapTo(0f)
            hourProgress.snapTo(0f)
            launch { ringProgress.animateTo(1f, tween(1100, easing = ClockRingEasing)) }
            launch { minuteProgress.animateTo(1f, tween(2600, easing = ClockSweepEasing)) }
            launch { hourProgress.animateTo(1f, tween(2600, easing = ClockRingEasing)) }
        } else {
            ringProgress.snapTo(1f)
            minuteProgress.snapTo(1f)
            hourProgress.snapTo(1f)
        }
    }

    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val strokeW = 1.4f * u
        val center = Offset(12f * u, 12f * u)
        val radius = 9f * u

        // Outer ring draws once
        drawArc(
            color = CarouselEmblemPink.copy(alpha = 0.3f + 0.7f * ringProgress.value),
            startAngle = -90f,
            sweepAngle = 360f * ringProgress.value,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Sweeping minute hand
        rotate(degrees = 360f * minuteProgress.value, pivot = center) {
            drawLine(
                color = CarouselEmblemPink,
                start = center,
                end = Offset(12f * u, 7f * u),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }

        // Hour hand
        rotate(degrees = 45f * hourProgress.value, pivot = center) {
            drawLine(
                color = CarouselEmblemPink,
                start = center,
                end = Offset(15.5f * u, 14f * u),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

private val BioGroupAPaths = listOf(
    "M12 10a2 2 0 0 0-2 2c0 1.02-.1 2.51-.26 4",
    "M17.29 21.02c.12-.6.43-2.3.5-3.02",
    "M21.8 16c.2-2 .131-5.354 0-6",
    "M8.65 22c.21-.66.45-1.32.57-2"
)

private val BioGroupBPaths = listOf(
    "M14 13.12c0 2.38 0 6.38-1 8.88",
    "M2 12a10 10 0 0 1 18-6",
    "M5 19.5C5.5 18 6 15 6 12a6 6 0 0 1 .34-2",
    "M9 6.8a6 6 0 0 1 9 5.2v2"
)

private data class MeasuredSvgPath(val path: Path, val measure: PathMeasure, val length: Float)

private fun parseMeasuredPath(svg: String): MeasuredSvgPath {
    val path = PathParser().parsePathString(svg).toPath()
    val measure = PathMeasure().apply { setPath(path, false) }
    return MeasuredSvgPath(path = path, measure = measure, length = measure.length)
}

@Composable
private fun AnimatedBiometricEmblem(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val groupAParsed = remember { BioGroupAPaths.map(::parseMeasuredPath) }
    val groupBParsed = remember { BioGroupBPaths.map(::parseMeasuredPath) }
    val scratchSegment = remember { Path() }

    val progressA = remember { Animatable(0f) }
    val progressB = remember { Animatable(0f) }
    val dotAlpha = remember { Animatable(0f) }

    LaunchedEffect(isActive) {
        if (isActive) {
            progressA.snapTo(0f)
            progressB.snapTo(0f)
            dotAlpha.snapTo(0f)
            launch {
                delay(150L)
                progressA.animateTo(1f, tween(1350, easing = ClockRingEasing))
            }
            launch {
                delay(400L)
                progressB.animateTo(1f, tween(1350, easing = ClockRingEasing))
            }
            launch {
                delay(550L)
                dotAlpha.animateTo(1f, tween(800, easing = SmoothEaseInOut))
            }
        } else {
            progressA.snapTo(1f)
            progressB.snapTo(1f)
            dotAlpha.snapTo(1f)
        }
    }

    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = 1.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)

        scale(scaleX = u, scaleY = u, pivot = Offset.Zero) {
            val scaledStroke = Stroke(width = 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)

            val pA = progressA.value
            if (pA > 0f) {
                val colorA = CarouselEmblemPink.copy(alpha = pA)
                for (item in groupAParsed) {
                    scratchSegment.reset()
                    item.measure.getSegment(0f, item.length * pA, scratchSegment, true)
                    drawPath(scratchSegment, color = colorA, style = scaledStroke)
                }
            }

            val pB = progressB.value
            if (pB > 0f) {
                val colorB = CarouselEmblemPink.copy(alpha = pB)
                for (item in groupBParsed) {
                    scratchSegment.reset()
                    item.measure.getSegment(0f, item.length * pB, scratchSegment, true)
                    drawPath(scratchSegment, color = colorB, style = scaledStroke)
                }
            }

            val dAlpha = dotAlpha.value
            if (dAlpha > 0f) {
                drawCircle(
                    color = CarouselEmblemPink.copy(alpha = dAlpha),
                    radius = 0.7f,
                    center = Offset(2f, 16f)
                )
            }
        }
        // Keep stroke unused warning clean — drawing occurs cleanly in scaled SVG space
        stroke.width
    }
}

@Composable
private fun AnimatedEyeEmblem(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val eyePath = remember {
        PathParser().parsePathString("M2 12s3.6-6.5 10-6.5S22 12 22 12s-3.6 6.5-10 6.5S2 12 2 12Z").toPath()
    }
    val timeline = remember { Animatable(0f) }

    LaunchedEffect(isActive) {
        if (isActive) {
            timeline.snapTo(0f)
            timeline.animateTo(1f, tween(2800, easing = { it }))
        } else {
            timeline.snapTo(1f)
        }
    }

    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val t = timeline.value

        val eyeScaleY = when {
            t <= 0.28f -> 1f
            t <= 0.36f -> 1f + (0.06f - 1f) * EyeBlinkEasing.transform((t - 0.28f) / 0.08f)
            t <= 0.45f -> 0.06f + (1.05f - 0.06f) * EyeBlinkEasing.transform((t - 0.36f) / 0.09f)
            t <= 0.52f -> 1.05f + (1f - 1.05f) * EyeBlinkEasing.transform((t - 0.45f) / 0.07f)
            else -> 1f
        }

        val pupilDx = when {
            t <= 0.46f -> 0f
            t <= 0.58f -> -1.3f * SmoothEaseInOut.transform((t - 0.46f) / 0.12f)
            t <= 0.68f -> -1.3f + 2.6f * SmoothEaseInOut.transform((t - 0.58f) / 0.10f)
            t <= 0.76f -> 1.3f * (1f - SmoothEaseInOut.transform((t - 0.68f) / 0.08f))
            else -> 0f
        }

        val slashProgress = if (t <= 0.74f) {
            0f
        } else {
            EyeSlashEasing.transform(((t - 0.74f) / 0.26f).coerceIn(0f, 1f))
        }

        scale(scaleX = u, scaleY = u, pivot = Offset.Zero) {
            val eyeStroke = Stroke(width = 1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            withTransform({
                scale(scaleX = 1f, scaleY = eyeScaleY, pivot = Offset(12f, 12f))
            }) {
                drawPath(eyePath, color = CarouselEmblemPink, style = eyeStroke)
                translate(left = pupilDx) {
                    drawCircle(
                        color = CarouselEmblemPink,
                        radius = 3f,
                        center = Offset(12f, 12f),
                        style = eyeStroke
                    )
                }
            }

            if (slashProgress > 0f) {
                val endX = 3.5f + (20.5f - 3.5f) * slashProgress
                val endY = 3.5f + (20.5f - 3.5f) * slashProgress
                drawLine(
                    color = CarouselEmblemPink.copy(alpha = min(1f, slashProgress * 4f)),
                    start = Offset(3.5f, 3.5f),
                    end = Offset(endX, endY),
                    strokeWidth = 1.6f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
