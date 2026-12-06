package com.oryno.piggy_ledger.ui.loans

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanType
import com.oryno.piggy_ledger.ui.ContactLoanGroup
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal val LoanCoralColor = Color(0xFFF44356)
internal val LoanInkColor = Color(0xFF111827)
internal val LoanSlateTextColor = Color(0xFF6B7280)
internal val LoanMutedSlateColor = Color(0xFF64748B)
internal val LoanBorderColor = Color(0xFFE5E9F0)
internal val LoanInfoSurfaceColor = Color(0xFFF7F9FC)

private val ClassicSilhouetteHeadPath: Path by lazy {
    PathParser().parsePathString(
        "M51 12c-11.5 0-20.5 7.4-21.6 17.8-.4 3.6 1.5 6.8 4.4 8.2-.2 1.3-.3 2.6-.3 4 " +
            "0 9.6 7.4 17.4 16.5 17.4s16.5-7.8 16.5-17.4c0-2.5-.5-4.9-1.4-7 " +
            "3.7-2.2 6.1-6.1 6.1-10.6C71.2 17.1 62.2 12 51 12zm0 41.5c-6.1 0-11-5.1-11-11.5 " +
            "0-2.2.6-4.2 1.6-6 3.2.8 6.8 1.1 10.6.7 3.4-.4 6.5-1.3 9-2.6.5 2.4.8 5.1.8 7.9 " +
            "0 6.4-4.9 11.5-11 11.5z"
    ).toPath()
}

private val ClassicSilhouetteShoulderPath: Path by lazy {
    Path().apply {
        addOval(Rect(left = 16f, top = 65.5f, right = 84f, bottom = 94.5f))
    }
}

@Composable
fun ClassicProfileSilhouette(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 100f
        val sy = size.height / 100f
        scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
            drawPath(path = ClassicSilhouetteHeadPath, color = tint)
            drawPath(path = ClassicSilhouetteShoulderPath, color = tint)
        }
    }
}

@Composable
fun ProfileAvatarCircle(
    tintColor: Color,
    isAllPaid: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 144.dp,
    silhouetteSize: Dp = 104.dp,
    contentAlpha: Float = 1f
) {
    val effectiveAlpha = (if (isAllPaid) 0.8f else 1f) * contentAlpha
    Box(
        modifier = modifier
            .size(size)
            .alpha(effectiveAlpha)
            .clip(CircleShape)
            .background(Color.White, CircleShape)
            .border(1.dp, Color(0xFFE5E7EB), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        ClassicProfileSilhouette(
            tint = tintColor,
            modifier = Modifier.size(silhouetteSize)
        )
        if (isAllPaid) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawLine(
                    color = Color(0xFF64748B).copy(alpha = 0.7f),
                    start = Offset(0f, 0f),
                    end = Offset(this.size.width, this.size.height),
                    strokeWidth = 3.5.dp.toPx()
                )
            }
        }
    }
}

internal fun computeGroupNetBalance(
    group: ContactLoanGroup,
    getRemainingAmount: (Loan) -> Double
): Double {
    val activeLoans = group.loans.filter { !it.isPaidOff }
    return if (activeLoans.isNotEmpty()) {
        activeLoans.sumOf { loan ->
            val rem = getRemainingAmount(loan)
            if (loan.type == LoanType.LENT) rem else -rem
        }
    } else {
        group.loans.sumOf { loan ->
            if (loan.type == LoanType.LENT) loan.amount else -loan.amount
        }
    }
}

@Composable
internal fun OrbitalPersonCarousel(
    groups: List<ContactLoanGroup>,
    getRemainingAmount: (Loan) -> Double,
    scrollState: Animatable<Float, AnimationVector1D>,
    rootPosition: Offset,
    hiddenAvatarKey: String?,
    onCenterAvatarPositioned: (String, Rect) -> Unit,
    onOpenGroup: (ContactLoanGroup, Rect?) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = groups.size
    if (total == 0) return

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val avatarRects = remember { mutableStateMapOf<String, Rect>() }

    LaunchedEffect(total) {
        if (total == 1) {
            scrollState.snapTo(0f)
        } else if (total == 2) {
            scrollState.snapTo(scrollState.value.coerceIn(0f, 1f))
        }
    }

    val currentWrapped = remember(scrollState.value, total) {
        if (total <= 1) 0f else ((scrollState.value % total) + total) % total
    }
    val focusedIndex = remember(scrollState.value, total) {
        if (total <= 1) 0 else ((scrollState.value.roundToInt() % total) + total) % total
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(330.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White,
                            Color(0xFFF9FAFB).copy(alpha = 0.65f),
                            Color.White
                        )
                    )
                )
                .pointerInput(total) {
                    if (total <= 1) return@pointerInput
                    val dragStepPx = with(density) { 210.dp.toPx() }
                    val swipeThresholdPx = with(density) { 42.dp.toPx() }
                    val velocityTracker = VelocityTracker()
                    var totalDragPx = 0f

                    detectHorizontalDragGestures(
                        onDragStart = {
                            totalDragPx = 0f
                            velocityTracker.resetTracking()
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            totalDragPx += dragAmount
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val deltaIndex = -dragAmount / dragStepPx
                            scope.launch {
                                val nextVal = scrollState.value + deltaIndex
                                if (total == 2) {
                                    scrollState.snapTo(nextVal.coerceIn(-0.25f, 1.25f))
                                } else {
                                    scrollState.snapTo(nextVal)
                                }
                            }
                        },
                        onDragEnd = {
                            val vx = velocityTracker.calculateVelocity().x
                            val startRounded = (scrollState.value - (-totalDragPx / dragStepPx)).roundToInt()
                            val target = when {
                                totalDragPx < -swipeThresholdPx || vx < -450f -> {
                                    if (total == 2) (startRounded + 1).coerceIn(0, 1).toFloat()
                                    else (startRounded + 1).toFloat()
                                }
                                totalDragPx > swipeThresholdPx || vx > 450f -> {
                                    if (total == 2) (startRounded - 1).coerceIn(0, 1).toFloat()
                                    else (startRounded - 1).toFloat()
                                }
                                else -> {
                                    if (total == 2) scrollState.value.roundToInt().coerceIn(0, 1).toFloat()
                                    else scrollState.value.roundToInt().toFloat()
                                }
                            }
                            scope.launch {
                                scrollState.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(
                                        dampingRatio = 0.82f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        },
                        onDragCancel = {
                            val target = if (total == 2) {
                                scrollState.value.roundToInt().coerceIn(0, 1).toFloat()
                            } else {
                                scrollState.value.roundToInt().toFloat()
                            }
                            scope.launch {
                                scrollState.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(
                                        dampingRatio = 0.82f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            val maxWidthPx = with(density) { maxWidth.toPx() }
            val radiusX = min(with(density) { 165.dp.toPx() }, maxWidthPx * 0.42f)
            val radiusY = with(density) { 26.dp.toPx() }

            groups.forEachIndexed { idx, group ->
                var rel = idx - currentWrapped
                if (total > 2) {
                    while (rel > total / 2f) rel -= total
                    while (rel < -total / 2f) rel += total
                }
                val absRel = abs(rel)
                if (absRel <= 1.6f) {
                    val angle = rel * 0.72f
                    val tx = sin(angle) * radiusX
                    val ty = (1f - cos(angle)) * radiusY
                    val scale = max(0.62f, 1f - absRel * 0.24f)
                    val itemAlpha = if (absRel > 1.35f) 0f else max(0.18f, 1f - absRel * 0.58f)
                    val zVal = 30f - absRel * 10f

                    val netBalance = remember(group.loans) {
                        computeGroupNetBalance(group, getRemainingAmount)
                    }
                    val isOwedToMe = netBalance >= 0.0
                    val allPaid = group.loans.all { it.isPaidOff }
                    val accentColor = if (isOwedToMe) LoanCoralColor else LoanInkColor
                    val isFocused = idx == focusedIndex
                    val hideCoreForMorph = hiddenAvatarKey == group.key

                    Column(
                        modifier = Modifier
                            .zIndex(zVal)
                            .graphicsLayer {
                                translationX = tx
                                translationY = ty
                                scaleX = scale
                                scaleY = scale
                                alpha = itemAlpha
                            }
                            .testTag("orbital_person_${group.key}")
                            .clickable(
                                enabled = absRel < 0.85f,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (!isFocused) {
                                    val delta = rel
                                    val target = if (total == 2) idx.toFloat() else scrollState.value + delta
                                    scope.launch {
                                        scrollState.animateTo(
                                            targetValue = target,
                                            animationSpec = spring(
                                                dampingRatio = 0.82f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    }
                                } else {
                                    onOpenGroup(group, avatarRects[group.key])
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ProfileAvatarCircle(
                            tintColor = accentColor,
                            isAllPaid = allPaid,
                            size = 144.dp,
                            silhouetteSize = 104.dp,
                            contentAlpha = if (hideCoreForMorph) 0f else 1f,
                            modifier = Modifier.onGloballyPositioned { coords ->
                                val rect = coords.boundsInRoot().translate(-rootPosition)
                                avatarRects[group.key] = rect
                                if (isFocused) {
                                    onCenterAvatarPositioned(group.key, rect)
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = group.displayName.ifBlank { stringResource(R.string.detail_label_person) },
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor.copy(alpha = if (allPaid) 0.75f else 1f),
                            textDecoration = if (allPaid) TextDecoration.LineThrough else null,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 220.dp)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        val logCountText = if (group.loans.size == 1) {
                            stringResource(R.string.contact_log_singular)
                        } else {
                            stringResource(R.string.contact_logs_count, group.loans.size)
                        }
                        Text(
                            text = logCountText,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = LoanSlateTextColor
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Pagination dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            groups.forEachIndexed { i, _ ->
                val isSelected = i == focusedIndex
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(if (isSelected) 24.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) LoanInkColor else Color(0xFFE5E7EB))
                        .testTag("orbital_dot_$i")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (total > 1) {
                                var rel = i - currentWrapped
                                if (total > 2) {
                                    while (rel > total / 2f) rel -= total
                                    while (rel < -total / 2f) rel += total
                                }
                                val target = if (total == 2) i.toFloat() else scrollState.value + rel
                                scope.launch {
                                    scrollState.animateTo(
                                        targetValue = target,
                                        animationSpec = spring(
                                            dampingRatio = 0.82f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                        }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = if (total > 1) {
                stringResource(R.string.orbital_swipe_hint)
            } else {
                stringResource(R.string.orbital_tap_single_hint)
            },
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF9CA3AF)
        )
    }
}

internal data class AvatarMorphState(
    val id: Long = System.nanoTime(),
    val fromRect: Rect,
    val isOwedToMe: Boolean,
    val isAllPaid: Boolean,
    val toDetail: Boolean,
    val contactKey: String
)

@Composable
internal fun SharedAvatarMorphOverlay(
    fromRect: Rect,
    toRect: Rect,
    progress: Float,
    isOwedToMe: Boolean,
    isAllPaid: Boolean
) {
    val density = LocalDensity.current
    val currentLeft = fromRect.left + (toRect.left - fromRect.left) * progress
    val currentTop = fromRect.top + (toRect.top - fromRect.top) * progress
    val currentWidthPx = fromRect.width + (toRect.width - fromRect.width) * progress
    val currentHeightPx = fromRect.height + (toRect.height - fromRect.height) * progress

    val sizeDp = with(density) { min(currentWidthPx, currentHeightPx).toDp() }
    val silhouetteDp = sizeDp * 0.72f
    val accentColor = if (isOwedToMe) LoanCoralColor else LoanInkColor

    Box(
        modifier = Modifier
            .offset { IntOffset(currentLeft.roundToInt(), currentTop.roundToInt()) }
            .zIndex(100f)
    ) {
        ProfileAvatarCircle(
            tintColor = accentColor,
            isAllPaid = isAllPaid,
            size = sizeDp,
            silhouetteSize = silhouetteDp
        )
    }
}
