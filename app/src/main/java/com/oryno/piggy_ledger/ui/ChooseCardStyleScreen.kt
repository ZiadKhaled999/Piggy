package com.oryno.piggy_ledger.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private val cardStyleSwatches: List<ColorPreset> = buildList {
    add(ColorPreset("#F2643B", "Solar Coral"))
    add(ColorPreset("#739086", "Eucalyptus"))
    add(ColorPreset("#E48FC4", "Blush Pink"))
    add(ColorPreset("#64748B", "Graphite"))
    add(ColorPreset("#1E293B", "Obsidian"))
    mainPresetColors.forEach { preset ->
        if (none { it.hex.equals(preset.hex, ignoreCase = true) }) {
            add(preset)
        }
    }
}

private const val DEFAULT_PLACEHOLDER_KEY = "__default_wallet__"

private data class CardStyleItem(
    val key: String,
    val account: Account?,
    val displayName: String,
    val providerLabel: String,
    val typeTag: String,
    val balance: Double,
    val currency: String,
    val baseHex: String
)

private fun buildOrganicCardPalette(hexColor: String): List<Color> {
    val base = parseHexColor(hexColor)
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgb(), hsv)

    // Deep rich anchor tone
    val deepHsv = hsv.clone().apply {
        this[0] = (this[0] - 8f + 360f) % 360f
        this[1] = (this[1] * 1.12f).coerceIn(0f, 1f)
        this[2] = (this[2] * 0.78f).coerceIn(0.12f, 1f)
    }
    // Warm / luminous companion glow
    val glowHsv = hsv.clone().apply {
        this[0] = (this[0] + 22f) % 360f
        this[1] = (this[1] * 0.92f).coerceIn(0f, 1f)
        this[2] = (this[2] * 1.18f).coerceIn(0.25f, 1f)
    }
    // Soft highlight orb
    val mistHsv = hsv.clone().apply {
        this[0] = (this[0] + 14f) % 360f
        this[1] = (this[1] * 0.55f).coerceIn(0f, 1f)
        this[2] = (this[2] * 1.32f).coerceIn(0.35f, 1f)
    }
    return listOf(
        Color(android.graphics.Color.HSVToColor(deepHsv)),
        base,
        Color(android.graphics.Color.HSVToColor(glowHsv)),
        Color(android.graphics.Color.HSVToColor(mistHsv))
    )
}

/**
 * Rotates a composable 90 degrees clockwise cleanly within layout bounds so
 * vertical card branding sits flush along the card edge like a minimalist physical card.
 */
private fun Modifier.rotateClockwise90() = layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minHeight,
            maxWidth = constraints.maxHeight,
            minHeight = constraints.minWidth,
            maxHeight = constraints.maxWidth
        )
    )
    layout(placeable.height, placeable.width) {
        placeable.placeWithLayer(
            x = (placeable.height - placeable.width) / 2,
            y = (placeable.width - placeable.height) / 2
        ) {
            rotationZ = 90f
            transformOrigin = TransformOrigin.Center
        }
    }
}

@Composable
fun ChooseCardStyleScreen(
    viewModel: PiggyLedgerViewModel,
    initialAccountId: String? = null,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val accounts by viewModel.userAccounts.collectAsState()
    val appCurrency by viewModel.appCurrency.collectAsState()
    val isPrivacyMode by viewModel.isPrivacyModeEnabled.collectAsState()
    val totalBalance = remember(accounts, appCurrency) {
        accounts.filter { !it.exclude_from_all }.sumOf { acc ->
            CurrencyConverter.convert(acc.current_balance, acc.currency, appCurrency) ?: acc.current_balance
        }
    }

    val cardItems = remember(accounts, appCurrency, totalBalance) {
        if (accounts.isEmpty()) {
            listOf(
                CardStyleItem(
                    key = DEFAULT_PLACEHOLDER_KEY,
                    account = null,
                    displayName = "Main Wallet",
                    providerLabel = "piggy",
                    typeTag = "VIRTUAL",
                    balance = totalBalance,
                    currency = appCurrency.ifBlank { "USD" },
                    baseHex = "#F2643B"
                )
            )
        } else {
            accounts.map { acc ->
                val rawType = when (acc.type) {
                    AccountType.CASH -> "CASH"
                    AccountType.BANK -> "BANK"
                    AccountType.CARD -> "CREDIT"
                    AccountType.WALLET -> "VIRTUAL"
                    AccountType.INVESTMENT -> "INVEST"
                    AccountType.ASSET_GOLD -> "GOLD"
                    AccountType.ASSET_SILVER -> "SILVER"
                    AccountType.ASSET_PROPERTY -> "PROPERTY"
                    AccountType.CERTIFICATE -> "CERT"
                    else -> "VIRTUAL"
                }
                CardStyleItem(
                    key = acc.id,
                    account = acc,
                    displayName = acc.name.ifBlank { "Wallet" },
                    providerLabel = (acc.provider?.takeIf { it.isNotBlank() } ?: acc.name.ifBlank { "piggy" }).lowercase(),
                    typeTag = rawType,
                    balance = acc.current_balance,
                    currency = acc.currency.ifBlank { appCurrency.ifBlank { "USD" } },
                    baseHex = acc.icon_color?.takeIf { it.isNotBlank() } ?: "#E11D48"
                )
            }
        }
    }

    val startPage = remember(cardItems, initialAccountId) {
        if (initialAccountId.isNullOrBlank()) 0
        else cardItems.indexOfFirst { it.key == initialAccountId }.coerceAtLeast(0)
    }

    val pagerState = rememberPagerState(
        initialPage = startPage,
        pageCount = { cardItems.size }
    )

    // Per-card staged colors so users can swipe and style multiple cards before saving
    val pendingColors = remember { mutableStateMapOf<String, String>() }
    val activeItem = cardItems.getOrElse(pagerState.currentPage) { cardItems.first() }
    val activeHex = pendingColors[activeItem.key] ?: activeItem.baseHex

    var showCustomPanel by remember { mutableStateOf(false) }

    // HSV state synced to the active card's color
    val initialColor = remember(activeHex) { parseHexColor(activeHex) }
    val initialHsv = remember(initialColor) {
        FloatArray(3).apply { android.graphics.Color.colorToHSV(initialColor.toArgb(), this) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var brightness by remember { mutableFloatStateOf(initialHsv[2]) }

    LaunchedEffect(activeItem.key) {
        val hex = pendingColors[activeItem.key] ?: activeItem.baseHex
        val c = parseHexColor(hex)
        val hsv = FloatArray(3).apply { android.graphics.Color.colorToHSV(c.toArgb(), this) }
        hue = hsv[0]
        saturation = hsv[1]
        brightness = hsv[2]
    }

    val swatchListState = rememberLazyListState()
    LaunchedEffect(activeHex, showCustomPanel) {
        if (!showCustomPanel) {
            val matchIdx = cardStyleSwatches.indexOfFirst { it.hex.equals(activeHex, ignoreCase = true) }
            if (matchIdx >= 0) {
                swatchListState.animateScrollToItem(matchIdx.coerceAtLeast(0))
            }
        }
    }

    val editedCount = pendingColors.count { (key, newHex) ->
        val orig = cardItems.find { it.key == key }?.baseHex
        orig == null || !orig.equals(newHex, ignoreCase = true)
    }

    fun selectColorForActiveCard(hex: String) {
        val normalized = if (hex.startsWith("#")) hex.uppercase() else "#${hex.uppercase()}"
        pendingColors[activeItem.key] = normalized
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(parseHexColor(normalized).toArgb(), hsv)
        hue = hsv[0]
        saturation = hsv[1]
        brightness = hsv[2]
    }

    fun updateActiveColorFromHsv(h: Float, s: Float, v: Float) {
        hue = h
        saturation = s
        brightness = v
        val newHex = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))).toHex()
        pendingColors[activeItem.key] = newHex
    }

    fun commitStyles() {
        val changedEntries = pendingColors.entries.mapNotNull { (key, newHex) ->
            val item = cardItems.find { it.key == key } ?: return@mapNotNull null
            if (item.account == null || !item.baseHex.equals(newHex, ignoreCase = true)) {
                item to newHex
            } else {
                null
            }
        }

        if (changedEntries.isEmpty()) {
            onBack()
            return
        }

        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        var createdAccountBlocked = false
        changedEntries.forEach { (item, newHex) ->
            val account = item.account
            if (account != null) {
                viewModel.updateAccount(
                    account.copy(
                        icon_color = newHex,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } else {
                val linkableCount = accounts.count { !it.isSystemAccount && !it.is_deleted }
                if (viewModel.canAddAccount(linkableCount)) {
                    viewModel.addAccount(
                        Account(
                            name = "Main Wallet",
                            type = AccountType.CASH,
                            icon_color = newHex,
                            currency = appCurrency.ifBlank { "USD" },
                            starting_balance = totalBalance,
                            current_balance = totalBalance
                        )
                    )
                } else {
                    createdAccountBlocked = true
                    viewModel.openPaywall(
                        startFeatureId = com.oryno.piggy_ledger.ui.paywall.PaywallFeatureIds.UNLIMITED_ACCOUNTS,
                        reason = com.oryno.piggy_ledger.ui.paywall.PaywallReason.LIMIT_REACHED,
                        limitContext = context.getString(R.string.pw_limit_accounts, linkableCount)
                    )
                }
            }
        }

        PiggyAnalytics.trackDashboardAction(
            "virtual_card_color_selected",
            mapOf(
                "has_existing_account" to (accounts.isNotEmpty()),
                "edited_count" to changedEntries.size
            )
        )

        if (!createdAccountBlocked) {
            val toastMsg = if (changedEntries.size > 1) {
                context.getString(R.string.card_styles_updated_count, changedEntries.size)
            } else {
                context.getString(R.string.card_color_updated)
            }
            ToastUtil.show(context, toastMsg, Toast.LENGTH_SHORT)
            onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimalist Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("card_style_back_btn")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF3F4F6)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.go_back),
                                tint = NavyDark,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                val titleText = stringResource(R.string.choose_card_style_title)
                Text(
                    text = titleText,
                    fontSize = responsiveTitleSize(18f, titleText, minSp = 15f),
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF111111),
                    letterSpacing = (-0.3).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )

                // Symmetry placeholder matching back button width
                Spacer(modifier = Modifier.size(48.dp))
            }

            // Main Scrollable Body (Carousel + Swatches + Expandable Custom Color Picker)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // Centered Portrait Card Carousel with neighboring peek
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val horizontalPeek = when {
                        maxWidth < 360.dp -> 56.dp
                        maxWidth < 430.dp -> 68.dp
                        else -> 88.dp
                    }
                    val maxCardHeight = if (showCustomPanel) 270.dp else 400.dp
                    val cardHeight = animateDpAsState(
                        targetValue = maxCardHeight,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "card_height_anim"
                    ).value

                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = horizontalPeek),
                        pageSpacing = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cardHeight)
                    ) { page ->
                        val item = cardItems[page]
                        val displayHex = pendingColors[item.key] ?: item.baseHex
                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                            .absoluteValue
                            .coerceIn(0f, 1f)
                        val scale = lerp(0.90f, 1f, 1f - pageOffset)
                        val cardAlpha = lerp(0.84f, 1f, 1f - pageOffset)

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = cardAlpha
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (page != pagerState.currentPage) {
                                        scope.launch {
                                            pagerState.animateScrollToPage(page)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            PortraitStyleCard(
                                item = item,
                                hexColor = displayHex,
                                isPrivacyMode = isPrivacyMode,
                                isFocused = page == pagerState.currentPage,
                                modifier = Modifier
                                    .aspectRatio(0.65f, matchHeightConstraintsFirst = true)
                                    .fillMaxSize()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Subtle active card name & pager dots (whisper-quiet, uncluttered)
                AnimatedContent(
                    targetState = activeItem,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "active_card_label"
                ) { item ->
                    val isEdited = pendingColors[item.key]?.let { !it.equals(item.baseHex, ignoreCase = true) } == true
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Text(
                            text = item.displayName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF111827),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isEdited) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(activeHex))
                            )
                        }
                    }
                }

                if (cardItems.size > 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        cardItems.forEachIndexed { index, item ->
                            val isSelected = index == pagerState.currentPage
                            val itemHex = pendingColors[item.key] ?: item.baseHex
                            val dotWidth by animateDpAsState(
                                targetValue = if (isSelected) 18.dp else 6.dp,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                label = "pager_dot_w"
                            )
                            val dotColor by animateColorAsState(
                                targetValue = if (isSelected) parseHexColor(itemHex) else Color(0xFFD1D5DB),
                                label = "pager_dot_c"
                            )
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(dotWidth)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (showCustomPanel) 16.dp else 30.dp))

                // Swatch Row matching uploaded design (circular dots + ring border on selected)
                LazyRow(
                    state = swatchListState,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(cardStyleSwatches, key = { it.hex }) { preset ->
                        val isSelected = !showCustomPanel && activeHex.equals(preset.hex, ignoreCase = true)
                        val swatchColor = remember(preset.hex) { parseHexColor(preset.hex) }

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    showCustomPanel = false
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectColorForActiveCard(preset.hex)
                                }
                                .testTag("card_style_swatch_${preset.hex.removePrefix("#")}"),
                            contentAlignment = Alignment.Center
                        ) {
                            // Outer ring border on active swatch (matches uploaded screenshot)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.dp, swatchColor.copy(alpha = 0.85f), CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                            )
                        }
                    }

                    // Custom color wheel toggle swatch at the end of row
                    item(key = "custom_color_wheel") {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showCustomPanel = !showCustomPanel
                                }
                                .testTag("card_style_custom_color_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .then(
                                        if (showCustomPanel) {
                                            Modifier.border(2.dp, Color(0xFF111111), CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.sweepGradient(
                                            listOf(
                                                Color(0xFFEF4444),
                                                Color(0xFFF59E0B),
                                                Color(0xFF10B981),
                                                Color(0xFF06B6D4),
                                                Color(0xFF3B82F6),
                                                Color(0xFF8B5CF6),
                                                Color(0xFFEC4899),
                                                Color(0xFFEF4444)
                                            )
                                        )
                                    )
                                    .padding(2.5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = stringResource(R.string.custom_color_picker),
                                    tint = Color(0xFF111111),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Expandable Custom Color Picker Panel (preserves full custom color functionality)
                AnimatedVisibility(
                    visible = showCustomPanel,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = Color(0xFFF9FAFB),
                            border = BorderStroke(1.dp, Color(0xFFECEEF2))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.custom_color_picker),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp,
                                        color = Color(0xFF111827)
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFE5E7EB))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(parseHexColor(activeHex))
                                            )
                                            Text(
                                                text = activeHex.uppercase(),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF374151)
                                            )
                                        }
                                    }
                                }

                                // 2D Saturation/Brightness Canvas (supports both tap and drag)
                                val pureHueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(126.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(pureHueColor)
                                        .pointerInput(hue) {
                                            detectTapGestures { offset ->
                                                val s = (offset.x / size.width).coerceIn(0f, 1f)
                                                val v = (1f - (offset.y / size.height)).coerceIn(0f, 1f)
                                                updateActiveColorFromHsv(hue, s, v)
                                            }
                                        }
                                        .pointerInput(hue) {
                                            detectDragGestures { change, _ ->
                                                change.consume()
                                                val s = (change.position.x / size.width).coerceIn(0f, 1f)
                                                val v = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                                                updateActiveColorFromHsv(hue, s, v)
                                            }
                                        }
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(Color.White, Color.Transparent)
                                            )
                                        )
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color.Black)
                                            )
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(
                                                BiasAlignment(
                                                    horizontalBias = (saturation * 2f) - 1f,
                                                    verticalBias = ((1f - brightness) * 2f) - 1f
                                                )
                                            )
                                            .size(20.dp)
                                            .shadow(4.dp, CircleShape)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .border(2.dp, Color(0xFF111827), CircleShape)
                                    )
                                }

                                // Hue Spectrum Slider
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.Red,
                                                    Color.Yellow,
                                                    Color.Green,
                                                    Color.Cyan,
                                                    Color.Blue,
                                                    Color.Magenta,
                                                    Color.Red
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Slider(
                                        value = hue,
                                        onValueChange = { newHue ->
                                            updateActiveColorFromHsv(newHue, saturation, brightness)
                                        },
                                        valueRange = 0f..360f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = Color.Transparent,
                                            inactiveTrackColor = Color.Transparent
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                // Extended preset strip
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    extendedPalettePresets.forEach { hex ->
                                        val isExtSelected = activeHex.equals(hex, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(parseHexColor(hex))
                                                .border(
                                                    width = if (isExtSelected) 2.dp else 0.dp,
                                                    color = Color(0xFF111111),
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    selectColorForActiveCard(hex)
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Bottom Full-Width Black Pill CTA (matches uploaded screenshot)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                Button(
                    onClick = { commitStyles() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("card_style_save_btn"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0A0A0A),
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp
                    )
                ) {
                    val buttonLabel = if (editedCount > 1) {
                        stringResource(R.string.save_card_styles_count, editedCount)
                    } else {
                        stringResource(R.string.save_card_style)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (editedCount > 0) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = buttonLabel,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortraitStyleCard(
    item: CardStyleItem,
    hexColor: String,
    isPrivacyMode: Boolean,
    isFocused: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = remember(hexColor) { buildOrganicCardPalette(hexColor) }
    val cDeep by animateColorAsState(palette[0], label = "card_deep")
    val cBase by animateColorAsState(palette[1], label = "card_base")
    val cGlow by animateColorAsState(palette[2], label = "card_glow")
    val cMist by animateColorAsState(palette[3], label = "card_mist")

    val shadowElevation = if (isFocused) 18.dp else 6.dp

    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = RoundedCornerShape(28.dp),
                ambientColor = cBase.copy(alpha = 0.35f),
                spotColor = cBase.copy(alpha = 0.38f)
            )
            .clip(RoundedCornerShape(28.dp))
    ) {
        // Organic mesh gradient canvas faithfully echoing the glowing coral card in the screenshot
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(cDeep, cBase, cGlow),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
            )
            // Upper-left warm core bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cBase.copy(alpha = 0.92f), Color.Transparent),
                    center = Offset(size.width * 0.28f, size.height * 0.26f),
                    radius = size.width * 0.95f
                ),
                center = Offset(size.width * 0.28f, size.height * 0.26f),
                radius = size.width * 0.95f
            )
            // Right-edge vibrant glow sweep
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cGlow.copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.62f),
                    radius = size.width * 0.92f
                ),
                center = Offset(size.width * 0.92f, size.height * 0.62f),
                radius = size.width * 0.92f
            )
            // Subtle bottom-left pearl mist highlight
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cMist.copy(alpha = 0.62f), Color.Transparent),
                    center = Offset(size.width * 0.14f, size.height * 0.90f),
                    radius = size.width * 0.78f
                ),
                center = Offset(size.width * 0.14f, size.height * 0.90f),
                radius = size.width * 0.78f
            )
            // Delicate top sheen
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.78f, size.height * 0.08f),
                    radius = size.width * 0.52f
                ),
                center = Offset(size.width * 0.78f, size.height * 0.08f),
                radius = size.width * 0.52f
            )
        }

        // Subtle card interior elements matching the screenshot's serene composition
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            // Top-right vertical brand + wallet label
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 2.dp)
                    .rotateClockwise90(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = item.providerLabel,
                    color = Color.White.copy(alpha = 0.95f),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 150.dp)
                        .piggyReplayMask()
                )
            }

            // Bottom-left overlapping dual-circle mark (signature minimalist touch)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 2.dp, bottom = 2.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isPrivacyMode) {
                            "${getCurrencySymbol(item.currency)} ••••"
                        } else {
                            "${getCurrencySymbol(item.currency)}${String.format("%,.0f", item.balance)}"
                        },
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.piggyReplayMask()
                    )
                    Box(modifier = Modifier.size(width = 34.dp, height = 22.dp)) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.45f))
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = 12.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.65f))
                        )
                    }
                }
            }

            // Bottom-right vertical account type tag ("VIRTUAL", "BANK", "CASH", etc.)
            Text(
                text = item.typeTag,
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.6.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 12.dp, end = 2.dp)
                    .rotateClockwise90()
            )
        }
    }
}
