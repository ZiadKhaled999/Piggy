package com.oryno.piggy_ledger.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.ArrowCircleUp
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.launch
import com.oryno.piggy_ledger.ui.paywall.PaywallCatalog
import com.oryno.piggy_ledger.ui.paywall.PaywallFeatureIds
import com.oryno.piggy_ledger.ui.paywall.PaywallSingleSlideDemoSheet
import com.oryno.piggy_ledger.ui.paywall.PaywallSlideSpec
import com.oryno.piggy_ledger.ui.paywall.SubscriptionCelebrationOverlay
import com.revenuecat.purchases.CustomerInfo
import java.text.SimpleDateFormat
import java.util.Locale

private data class ProPerkPreviewSpec(
    val title: String,
    val description: String,
    val primaryImageRes: Int,
    val secondaryImageRes: Int? = null,
    val isDualImage: Boolean = false
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun PiggyProMembershipScreen(
    viewModel: PiggyLedgerViewModel,
    customerInfo: CustomerInfo?,
    showSubscriptionCelebration: Boolean = false,
    onSubscriptionCelebrationFinished: () -> Unit = {},
    onNavigateToAppLogos: () -> Unit = {},
    onNavigateToBackup: () -> Unit = {},
    onCustomerInfoUpdated: (CustomerInfo) -> Unit = {},
    onClose: (() -> Unit)?
) {
    val context = LocalContext.current

    val statusText = remember(customerInfo) {
        val activeEntitlement = customerInfo?.entitlements?.all?.values?.firstOrNull { it.isActive }
        val expDate = activeEntitlement?.expirationDate
        if (expDate != null) {
            val formatted = SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(expDate)
            if (activeEntitlement.willRenew) {
                context.getString(R.string.pro_yours_status_renews, formatted)
            } else {
                context.getString(R.string.pro_yours_status_until, formatted)
            }
        } else {
            context.getString(R.string.pro_yours_status_active)
        }
    }

    PiggyProMembershipContent(
        statusSubtitle = statusText,
        showSubscriptionCelebration = showSubscriptionCelebration,
        onSubscriptionCelebrationFinished = onSubscriptionCelebrationFinished,
        onClose = onClose,
        onManagePlaySubscription = { openPlayStoreSubscriptions(context) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PiggyProMembershipContent(
    statusSubtitle: String,
    showSubscriptionCelebration: Boolean = false,
    onSubscriptionCelebrationFinished: () -> Unit = {},
    onClose: (() -> Unit)?,
    onManagePlaySubscription: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    var activePerkPreview by remember { mutableStateOf<ProPerkPreviewSpec?>(null) }

    LaunchedEffect(Unit) {
        PiggyAnalytics.trackScreen("pro_membership_screen")
    }

    val accountsTitle = stringResource(R.string.pro_yours_perk_accounts_title)
    val accountsDetail = stringResource(R.string.pro_yours_perk_accounts_detail)
    val aiTitle = stringResource(R.string.pro_yours_perk_ai_title)
    val aiDetail = stringResource(R.string.pro_yours_perk_ai_detail)
    val budgetsTitle = stringResource(R.string.pro_yours_perk_budgets_title)
    val budgetsDetail = stringResource(R.string.pro_yours_perk_budgets_detail)
    val analyticsTitle = stringResource(R.string.pro_yours_perk_analytics_title)
    val analyticsDetail = stringResource(R.string.pro_yours_perk_analytics_detail)
    val logosHugeTitle = stringResource(R.string.pw_slide_themes_huge)
    val logosSub = stringResource(R.string.pro_yours_perk_logos_sub)
    val exportHugeTitle = stringResource(R.string.pw_slide_export_huge)
    val exportSub = stringResource(R.string.pro_yours_perk_backup_sub)

    val headlineFull = stringResource(R.string.pro_yours_headline)
    val brandPhrase = stringResource(R.string.pro_yours_headline_brand)
    val styledHeadline = remember(headlineFull, brandPhrase) {
        val startIdx = headlineFull.indexOf(brandPhrase, ignoreCase = true)
        buildAnnotatedString {
            if (startIdx >= 0) {
                val endIdx = startIdx + brandPhrase.length
                if (startIdx > 0) append(headlineFull.substring(0, startIdx))
                withStyle(SpanStyle(color = Color(0xFFBE185D))) {
                    append(headlineFull.substring(startIdx, endIdx))
                }
                if (endIdx < headlineFull.length) append(headlineFull.substring(endIdx))
            } else {
                append(headlineFull)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF3F3F8))
            .drawBehind {
                val glowCenterX = if (layoutDirection == LayoutDirection.Rtl) {
                    size.width * 0.14f
                } else {
                    size.width * 0.86f
                }
                val glowCenter = Offset(glowCenterX, size.height * 0.04f)
                val radius = size.width * 0.95f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFF43F5E).copy(alpha = 0.28f),
                            Color(0xFFFB923C).copy(alpha = 0.18f),
                            Color(0xFFC084FC).copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = glowCenter,
                        radius = radius
                    ),
                    center = glowCenter,
                    radius = radius
                )
            }
            .testTag("pro_membership_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with floating circular X close button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onClose != null) {
                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(42.dp)
                            .testTag("pro_membership_close_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = Color(0xFF0F1115),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Hero tilted 3D vibrant squircle + emblem
            PiggyProPlusEmblem(modifier = Modifier.testTag("pro_membership_emblem"))

            Spacer(modifier = Modifier.height(22.dp))

            // Bold uppercase hero headline with dark-pink brand highlight
            Text(
                text = styledHeadline,
                color = Color(0xFF0F1115),
                fontSize = responsiveTextSize(27f, styledHeadline.text, minSp = 20f),
                lineHeight = 32.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("pro_membership_headline")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF10B981),
                    modifier = Modifier
                        .size(18.dp)
                        .testTag("pro_membership_status_check")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = statusSubtitle,
                    color = Color(0xFF6B7280),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("pro_membership_status_subtitle")
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Card 1: Unlimited power (full screen width edge-to-edge)
            ProMembershipSectionCard(
                titlePrefix = stringResource(R.string.pro_yours_card1_prefix),
                titleAccent = stringResource(R.string.pro_yours_card1_accent),
                accentGradient = listOf(Color(0xFFF97316), Color(0xFFEC4899), Color(0xFF6366F1)),
                subtitle = stringResource(R.string.pro_yours_card1_sub),
                modifier = Modifier.testTag("pro_membership_card_power")
            ) {
                ProBenefitRow(
                    icon = Icons.Outlined.WorkspacePremium,
                    title = accountsTitle,
                    subtitle = stringResource(R.string.pro_yours_perk_accounts_sub),
                    onClick = {
                        PiggyAnalytics.trackEvent("pro_perk_preview_opened", mapOf("perk" to "accounts"))
                        activePerkPreview = ProPerkPreviewSpec(
                            title = accountsTitle,
                            description = accountsDetail,
                            primaryImageRes = R.drawable.demo_accounts,
                            secondaryImageRes = R.drawable.demo_goals,
                            isDualImage = true
                        )
                    },
                    modifier = Modifier.testTag("pro_perk_accounts_row")
                )
                ProBenefitBadgeRow(
                    badgeText = "x2",
                    title = aiTitle,
                    subtitle = stringResource(R.string.pro_yours_perk_ai_sub),
                    onClick = {
                        PiggyAnalytics.trackEvent("pro_perk_preview_opened", mapOf("perk" to "ai"))
                        activePerkPreview = ProPerkPreviewSpec(
                            title = aiTitle,
                            description = aiDetail,
                            primaryImageRes = R.drawable.demo_ai
                        )
                    },
                    modifier = Modifier.testTag("pro_perk_ai_row")
                )
                ProBenefitRow(
                    icon = Icons.Outlined.ArrowCircleUp,
                    title = budgetsTitle,
                    subtitle = stringResource(R.string.pro_yours_perk_budgets_sub),
                    onClick = {
                        PiggyAnalytics.trackEvent("pro_perk_preview_opened", mapOf("perk" to "budgets"))
                        activePerkPreview = ProPerkPreviewSpec(
                            title = budgetsTitle,
                            description = budgetsDetail,
                            primaryImageRes = R.drawable.demo_categories
                        )
                    },
                    modifier = Modifier.testTag("pro_perk_budgets_row")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Card 2: Smarter insights & personalization (full screen width edge-to-edge)
            ProMembershipSectionCard(
                titlePrefix = stringResource(R.string.pro_yours_card2_prefix),
                titleAccent = stringResource(R.string.pro_yours_card2_accent),
                accentGradient = listOf(Color(0xFF8B5CF6), Color(0xFF4F46E5)),
                subtitle = stringResource(R.string.pro_yours_card2_sub),
                modifier = Modifier.testTag("pro_membership_card_insights")
            ) {
                ProBenefitRow(
                    icon = Icons.Outlined.Analytics,
                    title = analyticsTitle,
                    subtitle = stringResource(R.string.pro_yours_perk_analytics_sub),
                    onClick = {
                        PiggyAnalytics.trackEvent("pro_perk_preview_opened", mapOf("perk" to "analytics"))
                        activePerkPreview = ProPerkPreviewSpec(
                            title = analyticsTitle,
                            description = analyticsDetail,
                            primaryImageRes = R.drawable.demo_analytics
                        )
                    },
                    modifier = Modifier.testTag("pro_perk_analytics_row")
                )
                ProBenefitRow(
                    icon = Icons.Outlined.Palette,
                    title = stringResource(R.string.pro_yours_perk_logos_title),
                    subtitle = stringResource(R.string.pro_yours_perk_logos_sub),
                    onClick = {
                        PiggyAnalytics.trackEvent("pro_perk_preview_opened", mapOf("perk" to "logos"))
                        activePerkPreview = ProPerkPreviewSpec(
                            title = logosHugeTitle,
                            description = logosSub,
                            primaryImageRes = R.drawable.demo_themes
                        )
                    },
                    modifier = Modifier.testTag("pro_perk_logos_row")
                )
                ProBenefitRow(
                    icon = Icons.Outlined.CloudDone,
                    title = stringResource(R.string.pro_yours_perk_backup_title),
                    subtitle = stringResource(R.string.pro_yours_perk_backup_sub),
                    onClick = {
                        PiggyAnalytics.trackEvent("pro_perk_preview_opened", mapOf("perk" to "backup"))
                        activePerkPreview = ProPerkPreviewSpec(
                            title = exportHugeTitle,
                            description = exportSub,
                            primaryImageRes = R.drawable.demo_export
                        )
                    },
                    modifier = Modifier.testTag("pro_perk_backup_row")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Card 3: Manage plan (full screen width edge-to-edge -> Google Play subscriptions)
            ProMembershipSectionCard(
                titlePrefix = stringResource(R.string.pro_yours_card3_prefix),
                titleAccent = stringResource(R.string.pro_yours_card3_accent),
                accentGradient = listOf(Color(0xFF10B981), Color(0xFF0D9488)),
                subtitle = stringResource(R.string.pro_yours_card3_sub),
                modifier = Modifier.testTag("pro_membership_card_plan")
            ) {
                ProBenefitRow(
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    title = stringResource(R.string.pro_yours_restore_title),
                    subtitle = stringResource(R.string.pro_yours_restore_sub),
                    onClick = {
                        PiggyAnalytics.trackEvent("pro_manage_play_subscription_clicked")
                        if (onManagePlaySubscription != null) {
                            onManagePlaySubscription()
                        } else {
                            openPlayStoreSubscriptions(context)
                        }
                    },
                    modifier = Modifier.testTag("pro_perk_restore_row")
                )
            }
        }

        if (showSubscriptionCelebration) {
            SubscriptionCelebrationOverlay(
                onFinished = onSubscriptionCelebrationFinished
            )
        }
    }

    activePerkPreview?.let { spec ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        val dismissSheet: () -> Unit = {
            scope.launch {
                try {
                    sheetState.hide()
                } catch (_: Exception) {}
                activePerkPreview = null
            }
        }

        ModalBottomSheet(
            onDismissRequest = { activePerkPreview = null },
            sheetState = sheetState,
            containerColor = Color.Transparent,
            scrimColor = Color.Black.copy(alpha = 0.56f),
            dragHandle = null,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(Color.White)
                    .testTag("paywall_single_demo_sheet_container")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = dismissSheet,
                            shape = CircleShape,
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .testTag("paywall_single_demo_close_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = Color(0xFF0F172A),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    if (spec.isDualImage && spec.secondaryImageRes != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(110.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(spec.primaryImageRes),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .scale(1.25f)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "/",
                                fontSize = 36.sp,
                                fontWeight = FontWeight.ExtraLight,
                                color = Color(0xFFCBD5E1)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier.size(110.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(spec.secondaryImageRes),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .scale(1.25f)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(spec.primaryImageRes),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(130.dp)
                                    .scale(1.35f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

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

                    Spacer(modifier = Modifier.height(14.dp))

                    val perkTitleSize = responsiveTitleSize(22f, spec.title)
                    Text(
                        text = spec.title,
                        color = Color(0xFF0F1115),
                        fontSize = perkTitleSize,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        lineHeight = perkTitleSize * 1.27f,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = spec.description,
                        color = Color(0xFF475569),
                        fontSize = 14.5.sp,
                        lineHeight = 21.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

internal fun openPlayStoreSubscriptions(context: Context) {
    val pkg = context.packageName
    val specificUri = Uri.parse("https://play.google.com/store/account/subscriptions?package=$pkg")
    val fallbackUri = Uri.parse("https://play.google.com/store/account/subscriptions")

    val attempts = listOf(
        Intent(Intent.ACTION_VIEW, specificUri).apply {
            setPackage("com.android.vending")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        Intent(Intent.ACTION_VIEW, specificUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        Intent(Intent.ACTION_VIEW, fallbackUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    )

    for (intent in attempts) {
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
        } catch (_: Exception) {
        }
    }
    ToastUtil.show(context, context.getString(R.string.pro_yours_play_store_error), Toast.LENGTH_LONG)
}

@Composable
private fun PiggyProPlusEmblem(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(104.dp),
        contentAlignment = Alignment.Center
    ) {
        // Soft extruded 3D backing layer
        Box(
            modifier = Modifier
                .size(86.dp)
                .offset(x = 4.dp, y = 5.dp)
                .graphicsLayer { rotationZ = -13f }
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(24.dp),
                    spotColor = Color(0xFFF43F5E).copy(alpha = 0.45f)
                )
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFDB2777),
                            Color(0xFFEA580C)
                        )
                    )
                )
        )

        // Front vibrant squircle with crisp geometric '+' mark
        Box(
            modifier = Modifier
                .size(86.dp)
                .graphicsLayer { rotationZ = -13f }
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFE879F9),
                            Color(0xFFF43F5E),
                            Color(0xFFFB923C),
                            Color(0xFFFACC15)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(240f, 240f)
                    )
                )
                .border(1.2.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.Canvas(modifier = Modifier.size(48.dp)) {
                val thickness = size.width * 0.28f
                val radius = CornerRadius(thickness * 0.16f, thickness * 0.16f)
                // Horizontal bar
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(0f, (size.height - thickness) / 2f),
                    size = Size(size.width, thickness),
                    cornerRadius = radius
                )
                // Vertical bar
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset((size.width - thickness) / 2f, 0f),
                    size = Size(thickness, size.height),
                    cornerRadius = radius
                )
            }
        }
    }
}

@Composable
private fun ProMembershipSectionCard(
    titlePrefix: String,
    titleAccent: String,
    accentGradient: List<Color>,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(25.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFEBEBF2)),
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = Color(0xFF0F1115),
                            fontWeight = FontWeight.ExtraBold
                        )
                    ) {
                        append(titlePrefix)
                        append(" ")
                    }
                    withStyle(
                        SpanStyle(
                            brush = Brush.horizontalGradient(colors = accentGradient),
                            fontWeight = FontWeight.ExtraBold
                        )
                    ) {
                        append(titleAccent)
                    }
                },
                fontSize = 20.sp,
                lineHeight = 26.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = subtitle,
                color = Color(0xFF6B7280),
                fontSize = 13.5.sp,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun ProBenefitRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(34.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF18181B),
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color(0xFF0F1115),
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = Color(0xFF6B7280),
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Color(0xFF9CA3AF),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ProBenefitBadgeRow(
    badgeText: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(34.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = badgeText,
                color = Color(0xFF18181B),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color(0xFF0F1115),
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = Color(0xFF6B7280),
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Color(0xFF9CA3AF),
            modifier = Modifier.size(20.dp)
        )
    }
}
