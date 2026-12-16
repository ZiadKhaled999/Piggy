package com.oryno.piggy_ledger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.oryno.piggy_ledger.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun SolutionsReviewSlide(
    onFinished: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalCards = SOLUTION_CARDS.size
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var activeIndex by remember { mutableIntStateOf(0) }
    var swipesCompleted by remember { mutableIntStateOf(0) }
    var isAnimatingSwipe by remember { mutableStateOf(false) }
    var isFinaleRunning by remember { mutableStateOf(false) }
    var handDismissed by remember { mutableStateOf(false) }
    var stackHidden by remember { mutableStateOf(false) }
    var paginationHidden by remember { mutableStateOf(false) }
    var waterDropActive by remember { mutableStateOf(false) }
    var isDraggingFront by remember { mutableStateOf(false) }
    var swipingOutIndex by remember { mutableStateOf<Int?>(null) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackScreen("onboarding_social_proof_reviews")
    }

    BackHandler(enabled = !isFinaleRunning) {
        onBack()
    }

    // Synchronous drag delta + smooth snap/finale animatables
    var rawDragX by remember { mutableFloatStateOf(0f) }
    var rawDragY by remember { mutableFloatStateOf(0f) }
    val frontAnimX = remember { Animatable(0f) }
    val frontAnimY = remember { Animatable(0f) }
    val frontFinaleRot = remember { Animatable(0f) }
    val frontFinaleScale = remember { Animatable(1f) }
    val frontFinaleAlpha = remember { Animatable(1f) }

    // Outgoing swiped card (swipes 1-4)
    val outgoingX = remember { Animatable(0f) }
    val outgoingY = remember { Animatable(0f) }
    val outgoingRot = remember { Animatable(0f) }
    val outgoingAlpha = remember { Animatable(1f) }

    // Liquid white water-drop overlay progress
    val dropCoreProgress = remember { Animatable(0f) }
    val dropRingProgress = remember { Animatable(0f) }
    val dropRingAlpha = remember { Animatable(0.9f) }

    val backgroundBrush = remember {
        Brush.verticalGradient(
            0.00f to SolutionsGradientTop,
            0.36f to SolutionsGradientMid1,
            0.72f to SolutionsGradientMid2,
            1.00f to SolutionsGradientBottom
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .testTag("onboarding_reviews_screen")
    ) {
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val viewportHeight = maxHeight
        val isTablet = maxWidth >= 768.dp
        val isShortLandscape = maxHeight < 520.dp
        val isUltraNarrow = maxWidth <= 350.dp

        val topPad = if (isShortLandscape) 10.dp else (maxHeight * 0.03f).coerceIn(14.dp, 32.dp)
        val bottomPad = if (isShortLandscape) 10.dp else (maxHeight * 0.03f).coerceIn(14.dp, 30.dp)
        val sidePad = (maxWidth * 0.04f).coerceIn(12.dp, 24.dp)

        val titleSize = if (isShortLandscape) {
            (maxHeight.value * 0.042f).coerceIn(17f, 22f).sp
        } else {
            (maxHeight.value * 0.032f).coerceIn(19f, 28f).sp
        }

        val cardWidth = when {
            isTablet -> minOf(410.dp, maxWidth * 0.60f)
            isShortLandscape -> minOf(360.dp, maxWidth * 0.78f)
            isUltraNarrow -> maxWidth * 0.90f
            else -> minOf(350.dp, maxWidth * 0.88f)
        }
        val cardHeight = when {
            isTablet -> (maxHeight * 0.34f).coerceIn(245.dp, 315.dp).coerceAtMost(maxHeight * 0.42f)
            isShortLandscape -> (maxHeight * 0.56f).coerceIn(185.dp, 240.dp).coerceAtMost(maxHeight * 0.60f)
            else -> (maxHeight * 0.38f).coerceIn(230.dp, 305.dp).coerceAtMost(maxHeight * 0.44f)
        }
        val cardWidthPx = with(density) { cardWidth.toPx() }
        val swipeThresholdPx = with(density) { 62.dp.toPx() }
        val maxDragPx = with(density) { 160.dp.toPx() }

        val cardRadius = (maxHeight * 0.024f).coerceIn(18.dp, 24.dp)
        val cardPadV = if (isShortLandscape) 12.dp else (maxHeight * 0.022f).coerceIn(14.dp, 20.dp)
        val cardPadH = when {
            isUltraNarrow -> 14.dp
            isShortLandscape -> 16.dp
            else -> (maxWidth * 0.04f).coerceIn(15.dp, 20.dp)
        }
        val avatarSize = (maxHeight * 0.05f).coerceIn(36.dp, 44.dp)
        val authorNameSize = (maxHeight.value * 0.021f).coerceIn(14.5f, 17f).sp
        val authorRoleSize = (maxHeight.value * 0.015f).coerceIn(11f, 13f).sp
        val bodyTopMargin = if (isShortLandscape) 8.dp else (maxHeight * 0.016f).coerceIn(10.dp, 14.dp)
        val solutionFontSize = (maxHeight.value * 0.0225f).coerceIn(15f, 18.5f).sp

        fun triggerFifthSwipeWaterDropFinale(direction: Int) {
            if (isFinaleRunning) return
            isFinaleRunning = true
            isDraggingFront = false
            handDismissed = true
            paginationHidden = true

            val sign = if (direction >= 0) 1f else -1f
            val startX = rawDragX
            val startY = rawDragY
            val currentDragDp = with(density) { startX.toDp().value }
            val startRot = (currentDragDp * 0.055f).coerceIn(-18f, 18f)
            val startLiftY = minOf(with(density) { 12.dp.toPx() }, abs(startY) * 0.08f) -
                abs(startX) * 0.02f

            val halfGapPx = maxOf(with(density) { 16.dp.toPx() }, (viewportWidthPx - cardWidthPx) * 0.5f)
            val edgeHitXPx = sign * minOf(halfGapPx + with(density) { 6.dp.toPx() }, viewportWidthPx * 0.48f)
            val tiltDeg = sign * (if (isTablet) 11f else 9.5f)

            rawDragX = 0f
            rawDragY = 0f

            scope.launch {
                frontAnimX.snapTo(startX)
                frontAnimY.snapTo(startLiftY)
                frontFinaleRot.snapTo(startRot)
                frontFinaleScale.snapTo(1f)
                frontFinaleAlpha.snapTo(1f)

                val edge1 = launch { frontAnimX.animateTo(edgeHitXPx, tween(250, easing = EdgeImpactEasing)) }
                val edge2 = launch { frontAnimY.animateTo(with(density) { 6.dp.toPx() }, tween(250, easing = EdgeImpactEasing)) }
                val edge3 = launch { frontFinaleRot.animateTo(tiltDeg, tween(250, easing = EdgeImpactEasing)) }
                val edge4 = launch { frontFinaleScale.animateTo(0.98f, tween(250, easing = EdgeImpactEasing)) }
                edge1.join(); edge2.join(); edge3.join(); edge4.join()

                val bounceX = launch { frontAnimX.animateTo(-sign * with(density) { 10.dp.toPx() }, tween(420, easing = ComebackBounceEasing)) }
                val bounceY = launch { frontAnimY.animateTo(with(density) { (-2).dp.toPx() }, tween(420, easing = ComebackBounceEasing)) }
                val bounceRot = launch { frontFinaleRot.animateTo(-sign * 2.2f, tween(420, easing = ComebackBounceEasing)) }
                val bounceScale = launch { frontFinaleScale.animateTo(1.03f, tween(420, easing = ComebackBounceEasing)) }

                delay(170L)
                waterDropActive = true

                launch { frontFinaleAlpha.animateTo(0f, tween(320)) }
                val coreJob = launch { dropCoreProgress.animateTo(1f, tween(780, easing = DropCoreEasing)) }
                val ringJob = launch { dropRingProgress.animateTo(1f, tween(860, easing = DropRingEasing)) }
                launch { dropRingAlpha.animateTo(0f, tween(720)) }
                launch {
                    delay(460L)
                    stackHidden = true
                }

                coreJob.join()
                ringJob.join()
                bounceX.cancel(); bounceY.cancel(); bounceRot.cancel(); bounceScale.cancel()
                onFinished()
            }
        }

        fun advanceForward(direction: Int) {
            if (isAnimatingSwipe || isFinaleRunning) return
            handDismissed = true

            com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent(
                "onboarding_review_card_swiped",
                mapOf(
                    "card_index" to activeIndex,
                    "swipe_number" to (swipesCompleted + 1),
                    "direction" to if (direction >= 0) "right" else "left",
                    "is_final" to (swipesCompleted >= totalCards - 1)
                )
            )

            if (swipesCompleted >= totalCards - 1) {
                swipesCompleted += 1
                triggerFifthSwipeWaterDropFinale(direction)
                return
            }

            isAnimatingSwipe = true
            swipesCompleted += 1

            val oldFrontIndex = activeIndex
            val nextIndex = (activeIndex + 1) % totalCards
            val sign = if (direction >= 0) 1f else -1f

            val startX = rawDragX
            val startY = minOf(with(density) { 12.dp.toPx() }, abs(rawDragY) * 0.08f) -
                abs(startX) * 0.02f
            val startRot = (with(density) { startX.toDp().value } * 0.055f).coerceIn(-18f, 18f)

            rawDragX = 0f
            rawDragY = 0f

            scope.launch {
                frontAnimX.snapTo(0f)
                frontAnimY.snapTo(0f)
                outgoingX.snapTo(startX)
                outgoingY.snapTo(startY)
                outgoingRot.snapTo(startRot)
                outgoingAlpha.snapTo(1f)

                swipingOutIndex = oldFrontIndex
                activeIndex = nextIndex

                val flyX = launch { outgoingX.animateTo(sign * with(density) { 420.dp.toPx() }, tween(300, easing = SwipeEasing)) }
                val flyY = launch { outgoingY.animateTo(with(density) { 14.dp.toPx() }, tween(300, easing = SwipeEasing)) }
                val flyRot = launch { outgoingRot.animateTo(sign * 15f, tween(300, easing = SwipeEasing)) }
                val flyAlpha = launch { outgoingAlpha.animateTo(0f, tween(260)) }

                flyX.join(); flyY.join(); flyRot.join(); flyAlpha.join()
                swipingOutIndex = null
                isAnimatingSwipe = false
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(top = topPad, bottom = bottomPad, start = sidePad, end = sidePad),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(30f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.onboarding_reviews_title),
                    color = Color.White,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    lineHeight = (titleSize.value * 1.2f).sp,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        shadow = Shadow(
                            color = SolutionsHeaderShadowColor,
                            offset = Offset(0f, 4f),
                            blurRadius = 24f
                        )
                    ),
                    modifier = Modifier.testTag("onboarding_reviews_title")
                )
            }

            val deckAlpha by animateFloatAsState(
                targetValue = if (stackHidden) 0f else 1f,
                animationSpec = tween(durationMillis = 250),
                label = "deck_stage_alpha"
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = (viewportHeight * 0.012f).coerceIn(4.dp, 12.dp))
                    .graphicsLayer { alpha = deckAlpha }
                    .testTag("onboarding_reviews_deck"),
                contentAlignment = Alignment.Center
            ) {
                val stageWidth = maxWidth
                val handLeftOffset = maxOf(
                    18.dp,
                    (stageWidth - cardWidth) * 0.5f + if (isTablet) 16.dp else 12.dp
                )
                val handBottomOffset = if (isShortLandscape) {
                    6.dp
                } else {
                    (this@BoxWithConstraints.maxHeight * 0.04f).coerceIn(12.dp, 22.dp)
                }

                for (cardIndex in 0 until totalCards) {
                    key(cardIndex) {
                        val isOutgoing = swipingOutIndex == cardIndex
                        val isFront = !isOutgoing && cardIndex == activeIndex
                        val offset = (cardIndex - activeIndex + totalCards) % totalCards
                        val slot = slotTransformFor(offset)

                        val animatedOffsetX by animateFloatAsState(
                            targetValue = with(density) { slot.offsetX.toPx() },
                            animationSpec = tween(durationMillis = 340, easing = SwipeEasing),
                            label = "card_x_$cardIndex"
                        )
                        val animatedOffsetY by animateFloatAsState(
                            targetValue = with(density) { slot.offsetY.toPx() },
                            animationSpec = tween(durationMillis = 340, easing = SwipeEasing),
                            label = "card_y_$cardIndex"
                        )
                        val animatedRot by animateFloatAsState(
                            targetValue = slot.rotationDeg,
                            animationSpec = tween(durationMillis = 340, easing = SwipeEasing),
                            label = "card_rot_$cardIndex"
                        )
                        val animatedScale by animateFloatAsState(
                            targetValue = slot.scale,
                            animationSpec = tween(durationMillis = 340, easing = SwipeEasing),
                            label = "card_scale_$cardIndex"
                        )

                        val tx: Float
                        val ty: Float
                        val rot: Float
                        val scale: Float
                        val alpha: Float
                        val z: Float

                        when {
                            isOutgoing -> {
                                tx = outgoingX.value
                                ty = outgoingY.value
                                rot = outgoingRot.value
                                scale = 1f
                                alpha = outgoingAlpha.value
                                z = 30f
                            }
                            isFront && isFinaleRunning -> {
                                tx = frontAnimX.value
                                ty = frontAnimY.value
                                rot = frontFinaleRot.value
                                scale = frontFinaleScale.value
                                alpha = frontFinaleAlpha.value
                                z = 55f
                            }
                            isFront -> {
                                val currentX = if (isDraggingFront) rawDragX else frontAnimX.value
                                val currentY = if (isDraggingFront) rawDragY else frontAnimY.value
                                val isActivelyDragged = isDraggingFront || abs(currentX) > 0.5f || abs(currentY) > 0.5f
                                if (isActivelyDragged) {
                                    val dragDp = with(density) { currentX.toDp().value }
                                    tx = currentX
                                    ty = minOf(with(density) { 12.dp.toPx() }, abs(currentY) * 0.08f) -
                                        abs(currentX) * 0.02f
                                    rot = (dragDp * 0.055f).coerceIn(-18f, 18f)
                                    scale = 1f
                                } else {
                                    tx = animatedOffsetX
                                    ty = animatedOffsetY
                                    rot = animatedRot
                                    scale = animatedScale
                                }
                                alpha = 1f
                                z = 25f
                            }
                            else -> {
                                tx = animatedOffsetX
                                ty = animatedOffsetY
                                rot = animatedRot
                                scale = animatedScale
                                alpha = 1f
                                z = slot.zIndex
                            }
                        }

                        val cardElevation = when {
                            isFront && isDraggingFront -> 22.dp
                            isFront -> 16.dp
                            else -> 10.dp
                        }

                        val gestureModifier = if (isFront && !isAnimatingSwipe && !isFinaleRunning) {
                            Modifier.pointerInput(activeIndex, isAnimatingSwipe, isFinaleRunning) {
                                detectDragGestures(
                                    onDragStart = {
                                        if (!isAnimatingSwipe && !isFinaleRunning) {
                                            isDraggingFront = true
                                            handDismissed = true
                                            rawDragX = frontAnimX.value
                                            rawDragY = frontAnimY.value
                                        }
                                    },
                                    onDragEnd = {
                                        if (!isDraggingFront) return@detectDragGestures
                                        isDraggingFront = false
                                        val finalDx = rawDragX
                                        val finalDy = rawDragY
                                        if (abs(finalDx) >= swipeThresholdPx) {
                                            advanceForward(if (finalDx >= 0f) 1 else -1)
                                        } else {
                                            rawDragX = 0f
                                            rawDragY = 0f
                                            scope.launch {
                                                frontAnimX.snapTo(finalDx)
                                                frontAnimY.snapTo(finalDy)
                                                val sx = launch { frontAnimX.animateTo(0f, tween(340, easing = SwipeEasing)) }
                                                val sy = launch { frontAnimY.animateTo(0f, tween(340, easing = SwipeEasing)) }
                                                sx.join(); sy.join()
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        if (!isDraggingFront) return@detectDragGestures
                                        isDraggingFront = false
                                        val finalDx = rawDragX
                                        val finalDy = rawDragY
                                        rawDragX = 0f
                                        rawDragY = 0f
                                        scope.launch {
                                            frontAnimX.snapTo(finalDx)
                                            frontAnimY.snapTo(finalDy)
                                            val sx = launch { frontAnimX.animateTo(0f, tween(340, easing = SwipeEasing)) }
                                            val sy = launch { frontAnimY.animateTo(0f, tween(340, easing = SwipeEasing)) }
                                            sx.join(); sy.join()
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        if (!isDraggingFront || isAnimatingSwipe || isFinaleRunning) return@detectDragGestures
                                        change.consume()
                                        rawDragX += dragAmount.x
                                        rawDragY += dragAmount.y
                                    }
                                )
                            }
                        } else {
                            Modifier
                        }

                        // Gesture input stays on outer stable Box so visual translation never shifts pointer coordinates
                        Box(
                            modifier = Modifier
                                .zIndex(z)
                                .then(gestureModifier)
                                .testTag("onboarding_review_card_$cardIndex")
                        ) {
                            SolutionReviewCard(
                                item = SOLUTION_CARDS[cardIndex],
                                cardWidth = cardWidth,
                                cardHeight = cardHeight,
                                cornerRadius = cardRadius,
                                padV = cardPadV,
                                padH = cardPadH,
                                avatarSize = avatarSize,
                                authorNameSize = authorNameSize,
                                authorRoleSize = authorRoleSize,
                                bodyTopMargin = bodyTopMargin,
                                solutionFontSize = solutionFontSize,
                                elevation = cardElevation,
                                modifier = Modifier.graphicsLayer {
                                    translationX = tx
                                    translationY = ty
                                    rotationZ = rot
                                    scaleX = scale
                                    scaleY = scale
                                    this.alpha = alpha
                                }
                            )
                        }
                    }
                }

                AnimatedSwipeHandGuide(
                    dismissed = handDismissed,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = handLeftOffset, y = -handBottomOffset)
                        .zIndex(35f)
                )
            }

            val paginationAlpha by animateFloatAsState(
                targetValue = if (paginationHidden) 0f else 1f,
                animationSpec = tween(durationMillis = 280),
                label = "pagination_alpha"
            )
            val paginationTranslateY by animateFloatAsState(
                targetValue = if (paginationHidden) with(density) { 10.dp.toPx() } else 0f,
                animationSpec = tween(durationMillis = 280),
                label = "pagination_ty"
            )

            val dragProgress = if (isDraggingFront && !isAnimatingSwipe && !isFinaleRunning) {
                minOf(1f, abs(rawDragX) / maxDragPx)
            } else {
                0f
            }
            val dotShiftX = if (isDraggingFront && !isAnimatingSwipe && !isFinaleRunning) {
                rawDragX * 0.04f
            } else {
                0f
            }
            val nextIndex = (activeIndex + 1) % totalCards

            Row(
                modifier = Modifier
                    .zIndex(40f)
                    .padding(vertical = 6.dp, horizontal = 4.dp)
                    .graphicsLayer {
                        alpha = paginationAlpha
                        translationY = paginationTranslateY
                    }
                    .testTag("onboarding_reviews_pagination"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (idx in 0 until totalCards) {
                    val targetScaleX = when {
                        dragProgress > 0f && idx == activeIndex -> (26f - dragProgress * 18f) / 16f
                        dragProgress > 0f && idx == nextIndex -> (8f + dragProgress * 18f) / 16f
                        idx == activeIndex -> 1.625f
                        else -> 0.5f
                    }
                    val targetAlpha = when {
                        dragProgress > 0f && idx == activeIndex -> 1f - dragProgress * 0.65f
                        dragProgress > 0f && idx == nextIndex -> 0.3f + dragProgress * 0.7f
                        idx == activeIndex -> 1f
                        else -> 0.3f
                    }

                    val dotScaleX by animateFloatAsState(
                        targetValue = targetScaleX,
                        animationSpec = tween(
                            durationMillis = if (dragProgress > 0f) 0 else 260,
                            easing = SwipeEasing
                        ),
                        label = "dot_scale_$idx"
                    )
                    val dotAlpha by animateFloatAsState(
                        targetValue = targetAlpha,
                        animationSpec = tween(durationMillis = if (dragProgress > 0f) 0 else 260),
                        label = "dot_alpha_$idx"
                    )

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .padding(horizontal = 4.dp)
                            .clickable(
                                enabled = !isAnimatingSwipe && !isFinaleRunning && !paginationHidden,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (idx != activeIndex) {
                                    handDismissed = true
                                    activeIndex = idx
                                    com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent(
                                        "onboarding_review_dot_clicked",
                                        mapOf("card_index" to idx)
                                    )
                                }
                            }
                            .testTag("onboarding_review_dot_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(16.dp)
                                .height(8.dp)
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin.Center
                                    scaleX = dotScaleX
                                    translationX = if (idx == activeIndex || idx == nextIndex) dotShiftX else 0f
                                    alpha = dotAlpha
                                }
                                .clip(CircleShape)
                                .background(SolutionsAccentPink)
                        )
                    }
                }
            }
        }

        if (waterDropActive) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(70f)
                    .testTag("onboarding_reviews_water_drop")
            ) {
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val maxRadius = hypot(center.x, center.y) * 1.12f

                val coreRadius = (maxRadius * dropCoreProgress.value).coerceAtLeast(0.5f)
                val haloRadius = coreRadius + 24.dp.toPx()

                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.White,
                        0.82f to Color.White.copy(alpha = 0.85f),
                        1.0f to Color.White.copy(alpha = 0f),
                        center = center,
                        radius = haloRadius
                    ),
                    radius = haloRadius,
                    center = center
                )

                drawCircle(
                    color = Color.White,
                    radius = coreRadius,
                    center = center
                )

                val ringRadius = (maxRadius * 1.12f * dropRingProgress.value).coerceAtLeast(0.5f)
                val ringA = dropRingAlpha.value.coerceIn(0f, 1f)
                if (ringA > 0.01f) {
                    drawCircle(
                        color = SolutionsAccentPink.copy(alpha = 0.16f * ringA),
                        radius = ringRadius,
                        center = center,
                        style = Stroke(width = 6.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.92f * ringA),
                        radius = ringRadius,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }
    }
}
