package com.oryno.piggy_ledger.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.PiggyLedgerRepository
import com.oryno.piggy_ledger.data.SubscriptionEntity
import androidx.compose.ui.unit.TextUnit
import com.oryno.piggy_ledger.ui.subscription.CalendarCellSpec
import com.oryno.piggy_ledger.ui.subscription.CatalogItem
import com.oryno.piggy_ledger.ui.subscription.SubResponsiveSpec
import com.oryno.piggy_ledger.ui.subscription.SubscriptionTab
import com.oryno.piggy_ledger.ui.subscription.SubscriptionViewModel
import com.oryno.piggy_ledger.ui.theme.AmberBgLight
import com.oryno.piggy_ledger.ui.theme.AmberDark
import com.oryno.piggy_ledger.ui.theme.AmberTintSoft
import com.oryno.piggy_ledger.ui.theme.BlueBgLight
import com.oryno.piggy_ledger.ui.theme.BlueStrong
import com.oryno.piggy_ledger.ui.theme.GoldPrimary
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.PurpleBgLight
import com.oryno.piggy_ledger.ui.theme.PurpleDeep
import com.oryno.piggy_ledger.ui.theme.RedAlertText
import com.oryno.piggy_ledger.ui.theme.RedBgLight
import com.oryno.piggy_ledger.ui.theme.RedBorderLight
import com.oryno.piggy_ledger.ui.theme.RedDanger
import com.oryno.piggy_ledger.ui.theme.SlateBorder
import com.oryno.piggy_ledger.ui.theme.SlateMutedBg
import com.oryno.piggy_ledger.ui.theme.SlateOutline
import com.oryno.piggy_ledger.ui.theme.SlatePageBg
import com.oryno.piggy_ledger.ui.theme.SlateSecondary
import com.oryno.piggy_ledger.ui.theme.SlateSubtle
import com.oryno.piggy_ledger.ui.theme.TextLight
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

internal fun formatSubAmount(amount: Double, locale: Locale = Locale.getDefault()): String {
    val normalized = if (kotlin.math.abs(amount) < 0.005) 0.0 else amount
    return if (kotlin.math.abs(normalized - kotlin.math.round(normalized)) < 0.005) {
        String.format(locale, "%,.0f", normalized)
    } else {
        String.format(locale, "%,.2f", normalized)
    }
}

enum class MainSubNavTab {
    UPCOMING,
    CALENDAR
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    onBack: () -> Unit,
    isPrivacyMode: Boolean = false,
    onTogglePrivacy: () -> Unit = {}
) {
    val context = LocalContext.current
    val dao = remember { PiggyLedgerDatabase.getInstance(context).piggyLedgerDao() }
    val repository = remember { PiggyLedgerRepository(dao, context) }

    val viewModel: SubscriptionViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            return SubscriptionViewModel(repository, dao, context.applicationContext) as T
        }
    })

    val uiState by viewModel.uiState.collectAsState()

    var activeMainTab by remember { mutableStateOf(MainSubNavTab.UPCOMING) }
    var isAddScreenOpen by remember { mutableStateOf(false) }
    var selectedCatalogItem by remember { mutableStateOf<CatalogItem?>(null) }
    var addFlowInitialStep by remember { mutableIntStateOf(1) }
    var editingSub by remember { mutableStateOf<SubscriptionEntity?>(null) }
    var subToPayNow by remember { mutableStateOf<SubscriptionEntity?>(null) }
    var subForOptions by remember { mutableStateOf<SubscriptionEntity?>(null) }
    var selectedDetailSubId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }

    // Toast feedback
    LaunchedEffect(uiState.paymentSuccessMessage) {
        uiState.paymentSuccessMessage?.let { msg ->
            Toast.makeText(context, context.getString(R.string.sub_paid_success, msg), Toast.LENGTH_LONG).show()
            viewModel.clearMessages()
        }
    }
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { err ->
            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }

    // 1. DEDICATED SUBSCRIPTION DETAIL PAGE
    val activeDetailSub = remember(uiState.allSubscriptions, selectedDetailSubId) {
        if (selectedDetailSubId == null) null
        else uiState.allSubscriptions.find { it.id == selectedDetailSubId }
    }

    if (activeDetailSub != null) {
        SubscriptionDetailScreen(
            subscription = activeDetailSub,
            accounts = uiState.accounts,
            onBack = { selectedDetailSubId = null },
            onPause = { viewModel.pauseSubscription(activeDetailSub, context) },
            onResume = { viewModel.resumeSubscription(activeDetailSub, context) },
            onArchive = { viewModel.archiveSubscription(activeDetailSub, context) },
            onReactivate = { viewModel.reactivateSubscription(activeDetailSub, context) },
            onEdit = {
                editingSub = activeDetailSub
                selectedCatalogItem = null
                isAddScreenOpen = true
            },
            onDelete = {
                viewModel.deleteSubscription(activeDetailSub.id, context)
                selectedDetailSubId = null
            },
            onToggleAutoRenew = { viewModel.toggleAutoRenew(activeDetailSub) },
            onUpdateReminder = { enabled, leadDays, dailyRepeat ->
                viewModel.updateReminderSettings(activeDetailSub, enabled, leadDays, dailyRepeat, context)
            },
            onUpdateAccount = { newAccountId ->
                viewModel.updateLinkedAccount(activeDetailSub, newAccountId)
            },
            onPayNow = { subToPayNow = activeDetailSub },
            isPrivacyMode = isPrivacyMode,
            onTogglePrivacy = onTogglePrivacy
        )
        return
    }

    // 2. DEDICATED FULL-SCREEN SLIDE FLOW FOR ADDING / EDITING
    if (isAddScreenOpen) {
        AddSubscriptionSlideScreen(
            catalogItem = selectedCatalogItem,
            existingSub = editingSub,
            accounts = uiState.accounts,
            catalogServices = viewModel.catalogServices,
            initialStep = addFlowInitialStep,
            onBackToDashboard = {
                isAddScreenOpen = false
                selectedCatalogItem = null
                editingSub = null
                addFlowInitialStep = 1
            },
            onSaveSubscription = { name, domain, amount, currency, cycle, accountId, category, hasTrial, trialDays, startDateMs, endDateMs, reminderEnabled, renewalLeadDaysList, trialReminderEnabled, trialLeadDaysList ->
                if (editingSub != null) {
                    viewModel.updateSubscription(
                        id = editingSub!!.id,
                        name = name,
                        domain = domain,
                        amount = amount,
                        currency = currency,
                        billingCycle = cycle,
                        accountId = accountId,
                        category = category,
                        hasFreeTrial = hasTrial,
                        trialDays = trialDays,
                        reminderEnabled = reminderEnabled,
                        reminderLeadDaysList = renewalLeadDaysList,
                        trialReminderEnabled = trialReminderEnabled,
                        trialLeadDaysList = trialLeadDaysList,
                        startDateMs = startDateMs,
                        endDateMs = endDateMs,
                        context = context
                    )
                } else {
                    viewModel.addSubscription(
                        name = name,
                        domain = domain,
                        amount = amount,
                        currency = currency,
                        billingCycle = cycle,
                        accountId = accountId,
                        category = category,
                        hasFreeTrial = hasTrial,
                        trialDays = trialDays,
                        reminderEnabled = reminderEnabled,
                        reminderLeadDaysList = renewalLeadDaysList,
                        trialReminderEnabled = trialReminderEnabled,
                        trialLeadDaysList = trialLeadDaysList,
                        startDateMs = startDateMs,
                        endDateMs = endDateMs,
                        context = context
                    )
                }
                isAddScreenOpen = false
                selectedCatalogItem = null
                editingSub = null
            }
        )
        return
    }

    // MAIN SUBSCRIPTION DASHBOARD
    BackHandler { onBack() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val spec = remember(maxWidth) { SubResponsiveSpec(maxWidth) }

        Scaffold(
            containerColor = SlatePageBg,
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
                                    .testTag("sub_back_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.back_btn),
                                        tint = NavyDark,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        Box(modifier = Modifier.padding(end = 12.dp)) {
                            Surface(
                                onClick = onTogglePrivacy,
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.90f),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("sub_privacy_toggle_button")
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
            },
            bottomBar = {
                // Sleek Floating Capsule Navigation Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = spec.dp(12f, min = 8f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = spec.dp(10f, min = 7f),
                                vertical = spec.dp(6f, min = 5f)
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spec.dp(10f, min = 6f))
                        ) {
                            val navBtnSize = spec.dp(46f, min = 42f, max = 48.dp.value)
                            // 1. Subscriptions Tab (Normal list view)
                            val isUpcomingActive = activeMainTab == MainSubNavTab.UPCOMING && !isSearchActive
                            FloatingCapsuleCircleButton(
                                icon = Icons.Default.ReceiptLong,
                                contentDescription = stringResource(R.string.sub_nav_subscriptions),
                                isSelected = isUpcomingActive,
                                buttonSize = navBtnSize,
                                onClick = {
                                    activeMainTab = MainSubNavTab.UPCOMING
                                    isSearchActive = false
                                }
                            )

                            // 2. Calendar Tab
                            val isCalendarActive = activeMainTab == MainSubNavTab.CALENDAR
                            FloatingCapsuleCircleButton(
                                icon = Icons.Default.CalendarMonth,
                                contentDescription = stringResource(R.string.sub_nav_calendar),
                                isSelected = isCalendarActive,
                                buttonSize = navBtnSize,
                                onClick = {
                                    activeMainTab = MainSubNavTab.CALENDAR
                                    isSearchActive = false
                                }
                            )

                            // 3. Search Button
                            FloatingCapsuleCircleButton(
                                icon = Icons.Default.Search,
                                contentDescription = stringResource(R.string.search_subscriptions_hint),
                                isSelected = isSearchActive,
                                buttonSize = navBtnSize,
                                onClick = {
                                    isSearchActive = !isSearchActive
                                    if (isSearchActive) {
                                        activeMainTab = MainSubNavTab.UPCOMING
                                    }
                                }
                            )

                            // 4. Add New Button (+)
                            FloatingCapsuleCircleButton(
                                icon = Icons.Default.Add,
                                contentDescription = stringResource(R.string.add_subscription),
                                isSelected = false,
                                buttonSize = navBtnSize,
                                onClick = {
                                    selectedCatalogItem = null
                                    editingSub = null
                                    isAddScreenOpen = true
                                }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.TopCenter
            ) {
                if (isSearchActive) {
                    // VIEW 0: DEDICATED FULL SCREEN SEARCH VIEW
                    SubscriptionsSearchView(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        onCloseSearch = {
                            isSearchActive = false
                            searchQuery = ""
                        },
                        uiState = uiState,
                        catalogServices = viewModel.catalogServices,
                        spec = spec,
                        isPrivacyMode = isPrivacyMode,
                        onSubscriptionClick = { sub -> selectedDetailSubId = sub.id },
                        onOptionsClick = { sub -> subForOptions = sub },
                        onAddSearchedSubscription = { matchedCatalog, rawQuery ->
                            val cleanName = matchedCatalog?.name ?: rawQuery.trim()
                            val cleanDomain = matchedCatalog?.domain?.takeIf { it.isNotBlank() }
                                ?: cleanName.lowercase(Locale.getDefault()).replace(" ", "")
                            editingSub = null
                            selectedCatalogItem = matchedCatalog ?: CatalogItem(
                                name = cleanName,
                                domain = cleanDomain,
                                defaultAmountEgp = 100.0,
                                defaultAmountUsd = 10.0,
                                defaultCategory = "subscriptions"
                            )
                            addFlowInitialStep = if (matchedCatalog != null) 3 else 2
                            isSearchActive = false
                            isAddScreenOpen = true
                        }
                    )
                } else if (activeMainTab == MainSubNavTab.UPCOMING) {
                    // VIEW 1: UPCOMING SUBSCRIPTIONS DASHBOARD
                    SubscriptionsUpcomingView(
                        uiState = uiState,
                        spec = spec,
                        isPrivacyMode = isPrivacyMode,
                        searchQuery = searchQuery,
                        isSearchActive = isSearchActive,
                        onSearchQueryChange = { searchQuery = it },
                        onCloseSearch = {
                            isSearchActive = false
                            searchQuery = ""
                        },
                        onSelectTab = { viewModel.selectTab(it) },
                        onSubscriptionClick = { sub -> selectedDetailSubId = sub.id },
                        onOptionsClick = { sub -> subForOptions = sub }
                    )
                } else {
                    // VIEW 2: CALENDAR VIEW
                    SubscriptionsCalendarView(
                        activeSubscriptions = uiState.activeSubscriptions,
                        spec = spec,
                        isPrivacyMode = isPrivacyMode,
                        onSubscriptionClick = { sub -> selectedDetailSubId = sub.id }
                    )
                }
            }
        }

        // Options Bottom Sheet
        if (subForOptions != null) {
            SubscriptionOptionsBottomSheet(
                subscription = subForOptions!!,
                tab = uiState.selectedTab,
                spec = spec,
                onDismiss = { subForOptions = null },
                onPause = {
                    viewModel.pauseSubscription(subForOptions!!, context)
                    subForOptions = null
                },
                onResume = {
                    viewModel.resumeSubscription(subForOptions!!, context)
                    subForOptions = null
                },
                onArchive = {
                    viewModel.archiveSubscription(subForOptions!!, context)
                    subForOptions = null
                },
                onReactivate = {
                    viewModel.reactivateSubscription(subForOptions!!, context)
                    subForOptions = null
                },
                onEdit = {
                    editingSub = subForOptions
                    selectedCatalogItem = null
                    subForOptions = null
                    isAddScreenOpen = true
                },
                onDelete = {
                    viewModel.deleteSubscription(subForOptions!!.id, context)
                    subForOptions = null
                }
            )
        }

        // Pay Now Confirmation Modal Bottom Sheet
        if (subToPayNow != null) {
            PayNowConfirmationBottomSheet(
                subscription = subToPayNow!!,
                accounts = uiState.accounts,
                spec = spec,
                isSubmitting = uiState.isSubmitting,
                onDismiss = { subToPayNow = null },
                onConfirmPay = { selectedAccountId ->
                    viewModel.payNow(subToPayNow!!, selectedAccountId, context)
                    subToPayNow = null
                }
            )
        }
    }
}

// Dedicated Full-Screen Search View with Big Pink Capsule Search Bar
@Composable
private fun SubscriptionsSearchView(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    uiState: com.oryno.piggy_ledger.ui.subscription.SubscriptionUiState,
    catalogServices: List<CatalogItem> = emptyList(),
    spec: SubResponsiveSpec,
    isPrivacyMode: Boolean = false,
    onSubscriptionClick: (SubscriptionEntity) -> Unit,
    onOptionsClick: (SubscriptionEntity) -> Unit,
    onAddSearchedSubscription: (CatalogItem?, String) -> Unit = { _, _ -> }
) {
    BackHandler { onCloseSearch() }
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    val allCategories = remember(uiState.allSubscriptions) {
        listOf("All") + uiState.allSubscriptions
            .mapNotNull { it.category.trim().ifBlank { null } }
            .distinct()
            .sorted()
    }

    val filteredSubscriptions = remember(uiState.allSubscriptions, searchQuery, selectedCategory) {
        uiState.allSubscriptions.filter { sub ->
            val matchesQuery = searchQuery.isBlank() ||
                    sub.name.contains(searchQuery, ignoreCase = true) ||
                    sub.category.contains(searchQuery, ignoreCase = true) ||
                    sub.billingCycle.contains(searchQuery, ignoreCase = true)

            val matchesCategory = selectedCategory.isNullOrEmpty() || selectedCategory == "All" ||
                    sub.category.equals(selectedCategory, ignoreCase = true)

            matchesQuery && matchesCategory
        }
    }

    val linkedMap = remember(uiState.accounts) {
        uiState.accounts.associateBy { it.id }
    }

    Column(
        modifier = Modifier
            .widthIn(max = spec.maxContentWidth)
            .fillMaxSize()
            .background(SlatePageBg)
            .padding(horizontal = spec.screenHorizontalPadding)
    ) {
        Spacer(modifier = Modifier.height(spec.sectionSpacing))

        // BIG PINK CAPSULE SEARCH BAR
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = PinkPrimary,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spec.dp(16f, min = 12f), vertical = spec.dp(12f, min = 9f)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(spec.dp(24f, min = 19f))
                )
                Spacer(modifier = Modifier.width(spec.dp(12f, min = 8f)))

                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_subscriptions_hint),
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = spec.sp(15.5f, min = 12.5f),
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = spec.sp(15.5f, min = 12.5f),
                            fontWeight = FontWeight.SemiBold
                        ),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sub_full_search_input")
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore()
                    )
                }

                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier
                            .testTag("sub_search_clear_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.size(spec.dp(30f, min = 26f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.search_close),
                                    tint = Color.White,
                                    modifier = Modifier.size(spec.dp(17f, min = 15f))
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(spec.sectionSpacing))

        // Quick Category Filter Chips
        if (allCategories.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(allCategories) { category ->
                    val isSelected = (selectedCategory == category) || (selectedCategory == null && category == "All")
                    Surface(
                        onClick = {
                            selectedCategory = if (category == "All") null else category
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) Color(0xFF0F172A) else Color.White,
                        border = BorderStroke(1.dp, if (isSelected) Color(0xFF0F172A) else Color(0xFFE2E8F0)),
                        shadowElevation = if (isSelected) 2.dp else 0.dp
                    ) {
                        Text(
                            text = if (category == "All") stringResource(R.string.search_all) else category,
                            fontSize = spec.sp(13f, min = 11f),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else Color(0xFF475569),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = spec.dp(14f, min = 10f), vertical = spec.dp(8f, min = 6f))
                        )
                    }
                }
            }
        }

        // Search Results Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (searchQuery.isBlank() && selectedCategory == null) stringResource(R.string.sub_nav_subscriptions) else stringResource(R.string.search_results),
                fontSize = spec.sp(15f, min = 12.5f),
                fontWeight = FontWeight.Bold,
                color = NavyDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                text = stringResource(R.string.search_found_count, filteredSubscriptions.size),
                fontSize = spec.sp(13f, min = 11f),
                fontWeight = FontWeight.SemiBold,
                color = TextLight,
                maxLines = 1,
                softWrap = false
            )
        }

        if (filteredSubscriptions.isEmpty()) {
            val trimmedQuery = searchQuery.trim()
            val matchedCatalog = remember(trimmedQuery, catalogServices) {
                if (trimmedQuery.isBlank()) {
                    null
                } else {
                    val q = trimmedQuery.lowercase(Locale.getDefault())
                    catalogServices.firstOrNull { it.name.equals(trimmedQuery, ignoreCase = true) }
                        ?: catalogServices.firstOrNull { it.name.lowercase(Locale.getDefault()).startsWith(q) }
                        ?: catalogServices.firstOrNull {
                            it.name.lowercase(Locale.getDefault()).contains(q) ||
                                it.domain.lowercase(Locale.getDefault()).contains(q)
                        }
                }
            }
            val displayPlatformName = matchedCatalog?.name ?: trimmedQuery
            val logoIdentifier = matchedCatalog?.domain?.takeIf { it.isNotBlank() } ?: trimmedQuery
            val monogram = remember(displayPlatformName) {
                displayPlatformName
                    .split(" ", "-", "_")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercase() }
                    .ifBlank { "?" }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    if (trimmedQuery.isNotBlank()) {
                        Surface(
                            onClick = { onAddSearchedSubscription(matchedCatalog, trimmedQuery) },
                            shape = RoundedCornerShape(22.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sub_search_add_now_cta")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = spec.dp(16f, min = 12f), vertical = spec.dp(14f, min = 12f)),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spec.dp(14f, min = 10f))
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.size(spec.dp(50f, min = 44f))
                                ) {
                                    SubcomposeAsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(buildLogoDevUrl(logoIdentifier))
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = displayPlatformName,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp),
                                        loading = {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                Text(
                                                    text = monogram,
                                                    fontSize = spec.sp(15f, min = 13f),
                                                    fontWeight = FontWeight.Bold,
                                                    color = PinkPrimary
                                                )
                                            }
                                        },
                                        error = {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                                Text(
                                                    text = monogram,
                                                    fontSize = spec.sp(15f, min = 13f),
                                                    fontWeight = FontWeight.Bold,
                                                    color = PinkPrimary
                                                )
                                            }
                                        }
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.sub_add_it_now),
                                        fontSize = spec.sp(16f, min = 14f),
                                        fontWeight = FontWeight.Bold,
                                        color = NavyDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(R.string.sub_add_searched_hint, displayPlatformName),
                                        fontSize = spec.sp(12.5f, min = 11f),
                                        color = TextLight,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = PinkPrimary.copy(alpha = 0.12f),
                                    modifier = Modifier.size(spec.dp(40f, min = 36f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = stringResource(R.string.sub_add_it_now),
                                            tint = PinkPrimary,
                                            modifier = Modifier.size(spec.dp(22f, min = 18f))
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(spec.dp(56f, min = 44f))
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    Text(
                        text = stringResource(R.string.search_no_results_found),
                        fontSize = spec.sp(15.5f, min = 13.5f),
                        fontWeight = FontWeight.Bold,
                        color = NavyDark,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.search_no_results),
                        fontSize = spec.sp(13f, min = 11f),
                        color = TextLight,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(spec.dp(12f, min = 10f)),
                contentPadding = PaddingValues(bottom = 100.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredSubscriptions, key = { it.id }) { sub ->
                    val tab = when (sub.status.uppercase(Locale.getDefault())) {
                        "PAUSED" -> SubscriptionTab.PAUSED
                        "ARCHIVED" -> SubscriptionTab.ARCHIVED
                        else -> SubscriptionTab.ACTIVE
                    }
                    SubscriptionCardItem(
                        subscription = sub,
                        linkedAccount = linkedMap[sub.accountId],
                        tab = tab,
                        spec = spec,
                        isPrivacyMode = isPrivacyMode,
                        onCardClick = { onSubscriptionClick(sub) },
                        onOptionsClick = { onOptionsClick(sub) }
                    )
                }
            }
        }
    }
}

// UPCOMING SUBSCRIPTIONS VIEW (Body filters upcoming for the next week)
@Composable
private fun SubscriptionsUpcomingView(
    uiState: com.oryno.piggy_ledger.ui.subscription.SubscriptionUiState,
    spec: SubResponsiveSpec,
    isPrivacyMode: Boolean = false,
    searchQuery: String,
    isSearchActive: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onSelectTab: (SubscriptionTab) -> Unit,
    onSubscriptionClick: (SubscriptionEntity) -> Unit,
    onOptionsClick: (SubscriptionEntity) -> Unit
) {
    val now = remember { System.currentTimeMillis() }
    val nextWeekMillis = remember { now + TimeUnit.DAYS.toMillis(7) }
    var isBubbleViewMode by remember { mutableStateOf(true) }

    // Upcoming subscriptions for next week (active only), filtered by search query
    val upcomingNextWeek = remember(uiState.activeSubscriptions, now, searchQuery) {
        val base = uiState.activeSubscriptions.filter { sub ->
            sub.nextRenewalDate in (now - TimeUnit.HOURS.toMillis(12))..nextWeekMillis
        }
        if (searchQuery.isBlank()) {
            base.sortedBy { it.nextRenewalDate }
        } else {
            base.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
            }.sortedBy { it.nextRenewalDate }
        }
    }

    // Full list based on selected capsule tab, filtered by search query
    val currentTabList = remember(uiState.selectedTab, uiState.activeSubscriptions, uiState.pausedSubscriptions, uiState.archivedSubscriptions, searchQuery) {
        val rawList = when (uiState.selectedTab) {
            SubscriptionTab.ACTIVE -> uiState.activeSubscriptions
            SubscriptionTab.PAUSED -> uiState.pausedSubscriptions
            SubscriptionTab.ARCHIVED -> uiState.archivedSubscriptions
        }
        if (searchQuery.isBlank()) {
            rawList
        } else {
            rawList.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .widthIn(max = spec.maxContentWidth)
            .fillMaxSize()
            .padding(horizontal = spec.screenHorizontalPadding),
        contentPadding = PaddingValues(top = spec.sectionSpacing, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing)
    ) {
        // 1. Metric Header Card (Clean real data only)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(spec.dp(24f, min = 18f)),
                color = Color.White,
                border = BorderStroke(1.dp, SlateBorder),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(spec.cardPadding)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = spec.dp(10f, min = 6f))
                        ) {
                            Text(
                                text = stringResource(R.string.monthly_recurring_expense),
                                fontSize = spec.sp(12.5f, min = 10f),
                                lineHeight = spec.sp(16f, min = 13f),
                                fontWeight = FontWeight.Bold,
                                color = TextLight,
                                letterSpacing = 0.4.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(spec.dp(6f, min = 4f)))
                            Text(
                                text = if (isPrivacyMode) "•••• ${stringResource(R.string.egp_per_mo)}" else "${formatSubAmount(uiState.totalMonthlyCost)} ${stringResource(R.string.egp_per_mo)}",
                                fontSize = spec.sp(28f, min = 19.5f),
                                lineHeight = spec.sp(33f, min = 23.5f),
                                fontWeight = FontWeight.Black,
                                color = NavyDark,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }

                        // Overlapping Brand Avatars Stack
                        Column(horizontalAlignment = Alignment.End) {
                            OverlappingBrandAvatars(
                                subscriptions = uiState.activeSubscriptions,
                                avatarSize = spec.dp(32f, min = 22f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PinkPrimary.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = stringResource(R.string.active_count, uiState.activeSubscriptions.size),
                                    fontSize = spec.sp(11.5f, min = 9.5f),
                                    fontWeight = FontWeight.Bold,
                                    color = PinkPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = spec.dp(8f, min = 6f), vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Alert Banner for upcoming renewal if due soon
                    if (uiState.dueSoonSubscription != null) {
                        Spacer(modifier = Modifier.height(spec.dp(14f, min = 10f)))
                        val dueSub = uiState.dueSoonSubscription!!
                        val dueDays = uiState.dueSoonDays
                        val dueTimeText = when {
                            dueDays < 0 -> stringResource(R.string.sub_overdue)
                            dueDays == 0 -> stringResource(R.string.sub_due_today)
                            dueDays == 1 -> stringResource(R.string.sub_due_tomorrow)
                            else -> stringResource(R.string.sub_due_in_days, dueDays)
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSubscriptionClick(dueSub) },
                            color = RedBgLight,
                            border = BorderStroke(1.dp, RedBorderLight)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = spec.dp(14f, min = 10f), vertical = spec.dp(10f, min = 8f)),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = RedDanger,
                                    modifier = Modifier.size(spec.dp(20f, min = 16f))
                                )
                                Spacer(modifier = Modifier.width(spec.dp(10f, min = 6f)))
                                Text(
                                    text = stringResource(
                                        R.string.sub_due_alert_banner,
                                        dueSub.name,
                                        if (isPrivacyMode) "••••" else "${formatSubAmount(dueSub.amount)} ${dueSub.currency}",
                                        dueTimeText
                                    ),
                                    fontSize = spec.sp(12.5f, min = 10.5f),
                                    lineHeight = spec.sp(17f, min = 14f),
                                    fontWeight = FontWeight.Bold,
                                    color = RedAlertText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .piggyReplayMask()
                                )
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = RedDanger,
                                    modifier = Modifier.size(spec.dp(18f, min = 15f))
                                )
                            }
                        }
                    }
                }
            }
        }

            // 2. Navigation Capsule Tabs Bar (White label, no border on count badge)
            item {
                AccountsStyleCapsuleTabBar(
                    selectedTab = uiState.selectedTab,
                    activeCount = uiState.activeSubscriptions.size,
                    pausedCount = uiState.pausedSubscriptions.size,
                    archivedCount = uiState.archivedSubscriptions.size,
                    spec = spec,
                    onSelectTab = onSelectTab
                )
            }

            // 3. UPCOMING SUBSCRIPTIONS FOR THE NEXT WEEK (Featured Section)
            if (uiState.selectedTab == SubscriptionTab.ACTIVE) {
                item {
                    Text(
                        text = stringResource(R.string.sub_upcoming_week),
                        fontSize = spec.sp(15f, min = 12.5f),
                        fontWeight = FontWeight.Bold,
                        color = NavyDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (upcomingNextWeek.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Text(
                                text = stringResource(R.string.sub_no_upcoming_week),
                                fontSize = spec.sp(13f, min = 11f),
                                lineHeight = spec.sp(18f, min = 15f),
                                color = TextLight,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(spec.cardPadding)
                            )
                        }
                    }
                } else {
                    items(upcomingNextWeek, key = { "upcoming_${it.id}" }) { sub ->
                        val linkedAccount = uiState.accounts.find { it.id == sub.accountId }
                        SubscriptionCardItem(
                            subscription = sub,
                            linkedAccount = linkedAccount,
                            tab = SubscriptionTab.ACTIVE,
                            spec = spec,
                            isPrivacyMode = isPrivacyMode,
                            onCardClick = { onSubscriptionClick(sub) },
                            onOptionsClick = { onOptionsClick(sub) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    val titleContent: @Composable (Modifier) -> Unit = { titleModifier ->
                        Text(
                            text = stringResource(R.string.sub_all_subscriptions_title),
                            fontSize = spec.sp(15f, min = 12.5f),
                            fontWeight = FontWeight.Bold,
                            color = NavyDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = titleModifier
                        )
                    }
                    val toggleContent: @Composable () -> Unit = {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Row(modifier = Modifier.padding(3.dp)) {
                                Surface(
                                    onClick = { isBubbleViewMode = true },
                                    shape = RoundedCornerShape(13.dp),
                                    color = if (isBubbleViewMode) Color(0xFF0F172A) else Color.Transparent
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = spec.dp(10f, min = 7f),
                                            vertical = spec.dp(5f, min = 4f)
                                        ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.BubbleChart,
                                            contentDescription = null,
                                            tint = if (isBubbleViewMode) Color.White else Color(0xFF64748B),
                                            modifier = Modifier.size(spec.dp(14f, min = 12f))
                                        )
                                        Spacer(modifier = Modifier.width(spec.dp(4f, min = 3f)))
                                        Text(
                                            text = stringResource(R.string.sub_view_bubbles),
                                            fontSize = spec.sp(11.5f, min = 9.5f),
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            color = if (isBubbleViewMode) Color.White else Color(0xFF64748B)
                                        )
                                    }
                                }

                                Surface(
                                    onClick = { isBubbleViewMode = false },
                                    shape = RoundedCornerShape(13.dp),
                                    color = if (!isBubbleViewMode) Color(0xFF0F172A) else Color.Transparent
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = spec.dp(10f, min = 7f),
                                            vertical = spec.dp(5f, min = 4f)
                                        ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ViewAgenda,
                                            contentDescription = null,
                                            tint = if (!isBubbleViewMode) Color.White else Color(0xFF64748B),
                                            modifier = Modifier.size(spec.dp(14f, min = 12f))
                                        )
                                        Spacer(modifier = Modifier.width(spec.dp(4f, min = 3f)))
                                        Text(
                                            text = stringResource(R.string.sub_view_cards),
                                            fontSize = spec.sp(11.5f, min = 9.5f),
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            color = if (!isBubbleViewMode) Color.White else Color(0xFF64748B)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (spec.isUltraCompact) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            titleContent(Modifier.fillMaxWidth())
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                toggleContent()
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            titleContent(
                                Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            toggleContent()
                        }
                    }
                }
            }

            // 4. GAMIFIED PHYSICS BUBBLE DASHBOARD or CLASSIC LIST CARDS
            if (isBubbleViewMode) {
                item {
                    PhysicsBubbleDashboard(
                        subscriptions = currentTabList,
                        spec = spec,
                        onSubscriptionClick = onSubscriptionClick
                    )
                }
            } else {
                if (currentTabList.isEmpty()) {
                    item {
                        val emptyTitle = when (uiState.selectedTab) {
                            SubscriptionTab.ACTIVE -> stringResource(R.string.no_subscriptions_yet)
                            SubscriptionTab.PAUSED -> stringResource(R.string.sub_no_paused)
                            SubscriptionTab.ARCHIVED -> stringResource(R.string.sub_no_archived)
                        }
                        val emptyDesc = when (uiState.selectedTab) {
                            SubscriptionTab.ACTIVE -> stringResource(R.string.no_subscriptions_desc)
                            SubscriptionTab.PAUSED -> stringResource(R.string.sub_paused_desc)
                            SubscriptionTab.ARCHIVED -> stringResource(R.string.sub_archived_desc)
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spec.dp(30f, min = 20f)),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(spec.dp(56f, min = 44f))
                                        .clip(CircleShape)
                                        .background(Color(0xFFF1F5F9)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when (uiState.selectedTab) {
                                            SubscriptionTab.ACTIVE -> Icons.Default.EventRepeat
                                            SubscriptionTab.PAUSED -> Icons.Default.PauseCircleFilled
                                            SubscriptionTab.ARCHIVED -> Icons.Default.Archive
                                        },
                                        contentDescription = null,
                                        tint = PinkPrimary,
                                        modifier = Modifier.size(spec.dp(28f, min = 22f))
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = emptyTitle,
                                    fontSize = spec.sp(15f, min = 13f),
                                    fontWeight = FontWeight.Bold,
                                    color = NavyDark,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = emptyDesc,
                                    fontSize = spec.sp(12.5f, min = 10.5f),
                                    color = TextLight,
                                    textAlign = TextAlign.Center,
                                    lineHeight = spec.sp(18f, min = 15f)
                                )
                            }
                        }
                    }
                } else {
                    items(currentTabList, key = { it.id }) { sub ->
                        val linkedAccount = uiState.accounts.find { it.id == sub.accountId }
                        SubscriptionCardItem(
                            subscription = sub,
                            linkedAccount = linkedAccount,
                            tab = uiState.selectedTab,
                            spec = spec,
                            isPrivacyMode = isPrivacyMode,
                            onCardClick = { onSubscriptionClick(sub) },
                            onOptionsClick = { onOptionsClick(sub) }
                        )
                    }
                }
            }
        }
    }

// CALENDAR VIEW
@Composable
private fun SubscriptionsCalendarView(
    activeSubscriptions: List<SubscriptionEntity>,
    spec: SubResponsiveSpec,
    isPrivacyMode: Boolean = false,
    onSubscriptionClick: (SubscriptionEntity) -> Unit
) {
    val context = LocalContext.current
    var calendarMonthOffset by remember { mutableIntStateOf(0) }

    val baseCalendar = remember(calendarMonthOffset) {
        Calendar.getInstance().apply {
            add(Calendar.MONTH, calendarMonthOffset)
        }
    }

    val currentYear = baseCalendar.get(Calendar.YEAR)
    val currentMonth = baseCalendar.get(Calendar.MONTH)
    val monthName = remember(baseCalendar) {
        SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(baseCalendar.time)
    }

    // Number of days in this month
    val daysInMonth = remember(baseCalendar) {
        baseCalendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    // First day of week index (Sunday = 0, Monday = 1, ...)
    val firstDayOfWeek = remember(baseCalendar) {
        val temp = Calendar.getInstance().apply {
            set(Calendar.YEAR, currentYear)
            set(Calendar.MONTH, currentMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        temp.get(Calendar.DAY_OF_WEEK) - 1
    }

    // Today's day of month if current viewing month is real current month
    val realNow = remember { Calendar.getInstance() }
    val isViewingCurrentMonth = realNow.get(Calendar.YEAR) == currentYear && realNow.get(Calendar.MONTH) == currentMonth
    val todayDay = if (isViewingCurrentMonth) realNow.get(Calendar.DAY_OF_MONTH) else 1

    var selectedDay by remember { mutableIntStateOf(todayDay) }
    LaunchedEffect(currentYear, currentMonth, daysInMonth) {
        if (selectedDay > daysInMonth) {
            selectedDay = daysInMonth
        }
    }

    // Map subscriptions to each day of month respecting year, month, and billing cycle
    val subsByDay = remember(activeSubscriptions, currentMonth, currentYear) {
        com.oryno.piggy_ledger.service.SubscriptionAutoDebitHelper.getSubscriptionsForCalendarMonth(
            subscriptions = activeSubscriptions,
            year = currentYear,
            month = currentMonth
        )
    }

    val selectedDaySubs = subsByDay[selectedDay] ?: emptyList()

    LazyColumn(
        modifier = Modifier
            .widthIn(max = spec.maxContentWidth)
            .fillMaxSize()
            .padding(horizontal = spec.screenHorizontalPadding),
        contentPadding = PaddingValues(top = spec.sectionSpacing, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing)
    ) {
        // Month Switcher Header & Active Subscriptions Count
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { calendarMonthOffset -= 1 },
                        modifier = Modifier.size(spec.dp(36f, min = 30f))
                    ) {
                        Icon(
                            Icons.Default.ChevronLeft,
                            contentDescription = "Previous Month",
                            tint = NavyDark,
                            modifier = Modifier.size(spec.dp(22f, min = 18f))
                        )
                    }
                    Text(
                        text = monthName,
                        fontSize = spec.sp(17f, min = 13.5f),
                        fontWeight = FontWeight.Black,
                        color = NavyDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = { calendarMonthOffset += 1 },
                        modifier = Modifier.size(spec.dp(36f, min = 30f))
                    ) {
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = "Next Month",
                            tint = NavyDark,
                            modifier = Modifier.size(spec.dp(22f, min = 18f))
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PinkPrimary.copy(alpha = 0.10f)
                ) {
                    Text(
                        text = stringResource(R.string.active_count, activeSubscriptions.size),
                        fontSize = spec.sp(12f, min = 10f),
                        fontWeight = FontWeight.Bold,
                        color = PinkPrimary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = spec.dp(10f, min = 7f), vertical = 4.dp)
                    )
                }
            }
        }

        // Calendar Grid Surface with container-measured rounded day cells and proportional logos
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(spec.dp(24f, min = 18f)),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                shadowElevation = 1.5.dp
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (spec.isCompact) 8.dp else 12.dp,
                        vertical = if (spec.isCompact) 12.dp else 16.dp
                    )
                ) {
                    // Day of week labels: Sun Mon Tue Wed Thu Fri Sat
                    val daysOfWeek = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        daysOfWeek.forEach { dayName ->
                            Text(
                                text = dayName,
                                fontSize = spec.sp(13f, min = 10f),
                                fontWeight = FontWeight.Normal,
                                color = NavyDark,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (spec.isCompact) 8.dp else 12.dp))

                    // Measure actual available width for the 7-column grid so day cells & logos never overflow
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val cellPadding = if (spec.isCompact) 1.5.dp else 2.dp
                        val cellSize = ((maxWidth / 7f) - (cellPadding * 2)).coerceAtLeast(24.dp)
                        val cellSpec = CalendarCellSpec(cellSize)
                        val todayBorderWidth = (cellSize * 0.035f).coerceIn(1.dp, 1.5.dp)

                        val totalTiles = firstDayOfWeek + daysInMonth
                        val rowsCount = (totalTiles + 6) / 7

                        Column(modifier = Modifier.fillMaxWidth()) {
                            for (row in 0 until rowsCount) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = cellPadding),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    for (col in 0..6) {
                                        val tileIndex = row * 7 + col
                                        val dayNum = tileIndex - firstDayOfWeek + 1

                                        if (dayNum in 1..daysInMonth) {
                                            val isSelected = dayNum == selectedDay
                                            val isToday = isViewingCurrentMonth && dayNum == realNow.get(Calendar.DAY_OF_MONTH)
                                            val daySubs = subsByDay[dayNum] ?: emptyList()

                                            // Day Cell: 1:1 aspect-ratio rounded square
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(cellPadding)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(cellSpec.cornerRadius))
                                                    .background(if (isSelected) PinkPrimary else Color(0xFFF3F4F6))
                                                    .then(
                                                        if (isToday && !isSelected) {
                                                            Modifier.border(
                                                                todayBorderWidth,
                                                                PinkPrimary,
                                                                RoundedCornerShape(cellSpec.cornerRadius)
                                                            )
                                                        } else Modifier
                                                    )
                                                    .clickable { selectedDay = dayNum }
                                            ) {
                                                // 1. Day Number in top-left corner scaled to cell size
                                                Text(
                                                    text = "$dayNum",
                                                    fontSize = cellSpec.dayNumberSize,
                                                    lineHeight = cellSpec.dayNumberSize,
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (isSelected) Color.White else NavyDark,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .padding(
                                                            top = cellSpec.dayTopPadding,
                                                            start = cellSpec.dayStartPadding
                                                        )
                                                )

                                                // 2. Subscription Logos scaled proportionally inside cell bounds
                                                if (daySubs.isNotEmpty()) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomCenter)
                                                            .padding(
                                                                bottom = cellSpec.logoBottomPadding,
                                                                start = cellSpec.dayStartPadding * 0.4f,
                                                                end = cellSpec.dayStartPadding * 0.4f
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (daySubs.size == 1) {
                                                            val logoSize = cellSpec.singleLogoSize
                                                            MiniBrandAvatar(
                                                                sub = daySubs[0],
                                                                context = context,
                                                                size = logoSize,
                                                                borderWidth = cellSpec.avatarBorderWidth(logoSize),
                                                                fallbackFontSize = cellSpec.fallbackInitialFontSize(logoSize),
                                                                borderColor = if (isSelected) PinkPrimary else Color.White
                                                            )
                                                        } else if (daySubs.size == 2) {
                                                            val logoSize = cellSpec.pairLogoSize
                                                            val borderW = cellSpec.avatarBorderWidth(logoSize)
                                                            Row(
                                                                horizontalArrangement = Arrangement.spacedBy(cellSpec.avatarOverlap(logoSize)),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                for (i in 0 until 2) {
                                                                    MiniBrandAvatar(
                                                                        sub = daySubs[i],
                                                                        context = context,
                                                                        size = logoSize,
                                                                        borderWidth = borderW,
                                                                        fallbackFontSize = cellSpec.fallbackInitialFontSize(logoSize),
                                                                        borderColor = Color.White
                                                                    )
                                                                }
                                                            }
                                                        } else {
                                                            val logoSize = cellSpec.trioLogoSize
                                                            val borderW = cellSpec.avatarBorderWidth(logoSize)
                                                            val badgeFont = cellSpec.plusBadgeFontSize(logoSize)
                                                            Row(
                                                                horizontalArrangement = Arrangement.spacedBy(cellSpec.avatarOverlap(logoSize)),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                for (i in 0 until 2) {
                                                                    MiniBrandAvatar(
                                                                        sub = daySubs[i],
                                                                        context = context,
                                                                        size = logoSize,
                                                                        borderWidth = borderW,
                                                                        fallbackFontSize = cellSpec.fallbackInitialFontSize(logoSize),
                                                                        borderColor = Color.White
                                                                    )
                                                                }
                                                                // Overlapping +N indicator badge scaled with avatar size
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(logoSize)
                                                                        .clip(CircleShape)
                                                                        .background(if (isSelected) Color.White.copy(alpha = 0.35f) else PinkPrimary)
                                                                        .border(borderW, Color.White, CircleShape),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Text(
                                                                        text = "+${daySubs.size - 2}",
                                                                        fontSize = badgeFont,
                                                                        lineHeight = badgeFont,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = Color.White,
                                                                        maxLines = 1,
                                                                        softWrap = false
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            // Empty Cell offset before 1st of month or after last day
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(cellPadding)
                                                    .aspectRatio(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Reminders Section Header
        item {
            val selectedCalendar = Calendar.getInstance().apply {
                set(Calendar.YEAR, currentYear)
                set(Calendar.MONTH, currentMonth)
                set(Calendar.DAY_OF_MONTH, selectedDay)
            }
            val dayTitleFmt = SimpleDateFormat("EEE d MMM, yyyy", Locale.getDefault()).format(selectedCalendar.time).uppercase()
            val isSelectedToday = isViewingCurrentMonth && selectedDay == realNow.get(Calendar.DAY_OF_MONTH)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dayTitleFmt,
                    fontSize = spec.sp(14f, min = 11.5f),
                    fontWeight = FontWeight.Black,
                    color = NavyDark,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                if (isSelectedToday) {
                    Text(
                        text = stringResource(R.string.sub_today_badge),
                        fontSize = spec.sp(13f, min = 10.5f),
                        fontWeight = FontWeight.Bold,
                        color = TextLight,
                        maxLines = 1,
                        softWrap = false
                    )
                } else if (selectedDaySubs.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.sub_n_reminders, selectedDaySubs.size),
                        fontSize = spec.sp(12f, min = 10f),
                        fontWeight = FontWeight.SemiBold,
                        color = TextLight,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Timeline Cards List for Selected Date
        if (selectedDaySubs.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spec.dp(28f, min = 18f)),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.EventAvailable,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(spec.dp(32f, min = 26f))
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.sub_no_subs_on_date),
                            fontSize = spec.sp(13f, min = 11f),
                            color = TextLight,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(selectedDaySubs, key = { "cal_${it.id}" }) { sub ->
                val nodeColor = remember(sub.category) {
                    when (sub.category.lowercase().replace("cat_", "")) {
                        "entertainment" -> Color(0xFF6366F1) // Indigo ring
                        "shopping" -> Color(0xFFF59E0B)      // Amber ring
                        "work", "business" -> Color(0xFF10B981) // Emerald ring
                        else -> Color(0xFF8B5CF6)            // Purple ring
                    }
                }

                val cycleSuffix = when (sub.billingCycle.uppercase()) {
                    "YEARLY" -> stringResource(R.string.sub_cycle_per_year)
                    "QUARTERLY" -> stringResource(R.string.sub_cycle_per_quarter)
                    "WEEKLY" -> stringResource(R.string.sub_cycle_per_week)
                    else -> stringResource(R.string.sub_cycle_per_month)
                }

                val renewalTypeLabel = when (sub.billingCycle.uppercase()) {
                    "YEARLY" -> stringResource(R.string.sub_yearly_renewal)
                    "QUARTERLY" -> stringResource(R.string.sub_quarterly_renewal)
                    "WEEKLY" -> stringResource(R.string.sub_weekly_renewal)
                    else -> stringResource(R.string.sub_monthly_renewal)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSubscriptionClick(sub) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Timeline Node
                    Box(
                        modifier = Modifier
                            .size(spec.dp(16f, min = 12f))
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(2.5.dp, nodeColor, CircleShape)
                    )

                    Spacer(modifier = Modifier.width(spec.dp(12f, min = 8f)))

                    // Subscription Card (NO Pay Now button)
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(spec.dp(20f, min = 16f)),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        shadowElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(spec.dp(14f, min = 10f)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val boxSize = spec.dp(44f, min = 36f)
                            val imgSize = spec.dp(34f, min = 26f)
                            // Squircle Brand Logo
                            Box(
                                modifier = Modifier
                                    .size(boxSize)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(Color(0xFFF1F5F9)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!sub.logoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(sub.logoUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = sub.name,
                                        modifier = Modifier
                                            .size(imgSize)
                                            .clip(RoundedCornerShape(9.dp))
                                    )
                                } else {
                                    Text(
                                        text = sub.name.take(1).uppercase(),
                                        fontWeight = FontWeight.Black,
                                        color = PinkPrimary,
                                        fontSize = spec.sp(18f, min = 14f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(spec.dp(12f, min = 8f)))

                            // Name & Renewal/Reminder info
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sub.name,
                                    fontSize = spec.sp(15f, min = 12.5f),
                                    fontWeight = FontWeight.Bold,
                                    color = NavyDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.piggyReplayMask()
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "9:00 AM • $renewalTypeLabel",
                                    fontSize = spec.sp(11.5f, min = 9.5f),
                                    color = TextLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Price Column
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.padding(start = 8.dp)
                            ) {
                                Text(
                                    text = if (isPrivacyMode) "•••• ${sub.currency}" else "${formatSubAmount(sub.amount)} ${sub.currency}",
                                    fontSize = spec.sp(15f, min = 12f),
                                    fontWeight = FontWeight.Black,
                                    color = NavyDark,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.piggyReplayMask()
                                )
                                Text(
                                    text = cycleSuffix,
                                    fontSize = spec.sp(11f, min = 9.5f),
                                    color = TextLight,
                                    maxLines = 1,
                                    softWrap = false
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
private fun MiniBrandAvatar(
    sub: SubscriptionEntity,
    context: android.content.Context,
    size: Dp = 20.dp,
    borderWidth: Dp = 1.5.dp,
    fallbackFontSize: TextUnit = if (size > 20.dp) 11.sp else 9.sp,
    borderColor: Color = Color.White
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.White)
            .border(borderWidth, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!sub.logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(sub.logoUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = sub.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = sub.name.take(1).uppercase(),
                fontSize = fallbackFontSize,
                lineHeight = fallbackFontSize,
                fontWeight = FontWeight.Bold,
                color = PinkPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

// Dark Capsule Tab Bar (White active label, no red, no circle/ellipse on number)
@Composable
private fun AccountsStyleCapsuleTabBar(
    selectedTab: SubscriptionTab,
    activeCount: Int,
    pausedCount: Int,
    archivedCount: Int,
    spec: SubResponsiveSpec,
    onSelectTab: (SubscriptionTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(spec.dp(26f, min = 20f)),
        color = Color(0xFF1E293B),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spec.dp(6f, min = 4f), vertical = spec.dp(6f, min = 4f)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spec.dp(6f, min = 3f))
        ) {
            SubscriptionTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                val (title, count, icon) = when (tab) {
                    SubscriptionTab.ACTIVE -> Triple(stringResource(R.string.sub_tab_active), activeCount, Icons.Default.CheckCircle)
                    SubscriptionTab.PAUSED -> Triple(stringResource(R.string.sub_tab_paused), pausedCount, Icons.Default.PauseCircleFilled)
                    SubscriptionTab.ARCHIVED -> Triple(stringResource(R.string.sub_tab_archived), archivedCount, Icons.Default.Archive)
                }

                val contentColor = if (isSelected) Color(0xFF0F172A) else Color(0xFF94A3B8)
                val backgroundColor = if (isSelected) Color.White else Color.Transparent

                val tabTitleFontSize = when {
                    spec.availableWidth < 340.dp -> 9.5.sp
                    spec.availableWidth < 380.dp -> 10.5.sp
                    else -> spec.sp(12.5f, min = 10f)
                }
                val tabCountFontSize = when {
                    spec.availableWidth < 340.dp -> 9.5.sp
                    spec.availableWidth < 380.dp -> 10.5.sp
                    else -> spec.sp(12f, min = 9.5f)
                }
                val tabIconSize = when {
                    spec.availableWidth < 340.dp -> 12.dp
                    spec.availableWidth < 380.dp -> 14.dp
                    else -> spec.dp(16f, min = 13f)
                }

                Surface(
                    onClick = { onSelectTab(tab) },
                    shape = RoundedCornerShape(spec.dp(20f, min = 16f)),
                    color = backgroundColor,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(
                            vertical = spec.dp(9f, min = 7f),
                            horizontal = spec.dp(6f, min = 2.dp.value)
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = contentColor,
                            modifier = Modifier.size(tabIconSize)
                        )
                        Spacer(modifier = Modifier.width(spec.dp(4f, min = 2f)))
                        Text(
                            text = title,
                            fontSize = tabTitleFontSize,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(spec.dp(4f, min = 2f)))
                        Text(
                            text = "$count",
                            fontSize = tabCountFontSize,
                            fontWeight = FontWeight.Bold,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

// Sleek Floating Capsule Circle Button
@Composable
private fun FloatingCapsuleCircleButton(
    icon: ImageVector,
    contentDescription: String,
    isSelected: Boolean,
    buttonSize: Dp = 46.dp,
    onClick: () -> Unit
) {
    val backgroundColor = if (isSelected) PinkPrimary else Color(0xFFF1F5F9).copy(alpha = 0.95f)
    val contentColor = if (isSelected) Color.White else Color(0xFF334155)

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = backgroundColor,
        shadowElevation = if (isSelected) 4.dp else 0.dp,
        modifier = Modifier.size(buttonSize)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(buttonSize * 0.48f)
            )
        }
    }
}

// Subscription Card Item with Click to Open Detail Page
@Composable
private fun SubscriptionCardItem(
    subscription: SubscriptionEntity,
    linkedAccount: Account?,
    tab: SubscriptionTab,
    spec: SubResponsiveSpec,
    isPrivacyMode: Boolean = false,
    onCardClick: () -> Unit,
    onOptionsClick: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("d MMM, yyyy", Locale.getDefault()) }
    val renewalStr = formatter.format(Date(subscription.nextRenewalDate))

    val now = System.currentTimeMillis()
    val diffDays = com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.calendarDaysBetween(now, subscription.nextRenewalDate)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(spec.dp(22f, min = 18f)))
            .clickable { onCardClick() },
        shape = RoundedCornerShape(spec.dp(22f, min = 18f)),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 1.5.dp
    ) {
        Column(modifier = Modifier.padding(spec.dp(16f, min = 12f))) {
            // Header Row: Top Status Tag
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val badgeFont = spec.sp(11f, min = 9.5f)
                if (tab == SubscriptionTab.ARCHIVED) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFF1F5F9)) {
                        Text(
                            text = stringResource(R.string.sub_tab_archived),
                            fontSize = badgeFont,
                            fontWeight = FontWeight.Bold,
                            color = TextLight,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else if (tab == SubscriptionTab.PAUSED) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFFEF3C7)) {
                        Text(
                            text = stringResource(R.string.sub_tab_paused),
                            fontSize = badgeFont,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB45309),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else {
                    if (subscription.hasFreeTrial && diffDays >= 0) {
                        Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFEDE9FE)) {
                            Text(
                                text = stringResource(R.string.sub_trial_days_left, diffDays),
                                fontSize = badgeFont,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF6D28D9),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        val (badgeText, badgeColor, badgeBg) = when {
                            diffDays < 0 -> Triple(stringResource(R.string.sub_overdue), Color(0xFFDC2626), Color(0xFFFEF2F2))
                            diffDays == 0 -> Triple(stringResource(R.string.sub_due_today), Color(0xFFDC2626), Color(0xFFFEF2F2))
                            diffDays == 1 -> Triple(stringResource(R.string.sub_due_tomorrow), Color(0xFFD97706), Color(0xFFFFFBEB))
                            diffDays in 2..5 -> Triple(stringResource(R.string.sub_due_in_days, diffDays), Color(0xFF2563EB), Color(0xFFEFF6FF))
                            else -> Triple(renewalStr, TextLight, Color(0xFFF1F5F9))
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                            Text(
                                text = badgeText,
                                fontSize = badgeFont,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(spec.dp(10f, min = 8f)))

            // Service Info Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val logoBoxSize = spec.dp(48f, min = 40f)
                val logoImgSize = spec.dp(36f, min = 28f)
                // Brand Logo Box
                Box(
                    modifier = Modifier
                        .size(logoBoxSize)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFF1F5F9)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!subscription.logoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(subscription.logoUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = subscription.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(logoImgSize)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Text(
                            text = subscription.name.take(1).uppercase(),
                            fontWeight = FontWeight.Black,
                            color = PinkPrimary,
                            fontSize = spec.sp(20f, min = 15f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(spec.dp(12f, min = 8f)))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = subscription.name,
                        fontSize = spec.sp(16f, min = 13f),
                        fontWeight = FontWeight.Bold,
                        color = NavyDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask()
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${subscription.billingCycle.lowercase().replaceFirstChar { it.uppercase() }} • ${subscription.category.replace("cat_", "").replaceFirstChar { it.uppercase() }}",
                        fontSize = spec.sp(12f, min = 10f),
                        color = TextLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Amount
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isPrivacyMode) "•••• ${subscription.currency}" else "${formatSubAmount(subscription.amount)} ${subscription.currency}",
                        fontSize = spec.sp(16f, min = 12.5f),
                        fontWeight = FontWeight.Black,
                        color = NavyDark,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.piggyReplayMask()
                    )
                    val cardCycleSuffix = when (subscription.billingCycle.uppercase()) {
                        "YEARLY" -> stringResource(R.string.sub_cycle_per_year)
                        "QUARTERLY" -> stringResource(R.string.sub_cycle_per_quarter)
                        "WEEKLY" -> stringResource(R.string.sub_cycle_per_week)
                        else -> stringResource(R.string.sub_cycle_per_month)
                    }
                    Text(
                        text = cardCycleSuffix,
                        fontSize = spec.sp(11f, min = 9.5f),
                        color = TextLight,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(spec.dp(12f, min = 9f)))
            HorizontalDivider(color = SlateMutedBg)
            Spacer(modifier = Modifier.height(spec.dp(10f, min = 8f)))

            // Bottom Info & Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Linked Wallet Badge
                Surface(
                    modifier = Modifier.weight(1f, fill = false),
                    shape = RoundedCornerShape(10.dp),
                    color = if (linkedAccount != null) SlatePageBg else RedBgLight,
                    border = BorderStroke(1.dp, if (linkedAccount != null) SlateBorder else RedBorderLight)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = spec.dp(8f, min = 6f), vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (linkedAccount != null) Icons.Default.AccountBalanceWallet else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (linkedAccount != null) NavyDark else RedDanger,
                            modifier = Modifier.size(spec.dp(13f, min = 11f))
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = linkedAccount?.name ?: stringResource(R.string.sub_no_wallet_linked),
                            fontSize = spec.sp(11.5f, min = 9.5f),
                            fontWeight = FontWeight.SemiBold,
                            color = if (linkedAccount != null) NavyDark else RedDanger,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask(linkedAccount != null)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Right side: subtle renewal info & chevron
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (tab == SubscriptionTab.ARCHIVED) {
                        Text(
                            text = stringResource(
                                R.string.sub_lifetime_spent,
                                if (isPrivacyMode) "•••• ${subscription.currency}" else "${formatSubAmount(subscription.totalSpent)} ${subscription.currency}",
                                subscription.totalPaidCount
                            ),
                            fontSize = spec.sp(11f, min = 9.5f),
                            fontWeight = FontWeight.Bold,
                            color = TextLight,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.piggyReplayMask()
                        )
                    } else {
                        Text(
                            text = renewalStr,
                            fontSize = spec.sp(11.5f, min = 9.5f),
                            color = TextLight,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = TextLight,
                        modifier = Modifier.size(spec.dp(16f, min = 14f))
                    )
                }
            }
        }
    }
}

// Circular Stack of Brand Avatars
@Composable
private fun OverlappingBrandAvatars(
    subscriptions: List<SubscriptionEntity>,
    avatarSize: Dp = 32.dp
) {
    val context = LocalContext.current
    val topList = remember(subscriptions) { subscriptions.take(4) }
    val overlap = -(avatarSize * 0.31f)
    val innerLogoSize = avatarSize * 0.75f
    val initialFontSize = (avatarSize.value * 0.38f).coerceIn(9f, 13f).sp

    Row(horizontalArrangement = Arrangement.End) {
        topList.forEachIndexed { index, sub ->
            Box(
                modifier = Modifier
                    .offset(x = overlap * index)
                    .size(avatarSize)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF1F5F9)),
                contentAlignment = Alignment.Center
            ) {
                if (!sub.logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(sub.logoUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = sub.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(innerLogoSize)
                            .clip(CircleShape)
                    )
                } else {
                    Text(
                        text = sub.name.take(1).uppercase(),
                        fontWeight = FontWeight.Bold,
                        fontSize = initialFontSize,
                        color = NavyDark,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

// 3-Dots Options BottomSheet using Vector Icons
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionOptionsBottomSheet(
    subscription: SubscriptionEntity,
    tab: SubscriptionTab,
    spec: SubResponsiveSpec,
    onDismiss: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onArchive: () -> Unit,
    onReactivate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = spec.maxSheetWidth)
                    .fillMaxWidth()
                    .padding(horizontal = spec.dp(24f, min = 16f))
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(spec.dp(12f, min = 8f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(spec.dp(44f, min = 36f))
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF1F5F9)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!subscription.logoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(subscription.logoUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = subscription.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(spec.dp(32f, min = 26f))
                            )
                        } else {
                            Text(
                                text = subscription.name.take(1).uppercase(),
                                fontWeight = FontWeight.Black,
                                color = PinkPrimary,
                                fontSize = spec.sp(18f, min = 15f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = subscription.name,
                            fontSize = spec.sp(16f, min = 14f),
                            fontWeight = FontWeight.Bold,
                            color = NavyDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask()
                        )
                        Text(
                            text = "${formatSubAmount(subscription.amount)} ${subscription.currency} • ${subscription.billingCycle.lowercase().replaceFirstChar { it.uppercase() }}",
                            fontSize = spec.sp(12f, min = 10.5f),
                            color = TextLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask()
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFF1F5F9))

                if (tab == SubscriptionTab.ACTIVE) {
                    OptionSheetRow(
                        icon = Icons.Default.PauseCircleOutline,
                        iconTint = Color(0xFFD97706),
                        iconBg = Color(0xFFFFFBEB),
                        title = stringResource(R.string.sub_pause),
                        subtitle = stringResource(R.string.sub_pause_desc_short),
                        spec = spec,
                        onClick = onPause
                    )
                } else if (tab == SubscriptionTab.PAUSED) {
                    OptionSheetRow(
                        icon = Icons.Default.PlayCircleOutline,
                        iconTint = Color(0xFF059669),
                        iconBg = Color(0xFFD1FAE5),
                        title = stringResource(R.string.sub_resume),
                        subtitle = stringResource(R.string.sub_resume_desc_short),
                        spec = spec,
                        onClick = onResume
                    )
                }

                if (tab != SubscriptionTab.ARCHIVED) {
                    OptionSheetRow(
                        icon = Icons.Default.Archive,
                        iconTint = Color(0xFF2563EB),
                        iconBg = Color(0xFFEFF6FF),
                        title = stringResource(R.string.sub_archive),
                        subtitle = stringResource(R.string.sub_archive_desc_short),
                        spec = spec,
                        onClick = onArchive
                    )
                } else {
                    OptionSheetRow(
                        icon = Icons.Default.Replay,
                        iconTint = PinkPrimary,
                        iconBg = PinkPrimary.copy(alpha = 0.12f),
                        title = stringResource(R.string.sub_reactivate),
                        subtitle = stringResource(R.string.sub_reactivate_desc_short),
                        spec = spec,
                        onClick = onReactivate
                    )
                }

                OptionSheetRow(
                    icon = Icons.Default.Edit,
                    iconTint = NavyDark,
                    iconBg = Color(0xFFF1F5F9),
                    title = stringResource(R.string.sub_edit),
                    subtitle = stringResource(R.string.sub_edit_desc_short),
                    spec = spec,
                    onClick = onEdit
                )

                HorizontalDivider(color = Color(0xFFF1F5F9))

                OptionSheetRow(
                    icon = Icons.Default.Delete,
                    iconTint = Color(0xFFDC2626),
                    iconBg = Color(0xFFFEF2F2),
                    title = stringResource(R.string.delete),
                    subtitle = stringResource(R.string.sub_delete_desc_short),
                    spec = spec,
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun OptionSheetRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    spec: SubResponsiveSpec,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(vertical = spec.dp(10f, min = 8f), horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(spec.dp(40f, min = 34f))
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(spec.dp(22f, min = 18f)))
            }
            Spacer(modifier = Modifier.width(spec.dp(14f, min = 10f)))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = spec.sp(14.5f, min = 12.5f),
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = spec.sp(11.5f, min = 10f),
                    color = TextLight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Default.ChevronRight, null, tint = TextLight, modifier = Modifier.size(18.dp))
        }
    }
}

// Data structure for currencies with CDN flag support
private data class SubCurrencyOption(
    val code: String,
    val nameEn: String,
    val nameAr: String,
    val symbol: String,
    val flagUrl: String
)

private val subAvailableCurrencies = listOf(
    SubCurrencyOption("EGP", "Egyptian Pound", "جنيه مصري", "EGP", "https://flagcdn.com/w80/eg.png"),
    SubCurrencyOption("USD", "US Dollar", "دولار أمريكي", "$", "https://flagcdn.com/w80/us.png"),
    SubCurrencyOption("EUR", "Euro", "يورو", "€", "https://flagcdn.com/w80/eu.png"),
    SubCurrencyOption("SAR", "Saudi Riyal", "ريال سعودي", "SR", "https://flagcdn.com/w80/sa.png"),
    SubCurrencyOption("AED", "UAE Dirham", "درهم إماراتي", "AED", "https://flagcdn.com/w80/ae.png"),
    SubCurrencyOption("GBP", "British Pound", "جنيه إسترليني", "£", "https://flagcdn.com/w80/gb.png"),
    SubCurrencyOption("KWD", "Kuwaiti Dinar", "دينار كويتي", "KD", "https://flagcdn.com/w80/kw.png"),
    SubCurrencyOption("QAR", "Qatari Riyal", "ريال قطري", "QR", "https://flagcdn.com/w80/qa.png"),
    SubCurrencyOption("CAD", "Canadian Dollar", "دولار كندي", "CA$", "https://flagcdn.com/w80/ca.png"),
    SubCurrencyOption("AUD", "Australian Dollar", "دولار أسترالي", "AU$", "https://flagcdn.com/w80/au.png"),
    SubCurrencyOption("JPY", "Japanese Yen", "ين ياباني", "¥", "https://flagcdn.com/w80/jp.png"),
    SubCurrencyOption("TRY", "Turkish Lira", "ليرة تركية", "₺", "https://flagcdn.com/w80/tr.png"),
    SubCurrencyOption("BHD", "Bahraini Dinar", "دينار بحريني", "BD", "https://flagcdn.com/w80/bh.png"),
    SubCurrencyOption("OMR", "Omani Rial", "ريال عماني", "OMR", "https://flagcdn.com/w80/om.png"),
    SubCurrencyOption("CHF", "Swiss Franc", "فرنك سويسري", "CHF", "https://flagcdn.com/w80/ch.png")
)

@Composable
private fun BottomSheetOptionCard(
    title: String,
    subtitle: String? = null,
    isSelected: Boolean,
    spec: SubResponsiveSpec? = null,
    maskTitle: Boolean = false,
    maskSubtitle: Boolean = false,
    leadingContent: @Composable (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) Color(0xFFF1F5F9) else Color.White,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) PinkPrimary else Color(0xFFE2E8F0)
        ),
        shadowElevation = if (isSelected) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = spec?.dp(16f, min = 12f) ?: 16.dp,
                    vertical = spec?.dp(13f, min = 10f) ?: 13.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingContent != null) {
                Box(
                    modifier = Modifier
                        .size(spec?.dp(40f, min = 34f) ?: 40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) PinkPrimary.copy(alpha = 0.15f) else Color(0xFFF1F5F9)),
                    contentAlignment = Alignment.Center
                ) {
                    leadingContent()
                }
                Spacer(modifier = Modifier.width(spec?.dp(14f, min = 10f) ?: 14.dp))
            }
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = title,
                    fontSize = spec?.sp(15f, min = 12.5f) ?: 15.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = NavyDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.piggyReplayMask(maskTitle)
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = spec?.sp(12f, min = 10f) ?: 12.sp,
                        color = if (isSelected) NavyDark.copy(alpha = 0.7f) else TextLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask(maskSubtitle)
                    )
                }
            }
            if (isSelected) {
                Surface(
                    shape = CircleShape,
                    color = PinkPrimary,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .border(1.5.dp, Color(0xFFCBD5E1), CircleShape)
                )
            }
        }
    }
}

// 3-Step Screen for Adding / Editing Subscription
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSubscriptionSlideScreen(
    catalogItem: CatalogItem?,
    existingSub: SubscriptionEntity?,
    accounts: List<Account>,
    catalogServices: List<CatalogItem>,
    initialStep: Int = 1,
    onBackToDashboard: () -> Unit,
    onSaveSubscription: (
        name: String,
        domain: String,
        amount: Double,
        currency: String,
        cycle: String,
        accountId: String,
        category: String,
        hasTrial: Boolean,
        trialDays: Int,
        startDateMs: Long,
        endDateMs: Long?,
        reminderEnabled: Boolean,
        renewalLeadDaysList: List<Int>,
        trialReminderEnabled: Boolean,
        trialLeadDaysList: List<Int>
    ) -> Unit
) {
    val context = LocalContext.current
    var currentSlideStep by remember {
        mutableIntStateOf(if (existingSub != null) 3 else initialStep.coerceIn(1, 3))
    }

    var name by remember { mutableStateOf(existingSub?.name ?: catalogItem?.name ?: "") }
    var domain by remember { mutableStateOf(existingSub?.logoUrl ?: catalogItem?.domain ?: "") }
    var amountText by remember {
        mutableStateOf(
            existingSub?.amount?.let { if (it % 1 == 0.0) it.toInt().toString() else it.toString() }
                ?: catalogItem?.defaultAmountEgp?.toInt()?.toString()
                ?: "12"
        )
    }
    var currency by remember { mutableStateOf(existingSub?.currency ?: "USD") }
    var billingCycle by remember { mutableStateOf(existingSub?.billingCycle ?: "MONTHLY") }
    var selectedAccountId by remember {
        mutableStateOf(existingSub?.accountId ?: accounts.firstOrNull()?.id ?: "")
    }
    var selectedCategory by remember {
        mutableStateOf(existingSub?.category ?: catalogItem?.defaultCategory ?: "entertainment")
    }
    var noteText by remember { mutableStateOf("") }

    // Custom Provider intermediate state
    var customProviderName by remember { mutableStateOf(name) }
    var customProviderDomain by remember { mutableStateOf(domain) }

    fun computeDefaultEndDate(baseMs: Long, cycle: String): Long {
        if (com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.calendarDaysBetween(System.currentTimeMillis(), baseMs) > 0) {
            return baseMs
        }
        return com.oryno.piggy_ledger.service.SubscriptionAutoDebitHelper.calculateNextCycleTimestamp(baseMs, cycle)
    }

    // Start date & End date
    var startDateMs by remember { mutableStateOf(existingSub?.createdAt ?: System.currentTimeMillis()) }
    var hasEditedEndDate by remember { mutableStateOf(existingSub != null) }
    var endDateMs by remember {
        mutableStateOf<Long?>(
            existingSub?.nextRenewalDate ?: computeDefaultEndDate(startDateMs, billingCycle)
        )
    }

    // Trial state
    var hasFreeTrial by remember { mutableStateOf(existingSub?.hasFreeTrial ?: false) }
    var trialType by remember { mutableStateOf("Free") }
    var trialDays by remember { mutableStateOf(if (existingSub?.trialDays ?: 0 > 0) existingSub!!.trialDays else 7) }
    var trialPeriod by remember {
        mutableStateOf(
            when (existingSub?.trialDays) {
                14 -> "2 Weeks"
                30 -> "1 Month"
                90 -> "3 Months"
                null, 0, 7 -> "1 Week"
                else -> "Custom"
            }
        )
    }

    // Reminders state (pre-populated from existingSub + saved multi-lead preferences)
    val initialRenewalLeads = remember(existingSub) {
        if (existingSub != null) {
            com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.getSubscriptionRenewalLeadDays(context, existingSub)
        } else {
            listOf(1)
        }
    }
    var renewalReminderEnabled by remember { mutableStateOf(existingSub?.reminderEnabled ?: true) }
    var firstReminder by remember {
        mutableStateOf(
            initialRenewalLeads.getOrNull(0)?.let {
                com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.daysToReminderOption(it)
            } ?: "1 day before"
        )
    }
    var secondReminder by remember {
        mutableStateOf(
            initialRenewalLeads.getOrNull(1)?.let {
                com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.daysToReminderOption(it)
            } ?: "None"
        )
    }
    var thirdReminder by remember {
        mutableStateOf(
            initialRenewalLeads.getOrNull(2)?.let {
                com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.daysToReminderOption(it)
            } ?: "None"
        )
    }

    val initialTrialLeads = remember(existingSub) {
        if (existingSub != null) {
            com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.getSubscriptionTrialLeadDays(context, existingSub.id)
        } else {
            listOf(7, 3, 1)
        }
    }
    var trialReminderEnabled by remember {
        mutableStateOf(
            if (existingSub != null) {
                com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.isSubscriptionTrialReminderEnabled(context, existingSub.id)
            } else {
                true
            }
        )
    }
    var trialFirstReminder by remember {
        mutableStateOf(
            initialTrialLeads.getOrNull(0)?.let {
                com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.daysToReminderOption(it)
            } ?: "1 week before"
        )
    }
    var trialSecondReminder by remember {
        mutableStateOf(
            initialTrialLeads.getOrNull(1)?.let {
                com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.daysToReminderOption(it)
            } ?: "3 days before"
        )
    }
    var trialThirdReminder by remember {
        mutableStateOf(
            initialTrialLeads.getOrNull(2)?.let {
                com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.daysToReminderOption(it)
            } ?: "1 day before"
        )
    }

    // Modal Sheet states
    var searchQuery by remember { mutableStateOf("") }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showCyclePicker by remember { mutableStateOf(false) }
    var showTrialPeriodPicker by remember { mutableStateOf(false) }
    var activeReminderTarget by remember { mutableStateOf<String?>(null) }

    @Composable
    fun mapReminderToDisplay(key: String): String {
        return when (key) {
            "1 day before" -> stringResource(R.string.sub_remind_1_day)
            "2 days before" -> stringResource(R.string.sub_remind_2_days)
            "3 days before" -> stringResource(R.string.sub_remind_3_days)
            "1 week before" -> stringResource(R.string.sub_remind_1_week)
            "On renewal day" -> stringResource(R.string.sub_due_today)
            "None" -> stringResource(R.string.sub_none)
            else -> key
        }
    }

    BackHandler {
        when (currentSlideStep) {
            3 -> {
                if (existingSub != null) onBackToDashboard()
                else if (customProviderName.isNotBlank() && domain == customProviderDomain) currentSlideStep = 2
                else currentSlideStep = 1
            }
            2 -> currentSlideStep = 1
            else -> onBackToDashboard()
        }
    }

    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0

    // Date Formatters
    val dateFmt = remember { java.text.SimpleDateFormat("d MMM, yyyy", java.util.Locale.getDefault()) }
    val renewalFmt = remember { java.text.SimpleDateFormat("d MMM, yyyy", java.util.Locale.getDefault()) }

    val currentCurrencyOption = subAvailableCurrencies.find { it.code.equals(currency, ignoreCase = true) }
        ?: SubCurrencyOption(currency, currency, currency, currency, "https://flagcdn.com/w80/us.png")

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val spec = remember(maxWidth) { SubResponsiveSpec(maxWidth) }
        val labelFont = spec.sp(15f, min = 12.5f)
        val pillFont = spec.sp(13f, min = 10.5f)
        val sectionTitleFont = spec.sp(15f, min = 12.5f)

        Scaffold(
            containerColor = Color(0xFFF8FAFC),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when (currentSlideStep) {
                                1 -> "Select company"
                                2 -> stringResource(R.string.custom_provider_title)
                                else -> if (existingSub != null) "Edit" else "New"
                            },
                            fontSize = spec.sp(18f, min = 14.5f),
                            fontWeight = FontWeight.Bold,
                            color = NavyDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                when (currentSlideStep) {
                                    3 -> {
                                        if (existingSub != null) onBackToDashboard()
                                        else if (customProviderName.isNotBlank() && domain == customProviderDomain) currentSlideStep = 2
                                        else currentSlideStep = 1
                                    }
                                    2 -> currentSlideStep = 1
                                    else -> onBackToDashboard()
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NavyDark)
                        }
                    },
                    actions = {
                        when (currentSlideStep) {
                            1 -> {
                                IconButton(onClick = {
                                    customProviderName = ""
                                    customProviderDomain = ""
                                    currentSlideStep = 2
                                }) {
                                    Icon(Icons.Default.Add, contentDescription = "Add custom", tint = PinkPrimary)
                                }
                            }
                            2 -> {
                                IconButton(
                                    onClick = {
                                        if (customProviderName.isNotBlank()) {
                                            name = customProviderName.trim()
                                            domain = customProviderDomain.trim()
                                            currentSlideStep = 3
                                        } else {
                                            Toast.makeText(context, context.getString(R.string.enter_custom_provider_name), Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    enabled = customProviderName.isNotBlank()
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next", tint = if (customProviderName.isNotBlank()) PinkPrimary else TextLight)
                                }
                            }
                            3 -> {
                                IconButton(
                                    onClick = {
                                        if (name.isNotBlank() && parsedAmount > 0) {
                                            val renewalLeads = listOf(firstReminder, secondReminder, thirdReminder)
                                                .mapNotNull { com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.parseReminderOptionToDays(it) }
                                                .distinct()
                                            val trialLeads = listOf(trialFirstReminder, trialSecondReminder, trialThirdReminder)
                                                .mapNotNull { com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.parseReminderOptionToDays(it) }
                                                .distinct()
                                            onSaveSubscription(
                                                name,
                                                domain,
                                                parsedAmount,
                                                currency,
                                                billingCycle,
                                                selectedAccountId,
                                                selectedCategory,
                                                hasFreeTrial,
                                                trialDays,
                                                startDateMs,
                                                endDateMs,
                                                renewalReminderEnabled,
                                                renewalLeads,
                                                trialReminderEnabled,
                                                trialLeads
                                            )
                                        } else {
                                            Toast.makeText(context, "Please enter a valid service name and price", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = "Save", tint = PinkPrimary, modifier = Modifier.size(26.dp))
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedContent(
                    targetState = currentSlideStep,
                    transitionSpec = {
                        if (targetState > initialState) {
                            slideInHorizontally(animationSpec = tween(300), initialOffsetX = { it }) + fadeIn() togetherWith
                                    slideOutHorizontally(animationSpec = tween(300), targetOffsetX = { -it }) + fadeOut()
                        } else {
                            slideInHorizontally(animationSpec = tween(300), initialOffsetX = { -it }) + fadeIn() togetherWith
                                    slideOutHorizontally(animationSpec = tween(300), targetOffsetX = { it }) + fadeOut()
                        }
                    },
                    modifier = Modifier
                        .widthIn(max = spec.maxContentWidth)
                        .fillMaxSize(),
                    label = "AddSubSlideTransition"
                ) { step ->
                    when (step) {
                        1 -> {
                            // SLIDE 1: SELECT COMPANY (Searchable Popular Catalog)
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFFF8FAFC))
                                    .padding(horizontal = spec.screenHorizontalPadding)
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                // Search Outlined Bar
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = {
                                        Text(
                                            stringResource(R.string.search_subscriptions_hint),
                                            color = TextLight,
                                            fontSize = spec.sp(14f, min = 12f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextLight) },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.search_clear), tint = TextLight)
                                            }
                                        }
                                    },
                                    textStyle = TextStyle(fontSize = spec.sp(14.5f, min = 12.5f), color = NavyDark),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.White,
                                        unfocusedContainerColor = Color.White,
                                        focusedBorderColor = PinkPrimary,
                                        unfocusedBorderColor = Color(0xFFE2E8F0)
                                    ),
                                    singleLine = true
                                )

                                Spacer(modifier = Modifier.height(spec.sectionSpacing))
                                Text(
                                    text = if (searchQuery.isEmpty()) stringResource(R.string.search_popular) else stringResource(R.string.search_results_short),
                                    fontSize = sectionTitleFont,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(12.dp))

                                val filteredServices = catalogServices.filter {
                                    it.name.contains(searchQuery, ignoreCase = true) ||
                                            it.domain.contains(searchQuery, ignoreCase = true)
                                }

                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 24.dp)
                                ) {
                                    items(filteredServices, key = { it.name + it.domain }) { service ->
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    name = service.name
                                                    domain = service.domain
                                                    amountText = service.defaultAmountEgp.toInt().toString()
                                                    selectedCategory = service.defaultCategory
                                                    currentSlideStep = 3
                                                },
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                            shadowElevation = 1.dp
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = spec.dp(16f, min = 12f), vertical = spec.dp(14f, min = 11f)),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    modifier = Modifier.size(spec.dp(38f, min = 32f)),
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = Color(0xFFF1F5F9)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        AsyncImage(
                                                            model = ImageRequest.Builder(LocalContext.current)
                                                                .data(buildLogoDevUrl(service.domain))
                                                                .crossfade(true)
                                                                .build(),
                                                            contentDescription = service.name,
                                                            modifier = Modifier
                                                                .size(spec.dp(28f, min = 22f))
                                                                .clip(RoundedCornerShape(8.dp))
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(spec.dp(14f, min = 10f)))
                                                Text(
                                                    text = service.name,
                                                    fontSize = labelFont,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = NavyDark,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    Icons.Default.ChevronRight,
                                                    contentDescription = null,
                                                    tint = TextLight,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }

                                    item {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    customProviderName = ""
                                                    customProviderDomain = ""
                                                    currentSlideStep = 2
                                                },
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = spec.dp(16f, min = 12f), vertical = spec.dp(14f, min = 11f)),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    modifier = Modifier.size(spec.dp(38f, min = 32f)),
                                                    shape = CircleShape,
                                                    color = PinkPrimary.copy(alpha = 0.12f)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(Icons.Default.Add, contentDescription = null, tint = PinkPrimary, modifier = Modifier.size(22.dp))
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(spec.dp(14f, min = 10f)))
                                                Text(
                                                    text = "Add custom subscription",
                                                    fontSize = labelFont,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PinkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    Icons.Default.ChevronRight,
                                                    contentDescription = null,
                                                    tint = PinkPrimary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        2 -> {
                            // SLIDE 2: CUSTOM PROVIDER DETAILS (Scrollable & Responsive)
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFFF8FAFC))
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = spec.screenHorizontalPadding)
                            ) {
                                Spacer(modifier = Modifier.height(spec.dp(20f, min = 12f)))

                            // Large Logo Preview Card
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 136.dp, max = 196.dp),
                                shape = RoundedCornerShape(24.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                shadowElevation = 2.dp
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(spec.dp(20f, min = 14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Surface(
                                            modifier = Modifier.size(spec.dp(76f, min = 56f)),
                                            shape = RoundedCornerShape(20.dp),
                                            color = Color(0xFFF1F5F9)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                if (customProviderDomain.isNotBlank()) {
                                                    AsyncImage(
                                                        model = ImageRequest.Builder(LocalContext.current)
                                                            .data(buildLogoDevUrl(customProviderDomain))
                                                            .crossfade(true)
                                                            .build(),
                                                        contentDescription = "Logo Preview",
                                                        modifier = Modifier
                                                            .size(spec.dp(56f, min = 42f))
                                                            .clip(RoundedCornerShape(12.dp))
                                                    )
                                                } else {
                                                    Icon(Icons.Default.Image, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(spec.dp(36f, min = 28f)))
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = if (customProviderName.isNotBlank()) customProviderName else stringResource(R.string.custom_provider_logo_preview),
                                            fontSize = spec.sp(16f, min = 13.5f),
                                            fontWeight = FontWeight.Bold,
                                            color = NavyDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.piggyReplayMask(customProviderName.isNotBlank())
                                        )
                                        if (customProviderDomain.isNotBlank()) {
                                            Text(
                                                text = stringResource(R.string.custom_provider_logo_ready),
                                                fontSize = spec.sp(12f, min = 10f),
                                                color = Color(0xFF10B981),
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(spec.dp(20f, min = 14f)))

                            // Input Fields
                            Text(
                                stringResource(R.string.custom_provider_name_label),
                                fontSize = spec.sp(13f, min = 11f),
                                fontWeight = FontWeight.Bold,
                                color = TextLight,
                                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                            )
                            OutlinedTextField(
                                value = customProviderName,
                                onValueChange = { customProviderName = it },
                                placeholder = {
                                    Text(
                                        stringResource(R.string.custom_provider_name_placeholder),
                                        color = TextLight.copy(alpha = 0.6f),
                                        fontSize = spec.sp(14f, min = 12f)
                                    )
                                },
                                textStyle = TextStyle(fontSize = spec.sp(14.5f, min = 12.5f), color = NavyDark),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .piggyReplayMask()
                                    .piggyAutocaptureIgnore(),
                                shape = RoundedCornerShape(16.dp),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White,
                                    focusedBorderColor = PinkPrimary,
                                    unfocusedBorderColor = Color(0xFFE2E8F0)
                                )
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                stringResource(R.string.custom_provider_domain_label),
                                fontSize = spec.sp(13f, min = 11f),
                                fontWeight = FontWeight.Bold,
                                color = TextLight,
                                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                            )
                            OutlinedTextField(
                                value = customProviderDomain,
                                onValueChange = { customProviderDomain = it },
                                placeholder = {
                                    Text(
                                        stringResource(R.string.custom_provider_domain_placeholder),
                                        color = TextLight.copy(alpha = 0.6f),
                                        fontSize = spec.sp(14f, min = 12f)
                                    )
                                },
                                textStyle = TextStyle(fontSize = spec.sp(14.5f, min = 12.5f), color = NavyDark),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .piggyReplayMask()
                                    .piggyAutocaptureIgnore(),
                                shape = RoundedCornerShape(16.dp),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White,
                                    focusedBorderColor = PinkPrimary,
                                    unfocusedBorderColor = Color(0xFFE2E8F0)
                                )
                            )

                            Text(
                                text = stringResource(R.string.custom_provider_domain_hint),
                                fontSize = spec.sp(11f, min = 9.5f),
                                color = TextLight,
                                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                                lineHeight = spec.sp(16f, min = 13.5f)
                            )

                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                stringResource(R.string.custom_provider_quick_suggestions),
                                fontSize = spec.sp(13f, min = 11f),
                                fontWeight = FontWeight.Bold,
                                color = TextLight,
                                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf(".com", ".ai", ".eg", ".net", ".org", ".co")) { ext ->
                                    Surface(
                                        onClick = {
                                            if (customProviderDomain.isNotBlank() && !customProviderDomain.contains(".")) {
                                                customProviderDomain += ext
                                            } else if (!customProviderDomain.endsWith(ext)) {
                                                val base = if (customProviderDomain.contains(".")) customProviderDomain.substringBeforeLast(".") else customProviderDomain
                                                customProviderDomain = base + ext
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                                    ) {
                                        Text(
                                            ext,
                                            fontSize = spec.sp(13f, min = 11f),
                                            fontWeight = FontWeight.Bold,
                                            color = NavyDark,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            Button(
                                onClick = {
                                    if (customProviderName.isNotBlank()) {
                                        name = customProviderName.trim()
                                        domain = customProviderDomain.trim()
                                        currentSlideStep = 3
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 24.dp)
                                    .heightIn(min = 48.dp, max = 56.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
                                enabled = customProviderName.isNotBlank()
                            ) {
                                Text(
                                    stringResource(R.string.custom_provider_continue_btn),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = spec.sp(15.5f, min = 13f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    3 -> {
                        // SLIDE 3: NEW / EDIT SUBSCRIPTION FORM (5 CARDS LIGHT THEME)
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFFF8FAFC))
                                .padding(horizontal = spec.screenHorizontalPadding),
                            verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing),
                            contentPadding = PaddingValues(top = 12.dp, bottom = 40.dp)
                        ) {
                            // CARD 1: BASIC INFO CARD
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    shadowElevation = 1.dp
                                ) {
                                    Column(modifier = Modifier.padding(spec.dp(16f, min = 12f))) {
                                        // Row 1: Service
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                stringResource(R.string.service_name),
                                                fontSize = labelFont,
                                                fontWeight = FontWeight.Medium,
                                                color = NavyDark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .weight(1f, fill = false)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { currentSlideStep = 1 }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = name.ifBlank { "Custom" },
                                                    fontSize = labelFont,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = NavyDark,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .weight(1f, fill = false)
                                                        .piggyReplayMask(name.isNotBlank())
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Surface(
                                                    modifier = Modifier.size(spec.dp(32f, min = 26f)),
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = Color(0xFFF1F5F9)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        if (domain.isNotBlank()) {
                                                            AsyncImage(
                                                                model = ImageRequest.Builder(LocalContext.current)
                                                                    .data(buildLogoDevUrl(domain))
                                                                    .crossfade(true)
                                                                    .build(),
                                                                contentDescription = name,
                                                                modifier = Modifier
                                                                    .size(spec.dp(24f, min = 20f))
                                                                    .clip(RoundedCornerShape(6.dp))
                                                            )
                                                        } else {
                                                            Icon(
                                                                Icons.Default.Subscriptions,
                                                                contentDescription = null,
                                                                tint = PinkPrimary,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                        // Row 2: Price
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                stringResource(R.string.amount),
                                                fontSize = labelFont,
                                                fontWeight = FontWeight.Medium,
                                                color = NavyDark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                                            )

                                            BasicTextField(
                                                value = amountText,
                                                onValueChange = { amountText = it },
                                                textStyle = TextStyle(
                                                    fontSize = spec.sp(16f, min = 13.5f),
                                                    fontWeight = FontWeight.Bold,
                                                    color = NavyDark,
                                                    textAlign = TextAlign.End
                                                ),
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                modifier = Modifier
                                                    .widthIn(min = 56.dp, max = 96.dp)
                                                    .padding(end = spec.dp(10f, min = 6f))
                                                    .piggyReplayMask()
                                                    .piggyAutocaptureIgnore()
                                            )

                                            // Currency Pill Badge
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .clickable { showCurrencyPicker = true },
                                                shape = RoundedCornerShape(50),
                                                color = PinkPrimary
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(
                                                        horizontal = spec.dp(14f, min = 10f),
                                                        vertical = 6.dp
                                                    ),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    val symbol = subAvailableCurrencies.find { it.code == currency }?.symbol ?: currency
                                                    Text(
                                                        text = "$currency ($symbol)",
                                                        color = Color.White,
                                                        fontSize = pillFont,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }

                                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                        // Row 3: Billing Cycle
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(stringResource(R.string.sub_billing_cycle), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))

                                            val cycleLabel = when (billingCycle.uppercase()) {
                                                "YEARLY" -> stringResource(R.string.sub_cycle_yearly_label)
                                                "WEEKLY" -> stringResource(R.string.sub_cycle_weekly_label)
                                                "QUARTERLY" -> stringResource(R.string.sub_cycle_quarterly_label)
                                                else -> stringResource(R.string.sub_cycle_monthly_label)
                                            }
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .clickable { showCyclePicker = true },
                                                shape = RoundedCornerShape(50),
                                                color = PinkPrimary
                                            ) {
                                                Text(
                                                    text = cycleLabel,
                                                    color = Color.White,
                                                    fontSize = pillFont,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                )
                                            }
                                        }

                                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                        // Row 4: Start Date
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(stringResource(R.string.sub_start_date), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))

                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .clickable {
                                                        val cal = java.util.Calendar.getInstance().apply { timeInMillis = startDateMs }
                                                        android.app.DatePickerDialog(
                                                            context,
                                                            { _, year, month, dayOfMonth ->
                                                                cal.set(year, month, dayOfMonth)
                                                                startDateMs = cal.timeInMillis
                                                                if (!hasEditedEndDate) {
                                                                    endDateMs = computeDefaultEndDate(startDateMs, billingCycle)
                                                                }
                                                            },
                                                            cal.get(java.util.Calendar.YEAR),
                                                            cal.get(java.util.Calendar.MONTH),
                                                            cal.get(java.util.Calendar.DAY_OF_MONTH)
                                                        ).show()
                                                    },
                                                shape = RoundedCornerShape(50),
                                                color = PinkPrimary
                                            ) {
                                                Text(
                                                    text = dateFmt.format(java.util.Date(startDateMs)),
                                                    color = Color.White,
                                                    fontSize = pillFont,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                )
                                            }
                                        }

                                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                        // Row 5: End Date
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                stringResource(R.string.sub_end_date),
                                                fontSize = labelFont,
                                                fontWeight = FontWeight.Medium,
                                                color = NavyDark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                                            )

                                            if (endDateMs != null) {
                                                Text(
                                                    text = "Reset",
                                                    color = PinkPrimary,
                                                    fontSize = pillFont,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier
                                                        .clickable {
                                                            endDateMs = null
                                                            hasEditedEndDate = true
                                                        }
                                                        .padding(horizontal = spec.dp(10f, min = 6f), vertical = 4.dp)
                                                )
                                            }

                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .clickable {
                                                        val cal = java.util.Calendar.getInstance().apply {
                                                            timeInMillis = endDateMs ?: (startDateMs + 30L * 24 * 3600 * 1000)
                                                        }
                                                        android.app.DatePickerDialog(
                                                            context,
                                                            { _, year, month, dayOfMonth ->
                                                                cal.set(year, month, dayOfMonth)
                                                                endDateMs = cal.timeInMillis
                                                                hasEditedEndDate = true
                                                            },
                                                            cal.get(java.util.Calendar.YEAR),
                                                            cal.get(java.util.Calendar.MONTH),
                                                            cal.get(java.util.Calendar.DAY_OF_MONTH)
                                                        ).show()
                                                    },
                                                shape = RoundedCornerShape(50),
                                                color = if (endDateMs != null) PinkPrimary else Color(0xFFE2E8F0)
                                            ) {
                                                Text(
                                                    text = if (endDateMs != null) dateFmt.format(java.util.Date(endDateMs!!)) else "None",
                                                    color = if (endDateMs != null) Color.White else TextLight,
                                                    fontSize = pillFont,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // CARD 2: TRIAL CARD
                            item {
                                Column {
                                    Text(
                                        text = stringResource(R.string.sub_free_trial),
                                        fontSize = sectionTitleFont,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyDark,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                    )

                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        shadowElevation = 1.dp
                                    ) {
                                        @Suppress("UNUSED_VARIABLE")
                                        Column(modifier = Modifier.padding(spec.dp(16f, min = 12f))) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    stringResource(R.string.sub_has_trial),
                                                    fontSize = labelFont,
                                                    fontWeight = FontWeight.Medium,
                                                    color = NavyDark,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                )
                                                Switch(
                                                    checked = hasFreeTrial,
                                                    onCheckedChange = { hasFreeTrial = it },
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = Color.White,
                                                        checkedTrackColor = PinkPrimary
                                                    )
                                                )
                                            }

                                            if (hasFreeTrial) {
                                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(stringResource(R.string.sub_trial_type), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                                    Surface(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .clickable { trialType = if (trialType == "Free") "Paid" else "Free" },
                                                        shape = RoundedCornerShape(50),
                                                        color = PinkPrimary
                                                    ) {
                                                        Text(
                                                            text = if (trialType == "Free") stringResource(R.string.sub_trial_free) else trialType,
                                                            color = Color.White,
                                                            fontSize = pillFont,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = spec.dp(18f, min = 12f), vertical = 6.dp)
                                                        )
                                                    }
                                                }

                                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(stringResource(R.string.sub_trial_period), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                                    Surface(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .clickable { showTrialPeriodPicker = true },
                                                        shape = RoundedCornerShape(50),
                                                        color = PinkPrimary
                                                    ) {
                                                        val periodDisplay = when (trialPeriod) {
                                                            "1 Week" -> stringResource(R.string.sub_period_1_week)
                                                            "2 Weeks" -> stringResource(R.string.sub_period_2_weeks)
                                                            "1 Month" -> stringResource(R.string.sub_period_1_month)
                                                            "3 Months" -> stringResource(R.string.sub_period_3_months)
                                                            "Custom" -> stringResource(R.string.sub_trial_days_format, trialDays)
                                                            else -> trialPeriod
                                                        }
                                                        Text(
                                                            text = periodDisplay,
                                                            color = Color.White,
                                                            fontSize = pillFont,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                        )
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(14.dp))

                                                val renewalCal = java.util.Calendar.getInstance().apply {
                                                    timeInMillis = startDateMs + (trialDays.toLong() * 24 * 3600 * 1000)
                                                }
                                                Text(
                                                    text = stringResource(R.string.sub_first_charge_on, renewalFmt.format(renewalCal.time)),
                                                    fontSize = spec.sp(13.5f, min = 11f),
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFF64748B),
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // CARD 3: MORE DETAILS CARD
                            item {
                                Column {
                                    Text(
                                        text = stringResource(R.string.general_info),
                                        fontSize = sectionTitleFont,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyDark,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                    )

                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        shadowElevation = 1.dp
                                    ) {
                                        Column(modifier = Modifier.padding(spec.dp(16f, min = 12f))) {
                                            // Category Row
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(stringResource(R.string.sub_category), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                                Surface(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .clickable { showCategoryPicker = true },
                                                    shape = RoundedCornerShape(50),
                                                    color = PinkPrimary
                                                ) {
                                                    val catLabel = when (selectedCategory.lowercase().replace("cat_", "")) {
                                                        "entertainment" -> stringResource(R.string.cat_entertainment)
                                                        "shopping" -> stringResource(R.string.cat_shopping)
                                                        "work", "business" -> stringResource(R.string.cat_business)
                                                        "education" -> stringResource(R.string.cat_education)
                                                        "health" -> stringResource(R.string.cat_health)
                                                        "music" -> stringResource(R.string.cat_music)
                                                        else -> stringResource(R.string.cat_subscriptions)
                                                    }
                                                    Text(
                                                        text = catLabel,
                                                        color = Color.White,
                                                        fontSize = pillFont,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                    )
                                                }
                                            }

                                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                            // Payment Method Row
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(stringResource(R.string.sub_payment_methods), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                                val selectedAccount = accounts.find { it.id == selectedAccountId }
                                                Surface(
                                                    modifier = Modifier
                                                        .weight(1f, fill = false)
                                                        .clip(RoundedCornerShape(50))
                                                        .clickable { showAccountPicker = true },
                                                    shape = RoundedCornerShape(50),
                                                    color = PinkPrimary
                                                ) {
                                                    Text(
                                                        text = selectedAccount?.name ?: stringResource(R.string.sub_none),
                                                        color = Color.White,
                                                        fontSize = pillFont,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier
                                                            .padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                            .piggyReplayMask(selectedAccount != null)
                                                    )
                                                }
                                            }

                                            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                            // Note Field
                                            Text(stringResource(R.string.payment_note), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            BasicTextField(
                                                value = noteText,
                                                onValueChange = { noteText = it },
                                                textStyle = TextStyle(fontSize = spec.sp(14f, min = 12f), color = NavyDark),
                                                decorationBox = { innerTextField ->
                                                    Box {
                                                        if (noteText.isEmpty()) {
                                                            Text(stringResource(R.string.add_note_placeholder), color = TextLight, fontSize = spec.sp(14f, min = 12f))
                                                        }
                                                        innerTextField()
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp)
                                                    .piggyReplayMask()
                                                    .piggyAutocaptureIgnore()
                                            )
                                        }
                                    }
                                }
                            }

                            // CARD 4: NOTIFICATIONS CARD
                            item {
                                Column {
                                    Text(
                                        text = stringResource(R.string.sub_reminders_section),
                                        fontSize = sectionTitleFont,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyDark,
                                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                    )

                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        shadowElevation = 1.dp
                                    ) {
                                        Column(modifier = Modifier.padding(spec.dp(16f, min = 12f))) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    stringResource(R.string.sub_renewal_reminder),
                                                    fontSize = labelFont,
                                                    fontWeight = FontWeight.Medium,
                                                    color = NavyDark,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                )
                                                Switch(
                                                    checked = renewalReminderEnabled,
                                                    onCheckedChange = { renewalReminderEnabled = it },
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = Color.White,
                                                        checkedTrackColor = PinkPrimary
                                                    )
                                                )
                                            }

                                            if (renewalReminderEnabled) {
                                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(stringResource(R.string.sub_first_reminder), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                                    Surface(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .clickable { activeReminderTarget = "first" },
                                                        shape = RoundedCornerShape(50),
                                                        color = PinkPrimary
                                                    ) {
                                                        Text(
                                                            text = mapReminderToDisplay(firstReminder),
                                                            color = Color.White,
                                                            fontSize = pillFont,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                        )
                                                    }
                                                }

                                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(stringResource(R.string.sub_second_reminder), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                                    Surface(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .clickable { activeReminderTarget = "second" },
                                                        shape = RoundedCornerShape(50),
                                                        color = PinkPrimary
                                                    ) {
                                                        Text(
                                                            text = mapReminderToDisplay(secondReminder),
                                                            color = Color.White,
                                                            fontSize = pillFont,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                        )
                                                    }
                                                }

                                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(stringResource(R.string.sub_third_reminder), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                                    Surface(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .clickable { activeReminderTarget = "third" },
                                                        shape = RoundedCornerShape(50),
                                                        color = PinkPrimary
                                                    ) {
                                                        Text(
                                                            text = mapReminderToDisplay(thirdReminder),
                                                            color = Color.White,
                                                            fontSize = pillFont,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // CARD 5: TRIAL ENDING REMINDER CARD (Only if Trial Enabled)
                            if (hasFreeTrial) {
                                item {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(20.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                        shadowElevation = 1.dp
                                    ) {
                                        Column(modifier = Modifier.padding(spec.dp(16f, min = 12f))) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    stringResource(R.string.sub_trial_ending_reminder),
                                                    fontSize = labelFont,
                                                    fontWeight = FontWeight.Medium,
                                                    color = NavyDark,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                )
                                                Switch(
                                                    checked = trialReminderEnabled,
                                                    onCheckedChange = { trialReminderEnabled = it },
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = Color.White,
                                                        checkedTrackColor = PinkPrimary
                                                    )
                                                )
                                            }

                                            if (trialReminderEnabled) {
                                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(stringResource(R.string.sub_first_reminder), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                                    Surface(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .clickable { activeReminderTarget = "trialFirst" },
                                                        shape = RoundedCornerShape(50),
                                                        color = PinkPrimary
                                                    ) {
                                                        Text(
                                                            text = mapReminderToDisplay(trialFirstReminder),
                                                            color = Color.White,
                                                            fontSize = pillFont,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                        )
                                                    }
                                                }

                                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(stringResource(R.string.sub_second_reminder), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                                    Surface(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .clickable { activeReminderTarget = "trialSecond" },
                                                        shape = RoundedCornerShape(50),
                                                        color = PinkPrimary
                                                    ) {
                                                        Text(
                                                            text = mapReminderToDisplay(trialSecondReminder),
                                                            color = Color.White,
                                                            fontSize = pillFont,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                        )
                                                    }
                                                }

                                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(stringResource(R.string.sub_third_reminder), fontSize = labelFont, fontWeight = FontWeight.Medium, color = NavyDark, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                                    Surface(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(50))
                                                            .clickable { activeReminderTarget = "trialThird" },
                                                        shape = RoundedCornerShape(50),
                                                        color = PinkPrimary
                                                    ) {
                                                        Text(
                                                            text = mapReminderToDisplay(trialThirdReminder),
                                                            color = Color.White,
                                                            fontSize = pillFont,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = spec.dp(16f, min = 11f), vertical = 6.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // MODAL BOTTOM SHEETS FOR PICKERS
        if (showCategoryPicker) {
            ModalBottomSheet(
                onDismissRequest = { showCategoryPicker = false },
                containerColor = Color.White
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(modifier = Modifier.widthIn(max = spec.maxSheetWidth).fillMaxWidth().padding(spec.cardPadding).padding(bottom = 24.dp)) {
                        Text(stringResource(R.string.select_category), fontSize = spec.sp(18f, min = 15f), fontWeight = FontWeight.Black, color = NavyDark)
                        Spacer(modifier = Modifier.height(16.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(listOf("entertainment", "music", "work", "utilities", "education", "shopping", "games", "health", "other")) { cat ->
                                val categoryResId = when(cat) {
                                    "entertainment" -> R.string.cat_entertainment
                                    "music" -> R.string.cat_music
                                    "work" -> R.string.cat_business
                                    "education" -> R.string.cat_education
                                    "shopping" -> R.string.cat_shopping
                                    "health" -> R.string.cat_health
                                    else -> R.string.cat_subscriptions
                                }
                                BottomSheetOptionCard(
                                    title = stringResource(categoryResId),
                                    isSelected = selectedCategory.equals(cat, ignoreCase = true),
                                    spec = spec,
                                    leadingContent = {
                                        Icon(
                                            imageVector = when(cat) {
                                                "entertainment" -> Icons.Default.Movie
                                                "music" -> Icons.Default.MusicNote
                                                "work" -> Icons.Default.Work
                                                "utilities" -> Icons.Default.Bolt
                                                "education" -> Icons.Default.School
                                                "shopping" -> Icons.Default.ShoppingBag
                                                "games" -> Icons.Default.SportsEsports
                                                "health" -> Icons.Default.Favorite
                                                else -> Icons.Default.Category
                                            },
                                            contentDescription = null,
                                            tint = if (selectedCategory.equals(cat, ignoreCase = true)) PinkPrimary else NavyDark,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    onClick = {
                                        selectedCategory = cat
                                        showCategoryPicker = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showAccountPicker) {
            ModalBottomSheet(
                onDismissRequest = { showAccountPicker = false },
                containerColor = Color.White
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(modifier = Modifier.widthIn(max = spec.maxSheetWidth).fillMaxWidth().padding(spec.cardPadding).padding(bottom = 24.dp)) {
                        Text(stringResource(R.string.select_payment_account), fontSize = spec.sp(18f, min = 15f), fontWeight = FontWeight.Black, color = NavyDark)
                        Spacer(modifier = Modifier.height(16.dp))
                        if (accounts.isEmpty()) {
                            Text(stringResource(R.string.no_accounts_added), color = TextLight, fontSize = spec.sp(14f, min = 12f))
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(accounts) { acc ->
                                    BottomSheetOptionCard(
                                        title = acc.name,
                                        subtitle = "${formatSubAmount(acc.current_balance)} ${acc.currency}",
                                        isSelected = selectedAccountId == acc.id,
                                        spec = spec,
                                        maskTitle = true,
                                        maskSubtitle = true,
                                        leadingContent = {
                                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = PinkPrimary, modifier = Modifier.size(20.dp))
                                        },
                                        onClick = {
                                            selectedAccountId = acc.id
                                            showAccountPicker = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showCurrencyPicker) {
            ModalBottomSheet(
                onDismissRequest = { showCurrencyPicker = false },
                containerColor = Color.White
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(modifier = Modifier.widthIn(max = spec.maxSheetWidth).fillMaxWidth().padding(spec.cardPadding).padding(bottom = 24.dp)) {
                        Text(stringResource(R.string.select_currency), fontSize = spec.sp(18f, min = 15f), fontWeight = FontWeight.Black, color = NavyDark)
                        Spacer(modifier = Modifier.height(16.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(subAvailableCurrencies) { opt ->
                                BottomSheetOptionCard(
                                    title = "${opt.code} (${opt.symbol})",
                                    subtitle = if (Locale.getDefault().language == "ar") opt.nameAr else opt.nameEn,
                                    isSelected = currency == opt.code,
                                    spec = spec,
                                    leadingContent = {
                                        AsyncImage(
                                            model = opt.flagUrl,
                                            contentDescription = null,
                                            modifier = Modifier.size(26.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                    },
                                    onClick = {
                                        currency = opt.code
                                        showCurrencyPicker = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showCyclePicker) {
            ModalBottomSheet(
                onDismissRequest = { showCyclePicker = false },
                containerColor = Color.White
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(modifier = Modifier.widthIn(max = spec.maxSheetWidth).fillMaxWidth().padding(spec.cardPadding).padding(bottom = 24.dp)) {
                        Text(stringResource(R.string.select_billing_cycle), fontSize = spec.sp(18f, min = 15f), fontWeight = FontWeight.Black, color = NavyDark)
                        Spacer(modifier = Modifier.height(16.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val cycles = listOf(
                                Triple("MONTHLY", R.string.sub_cycle_monthly_label, Icons.Default.CalendarMonth),
                                Triple("YEARLY", R.string.sub_cycle_yearly_label, Icons.Default.Event),
                                Triple("WEEKLY", R.string.sub_cycle_weekly_label, Icons.Default.ViewWeek),
                                Triple("QUARTERLY", R.string.sub_cycle_quarterly_label, Icons.Default.Layers)
                            )
                            items(cycles) { (code, resId, icon) ->
                                BottomSheetOptionCard(
                                    title = stringResource(resId),
                                    isSelected = billingCycle == code,
                                    spec = spec,
                                    leadingContent = {
                                        Icon(icon, contentDescription = null, tint = PinkPrimary, modifier = Modifier.size(20.dp))
                                    },
                                    onClick = {
                                        billingCycle = code
                                        if (!hasEditedEndDate) {
                                            endDateMs = computeDefaultEndDate(startDateMs, code)
                                        }
                                        showCyclePicker = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showTrialPeriodPicker) {
            var isEditingCustomDays by remember { mutableStateOf(trialPeriod == "Custom") }
            var customDaysInput by remember { mutableStateOf(trialDays.toString()) }
            var customDaysError by remember { mutableStateOf(false) }

            ModalBottomSheet(
                onDismissRequest = { showTrialPeriodPicker = false },
                containerColor = Color.White
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(modifier = Modifier.widthIn(max = spec.maxSheetWidth).fillMaxWidth().padding(spec.cardPadding).padding(bottom = 24.dp)) {
                        Text(stringResource(R.string.select_trial_period), fontSize = spec.sp(18f, min = 15f), fontWeight = FontWeight.Black, color = NavyDark)
                        Spacer(modifier = Modifier.height(16.dp))
                        val trialOptions = listOf(
                            Triple("1 Week", 7, Icons.Default.Timer),
                            Triple("2 Weeks", 14, Icons.Default.Timer),
                            Triple("1 Month", 30, Icons.Default.Update),
                            Triple("3 Months", 90, Icons.Default.CalendarMonth),
                            Triple("Custom", trialDays, Icons.Default.Edit)
                        )
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(trialOptions) { (label, days, icon) ->
                                val displayLabel = when (label) {
                                    "1 Week" -> stringResource(R.string.sub_period_1_week)
                                    "2 Weeks" -> stringResource(R.string.sub_period_2_weeks)
                                    "1 Month" -> stringResource(R.string.sub_period_1_month)
                                    "3 Months" -> stringResource(R.string.sub_period_3_months)
                                    "Custom" -> stringResource(R.string.custom_category)
                                    else -> label
                                }
                                BottomSheetOptionCard(
                                    title = displayLabel,
                                    isSelected = trialPeriod == label || (label == "Custom" && isEditingCustomDays),
                                    spec = spec,
                                    leadingContent = {
                                        Icon(icon, contentDescription = null, tint = PinkPrimary, modifier = Modifier.size(20.dp))
                                    },
                                    onClick = {
                                        if (label == "Custom") {
                                            isEditingCustomDays = true
                                            customDaysError = false
                                        } else {
                                            trialPeriod = label
                                            trialDays = days
                                            showTrialPeriodPicker = false
                                        }
                                    }
                                )
                            }
                            if (isEditingCustomDays) {
                                item {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = customDaysInput,
                                            onValueChange = { input ->
                                                customDaysInput = input.filter { it.isDigit() }.take(4)
                                                customDaysError = false
                                            },
                                            label = { Text(stringResource(R.string.sub_trial_custom_days_label)) },
                                            placeholder = { Text(stringResource(R.string.sub_trial_custom_days_hint)) },
                                            isError = customDaysError,
                                            supportingText = if (customDaysError) {
                                                { Text(stringResource(R.string.sub_invalid_trial_days)) }
                                            } else null,
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                val parsedDays = customDaysInput.toIntOrNull()
                                                if (parsedDays != null && parsedDays in 1..3650) {
                                                    trialPeriod = "Custom"
                                                    trialDays = parsedDays
                                                    showTrialPeriodPicker = false
                                                } else {
                                                    customDaysError = true
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(stringResource(R.string.sub_apply), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeReminderTarget != null) {
            ModalBottomSheet(
                onDismissRequest = { activeReminderTarget = null },
                containerColor = Color.White
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(modifier = Modifier.widthIn(max = spec.maxSheetWidth).fillMaxWidth().padding(spec.cardPadding).padding(bottom = 24.dp)) {
                        Text(stringResource(R.string.select_reminder_time), fontSize = spec.sp(18f, min = 15f), fontWeight = FontWeight.Black, color = NavyDark)
                        Spacer(modifier = Modifier.height(16.dp))
                        val reminderOpts = listOf("1 day before", "2 days before", "3 days before", "1 week before", "On renewal day", "None")
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(reminderOpts) { opt ->
                                val isSelected = when (activeReminderTarget) {
                                    "first" -> firstReminder == opt
                                    "second" -> secondReminder == opt
                                    "third" -> thirdReminder == opt
                                    "trialFirst" -> trialFirstReminder == opt
                                    "trialSecond" -> trialSecondReminder == opt
                                    "trialThird" -> trialThirdReminder == opt
                                    else -> false
                                }
                                BottomSheetOptionCard(
                                    title = mapReminderToDisplay(opt),
                                    isSelected = isSelected,
                                    spec = spec,
                                    leadingContent = {
                                        Icon(Icons.Default.Notifications, contentDescription = null, tint = if (isSelected) PinkPrimary else TextLight, modifier = Modifier.size(20.dp))
                                    },
                                    onClick = {
                                        when (activeReminderTarget) {
                                            "first" -> firstReminder = opt
                                            "second" -> secondReminder = opt
                                            "third" -> thirdReminder = opt
                                            "trialFirst" -> trialFirstReminder = opt
                                            "trialSecond" -> trialSecondReminder = opt
                                            "trialThird" -> trialThirdReminder = opt
                                        }
                                        activeReminderTarget = null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PayNowConfirmationBottomSheet(
    subscription: SubscriptionEntity,
    accounts: List<Account>,
    spec: SubResponsiveSpec,
    isSubmitting: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmPay: (accountId: String) -> Unit
) {
    var chosenAccountId by remember {
        mutableStateOf(
            if (subscription.accountId.isNotBlank()) subscription.accountId
            else accounts.firstOrNull()?.id ?: ""
        )
    }

    val chosenAccount = accounts.find { it.id == chosenAccountId }
    val convertedAmount = if (chosenAccount != null) {
        CurrencyConverter.convert(
            amount = subscription.amount,
            fromCurrency = subscription.currency,
            toCurrency = chosenAccount.currency
        )
    } else {
        subscription.amount
    }
    val fxUnavailable = chosenAccount != null && convertedAmount == null
    val prospectiveBalance = if (convertedAmount != null) {
        (chosenAccount?.current_balance ?: 0.0) - convertedAmount
    } else {
        chosenAccount?.current_balance ?: 0.0
    }
    val isInsufficient = !fxUnavailable && prospectiveBalance < 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = spec.maxSheetWidth)
                    .fillMaxWidth()
                    .padding(horizontal = spec.dp(24f, min = 16f))
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(spec.dp(60f, min = 48f))
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFF1F5F9)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!subscription.logoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(subscription.logoUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = subscription.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(spec.dp(42f, min = 34f))
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Text(
                            text = subscription.name.take(1).uppercase(),
                            fontWeight = FontWeight.Black,
                            color = PinkPrimary,
                            fontSize = spec.sp(24f, min = 19f)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = subscription.name,
                        fontSize = spec.sp(18f, min = 15f),
                        fontWeight = FontWeight.Bold,
                        color = NavyDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask()
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${formatSubAmount(subscription.amount)} ${subscription.currency}",
                        fontSize = spec.sp(24f, min = 19f),
                        fontWeight = FontWeight.Black,
                        color = PinkPrimary,
                        maxLines = 1,
                        modifier = Modifier.piggyReplayMask()
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Column(modifier = Modifier.padding(spec.dp(16f, min = 12f))) {
                        Text(
                            stringResource(R.string.sub_paying_from),
                            fontSize = spec.sp(12f, min = 10.5f),
                            fontWeight = FontWeight.SemiBold,
                            color = TextLight
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        if (accounts.isNotEmpty()) {
                            accounts.forEach { acc ->
                                val isSelected = acc.id == chosenAccountId
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { chosenAccountId = acc.id }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { chosenAccountId = acc.id },
                                        colors = RadioButtonDefaults.colors(selectedColor = PinkPrimary)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = acc.name,
                                            fontSize = spec.sp(13.5f, min = 11.5f),
                                            fontWeight = FontWeight.Bold,
                                            color = NavyDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.piggyReplayMask()
                                        )
                                        Text(
                                            text = "Current: ${formatSubAmount(acc.current_balance)} ${acc.currency}",
                                            fontSize = spec.sp(11.5f, min = 10f),
                                            color = TextLight,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.piggyReplayMask()
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                stringResource(R.string.sub_no_wallet_linked),
                                color = Color(0xFFDC2626),
                                fontSize = spec.sp(13f, min = 11f)
                            )
                        }

                        if (chosenAccount != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.sub_balance_after),
                                    fontSize = spec.sp(12.5f, min = 10.5f),
                                    fontWeight = FontWeight.SemiBold,
                                    color = NavyDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = "${formatSubAmount(prospectiveBalance)} ${chosenAccount.currency}",
                                    fontSize = spec.sp(13f, min = 11f),
                                    fontWeight = FontWeight.Bold,
                                    color = if (isInsufficient) Color(0xFFDC2626) else Color(0xFF059669),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.piggyReplayMask()
                                )
                            }
                            if (fxUnavailable) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(
                                        R.string.fx_rate_unavailable,
                                        subscription.currency,
                                        chosenAccount.currency
                                    ),
                                    fontSize = spec.sp(11f, min = 9.5f),
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626)
                                )
                            } else if (isInsufficient) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.sub_insufficient_balance),
                                    fontSize = spec.sp(11f, min = 9.5f),
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626)
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { onConfirmPay(chosenAccountId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sub_confirm_pay_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
                    enabled = chosenAccountId.isNotBlank() && !isSubmitting && !fxUnavailable
                ) {
                    Text(
                        text = stringResource(R.string.sub_confirm_payment),
                        fontWeight = FontWeight.Bold,
                        fontSize = spec.sp(15f, min = 13f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private const val BUBBLE_MIN_SPEED = 0.65f
private const val BUBBLE_MAX_SPEED = 14.0f
private const val BUBBLE_DAMPING = 0.985f
private const val BUBBLE_RESTITUTION = 0.9f
private const val BUBBLE_COLLISION_PASSES = 6

private class BubbleBody(
    val subscription: SubscriptionEntity,
    val radiusDp: Float,
    val radiusPx: Float,
    val mass: Float,
    val fallbackColor: Color,
    initX: Float,
    initY: Float,
    var vx: Float,
    var vy: Float
) {
    var x by mutableFloatStateOf(initX)
    var y by mutableFloatStateOf(initY)
    var isDragging by mutableStateOf(false)
}

private fun resolveBubbleFallbackColor(name: String): Color {
    val clean = name.trim().lowercase(Locale.ROOT)
    return when {
        clean.contains("adobe") -> Color(0xFFFF3B30)
        clean.contains("netflix") -> Color(0xFFE50914)
        clean.contains("chatgpt") || clean.contains("openai") -> Color(0xFF10A37F)
        clean.contains("apple") -> Color(0xFF1D1D1F)
        clean.contains("youtube") -> Color(0xFFFF2D55)
        clean.contains("spotify") -> Color(0xFF1DB954)
        clean.contains("icloud") -> Color(0xFF007AFF)
        clean.contains("notion") -> Color(0xFF2F3437)
        clean.contains("prime") || clean.contains("amazon") -> Color(0xFF00A8E1)
        clean.contains("playstation") -> Color(0xFF003791)
        clean.contains("duolingo") -> Color(0xFF58CC02)
        clean.contains("xbox") -> Color(0xFF107C10)
        else -> {
            val palette = listOf(
                Color(0xFFFF3B30),
                Color(0xFFE50914),
                Color(0xFF10A37F),
                Color(0xFF1D1D1F),
                Color(0xFFFF2D55),
                Color(0xFF1DB954),
                Color(0xFF007AFF),
                Color(0xFF2F3437),
                Color(0xFF00A8E1),
                Color(0xFF003791),
                Color(0xFF58CC02),
                Color(0xFF107C10)
            )
            val idx = ((clean.hashCode() % palette.size) + palette.size) % palette.size
            palette[idx]
        }
    }
}

private fun computeBubbleRadiusDp(
    price: Double,
    minPrice: Double,
    maxPrice: Double,
    minDimDp: Float
): Float {
    val denom = (maxPrice - minPrice).let { if (it == 0.0) 1.0 else it }
    val t = ((price - minPrice) / denom).coerceIn(0.0, 1.0)
    val minR = max(30f, minDimDp * 0.055f)
    val maxR = max(58f, minDimDp * 0.105f)
    return (minR + sqrt(t).toFloat() * (maxR - minR)).roundToInt().toFloat()
}

private fun enforceBubbleWalls(
    node: BubbleBody,
    stageWidth: Float,
    stageHeight: Float
) {
    if (stageWidth <= 0f || stageHeight <= 0f) return
    if (node.x - node.radiusPx < 0f) {
        node.x = node.radiusPx
        if (!node.isDragging) node.vx = abs(node.vx)
    } else if (node.x + node.radiusPx > stageWidth) {
        node.x = (stageWidth - node.radiusPx).coerceAtLeast(node.radiusPx)
        if (!node.isDragging) node.vx = -abs(node.vx)
    }

    if (node.y - node.radiusPx < 0f) {
        node.y = node.radiusPx
        if (!node.isDragging) node.vy = abs(node.vy)
    } else if (node.y + node.radiusPx > stageHeight) {
        node.y = (stageHeight - node.radiusPx).coerceAtLeast(node.radiusPx)
        if (!node.isDragging) node.vy = -abs(node.vy)
    }
}

private fun resolveAllBubbleCollisions(
    nodes: List<BubbleBody>,
    stageWidth: Float,
    stageHeight: Float,
    applyVelocityImpulse: Boolean
) {
    val count = nodes.size
    for (pass in 0 until BUBBLE_COLLISION_PASSES) {
        for (i in 0 until count) {
            val a = nodes[i]
            for (j in i + 1 until count) {
                val b = nodes[j]
                var dx = b.x - a.x
                var dy = b.y - a.y
                var dist = hypot(dx, dy)
                val minDist = a.radiusPx + b.radiusPx

                if (dist < minDist) {
                    if (dist < 0.0001f) {
                        dx = 1f
                        dy = 0f
                        dist = 1f
                    }

                    val nx = dx / dist
                    val ny = dy / dist
                    val overlap = minDist - dist

                    // Step A: Positional Separation (respects grabbed bubble)
                    if (a.isDragging && !b.isDragging) {
                        b.x += nx * overlap
                        b.y += ny * overlap
                        // If neighbor is pinned against a wall, push dragged bubble back
                        enforceBubbleWalls(b, stageWidth, stageHeight)
                        val newDx = b.x - a.x
                        val newDy = b.y - a.y
                        val newDist = hypot(newDx, newDy)
                        if (newDist < minDist && newDist > 0.0001f) {
                            val rem = minDist - newDist
                            a.x -= (newDx / newDist) * rem
                            a.y -= (newDy / newDist) * rem
                        }
                    } else if (b.isDragging && !a.isDragging) {
                        a.x -= nx * overlap
                        a.y -= ny * overlap
                        enforceBubbleWalls(a, stageWidth, stageHeight)
                        val newDx = b.x - a.x
                        val newDy = b.y - a.y
                        val newDist = hypot(newDx, newDy)
                        if (newDist < minDist && newDist > 0.0001f) {
                            val rem = minDist - newDist
                            b.x += (newDx / newDist) * rem
                            b.y += (newDy / newDist) * rem
                        }
                    } else {
                        val half = overlap * 0.5f
                        a.x -= nx * half
                        a.y -= ny * half
                        b.x += nx * half
                        b.y += ny * half
                    }

                    // Step B: Mass-weighted elastic bounce on the first pass
                    if (applyVelocityImpulse && pass == 0) {
                        val rvx = b.vx - a.vx
                        val rvy = b.vy - a.vy
                        val velAlongNormal = rvx * nx + rvy * ny

                        if (velAlongNormal < 0f) {
                            val invMassA = if (a.isDragging) 0f else 1f / a.mass
                            val invMassB = if (b.isDragging) 0f else 1f / b.mass
                            val invMassSum = invMassA + invMassB

                            if (invMassSum > 0f) {
                                val impulse = -(1f + BUBBLE_RESTITUTION) * velAlongNormal / invMassSum
                                val impulseX = impulse * nx
                                val impulseY = impulse * ny

                                if (!a.isDragging) {
                                    a.vx -= impulseX * invMassA
                                    a.vy -= impulseY * invMassA
                                }
                                if (!b.isDragging) {
                                    b.vx += impulseX * invMassB
                                    b.vy += impulseY * invMassB
                                }
                            }
                        }
                    }
                }
            }
            enforceBubbleWalls(a, stageWidth, stageHeight)
        }
    }
}

@Composable
private fun PhysicsBubbleDashboard(
    subscriptions: List<SubscriptionEntity>,
    spec: SubResponsiveSpec,
    onSubscriptionClick: (SubscriptionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val densityPx = density.density

    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }

    val boardHeight = remember(spec.availableWidth) {
        (spec.availableWidth * 1.12f).coerceIn(340.dp, 500.dp)
    }

    var draggedBubbleId by remember { mutableStateOf<String?>(null) }
    var topBubbleId by remember { mutableStateOf<String?>(null) }

    val subSignature = remember(subscriptions) {
        subscriptions.joinToString("|") { "${it.id}:${it.amount}:${it.logoUrl.orEmpty()}:${it.name}" }
    }
    val hasDimensions = containerWidthPx > 0f && containerHeightPx > 0f

    val bubbles = remember(subSignature, hasDimensions, densityPx) {
        if (!hasDimensions || subscriptions.isEmpty()) {
            mutableStateListOf<BubbleBody>()
        } else {
            val widthDp = containerWidthPx / densityPx
            val heightDp = containerHeightPx / densityPx
            val minDimDp = min(widthDp, heightDp)
            val minPrice = subscriptions.minOf { it.amount }
            val maxPrice = subscriptions.maxOf { it.amount }

            val pad12 = 12f * densityPx
            val pad24 = 24f * densityPx
            val gap6 = 6f * densityPx
            val minSpan10 = 10f * densityPx

            val nodes = mutableStateListOf<BubbleBody>()
            subscriptions.forEach { sub ->
                val rDp = computeBubbleRadiusDp(sub.amount, minPrice, maxPrice, minDimDp)
                val rPx = rDp * densityPx
                val mass = rPx * rPx

                var x = containerWidthPx / 2f
                var y = containerHeightPx / 2f

                // Find a non-overlapping initial spawn coordinate (up to 250 attempts)
                for (attempt in 0 until 250) {
                    val spanX = max(minSpan10, containerWidthPx - 2f * rPx - pad24)
                    val spanY = max(minSpan10, containerHeightPx - 2f * rPx - pad24)
                    val candidateX = (rPx + pad12 + Random.nextFloat() * spanX)
                        .coerceIn(rPx, max(rPx, containerWidthPx - rPx))
                    val candidateY = (rPx + pad12 + Random.nextFloat() * spanY)
                        .coerceIn(rPx, max(rPx, containerHeightPx - rPx))

                    var overlaps = false
                    for (j in 0 until nodes.size) {
                        val other = nodes[j]
                        if (hypot(candidateX - other.x, candidateY - other.y) < rPx + other.radiusPx + gap6) {
                            overlaps = true
                            break
                        }
                    }
                    if (!overlaps || attempt == 249) {
                        x = candidateX
                        y = candidateY
                        break
                    }
                }

                // Random non-zero screensaver velocity
                val angle = Random.nextFloat() * 2f * Math.PI.toFloat()
                val speed = (BUBBLE_MIN_SPEED + Random.nextFloat() * 0.55f) * densityPx
                var vx = cos(angle) * speed
                var vy = sin(angle) * speed
                if (abs(vx) < 0.15f * densityPx) vx = (if (vx >= 0f) 1f else -1f) * 0.35f * densityPx
                if (abs(vy) < 0.15f * densityPx) vy = (if (vy >= 0f) 1f else -1f) * 0.35f * densityPx

                nodes.add(
                    BubbleBody(
                        subscription = sub,
                        radiusDp = rDp,
                        radiusPx = rPx,
                        mass = mass,
                        fallbackColor = resolveBubbleFallbackColor(sub.name),
                        initX = x,
                        initY = y,
                        vx = vx,
                        vy = vy
                    )
                )
            }
            nodes
        }
    }

    LaunchedEffect(bubbles, containerWidthPx, containerHeightPx) {
        if (containerWidthPx <= 0f || containerHeightPx <= 0f || bubbles.isEmpty()) return@LaunchedEffect
        bubbles.forEach { enforceBubbleWalls(it, containerWidthPx, containerHeightPx) }
        resolveAllBubbleCollisions(bubbles, containerWidthPx, containerHeightPx, applyVelocityImpulse = false)
    }

    LaunchedEffect(subSignature, hasDimensions) {
        if (!hasDimensions || bubbles.isEmpty()) return@LaunchedEffect
        var lastNanos = System.nanoTime()

        val minSpeedPx = BUBBLE_MIN_SPEED * densityPx

        while (isActive) {
            withFrameNanos { currentNanos ->
                val dtNanos = (currentNanos - lastNanos).coerceAtLeast(1_000_000L)
                lastNanos = currentNanos
                val frameScale = (dtNanos / 16_666_667f).coerceIn(0.25f, 2.0f)

                for (i in 0 until bubbles.size) {
                    val n = bubbles[i]
                    if (n.isDragging) continue

                    // Gentle damping for high-speed throws, clamped to MIN_SPEED forever
                    var speed = hypot(n.vx, n.vy)
                    if (speed > minSpeedPx) {
                        val damp = BUBBLE_DAMPING.pow(frameScale)
                        n.vx *= damp
                        n.vy *= damp
                        speed = hypot(n.vx, n.vy)
                    }

                    if (speed < minSpeedPx) {
                        if (speed < 0.0001f) {
                            val angle = Random.nextFloat() * 2f * Math.PI.toFloat()
                            n.vx = cos(angle) * minSpeedPx
                            n.vy = sin(angle) * minSpeedPx
                        } else {
                            val scale = minSpeedPx / speed
                            n.vx *= scale
                            n.vy *= scale
                        }
                    }

                    n.x += n.vx * frameScale
                    n.y += n.vy * frameScale
                    enforceBubbleWalls(n, containerWidthPx, containerHeightPx)
                }

                resolveAllBubbleCollisions(
                    nodes = bubbles,
                    stageWidth = containerWidthPx,
                    stageHeight = containerHeightPx,
                    applyVelocityImpulse = true
                )
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(boardHeight)
            .clip(RoundedCornerShape(spec.dp(24f, min = 18f)))
            .onSizeChanged { size ->
                containerWidthPx = size.width.toFloat()
                containerHeightPx = size.height.toFloat()
            },
        color = Color(0xFFF5F5F7),
        shape = RoundedCornerShape(spec.dp(24f, min = 18f)),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 2.dp
    ) {
        if (subscriptions.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(spec.dp(54f, min = 44f))
                            .clip(CircleShape)
                            .background(Color(0xFFE2E8F0)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BubbleChart,
                            contentDescription = null,
                            tint = TextLight,
                            modifier = Modifier.size(spec.dp(28f, min = 22f))
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.no_subscriptions_yet),
                        fontSize = spec.sp(14f, min = 12f),
                        fontWeight = FontWeight.Bold,
                        color = TextLight
                    )
                }
            }
        } else {
            val minSpeedPx = BUBBLE_MIN_SPEED * densityPx
            val maxSpeedPx = BUBBLE_MAX_SPEED * densityPx

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("subscriptions_bubble_stage")
                    .pointerInput(bubbles, containerWidthPx, containerHeightPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPos = down.position
                            val startTimeNanos = System.nanoTime()

                            val touchedBubble = bubbles.findLast { b ->
                                val dx = startPos.x - b.x
                                val dy = startPos.y - b.y
                                (dx * dx + dy * dy) <= (b.radiusPx * b.radiusPx)
                            }

                            if (touchedBubble != null) {
                                down.consume()
                                touchedBubble.isDragging = true
                                touchedBubble.vx = 0f
                                touchedBubble.vy = 0f
                                draggedBubbleId = touchedBubble.subscription.id
                                topBubbleId = touchedBubble.subscription.id

                                val dragOffsetX = touchedBubble.x - startPos.x
                                val dragOffsetY = touchedBubble.y - startPos.y
                                var lastX = touchedBubble.x
                                var lastY = touchedBubble.y
                                var lastMoveTimeNanos = startTimeNanos
                                var throwVx = 0f
                                var throwVy = 0f
                                var lastPointerPos = startPos
                                var totalMoved = 0f

                                do {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.pressed) {
                                        val currentPos = change.position
                                        totalMoved += hypot(
                                            currentPos.x - lastPointerPos.x,
                                            currentPos.y - lastPointerPos.y
                                        )
                                        lastPointerPos = currentPos

                                        val targetX = currentPos.x + dragOffsetX
                                        val targetY = currentPos.y + dragOffsetY

                                        val nowNanos = System.nanoTime()
                                        val dtMs = max(8f, (nowNanos - lastMoveTimeNanos) / 1_000_000f)
                                        val frameScale = 16.67f / dtMs

                                        throwVx = (targetX - lastX) * frameScale * 0.75f
                                        throwVy = (targetY - lastY) * frameScale * 0.75f

                                        touchedBubble.x = targetX
                                        touchedBubble.y = targetY

                                        // Resolve collisions immediately during drag so bubbles never overlap
                                        resolveAllBubbleCollisions(
                                            nodes = bubbles,
                                            stageWidth = containerWidthPx,
                                            stageHeight = containerHeightPx,
                                            applyVelocityImpulse = true
                                        )

                                        lastX = touchedBubble.x
                                        lastY = touchedBubble.y
                                        lastMoveTimeNanos = nowNanos
                                        change.consume()
                                    } else {
                                        break
                                    }
                                } while (true)

                                val totalTimeMs = (System.nanoTime() - startTimeNanos) / 1_000_000f
                                touchedBubble.isDragging = false
                                draggedBubbleId = null

                                if (totalTimeMs < 250f && totalMoved < 14.dp.toPx()) {
                                    onSubscriptionClick(touchedBubble.subscription)
                                } else {
                                    val idleTimeMs = (System.nanoTime() - lastMoveTimeNanos) / 1_000_000f
                                    if (idleTimeMs < 90f) {
                                        val speed = hypot(throwVx, throwVy)
                                        if (speed > maxSpeedPx) {
                                            val scale = maxSpeedPx / speed
                                            throwVx *= scale
                                            throwVy *= scale
                                        }
                                        touchedBubble.vx = throwVx
                                        touchedBubble.vy = throwVy
                                    }

                                    // Guarantee continuous drift even on zero-velocity release
                                    if (hypot(touchedBubble.vx, touchedBubble.vy) < minSpeedPx) {
                                        val angle = Random.nextFloat() * 2f * Math.PI.toFloat()
                                        touchedBubble.vx = cos(angle) * minSpeedPx
                                        touchedBubble.vy = sin(angle) * minSpeedPx
                                    }
                                }
                            }
                        }
                    }
            ) {
                bubbles.forEach { b ->
                    val isTop = b.subscription.id == topBubbleId
                    val isDragged = b.subscription.id == draggedBubbleId

                    val rDp = b.radiusDp
                    val diameterDp = (rDp * 2f).dp
                    val clipDiameterDp = ((rDp - 1f).coerceAtLeast(1f) * 2f).dp
                    val logoBoxDp = ceil(rDp * 2.04f).dp
                    val initialFontSp = max(16, (rDp * 0.72f).roundToInt()).sp
                    val initialChar = b.subscription.name.trim().take(1).uppercase(Locale.ROOT)

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (b.x - b.radiusPx).roundToInt(),
                                    (b.y - b.radiusPx).roundToInt()
                                )
                            }
                            .size(diameterDp)
                            .zIndex(if (isDragged) 10f else if (isTop) 5f else 1f)
                            .testTag("subscription_bubble_${b.subscription.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        // Soft Apple spatial elevation shadow + clean white spherical gradient base
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dyOffset = 8.dp.toPx()
                            val blurRadius = 10.dp.toPx()

                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.0f to Color.Black.copy(alpha = 0.08f),
                                    0.72f to Color.Black.copy(alpha = 0.04f),
                                    1.0f to Color.Transparent,
                                    center = Offset(cx, cy + dyOffset),
                                    radius = r + blurRadius
                                ),
                                radius = r + blurRadius,
                                center = Offset(cx, cy + dyOffset)
                            )

                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.00f to Color(0xFFFFFFFF),
                                    0.75f to Color(0xFFFAFAFC),
                                    1.00f to Color(0xFFEFEFF4),
                                    center = Offset(size.width * 0.35f, size.height * 0.28f),
                                    radius = size.minDimension * 0.72f
                                ),
                                radius = r,
                                center = Offset(cx, cy)
                            )
                        }

                        // Full-bleed edge-to-edge logo clipped cleanly to (r - 1) circle
                        Box(
                            modifier = Modifier
                                .size(clipDiameterDp)
                                .clip(CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .requiredSize(logoBoxDp)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                val fallbackComposable: @Composable () -> Unit = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(b.fallbackColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = initialChar,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = initialFontSp,
                                            letterSpacing = (-0.03).em,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                if (!b.subscription.logoUrl.isNullOrBlank()) {
                                    SubcomposeAsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(b.subscription.logoUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = b.subscription.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                        loading = {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.White)
                                            )
                                        },
                                        error = {
                                            fallbackComposable()
                                        }
                                    )
                                } else {
                                    fallbackComposable()
                                }
                            }
                        }

                        // Subtle top specular highlight + dimmed gray boundary ring
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            val cx = size.width / 2f
                            val cy = size.height / 2f

                            val sheenCx = cx
                            val sheenCy = cy - r * 0.44f
                            val sheenRx = r * 0.62f
                            val sheenRy = r * 0.34f
                            val sheenTop = sheenCy - sheenRy
                            val sheenBottom = sheenCy + sheenRy

                            drawOval(
                                brush = Brush.verticalGradient(
                                    0.00f to Color.White.copy(alpha = 0.55f),
                                    0.55f to Color.White.copy(alpha = 0.0f),
                                    1.00f to Color.White.copy(alpha = 0.0f),
                                    startY = sheenTop,
                                    endY = sheenBottom
                                ),
                                topLeft = Offset(sheenCx - sheenRx, sheenTop),
                                size = Size(sheenRx * 2f, sheenRy * 2f)
                            )

                            drawCircle(
                                color = Color.Black.copy(alpha = 0.14f),
                                radius = (r - 0.5.dp.toPx()).coerceAtLeast(1f),
                                center = Offset(cx, cy),
                                style = Stroke(width = 1.25.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}
