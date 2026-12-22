package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanPayment
import com.oryno.piggy_ledger.data.LoanType
import com.oryno.piggy_ledger.data.SubscriptionEntity
import com.oryno.piggy_ledger.data.Transaction
import com.oryno.piggy_ledger.service.DeadlineAndReminderUtils
import com.oryno.piggy_ledger.ui.analytics.AccountSelectorSheet
import com.oryno.piggy_ledger.ui.analytics.AccountSpendingItem
import com.oryno.piggy_ledger.ui.analytics.CategoriesBreakdownSheet
import com.oryno.piggy_ledger.ui.analytics.CategoryBreakdownItem
import com.oryno.piggy_ledger.ui.analytics.CategoryBreakdownRow
import com.oryno.piggy_ledger.ui.analytics.CategoryLimitEditorSheet
import com.oryno.piggy_ledger.ui.analytics.EditMonthlyBudgetSheet
import com.oryno.piggy_ledger.ui.analytics.IncomeNetDualBarChart
import com.oryno.piggy_ledger.ui.analytics.InsightsPalette
import com.oryno.piggy_ledger.ui.analytics.InsightsPeriodMode
import com.oryno.piggy_ledger.ui.analytics.PeriodModeSheet
import com.oryno.piggy_ledger.ui.analytics.SegmentedCategoryBar
import com.oryno.piggy_ledger.ui.analytics.SpentCapsuleBarChart
import com.oryno.piggy_ledger.ui.analytics.buildCategoryBreakdown
import com.oryno.piggy_ledger.ui.analytics.buildIncomeNetSeries
import com.oryno.piggy_ledger.ui.analytics.buildSpentBarPoints
import com.oryno.piggy_ledger.ui.analytics.computeInsightsWindow
import com.oryno.piggy_ledger.ui.paywall.PaywallFeatureIds
import com.oryno.piggy_ledger.ui.paywall.PaywallReason
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit,
    onOpenShareVelocityChart: (InsightsPeriodMode, Int, String?) -> Unit = { _, _, _ -> },
    onOpenMainPaywall: () -> Unit = {}
) {
    val isPremium by viewModel.isPremium.collectAsStateWithLifecycle()
    val userAccounts by viewModel.userAccounts.collectAsState()
    val allTransactionsRaw by viewModel.allAccountTransactions.collectAsState()
    val isPrivacyMode by viewModel.isPrivacyModeEnabled.collectAsState()
    val appCurrency by viewModel.appCurrency.collectAsState()
    val monthlyBudget by viewModel.monthlyBudget.collectAsState()
    val categoryLimits by viewModel.categoryLimits.collectAsState()
    val subscriptions by viewModel.allSubscriptions.collectAsState()
    val goals by viewModel.goals.collectAsState()
    val goalTransactions by viewModel.allTransactions.collectAsState()
    val loans by viewModel.loans.collectAsState()
    val loanPayments by viewModel.allLoanPayments.collectAsState()

    AnalyticsScreenContent(
        isPremium = isPremium,
        userAccounts = userAccounts,
        allTransactionsRaw = allTransactionsRaw,
        isPrivacyMode = isPrivacyMode,
        appCurrency = appCurrency,
        monthlyBudget = monthlyBudget,
        categoryLimits = categoryLimits,
        subscriptions = subscriptions,
        goals = goals,
        goalTransactions = goalTransactions,
        loans = loans,
        loanPayments = loanPayments,
        onBack = onBack,
        onOpenShareVelocityChart = onOpenShareVelocityChart,
        onGateVelocityChart = {
            viewModel.openPaywall(
                startFeatureId = PaywallFeatureIds.ADVANCED_ANALYTICS,
                reason = PaywallReason.GATED_TAP
            )
        },
        onOpenMainPaywall = onOpenMainPaywall,
        onSetMonthlyBudget = { viewModel.setMonthlyBudget(it) },
        onSetCategoryLimit = { key, limit -> viewModel.setCategoryLimit(key, limit) }
    )
}

@Composable
fun AnalyticsScreenContent(
    isPremium: Boolean,
    userAccounts: List<Account>,
    allTransactionsRaw: List<AccountTransaction>,
    isPrivacyMode: Boolean,
    appCurrency: String,
    monthlyBudget: Double,
    categoryLimits: Map<String, Double>,
    subscriptions: List<SubscriptionEntity>,
    goals: List<Goal>,
    goalTransactions: List<Transaction>,
    loans: List<Loan>,
    loanPayments: List<LoanPayment>,
    onBack: () -> Unit,
    onOpenShareVelocityChart: (InsightsPeriodMode, Int, String?) -> Unit = { _, _, _ -> },
    onGateVelocityChart: () -> Unit = {},
    onOpenMainPaywall: () -> Unit = {},
    onSetMonthlyBudget: (Double) -> Unit = {},
    onSetCategoryLimit: (String, Double) -> Unit = { _, _ -> }
) {

    var selectedAccountId by remember { mutableStateOf<String?>(null) }
    var periodMode by remember { mutableStateOf(InsightsPeriodMode.WEEKLY) }
    var periodOffset by remember { mutableIntStateOf(0) }
    var selectedBarIndex by remember { mutableStateOf<Int?>(null) }

    var showAccountSheet by remember { mutableStateOf(false) }
    var showPeriodSheet by remember { mutableStateOf(false) }
    var showCategoriesModal by remember { mutableStateOf(false) }
    var showBudgetSheet by remember { mutableStateOf(false) }
    var editingCategoryLimitKey by remember { mutableStateOf<String?>(null) }
    var showCategoryLimitSheet by remember { mutableStateOf(false) }

    val locale = Locale.getDefault()
    val selectedAccount = remember(userAccounts, selectedAccountId) {
        userAccounts.find { it.id == selectedAccountId }
    }
    val displayCurrency = selectedAccount?.currency ?: appCurrency
    val currencySymbol = remember(displayCurrency) { getCurrencySymbol(displayCurrency) }

    val validAccountIds = remember(userAccounts) { userAccounts.map { it.id }.toSet() }
    val accountCurrencyMap = remember(userAccounts) { userAccounts.associate { it.id to it.currency } }
    val scopedTransactions = remember(allTransactionsRaw, validAccountIds, selectedAccountId, accountCurrencyMap, displayCurrency) {
        allTransactionsRaw.filter { tx ->
            !tx.is_deleted &&
                validAccountIds.contains(tx.account_id) &&
                (selectedAccountId == null || tx.account_id == selectedAccountId)
        }.mapNotNull { tx ->
            val srcCurrency = accountCurrencyMap[tx.account_id]
            if (srcCurrency != null && !srcCurrency.equals(displayCurrency, ignoreCase = true)) {
                CurrencyConverter.convert(tx.amount, srcCurrency, displayCurrency)?.let { converted ->
                    tx.copy(amount = converted)
                }
            } else {
                tx
            }
        }
    }

    val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val window = remember(periodMode, periodOffset, locale, dayKey) {
        computeInsightsWindow(periodMode, periodOffset, locale)
    }

    val periodTransactions = remember(scopedTransactions, window) {
        scopedTransactions.filter { it.timestamp in window.startMillis..window.endMillis }
    }
    val periodExpenses = remember(periodTransactions) {
        periodTransactions.filter {
            it.amount < 0 &&
                it.source != "LOAN_SYNC" &&
                cleanCategoryKey(it.merchant) != "transfer"
        }
    }
    val periodIncomes = remember(periodTransactions) {
        periodTransactions.filter {
            it.amount > 0 &&
                it.source != "LOAN_SYNC" &&
                cleanCategoryKey(it.merchant) != "transfer"
        }
    }

    val prevPeriodSpent = remember(scopedTransactions, window) {
        scopedTransactions
            .filter {
                it.amount < 0 &&
                    it.source != "LOAN_SYNC" &&
                    cleanCategoryKey(it.merchant) != "transfer" &&
                    it.timestamp in window.prevStartMillis..window.prevEndMillis
            }
            .sumOf { abs(it.amount) }
    }

    val totalSpent = remember(periodExpenses) { periodExpenses.sumOf { abs(it.amount) } }
    val totalIncome = remember(periodIncomes) { periodIncomes.sumOf { it.amount } }
    val netAmount = totalIncome - totalSpent

    val trendPct = remember(totalSpent, prevPeriodSpent) {
        if (prevPeriodSpent > 0.0) {
            (((totalSpent - prevPeriodSpent) / prevPeriodSpent) * 100.0).roundToInt()
        } else null
    }

    val barPoints = remember(periodExpenses, periodMode, window, locale) {
        buildSpentBarPoints(periodExpenses, periodMode, window, locale)
    }
    val avgPerSlot = remember(barPoints, totalSpent, periodMode, periodOffset, dayKey) {
        if (barPoints.isEmpty()) 0.0
        else if (periodOffset == 0) {
            val nowCal = Calendar.getInstance()
            val elapsedSlots = when (periodMode) {
                InsightsPeriodMode.WEEKLY -> nowCal.get(Calendar.DAY_OF_WEEK).coerceIn(1, barPoints.size)
                InsightsPeriodMode.MONTHLY -> nowCal.get(Calendar.DAY_OF_MONTH).coerceIn(1, barPoints.size)
                InsightsPeriodMode.YEARLY -> (nowCal.get(Calendar.MONTH) + 1).coerceIn(1, barPoints.size)
            }
            totalSpent / elapsedSlots.toDouble()
        } else {
            totalSpent / barPoints.size.toDouble()
        }
    }

    val incomeNetSeries = remember(scopedTransactions, periodMode, periodOffset, locale, dayKey) {
        buildIncomeNetSeries(
            scopedTransactions.filter { it.source != "LOAN_SYNC" && cleanCategoryKey(it.merchant) != "transfer" },
            periodMode,
            periodOffset,
            locale
        )
    }

    val categoryBreakdown = remember(periodExpenses) {
        buildCategoryBreakdown(periodExpenses)
    }

    val accountSpendingItems = remember(periodExpenses, userAccounts, totalSpent) {
        if (selectedAccountId != null || periodExpenses.isEmpty()) emptyList()
        else {
            val denom = totalSpent.coerceAtLeast(0.01)
            userAccounts.mapNotNull { acc ->
                val txs = periodExpenses.filter { it.account_id == acc.id }
                if (txs.isEmpty()) null else {
                    val sum = txs.sumOf { abs(it.amount) }
                    AccountSpendingItem(
                        account = acc,
                        spent = sum,
                        txCount = txs.size,
                        percentage = ((sum / denom) * 100.0).toFloat()
                    )
                }
            }.sortedByDescending { it.spent }
        }
    }

    // Current-month spending for Monthly Budget & Category Limits analytics (auto-refreshes across day rollover)
    val currentMonthBounds = remember(dayKey) {
        val cal = Calendar.getInstance()
        val totalDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val elapsedDays = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val start = (cal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = (cal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, totalDays)
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
        }.timeInMillis
        Triple(start..end, elapsedDays, totalDays)
    }

    val currentMonthExpenses = remember(scopedTransactions, currentMonthBounds) {
        scopedTransactions.filter {
            it.amount < 0 &&
                it.source != "LOAN_SYNC" &&
                cleanCategoryKey(it.merchant) != "transfer" &&
                it.timestamp in currentMonthBounds.first
        }
    }
    val currentMonthSpent = remember(currentMonthExpenses) {
        currentMonthExpenses.sumOf { abs(it.amount) }
    }
    val currentMonthCategoryMap = remember(currentMonthExpenses) {
        buildCategoryBreakdown(currentMonthExpenses).associateBy { it.key }
    }

    // Active subscriptions, goals & payoffs summary (normalized to displayCurrency)
    val activeSubs = remember(subscriptions) {
        subscriptions.filter { !it.is_deleted && it.isActive && it.status.uppercase() == "ACTIVE" }
    }
    val monthlySubsTotal = remember(activeSubs, displayCurrency) {
        activeSubs.sumOf { sub ->
            val converted = CurrencyConverter.convert(sub.amount, sub.currency, displayCurrency) ?: 0.0
            when (sub.billingCycle.uppercase()) {
                "YEARLY" -> converted / 12.0
                "QUARTERLY" -> converted / 3.0
                "WEEKLY" -> converted * 4.33
                else -> converted
            }
        }
    }
    val activeGoals = remember(goals) { goals.filter { !it.is_deleted } }
    val totalGoalTarget = remember(activeGoals, appCurrency, displayCurrency) {
        CurrencyConverter.convert(activeGoals.sumOf { it.targetAmount }, appCurrency, displayCurrency) ?: 0.0
    }
    val totalGoalSaved = remember(activeGoals, goalTransactions, appCurrency, displayCurrency) {
        val ids = activeGoals.map { it.id }.toSet()
        val rawSaved = goalTransactions.filter { !it.is_deleted && ids.contains(it.goalId) }.sumOf { it.amount }
        CurrencyConverter.convert(rawSaved, appCurrency, displayCurrency) ?: 0.0
    }
    val activeLoans = remember(loans) { loans.filter { !it.is_deleted && !it.isPaidOff } }
    val totalLent = remember(activeLoans, loanPayments, accountCurrencyMap, appCurrency, displayCurrency) {
        activeLoans.filter { it.type == LoanType.LENT }
            .sumOf { loan ->
                val rem = DeadlineAndReminderUtils.computeRemainingLoanAmount(loan, loanPayments)
                val loanCurrency = loan.accountId?.let { accountCurrencyMap[it] } ?: appCurrency
                CurrencyConverter.convert(rem, loanCurrency, displayCurrency) ?: 0.0
            }
    }
    val totalBorrowed = remember(activeLoans, loanPayments, accountCurrencyMap, appCurrency, displayCurrency) {
        activeLoans.filter { it.type == LoanType.BORROWED }
            .sumOf { loan ->
                val rem = DeadlineAndReminderUtils.computeRemainingLoanAmount(loan, loanPayments)
                val loanCurrency = loan.accountId?.let { accountCurrencyMap[it] } ?: appCurrency
                CurrencyConverter.convert(rem, loanCurrency, displayCurrency) ?: 0.0
            }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(InsightsPalette.ScreenBg)
            .testTag("insights_screen")
    ) {
        val isCompactWidth = maxWidth < 360.dp
        val fontScale = when {
            maxWidth < 330.dp -> 0.80f
            maxWidth < 360.dp -> 0.88f
            maxWidth < 390.dp -> 0.94f
            else -> 1f
        }
        val horizontalPad = if (isCompactWidth) 12.dp else 16.dp
        val cardPad = if (isCompactWidth) 14.dp else 20.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("insights_lazy_column"),
            contentPadding = PaddingValues(start = horizontalPad, end = horizontalPad, top = 8.dp, bottom = 188.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompactWidth) 10.dp else 14.dp)
        ) {
            // 1. Header: Back button + "Insights" + "All Accounts" selector pill
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(if (isCompactWidth) 34.dp else 38.dp)
                                .clip(CircleShape)
                                .background(InsightsPalette.PillBg)
                                .testTag("insights_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back_icon),
                                tint = InsightsPalette.PrimaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(if (isCompactWidth) 8.dp else 12.dp))
                        Text(
                            text = stringResource(R.string.insights_title),
                            color = InsightsPalette.PrimaryText,
                            fontSize = (28f * fontScale).sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = { showAccountSheet = true },
                        shape = CircleShape,
                        color = InsightsPalette.PillBg,
                        modifier = Modifier
                            .widthIn(max = if (isCompactWidth) 136.dp else 180.dp)
                            .testTag("insights_account_filter")
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = if (isCompactWidth) 10.dp else 14.dp,
                                vertical = if (isCompactWidth) 7.dp else 9.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = selectedAccount?.name ?: stringResource(R.string.all_accounts),
                                color = InsightsPalette.PrimaryText,
                                fontSize = (13.5f * fontScale).sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .piggyReplayMask(selectedAccount != null)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.UnfoldMore,
                                contentDescription = null,
                                tint = InsightsPalette.PrimaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // 2. Card 1: Spent Capsule Bar Chart Card (exact Image 2 / Image 1 clone)
            item {
                InsightsCard(
                    modifier = Modifier.testTag("insights_spent_card"),
                    contentPadding = cardPad
                ) {
                    val activePoint = selectedBarIndex?.let { barPoints.getOrNull(it) }
                    val headlineValue = activePoint?.value ?: totalSpent
                    val spentHeaderLabel = activePoint?.fullDateLabel ?: stringResource(R.string.insights_spent)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spentHeaderLabel,
                                color = InsightsPalette.SecondaryText,
                                fontSize = (13f * fontScale).sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            CurrencyAmountText(
                                amount = headlineValue,
                                currencySymbol = currencySymbol,
                                isPrivacyMode = isPrivacyMode,
                                symbolSize = (24f * fontScale).sp,
                                valueSize = (30f * fontScale).sp
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (avgPerSlot > 0.0) {
                                val avgPrefix = stringResource(R.string.insights_avg_prefix)
                                val avgFormatted = if (isPrivacyMode) {
                                    "$avgPrefix $currencySymbol•••"
                                } else {
                                    val formatted = if (avgPerSlot >= 100) {
                                        String.format(Locale.getDefault(), "%,.0f", avgPerSlot)
                                    } else {
                                        String.format(Locale.getDefault(), "%,.1f", avgPerSlot)
                                    }
                                    "$avgPrefix $currencySymbol$formatted"
                                }
                                Surface(
                                    color = InsightsPalette.AvgBadgeBg,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("insights_spent_avg_badge")
                                ) {
                                    Text(
                                        text = avgFormatted,
                                        color = InsightsPalette.SecondaryText,
                                        fontSize = (10.5f * fontScale).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .padding(horizontal = 9.dp, vertical = 3.dp)
                                            .piggyReplayMask()
                                    )
                                }
                            }

                            if (trendPct != null && activePoint == null) {
                                val isUp = trendPct > 0
                                val arrow = if (isUp) "↑" else "↓"
                                val trendColor = if (isUp) InsightsPalette.TrendRed else InsightsPalette.TrendGreen
                                Text(
                                    text = "$arrow ${abs(trendPct)}%",
                                    color = trendColor,
                                    fontSize = (14f * fontScale).sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    SpentCapsuleBarChart(
                        points = barPoints,
                        avgValue = avgPerSlot,
                        currencySymbol = currencySymbol,
                        isPrivacyMode = isPrivacyMode,
                        selectedIndex = selectedBarIndex,
                        onSelectIndex = { selectedBarIndex = it },
                        modifier = Modifier.testTag("insights_spent_chart"),
                        compactMode = isCompactWidth
                    )
                }
            }

            // 3. Card 2: Income & Net Card (exact Image 2 clone)
            item {
                InsightsCard(
                    modifier = Modifier.testTag("insights_income_net_card"),
                    contentPadding = cardPad
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 10.dp else 16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.insights_income),
                                color = InsightsPalette.SecondaryText,
                                fontSize = (13f * fontScale).sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            CurrencyAmountText(
                                amount = totalIncome,
                                currencySymbol = currencySymbol,
                                isPrivacyMode = isPrivacyMode,
                                symbolSize = (18f * fontScale).sp,
                                valueSize = (22f * fontScale).sp
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.insights_net),
                                color = InsightsPalette.SecondaryText,
                                fontSize = (13f * fontScale).sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val netPrefix = when {
                                netAmount < 0 -> "-$currencySymbol"
                                netAmount > 0 -> "+$currencySymbol"
                                else -> currencySymbol
                            }
                            val netValueColor = if (netAmount > 0) InsightsPalette.TrendGreen else InsightsPalette.PrimaryText
                            CurrencyAmountText(
                                amount = abs(netAmount),
                                currencySymbol = netPrefix,
                                isPrivacyMode = isPrivacyMode,
                                symbolSize = (18f * fontScale).sp,
                                valueSize = (22f * fontScale).sp,
                                valueColor = netValueColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    IncomeNetDualBarChart(
                        points = incomeNetSeries,
                        modifier = Modifier.testTag("insights_income_net_chart"),
                        compactMode = isCompactWidth
                    )
                }
            }

            if (isPremium) {
                // 4. Card 3: Top Categories Card + Tap for Half-Circle Arc Sheet
                item {
                    InsightsCard(
                        onClick = { showCategoriesModal = true },
                        modifier = Modifier.testTag("insights_top_categories_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.insights_top_categories),
                                color = InsightsPalette.SecondaryText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Surface(
                                onClick = { showCategoriesModal = true },
                                shape = CircleShape,
                                color = InsightsPalette.AvgBadgeBg
                            ) {
                                Text(
                                    text = stringResource(R.string.insights_breakdown),
                                    color = InsightsPalette.PrimaryText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (categoryBreakdown.isEmpty()) {
                            Text(
                                text = stringResource(R.string.insights_no_spending_period),
                                color = InsightsPalette.SecondaryText,
                                fontSize = 13.5.sp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            SegmentedCategoryBar(
                                categories = categoryBreakdown,
                                modifier = Modifier.testTag("insights_segmented_category_bar")
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                categoryBreakdown.take(4).forEach { cat ->
                                    CategoryBreakdownRow(
                                        item = cat,
                                        currencySymbol = currencySymbol,
                                        isPrivacyMode = isPrivacyMode,
                                        budgetLimit = categoryLimits[cat.key],
                                        onClick = { showCategoriesModal = true }
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Card 4: Monthly Budget Analytics (Pace, Remaining, Daily Safe Spend, Projected)
                item {
                    MonthlyBudgetAnalyticsCard(
                        monthlyBudget = monthlyBudget,
                        currentMonthSpent = currentMonthSpent,
                        elapsedDays = currentMonthBounds.second,
                        totalDays = currentMonthBounds.third,
                        currencySymbol = currencySymbol,
                        isPrivacyMode = isPrivacyMode,
                        fontScale = fontScale,
                        contentPadding = cardPad,
                        onEditBudget = { showBudgetSheet = true }
                    )
                }

                // 6. Card 5: Category Budgets Analytics
                item {
                    CategoryBudgetsAnalyticsCard(
                        categoryLimits = categoryLimits,
                        currentMonthCategoryMap = currentMonthCategoryMap,
                        topCategories = categoryBreakdown,
                        currencySymbol = currencySymbol,
                        isPrivacyMode = isPrivacyMode,
                        fontScale = fontScale,
                        contentPadding = cardPad,
                        onAddLimitClick = {
                            editingCategoryLimitKey = null
                            showCategoryLimitSheet = true
                        },
                        onCategoryClick = { key ->
                            editingCategoryLimitKey = key
                            showCategoryLimitSheet = true
                        }
                    )
                }

                // 7. Card 6: Spending by Account
                if (accountSpendingItems.isNotEmpty()) {
                    item {
                        SpendingByAccountCard(
                            items = accountSpendingItems,
                            currencySymbol = currencySymbol,
                            isPrivacyMode = isPrivacyMode,
                            fontScale = fontScale,
                            contentPadding = cardPad,
                            onAccountClick = { accId -> selectedAccountId = accId }
                        )
                    }
                }
            }

            // Card: Subscriptions, Savings Goals & Payoffs Snapshot (visible to all users)
            item {
                CommitmentsAndGoalsAnalyticsCard(
                    activeSubsCount = activeSubs.size,
                    monthlySubsTotal = monthlySubsTotal,
                    goalsCount = activeGoals.size,
                    totalGoalSaved = totalGoalSaved,
                    totalGoalTarget = totalGoalTarget,
                    totalLent = totalLent,
                    totalBorrowed = totalBorrowed,
                    currencySymbol = currencySymbol,
                    isPrivacyMode = isPrivacyMode,
                    fontScale = fontScale,
                    contentPadding = cardPad
                )
            }

            if (!isPremium) {
                item {
                    InsightsUpgradeBannerCard(
                        fontScale = fontScale,
                        onClick = onOpenMainPaywall,
                        modifier = Modifier.testTag("insights_upgrade_banner_card")
                    )
                }
            }
        }

        // Floating Bottom Date Period Capsule + Velocity Chart Button (above FloatingNavBar)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 96.dp, start = horizontalPad, end = horizontalPad)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 6.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, Color(0xFFE4E4EA)),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag("insights_floating_period_bar")
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = if (isCompactWidth) 5.dp else 8.dp,
                            vertical = if (isCompactWidth) 4.dp else 6.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactWidth) 2.dp else 4.dp)
                    ) {
                        val iconBtnSize = if (isCompactWidth) 32.dp else 38.dp
                        IconButton(
                            onClick = { showPeriodSheet = true },
                            modifier = Modifier
                                .size(iconBtnSize)
                                .clip(CircleShape)
                                .background(InsightsPalette.ScreenBg)
                                .testTag("insights_period_mode_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = stringResource(R.string.analytics_select_period),
                                tint = InsightsPalette.PrimaryText,
                                modifier = Modifier.size(if (isCompactWidth) 16.dp else 18.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                selectedBarIndex = null
                                periodOffset -= 1
                            },
                            modifier = Modifier
                                .size(iconBtnSize)
                                .testTag("insights_prev_period_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.insights_previous_period),
                                tint = InsightsPalette.PrimaryText,
                                modifier = Modifier.size(if (isCompactWidth) 18.dp else 20.dp)
                            )
                        }

                        Text(
                            text = window.rangeLabel,
                            color = InsightsPalette.PrimaryText,
                            fontSize = (14f * fontScale).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable { showPeriodSheet = true }
                                .padding(horizontal = if (isCompactWidth) 4.dp else 8.dp)
                        )

                        IconButton(
                            onClick = {
                                if (periodOffset < 0) {
                                    selectedBarIndex = null
                                    periodOffset += 1
                                }
                            },
                            enabled = periodOffset < 0,
                            modifier = Modifier
                                .size(iconBtnSize)
                                .testTag("insights_next_period_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.insights_next_period),
                                tint = if (periodOffset < 0) InsightsPalette.PrimaryText else InsightsPalette.CurrencyMuted.copy(alpha = 0.45f),
                                modifier = Modifier.size(if (isCompactWidth) 18.dp else 20.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, Color(0xFFE4E4EA)),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .size(if (isCompactWidth) 42.dp else 48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("insights_share_velocity_button"),
                    onClick = {
                        if (isPremium) {
                            onOpenShareVelocityChart(periodMode, periodOffset, selectedAccountId)
                        } else {
                            onGateVelocityChart()
                        }
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = stringResource(R.string.velocity_open_chart),
                            tint = InsightsPalette.PrimaryText,
                            modifier = Modifier.size(if (isCompactWidth) 19.dp else 21.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAccountSheet) {
        AccountSelectorSheet(
            accounts = userAccounts,
            selectedAccountId = selectedAccountId,
            onSelectAccount = {
                selectedAccountId = it
                selectedBarIndex = null
            },
            onDismiss = { showAccountSheet = false }
        )
    }

    if (showPeriodSheet) {
        PeriodModeSheet(
            selectedMode = periodMode,
            onSelectMode = {
                periodMode = it
                periodOffset = 0
                selectedBarIndex = null
            },
            onDismiss = { showPeriodSheet = false }
        )
    }

    if (showCategoriesModal) {
        CategoriesBreakdownSheet(
            categories = categoryBreakdown,
            totalSpent = totalSpent,
            currencySymbol = currencySymbol,
            isPrivacyMode = isPrivacyMode,
            categoryLimits = categoryLimits,
            onCategoryClick = { key ->
                showCategoriesModal = false
                editingCategoryLimitKey = key
                showCategoryLimitSheet = true
            },
            onDismiss = { showCategoriesModal = false }
        )
    }

    if (showBudgetSheet) {
        EditMonthlyBudgetSheet(
            currentBudget = monthlyBudget,
            currencySymbol = currencySymbol,
            onSave = onSetMonthlyBudget,
            onDismiss = { showBudgetSheet = false }
        )
    }

    if (showCategoryLimitSheet) {
        CategoryLimitEditorSheet(
            initialCategoryKey = editingCategoryLimitKey,
            categoryLimits = categoryLimits,
            currencySymbol = currencySymbol,
            onSaveLimit = onSetCategoryLimit,
            onDismiss = { showCategoryLimitSheet = false }
        )
    }
}

@Composable
private fun InsightsUpgradeBannerCard(
    fontScale: Float = 1f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFFFFF1F5),
        border = BorderStroke(1.dp, Color(0xFFFBCFE8)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFCE7F3)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = null,
                    tint = Color(0xFFBE185D),
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = stringResource(R.string.insights_upgrade_banner_text),
                color = Color(0xFFBE185D),
                fontSize = (13.5f * fontScale).sp,
                lineHeight = (18.5f * fontScale).sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFFBE185D),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun InsightsCard(
    modifier: Modifier = Modifier,
    contentPadding: androidx.compose.ui.unit.Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = InsightsPalette.CardBg,
        border = BorderStroke(1.dp, InsightsPalette.CardBorder),
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
private fun CurrencyAmountText(
    amount: Double,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    symbolSize: androidx.compose.ui.unit.TextUnit,
    valueSize: androidx.compose.ui.unit.TextUnit,
    valueColor: Color = InsightsPalette.PrimaryText
) {
    val formatted = if (isPrivacyMode) {
        "••••••"
    } else {
        String.format(Locale.getDefault(), "%,.2f", amount)
    }
    val lengthFactor = when {
        formatted.length >= 12 -> 0.72f
        formatted.length >= 10 -> 0.80f
        formatted.length >= 8 -> 0.90f
        else -> 1f
    }
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = InsightsPalette.CurrencyMuted,
                    fontSize = symbolSize * lengthFactor,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(currencySymbol)
            }
            withStyle(
                SpanStyle(
                    color = valueColor,
                    fontSize = valueSize * lengthFactor,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(formatted)
            }
        },
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.piggyReplayMask()
    )
}

@Composable
private fun MonthlyBudgetAnalyticsCard(
    monthlyBudget: Double,
    currentMonthSpent: Double,
    elapsedDays: Int,
    totalDays: Int,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    fontScale: Float = 1f,
    contentPadding: androidx.compose.ui.unit.Dp = 20.dp,
    onEditBudget: () -> Unit
) {
    val budget = monthlyBudget.coerceAtLeast(0.0)
    val progress = if (budget > 0.0) (currentMonthSpent / budget).toFloat().coerceIn(0f, 1f) else 0f
    val pctUsed = if (budget > 0.0) ((currentMonthSpent / budget) * 100.0).roundToInt() else 0
    val isOver = budget > 0.0 && currentMonthSpent > budget
    val diffAmount = abs(budget - currentMonthSpent)
    val daysRemaining = (totalDays - elapsedDays).coerceAtLeast(1)
    val dailySafe = if (isOver || budget <= 0.0) 0.0 else diffAmount / daysRemaining.toDouble()
    val dailyAvg = currentMonthSpent / elapsedDays.coerceAtLeast(1).toDouble()
    val projected = dailyAvg * totalDays.toDouble()
    val isProjectedOver = budget > 0.0 && projected > budget

    val barColor = when {
        isOver -> InsightsPalette.TrendRed
        progress >= 0.85f -> InsightsPalette.TrendAmber
        else -> InsightsPalette.BarFill
    }

    InsightsCard(
        modifier = Modifier.testTag("insights_monthly_budget_card"),
        contentPadding = contentPadding
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.insights_monthly_budget),
                color = InsightsPalette.SecondaryText,
                fontSize = (13.5f * fontScale).sp,
                fontWeight = FontWeight.Medium
            )
            Surface(
                onClick = onEditBudget,
                shape = CircleShape,
                color = InsightsPalette.AvgBadgeBg,
                modifier = Modifier.testTag("insights_edit_budget_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.update_budget),
                        tint = InsightsPalette.PrimaryText,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "$pctUsed%",
                        color = if (isOver) InsightsPalette.TrendRed else InsightsPalette.PrimaryText,
                        fontSize = (12f * fontScale).sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val diffStr = if (isPrivacyMode) "••••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", diffAmount)}"
        val budgetStr = if (isPrivacyMode) "••••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", budget)}"

        Text(
            text = if (isOver) {
                stringResource(R.string.insights_budget_over, diffStr)
            } else {
                stringResource(R.string.insights_budget_left, diffStr)
            },
            color = if (isOver) InsightsPalette.TrendRed else InsightsPalette.PrimaryText,
            fontSize = (24f * fontScale).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.piggyReplayMask()
        )
        Text(
            text = stringResource(R.string.insights_budget_of, budgetStr),
            color = InsightsPalette.SecondaryText,
            fontSize = (12.5f * fontScale).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.piggyReplayMask()
        )

        Spacer(modifier = Modifier.height(14.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape),
            color = barColor,
            trackColor = InsightsPalette.BarTrack
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (fontScale < 0.9f) 6.dp else 10.dp)
        ) {
            BudgetMetricPill(
                label = stringResource(R.string.insights_daily_safe_pace),
                value = if (isPrivacyMode) "•••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", dailySafe)}",
                valueColor = InsightsPalette.PrimaryText,
                fontScale = fontScale,
                maskValue = true,
                modifier = Modifier.weight(1f)
            )
            BudgetMetricPill(
                label = stringResource(R.string.insights_avg_daily_spend),
                value = if (isPrivacyMode) "•••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", dailyAvg)}",
                valueColor = InsightsPalette.PrimaryText,
                fontScale = fontScale,
                maskValue = true,
                modifier = Modifier.weight(1f)
            )
            BudgetMetricPill(
                label = stringResource(R.string.insights_projected_spend),
                value = if (isPrivacyMode) "•••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", projected)}",
                valueColor = if (isProjectedOver) InsightsPalette.TrendRed else InsightsPalette.TrendGreen,
                subtitle = if (budget > 0.0) {
                    if (isProjectedOver) stringResource(R.string.insights_over_pace) else stringResource(R.string.insights_on_track)
                } else null,
                fontScale = fontScale,
                maskValue = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BudgetMetricPill(
    label: String,
    value: String,
    valueColor: Color,
    subtitle: String? = null,
    fontScale: Float = 1f,
    maskValue: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(InsightsPalette.ScreenBg)
            .padding(
                horizontal = if (fontScale < 0.9f) 7.dp else 10.dp,
                vertical = if (fontScale < 0.9f) 8.dp else 10.dp
            )
    ) {
        Text(
            text = label,
            color = InsightsPalette.SecondaryText,
            fontSize = (11f * fontScale).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = (14f * fontScale).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.piggyReplayMask(maskValue)
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = valueColor,
                fontSize = (10f * fontScale).sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryBudgetsAnalyticsCard(
    categoryLimits: Map<String, Double>,
    currentMonthCategoryMap: Map<String, CategoryBreakdownItem>,
    topCategories: List<CategoryBreakdownItem>,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    fontScale: Float = 1f,
    contentPadding: androidx.compose.ui.unit.Dp = 20.dp,
    onAddLimitClick: () -> Unit,
    onCategoryClick: (String) -> Unit
) {
    val activeLimits = remember(categoryLimits) {
        categoryLimits.entries.filter { it.value > 0.0 }.sortedByDescending { it.value }
    }

    InsightsCard(
        modifier = Modifier.testTag("insights_category_budgets_card"),
        contentPadding = contentPadding
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.insights_category_budgets),
                color = InsightsPalette.SecondaryText,
                fontSize = (13.5f * fontScale).sp,
                fontWeight = FontWeight.Medium
            )
            Surface(
                onClick = onAddLimitClick,
                shape = CircleShape,
                color = InsightsPalette.AvgBadgeBg,
                modifier = Modifier.testTag("insights_set_category_limit_btn")
            ) {
                Text(
                    text = stringResource(R.string.insights_set_limit),
                    color = InsightsPalette.PrimaryText,
                    fontSize = (11.5f * fontScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (activeLimits.isEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.insights_tap_to_set_limit),
                    color = InsightsPalette.SecondaryText,
                    fontSize = (12.5f * fontScale).sp
                )
                val quickSuggestions = topCategories.take(3)
                if (quickSuggestions.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (fontScale < 0.9f) 6.dp else 8.dp)
                    ) {
                        quickSuggestions.forEach { cat ->
                            Surface(
                                onClick = { onCategoryClick(cat.key) },
                                shape = CircleShape,
                                color = InsightsPalette.ScreenBg,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = if (fontScale < 0.9f) 6.dp else 10.dp,
                                        vertical = 8.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = cat.icon,
                                        contentDescription = null,
                                        tint = cat.color,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = resolveCategoryDisplayName(cat.rawKey),
                                        color = InsightsPalette.PrimaryText,
                                        fontSize = (12f * fontScale).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                activeLimits.forEach { (key, limit) ->
                    val spent = currentMonthCategoryMap[key]?.amount ?: 0.0
                    val ratio = (spent / limit).toFloat().coerceIn(0f, 1f)
                    val pct = ((spent / limit) * 100.0).roundToInt()
                    val matchedCat = categoriesList.find {
                        cleanCategoryKey(it.key).equals(key, ignoreCase = true)
                    }
                    val statusColor = when {
                        spent > limit -> InsightsPalette.TrendRed
                        ratio >= 0.8f -> InsightsPalette.TrendAmber
                        else -> InsightsPalette.TrendGreen
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onCategoryClick(key) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = matchedCat?.icon ?: Icons.Default.Savings,
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = resolveCategoryDisplayName(key),
                                    color = InsightsPalette.PrimaryText,
                                    fontSize = (14f * fontScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isPrivacyMode) "••••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", spent)} / $currencySymbol${String.format(Locale.getDefault(), "%,.0f", limit)} ($pct%)",
                                color = if (spent > limit) InsightsPalette.TrendRed else InsightsPalette.SecondaryText,
                                fontSize = (12.5f * fontScale).sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape),
                            color = statusColor,
                            trackColor = InsightsPalette.BarTrack
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpendingByAccountCard(
    items: List<AccountSpendingItem>,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    fontScale: Float = 1f,
    contentPadding: androidx.compose.ui.unit.Dp = 20.dp,
    onAccountClick: (String) -> Unit
) {
    InsightsCard(
        modifier = Modifier.testTag("insights_spending_by_account_card"),
        contentPadding = contentPadding
    ) {
        Text(
            text = stringResource(R.string.insights_spending_by_account),
            color = InsightsPalette.SecondaryText,
            fontSize = (13.5f * fontScale).sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEach { item ->
                val accColor = parseHexColor(item.account.icon_color, InsightsPalette.BarFill)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAccountClick(item.account.id) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandLogo(
                        provider = item.account.provider ?: item.account.name,
                        accountType = item.account.type,
                        iconColorHex = item.account.icon_color,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        logoUrl = item.account.logo_url
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.account.name,
                            color = InsightsPalette.PrimaryText,
                            fontSize = (14.5f * fontScale).sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask()
                        )
                        Text(
                            text = stringResource(R.string.insights_tx_count_format, item.txCount),
                            color = InsightsPalette.SecondaryText,
                            fontSize = (12f * fontScale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        LinearProgressIndicator(
                            progress = { (item.percentage / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(CircleShape),
                            color = accColor,
                            trackColor = InsightsPalette.BarTrack
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    val accSymbol = getCurrencySymbol(item.account.currency.ifBlank { "USD" })
                    Text(
                        text = if (isPrivacyMode) "••••" else "$accSymbol${String.format(Locale.getDefault(), "%,.0f", item.spent)}",
                        color = InsightsPalette.PrimaryText,
                        fontSize = (14.5f * fontScale).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.piggyReplayMask()
                    )
                }
            }
        }
    }
}

@Composable
private fun CommitmentsAndGoalsAnalyticsCard(
    activeSubsCount: Int,
    monthlySubsTotal: Double,
    goalsCount: Int,
    totalGoalSaved: Double,
    totalGoalTarget: Double,
    totalLent: Double,
    totalBorrowed: Double,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    fontScale: Float = 1f,
    contentPadding: androidx.compose.ui.unit.Dp = 20.dp
) {
    InsightsCard(
        modifier = Modifier.testTag("insights_commitments_card"),
        contentPadding = contentPadding
    ) {
        Text(
            text = stringResource(R.string.insights_commitments_goals),
            color = InsightsPalette.SecondaryText,
            fontSize = (13.5f * fontScale).sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Subscriptions row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFEDE9FE)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.EventRepeat,
                        contentDescription = null,
                        tint = Color(0xFF7C3AED),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.insights_monthly_subs),
                        color = InsightsPalette.PrimaryText,
                        fontSize = (14f * fontScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.insights_active_subs_count, activeSubsCount),
                        color = InsightsPalette.SecondaryText,
                        fontSize = (12f * fontScale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPrivacyMode) "••••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", monthlySubsTotal)}",
                    color = InsightsPalette.PrimaryText,
                    fontSize = (15f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.piggyReplayMask()
                )
            }

            // Savings Goals row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFD1FAE5)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Savings,
                        contentDescription = null,
                        tint = Color(0xFF059669),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.insights_savings_goals),
                        color = InsightsPalette.PrimaryText,
                        fontSize = (14f * fontScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val savedStr = if (isPrivacyMode) "•••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", totalGoalSaved)}"
                    val targetStr = if (isPrivacyMode) "•••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", totalGoalTarget)}"
                    Text(
                        text = stringResource(R.string.insights_goals_progress_format, savedStr, targetStr),
                        color = InsightsPalette.SecondaryText,
                        fontSize = (12f * fontScale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask()
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                val goalPct = if (totalGoalTarget > 0.0) ((totalGoalSaved / totalGoalTarget) * 100.0).roundToInt().coerceIn(0, 100) else 0
                Text(
                    text = if (goalsCount == 0) "0%" else "$goalPct%",
                    color = InsightsPalette.TrendGreen,
                    fontSize = (15f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            // Payoffs & Loans row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFFEDD5)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Handshake,
                        contentDescription = null,
                        tint = Color(0xFFEA580C),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.insights_payoffs_balance),
                        color = InsightsPalette.PrimaryText,
                        fontSize = (14f * fontScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val lentStr = if (isPrivacyMode) "•••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", totalLent)}"
                    val borrowedStr = if (isPrivacyMode) "•••" else "$currencySymbol${String.format(Locale.getDefault(), "%,.0f", totalBorrowed)}"
                    Text(
                        text = stringResource(R.string.insights_lent_borrowed_format, lentStr, borrowedStr),
                        color = InsightsPalette.SecondaryText,
                        fontSize = (12f * fontScale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask()
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                val netLoans = totalLent - totalBorrowed
                val netLoanStr = if (isPrivacyMode) "••••" else {
                    val prefix = if (netLoans >= 0) "+" else "-"
                    "$prefix$currencySymbol${String.format(Locale.getDefault(), "%,.0f", abs(netLoans))}"
                }
                Text(
                    text = netLoanStr,
                    color = if (netLoans >= 0) InsightsPalette.TrendGreen else InsightsPalette.TrendRed,
                    fontSize = (14.5f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.piggyReplayMask()
                )
            }
        }
    }
}
