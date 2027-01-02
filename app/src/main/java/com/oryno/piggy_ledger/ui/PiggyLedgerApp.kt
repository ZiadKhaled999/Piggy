package com.oryno.piggy_ledger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import coil.compose.AsyncImage
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import android.content.Intent
import android.widget.Toast
import androidx.compose.ui.platform.testTag
import com.oryno.piggy_ledger.ui.analytics.InsightsPeriodMode
import com.oryno.piggy_ledger.ui.paywall.PaywallFeatureIds
import com.oryno.piggy_ledger.ui.paywall.PaywallReason
import com.oryno.piggy_ledger.ui.paywall.StatefulPiggyPaywallSheet
import com.oryno.piggy_ledger.ui.paywall.SubscriptionCelebrationOverlay
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import com.oryno.piggy_ledger.data.AchievementsManager
import com.oryno.piggy_ledger.data.StreakManager
import com.oryno.piggy_ledger.ui.components.AccomplishmentBottomSheet
import com.oryno.piggy_ledger.ui.components.AchievementUnlockedBottomSheet
import com.oryno.piggy_ledger.ui.components.StreakCelebrationFullScreen
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Pops the back stack only when the current entry is RESUMED and there is a valid
 * previous entry, preventing rapid double-taps or async callbacks from popping the
 * root destination into an empty white NavHost.
 */
internal fun NavHostController.safePopBackStack(): Boolean {
    val currentState = currentBackStackEntry?.lifecycle?.currentState
    if (currentState != null && currentState != Lifecycle.State.RESUMED) return false
    if (previousBackStackEntry == null) return false
    return runCatching { popBackStack() }.getOrDefault(false)
}

internal fun NavHostController.safePopOrGoHome() {
    if (!safePopBackStack()) {
        runCatching {
            navigate(Screen.Dashboard) {
                popUpTo(graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
}

internal fun NavHostController.navigateToTopLevelTab(target: Screen) {
    runCatching {
        navigate(target) {
            popUpTo(graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
}

@Composable
fun PiggyLedgerApp(
    factory: ViewModelFactory,
    initialDestination: Screen = Screen.LanguageSelection,
    openNotificationId: String? = null,
    onConsumeOpenNotificationId: () -> Unit = {},
    openDeepLink: String? = null,
    onConsumeOpenDeepLink: () -> Unit = {},
    shortcutAction: String? = null,
    onConsumeShortcut: () -> Unit = {}
) {
    val navController = rememberNavController()
    val viewModel: PiggyLedgerViewModel = viewModel(factory = factory)
    var pendingTabDeepLink by remember { mutableStateOf<String?>(null) }
    
    val isPremium by viewModel.isPremium.collectAsState()
    val isPrivacyMode by viewModel.isPrivacyModeEnabled.collectAsState()
    val appContext = LocalContext.current

    val hasOnboarded by viewModel.hasOnboarded.collectAsState()
    val hasLanguageSelected by viewModel.hasLanguageSelected.collectAsState()
    val hasHeardAboutUs by viewModel.hasHeardAboutUs.collectAsState()
    val isAuthenticated by viewModel.isAuthenticated.collectAsState()

    var showSignOutBottomSheet by remember { mutableStateOf(false) }

    if (showSignOutBottomSheet) {
        SignOutBottomSheet(
            viewModel = viewModel,
            onDismiss = { showSignOutBottomSheet = false },
            onSignOutSuccess = {
                showSignOutBottomSheet = false
                navController.navigate(Screen.Auth) {
                    popUpTo(0) { inclusive = true }
                }
            }
        )
    }

    LaunchedEffect(isAuthenticated, hasLanguageSelected, hasOnboarded) {
        if (isAuthenticated == false && hasLanguageSelected == true && hasOnboarded == true) {
            if (navController.currentBackStackEntry != null &&
                navController.currentDestination?.hasRoute(Screen.Auth::class) != true
            ) {
                runCatching {
                    navController.navigate(Screen.Auth) {
                        popUpTo(0) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    val routeDeepLink: (String) -> Unit = remember(navController, appContext, viewModel) {
        { rawLink ->
            val cleaned = rawLink.trim()
                .removePrefix("piggyledger://")
                .removePrefix("piggy://")
                .trimStart('/')
                .substringBefore('?')
                .lowercase(java.util.Locale.ROOT)
            when {
                rawLink.trim().startsWith("https://", ignoreCase = true) -> {
                    val parsed = android.net.Uri.parse(rawLink.trim())
                    val host = parsed.host?.lowercase(java.util.Locale.ROOT)
                    if (host == "piggyapp.top" || host == "www.piggyapp.top") {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            appContext.startActivity(intent)
                        } catch (e: Exception) {
                            android.util.Log.w("PiggyLedgerApp", "Failed opening deep link URL", e)
                        }
                    } else {
                        navController.navigate(Screen.Notifications) { launchSingleTop = true }
                    }
                }
                cleaned in setOf("goals", "savings_goals", "my_goals", "loans", "accounts", "analytics", "dashboard", "home") -> {
                    pendingTabDeepLink = cleaned
                    navController.popBackStack(Screen.MainContainer, inclusive = false)
                }
                cleaned == "subscriptions" -> {
                    navController.navigate(Screen.Subscriptions) { launchSingleTop = true }
                }
                cleaned in setOf("wealth", "commodities") -> {
                    navController.navigate(Screen.WealthCommodities) { launchSingleTop = true }
                }
                cleaned in setOf("ai", "ai_chat") -> {
                    navController.navigate(Screen.AiChat) { launchSingleTop = true }
                }
                cleaned == "settings" -> {
                    navController.navigate(Screen.Settings()) { launchSingleTop = true }
                }
                cleaned in setOf("update_sheet", "app_update", "about", "play_store") -> {
                    if (cleaned == "play_store") {
                        try {
                            val marketUri = android.net.Uri.parse("market://details?id=${appContext.packageName}")
                            appContext.startActivity(Intent(Intent.ACTION_VIEW, marketUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                            navController.navigate(Screen.About) { launchSingleTop = true }
                        }
                    } else {
                        navController.navigate(Screen.About) { launchSingleTop = true }
                    }
                }
                cleaned in setOf("paywall", "pro", "upgrade") -> {
                    navController.popBackStack(Screen.MainContainer, inclusive = false)
                    navController.navigate(Screen.Settings(SettingsMode.PRO.name)) { launchSingleTop = true }
                }
                else -> {
                    navController.navigate(Screen.Notifications) { launchSingleTop = true }
                }
            }
        }
    }

    LaunchedEffect(openNotificationId, openDeepLink, initialDestination) {
        if (initialDestination == Screen.MainContainer && (openNotificationId != null || !openDeepLink.isNullOrBlank())) {
            val targetDeepLink = openDeepLink?.trim()?.takeIf { it.isNotBlank() }
            val cleanedTarget = targetDeepLink
                ?.removePrefix("piggyledger://")
                ?.removePrefix("piggy://")
                ?.trimStart('/')
                ?.substringBefore('?')
                ?.lowercase(java.util.Locale.ROOT)
            if (targetDeepLink != null && cleanedTarget != "notifications" && cleanedTarget != "inbox") {
                if (!openNotificationId.isNullOrBlank()) {
                    com.oryno.piggy_ledger.data.NotificationRemoteManager.markAsRead(appContext, openNotificationId)
                    onConsumeOpenNotificationId()
                }
                onConsumeOpenDeepLink()
                routeDeepLink(targetDeepLink)
            } else if (openNotificationId != null) {
                com.oryno.piggy_ledger.data.NotificationRemoteManager.markAsRead(appContext, openNotificationId)
                onConsumeOpenNotificationId()
                onConsumeOpenDeepLink()
                navController.navigate(Screen.Notifications) {
                    launchSingleTop = true
                }
            }
        }
    }

    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    val isPreAuthFlow = currentRoute?.contains("LanguageSelection") == true ||
            currentRoute?.contains("HearAboutUs") == true ||
            currentRoute?.contains("Onboarding") == true ||
            currentRoute?.contains("Auth") == true

    if (!isPreAuthFlow && isAuthenticated == true && hasOnboarded == true) {
        PermissionHealthChecker()
    }

    val activePaywallTrigger by viewModel.paywallTrigger.collectAsState()
    val showAppSubscriptionCelebration by viewModel.showSubscriptionCelebration.collectAsState()

    PiggyLedgerTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
            NavHost(navController = navController, startDestination = initialDestination) {
                composable<Screen.LanguageSelection> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("language_selection")
                    }
                    LanguageSelectionScreen(
                        onLanguageSelected = {
                            viewModel.completeLanguageSelection(onSaved = {
                                try {
                                    navController.navigate(Screen.HearAboutUs) {
                                        popUpTo(Screen.LanguageSelection) { inclusive = true }
                                    }
                                } catch (e: Exception) {
                                    android.util.Log.e("PiggyLedgerApp", "Navigation to HearAboutUs failed", e)
                                }
                            })
                        },
                        onAlreadyHaveAccount = {
                            viewModel.completeAlreadyHaveAccount(onSaved = {
                                try {
                                    navController.navigate(Screen.Auth) {
                                        popUpTo(Screen.LanguageSelection) { inclusive = true }
                                    }
                                } catch (e: Exception) {
                                    android.util.Log.e("PiggyLedgerApp", "Navigation to Auth failed", e)
                                }
                            })
                        }
                    )
                }
                

                composable<Screen.HearAboutUs> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("hear_about_us")
                    }
                    HearAboutUsScreen(
                        onContinue = { source ->
                            viewModel.completeHearAboutUs(source, onSaved = {
                                navController.navigate(Screen.Onboarding) {
                                    popUpTo(Screen.HearAboutUs) { inclusive = true }
                                }
                            })
                        }
                    )
                }

                composable<Screen.Onboarding> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("onboarding")
                    }
                    OnboardingScreen(
                        onComplete = { intent, intensity, savingMode, relatesLoans, relatesAccounts, relatesEmergency ->
                            viewModel.completeOnboarding(intent, intensity, savingMode, relatesLoans, relatesAccounts, relatesEmergency, onSaved = {
                                navController.navigate(Screen.Auth) {
                                    popUpTo(Screen.Onboarding) { inclusive = true }
                                }
                            })
                        }
                    )
                }

                composable<Screen.Auth> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("auth")
                    }
                    AuthScreen(
                        viewModel = viewModel,
                        onAuthSuccess = {
                            navController.navigate(Screen.MainContainer) {
                                popUpTo(Screen.Auth) { inclusive = true }
                            }
                        }
                    )
                }
                
                composable<Screen.MainContainer> {
                    MainContainer(
                        viewModel = viewModel,
                        factory = factory,
                        appNavController = navController,
                        shortcutAction = shortcutAction,
                        onConsumeShortcut = onConsumeShortcut,
                        tabDeepLink = pendingTabDeepLink,
                        onConsumeTabDeepLink = { pendingTabDeepLink = null },
                        onSignOutClick = { showSignOutBottomSheet = true }
                    )
                }

                // Sub-screens that are not part of the main tabs but need to be accessible
                composable<Screen.CreateGoal> {
                    val goals by viewModel.goals.collectAsState()
                    val isPremium by viewModel.isPremium.collectAsState()
                    val appCurrency by viewModel.appCurrency.collectAsState()
                    val context = LocalContext.current

                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("create_goal")
                    }
                    CreateGoalScreen(
                        appCurrency = appCurrency,
                        onGoalCreated = { name, amount ->
                            if (viewModel.canAddGoal(goals.size)) {
                                viewModel.addGoal(name, amount)
                                navController.safePopBackStack()
                            } else {
                                viewModel.openPaywall(
                                    startFeatureId = PaywallFeatureIds.UNLIMITED_GOALS,
                                    reason = PaywallReason.LIMIT_REACHED,
                                    limitContext = context.getString(R.string.pw_limit_goals, goals.size)
                                )
                            }
                        },
                        onBack = { navController.safePopBackStack() }
                    )
                }
                
                composable<Screen.GoalDetail> { backStackEntry ->
                    val screen = backStackEntry.toRoute<Screen.GoalDetail>()
                    LaunchedEffect(screen.goalId) {
                        PiggyAnalytics.trackScreen("goal_detail", mapOf("goal_id" to screen.goalId))
                    }
                    GoalDetailScreen(
                        goalId = screen.goalId,
                        viewModel = viewModel,
                        onBack = { navController.safePopBackStack() }
                    )
                }

                composable<Screen.AddAccount> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("add_account")
                    }
                    AddAccountScreen(
                        viewModel = viewModel,
                        onBack = { navController.safePopBackStack() }
                    )
                }

                composable<Screen.EditAccount> { backStackEntry ->
                    val screen = backStackEntry.toRoute<Screen.EditAccount>()
                    LaunchedEffect(screen.accountId) {
                        PiggyAnalytics.trackScreen("edit_account", mapOf("account_id" to screen.accountId))
                    }
                    EditAccountScreen(
                        accountId = screen.accountId,
                        viewModel = viewModel,
                        onBack = { navController.safePopBackStack() }
                    )
                }

                composable<Screen.ChooseCardStyle> { backStackEntry ->
                    val screen = backStackEntry.toRoute<Screen.ChooseCardStyle>()
                    LaunchedEffect(screen.initialAccountId) {
                        PiggyAnalytics.trackScreen(
                            "choose_card_style",
                            mapOf("initial_account_id" to screen.initialAccountId)
                        )
                    }
                    ChooseCardStyleScreen(
                        viewModel = viewModel,
                        initialAccountId = screen.initialAccountId,
                        onBack = { navController.safePopBackStack() }
                    )
                }

                composable<Screen.PendingTransactions> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("pending_transactions")
                    }
                    PendingTransactionsScreen(
                        viewModel = viewModel,
                        onBack = { navController.safePopBackStack() }
                    )
                }

                composable<Screen.StreakAchievements> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("streak_achievements")
                    }
                    StreakAchievementsScreen(
                        viewModel = viewModel,
                        onBack = { navController.safePopBackStack() }
                    )
                }

                composable<Screen.AiChat> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("ai_chat")
                    }
                    val aiChatViewModel: com.oryno.piggy_ledger.ai.AiChatViewModel = viewModel(factory = factory)
                    val aiMsgCount by aiChatViewModel.aiMessagesCount.collectAsState()
                    val context = LocalContext.current
                    AiChatScreen(
                        viewModel = aiChatViewModel,
                        onNavigateBack = { navController.safePopBackStack() },
                        onNavigateToPaywall = {
                            val isLimitHit = !isPremium && aiMsgCount >= 3
                            viewModel.openPaywall(
                                startFeatureId = PaywallFeatureIds.PIGGY_AI,
                                reason = if (isLimitHit) PaywallReason.LIMIT_REACHED else PaywallReason.GATED_TAP,
                                limitContext = if (isLimitHit) context.getString(R.string.pw_limit_ai, aiMsgCount) else null
                            )
                        }
                    )
                }

                composable<Screen.Notifications> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("notifications")
                    }
                    NotificationsScreen(
                        onBack = { navController.safePopBackStack() },
                        isPremium = isPremium,
                        openNotificationId = openNotificationId,
                        onConsumeOpenNotificationId = onConsumeOpenNotificationId,
                        onNavigateDeepLink = routeDeepLink
                    )
                }

                composable<Screen.ServicesHub> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("services_hub")
                    }
                    ServicesHubScreen(
                        onBack = { navController.safePopBackStack() },
                        onNavigateToSubscriptions = { navController.navigate(Screen.Subscriptions) },
                        onNavigateToWealth = { navController.navigate(Screen.WealthCommodities) }
                    )
                }

                composable<Screen.TransferMoney> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("transfer_money")
                    }
                    TransferMoneyScreen(
                        onBack = { navController.safePopBackStack() }
                    )
                }

                composable<Screen.Subscriptions> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("subscriptions")
                    }
                    SubscriptionsScreen(
                        onBack = { navController.safePopBackStack() },
                        isPrivacyMode = isPrivacyMode,
                        onTogglePrivacy = { viewModel.togglePrivacyMode(appContext) }
                    )
                }

                composable<Screen.WealthCommodities> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("wealth_commodities")
                    }
                    WealthCommoditiesScreen(
                        onBack = { navController.safePopBackStack() },
                        onNavigateToAssetDetail = { id -> navController.navigate(Screen.AssetDetail(id)) },
                        onNavigateToMarketDetail = { type, variant ->
                            navController.navigate(Screen.MarketCommodityDetail(type, variant))
                        },
                        isPrivacyMode = isPrivacyMode,
                        onTogglePrivacy = { viewModel.togglePrivacyMode(appContext) }
                    )
                }

                composable<Screen.MarketCommodityDetail> { backStackEntry ->
                    val screen = backStackEntry.toRoute<Screen.MarketCommodityDetail>()
                    LaunchedEffect(screen.type, screen.variant) {
                        PiggyAnalytics.trackScreen(
                            "market_commodity_detail",
                            mapOf("type" to screen.type, "variant" to screen.variant)
                        )
                    }
                    MarketCommodityDetailScreen(
                        type = screen.type,
                        variant = screen.variant,
                        onBack = { navController.safePopBackStack() },
                        isPrivacyMode = isPrivacyMode,
                        onTogglePrivacy = { viewModel.togglePrivacyMode(appContext) }
                    )
                }

                composable<Screen.AssetDetail> { backStackEntry ->
                    val screen = backStackEntry.toRoute<Screen.AssetDetail>()
                    LaunchedEffect(screen.assetId) {
                        PiggyAnalytics.trackScreen("asset_detail", mapOf("asset_id" to screen.assetId))
                    }
                    AssetDetailScreen(
                        assetId = screen.assetId,
                        onBack = { navController.safePopBackStack() },
                        isPrivacyMode = isPrivacyMode,
                        onTogglePrivacy = { viewModel.togglePrivacyMode(appContext) }
                    )
                }

                composable<Screen.AllTransactions> { backStackEntry ->
                    val screen = backStackEntry.toRoute<Screen.AllTransactions>()
                    LaunchedEffect(screen.accountId) {
                        PiggyAnalytics.trackScreen(
                            "all_transactions",
                            mapOf("account_id" to screen.accountId)
                        )
                    }
                    AllTransactionsScreen(
                        viewModel = viewModel,
                        initialAccountId = screen.accountId,
                        onBack = { navController.safePopBackStack() },
                        onNavigateToTransfer = { navController.navigate(Screen.TransferMoney) }
                    )
                }

                composable<Screen.Settings> { backStackEntry ->
                    val screen = backStackEntry.toRoute<Screen.Settings>()
                    val mode = remember(screen.modeName) {
                        try {
                            SettingsMode.valueOf(screen.modeName)
                        } catch (e: Exception) {
                            SettingsMode.MAIN
                        }
                    }
                    LaunchedEffect(mode) {
                        PiggyAnalytics.trackScreen(
                            "settings",
                            mapOf("mode" to mode.name.lowercase())
                        )
                    }
                    SettingsScreen(
                        viewModel = viewModel,
                        initialMode = mode,
                        onNavigateToPendingTransactions = { navController.navigate(Screen.PendingTransactions) },
                        onBackClick = { navController.safePopBackStack() },
                        onSignOutClick = { showSignOutBottomSheet = true }
                    )
                }

                composable<Screen.AppLogos> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("app_logos")
                    }
                    AppLogosScreen(
                        viewModel = viewModel,
                        onBack = { navController.safePopBackStack() }
                    )
                }

                composable<Screen.About> {
                    LaunchedEffect(Unit) {
                        PiggyAnalytics.trackScreen("about")
                    }
                    AboutScreen(
                        viewModel = viewModel,
                        onBack = { navController.safePopBackStack() }
                    )
                }

                composable<Screen.SpendingVelocityChart> { backStackEntry ->
                    val route = backStackEntry.toRoute<Screen.SpendingVelocityChart>()
                    val periodMode = try {
                        InsightsPeriodMode.valueOf(route.periodModeName)
                    } catch (_: IllegalArgumentException) {
                        InsightsPeriodMode.MONTHLY
                    }
                    LaunchedEffect(route) {
                        PiggyAnalytics.trackScreen(
                            "spending_velocity_chart",
                            mapOf(
                                "period_mode" to periodMode.name,
                                "period_offset" to route.periodOffset
                            )
                        )
                    }
                    val isProUser by viewModel.isPremium.collectAsState()
                    if (isProUser) {
                        SpendingVelocityScreen(
                            viewModel = viewModel,
                            periodMode = periodMode,
                            periodOffset = route.periodOffset,
                            accountId = route.accountId,
                            onBack = { navController.safePopBackStack() }
                        )
                    } else {
                        var didRedirect by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFFF8FAFC))
                        )
                        LaunchedEffect(Unit) {
                            if (!didRedirect) {
                                didRedirect = true
                                navController.safePopBackStack()
                                viewModel.openPaywall(
                                    startFeatureId = PaywallFeatureIds.ADVANCED_ANALYTICS,
                                    reason = PaywallReason.GATED_TAP
                                )
                            }
                        }
                    }
                }
            }

            activePaywallTrigger?.let { trigger ->
                StatefulPiggyPaywallSheet(
                    trigger = trigger,
                    viewModel = viewModel,
                    onDismiss = { viewModel.dismissPaywall() },
                    onNewSubscriptionUnlocked = {
                        viewModel.dismissPaywall()
                        viewModel.triggerSubscriptionCelebration()
                    }
                )
            }

            if (showAppSubscriptionCelebration) {
                SubscriptionCelebrationOverlay(
                    onFinished = { viewModel.consumeSubscriptionCelebration() }
                )
            }

            val pendingAccomplishment by viewModel.pendingAccomplishment.collectAsState()
            val pendingStreakEvent by StreakManager.pendingCelebration.collectAsState()
            val pendingAchievementQueue by AchievementsManager.pendingUnlockQueue.collectAsState()
            val appContext = LocalContext.current
            val appCurrency by viewModel.appCurrency.collectAsState()

            var persistedStreakEvent by remember {
                mutableStateOf<StreakManager.StreakCelebrationEvent?>(
                    StreakManager.loadPendingCelebration(appContext)
                )
            }
            LaunchedEffect(pendingStreakEvent) {
                if (pendingStreakEvent != null) {
                    persistedStreakEvent = pendingStreakEvent
                }
            }

            val activeStreakCelebration = if (!isPreAuthFlow) {
                pendingStreakEvent ?: persistedStreakEvent
            } else {
                null
            }

            if (activeStreakCelebration != null) {
                StreakCelebrationFullScreen(
                    event = activeStreakCelebration,
                    onNext = {
                        StreakManager.consumePendingCelebration(appContext)
                        persistedStreakEvent = null
                    }
                )
            } else {
                pendingAccomplishment?.let { event ->
                    val subtitle = when (event) {
                        is PiggyLedgerViewModel.AccomplishmentEvent.GoalCompleted ->
                            stringResource(R.string.accomplishment_goal_subtitle, event.title)
                        is PiggyLedgerViewModel.AccomplishmentEvent.LoanPaidOff ->
                            stringResource(R.string.accomplishment_loan_subtitle, event.title)
                    }
                    AccomplishmentBottomSheet(
                        subtitle = subtitle,
                        onNext = {
                            viewModel.consumeAccomplishment()
                            navController.navigate(Screen.Settings(SettingsMode.RATING.name)) {
                                launchSingleTop = true
                            }
                        },
                        onDismiss = {
                            viewModel.consumeAccomplishment()
                        }
                    )
                } ?: if (!isPreAuthFlow && pendingAchievementQueue.isNotEmpty()) {
                    val unlockedBadge = pendingAchievementQueue.first()
                    val activeAchievementUserId = remember(unlockedBadge.definition.id, isAuthenticated) {
                        (
                            com.oryno.piggy_ledger.service.ClerkSyncAuthProvider.currentUserId()
                                ?: com.clerk.api.Clerk.user?.id
                            )?.trim()
                    }
                    LaunchedEffect(unlockedBadge.definition.id, activeAchievementUserId) {
                        AchievementsManager.markBadgeDisplayed(
                            context = appContext,
                            badgeId = unlockedBadge.definition.id,
                            userId = activeAchievementUserId
                        )
                    }
                    AchievementUnlockedBottomSheet(
                        badge = unlockedBadge,
                        isFreshUnlock = true,
                        currencyCode = appCurrency,
                        onDismiss = {
                            AchievementsManager.markBadgeDisplayed(
                                context = appContext,
                                badgeId = unlockedBadge.definition.id,
                                userId = activeAchievementUserId
                            )
                            AchievementsManager.consumeNextPendingUnlock()
                        }
                    )
                } else {
                    Unit
                }
            }
            }
        }
    }
}

@Composable
fun MainContainer(
    viewModel: PiggyLedgerViewModel,
    factory: ViewModelFactory,
    appNavController: NavHostController,
    shortcutAction: String? = null,
    onConsumeShortcut: () -> Unit = {},
    tabDeepLink: String? = null,
    onConsumeTabDeepLink: () -> Unit = {},
    onSignOutClick: () -> Unit = {}
) {
    val bottomNavController = rememberNavController()
    val bottomBackStackEntry by bottomNavController.currentBackStackEntryAsState()
    val currentTabName = remember(bottomBackStackEntry) {
        val dest = bottomBackStackEntry?.destination
        when {
            dest?.hasRoute(Screen.MyGoals::class) == true -> "my_goals"
            dest?.hasRoute(Screen.Loans::class) == true -> "loans"
            dest?.hasRoute(Screen.Accounts::class) == true -> "accounts"
            dest?.hasRoute(Screen.Analytics::class) == true -> "analytics"
            else -> "dashboard"
        }
    }
    val appContext = LocalContext.current
    val isPremium by viewModel.isPremium.collectAsState()
    val authUserEmail by viewModel.authUserEmail.collectAsState()
    val activeOverdue by viewModel.activeOverdueAlerts.collectAsState()
    val appCurrency by viewModel.appCurrency.collectAsState()
    val allAccounts by viewModel.linkableAccounts.collectAsState()
    var showAddTransactionSheet by remember { mutableStateOf(false) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val syncScope = rememberCoroutineScope()

    LaunchedEffect(authUserEmail, isPremium) {
        try {
            com.oryno.piggy_ledger.data.NotificationRemoteManager.syncHistoryFromServer(appContext)
        } catch (_: Exception) {
        }
        try {
            com.oryno.piggy_ledger.service.FcmTokenManager.syncTokenWithBackendIfSignedIn(
                context = appContext,
                explicitTier = isPremium,
                explicitEmail = authUserEmail.takeIf { it.isNotBlank() }
            )
        } catch (_: Exception) {
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                syncScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    try {
                        com.oryno.piggy_ledger.data.NotificationRemoteManager.syncHistoryFromServer(appContext)
                    } catch (_: Exception) {
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(tabDeepLink) {
        if (!tabDeepLink.isNullOrBlank()) {
            val targetRoute: Any = when (tabDeepLink) {
                "goals", "savings_goals", "my_goals" -> Screen.MyGoals
                "loans" -> Screen.Loans
                "accounts" -> Screen.Accounts
                "analytics" -> Screen.Analytics
                else -> Screen.Dashboard
            }
            bottomNavController.navigate(targetRoute) {
                popUpTo(bottomNavController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
            onConsumeTabDeepLink()
        }
    }

    LaunchedEffect(shortcutAction) {
        if (shortcutAction != null) {
            when (shortcutAction) {
                "add_transaction" -> {
                    PiggyAnalytics.trackEvent("app_shortcut_used", mapOf("shortcut_action" to shortcutAction))
                    bottomNavController.navigateToTopLevelTab(Screen.Dashboard)
                    showAddTransactionSheet = true
                    onConsumeShortcut()
                }
                "savings_goals" -> {
                    PiggyAnalytics.trackEvent("app_shortcut_used", mapOf("shortcut_action" to shortcutAction))
                    bottomNavController.navigate(Screen.MyGoals) {
                        popUpTo(bottomNavController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                    onConsumeShortcut()
                }
                "analytics" -> {
                    PiggyAnalytics.trackEvent("app_shortcut_used", mapOf("shortcut_action" to shortcutAction))
                    bottomNavController.navigate(Screen.Analytics) {
                        popUpTo(bottomNavController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                    onConsumeShortcut()
                }
                "loans" -> {
                    PiggyAnalytics.trackEvent("app_shortcut_used", mapOf("shortcut_action" to shortcutAction))
                    bottomNavController.navigate(Screen.Loans) {
                        popUpTo(bottomNavController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                    onConsumeShortcut()
                }
                "subscriptions" -> {
                    PiggyAnalytics.trackEvent("app_shortcut_used", mapOf("shortcut_action" to shortcutAction))
                    appNavController.navigate(Screen.Subscriptions) {
                        launchSingleTop = true
                    }
                    onConsumeShortcut()
                }
            }
        }
    }
    
    var isDrawerOpen by remember { mutableStateOf(false) }
    var isDraggingDrawer by remember { mutableStateOf(false) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val drawerAnimatable = remember { Animatable(0f) }
    val drawerScope = rememberCoroutineScope()
    val drawerSpring = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 950f,
            visibilityThreshold = 0.002f
        )
    }

    BackHandler(enabled = isDrawerOpen) {
        PiggyAnalytics.trackDrawerStateChanged(false, "back", currentTabName)
        isDrawerOpen = false
    }

    LaunchedEffect(isDrawerOpen, isDraggingDrawer) {
        if (!isDraggingDrawer) {
            val target = if (isDrawerOpen) 1f else 0f
            if (drawerAnimatable.targetValue != target || abs(drawerAnimatable.value - target) > 0.001f) {
                drawerAnimatable.animateTo(
                    targetValue = target,
                    animationSpec = drawerSpring
                )
            }
        }
    }

    val responsive = rememberResponsiveSpec()
    val drawerWidth = if (responsive.isTablet) {
        300.dp
    } else {
        (responsive.width * 0.72f).coerceIn(200.dp, 280.dp)
    }
    val drawerHorizontalPadding = if (responsive.isCompactWidth) 12.dp else 18.dp
    val drawerBottomPadding = if (responsive.isCompactHeight) 12.dp else 22.dp
    val density = LocalDensity.current
    val drawerWidthPx = with(density) { drawerWidth.toPx() }
    val drawerCardShape = remember { RoundedCornerShape(24.dp) }
    val isDrawerVisible by remember {
        derivedStateOf { drawerAnimatable.value > 0.002f }
    }
    var totalDrag by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("drawer_backdrop")
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF090A0F),
                        Color(0xFF13151E)
                    )
                )
            )
    ) {
        // Main Content Layer (GPU-transformed during drawer animation without recomposing children)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(drawerWidthPx, isRtl) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            totalDrag = 0f
                            isDraggingDrawer = true
                        },
                        onDragEnd = {
                            if (!isDraggingDrawer) return@detectHorizontalDragGestures
                            val currentProgress = drawerAnimatable.value
                            val shouldOpen = if (isRtl) {
                                when {
                                    totalDrag < -72f -> true
                                    totalDrag > 72f -> false
                                    else -> currentProgress > 0.45f
                                }
                            } else {
                                when {
                                    totalDrag > 72f -> true
                                    totalDrag < -72f -> false
                                    else -> currentProgress > 0.45f
                                }
                            }
                            if (shouldOpen != isDrawerOpen) {
                                PiggyAnalytics.trackDrawerStateChanged(shouldOpen, "swipe", currentTabName)
                            }
                            isDraggingDrawer = false
                            isDrawerOpen = shouldOpen
                            drawerScope.launch {
                                drawerAnimatable.animateTo(
                                    targetValue = if (shouldOpen) 1f else 0f,
                                    animationSpec = drawerSpring
                                )
                            }
                        },
                        onDragCancel = {
                            if (!isDraggingDrawer) return@detectHorizontalDragGestures
                            val shouldOpen = drawerAnimatable.value > 0.5f
                            if (shouldOpen != isDrawerOpen) {
                                PiggyAnalytics.trackDrawerStateChanged(shouldOpen, "swipe", currentTabName)
                            }
                            isDraggingDrawer = false
                            isDrawerOpen = shouldOpen
                            drawerScope.launch {
                                drawerAnimatable.animateTo(
                                    targetValue = if (shouldOpen) 1f else 0f,
                                    animationSpec = drawerSpring
                                )
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (!isDraggingDrawer) return@detectHorizontalDragGestures
                            change.consume()
                            totalDrag += dragAmount
                            if (drawerWidthPx > 0f) {
                                val deltaProgress = if (isRtl) -dragAmount / drawerWidthPx else dragAmount / drawerWidthPx
                                val nextProgress = (drawerAnimatable.value + deltaProgress).coerceIn(0f, 1f)
                                drawerScope.launch {
                                    drawerAnimatable.snapTo(nextProgress)
                                }
                            }
                        }
                    )
                }
                .graphicsLayer {
                    val p = drawerAnimatable.value
                    val scale = 1f - (p * 0.16f)
                    scaleX = scale
                    scaleY = scale
                    translationX = if (isRtl) -(p * drawerWidthPx) else (p * drawerWidthPx)
                    rotationY = if (isRtl) p * 8f else -p * 8f
                    cameraDistance = 16f * density.density
                    shadowElevation = if (p > 0.002f) (24f * density.density * p) else 0f
                    ambientShadowColor = Color.Black.copy(alpha = 0.30f)
                    spotShadowColor = Color.Black.copy(alpha = 0.40f)
                    shape = drawerCardShape
                    clip = p > 0.002f
                }
                .background(MaterialTheme.colorScheme.background)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = bottomNavController,
                    startDestination = Screen.Dashboard,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable<Screen.Dashboard> {
                        LaunchedEffect(Unit) {
                            PiggyAnalytics.trackScreen("dashboard")
                        }
                        DashboardScreen(
                            viewModel = viewModel,
                            onMenuClick = {
                                PiggyAnalytics.trackDrawerStateChanged(true, "button", currentTabName)
                                isDrawerOpen = true
                            },
                            onNavigateToCreateGoal = { appNavController.navigate(Screen.CreateGoal) },
                            onNavigateToMyGoals = { bottomNavController.navigateToTopLevelTab(Screen.MyGoals) },
                            onNavigateToGoal = { id -> appNavController.navigate(Screen.GoalDetail(id)) },
                            onNavigateToLoans = { bottomNavController.navigateToTopLevelTab(Screen.Loans) },
                            onNavigateToAccounts = { bottomNavController.navigateToTopLevelTab(Screen.Accounts) },
                            onNavigateToAnalytics = { bottomNavController.navigateToTopLevelTab(Screen.Analytics) },
                            onNavigateToSettingsPro = {
                                appNavController.navigate(Screen.Settings(SettingsMode.PRO.name))
                            },
                            onNavigateToStreak = { appNavController.navigate(Screen.StreakAchievements) },
                            onNotificationsClick = { appNavController.navigate(Screen.Notifications) },
                            onNavigateToServicesHub = { appNavController.navigate(Screen.ServicesHub) },
                            onNavigateToTransfer = { appNavController.navigate(Screen.TransferMoney) },
                            onNavigateToSubscriptions = { appNavController.navigate(Screen.Subscriptions) },
                            onNavigateToWealth = { appNavController.navigate(Screen.WealthCommodities) },
                            onOpenCardStyle = { accountId ->
                                appNavController.navigate(Screen.ChooseCardStyle(accountId))
                            }
                        )
                    }
                    
                    composable<Screen.MyGoals> {
                        LaunchedEffect(Unit) {
                            PiggyAnalytics.trackScreen("my_goals")
                        }
                        MyGoalsScreen(
                            viewModel = viewModel,
                            onNavigateToGoal = { id -> appNavController.navigate(Screen.GoalDetail(id)) },
                            onNavigateToCreateGoal = { appNavController.navigate(Screen.CreateGoal) },
                            onBack = { bottomNavController.safePopOrGoHome() }
                        )
                    }
                    
                    composable<Screen.Loans> {
                        LaunchedEffect(Unit) {
                            PiggyAnalytics.trackScreen("loans")
                        }
                        LoansScreen(
                            viewModel = viewModel,
                            onBack = { bottomNavController.safePopOrGoHome() }
                        )
                    }

                    composable<Screen.Accounts> {
                        LaunchedEffect(Unit) {
                            PiggyAnalytics.trackScreen("accounts")
                        }
                        AccountsScreen(
                            viewModel = viewModel,
                            onNavigateToAddAccount = { appNavController.navigate(Screen.AddAccount) },
                            onNavigateToEditAccount = { id -> appNavController.navigate(Screen.EditAccount(id)) },
                            onBack = { bottomNavController.safePopOrGoHome() },
                            onNavigateToSettingsPro = {
                                if (viewModel.isPremium.value) {
                                    appNavController.navigate(Screen.Settings(SettingsMode.PRO.name))
                                } else {
                                    viewModel.openPaywall(
                                        startFeatureId = PaywallFeatureIds.UNLIMITED_ACCOUNTS,
                                        reason = PaywallReason.EXPLORE
                                    )
                                }
                            },
                            onNavigateToTransfer = { appNavController.navigate(Screen.TransferMoney) },
                            onNavigateToAllTransactions = { accountId ->
                                appNavController.navigate(Screen.AllTransactions(accountId = accountId))
                            }
                        )
                    }

                    composable<Screen.Analytics> {
                        LaunchedEffect(Unit) {
                            PiggyAnalytics.trackScreen("analytics")
                        }
                        AnalyticsScreen(
                            viewModel = viewModel,
                            onBack = { bottomNavController.safePopOrGoHome() },
                            onOpenShareVelocityChart = { mode, offset, accId ->
                                if (viewModel.isPremium.value) {
                                    appNavController.navigate(
                                        Screen.SpendingVelocityChart(
                                            periodModeName = mode.name,
                                            periodOffset = offset,
                                            accountId = accId
                                        )
                                    )
                                } else {
                                    viewModel.openPaywall(
                                        startFeatureId = PaywallFeatureIds.ADVANCED_ANALYTICS,
                                        reason = PaywallReason.GATED_TAP
                                    )
                                }
                            },
                            onOpenMainPaywall = {
                                appNavController.navigate(Screen.Settings(SettingsMode.PRO.name))
                            }
                        )
                    }
                }

                FloatingNavBar(
                    navController = bottomNavController,
                    onTabSelected = { target ->
                        PiggyAnalytics.trackNavTabSelected(target, currentTabName)
                    },
                    onAiClick = {
                        PiggyAnalytics.trackAiFabClicked(currentTabName)
                        appNavController.navigate(Screen.AiChat)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )

                // Overlay to intercept clicks and dismiss drawer when it is open
                if (isDrawerVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    PiggyAnalytics.trackDrawerStateChanged(false, "overlay", currentTabName)
                                    isDrawerOpen = false
                                }
                            )
                    )
                }
            }
        }

        // Drawer Menu Layer (Rendered on top but restricted to left side, animated purely in graphicsLayer)
        if (isDrawerVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxHeight()
                    .width(drawerWidth)
                    .graphicsLayer {
                        val p = drawerAnimatable.value
                        alpha = p
                        translationX = (if (isRtl) 48f else -48f) * (1f - p)
                    }
                    .statusBarsPadding()
                    .padding(top = 8.dp, bottom = drawerBottomPadding, start = drawerHorizontalPadding, end = drawerHorizontalPadding)
            ) {
                DrawerSettingsContent(
                    viewModel = viewModel,
                    appNavController = appNavController,
                    currentScreen = currentTabName,
                    onClose = {
                        PiggyAnalytics.trackDrawerStateChanged(false, "item_navigation", currentTabName)
                        isDrawerOpen = false
                    },
                    onSignOutClick = onSignOutClick
                )
            }
        }

        // Premium In-App Deadline Alert
        AnimatedVisibility(
            visible = activeOverdue.isNotEmpty(),
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            activeOverdue.firstOrNull()?.let { (loan, remainingAmount) ->
                DeadlineInAppAlert(
                    loanName = loan.contactName,
                    amount = remainingAmount,
                    currencySymbol = getCurrencySymbol(appCurrency),
                    onDismiss = {
                        PiggyAnalytics.trackDashboardAction("deadline_alert_dismissed")
                        viewModel.dismissOverdueLoanAlert(loan)
                    },
                    onAction = {
                        PiggyAnalytics.trackDashboardAction("deadline_alert_clicked")
                        viewModel.dismissOverdueLoanAlert(loan)
                        bottomNavController.navigate(Screen.Loans)
                    }
                )
            }
        }

        if (showAddTransactionSheet) {
            AddTransactionScreen(
                viewModel = viewModel,
                selectedAccountId = null,
                accounts = allAccounts,
                onDismiss = { showAddTransactionSheet = false },
                onNavigateToAddAccount = {
                    showAddTransactionSheet = false
                    appNavController.navigate(Screen.AddAccount)
                },
                onNavigateToSettingsPro = {
                    viewModel.openPaywall(
                        startFeatureId = PaywallFeatureIds.CUSTOM_CATEGORIES,
                        reason = PaywallReason.GATED_TAP
                    )
                }
            )
        }
    }
}

@Composable
fun DeadlineInAppAlert(
    loanName: String,
    amount: Double,
    currencySymbol: String = "$",
    onDismiss: () -> Unit,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("deadline_in_app_alert")
            .clickable { onAction() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NavyDark),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = BorderStroke(1.dp, PinkPrimary.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(PinkPrimary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PriorityHigh,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.deadline_title),
                    color = PinkPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                val formattedAmount = remember(amount) {
                    try {
                        String.format(java.util.Locale.US, "%.2f", amount)
                    } catch (e: Exception) {
                        amount.toString()
                    }
                }
                Text(
                    text = stringResource(R.string.repayment_deadline_over, loanName, "$currencySymbol$formattedAmount"),
                    color = Color.White,
                    fontSize = 13.sp,
                    maxLines = 2
                )
            }
            
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_deadline_alert_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = Color.White.copy(alpha = 0.5f)
                )
            }
        }
    }
}

internal data class NavBarResponsiveMetrics(
    val outerHorizontalPad: androidx.compose.ui.unit.Dp,
    val pillInnerHorizontalPad: androidx.compose.ui.unit.Dp,
    val pillInnerVerticalPad: androidx.compose.ui.unit.Dp,
    val pillCornerRadius: androidx.compose.ui.unit.Dp,
    val bottomPadding: androidx.compose.ui.unit.Dp,
    val topPadding: androidx.compose.ui.unit.Dp,
    val itemSpacing: androidx.compose.ui.unit.Dp,
    val selectedHorizontalPad: androidx.compose.ui.unit.Dp,
    val unselectedHorizontalPad: androidx.compose.ui.unit.Dp,
    val itemVerticalPad: androidx.compose.ui.unit.Dp,
    val iconSize: androidx.compose.ui.unit.Dp,
    val labelStartPad: androidx.compose.ui.unit.Dp,
    val baseFontSp: Float,
    val maxLabelWidth: androidx.compose.ui.unit.Dp,
    val maxAllowedFontScale: Float
)

internal fun computeNavBarMetrics(
    availableWidthDp: Float,
    screenHeightDp: Float,
    isTablet: Boolean
): NavBarResponsiveMetrics {
    val isUltraCompact = availableWidthDp < 335f
    val isTiny = availableWidthDp < 365f
    val isCompact = availableWidthDp < 410f
    val isWide = availableWidthDp >= 520f
    val isCompactHeight = screenHeightDp < 640f

    val outerHorizontalPad = when {
        isTablet -> 24.dp
        isUltraCompact -> 4.dp
        isTiny -> 6.dp
        isCompact -> 8.dp
        else -> 12.dp
    }
    val pillInnerHorizontalPad = when {
        isUltraCompact -> 3.dp
        isTiny -> 4.dp
        isCompact -> 5.dp
        else -> 6.dp
    }
    val pillInnerVerticalPad = when {
        isUltraCompact || isCompactHeight -> 3.dp
        isTiny -> 4.dp
        else -> 6.dp
    }
    val pillCornerRadius = when {
        isUltraCompact -> 26.dp
        isTiny -> 28.dp
        isCompact -> 30.dp
        else -> 32.dp
    }
    val bottomPadding = when {
        isUltraCompact || isCompactHeight -> 6.dp
        isTiny -> 9.dp
        isCompact -> 12.dp
        else -> 14.dp
    }
    val topPadding = if (isUltraCompact || isCompactHeight) 4.dp else 8.dp
    val itemSpacing = when {
        isTiny -> 1.dp
        isWide -> 3.dp
        else -> 2.dp
    }
    val selectedHorizontalPad = when {
        isUltraCompact -> 7.dp
        isTiny -> 9.dp
        isCompact -> 11.dp
        isWide -> 16.dp
        else -> 13.dp
    }
    val unselectedHorizontalPad = when {
        isUltraCompact -> 2.dp
        isTiny -> 2.5.dp
        else -> 4.dp
    }
    val itemVerticalPad = if (isTiny || isCompactHeight) 6.dp else 10.dp
    val iconSize = when {
        isUltraCompact -> 17.dp
        isTiny -> 18.dp
        isCompact -> 20.dp
        isWide -> 23.dp
        else -> 21.dp
    }
    val labelStartPad = when {
        isUltraCompact -> 3.dp
        isTiny -> 4.dp
        isCompact -> 5.dp
        else -> 6.dp
    }
    val baseFontSp = when {
        isUltraCompact -> 9.8f
        isTiny -> 10.6f
        isCompact -> 11.6f
        isWide -> 13.5f
        else -> 12.5f
    }
    val maxLabelWidth = when {
        isUltraCompact -> 54.dp
        isTiny -> 64.dp
        isCompact -> 76.dp
        isWide -> 112.dp
        else -> 90.dp
    }
    val maxAllowedFontScale = when {
        isTiny -> 1.08f
        isCompact -> 1.15f
        else -> 1.25f
    }

    return NavBarResponsiveMetrics(
        outerHorizontalPad = outerHorizontalPad,
        pillInnerHorizontalPad = pillInnerHorizontalPad,
        pillInnerVerticalPad = pillInnerVerticalPad,
        pillCornerRadius = pillCornerRadius,
        bottomPadding = bottomPadding,
        topPadding = topPadding,
        itemSpacing = itemSpacing,
        selectedHorizontalPad = selectedHorizontalPad,
        unselectedHorizontalPad = unselectedHorizontalPad,
        itemVerticalPad = itemVerticalPad,
        iconSize = iconSize,
        labelStartPad = labelStartPad,
        baseFontSp = baseFontSp,
        maxLabelWidth = maxLabelWidth,
        maxAllowedFontScale = maxAllowedFontScale
    )
}

internal fun computeNavBarItemFontSp(
    metrics: NavBarResponsiveMetrics,
    labelLength: Int,
    fontScale: Float
): Float {
    val lengthAdjustment = when {
        labelLength >= 8 && metrics.baseFontSp <= 11f -> 0.90f
        labelLength >= 8 && metrics.baseFontSp <= 12f -> 0.94f
        else -> 1f
    }
    val adjusted = metrics.baseFontSp * lengthAdjustment
    return if (fontScale > metrics.maxAllowedFontScale && fontScale > 0f) {
        adjusted * (metrics.maxAllowedFontScale / fontScale)
    } else {
        adjusted
    }
}

@Composable
fun FloatingNavBar(
    navController: NavHostController,
    onTabSelected: (String) -> Unit = {},
    onAiClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val homeLabel = stringResource(R.string.nav_label_home)
    val goalsLabel = stringResource(R.string.nav_goals)
    val loansLabel = stringResource(R.string.nav_label_loans)
    val banksLabel = stringResource(R.string.nav_label_banks)
    val insightsLabel = stringResource(R.string.nav_label_insights)
    val aiLabel = stringResource(R.string.nav_label_ai)

    val items = remember(homeLabel, goalsLabel, loansLabel, banksLabel, insightsLabel, aiLabel) {
        listOf(
            NavItem(Screen.Dashboard, R.drawable.ic_nav_home, homeLabel, "dashboard"),
            NavItem(Screen.MyGoals, R.drawable.ic_nav_goals, goalsLabel, "my_goals"),
            NavItem(Screen.Loans, R.drawable.ic_nav_loans, loansLabel, "loans"),
            NavItem(Screen.Accounts, R.drawable.ic_nav_accounts, banksLabel, "accounts"),
            NavItem(Screen.Analytics, R.drawable.ic_nav_analytics, insightsLabel, "analytics"),
            NavItem(Screen.AiChat, R.drawable.ic_nav_ai, aiLabel, "ai", isActionOnly = true)
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val responsive = rememberResponsiveSpec()

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        val metrics = remember(maxWidth, responsive.height, responsive.isTablet) {
            computeNavBarMetrics(
                availableWidthDp = maxWidth.value,
                screenHeightDp = responsive.height.value,
                isTablet = responsive.isTablet
            )
        }
        val pillShape = remember(metrics.pillCornerRadius) {
            RoundedCornerShape(metrics.pillCornerRadius)
        }

        if (!responsive.isTablet) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFDBEAFE).copy(alpha = 0.08f),
                                Color(0xFFDCE7F7).copy(alpha = 0.34f),
                                Color(0xFFEFF6FF).copy(alpha = 0.68f)
                            )
                        )
                    )
            )
        }

        Row(
            modifier = Modifier
                .then(
                    if (responsive.isTablet) Modifier.widthIn(max = 620.dp).fillMaxWidth()
                    else Modifier.fillMaxWidth()
                )
                .padding(horizontal = metrics.outerHorizontalPad)
                .navigationBarsPadding()
                .padding(bottom = metrics.bottomPadding, top = metrics.topPadding)
                .shadow(
                    elevation = 16.dp,
                    shape = pillShape,
                    ambientColor = Color(0xFF0F172A).copy(alpha = 0.14f),
                    spotColor = Color(0xFF2563EB).copy(alpha = 0.18f)
                )
                .clip(pillShape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFF6FAFF).copy(alpha = 0.88f),
                            Color(0xFFEAF2FE).copy(alpha = 0.84f),
                            Color(0xFFDCEAFE).copy(alpha = 0.86f)
                        )
                    )
                )
                .border(
                    BorderStroke(
                        width = 1.2.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.94f),
                                Color(0xFF93C5FD).copy(alpha = 0.55f)
                            )
                        )
                    ),
                    pillShape
                )
                .padding(
                    horizontal = metrics.pillInnerHorizontalPad,
                    vertical = metrics.pillInnerVerticalPad
                )
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
            horizontalArrangement = Arrangement.spacedBy(metrics.itemSpacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = !item.isActionOnly &&
                    currentDestination?.hierarchy?.any { it.hasRoute(item.screen::class) } == true

                NavBarItem(
                    item = item,
                    isSelected = isSelected,
                    metrics = metrics,
                    modifier = if (isSelected) Modifier else Modifier.weight(1f),
                    onClick = {
                        if (item.isActionOnly) {
                            onAiClick()
                        } else {
                            onTabSelected(item.analyticsKey)
                            navController.navigateToTopLevelTab(item.screen)
                        }
                    }
                )
            }
        }
    }
}

data class NavItem(
    val screen: Screen,
    val icon: Int,
    val label: String,
    val analyticsKey: String = "",
    val isActionOnly: Boolean = false
)

@Composable
internal fun NavBarItem(
    item: NavItem,
    isSelected: Boolean,
    metrics: NavBarResponsiveMetrics,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val density = LocalDensity.current
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) PinkPrimary else Color.Transparent,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "NavItemBgColor"
    )
    val tintColor by animateColorAsState(
        targetValue = if (isSelected) Color.White else Color(0xFF0F172A).copy(alpha = 0.78f),
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "NavItemTintColor"
    )

    val horizontalPad = if (isSelected) metrics.selectedHorizontalPad else metrics.unselectedHorizontalPad
    val itemFontSp = remember(metrics, item.label.length, density.fontScale) {
        computeNavBarItemFontSp(
            metrics = metrics,
            labelLength = item.label.length,
            fontScale = density.fontScale
        )
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = horizontalPad, vertical = metrics.itemVerticalPad)
            .testTag(if (item.isActionOnly) "nav_ai_fab" else "nav_tab_${item.analyticsKey}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(id = item.icon),
            contentDescription = item.label,
            tint = tintColor,
            modifier = Modifier.size(metrics.iconSize)
        )
        AnimatedVisibility(
            visible = isSelected,
            enter = expandHorizontally(
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                expandFrom = Alignment.Start
            ) + fadeIn(animationSpec = tween(durationMillis = 200, delayMillis = 45)),
            exit = shrinkHorizontally(
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Start
            ) + fadeOut(animationSpec = tween(durationMillis = 120))
        ) {
            Text(
                text = item.label,
                color = Color.White,
                fontSize = itemFontSp.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = metrics.labelStartPad)
                    .widthIn(max = metrics.maxLabelWidth)
            )
        }
    }
}

@Composable
fun DrawerSettingsContent(
    viewModel: PiggyLedgerViewModel,
    appNavController: NavHostController,
    currentScreen: String = "dashboard",
    onClose: () -> Unit,
    onSignOutClick: () -> Unit = {}
) {
    val authUserName by viewModel.authUserName.collectAsState()
    val authUserEmail by viewModel.authUserEmail.collectAsState()
    val authUserPhotoUrl by viewModel.authUserPhotoUrl.collectAsState()
    val pendingTransactions by viewModel.allPendingTransactions.collectAsState()

    val userFullName = authUserName.ifBlank { "User" }
    val userEmail = authUserEmail.ifBlank { "user@example.com" }

    val context = LocalContext.current

    val responsive = rememberResponsiveSpec()
    val drawerWidth = if (responsive.isTablet) 300.dp else (responsive.width * 0.72f).coerceIn(200.dp, 280.dp)
    val isCompactW = drawerWidth < 235.dp
    val isCompactH = responsive.isCompactHeight
    val isCompact = isCompactW || isCompactH

    val avatarSize = if (isCompact) 38.dp else 48.dp
    val avatarIconSize = if (isCompact) 20.dp else 24.dp
    val profileNameSize = if (isCompactW) 14.sp else 16.sp
    val profileEmailSize = if (isCompactW) 10.sp else 11.sp
    val menuFontSize = if (isCompact) 13.sp else 15.sp
    val menuVerticalPad = if (isCompactH) 7.dp else 10.dp
    val badgeSize = if (isCompact) 18.dp else 22.dp
    val badgeFontSize = if (isCompact) 10.sp else 11.sp
    val signOutVerticalPad = if (isCompactH) 11.dp else 14.dp
    val signOutFontSize = if (isCompactW) 13.5.sp else 15.sp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Spacer(modifier = Modifier.height(if (isCompactH) 8.dp else 16.dp))

                // Profile Info Row
                val navigateToProfile = {
                    PiggyAnalytics.trackDrawerItemClicked("profile", currentScreen)
                    onClose()
                    appNavController.navigate(Screen.Settings(SettingsMode.PROFILE.name))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = navigateToProfile)
                        .padding(vertical = 4.dp)
                        .padding(bottom = if (isCompactH) 8.dp else 16.dp)
                        .testTag("drawer_profile_header"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactW) 8.dp else 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(avatarSize)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .clickable(onClick = navigateToProfile)
                            .testTag("drawer_profile_image"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (authUserPhotoUrl.isNotBlank()) {
                            AsyncImage(
                                model = authUserPhotoUrl,
                                contentDescription = "Profile",
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Profile",
                                tint = Color.White,
                                modifier = Modifier.size(avatarIconSize)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userFullName,
                            color = Color.White,
                            fontSize = profileNameSize,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Text(
                            text = userEmail,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = profileEmailSize,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }

                // Grouped minimalist card layout for softer visual hierarchy
                val activityItems = listOf(
                    DrawerMenuItem(
                        title = stringResource(R.string.pending_transactions),
                        analyticsKey = "pending_transactions",
                        badgeCount = pendingTransactions.size,
                        onClick = {
                            onClose()
                            appNavController.navigate(Screen.PendingTransactions)
                        }
                    ),
                    DrawerMenuItem(
                        title = stringResource(R.string.account_identifiers),
                        analyticsKey = "account_identifiers",
                        onClick = {
                            onClose()
                            appNavController.navigate(Screen.Settings(SettingsMode.ACCOUNT_IDENTIFIERS.name))
                        }
                    )
                )

                val preferenceItems = listOf(
                    DrawerMenuItem(
                        title = stringResource(R.string.language),
                        analyticsKey = "language",
                        onClick = {
                            onClose()
                            appNavController.navigate(Screen.Settings(SettingsMode.LANGUAGE.name))
                        }
                    ),
                    /* DrawerMenuItem(
                        title = stringResource(R.string.currency),
                        analyticsKey = "currency",
                        onClick = {
                            onClose()
                            appNavController.navigate(Screen.Settings(SettingsMode.CURRENCY.name))
                        }
                    ), */
                    DrawerMenuItem(
                        title = stringResource(R.string.backup_data),
                        analyticsKey = "backup_data",
                        onClick = {
                            onClose()
                            appNavController.navigate(Screen.Settings(SettingsMode.BACKUP.name))
                        }
                    ),
                    DrawerMenuItem(
                        title = stringResource(R.string.security),
                        analyticsKey = "security",
                        onClick = {
                            onClose()
                            appNavController.navigate(Screen.Settings(SettingsMode.SECURITY.name))
                        }
                    ),
                    DrawerMenuItem(
                        title = stringResource(R.string.big_logo_logos),
                        analyticsKey = "app_logos",
                        onClick = {
                            onClose()
                            appNavController.navigate(Screen.AppLogos)
                        }
                    ),
                    DrawerMenuItem(
                        title = stringResource(R.string.piggy_ledger_pro),
                        analyticsKey = "pro",
                        onClick = {
                            onClose()
                            appNavController.navigate(Screen.Settings(SettingsMode.PRO.name))
                        }
                    )
                )

                val moreItems = listOf(
                    DrawerMenuItem(
                        title = stringResource(R.string.give_feedback),
                        analyticsKey = "give_feedback",
                        onClick = {
                            onClose()
                            appNavController.navigate(Screen.Settings(SettingsMode.FEEDBACK.name))
                        }
                    ),
                    DrawerMenuItem(
                        title = stringResource(R.string.rate_app),
                        analyticsKey = "rate_app",
                        onClick = {
                            onClose()
                            appNavController.navigate(Screen.Settings(SettingsMode.RATING.name))
                        }
                    ),
                    DrawerMenuItem(
                        title = stringResource(R.string.share_app),
                        analyticsKey = "share_app",
                        onClick = {
                            onClose()
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, "Check out Piggy Ledger! https://play.google.com/store/apps/details?id=com.oryno.piggy_ledger")
                                type = "text/plain"
                            }
                            val shareIntent = Intent.createChooser(sendIntent, null)
                            context.startActivity(shareIntent)
                        }
                    ),
                    DrawerMenuItem(
                        title = stringResource(R.string.about_menu_title),
                        analyticsKey = "about",
                        onClick = {
                            onClose()
                            appNavController.navigate(Screen.About)
                        }
                    )
                )

                val sectionGap = if (isCompactH) 10.dp else 14.dp
                Column(
                    verticalArrangement = Arrangement.spacedBy(sectionGap),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 2.dp)
                ) {
                    DrawerMenuGroupCard(
                        items = activityItems,
                        currentScreen = currentScreen,
                        menuFontSize = menuFontSize,
                        menuVerticalPad = menuVerticalPad,
                        badgeSize = badgeSize,
                        badgeFontSize = badgeFontSize
                    )

                    DrawerMenuGroupCard(
                        items = preferenceItems,
                        currentScreen = currentScreen,
                        menuFontSize = menuFontSize,
                        menuVerticalPad = menuVerticalPad,
                        badgeSize = badgeSize,
                        badgeFontSize = badgeFontSize
                    )

                    DrawerMenuGroupCard(
                        items = moreItems,
                        currentScreen = currentScreen,
                        menuFontSize = menuFontSize,
                        menuVerticalPad = menuVerticalPad,
                        badgeSize = badgeSize,
                        badgeFontSize = badgeFontSize
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactH) 8.dp else 12.dp))

            // Bottom section: Logout Button
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable {
                        PiggyAnalytics.trackDrawerItemClicked("sign_out", currentScreen)
                        onClose()
                        onSignOutClick()
                    },
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = signOutVerticalPad),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.auth_sign_out),
                        color = Color(0xFFFB7185),
                        fontSize = signOutFontSize,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
}

data class DrawerMenuItem(
    val title: String,
    val analyticsKey: String = "",
    val badgeCount: Int = 0,
    val onClick: () -> Unit
)

@Composable
private fun DrawerMenuGroupCard(
    items: List<DrawerMenuItem>,
    currentScreen: String,
    menuFontSize: androidx.compose.ui.unit.TextUnit,
    menuVerticalPad: androidx.compose.ui.unit.Dp,
    badgeSize: androidx.compose.ui.unit.Dp,
    badgeFontSize: androidx.compose.ui.unit.TextUnit
) {
    val cardShape = remember { RoundedCornerShape(16.dp) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.12f),
                shape = cardShape
            )
    ) {
        items.forEachIndexed { index, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (item.analyticsKey.isNotBlank()) {
                            PiggyAnalytics.trackDrawerItemClicked(item.analyticsKey, currentScreen)
                        }
                        item.onClick()
                    }
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(vertical = menuVerticalPad, horizontal = 14.dp)
                    .testTag("drawer_item_${item.analyticsKey}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = menuFontSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (item.badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .size(badgeSize)
                            .clip(CircleShape)
                            .background(PinkPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.badgeCount.toString(),
                            color = Color.White,
                            fontSize = badgeFontSize,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            if (index < items.lastIndex) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        }
    }
}

