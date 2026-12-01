package com.oryno.piggy_ledger.ui.paywall

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp as floatLerp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.PiggyLedgerViewModel
import com.posthog.PostHog
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatefulPiggyPaywallSheet(
    trigger: PaywallTrigger,
    viewModel: PiggyLedgerViewModel,
    onDismiss: () -> Unit,
    onProUnlocked: () -> Unit = onDismiss
) {
    val context = LocalContext.current
    val billingController = remember(context, viewModel) {
        PaywallBillingController(context = context, viewModel = viewModel)
    }
    val billingState by billingController.state.collectAsState()

    LaunchedEffect(Unit) {
        billingController.loadOfferings()
    }

    TelegramPaywallSheet(
        trigger = trigger,
        slides = PaywallCatalog.slides,
        plans = billingState.plans,
        selectedPlanId = billingState.selectedPlanId,
        isPurchasing = billingState.isPurchasing,
        isRestoring = billingState.isRestoring,
        statusMessage = billingState.statusMessage,
        onSelectPlan = { billingController.selectPlan(it) },
        onPurchaseClick = {
            billingController.purchaseSelectedPlan(onSuccess = onProUnlocked)
        },
        onRestoreClick = {
            billingController.restorePurchases(onSuccess = onProUnlocked)
        },
        onShown = { featureId, reason ->
            try {
                PostHog.capture(
                    event = "paywall_shown",
                    properties = mapOf(
                        "trigger_feature" to featureId,
                        "reason" to reason.analyticsValue
                    )
                )
            } catch (_: Exception) {
            }
        },
        onSlideViewed = { slideId ->
            try {
                PostHog.capture(
                    event = "paywall_slide_viewed",
                    properties = mapOf("slide_id" to slideId)
                )
            } catch (_: Exception) {
            }
        },
        onDismiss = onDismiss
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelegramPaywallSheet(
    trigger: PaywallTrigger,
    slides: List<PaywallSlideSpec>,
    plans: List<PaywallPlanOption>,
    selectedPlanId: String,
    isPurchasing: Boolean = false,
    isRestoring: Boolean = false,
    statusMessage: String? = null,
    onSelectPlan: (String) -> Unit,
    onPurchaseClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onShown: (startFeatureId: String, reason: PaywallReason) -> Unit = { _, _ -> },
    onSlideViewed: (slideId: String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Color.Transparent,
        scrimColor = Color.Black.copy(alpha = 0.56f),
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true)
    ) {
        TelegramPaywallSheetContent(
            trigger = trigger,
            slides = slides,
            plans = plans,
            selectedPlanId = selectedPlanId,
            isPurchasing = isPurchasing,
            isRestoring = isRestoring,
            statusMessage = statusMessage,
            onSelectPlan = onSelectPlan,
            onPurchaseClick = onPurchaseClick,
            onRestoreClick = onRestoreClick,
            onShown = onShown,
            onSlideViewed = onSlideViewed,
            onDismiss = {
                scope.launch {
                    try {
                        sheetState.hide()
                    } catch (_: Exception) {
                    }
                    onDismiss()
                }
            }
        )
    }
}

@Composable
fun TelegramPaywallSheetContent(
    trigger: PaywallTrigger,
    slides: List<PaywallSlideSpec>,
    plans: List<PaywallPlanOption>,
    selectedPlanId: String,
    isPurchasing: Boolean = false,
    isRestoring: Boolean = false,
    statusMessage: String? = null,
    onSelectPlan: (String) -> Unit,
    onPurchaseClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onShown: (startFeatureId: String, reason: PaywallReason) -> Unit = { _, _ -> },
    onSlideViewed: (slideId: String) -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val startIndex = remember(slides, trigger.startFeatureId) {
        PaywallCatalog.resolveStartSlideIndex(slides, trigger.startFeatureId)
    }
    val pagerState = rememberPagerState(
        initialPage = startIndex,
        pageCount = { slides.size }
    )

    LaunchedEffect(trigger.startFeatureId, trigger.reason) {
        onShown(trigger.startFeatureId, trigger.reason)
    }

    LaunchedEffect(pagerState, slides) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                slides.getOrNull(settled)?.let { onSlideViewed(it.id) }
            }
    }

    val isDark = isSystemInDarkTheme()
    val sheetSurfaceColor = if (isDark) Color(0xFF0F172A) else Color(0xFFFFFFFF)
    val primaryTextColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val secondaryTextColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val unselectedCardBg = if (isDark) Color(0xFF1E293B) else Color(0xFFF8FAFC)
    val unselectedCardBorder = if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)
    val selectedCardBg = if (isDark) Color(0xFF1E1B4B) else Color(0xFFEEF2FF)

    val continuousPage = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
        .coerceIn(0f, (slides.size - 1).coerceAtLeast(0).toFloat())
    val lowerIdx = floor(continuousPage).toInt().coerceIn(0, (slides.size - 1).coerceAtLeast(0))
    val upperIdx = (lowerIdx + 1).coerceIn(0, (slides.size - 1).coerceAtLeast(0))
    val blend = (continuousPage - lowerIdx).coerceIn(0f, 1f)

    val activeAccent = if (slides.isNotEmpty()) {
        lerp(slides[lowerIdx].background.accentColor, slides[upperIdx].background.accentColor, blend)
    } else {
        Color(0xFF6366F1)
    }

    val selectedPlan = plans.find { it.id == selectedPlanId } ?: plans.firstOrNull()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.94f)
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(sheetSurfaceColor)
            .testTag("paywall_sheet_container")
    ) {
        val totalW = maxWidth
        val fontScale = LocalDensity.current.fontScale

        val showLimitPill = trigger.reason == PaywallReason.LIMIT_REACHED &&
            !trigger.limitContext.isNullOrBlank()

        Column(modifier = Modifier.fillMaxSize()) {
            // UPPER VISUAL + INFO PAGER REGION
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true)
            ) {
                val upperH = maxHeight
                val titleReserve = (68f * fontScale.coerceIn(1f, 1.35f)).dp
                val visualStageHeight = (upperH - titleReserve).coerceAtLeast(110.dp)
                val phoneTopAllowance = if (showLimitPill) 50.dp else 24.dp
                val phoneScale = ((visualStageHeight - phoneTopAllowance) / 420.dp).coerceIn(0.28f, 1.0f)
                val pageSlotWidth = (224f * phoneScale).dp
                val sidePeekPadding = ((totalW - pageSlotWidth) / 2f).coerceAtLeast(24.dp)

                // LAYER 1: Background gradient & parallax patterns behind pager
                PaywallBackgroundLayer(
                    slides = slides,
                    currentPage = pagerState.currentPage,
                    currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(visualStageHeight + 24.dp)
                )

                // Adaptive curved info background positioned under Title/Subtitle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = (visualStageHeight - 16.dp).coerceAtLeast(0.dp))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(sheetSurfaceColor)
                )

                // LAYER 2 & 3 (Synced in HorizontalPager): Phone/Floating Demo + Title + Subtitle
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    contentPadding = PaddingValues(horizontal = sidePeekPadding),
                    pageSpacing = 14.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("paywall_pager")
                ) { pageIndex ->
                    val slide = slides[pageIndex]
                    val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                    val absOffset = abs(pageOffset).coerceIn(0f, 1f)

                    val visualScale = floatLerp(1.0f, 0.90f, absOffset)
                    val visualAlpha = floatLerp(1.0f, 0.58f, absOffset)
                    val textAlpha = (1f - absOffset * 1.85f).coerceIn(0f, 1f)
                    val isPageActive = pagerState.currentPage == pageIndex && abs(pagerState.currentPageOffsetFraction) < 0.25f

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Visual stage inside pager
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(visualStageHeight)
                                .padding(top = if (showLimitPill) 42.dp else 18.dp, bottom = 6.dp)
                                .graphicsLayer {
                                    scaleX = visualScale
                                    scaleY = visualScale
                                    alpha = visualAlpha
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            MinimalistFeatureVisual(
                                demoType = slide.demoType,
                                accentColor = slide.background.accentColor
                            )
                        }

                        // Title & Subtitle move horizontally with the pager
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 4.dp)
                                .graphicsLayer { alpha = textAlpha },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(slide.titleRes),
                                color = primaryTextColor,
                                fontSize = if (totalW < 360.dp) 18.sp else 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 22.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = stringResource(slide.subtitleRes),
                                color = secondaryTextColor,
                                fontSize = if (totalW < 360.dp) 12.sp else 13.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }

                // Subtle top drag handle indicator
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.40f))
                )

                // Optional limit context pill shown when reason == LIMIT_REACHED
                androidx.compose.animation.AnimatedVisibility(
                    visible = showLimitPill,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp, start = 56.dp, end = 56.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.34f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier.testTag("paywall_limit_pill")
                    ) {
                        Text(
                            text = trigger.limitContext.orEmpty(),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                // Always-visible top-right Close X button over the gradient
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 10.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .testTag("paywall_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Quiet Pager Dots (synced with pagerState)
            PaywallDotsIndicator(
                pagerState = pagerState,
                pageCount = slides.size,
                activeColor = activeAccent,
                inactiveColor = secondaryTextColor.copy(alpha = 0.28f),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 8.dp)
                    .testTag("paywall_dots")
            )

            // FIXED CTA AREA (OUTSIDE PAGER — NEVER SWIPES)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(sheetSurfaceColor)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 14.dp, top = 4.dp)
                    .widthIn(max = 560.dp)
                    .align(Alignment.CenterHorizontally)
                    .testTag("paywall_fixed_cta_area"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (plans.size >= 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup()
                            .testTag("paywall_plan_selector"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        plans.forEach { plan ->
                            val isSelected = plan.id == selectedPlan?.id
                            PlanRadioCard(
                                plan = plan,
                                isSelected = isSelected,
                                accentColor = activeAccent,
                                selectedBg = selectedCardBg,
                                unselectedBg = unselectedCardBg,
                                unselectedBorder = unselectedCardBorder,
                                primaryTextColor = primaryTextColor,
                                secondaryTextColor = secondaryTextColor,
                                onClick = { onSelectPlan(plan.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("paywall_plan_${plan.id}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Full-width gradient CTA button with identical copy + real price across all slides
                val ctaLabel = if (selectedPlan != null) {
                    "${stringResource(R.string.pw_cta_subscribe)} • ${selectedPlan.priceFormatted}"
                } else {
                    stringResource(R.string.pw_cta_subscribe)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF4F46E5),
                                    Color(0xFF9333EA),
                                    Color(0xFFF43F5E)
                                )
                            )
                        )
                        .clickable(enabled = !isPurchasing && !isRestoring, onClick = onPurchaseClick)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("paywall_cta_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPurchasing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Text(
                            text = ctaLabel,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = statusMessage,
                        color = Color(0xFFF43F5E),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedPlan?.legalText ?: stringResource(R.string.pw_legal_default),
                        color = secondaryTextColor,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("paywall_legal_text")
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = if (isRestoring) stringResource(R.string.pw_restoring) else stringResource(R.string.restore_subscription),
                    color = activeAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !isRestoring && !isPurchasing, onClick = onRestoreClick)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("paywall_restore_button")
                )
            }
        }
    }
}

@Composable
private fun PlanRadioCard(
    plan: PaywallPlanOption,
    isSelected: Boolean,
    accentColor: Color,
    selectedBg: Color,
    unselectedBg: Color,
    unselectedBorder: Color,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(14.dp))
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = onClick
            ),
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) selectedBg else unselectedBg,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) accentColor else unselectedBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) accentColor else secondaryTextColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = plan.label,
                        color = primaryTextColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!plan.badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accentColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = plan.badgeText,
                            color = accentColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Text(
                text = plan.priceFormatted,
                color = if (isSelected) accentColor else primaryTextColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PaywallDotsIndicator(
    pagerState: PagerState,
    pageCount: Int,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier
) {
    val activePos = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
        .coerceIn(0f, (pageCount - 1).coerceAtLeast(0).toFloat())

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until pageCount) {
            val proximity = (1f - abs(activePos - i)).coerceIn(0f, 1f)
            val widthDp = floatLerp(6f, 18f, proximity).dp
            val dotColor = lerp(inactiveColor, activeColor, proximity)
            Box(
                modifier = Modifier
                    .width(widthDp)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

@Composable
fun MinimalistFeatureVisual(
    demoType: PaywallDemoType,
    accentColor: Color
) {
    val icon = when (demoType) {
        PaywallDemoType.UNLIMITED_ACCOUNTS -> Icons.Default.AccountBalance
        PaywallDemoType.UNLIMITED_GOALS -> Icons.Default.Savings
        PaywallDemoType.PIGGY_AI -> Icons.Default.AutoAwesome
        PaywallDemoType.UNLIMITED_LOANS -> Icons.Default.TrendingUp
        PaywallDemoType.CUSTOM_CATEGORIES -> Icons.Default.Palette
        PaywallDemoType.DATA_EXPORT -> Icons.Default.DownloadDone
        PaywallDemoType.ADVANCED_ANALYTICS -> Icons.Default.Analytics
        PaywallDemoType.PRO_THEMES -> Icons.Default.WorkspacePremium
    }

    Box(
        modifier = Modifier
            .size(110.dp)
            .shadow(12.dp, RoundedCornerShape(32.dp), spotColor = accentColor.copy(alpha = 0.35f))
            .clip(RoundedCornerShape(32.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accentColor,
                        accentColor.copy(alpha = 0.75f)
                    )
                )
            )
            .border(1.5.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(32.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(52.dp)
        )
    }
}

