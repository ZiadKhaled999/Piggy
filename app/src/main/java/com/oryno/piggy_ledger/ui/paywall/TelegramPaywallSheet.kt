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
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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

    LaunchedEffect(startIndex) {
        if (pagerState.currentPage != startIndex) {
            pagerState.scrollToPage(startIndex)
        }
    }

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

    // Default to monthly plan for demo folder paywall
    val monthlyPlan = remember(plans) {
        plans.find { it.id.equals("monthly", ignoreCase = true) } ?: plans.firstOrNull()
    }

    LaunchedEffect(monthlyPlan) {
        monthlyPlan?.let { onSelectPlan(it.id) }
    }

    val activeAccent = Color(0xFFF43F5E)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
            .background(sheetSurfaceColor)
            .testTag("paywall_sheet_container")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Folder Header: Close Button at top right (Piggy Pro pill removed)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9))
                        .testTag("paywall_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = primaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Horizontal Pager for the slides (taller and more spacious)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .testTag("paywall_pager")
            ) { pageIndex ->
                val slide = slides[pageIndex]
                PaywallSlideBody(
                    slide = slide,
                    primaryTextColor = primaryTextColor,
                    secondaryTextColor = secondaryTextColor
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Pager Dots Indicator (gray inactive, active accent colored)
            PaywallDotsIndicator(
                pagerState = pagerState,
                pageCount = slides.size,
                activeColor = activeAccent,
                inactiveColor = Color(0xFF94A3B8),
                modifier = Modifier.testTag("paywall_dots")
            )

            Spacer(modifier = Modifier.height(24.dp))

            // CTA Subscribe Button with Get Started Button Style (CircleShape pill, dark luxury surface, elevation 4.dp)
            val ctaLabel = if (monthlyPlan != null) {
                "${stringResource(R.string.pw_cta_subscribe)} • ${monthlyPlan.priceFormatted}"
            } else {
                stringResource(R.string.pw_cta_subscribe)
            }

            androidx.compose.material3.Surface(
                onClick = {
                    monthlyPlan?.let { onSelectPlan(it.id) }
                    onPurchaseClick()
                },
                enabled = !isPurchasing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("paywall_cta_button"),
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
                    if (isPurchasing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Text(
                            text = ctaLabel,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = statusMessage,
                    color = Color(0xFFF43F5E),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallSingleSlideDemoSheet(
    slide: PaywallSlideSpec,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()
    val sheetSurfaceColor = if (isDark) Color(0xFF0F172A) else Color(0xFFFFFFFF)
    val primaryTextColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val secondaryTextColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    val dismissSheet: () -> Unit = {
        scope.launch {
            try {
                sheetState.hide()
            } catch (_: Exception) {
            }
            onDismiss()
        }
    }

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
        Box(
            modifier = modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(sheetSurfaceColor)
                .testTag("paywall_single_demo_sheet_container")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = dismissSheet,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9))
                            .testTag("paywall_single_demo_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = primaryTextColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                PaywallSlideBody(
                    slide = slide,
                    primaryTextColor = primaryTextColor,
                    secondaryTextColor = secondaryTextColor,
                    showUnlockedBadge = true
                )

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun PaywallSlideBody(
    slide: PaywallSlideSpec,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    showUnlockedBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val iconRes = PaywallCatalog.getDemoIconRes(slide.demoType)
    val hugeTitleRes = PaywallCatalog.getHugeTitleRes(slide.demoType)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(130.dp),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(iconRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.35f)
            )
        }

        if (showUnlockedBadge) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = CircleShape,
                color = Color(0xFFFFF1F2)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = Color(0xFFF43F5E),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.pro_yours_perk_active_badge),
                        color = Color(0xFFBE185D),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(if (showUnlockedBadge) 12.dp else 20.dp))

        Text(
            text = stringResource(hugeTitleRes),
            color = primaryTextColor,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 30.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(slide.subtitleRes),
            color = secondaryTextColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 20.sp
        )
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
            val dotColor = if (proximity > 0.4f) activeColor else Color(0xFF94A3B8).copy(alpha = 0.4f)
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

