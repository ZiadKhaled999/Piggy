package com.oryno.piggy_ledger.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R

internal val SolutionsGradientTop = Color(0xFFE85D8A)
internal val SolutionsGradientMid1 = Color(0xFFF189A8)
internal val SolutionsGradientMid2 = Color(0xFFFAD2DE)
internal val SolutionsGradientBottom = Color(0xFFFFF9FB)

internal val SolutionsHeaderShadowColor = Color(0x339B2A52)
internal val SolutionsCardShadowColor = Color(0xFF9B3A5C)
internal val SolutionsAuthorNameColor = Color(0xFF1B1B1E)
internal val SolutionsAuthorRoleColor = Color(0xFF8C6B77)
internal val SolutionsBodyTextColor = Color(0xFF232327)
internal val SolutionsAccentPink = Color(0xFFE85D8A)

internal val SwipeEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
internal val EdgeImpactEasing = CubicBezierEasing(0.25f, 0.9f, 0.35f, 1f)
internal val ComebackBounceEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
internal val DropCoreEasing = CubicBezierEasing(0.22f, 0.88f, 0.32f, 1f)
internal val DropRingEasing = CubicBezierEasing(0.18f, 0.86f, 0.28f, 1f)
private val HandGuideEasing = CubicBezierEasing(0.36f, 0.07f, 0.19f, 0.97f)

internal data class SolutionCardItem(
    val id: Int,
    @StringRes val authorRes: Int,
    @StringRes val roleRes: Int,
    @StringRes val solutionRes: Int,
    @DrawableRes val avatarRes: Int
)

internal val SOLUTION_CARDS = listOf(
    SolutionCardItem(
        id = 1,
        authorRes = R.string.onboarding_review_1_author,
        roleRes = R.string.onboarding_review_1_role,
        solutionRes = R.string.onboarding_review_1_text,
        avatarRes = R.drawable.review_moobliy
    ),
    SolutionCardItem(
        id = 2,
        authorRes = R.string.onboarding_review_2_author,
        roleRes = R.string.onboarding_review_2_role,
        solutionRes = R.string.onboarding_review_2_text,
        avatarRes = R.drawable.review_nadia_mansour
    ),
    SolutionCardItem(
        id = 3,
        authorRes = R.string.onboarding_review_3_author,
        roleRes = R.string.onboarding_review_3_role,
        solutionRes = R.string.onboarding_review_3_text,
        avatarRes = R.drawable.review_tariq_soliman
    ),
    SolutionCardItem(
        id = 4,
        authorRes = R.string.onboarding_review_4_author,
        roleRes = R.string.onboarding_review_4_role,
        solutionRes = R.string.onboarding_review_4_text,
        avatarRes = R.drawable.review_lina_haddad
    ),
    SolutionCardItem(
        id = 5,
        authorRes = R.string.onboarding_review_5_author,
        roleRes = R.string.onboarding_review_5_role,
        solutionRes = R.string.onboarding_review_5_text,
        avatarRes = R.drawable.review_karim_nabil
    )
)

internal data class StackSlotTransform(
    val offsetX: Dp,
    val offsetY: Dp,
    val rotationDeg: Float,
    val scale: Float,
    val zIndex: Float
)

internal fun slotTransformFor(offset: Int): StackSlotTransform = when (offset) {
    0 -> StackSlotTransform(0.dp, 0.dp, 0f, 1f, 25f)
    1 -> StackSlotTransform(11.dp, 6.dp, 6.2f, 0.97f, 15f)
    2 -> StackSlotTransform((-13).dp, 12.dp, -8f, 0.94f, 10f)
    3 -> StackSlotTransform(17.dp, 16.dp, 10.5f, 0.91f, 6f)
    else -> StackSlotTransform((-19).dp, 20.dp, -12f, 0.88f, 3f)
}

@Composable
internal fun SolutionReviewCard(
    item: SolutionCardItem,
    cardWidth: Dp,
    cardHeight: Dp,
    cornerRadius: Dp,
    padV: Dp,
    padH: Dp,
    avatarSize: Dp,
    authorNameSize: TextUnit,
    authorRoleSize: TextUnit,
    bodyTopMargin: Dp,
    solutionFontSize: TextUnit,
    elevation: Dp,
    modifier: Modifier = Modifier
) {
    val author = stringResource(item.authorRes)
    val role = stringResource(item.roleRes)
    val solutionText = stringResource(item.solutionRes)

    var fittedFontSize by remember(solutionText, solutionFontSize) {
        mutableStateOf(solutionFontSize)
    }

    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        modifier = modifier
            .width(cardWidth)
            .height(cardHeight)
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = SolutionsCardShadowColor,
                spotColor = SolutionsCardShadowColor
            ),
        shape = shape,
        color = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = padH, vertical = padV)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Box(
                    modifier = Modifier
                        .size(avatarSize)
                        .shadow(
                            elevation = 3.dp,
                            shape = CircleShape,
                            ambientColor = SolutionsCardShadowColor,
                            spotColor = SolutionsCardShadowColor
                        )
                        .clip(CircleShape)
                ) {
                    Image(
                        painter = painterResource(id = item.avatarRes),
                        contentDescription = author,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = author,
                        color = SolutionsAuthorNameColor,
                        fontSize = authorNameSize,
                        fontWeight = FontWeight.Bold,
                        lineHeight = (authorNameSize.value * 1.2f).sp,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = role,
                        color = SolutionsAuthorRoleColor,
                        fontSize = authorRoleSize,
                        fontWeight = FontWeight.Medium,
                        lineHeight = (authorRoleSize.value * 1.25f).sp,
                        letterSpacing = (-0.08).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(bodyTopMargin))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopStart
            ) {
                Text(
                    text = solutionText,
                    color = SolutionsBodyTextColor,
                    fontSize = fittedFontSize,
                    fontWeight = FontWeight.Normal,
                    lineHeight = (fittedFontSize.value * 1.4f).sp,
                    letterSpacing = (-0.25).sp,
                    onTextLayout = { result ->
                        if (result.didOverflowHeight && fittedFontSize.value > 12.5f) {
                            fittedFontSize = (fittedFontSize.value - 0.5f).coerceAtLeast(12.5f).sp
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
internal fun AnimatedSwipeHandGuide(
    dismissed: Boolean,
    modifier: Modifier = Modifier
) {
    val dismissAlpha by animateFloatAsState(
        targetValue = if (dismissed) 0f else 1f,
        animationSpec = tween(durationMillis = 320),
        label = "hand_dismiss_alpha"
    )
    val dismissOffsetY by animateFloatAsState(
        targetValue = if (dismissed) 10f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "hand_dismiss_y"
    )
    val dismissScale by animateFloatAsState(
        targetValue = if (dismissed) 0.92f else 1f,
        animationSpec = tween(durationMillis = 320),
        label = "hand_dismiss_scale"
    )

    if (dismissAlpha <= 0.01f) return

    val infiniteTransition = rememberInfiniteTransition(label = "hand_swipe_guide")
    val cycleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3100, easing = HandGuideEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hand_cycle"
    )

    val (handTx, handTy, handRot, handScale, handOpacity) = rememberHandFrame(cycleProgress)
    val (rippleScale, rippleOpacity) = rememberRippleFrame(cycleProgress)
    val (trailScaleX, trailOpacity) = rememberTrailFrame(cycleProgress)
    val (chevronTx, chevronOpacity) = rememberChevronFrame(cycleProgress)

    val handPath = remember {
        PathParser().parsePathString(
            "M17.5 8.5C17.5 6.567 19.067 5 21 5C22.933 5 24.5 6.567 24.5 8.5V21.5H25.75" +
                "C27.2688 21.5 28.5 22.7312 28.5 24.25V24.8C29.15 24.28 29.97 23.98 30.86 23.98" +
                "C32.9587 23.98 34.66 25.6813 34.66 27.78V33.6C34.66 40.3408 29.1958 45.805 22.455 45.805" +
                "H20.85C15.9396 45.805 11.79 42.39 10.69 37.62L8.42 27.78" +
                "C7.98 25.87 9.18 23.96 11.09 23.52C12.56 23.18 14.07 23.84 14.84 25.12L17.5 29.55V8.5Z"
        ).toPath()
    }

    Canvas(
        modifier = modifier
            .size(width = 46.dp, height = 50.dp)
            .graphicsLayer {
                if (dismissed) {
                    translationY = dismissOffsetY.dp.toPx()
                    scaleX = dismissScale
                    scaleY = dismissScale
                    alpha = dismissAlpha
                } else {
                    translationX = handTx.dp.toPx()
                    translationY = handTy.dp.toPx()
                    rotationZ = handRot
                    scaleX = handScale
                    scaleY = handScale
                    alpha = handOpacity
                }
            }
    ) {
        val sx = size.width / 46f
        val sy = size.height / 50f

        if (trailOpacity > 0.01f && trailScaleX > 0.01f) {
            val trailFullW = 72.dp.toPx()
            val trailW = trailFullW * trailScaleX
            val trailH = 5.dp.toPx()
            val trailRight = size.width - 34.dp.toPx()
            val trailLeft = trailRight - trailW
            val trailTop = 8.dp.toPx()
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    0.0f to Color(0x00F189A8),
                    0.35f to Color(0x59F189A8).copy(alpha = 0.35f * trailOpacity),
                    1.0f to SolutionsAccentPink.copy(alpha = 0.8f * trailOpacity),
                    startX = trailLeft,
                    endX = trailRight
                ),
                topLeft = Offset(trailLeft, trailTop),
                size = Size(trailW, trailH),
                cornerRadius = CornerRadius(trailH / 2f, trailH / 2f)
            )
        }

        if (rippleOpacity > 0.01f) {
            val rippleCenter = Offset(20.dp.toPx(), 8.dp.toPx())
            val rippleR = 14.dp.toPx() * rippleScale
            drawCircle(
                color = SolutionsAccentPink.copy(alpha = 0.25f * rippleOpacity),
                radius = rippleR,
                center = rippleCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.95f * rippleOpacity),
                radius = rippleR,
                center = rippleCenter,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        val scaledHand = Path().apply {
            addPath(handPath)
            val matrix = Matrix()
            matrix.scale(sx, sy)
            transform(matrix)
        }
        drawPath(path = scaledHand, color = Color.White)
        drawPath(
            path = scaledHand,
            color = SolutionsAccentPink,
            style = Stroke(width = 2.2f * sx, join = StrokeJoin.Round)
        )

        drawLine(
            color = SolutionsAccentPink,
            start = Offset(21f * sx, 12f * sy),
            end = Offset(21f * sx, 23f * sy),
            strokeWidth = 1.8f * sx,
            cap = StrokeCap.Round
        )
        drawLine(
            color = SolutionsAccentPink,
            start = Offset(24.5f * sx, 15f * sy),
            end = Offset(24.5f * sx, 23f * sy),
            strokeWidth = 1.8f * sx,
            cap = StrokeCap.Round
        )

        if (chevronOpacity > 0.01f) {
            val cLeft = size.width + 4.dp.toPx() + chevronTx.dp.toPx()
            val cTop = 4.dp.toPx()
            val cw = 14.dp.toPx() / 14f
            val ch = 18.dp.toPx() / 18f
            val chevronPath = Path().apply {
                moveTo(cLeft + 3f * cw, cTop + 3f * ch)
                lineTo(cLeft + 10.5f * cw, cTop + 9f * ch)
                lineTo(cLeft + 3f * cw, cTop + 15f * ch)
            }
            drawPath(
                path = chevronPath,
                color = SolutionsAccentPink.copy(alpha = chevronOpacity),
                style = Stroke(width = 2.4f * cw, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

private data class HandFrame(val tx: Float, val ty: Float, val rot: Float, val scale: Float, val opacity: Float)

private fun rememberHandFrame(p: Float): HandFrame = when {
    p < 0.14f -> {
        val f = p / 0.14f
        HandFrame(lerp(-12f, -8f, f), lerp(8f, 1f, f), lerp(-10f, -6f, f), lerp(0.98f, 1.03f, f), lerp(0f, 1f, f))
    }
    p < 0.24f -> {
        val f = (p - 0.14f) / 0.10f
        HandFrame(lerp(-8f, -6f, f), lerp(1f, 2f, f), lerp(-6f, -3f, f), lerp(1.03f, 0.91f, f), 1f)
    }
    p < 0.42f -> {
        val f = (p - 0.24f) / 0.18f
        HandFrame(lerp(-6f, 24f, f), lerp(2f, -2f, f), lerp(-3f, 4f, f), lerp(0.91f, 0.93f, f), 1f)
    }
    p < 0.68f -> {
        val f = (p - 0.42f) / 0.26f
        HandFrame(lerp(24f, 82f, f), lerp(-2f, -6f, f), lerp(4f, 13f, f), lerp(0.93f, 0.94f, f), 1f)
    }
    p < 0.82f -> {
        val f = (p - 0.68f) / 0.14f
        HandFrame(lerp(82f, 102f, f), lerp(-6f, -8f, f), lerp(13f, 16f, f), lerp(0.94f, 1f, f), lerp(1f, 0f, f))
    }
    else -> HandFrame(-12f, 8f, -10f, 0.98f, 0f)
}

private fun rememberRippleFrame(p: Float): Pair<Float, Float> = when {
    p < 0.18f -> 0.5f to 0f
    p < 0.26f -> lerp(0.5f, 1.08f, (p - 0.18f) / 0.08f) to lerp(0f, 0.95f, (p - 0.18f) / 0.08f)
    p < 0.56f -> lerp(1.08f, 1.58f, (p - 0.26f) / 0.30f) to lerp(0.95f, 0f, (p - 0.26f) / 0.30f)
    else -> 1.58f to 0f
}

private fun rememberTrailFrame(p: Float): Pair<Float, Float> = when {
    p < 0.22f -> 0f to 0f
    p < 0.46f -> lerp(0f, 1f, (p - 0.22f) / 0.24f) to lerp(0f, 0.95f, (p - 0.22f) / 0.24f)
    p < 0.74f -> lerp(1f, 0.42f, (p - 0.46f) / 0.28f) to lerp(0.95f, 0.25f, (p - 0.46f) / 0.28f)
    p < 0.86f -> lerp(0.42f, 0f, (p - 0.74f) / 0.12f) to lerp(0.25f, 0f, (p - 0.74f) / 0.12f)
    else -> 0f to 0f
}

private fun rememberChevronFrame(p: Float): Pair<Float, Float> = when {
    p < 0.24f -> -4f to 0f
    p < 0.44f -> lerp(-4f, 3f, (p - 0.24f) / 0.20f) to lerp(0f, 0.9f, (p - 0.24f) / 0.20f)
    p < 0.72f -> lerp(3f, 8f, (p - 0.44f) / 0.28f) to lerp(0.9f, 0f, (p - 0.44f) / 0.28f)
    else -> 8f to 0f
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction
