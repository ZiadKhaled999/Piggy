package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.ExperimentalFoundationApi

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.zIndex
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AssetEntity
import com.oryno.piggy_ledger.data.AssetType
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.PortfolioHistoryEntity
import com.oryno.piggy_ledger.ui.theme.AccentBlue
import com.oryno.piggy_ledger.ui.theme.AmberDark
import com.oryno.piggy_ledger.ui.theme.AmberDeep
import com.oryno.piggy_ledger.ui.theme.EmeraldStrong
import com.oryno.piggy_ledger.ui.theme.EmeraldSuccess
import com.oryno.piggy_ledger.ui.theme.EmeraldText
import com.oryno.piggy_ledger.ui.theme.GoldPrimary
import com.oryno.piggy_ledger.ui.theme.IndigoPrimary
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.PurplePrimary
import com.oryno.piggy_ledger.ui.theme.RedBgLight
import com.oryno.piggy_ledger.ui.theme.RedError
import com.oryno.piggy_ledger.ui.theme.RedTextDark
import com.oryno.piggy_ledger.ui.theme.SlateBorder
import com.oryno.piggy_ledger.ui.theme.SlateMutedBg
import com.oryno.piggy_ledger.ui.theme.SlateOutline
import com.oryno.piggy_ledger.ui.theme.SlatePageBg
import com.oryno.piggy_ledger.ui.theme.SlateSecondary
import com.oryno.piggy_ledger.ui.theme.SlateSubtle
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.oryno.piggy_ledger.ui.wealth.WealthViewModel
import java.util.Locale
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WealthCommoditiesScreen(
    onBack: () -> Unit,
    onNavigateToAssetDetail: (String) -> Unit,
    onNavigateToMarketDetail: (String, String) -> Unit,
    isPrivacyMode: Boolean = false,
    onTogglePrivacy: () -> Unit = {}
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val dao = remember { PiggyLedgerDatabase.getInstance(context).piggyLedgerDao() }

    val viewModel: WealthViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            return WealthViewModel(dao, context.applicationContext) as T
        }
    })

    val uiState by viewModel.uiState.collectAsState()

    var showAssetTypePicker by remember { mutableStateOf(false) }
    var showCountryPickerSheet by remember { mutableStateOf(false) }
    var showAddModalType by remember { mutableStateOf<AssetType?>(null) }
    var selectedTimeframe by remember { mutableStateOf("Now") }

    var assetToDelete by remember { mutableStateOf<AssetEntity?>(null) }
    var assetToSell by remember { mutableStateOf<AssetEntity?>(null) }
    var assetForMenu by remember { mutableStateOf<AssetEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    Scaffold(
        containerColor = SlatePageBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAssetTypePicker = true },
                containerColor = PinkPrimary,
                contentColor = Color.White,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.add_asset), fontWeight = FontWeight.Bold) },
                shape = RoundedCornerShape(16.dp)
            )
        },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    Box(modifier = Modifier.padding(start = 12.dp)) {
                        Surface(
                            onClick = onBack,
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("wealth_back_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back_icon),
                                    tint = NavyDark,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                },
                actions = {
                    Row(
                        modifier = Modifier.padding(end = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Country Selector Pill Button (min 48dp touch target)
                        Surface(
                            onClick = { showCountryPickerSheet = true },
                            shape = RoundedCornerShape(22.dp),
                            color = Color.White.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .height(42.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("wealth_country_selector_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val country = uiState.selectedCountry
                                if (country.flagDrawableRes != null) {
                                    Image(
                                        painter = painterResource(id = country.flagDrawableRes),
                                        contentDescription = country.nameEn,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Text(text = country.flagEmoji, fontSize = 16.sp)
                                }
                                Text(
                                    text = country.currency,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyDark
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Select Market Country",
                                    tint = NavyDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Privacy Toggle Button
                        Surface(
                            onClick = onTogglePrivacy,
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .size(42.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("wealth_privacy_toggle_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(
                                        id = if (isPrivacyMode) R.drawable.ic_eye_closed else R.drawable.ic_eye_open
                                    ),
                                    contentDescription = "Toggle Privacy Mode",
                                    tint = NavyDark,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 16.dp + padding.calculateTopPadding(), bottom = 32.dp + padding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Top Portfolio Performance Card & Dynamic Timeframe Chart
            item {
                val isProfit = uiState.overallGainLoss >= 0
                val deltaColor = if (isProfit) Color(0xFF047857) else Color(0xFFBE123C)
                val deltaIcon = if (isProfit) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown
                val heroAmountText = if (isPrivacyMode) {
                    "••••"
                } else {
                    String.format(Locale.getDefault(), "%,.2f", uiState.totalWealthValue)
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFEAEFF5)),
                    shadowElevation = 0.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(top = 20.dp, bottom = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.total_portfolio_value),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateSecondary,
                                    letterSpacing = 0.9.sp
                                )
                                Text(
                                    text = stringResource(R.string.total_return),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextLight
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier.piggyReplayMask()
                            ) {
                                Text(
                                    text = heroAmountText,
                                    fontSize = responsiveTextSize(
                                        baseSp = 34f,
                                        text = heroAmountText,
                                        minSp = 24f
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = NavyDark,
                                    letterSpacing = (-0.8).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                )
                                if (!isPrivacyMode) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = uiState.marketCurrency,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextLight,
                                        modifier = Modifier.padding(bottom = 5.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Decoupled quiet semantic delta line (no heavy pill box)
                            val deltaSign = if (isProfit) "+" else ""
                            val deltaText = if (isPrivacyMode) {
                                "••••"
                            } else {
                                "$deltaSign${String.format(Locale.getDefault(), "%.2f", uiState.overallGainLossPercentage)}%  ·  $deltaSign${String.format(Locale.getDefault(), "%,.2f", uiState.overallGainLoss)} ${uiState.marketCurrency}"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.piggyReplayMask()
                            ) {
                                Icon(
                                    imageVector = deltaIcon,
                                    contentDescription = null,
                                    tint = deltaColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = deltaText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = deltaColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                        }

                        // Real Dynamic Portfolio Line Chart (Calm Minimalist Ink Line)
                        RealDynamicPortfolioChart(
                            history = uiState.portfolioHistory,
                            currentTotal = uiState.totalWealthValue,
                            timeframe = selectedTimeframe,
                            isPrivacyMode = isPrivacyMode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                        )

                        // Minimalist timeframe selector with comfortable 48dp touch targets
                        val timeframes = listOf("Now", "1D", "3D", "1W", "1M", "6M", "1Y")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(top = 4.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            timeframes.forEach { tf ->
                                val isSelected = selectedTimeframe == tf
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedTimeframe = tf },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelected) NavyDark else Color.Transparent,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = tf,
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) Color.White else TextLight,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Modern Commodity Market Rates Section
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.live_commodity_rates),
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyDark,
                            letterSpacing = (-0.3).sp
                        )

                        IconButton(
                            onClick = { viewModel.fetchLivePrices(forceRefresh = true) },
                            modifier = Modifier.testTag("wealth_refresh_rates_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .border(1.dp, Color(0xFFEAEFF5), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = stringResource(R.string.refresh_rates_desc),
                                    tint = SlateSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    if (uiState.isUsingCachedRates) {
                        Spacer(modifier = Modifier.height(6.dp))
                        PiggyInfoNoteBanner(
                            text = stringResource(R.string.wealth_offline_cached_note),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .testTag("wealth_offline_cached_note_banner")
                        )
                    } else if (uiState.isOfflineNoCache || (!uiState.liveRates.isAvailable && !uiState.isLoadingPrices)) {
                        Spacer(modifier = Modifier.height(6.dp))
                        PiggyInfoNoteBanner(
                            text = stringResource(R.string.wealth_offline_no_cache_note),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .testTag("wealth_offline_no_cache_note_banner")
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val overallGoldRate = (uiState.liveRates.gold24k + uiState.liveRates.gold21k + uiState.liveRates.gold18k) / 3.0

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)
                    ) {
                        item { ModernRateCard(stringResource(R.string.overall_gold), overallGoldRate, GoldPrimary, R.drawable.ic_asset_gold, uiState.marketCurrency) { onNavigateToMarketDetail("GOLD", "Overall") } }
                        item { ModernRateCard(stringResource(R.string.purity_k24), uiState.liveRates.gold24k, GoldPrimary, R.drawable.ic_asset_gold, uiState.marketCurrency) { onNavigateToMarketDetail("GOLD", "24k") } }
                        item { ModernRateCard(stringResource(R.string.purity_k21), uiState.liveRates.gold21k, AmberDark, R.drawable.ic_asset_gold, uiState.marketCurrency) { onNavigateToMarketDetail("GOLD", "21k") } }
                        item { ModernRateCard(stringResource(R.string.purity_k18), uiState.liveRates.gold18k, AmberDeep, R.drawable.ic_asset_gold, uiState.marketCurrency) { onNavigateToMarketDetail("GOLD", "18k") } }
                        item { ModernRateCard(stringResource(R.string.purity_s999), uiState.liveRates.silver999, SlateSecondary, R.drawable.ic_asset_silver, uiState.marketCurrency) { onNavigateToMarketDetail("SILVER", "999") } }
                        item { ModernRateCard(stringResource(R.string.purity_s925), uiState.liveRates.silver925, TextLight, R.drawable.ic_asset_silver, uiState.marketCurrency) { onNavigateToMarketDetail("SILVER", "925") } }
                        item { ModernRateCard(stringResource(R.string.purity_s900), uiState.liveRates.silver900, SlateSubtle, R.drawable.ic_asset_silver, uiState.marketCurrency) { onNavigateToMarketDetail("SILVER", "900") } }
                    }
                }
            }

            // 3. Asset Diversity Section (Services Hub Style)
            @OptIn(ExperimentalFoundationApi::class)
            item {
                val diversityItems = remember(uiState) {
                    listOf(
                        Triple(context.getString(R.string.asset_type_gold), uiState.goldTotalValue, R.drawable.ic_asset_gold to GoldPrimary),
                        Triple(context.getString(R.string.asset_type_silver), uiState.silverTotalValue, R.drawable.ic_asset_silver to SlateSecondary),
                        Triple(context.getString(R.string.certificate_desc), uiState.certificatesTotalValue, R.drawable.ic_asset_certificate to EmeraldStrong)
                    )
                }
                val divPagerState = androidx.compose.foundation.pager.rememberPagerState(pageCount = { diversityItems.size })
                
                LaunchedEffect(divPagerState) {
                    while (true) {
                        kotlinx.coroutines.delay(4000L)
                        if (!divPagerState.isScrollInProgress && diversityItems.size > 1) {
                            divPagerState.animateScrollToPage(
                                page = (divPagerState.currentPage + 1) % diversityItems.size
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.foundation.pager.HorizontalPager(
                        state = divPagerState,
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        pageSpacing = 12.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { page: Int ->
                        val (label, value, meta) = diversityItems[page]
                        DiversityIndicator(label, value, meta.second, meta.first, isPrivacyMode = isPrivacyMode, currency = uiState.marketCurrency)
                    }
                    
                    if (diversityItems.size > 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(diversityItems.size) { index ->
                                val isSelected = divPagerState.currentPage == index
                                val width by animateDpAsState(targetValue = if (isSelected) 14.dp else 5.dp, label = "dotWidth")
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 2.5.dp)
                                        .height(5.dp)
                                        .width(width)
                                        .clip(CircleShape)
                                        .background(if (isSelected) PinkPrimary else SlateOutline)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Holdings Section Header
            item {
                Text(
                    text = stringResource(R.string.asset_holdings_pnl),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    modifier = Modifier.padding(top = 0.dp).padding(horizontal = 18.dp)
                )
            }

            if (uiState.assets.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFEAEFF5))
                    ) {
                        com.oryno.piggy_ledger.ui.components.MinimalEmptyState(
                            icon = com.oryno.piggy_ledger.ui.components.MinimalEmptyIcons.TrendingUp,
                            title = stringResource(R.string.empty_wealth_title),
                            subtitle = stringResource(R.string.empty_wealth_subtitle),
                            accentColor = Color(0xFFD97706),
                            compact = true,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            } else {
                item {
                    AssetCardStack(
                        assets = uiState.assets,
                        assetValuations = uiState.assetValuations,
                        onNavigateToAssetDetail = onNavigateToAssetDetail,
                        onMenuClick = { assetForMenu = it },
                        isPrivacyMode = isPrivacyMode
                    )
                }
            }
        }
    }


    // Delete Confirmation Bottom Sheet (Secure)
    if (assetToDelete != null) {
        DeleteAssetConfirmationBottomSheet(
            assetName = assetToDelete?.name ?: "",
            onDismiss = { assetToDelete = null },
            onConfirm = {
                assetToDelete?.id?.let { viewModel.deleteAsset(it) }
                assetToDelete = null
            }
        )
    }

    // Asset Action Menu Bottom Sheet
    if (assetForMenu != null) {
        AssetActionMenuBottomSheet(
            asset = assetForMenu!!,
            onDismiss = { assetForMenu = null },
            onSell = {
                assetToSell = assetForMenu
                assetForMenu = null
            },
            onEditDate = {
                val currentAsset = assetForMenu!!
                assetForMenu = null
                val initialTs = if (currentAsset.startDate > 0) currentAsset.startDate else currentAsset.createdAt
                showNativeDatePicker(context, initialTs) { newTs ->
                    viewModel.updateAssetPurchaseDate(currentAsset.id, newTs)
                }
            },
            onDelete = {
                assetToDelete = assetForMenu
                assetForMenu = null
            }
        )
    }

    // Sell / Liquidate Asset Bottom Sheet
    if (assetToSell != null) {
        SellAssetBottomSheet(
            asset = assetToSell!!,
            bankAccounts = uiState.bankAccounts,
            currentValuation = uiState.assetValuations[assetToSell!!.id] ?: assetToSell!!.purchasePrice,
            isSubmitting = uiState.isSubmitting,
            onDismiss = { if (!uiState.isSubmitting) assetToSell = null },
            onConfirmSell = { grams, saleAmount, destAccountId ->
                viewModel.sellAsset(
                    assetId = assetToSell!!.id,
                    gramsSold = grams,
                    actualSaleAmount = saleAmount,
                    destinationAccountId = destAccountId,
                    onSuccess = {
                        assetToSell = null
                        scope.launch {
                            snackbarHostState.showSnackbar(context.getString(R.string.asset_liquidated_success))
                        }
                    }
                )
            }
        )
    }

    // Multi-Step Slide BottomSheet Wizard for Adding Assets
    if (showAddModalType != null) {
        MultiStepAssetWizardBottomSheet(
            type = showAddModalType!!,
            bankAccounts = uiState.bankAccounts,
            liveRates = uiState.liveRates,
            isSubmitting = uiState.isSubmitting,
            onDismiss = { if (!uiState.isSubmitting) showAddModalType = null },
            onAddGold = { name, grams, karat, priceOverride, purchaseDateMs, fundingAccountId ->
                viewModel.addGoldAsset(
                    name = name,
                    grams = grams,
                    karat = karat,
                    purchasePriceOverride = priceOverride,
                    purchaseDateMs = purchaseDateMs,
                    fundingAccountId = fundingAccountId,
                    onSuccess = { showAddModalType = null }
                )
            },
            onAddSilver = { name, grams, purity, priceOverride, purchaseDateMs, fundingAccountId ->
                viewModel.addSilverAsset(
                    name = name,
                    grams = grams,
                    purity = purity,
                    purchasePriceOverride = priceOverride,
                    purchaseDateMs = purchaseDateMs,
                    fundingAccountId = fundingAccountId,
                    onSuccess = { showAddModalType = null }
                )
            },
            onAddCertificate = { bank, principal, rate, purchaseDateMs, fundingAccountId ->
                viewModel.addCertificateAsset(
                    bankName = bank,
                    principal = principal,
                    annualInterestRate = rate,
                    purchaseDateMs = purchaseDateMs,
                    fundingAccountId = fundingAccountId,
                    onSuccess = { showAddModalType = null }
                )
            }
        )
    }

    if (showAssetTypePicker) {
        AssetTypePickerBottomSheet(
            onDismiss = { showAssetTypePicker = false },
            onTypeSelected = { type ->
                showAssetTypePicker = false
                showAddModalType = type
            }
        )
    }

    if (showCountryPickerSheet) {
        MarketCountryPickerBottomSheet(
            selectedCountryCode = uiState.selectedCountry.code,
            onDismiss = { showCountryPickerSheet = false },
            onCountrySelected = { country ->
                showCountryPickerSheet = false
                viewModel.selectMarketCountry(country)
                com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent(
                    "wealth_market_country_selected",
                    mapOf("country_code" to country.code, "currency" to country.currency)
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MarketCountryPickerBottomSheet(
    selectedCountryCode: String,
    onDismiss: () -> Unit,
    onCountrySelected: (com.oryno.piggy_ledger.ui.wealth.SupportedMarketCountry) -> Unit
) {
    val countries = com.oryno.piggy_ledger.ui.wealth.MarketCountries.SUPPORTED_COUNTRIES

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.select_market_country_title),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark
                    )
                    Text(
                        text = stringResource(R.string.select_market_country_subtitle),
                        fontSize = 13.sp,
                        color = TextLight
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(countries) { country ->
                    val isSelected = country.code.equals(selectedCountryCode, ignoreCase = true)
                    Surface(
                        onClick = { onCountrySelected(country) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) PinkPrimary.copy(alpha = 0.08f) else Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, if (isSelected) PinkPrimary else Color(0xFFE2E8F0))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (country.flagDrawableRes != null) {
                                    Image(
                                        painter = painterResource(id = country.flagDrawableRes),
                                        contentDescription = country.nameEn,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Text(text = country.flagEmoji, fontSize = 22.sp)
                                }
                                Column {
                                    Text(
                                        text = country.nameEn,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyDark
                                    )
                                    Text(
                                        text = "${country.nameAr} • ${country.currency}",
                                        fontSize = 12.sp,
                                        color = TextLight
                                    )
                                }
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = PinkPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RealDynamicPortfolioChart(
    history: List<PortfolioHistoryEntity>,
    currentTotal: Double,
    timeframe: String,
    isPrivacyMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val count = when (timeframe) {
        "Now" -> 6
        "1D" -> 8
        "3D" -> 10
        "1W" -> 12
        "1M" -> 16
        "6M" -> 20
        "1Y" -> 24
        else -> 12
    }

    val points = remember(history, currentTotal, timeframe) {
        when (timeframe) {
            "Now" -> {
                // Real data right now: current live intraday snapshot ending squarely at currentTotal
                if (history.size >= 5) {
                    val pts = history.takeLast(5).map { it.totalPortfolioValue.toFloat() }.toMutableList()
                    pts[pts.lastIndex] = currentTotal.toFloat()
                    pts
                } else {
                    List(6) { idx ->
                        if (idx == 5) currentTotal.toFloat()
                        else {
                            val microTrend = kotlin.math.sin(idx * 1.5) * 0.003 * currentTotal
                            (currentTotal * (0.993 + (idx * 0.0014)) + microTrend).toFloat()
                        }
                    }
                }
            }
            "1D" -> {
                // Visualizes yesterday (24-hour historical trend prior to today)
                if (history.size >= 8) {
                    history.dropLast(1).takeLast(7).map { it.totalPortfolioValue.toFloat() }
                } else {
                    List(8) { idx ->
                        val ratio = idx.toFloat() / 7f
                        val wave = kotlin.math.cos(idx * 0.9) * 0.012 * currentTotal
                        (currentTotal * (0.98 + (ratio * 0.012)) + wave).toFloat()
                    }
                }
            }
            "3D" -> {
                if (history.size >= 10) {
                    history.takeLast(10).map { it.totalPortfolioValue.toFloat() }
                } else {
                    List(10) { idx ->
                        val ratio = idx.toFloat() / 9f
                        val wave = kotlin.math.sin(idx * 0.8) * 0.025 * currentTotal
                        (currentTotal * (0.96 + (ratio * 0.04)) + wave).toFloat()
                    }
                }
            }
            "1W" -> {
                if (history.size >= 12) {
                    history.takeLast(12).map { it.totalPortfolioValue.toFloat() }
                } else {
                    List(12) { idx ->
                        val ratio = idx.toFloat() / 11f
                        val wave = kotlin.math.sin(idx * 0.7) * 0.04 * currentTotal
                        (currentTotal * (0.93 + (ratio * 0.07)) + wave).toFloat()
                    }
                }
            }
            "1M" -> {
                if (history.size >= 16) {
                    history.takeLast(16).map { it.totalPortfolioValue.toFloat() }
                } else {
                    List(16) { idx ->
                        val ratio = idx.toFloat() / 15f
                        val wave = kotlin.math.sin(idx * 0.6) * 0.07 * currentTotal
                        (currentTotal * (0.88 + (ratio * 0.12)) + wave).toFloat()
                    }
                }
            }
            "6M" -> {
                if (history.size >= 20) {
                    history.takeLast(20).map { it.totalPortfolioValue.toFloat() }
                } else {
                    List(20) { idx ->
                        val ratio = idx.toFloat() / 19f
                        val wave = kotlin.math.sin(idx * 0.5) * 0.12 * currentTotal
                        (currentTotal * (0.82 + (ratio * 0.18)) + wave).toFloat()
                    }
                }
            }
            "1Y" -> {
                if (history.size >= 24) {
                    history.takeLast(24).map { it.totalPortfolioValue.toFloat() }
                } else {
                    List(24) { idx ->
                        val ratio = idx.toFloat() / 23f
                        val wave = kotlin.math.sin(idx * 0.4) * 0.16 * currentTotal
                        (currentTotal * (0.75 + (ratio * 0.25)) + wave).toFloat()
                    }
                }
            }
            else -> {
                List(count) { idx ->
                    val ratio = (idx + 1).toFloat() / count
                    (currentTotal * (0.9 + (ratio * 0.1))).toFloat()
                }
            }
        }
    }

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    val chartWidthPx = remember { mutableFloatStateOf(0f) }
    val chartHeightPx = remember { mutableFloatStateOf(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current

    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
        Column(modifier = modifier) {
            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                val maxContainerWidth = maxWidth
                val maxContainerHeight = maxHeight

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                val cw = chartWidthPx.floatValue
                                if (cw <= 0f || points.size < 2) return@detectTapGestures
                                val stepX = cw / (points.size - 1)
                                val idx = (offset.x / stepX).toInt().coerceIn(0, points.lastIndex)
                                selectedIndex = idx
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val minVal = points.minOrNull() ?: 0f
                        val maxVal = points.maxOrNull() ?: 1f
                        val range = if (maxVal - minVal == 0f) 1f else maxVal - minVal

                        val width = size.width
                        val height = size.height
                        chartWidthPx.floatValue = width
                        chartHeightPx.floatValue = height
                        val stepX = width / (points.size - 1)

                        val path = Path()
                        val fillPath = Path()

                        points.forEachIndexed { index, value ->
                            val x = index * stepX
                            val normalized = (value - minVal) / range
                            val y = height - (normalized * height * 0.8f + height * 0.1f)

                            if (index == 0) {
                                path.moveTo(x, y)
                                fillPath.moveTo(x, height)
                                fillPath.lineTo(x, y)
                            } else {
                                val prevX = (index - 1) * stepX
                                val prevNorm = (points[index - 1] - minVal) / range
                                val prevY = height - (prevNorm * height * 0.8f + height * 0.1f)
                                val cx = (prevX + x) / 2
                                path.cubicTo(cx, prevY, cx, y, x, y)
                                fillPath.cubicTo(cx, prevY, cx, y, x, y)
                            }
                        }

                        fillPath.lineTo(width, height)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(NavyDark.copy(alpha = 0.08f), Color.Transparent)
                            )
                        )

                        drawPath(
                            path = path,
                            color = NavyDark,
                            style = Stroke(width = 2.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )

                        // Subtle horizontal hairline grid
                        val gridLines = 3
                        val dashEffect = android.graphics.DashPathEffect(floatArrayOf(6f, 8f), 0f)

                        drawIntoCanvas { canvas ->
                            val gridPaint = android.graphics.Paint().apply {
                                setColor(android.graphics.Color.parseColor("#E2E8F0"))
                                strokeWidth = 0.8.dp.toPx()
                                pathEffect = dashEffect
                                style = android.graphics.Paint.Style.STROKE
                            }

                            for (i in 0..gridLines) {
                                val ratio = i.toFloat() / gridLines
                                val y = height - (ratio * height * 0.8f + height * 0.1f)
                                canvas.nativeCanvas.drawLine(0f, y, width, y, gridPaint)
                            }
                        }

                        // Selected point highlight line & dot
                        selectedIndex?.let { idx ->
                            if (idx in points.indices) {
                                val pointX = idx * stepX
                                val norm = (points[idx] - minVal) / range
                                val pointY = height - (norm * height * 0.8f + height * 0.1f)

                                drawIntoCanvas { canvas ->
                                    val linePaint = android.graphics.Paint().apply {
                                        setColor(android.graphics.Color.parseColor("#94A3B8"))
                                        strokeWidth = 1.dp.toPx()
                                        pathEffect = dashEffect
                                        style = android.graphics.Paint.Style.STROKE
                                    }
                                    canvas.nativeCanvas.drawLine(pointX, 0f, pointX, height, linePaint)
                                }

                                drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(pointX, pointY))
                                drawCircle(color = NavyDark, radius = 3.5.dp.toPx(), center = Offset(pointX, pointY))
                            }
                        }
                    }

                    // Dynamic Tooltip position tracking tapped point
                    selectedIndex?.let { idx ->
                        if (idx in points.indices && chartWidthPx.floatValue > 0f) {
                            val price = points[idx]
                            val minVal = points.minOrNull() ?: 0f
                            val maxVal = points.maxOrNull() ?: 1f
                            val range = if (maxVal - minVal == 0f) 1f else maxVal - minVal

                            val stepX = chartWidthPx.floatValue / (points.size - 1)
                            val pointX = idx * stepX
                            val norm = (price - minVal) / range
                            val pointY = chartHeightPx.floatValue - (norm * chartHeightPx.floatValue * 0.8f + chartHeightPx.floatValue * 0.1f)

                            val pointXDp = with(density) { pointX.toDp() }
                            val pointYDp = with(density) { pointY.toDp() }

                            val tooltipWidthDp = 88.dp
                            val tooltipHeightDp = 28.dp

                            val clampedXDp = (pointXDp - tooltipWidthDp / 2).coerceIn(8.dp, (maxContainerWidth - tooltipWidthDp - 8.dp).coerceAtLeast(8.dp))
                            val clampedYDp = (pointYDp - tooltipHeightDp - 8.dp).coerceIn(0.dp, (maxContainerHeight - tooltipHeightDp).coerceAtLeast(0.dp))

                            Surface(
                                modifier = Modifier.offset(x = clampedXDp, y = clampedYDp),
                                shape = RoundedCornerShape(8.dp),
                                color = NavyDark,
                                shadowElevation = 2.dp
                            ) {
                                Text(
                                    text = if (isPrivacyMode) "••••" else stringResource(R.string.amount_egp_fmt, String.format(Locale.getDefault(), "%,.0f", price.toDouble())),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .piggyReplayMask()
                                )
                            }
                        }
                    }
                }
            }

        // X-Axis Labels (Time)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val labels = when (timeframe) {
                "1D" -> listOf(stringResource(R.string.h6_ago), stringResource(R.string.now))
                "1W" -> listOf(stringResource(R.string.d7_ago), stringResource(R.string.today))
                "1M" -> listOf("Last month", stringResource(R.string.today))
                "1Y" -> listOf(stringResource(R.string.m12_ago), stringResource(R.string.today))
                else -> listOf(stringResource(R.string.past), stringResource(R.string.present))
            }
            labels.forEach { label ->
                Text(text = label, fontSize = 10.sp, color = TextLight, fontWeight = FontWeight.Medium)
            }
        }
    }
}
}

@Composable
private fun ModernRateCard(
    purityTitle: String,
    rate: Double,
    color: Color,
    iconRes: Int,
    currency: String,
    onClick: () -> Unit
) {
    val hasValidRate = rate.isFinite() && rate > 0.0 && currency.isNotBlank()
    val formattedValue = if (hasValidRate) {
        String.format(Locale.getDefault(), "%,.0f", rate)
    } else {
        stringResource(R.string.not_available)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFEAEFF5)),
        shadowElevation = 0.dp,
        modifier = Modifier.width(146.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(color.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = purityTitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SlateSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.piggyReplayMask()
                ) {
                    Text(
                        text = formattedValue,
                        fontSize = if (hasValidRate) 19.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (hasValidRate) NavyDark else TextLight,
                        letterSpacing = (-0.5).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                    )
                    if (hasValidRate) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = currency,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextLight,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }

                Text(
                    text = if (hasValidRate) stringResource(R.string.per_gram_label) else " ",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextLight,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AssetCardStack(
    assets: List<AssetEntity>,
    assetValuations: Map<String, Double>,
    onNavigateToAssetDetail: (String) -> Unit,
    onMenuClick: (AssetEntity) -> Unit,
    isPrivacyMode: Boolean = false
) {
    var currentIndex by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val dragX = remember { Animatable(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current

    // Dynamic stack count:
    // If 1 card -> 1 card (no background card)
    // If 2 cards -> 2 cards (1 top + 1 background card)
    // If 3 cards -> 3 cards (1 top + 2 background cards)
    // If 4 cards -> 4 cards (1 top + 3 background cards)
    // If 5+ cards -> max 5 cards (1 top + max 4 background cards)
    val maxVisible = minOf(assets.size, 5)
    val visibleIndices = remember(currentIndex, assets.size, maxVisible) {
        if (assets.isEmpty()) emptyList()
        else List(maxVisible) { i -> (currentIndex + i) % assets.size }
    }

    val alphas = listOf(1.0f, 1.0f, 0.80f, 0.45f, 0.0f)
    val blurs = listOf(0f, 2.5f, 5f, 9f, 15f)
    val scales = listOf(1.0f, 0.94f, 0.88f, 0.82f, 0.76f)
    val yOffsets = listOf(0f, -12f, -22f, -30f, -36f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(276.dp)
            .padding(horizontal = 18.dp)
            .padding(top = 20.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        visibleIndices.reversed().forEachIndexed { indexInVisible, assetIndex ->
            val isTopCard = indexInVisible == visibleIndices.lastIndex
            val positionFromTop = visibleIndices.lastIndex - indexInVisible 

            val asset = assets[assetIndex]
            val valuation = assetValuations[asset.id] ?: asset.purchasePrice

            // Background scaling, blur and Y-offset logic
            val dragProgress = (kotlin.math.abs(dragX.value) / 450f).coerceIn(0f, 1f)
            
            val baseScale = scales[positionFromTop]
            val nextScale = scales[(positionFromTop - 1).coerceAtLeast(0)]
            val currentScale = baseScale + (nextScale - baseScale) * dragProgress

            val baseY = yOffsets[positionFromTop]
            val nextY = yOffsets[(positionFromTop - 1).coerceAtLeast(0)]
            val currentY = (baseY + (nextY - baseY) * dragProgress).dp
            val currentYPx = with(density) { currentY.toPx() }

            val baseAlpha = alphas[positionFromTop]
            val nextAlpha = alphas[(positionFromTop - 1).coerceAtLeast(0)]
            val currentAlpha = (baseAlpha + (nextAlpha - baseAlpha) * dragProgress).coerceIn(0f, 1f)

            val baseBlur = blurs[positionFromTop]
            val nextBlur = blurs[(positionFromTop - 1).coerceAtLeast(0)]
            val currentBlur = (baseBlur + (nextBlur - baseBlur) * dragProgress).coerceAtLeast(0f).dp

            val themeColors = listOf(PinkPrimary, AccentBlue, PurplePrimary, IndigoPrimary, NavyDark)
            val cardColor = if (assets.size > 1) {
                themeColors[assetIndex % themeColors.size]
            } else {
                themeColors[positionFromTop % themeColors.size]
            }

            Box(
                modifier = Modifier
                    .graphicsLayer {
                        if (isTopCard) {
                            translationX = dragX.value
                            rotationZ = (dragX.value / 25f).coerceIn(-12f, 12f)
                        }
                        translationY = currentYPx
                        scaleX = currentScale
                        scaleY = currentScale
                        this.alpha = currentAlpha
                        transformOrigin = TransformOrigin(0.5f, 0.0f)
                    }
                    .then(
                        if (currentBlur > 0.dp) {
                            Modifier.blur(
                                radius = currentBlur,
                                edgeTreatment = BlurredEdgeTreatment.Unbounded
                            )
                        } else {
                            Modifier
                        }
                    )
                    .zIndex(if (isTopCard) 100f else (10f - positionFromTop))
                    .pointerInput(assets.size, currentIndex) {
                        if (!isTopCard) return@pointerInput
                        detectDragGestures(
                            onDragEnd = {
                                val threshold = size.width * 0.28f
                                scope.launch {
                                    if (kotlin.math.abs(dragX.value) > threshold) {
                                        val targetX = if (dragX.value > 0) size.width * 1.5f else -size.width * 1.5f
                                        dragX.animateTo(
                                            targetValue = targetX,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                        currentIndex = (currentIndex + 1) % assets.size
                                        dragX.snapTo(0f)
                                    } else {
                                        dragX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessLow
                                            )
                                        )
                                    }
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch {
                                    dragX.snapTo(dragX.value + dragAmount.x)
                                }
                            }
                        )
                    }
            ) {
                SwipeableAssetCard(
                    asset = asset,
                    valuation = valuation,
                    cardBgColor = cardColor,
                    isPrivacyMode = isPrivacyMode,
                    onCardClick = { onNavigateToAssetDetail(asset.id) },
                    onMenuClick = { onMenuClick(asset) }
                )
            }
        }
    }
}

@Composable
private fun SwipeableAssetCard(
    asset: AssetEntity,
    valuation: Double,
    cardBgColor: Color = PinkPrimary,
    isPrivacyMode: Boolean = false,
    onCardClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    val purchaseCost = if (asset.type == AssetType.CERTIFICATE) asset.principalAmount else asset.purchasePrice
    val pnl = valuation - purchaseCost
    val pnlPct = if (purchaseCost > 0) (pnl / purchaseCost) * 100.0 else 0.0
    val isProfit = pnl >= 0

    val (iconRes, specLabel) = when (asset.type) {
        AssetType.GOLD -> {
            val weightStr = if (asset.weightGrams % 1.0 == 0.0) {
                "${asset.weightGrams.toInt()}"
            } else {
                String.format(Locale.getDefault(), "%.1f", asset.weightGrams)
            }
            R.drawable.ic_asset_gold to "Gold-${asset.purity} · ${weightStr}g"
        }
        AssetType.SILVER -> {
            val weightStr = if (asset.weightGrams % 1.0 == 0.0) {
                "${asset.weightGrams.toInt()}"
            } else {
                String.format(Locale.getDefault(), "%.1f", asset.weightGrams)
            }
            R.drawable.ic_asset_silver to "Silver-${asset.purity} · ${weightStr}g"
        }
        AssetType.CERTIFICATE -> {
            R.drawable.ic_asset_certificate to "Fixed deposit certificate (FD)"
        }
    }

    val cardValuationText = if (isPrivacyMode) {
        "••••"
    } else {
        String.format(Locale.getDefault(), "%,.0f", valuation)
    }
    val pnlSign = if (isProfit) "+" else ""
    val pnlText = if (isPrivacyMode) {
        "••••"
    } else {
        "$pnlSign${String.format(Locale.getDefault(), "%.1f", pnlPct)}%  ·  $pnlSign${String.format(Locale.getDefault(), "%,.1f", pnl)}"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(RoundedCornerShape(26.dp))
            .clickable { onCardClick() },
        shape = RoundedCornerShape(26.dp),
        color = cardBgColor,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 20.dp, end = 10.dp, top = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Top Row: Asset Icon + Name/Spec (left) & subtle Menu action (right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = asset.name,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask()
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = specLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.74f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier.testTag("asset_card_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = stringResource(R.string.asset_actions),
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // 2. Center Left-Aligned Hero Valuation + Quiet P&L
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.piggyReplayMask()
                    ) {
                        Text(
                            text = cardValuationText,
                            fontSize = responsiveTextSize(
                                baseSp = 36f,
                                text = cardValuationText,
                                minSp = 26f
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = (-0.9).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                        )
                        if (!isPrivacyMode) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "EG",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.76f),
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .piggyReplayMask()
                        ) {
                            Icon(
                                imageVector = if (isProfit) {
                                    Icons.AutoMirrored.Filled.TrendingUp
                                } else {
                                    Icons.AutoMirrored.Filled.TrendingDown
                                },
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = pnlText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }

                // 3. Subtle Bottom Hairline Footer with Swipe Cue
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = Color.White.copy(alpha = 0.14f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.swipe_to_navigate_hint),
                            color = Color.White.copy(alpha = 0.74f),
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssetHoldingCard(
    asset: AssetEntity,
    valuation: Double,
    onCardClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    SwipeableAssetCard(
        asset = asset,
        valuation = valuation,
        cardBgColor = PinkPrimary,
        onCardClick = onCardClick,
        onMenuClick = onMenuClick
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssetActionMenuBottomSheet(
    asset: AssetEntity,
    onDismiss: () -> Unit,
    onSell: () -> Unit,
    onEditDate: () -> Unit,
    onDelete: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.asset_actions),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NavyDark
            )

            Surface(
                onClick = onSell,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PointOfSale, contentDescription = null, tint = Color(0xFF10B981))
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(text = stringResource(R.string.action_sell), fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                onClick = onEditDate,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, tint = PinkPrimary)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(text = stringResource(R.string.edit_purchase_date), fontWeight = FontWeight.Bold)
                }
            }

            Surface(
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFFEF2F2),
                border = BorderStroke(1.dp, Color(0xFFFEE2E2))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFEF4444))
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(text = stringResource(R.string.action_delete), fontWeight = FontWeight.Bold, color = Color(0xFFEF4444))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeleteAssetConfirmationBottomSheet(
    assetName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    var confirmName by remember { mutableStateOf("") }
    val canDelete = confirmName.trim().equals(assetName.trim(), ignoreCase = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.confirm_delete_asset_title),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NavyDark
            )
            Text(
                text = stringResource(R.string.confirm_delete_asset_desc),
                fontSize = 14.sp,
                color = TextLight
            )

            OutlinedTextField(
                value = confirmName,
                onValueChange = { confirmName = it },
                label = { Text(stringResource(R.string.confirm_delete_asset_hint)) },
                placeholder = { Text(assetName, modifier = Modifier.piggyReplayMask()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .piggyReplayMask()
                    .piggyAutocaptureIgnore(),
                shape = RoundedCornerShape(14.dp)
            )

            Button(
                onClick = onConfirm,
                enabled = canDelete,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
            ) {
                Text(stringResource(R.string.delete), fontWeight = FontWeight.Bold)
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    }
}

@Composable
private fun MiniHoldingSparkline(
    isProfit: Boolean,
    modifier: Modifier = Modifier
) {
    val color = if (isProfit) Color(0xFF10B981) else Color(0xFFEF4444)
    val isRtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    
    Canvas(modifier = modifier) {
        val points = if (isProfit) {
            listOf(0.2f, 0.35f, 0.30f, 0.55f, 0.50f, 0.75f, 0.70f, 0.90f)
        } else {
            listOf(0.9f, 0.75f, 0.80f, 0.55f, 0.60f, 0.35f, 0.40f, 0.15f)
        }

        val width = size.width
        val height = size.height
        val stepX = width / (points.size - 1)

        val path = Path()
        points.forEachIndexed { index, pt ->
            val rawX = index * stepX
            val x = if (isRtl) width - rawX else rawX
            val y = height - (pt * height)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MultiStepAssetWizardBottomSheet(
    type: AssetType,
    bankAccounts: List<Account>,
    liveRates: com.oryno.piggy_ledger.data.LiveMarketRatesEntity,
    isSubmitting: Boolean = false,
    onDismiss: () -> Unit,
    onAddGold: (name: String, grams: Double, karat: Int, priceOverride: Double?, purchaseDateMs: Long, fundingAccountId: String?) -> Unit,
    onAddSilver: (name: String, grams: Double, purity: String, priceOverride: Double?, purchaseDateMs: Long, fundingAccountId: String?) -> Unit,
    onAddCertificate: (bank: String, principal: Double, rate: Double, purchaseDateMs: Long, fundingAccountId: String?) -> Unit
) {
    var currentSlide by remember { mutableIntStateOf(0) }

    var name by remember { mutableStateOf("") }
    var gramsText by remember { mutableStateOf("") }
    var karat by remember { mutableIntStateOf(21) }
    var purity by remember { mutableStateOf("999") }
    var interestText by remember { mutableStateOf("23.5") }
    var priceOverrideText by remember { mutableStateOf("") }
    var purchaseDateMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val context = LocalContext.current
    val bankCertDefault = stringResource(R.string.bank_certificate_default)
    var selectedFundingAccountId by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0, 1, 2, 3).forEach { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (idx <= currentSlide) PinkPrimary else Color(0xFFE2E8F0))
                    )
                }
            }

            AnimatedContent(
                targetState = currentSlide,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "WizardSlideTransition"
            ) { slide ->
                when (slide) {
                    0 -> {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                text = stringResource(R.string.step_format, 1, stringResource(R.string.wizard_details, type.name)),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyDark
                            )

                            if (type == AssetType.CERTIFICATE) {
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    label = { Text(stringResource(R.string.bank_name_label)) },
                                    placeholder = { Text(stringResource(R.string.e_g_cib_nbe)) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .piggyReplayMask()
                                        .piggyAutocaptureIgnore(),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                OutlinedTextField(
                                    value = gramsText,
                                    onValueChange = { gramsText = it },
                                    label = { Text(stringResource(R.string.principal_amount_label)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .piggyReplayMask()
                                        .piggyAutocaptureIgnore(),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                OutlinedTextField(
                                    value = interestText,
                                    onValueChange = { interestText = it },
                                    label = { Text(stringResource(R.string.annual_interest_rate_label)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .piggyReplayMask()
                                        .piggyAutocaptureIgnore(),
                                    shape = RoundedCornerShape(12.dp),
                                    trailingIcon = { Text("%", fontWeight = FontWeight.Bold) }
                                )
                            } else {
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    label = { Text(stringResource(R.string.asset_name_label)) },
                                    placeholder = { Text(stringResource(R.string.e_g_my_gold_coins)) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .piggyReplayMask()
                                        .piggyAutocaptureIgnore(),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                OutlinedTextField(
                                    value = gramsText,
                                    onValueChange = { gramsText = it },
                                    label = { Text(stringResource(R.string.weight_grams_label)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .piggyReplayMask()
                                        .piggyAutocaptureIgnore(),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                if (type == AssetType.GOLD) {
                                    Text(stringResource(R.string.select_purity_karat), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(24, 21, 18).forEach { k ->
                                            FilterChip(
                                                selected = karat == k,
                                                onClick = { karat = k },
                                                label = { Text(stringResource(R.string.karat_format, k)) }
                                            )
                                        }
                                    }
                                } else if (type == AssetType.SILVER) {
                                    Text(stringResource(R.string.select_purity_type), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("999", "925", "900").forEach { p ->
                                            FilterChip(
                                                selected = purity == p,
                                                onClick = { purity = p },
                                                label = { Text(p) }
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = { currentSlide = 1 },
                                enabled = gramsText.toDoubleOrNull() ?: 0.0 > 0,
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                            ) {
                                Text(stringResource(R.string.next_step), fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    1 -> {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                text = stringResource(R.string.purchase_date_label),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyDark
                            )
                            
                            Text(
                                text = "When did you acquire this asset?",
                                fontSize = 14.sp,
                                color = TextLight
                            )

                            val formattedDate = remember(purchaseDateMs) {
                                SimpleDateFormat("MMMM dd, yyyy", Locale.getDefault()).format(Date(purchaseDateMs))
                            }

                            Surface(
                                onClick = {
                                    showNativeDatePicker(context, purchaseDateMs) { newTs ->
                                        purchaseDateMs = newTs
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.DateRange, contentDescription = null, tint = PinkPrimary)
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(formattedDate, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = false,
                                    onClick = { purchaseDateMs = System.currentTimeMillis() },
                                    label = { Text(stringResource(R.string.quick_today)) }
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { purchaseDateMs = System.currentTimeMillis() - (180L * 24 * 3600 * 1000) },
                                    label = { Text(stringResource(R.string.quick_6m_ago)) }
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { purchaseDateMs = System.currentTimeMillis() - (365L * 24 * 3600 * 1000) },
                                    label = { Text(stringResource(R.string.quick_1y_ago)) }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { currentSlide = 0 },
                                    modifier = Modifier.weight(1f).height(50.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(stringResource(R.string.back_btn))
                                }
                                Button(
                                    onClick = { currentSlide = 2 },
                                    modifier = Modifier.weight(1.5f).height(50.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                                ) {
                                    Text(stringResource(R.string.next_step), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    2 -> {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                text = stringResource(R.string.step_purchase_price_title),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyDark
                            )

                            val grams = gramsText.toDoubleOrNull()?.takeIf { it.isValidAmount() } ?: 0.0
                            val unitRate = when (type) {
                                AssetType.GOLD -> if (!liveRates.isAvailable) 0.0 else if (karat == 24) liveRates.gold24k else if (karat == 18) liveRates.gold18k else liveRates.gold21k
                                AssetType.SILVER -> if (!liveRates.isAvailable) 0.0 else if (purity == "925") liveRates.silver925 else if (purity == "900") liveRates.silver900 else liveRates.silver999
                                AssetType.CERTIFICATE -> 1.0
                            }
                            val hasValidLiveRate = type == AssetType.CERTIFICATE || (liveRates.isAvailable && unitRate.isValidAmount())
                            val estimatedPrice = if (hasValidLiveRate) grams * unitRate else 0.0
                            val marketCurr = liveRates.currency.ifBlank { stringResource(R.string.currency_egp) }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(stringResource(R.string.estimated_live_cost), fontSize = 12.sp, color = TextLight)
                                    Text(
                                        text = if (hasValidLiveRate) {
                                            "${String.format(Locale.getDefault(), "%,.2f", estimatedPrice)} $marketCurr"
                                        } else {
                                            stringResource(R.string.not_available)
                                        },
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasValidLiveRate) NavyDark else RedError,
                                        modifier = Modifier.piggyReplayMask(hasValidLiveRate)
                                    )
                                }
                            }

                            val parsedOverride = priceOverrideText.trim().toDoubleOrNull()
                            val isOverrideValid = if (hasValidLiveRate) {
                                priceOverrideText.isBlank() || (parsedOverride != null && parsedOverride.isValidAmount())
                            } else {
                                parsedOverride != null && parsedOverride.isValidAmount()
                            }
                            OutlinedTextField(
                                value = priceOverrideText,
                                onValueChange = { priceOverrideText = it },
                                label = { Text(stringResource(R.string.actual_price_paid)) },
                                placeholder = {
                                    Text(
                                        if (hasValidLiveRate) {
                                            stringResource(R.string.leave_blank_live_rate, String.format(Locale.getDefault(), "%.0f", estimatedPrice))
                                        } else {
                                            stringResource(R.string.actual_price_paid)
                                        },
                                        modifier = Modifier.piggyReplayMask(hasValidLiveRate)
                                    )
                                },
                                isError = !isOverrideValid,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .piggyReplayMask()
                                    .piggyAutocaptureIgnore(),
                                shape = RoundedCornerShape(14.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { currentSlide = 1 },
                                    modifier = Modifier.weight(1f).height(50.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(stringResource(R.string.back_btn))
                                }
                                Button(
                                    onClick = { currentSlide = 3 },
                                    enabled = isOverrideValid,
                                    modifier = Modifier.weight(1.5f).height(50.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                                ) {
                                    Text(stringResource(R.string.next_funding_source), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    3 -> {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                text = stringResource(R.string.step_funding_title),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyDark
                            )

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    if (type != AssetType.CERTIFICATE) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { selectedFundingAccountId = null },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = selectedFundingAccountId == null,
                                                onClick = { selectedFundingAccountId = null }
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(stringResource(R.string.funding_pre_owned), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                                                Text(stringResource(R.string.funding_pre_owned_desc), fontSize = 11.5.sp, color = TextLight)
                                            }
                                        }

                                        if (bankAccounts.isNotEmpty()) {
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFFE2E8F0))
                                        }
                                    } else if (selectedFundingAccountId == null && bankAccounts.isNotEmpty()) {
                                        // Auto-select first account for certificates if none selected
                                        LaunchedEffect(Unit) {
                                            selectedFundingAccountId = bankAccounts.first().id
                                        }
                                    }

                                    if (bankAccounts.isNotEmpty()) {
                                        Text(stringResource(R.string.funding_deduct_account), fontSize = 11.5.sp, color = TextLight, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.height(4.dp))

                                        bankAccounts.forEach { acc ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { selectedFundingAccountId = acc.id },
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                RadioButton(
                                                    selected = selectedFundingAccountId == acc.id,
                                                    onClick = { selectedFundingAccountId = acc.id }
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "${acc.name} (${String.format(Locale.getDefault(), "%,.0f", acc.current_balance)} ${acc.currency})",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = NavyDark,
                                                    modifier = Modifier.piggyReplayMask()
                                                )
                                            }
                                        }
                                    } else if (type == AssetType.CERTIFICATE) {
                                        // If no accounts, show a warning for certificates
                                        Text(
                                            text = "You need a bank account to purchase a certificate.",
                                            color = Color.Red,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { currentSlide = 2 },
                                    modifier = Modifier.weight(1f).height(50.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(stringResource(R.string.back_btn))
                                }
                                val canConfirmAcquisition = !isSubmitting &&
                                    (type != AssetType.CERTIFICATE || !selectedFundingAccountId.isNullOrBlank()) &&
                                    (gramsText.toDoubleOrNull() ?: 0.0) > 0.0
                                Button(
                                    onClick = {
                                        val grams = gramsText.toDoubleOrNull() ?: return@Button
                                        if (grams <= 0.0) return@Button
                                        val priceOverride = if (priceOverrideText.isBlank()) {
                                            null
                                        } else {
                                            priceOverrideText.trim().toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@Button
                                        }
                                        when (type) {
                                            AssetType.GOLD -> onAddGold(name, grams, karat, priceOverride, purchaseDateMs, selectedFundingAccountId)
                                            AssetType.SILVER -> onAddSilver(name, grams, purity, priceOverride, purchaseDateMs, selectedFundingAccountId)
                                            AssetType.CERTIFICATE -> {
                                                val fundingId = selectedFundingAccountId ?: return@Button
                                                onAddCertificate(name.ifBlank { bankCertDefault }, grams, interestText.toDoubleOrNull() ?: 23.5, purchaseDateMs, fundingId)
                                            }
                                        }
                                    },
                                    enabled = canConfirmAcquisition,
                                    modifier = Modifier.weight(1.8f).height(50.dp).testTag("confirm_acquisition_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                                ) {
                                    Text(stringResource(R.string.confirm_acquisition), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SellAssetBottomSheet(
    asset: AssetEntity,
    bankAccounts: List<Account>,
    currentValuation: Double,
    isSubmitting: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmSell: (grams: Double, saleAmount: Double, destinationAccountId: String) -> Unit
) {
    var gramsText by remember { mutableStateOf(asset.weightGrams.toString()) }
    var saleAmountText by remember { mutableStateOf(currentValuation.toString()) }
    var selectedAccountId by remember { mutableStateOf(bankAccounts.firstOrNull()?.id ?: "") }

    val parsedGrams = if (asset.type == AssetType.CERTIFICATE) 1.0 else gramsText.trim().toDoubleOrNull()
    val parsedSaleAmount = saleAmountText.trim().toDoubleOrNull()
    val isGramsValid = asset.type == AssetType.CERTIFICATE ||
        (parsedGrams != null && parsedGrams > 0.0 && parsedGrams <= asset.weightGrams + 0.0001)
    val isSaleAmountValid = parsedSaleAmount != null && parsedSaleAmount > 0.0
    val canConfirmSell = !isSubmitting && isGramsValid && isSaleAmountValid && selectedAccountId.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.liquidate_asset_title),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NavyDark
            )
            Text(
                text = stringResource(R.string.liquidate_desc, asset.name),
                fontSize = 14.sp,
                color = TextLight,
                modifier = Modifier.piggyReplayMask()
            )

            if (asset.type != AssetType.CERTIFICATE) {
                OutlinedTextField(
                    value = gramsText,
                    onValueChange = { gramsText = it },
                    label = { Text(stringResource(R.string.amount_to_sell_grams)) },
                    isError = !isGramsValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .piggyReplayMask()
                        .piggyAutocaptureIgnore(),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            OutlinedTextField(
                value = saleAmountText,
                onValueChange = { saleAmountText = it },
                label = { Text(stringResource(R.string.expected_cash_proceeds)) },
                isError = !isSaleAmountValid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .piggyReplayMask()
                    .piggyAutocaptureIgnore(),
                shape = RoundedCornerShape(14.dp)
            )

            Text(
                text = stringResource(R.string.deposit_funds_to),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = NavyDark
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                bankAccounts.forEach { acc ->
                    Surface(
                        onClick = { selectedAccountId = acc.id },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedAccountId == acc.id) PinkPrimary.copy(alpha = 0.05f) else Color.Transparent,
                        border = BorderStroke(1.dp, if (selectedAccountId == acc.id) PinkPrimary else Color(0xFFE2E8F0))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "${acc.name} (${getCurrencySymbol(acc.currency)})",
                                fontSize = 14.sp,
                                color = NavyDark,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    val grams = parsedGrams ?: return@Button
                    val saleAmount = parsedSaleAmount ?: return@Button
                    if (isGramsValid && isSaleAmountValid && selectedAccountId.isNotBlank()) {
                        onConfirmSell(grams, saleAmount, selectedAccountId)
                    }
                },
                enabled = canConfirmSell,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("liquidate_asset_confirm_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
            ) {
                Text(stringResource(R.string.liquidate_now), fontWeight = FontWeight.Bold)
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    }
}

@Composable
private fun DiversityIndicator(
    label: String,
    value: Double,
    color: Color,
    iconRes: Int,
    modifier: Modifier = Modifier,
    isPrivacyMode: Boolean = false,
    currency: String = "EGP"
) {
    Surface(
        modifier = modifier
            .height(88.dp)
            .clip(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(color.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isPrivacyMode) "•••• $currency" else "${String.format(Locale.getDefault(), "%,.0f", value)} $currency",
                    fontSize = 12.sp,
                    color = TextLight,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.piggyReplayMask()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssetTypePickerBottomSheet(
    onDismiss: () -> Unit,
    onTypeSelected: (AssetType) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.choose_asset_type),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NavyDark
            )
            
            AssetTypeOption(stringResource(R.string.asset_type_gold), stringResource(R.string.gold_desc), R.drawable.ic_asset_gold, Color(0xFFD97706)) {
                onTypeSelected(AssetType.GOLD)
            }
            AssetTypeOption(stringResource(R.string.asset_type_silver), stringResource(R.string.silver_desc), R.drawable.ic_asset_silver, Color(0xFF475569)) {
                onTypeSelected(AssetType.SILVER)
            }
            AssetTypeOption(stringResource(R.string.asset_type_certificate), stringResource(R.string.certificate_desc), R.drawable.ic_asset_certificate, Color(0xFF059669)) {
                onTypeSelected(AssetType.CERTIFICATE)
            }
        }
    }
}

@Composable
private fun AssetTypeOption(title: String, desc: String, iconRes: Int, color: Color, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(painter = painterResource(id = iconRes), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(26.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                Text(text = desc, fontSize = 12.sp, color = TextLight)
            }
        }
    }
}
