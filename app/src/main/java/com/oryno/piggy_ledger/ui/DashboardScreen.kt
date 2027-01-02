package com.oryno.piggy_ledger.ui
import com.oryno.piggy_ledger.ui.getCurrencySymbol

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.clerk.api.Clerk
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.widget.Toast
import java.util.Calendar
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.NotificationRemoteManager
import com.oryno.piggy_ledger.ui.theme.*
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: PiggyLedgerViewModel,
    onMenuClick: () -> Unit,
    onNavigateToCreateGoal: () -> Unit,
    onNavigateToMyGoals: () -> Unit,
    onNavigateToGoal: (String) -> Unit = {},
    onNavigateToLoans: () -> Unit,
    onNavigateToAccounts: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToSettingsPro: () -> Unit = {},
    onNavigateToStreak: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    onNavigateToServicesHub: () -> Unit = {},
    onNavigateToTransfer: () -> Unit = {},
    onNavigateToSubscriptions: () -> Unit = {},
    onNavigateToWealth: () -> Unit = {},
    onOpenCardStyle: (String?) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    pullNestedScrollConnection: NestedScrollConnection? = null,
    onTopSectionHeightChanged: (Float) -> Unit = {},
    aiPullProgress: Float = 0f,
    aiPullPastThreshold: Boolean = false
) {
    val context = LocalContext.current
    val streakCount by viewModel.streakCount.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsState()
    val transactions by viewModel.allTransactions.collectAsState()
    val accounts by viewModel.userAccounts.collectAsState()
    val loans by viewModel.loans.collectAsState()
    val loanPayments by viewModel.allLoanPayments.collectAsState()
    val accountTransactions by viewModel.allAccountTransactions.collectAsState()
    
    val pendingTransactions by viewModel.allPendingTransactions.collectAsState()
    val isPrivacyMode by viewModel.isPrivacyModeEnabled.collectAsState()
    val appCurrency by viewModel.appCurrency.collectAsState()
    val selectedAccountId by viewModel.selectedAccountId.collectAsState()
    var automaticallyShowPendingSheet by remember { mutableStateOf(true) }
    var selectedPendingTxForSheet by remember { mutableStateOf<com.oryno.piggy_ledger.data.PendingTransaction?>(null) }

    LaunchedEffect(pendingTransactions) {
        if (pendingTransactions.isNotEmpty() && automaticallyShowPendingSheet) {
            selectedPendingTxForSheet = pendingTransactions.first()
        }
    }

    val authUserName by viewModel.authUserName.collectAsState()
    val authUserEmail by viewModel.authUserEmail.collectAsState()
    val authUserPhotoUrl by viewModel.authUserPhotoUrl.collectAsState()
    var showProfileBottomSheet by remember { mutableStateOf(false) }
    val profileSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val user by Clerk.userFlow.collectAsStateWithLifecycle()

    val isPremiumState by viewModel.isPremium.collectAsStateWithLifecycle()
    var customerInfo by remember { mutableStateOf<com.revenuecat.purchases.CustomerInfo?>(null) }
    
    LaunchedEffect(showProfileBottomSheet) {
        if (showProfileBottomSheet) {
            try {
                if (com.revenuecat.purchases.Purchases.isConfigured) {
                    val sessionEpoch = com.oryno.piggy_ledger.data.UserPreferences.authSessionEpoch.get()
                    com.revenuecat.purchases.Purchases.sharedInstance.getCustomerInfo(
                        object : com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback {
                            override fun onReceived(info: com.revenuecat.purchases.CustomerInfo) {
                                if (com.oryno.piggy_ledger.data.UserPreferences.isWriteBlockedForSession(sessionEpoch)) return
                                customerInfo = info
                                val active = info.entitlements.all.values.any { it.isActive } || info.entitlements["Piggy Ledger Pro"]?.isActive == true
                                if (active != isPremiumState) {
                                    viewModel.setPremiumStatus(active)
                                }
                            }
                            override fun onError(error: com.revenuecat.purchases.PurchasesError) {
                                // Optionally ignore
                            }
                        }
                    )
                }
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    val entitlement = remember(customerInfo) {
        customerInfo?.entitlements?.active?.values?.firstOrNull() ?: customerInfo?.entitlements?.get("Piggy Ledger Pro")
    }
    val isProUser = isPremiumState
    val notifUpdateTick by NotificationRemoteManager.notificationUpdates.collectAsStateWithLifecycle()
    val unreadNotificationCount by produceState(
        initialValue = 0,
        key1 = notifUpdateTick,
        key2 = isProUser,
        key3 = user?.id ?: authUserEmail
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            NotificationRemoteManager.getUnreadBadgeCount(context)
        }
    }

    val userFullName = remember(user, authUserName) {
        val clerkName = listOfNotNull(user?.firstName, user?.lastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        authUserName.ifBlank { clerkName }.ifBlank { "User" }
    }

    val userEmail = remember(user, authUserEmail) {
        user?.primaryEmailAddress?.emailAddress ?: authUserEmail.ifBlank { "user@example.com" }
    }

    val userPhotoUrl = remember(user, authUserPhotoUrl) {
        val url = if (authUserPhotoUrl.isNotBlank()) authUserPhotoUrl else user?.imageUrl
        url?.ifBlank { null }
    }

    val accountCurrencyMap = remember(accounts) { accounts.associate { it.id to it.currency } }
    val totalBalance = remember(accounts, appCurrency) {
        accounts.filter { !it.exclude_from_all }.sumOf {
            CurrencyConverter.convert(it.current_balance, it.currency, appCurrency) ?: 0.0
        }
    }
    val activeLoans = loans.filter { !it.is_deleted && !it.isPaidOff }
    val totalLoan = remember(activeLoans, loanPayments, accountCurrencyMap, appCurrency) {
        activeLoans.sumOf { loan ->
            val rem = com.oryno.piggy_ledger.service.DeadlineAndReminderUtils.computeRemainingLoanAmount(loan, loanPayments)
            val loanCurrency = loan.accountId?.let { accountCurrencyMap[it] } ?: appCurrency
            CurrencyConverter.convert(rem, loanCurrency, appCurrency) ?: 0.0
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF4F6F9))) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (pullNestedScrollConnection != null) {
                        Modifier.nestedScroll(pullNestedScrollConnection)
                    } else {
                        Modifier
                    }
                )
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { size ->
                            if (size.height > 0) {
                                onTopSectionHeightChanged(size.height.toFloat())
                            }
                        }
                ) {
                // Header Profile & Menu Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 4.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            PiggyAnalytics.trackDashboardAction("menu_clicked")
                            onMenuClick()
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .background(Color.White, CircleShape)
                            .border(1.dp, Color(0xFFE2E8F0), CircleShape)
                    ) {
                        // Custom 3-line staggered menu icon
                        Column(
                            modifier = Modifier.size(24.dp).padding(start = 2.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.Start
                        ) {
                            Box(modifier = Modifier.width(18.dp).height(2.5.dp).background(NavyDark, CircleShape))
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(modifier = Modifier.width(13.dp).height(2.5.dp).background(NavyDark, CircleShape))
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(modifier = Modifier.width(8.dp).height(2.5.dp).background(NavyDark, CircleShape))
                        }
                    }
                    
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StreakBadgePill(
                            streakCount = streakCount,
                            onClick = {
                                PiggyAnalytics.trackDashboardAction(
                                    "streak_pill_clicked",
                                    mapOf("streak_count" to streakCount)
                                )
                                onNavigateToStreak()
                            }
                        )
                        
                        Box(contentAlignment = Alignment.TopEnd) {
                            val hasUnread = unreadNotificationCount > 0
                            IconButton(
                                onClick = {
                                    PiggyAnalytics.trackDashboardAction(
                                        "notifications_clicked",
                                        mapOf("unread_count" to unreadNotificationCount)
                                    )
                                    onNotificationsClick()
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("dashboard_notifications_button")
                                    .background(if (hasUnread) Color(0xFFFFF0F5) else Color.White, CircleShape)
                                    .border(
                                        1.dp,
                                        if (hasUnread) PinkPrimary.copy(alpha = 0.45f) else Color(0xFFE2E8F0),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    Icons.Default.Notifications,
                                    contentDescription = "Notifications",
                                    tint = if (hasUnread) PinkPrimary else NavyDark,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (hasUnread) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = (-1).dp, y = 1.dp)
                                        .size(if (unreadNotificationCount > 9) 18.dp else 16.dp)
                                        .clip(CircleShape)
                                        .background(PinkPrimary)
                                        .border(1.5.dp, Color.White, CircleShape)
                                        .testTag("dashboard_notifications_badge"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (unreadNotificationCount > 9) "9+" else unreadNotificationCount.toString(),
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 9.sp
                                    )
                                }
                            }
                        }

                        PremiumAvatar(
                            imageUrl = userPhotoUrl,
                            isPro = isProUser,
                            size = 44.dp,
                            onClick = {
                                PiggyAnalytics.trackDashboardAction(
                                    "profile_avatar_clicked",
                                    mapOf("is_pro" to isProUser)
                                )
                                showProfileBottomSheet = true
                            }
                        )
                    }
                }

                // Welcome back header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val lifecycleOwner = LocalLifecycleOwner.current
                    var currentHour by remember {
                        mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
                    }
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                    LaunchedEffect(Unit) {
                        while (true) {
                            delay(60_000L)
                            val updatedHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                            if (updatedHour != currentHour) {
                                currentHour = updatedHour
                            }
                        }
                    }
                    val greetingResId = remember(currentHour) {
                        resolveGreetingResId(currentHour)
                    }
                    Column {
                        Text(
                            text = stringResource(greetingResId),
                            fontSize = 13.sp,
                            color = TextLight,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.testTag("dashboard_greeting_text")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = userFullName,
                            fontSize = responsiveTextSize(26f, userFullName, minSp = 18f),
                            fontWeight = FontWeight.ExtraBold,
                            color = NavyDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask()
                        )
                    }
                }
                // 1. My Wallet Widget (Glass Virtual Card)
                VirtualCardsWidget(
                    totalBalance = totalBalance, 
                    accounts = accounts, 
                    selectedAccountId = selectedAccountId,
                    onAccountSelected = { accId -> viewModel.selectAccount(accId) },
                    onClick = onNavigateToAccounts,
                    isPrivacyMode = isPrivacyMode,
                    appCurrency = appCurrency,
                    onTogglePrivacy = { viewModel.togglePrivacyMode(context) },
                    onOpenCardStyle = onOpenCardStyle
                )
                }
            }

            // 1.5 Services & Features Hub (Swipable Cards: Subscriptions, Wealth)
            item {
                ServicesHubSection(
                    onNavigateToSeeAll = onNavigateToServicesHub,
                    onNavigateToSubscriptions = onNavigateToSubscriptions,
                    onNavigateToWealth = onNavigateToWealth
                )
            }

            // 2. Metrics Row (Goals / Analytics Mini)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Analytics Card
                    OutlinedCard(
                        modifier = Modifier.weight(1f).height(140.dp).clickable {
                            PiggyAnalytics.trackDashboardAction("analytics_card_clicked")
                            onNavigateToAnalytics()
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Icon(painter = painterResource(id = R.drawable.ic_nav_analytics), contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(28.dp))
                            Column {
                                Text(stringResource(R.string.spent), color = TextLight, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                val excludedIds = remember(accounts) { accounts.filter { it.exclude_from_all }.map { it.id }.toSet() }
                                val totalSpent = remember(accountTransactions, excludedIds, accountCurrencyMap, appCurrency) {
                                    accountTransactions
                                        .filter { tx ->
                                            tx.amount < 0 &&
                                                !excludedIds.contains(tx.account_id) &&
                                                tx.source != "LOAN_SYNC" &&
                                                cleanCategoryKey(tx.merchant) != "transfer"
                                        }
                                        .sumOf { tx ->
                                            val txCurr = accountCurrencyMap[tx.account_id] ?: appCurrency
                                            CurrencyConverter.convert(kotlin.math.abs(tx.amount), txCurr, appCurrency) ?: 0.0
                                        }
                                }
                                Text(
                                    text = if (isPrivacyMode) "${getCurrencySymbol(appCurrency)} ••••••" else "${getCurrencySymbol(appCurrency)}${String.format("%,.0f", totalSpent)}",
                                    color = NavyDark,
                                    fontSize = responsiveTextSize(
                                        baseSp = 20f,
                                        text = if (isPrivacyMode) "••••••" else String.format("%,.0f", totalSpent),
                                        minSp = 14f
                                    ),
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.piggyReplayMask()
                                )
                            }
                        }
                    }

                    // Loans Card
                    OutlinedCard(
                        modifier = Modifier.weight(1f).height(140.dp).clickable {
                            PiggyAnalytics.trackDashboardAction("loans_card_clicked")
                            onNavigateToLoans()
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Icon(painter = painterResource(id = R.drawable.ic_nav_loans), contentDescription = null, tint = PinkPrimary, modifier = Modifier.size(28.dp))
                            Column {
                                Text(stringResource(R.string.payoffs), color = TextLight, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (isPrivacyMode) "${getCurrencySymbol(appCurrency)} ••••••" else "${getCurrencySymbol(appCurrency)}${String.format("%,.0f", totalLoan)}",
                                    color = NavyDark,
                                    fontSize = responsiveTextSize(
                                        baseSp = 20f,
                                        text = if (isPrivacyMode) "••••••" else String.format("%,.0f", totalLoan),
                                        minSp = 14f
                                    ),
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.piggyReplayMask()
                                )
                            }
                        }
                    }
                }
            }

            // 3. Savings Goals Widget
            item {
                Spacer(modifier = Modifier.height(32.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.savings_goals), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                    Text(
                        stringResource(R.string.see_all),
                        fontSize = 14.sp,
                        color = PinkPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable {
                                PiggyAnalytics.trackDashboardAction("goals_see_all_clicked")
                                onNavigateToMyGoals()
                            }
                            .padding(4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                GoalsHorizontalList(
                    goals = goals,
                    transactions = transactions,
                    onClick = onNavigateToMyGoals,
                    onGoalClick = { goal -> onNavigateToGoal(goal.id) },
                    isPrivacyMode = isPrivacyMode,
                    appCurrency = appCurrency
                )
            }

            if (pendingTransactions.isNotEmpty()) {
                val firstPending = pendingTransactions.first()
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    PendingTransactionDashboardCard(
                        tx = firstPending,
                        totalPendingCount = pendingTransactions.size,
                        accounts = accounts,
                        fallbackCurrency = appCurrency,
                        onResolve = { accountId ->
                            PiggyAnalytics.trackDashboardAction("pending_tx_quick_assigned")
                            viewModel.resolvePendingTransaction(firstPending.id, accountId)
                        },
                        onOpenSheet = {
                            PiggyAnalytics.trackDashboardAction("pending_tx_card_opened")
                            selectedPendingTxForSheet = firstPending
                        }
                    )
                }
            }
        }

        LaunchedEffect(showProfileBottomSheet) {
            if (showProfileBottomSheet) {
                PiggyAnalytics.trackScreen("profile_summary_sheet", mapOf("is_pro" to isProUser))
            }
        }

        if (showProfileBottomSheet) {
            ModalBottomSheet(
                onDismissRequest = { showProfileBottomSheet = false },
                sheetState = profileSheetState,
                containerColor = Color.White,
                dragHandle = { BottomSheetDefaults.DragHandle(color = NavyDark.copy(alpha = 0.2f)) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 40.dp, top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 2. Subscription Details Card
                    if (isProUser) {
                        val latestDate = entitlement?.latestPurchaseDate ?: entitlement?.originalPurchaseDate
                        val expirationDate = entitlement?.expirationDate

                        val prodId = entitlement?.productIdentifier?.lowercase() ?: "pro"
                        val planType = when {
                            prodId.contains("lifetime") || prodId.contains("life") || prodId.contains("lt") || expirationDate == null -> stringResource(R.string.piggy_ledger_pro)
                            prodId.contains("yearly") || prodId.contains("annual") || prodId.contains("yr") -> stringResource(R.string.pro_yearly_plan)
                            prodId.contains("monthly") || prodId.contains("mth") || prodId.contains("mo") -> stringResource(R.string.pro_monthly_plan)
                            else -> stringResource(R.string.piggy_ledger_pro)
                        }

                        val isLifetime = prodId.contains("lifetime") || prodId.contains("life") || prodId.contains("lt") || expirationDate == null

                        val remainingTimeStr = remember(expirationDate, context) {
                            expirationDate?.let { expDate ->
                                val diffMs = expDate.time - System.currentTimeMillis()
                                when {
                                    diffMs <= 0 -> context.getString(R.string.time_expired)
                                    diffMs >= 24L * 60L * 60L * 1000L -> context.getString(R.string.days_left_format, diffMs / (24L * 60L * 60L * 1000L))
                                    diffMs >= 60L * 60L * 1000L -> context.getString(R.string.hours_left_format, diffMs / (60L * 60L * 1000L))
                                    else -> context.getString(R.string.minutes_left_format, diffMs / (60L * 1000L))
                                }
                            } ?: context.getString(R.string.not_available)
                        }

                        val progress = remember(latestDate, expirationDate) {
                            val start = latestDate
                            if (start != null && expirationDate != null) {
                                val totalMs = expirationDate.time - start.time
                                val remainingMs = expirationDate.time - System.currentTimeMillis()
                                if (totalMs > 0L) {
                                    (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                            } else {
                                0f
                            }
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF5F6)), // Light coral pink tint
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Verified,
                                            contentDescription = null,
                                            tint = PinkPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.piggy_ledger_pro),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NavyDark
                                        )
                                    }
                                }

                                HorizontalDivider(color = Color(0xFFFFD1D5), thickness = 1.dp)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(stringResource(R.string.subscription_plan_label), fontSize = 11.sp, color = TextLight, fontWeight = FontWeight.SemiBold)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(planType, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                                    }
                                    if (!isLifetime) {
                                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f, fill = false)) {
                                            Text(stringResource(R.string.remaining_time_label), fontSize = 11.sp, color = TextLight, fontWeight = FontWeight.SemiBold)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(remainingTimeStr, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PinkPrimary)
                                        }
                                    } else {
                                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f, fill = false)) {
                                            Text(stringResource(R.string.status_label), fontSize = 11.sp, color = TextLight, fontWeight = FontWeight.SemiBold)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(stringResource(R.string.lifetime_access), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PinkPrimary)
                                        }
                                    }
                                }

                                if (!isLifetime) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(CircleShape),
                                            color = PinkPrimary,
                                            trackColor = PinkPrimary.copy(alpha = 0.12f)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = stringResource(R.string.billing_period_remaining_format, (progress * 100).toInt()),
                                            fontSize = 11.sp,
                                            color = TextLight,
                                            modifier = Modifier.align(Alignment.End)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Standard Free Plan
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)), // Slate light background
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.StarBorder,
                                            contentDescription = null,
                                            tint = Color(0xFF64748B),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.standard_membership),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NavyDark
                                        )
                                    }
                                }

                                HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = stringResource(R.string.plan_tier_label),
                                        fontSize = 11.sp,
                                        color = TextLight,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(R.string.free_edition_label),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyDark
                                    )
                                }
                                
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(R.string.features_enabled_label),
                                        fontSize = 11.sp,
                                        color = TextLight,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(R.string.free_features_desc),
                                        fontSize = 13.sp,
                                        color = NavyDark,
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // Buttons
                    if (!isProUser) {
                        Button(
                            onClick = {
                                PiggyAnalytics.trackDashboardAction("profile_sheet_upgrade_clicked")
                                showProfileBottomSheet = false
                                onNavigateToSettingsPro()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(26.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary, contentColor = Color.White)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_nav_ai),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.upgrade_to_premium_pro), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = {
                                PiggyAnalytics.trackDashboardAction("profile_sheet_manage_billing_clicked")
                                showProfileBottomSheet = false
                                onNavigateToSettingsPro() // Brings up billing / customer center options
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(26.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary, contentColor = Color.White)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.manage_plan_billing), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        
                        Spacer(modifier = Modifier.height(10.dp))
                        
                        TextButton(
                            onClick = {
                                PiggyAnalytics.trackDashboardAction("profile_sheet_closed")
                                showProfileBottomSheet = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(stringResource(R.string.close_btn), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextLight)
                        }
                    }
                }
            }
        }

        LaunchedEffect(selectedPendingTxForSheet?.id) {
            if (selectedPendingTxForSheet != null) {
                PiggyAnalytics.trackScreen("pending_tx_sheet")
            }
        }

        if (selectedPendingTxForSheet != null) {
            ModalBottomSheet(
                onDismissRequest = {
                    PiggyAnalytics.trackDashboardAction("pending_tx_sheet_closed")
                    selectedPendingTxForSheet = null
                    automaticallyShowPendingSheet = false
                },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color.White
            ) {
                ResolveTransactionBottomSheetContent(
                    transaction = selectedPendingTxForSheet!!,
                    accounts = accounts,
                    fallbackCurrency = appCurrency,
                    onAccountSelected = { accountId ->
                        PiggyAnalytics.trackDashboardAction("pending_tx_sheet_assigned")
                        viewModel.resolvePendingTransaction(selectedPendingTxForSheet!!.id, accountId)
                        selectedPendingTxForSheet = null
                        automaticallyShowPendingSheet = false
                    },
                    onDiscard = {
                        PiggyAnalytics.trackDashboardAction("pending_tx_sheet_discarded")
                        viewModel.deletePendingTransaction(selectedPendingTxForSheet!!.id)
                        selectedPendingTxForSheet = null
                        automaticallyShowPendingSheet = false
                    },
                    onClose = {
                        PiggyAnalytics.trackDashboardAction("pending_tx_sheet_closed")
                        selectedPendingTxForSheet = null
                        automaticallyShowPendingSheet = false
                    }
                )
            }
        }
    }
}

@Composable
fun PendingTransactionDashboardCard(
    tx: com.oryno.piggy_ledger.data.PendingTransaction,
    totalPendingCount: Int = 1,
    accounts: List<com.oryno.piggy_ledger.data.Account>,
    fallbackCurrency: String = "EGP",
    onResolve: (String) -> Unit,
    onOpenSheet: () -> Unit
) {
    val suggestedAccounts = remember(tx, accounts) {
        accounts.filter { account ->
            val prov = account.provider
            if (prov.isNullOrBlank()) false else {
                val cleanProv = prov.replace(" ", "").lowercase()
                val cleanSender = tx.sender.replace(" ", "").replace("-", "").lowercase()
                cleanSender.contains(cleanProv) ||
                    cleanProv.contains(cleanSender) ||
                    tx.raw_sms_body.lowercase().contains(prov.lowercase()) ||
                    tx.raw_sms_body.lowercase().contains(cleanProv)
            }
        }.ifEmpty { accounts }
    }

    val txCurrency = remember(tx.id, tx.raw_sms_body, fallbackCurrency) {
        inferCurrencyFromPendingBody(tx.raw_sms_body, fallbackCurrency)
    }
    val currencySymbol = remember(txCurrency) { getCurrencySymbol(txCurrency) }
    val isIncome = tx.amount > 0
    val formattedAmount = remember(tx.amount) {
        String.format(java.util.Locale.getDefault(), "%,.2f", kotlin.math.abs(tx.amount))
    }
    val senderOrMerchant = remember(tx.sender, tx.merchant) {
        tx.sender.ifBlank { tx.merchant }.ifBlank { "SMS" }
    }

    Surface(
        onClick = onOpenSheet,
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .testTag("dashboard_pending_tx_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            // Minimal header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFFF1F2)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = PinkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.pending_sms_detected),
                        color = TextLight,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (totalPendingCount > 1) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFF1F5F9)
                        ) {
                            Text(
                                text = "+${totalPendingCount - 1}",
                                color = NavyDark,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.pending_transactions),
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Hero Amount + Sender Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color(0xFF94A3B8), fontSize = 18.sp, fontWeight = FontWeight.Bold)) {
                                append(if (isIncome) "+$currencySymbol" else "$currencySymbol")
                            }
                            withStyle(SpanStyle(color = if (isIncome) Color(0xFF10B981) else NavyDark, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)) {
                                append(formattedAmount)
                            }
                        },
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask()
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = senderOrMerchant,
                        color = NavyDark,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask()
                    )
                }
            }

            if (tx.raw_sms_body.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = tx.raw_sms_body.trim(),
                    color = Color(0xFF64748B),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF8FAFC))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .piggyReplayMask()
                )
            }

            if (suggestedAccounts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    suggestedAccounts.take(2).forEach { account ->
                        val dotColor = remember(account.icon_color) {
                            parseHexColor(account.icon_color, PinkPrimary)
                        }
                        Surface(
                            onClick = { onResolve(account.id) },
                            shape = CircleShape,
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .testTag("pending_quick_assign_${account.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = account.name,
                                    color = NavyDark,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (suggestedAccounts.size > 2) {
                        Surface(
                            onClick = onOpenSheet,
                            shape = CircleShape,
                            color = Color(0xFFFFF1F2),
                            border = BorderStroke(1.dp, PinkPrimary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .testTag("pending_more_accounts_btn")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+${suggestedAccounts.size - 2}",
                                    color = PinkPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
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
fun VirtualCardsWidget(
    totalBalance: Double, 
    accounts: List<com.oryno.piggy_ledger.data.Account>, 
    selectedAccountId: String? = null,
    onAccountSelected: (String?) -> Unit = {},
    onClick: () -> Unit,
    isPrivacyMode: Boolean = false,
    appCurrency: String = "USD",
    onTogglePrivacy: () -> Unit = {},
    onOpenCardStyle: (String?) -> Unit = {}
) {
    val initialIndex = remember(accounts, selectedAccountId) {
        val foundIdx = accounts.indexOfFirst { it.id == selectedAccountId }
        if (foundIdx >= 0) foundIdx else 0
    }
    var currentIndex by remember { mutableIntStateOf(initialIndex) }

    LaunchedEffect(selectedAccountId, accounts) {
        val foundIdx = accounts.indexOfFirst { it.id == selectedAccountId }
        if (foundIdx >= 0 && foundIdx != currentIndex) {
            currentIndex = foundIdx
        }
    }

    var isCardIdVisible by remember { mutableStateOf(true) }

    val safeIndex = if (accounts.isNotEmpty()) currentIndex % accounts.size else 0
    val activeAccount = accounts.getOrNull(safeIndex)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(240.dp)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // INFINITY ILLUSION CARDS (Background cards)
        if (accounts.size > 1) {
            val maxBackgroundCards = (accounts.size - 1).coerceAtMost(4)
            for (i in maxBackgroundCards downTo 1) {
                val scale = when(i) {
                    1 -> 0.95f
                    2 -> 0.90f
                    3 -> 0.85f
                    else -> 0.80f
                }
                val offsetY = when(i) {
                    1 -> (-15).dp
                    2 -> (-30).dp
                    3 -> (-45).dp
                    else -> (-60).dp
                }
                val blurVal = when(i) {
                    1 -> 2.dp
                    2 -> 4.dp
                    3 -> 8.dp
                    else -> 12.dp
                }
                val opacity = when(i) {
                    1 -> 1.0f
                    2 -> 0.8f
                    3 -> 0.5f
                    else -> 0f
                }

                val backgroundAccount = accounts.getOrNull((safeIndex + i) % accounts.size)
                
                Card(
                    modifier = Modifier
                        .fillMaxWidth(scale)
                        .height(190.dp)
                        .offset(y = offsetY)
                        .graphicsLayer { 
                            this.alpha = opacity
                        }
                        .blur(blurVal),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = parseHexColor(backgroundAccount?.icon_color, PinkPrimary)
                    )
                ) {}
            }
        }

        // Front Card
        val frontGradient = getAccountGradient(activeAccount?.icon_color)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clickable {
                    PiggyAnalytics.trackDashboardAction("virtual_card_clicked")
                    onClick()
                },
            shape = RoundedCornerShape(28.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize().background(frontGradient)) {
                // Decor circles
                Box(modifier = Modifier.offset(x = 200.dp, y = (-40).dp).size(200.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)))
                Box(modifier = Modifier.offset(x = (-50).dp, y = 100.dp).size(150.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)))

                AnimatedContent(
                    targetState = Pair(safeIndex, activeAccount?.icon_color),
                    transitionSpec = {
                        (slideInVertically { height -> -height } + fadeIn())
                            .togetherWith(slideOutVertically { height -> height } + fadeOut()) using SizeTransform(clip = false)
                    },
                    label = "CardSwitchTransition",
                    modifier = Modifier.fillMaxSize()
                ) { (targetIndex, _) ->
                    val currentAccount = accounts.getOrNull(targetIndex)
                    val currentBalanceToShow = currentAccount?.current_balance ?: totalBalance
                    val displayCurrencySymbol = currentAccount?.currency?.let { getCurrencySymbol(it) } ?: getCurrencySymbol(appCurrency)
                    val id = currentAccount?.card_numbers?.takeIf { it.isNotBlank() }
                        ?: currentAccount?.bank_account_no?.takeIf { it.isNotBlank() }
                        ?: ""

                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (accounts.size <= 1) "TOTAL BALANCE" else "${currentAccount?.name?.uppercase() ?: "CARD"} BALANCE",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(end = 8.dp)
                            )
                            
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Privacy Toggle (Eyeball) Button
                                IconButton(
                                    onClick = {
                                        PiggyAnalytics.trackDashboardAction(
                                            "privacy_mode_toggled",
                                            mapOf("enabled" to !isPrivacyMode)
                                        )
                                        onTogglePrivacy()
                                    },
                                    modifier = Modifier
                                        .background(Color.White.copy(alpha = 0.2f), CircleShape)
                                        .size(32.dp)
                                ) {
                                    Icon(
                                        painter = if (isPrivacyMode) painterResource(id = R.drawable.ic_eye_closed) else painterResource(id = R.drawable.ic_eye_open),
                                        contentDescription = "Toggle Privacy Mode",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                // Brush Button (opens dedicated Choose Card Style screen)
                                IconButton(
                                    onClick = {
                                        PiggyAnalytics.trackDashboardAction("virtual_card_color_opened")
                                        onOpenCardStyle(activeAccount?.id)
                                    },
                                    modifier = Modifier
                                        .background(Color.White.copy(alpha = 0.2f), CircleShape)
                                        .size(32.dp)
                                        .testTag("dashboard_card_style_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Brush,
                                        contentDescription = "Customize Card Style",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }

                                // Switch button (if accounts.size > 1)
                                if (accounts.size > 1) {
                                    IconButton(
                                        onClick = { 
                                            val nextIndex = (currentIndex + 1) % accounts.size
                                            currentIndex = nextIndex
                                            val switchedAcc = accounts.getOrNull(nextIndex)
                                            PiggyAnalytics.trackDashboardAction(
                                                "virtual_card_switched",
                                                mapOf(
                                                    "account_index" to nextIndex,
                                                    "total_accounts" to accounts.size
                                                )
                                            )
                                            onAccountSelected(switchedAcc?.id)
                                        },
                                        modifier = Modifier
                                            .background(Color.White.copy(alpha = 0.2f), CircleShape)
                                            .size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SwapHoriz,
                                            contentDescription = "Switch Card",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        
                        Column {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(style = SpanStyle(fontSize = 18.sp, color = Color.White.copy(alpha = 0.9f))) {
                                        append(displayCurrencySymbol)
                                    }
                                    append(if (isPrivacyMode) "••••••" else String.format("%,.2f", currentBalanceToShow))
                                },
                                color = Color.White,
                                fontSize = responsiveTextSize(
                                    baseSp = 34f,
                                    text = if (isPrivacyMode) "••••••" else String.format("%,.2f", currentBalanceToShow)
                                ),
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.piggyReplayMask()
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (id.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val maskedId = if (isCardIdVisible) id else {
                                            val last4 = id.takeLast(4)
                                            if (last4.length < id.length) {
                                                "•••• •••• •••• $last4"
                                            } else {
                                                "••••"
                                            }
                                        }
                                        Text(
                                            text = maskedId,
                                            color = Color.White.copy(alpha = 0.8f),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            letterSpacing = 2.sp,
                                            modifier = Modifier.piggyReplayMask()
                                        )
                                        IconButton(
                                            onClick = {
                                                val nextVisible = !isCardIdVisible
                                                PiggyAnalytics.trackDashboardAction(
                                                    "card_id_visibility_toggled",
                                                    mapOf("visible" to nextVisible)
                                                )
                                                isCardIdVisible = nextVisible
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                painter = if (isCardIdVisible) painterResource(id = R.drawable.ic_eye_open) else painterResource(id = R.drawable.ic_eye_closed),
                                                contentDescription = "Toggle ID Visibility",
                                                tint = Color.White.copy(alpha = 0.6f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                                Text(
                                    text = (currentAccount?.provider ?: currentAccount?.name ?: "PIGGY WALLET").uppercase(),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun prioritizeDashboardGoals(
    goals: List<com.oryno.piggy_ledger.data.Goal>,
    transactions: List<com.oryno.piggy_ledger.data.Transaction>
): List<com.oryno.piggy_ledger.data.Goal> {
    val active = goals.filter { goal ->
        val isOpenSavings = goal.targetAmount <= 0.0
        if (isOpenSavings) {
            true
        } else {
            val saved = transactions.filter { it.goalId == goal.id }.sumOf { it.amount }
            saved < goal.targetAmount
        }
    }
    val (targeted, open) = active.partition { it.targetAmount > 0.0 }
    return targeted + open
}

@Composable
fun GoalsHorizontalList(
    goals: List<com.oryno.piggy_ledger.data.Goal>, 
    transactions: List<com.oryno.piggy_ledger.data.Transaction>, 
    onClick: () -> Unit,
    onGoalClick: (com.oryno.piggy_ledger.data.Goal) -> Unit = {},
    isPrivacyMode: Boolean = false,
    appCurrency: String = "USD"
) {
    val uncompletedGoals = remember(goals, transactions) {
        prioritizeDashboardGoals(goals, transactions)
    }
    if (uncompletedGoals.isEmpty()) {
        com.oryno.piggy_ledger.ui.components.MinimalEmptyBannerCard(
            icon = com.oryno.piggy_ledger.ui.components.MinimalEmptyIcons.Flag,
            title = stringResource(R.string.empty_goals_banner_title),
            subtitle = stringResource(R.string.empty_goals_banner_subtitle),
            accentColor = PinkPrimary,
            onClick = {
                PiggyAnalytics.trackDashboardAction("goals_card_clicked", mapOf("has_goals" to false))
                onClick()
            },
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .testTag("dashboard_empty_goals_card")
        )
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            uncompletedGoals.take(2).forEach { goal ->
                val saved = transactions.filter { it.goalId == goal.id }.sumOf { it.amount }
                val isOpenSavings = goal.targetAmount <= 0.0
                val progress = if (!isOpenSavings) (saved / goal.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
                
                Card(
                    modifier = Modifier.weight(1f).height(120.dp).clickable {
                        PiggyAnalytics.trackDashboardAction("goals_card_clicked", mapOf("has_goals" to true, "goal_id" to goal.id))
                        onGoalClick(goal)
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(text = goal.name, fontWeight = FontWeight.Bold, color = NavyDark, fontSize = 15.sp, maxLines = 1)
                            Spacer(modifier = Modifier.height(4.dp))
                            val goalText = if (isPrivacyMode) {
                                "${getCurrencySymbol(appCurrency)}••••••"
                            } else if (isOpenSavings) {
                                "${getCurrencySymbol(appCurrency)}${String.format("%.0f", saved)} / " + stringResource(R.string.widget_open_savings)
                            } else {
                                "${getCurrencySymbol(appCurrency)}${String.format("%.0f", saved)} / ${getCurrencySymbol(appCurrency)}${String.format("%.0f", goal.targetAmount)}"
                            }
                            Text(
                                text = goalText,
                                color = TextLight,
                                fontSize = 12.sp,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }
                        
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                val percentageText = if (isOpenSavings) stringResource(R.string.widget_open_label) else "${(progress * 100).toInt()}%"
                                Text(text = percentageText, fontWeight = FontWeight.Bold, color = PinkPrimary, fontSize = 12.sp)
                            }
                            if (!isOpenSavings) {
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                    color = PinkPrimary,
                                    trackColor = Color(0xFFF1F5F9)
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
fun PremiumAvatar(
    imageUrl: String?,
    isPro: Boolean,
    size: Dp = 44.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size + 14.dp)
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Color.White)
                .let {
                    if (isPro) {
                        it.border(2.5.dp, Color(0xFFFBBF24), CircleShape)
                    } else {
                        it.border(1.dp, Color(0xFFE2E8F0), CircleShape)
                    }
                }
                .padding(if (isPro) 3.dp else 0.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (imageUrl != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imageUrl)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .build(),
                        contentDescription = "Profile",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Profile",
                        tint = NavyDark,
                        modifier = Modifier.size(size * 0.55f)
                    )
                }
            }
        }

        if (isPro) {
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-4).dp, y = (-12).dp)
                    .rotate(if (isRtl) -22f else 22f)
                    .size((size * 0.65f).coerceAtLeast(26.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    val path = Path().apply {
                        moveTo(w * 0.1f, h * 0.85f)
                        lineTo(w * 0.1f, h * 0.35f)
                        lineTo(w * 0.35f, h * 0.6f)
                        lineTo(w * 0.5f, h * 0.15f)
                        lineTo(w * 0.65f, h * 0.6f)
                        lineTo(w * 0.9f, h * 0.35f)
                        lineTo(w * 0.9f, h * 0.85f)
                        close()
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFFFBBF24)
                    )
                    val radius = w * 0.1f
                    drawCircle(color = Color(0xFFFBBF24), radius = radius, center = Offset(w * 0.1f, h * 0.35f))
                    drawCircle(color = Color(0xFFFBBF24), radius = radius, center = Offset(w * 0.5f, h * 0.15f))
                    drawCircle(color = Color(0xFFFBBF24), radius = radius, center = Offset(w * 0.9f, h * 0.35f))
                }
            }
        }
    }
}

@Composable
fun StreakBadgePill(
    streakCount: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, Color(0xFFFF7A00).copy(alpha = 0.3f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(40.dp)
        ) {
            // Flame section (opacity 0 background)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .background(Color.Transparent)
                    .padding(start = 10.dp, end = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.streak),
                    contentDescription = "Streak",
                    modifier = Modifier.size(20.dp)
                )
            }

            // Number section (opacity 0.5 background)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .background(Color(0xFFFFF7ED).copy(alpha = 0.5f))
                    .padding(start = 6.dp, end = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$streakCount",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFC2410C)
                )
            }
        }
    }
}

internal fun resolveGreetingResId(hourOfDay: Int): Int = when (hourOfDay) {
    in 5..11 -> R.string.greeting_morning
    in 12..16 -> R.string.greeting_afternoon
    in 17..20 -> R.string.greeting_evening
    in 21..23 -> R.string.greeting_night
    else -> R.string.greeting_late_night
}

