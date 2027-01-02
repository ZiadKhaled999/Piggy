package com.oryno.piggy_ledger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import java.text.SimpleDateFormat
import java.util.*

enum class TxTypeFilter { ALL, EXPENSE, INCOME }
enum class TxTimeFilter { ALL_TIME, THIS_MONTH, LAST_MONTH, LAST_3_MONTHS, THIS_YEAR }

private val MinimalCanvasBg = Color(0xFFFAF8F6)
private val MinimalHairline = Color(0xFFEAE6DF)
private val MinimalPillBg = Color(0xFFF1EFEA)
private val MinimalHintText = Color(0xFF78716C)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllTransactionsScreen(
    viewModel: PiggyLedgerViewModel,
    initialAccountId: String? = null,
    onBack: () -> Unit,
    onNavigateToTransfer: () -> Unit = {}
) {
    BackHandler { onBack() }

    val accounts by viewModel.userAccounts.collectAsState()
    val allTransactions by viewModel.allAccountTransactions.collectAsState()
    val appCurrency by viewModel.appCurrency.collectAsState()
    val customCategories by viewModel.customCategories.collectAsState()
    val isPrivacyMode by viewModel.isPrivacyModeEnabled.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedAccountId by remember { mutableStateOf(initialAccountId) }
    var selectedTypeFilter by remember { mutableStateOf(TxTypeFilter.ALL) }
    var selectedTimeFilter by remember { mutableStateOf(TxTimeFilter.ALL_TIME) }
    var selectedCategoryKey by remember { mutableStateOf<String?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var selectedTxForDetails by remember { mutableStateOf<AccountTransaction?>(null) }

    val dayKey = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val thisMonthStart = remember(dayKey) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val lastMonthStart = remember(dayKey) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val lastMonthEnd = thisMonthStart
    val last3MonthsStart = remember(dayKey) {
        Calendar.getInstance().apply {
            add(Calendar.MONTH, -3)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val thisYearStart = remember(dayKey) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val excludedAccountIds = remember(accounts) {
        accounts.filter { it.exclude_from_all }.map { it.id }.toSet()
    }

    val filteredTransactions = remember(
        allTransactions,
        selectedAccountId,
        searchQuery,
        selectedTypeFilter,
        selectedTimeFilter,
        selectedCategoryKey,
        excludedAccountIds
    ) {
        allTransactions.filter { tx ->
            val matchesAccount = if (selectedAccountId == null) {
                !excludedAccountIds.contains(tx.account_id)
            } else {
                tx.account_id == selectedAccountId
            }
            if (!matchesAccount) return@filter false

            when (selectedTypeFilter) {
                TxTypeFilter.ALL -> {}
                TxTypeFilter.EXPENSE -> if (tx.amount >= 0) return@filter false
                TxTypeFilter.INCOME -> if (tx.amount <= 0) return@filter false
            }

            when (selectedTimeFilter) {
                TxTimeFilter.ALL_TIME -> {}
                TxTimeFilter.THIS_MONTH -> if (tx.timestamp < thisMonthStart) return@filter false
                TxTimeFilter.LAST_MONTH -> if (tx.timestamp !in lastMonthStart until lastMonthEnd) return@filter false
                TxTimeFilter.LAST_3_MONTHS -> if (tx.timestamp < last3MonthsStart) return@filter false
                TxTimeFilter.THIS_YEAR -> if (tx.timestamp < thisYearStart) return@filter false
            }

            if (selectedCategoryKey != null) {
                val cleanedTarget = cleanCategoryKey(selectedCategoryKey!!)
                val isParsed = tx.merchant.contains("|")
                val catKey = if (isParsed) tx.merchant.split("|", limit = 2)[0] else ""
                val cleanedCat = cleanCategoryKey(catKey)
                if (!cleanedCat.equals(cleanedTarget, ignoreCase = true)) {
                    return@filter false
                }
            }

            if (searchQuery.isNotBlank()) {
                val query = searchQuery.trim().lowercase(Locale.getDefault())
                val merchantMatch = tx.merchant.lowercase(Locale.getDefault()).contains(query)
                val accountMatch = accounts.find { it.id == tx.account_id }?.let {
                    it.name.lowercase(Locale.getDefault()).contains(query) ||
                        (it.provider?.lowercase(Locale.getDefault())?.contains(query) == true)
                } ?: false
                if (!merchantMatch && !accountMatch) return@filter false
            }

            true
        }.sortedByDescending { it.timestamp }
    }

    val accountCurrencyMap = remember(accounts) { accounts.associate { it.id to it.currency } }
    val displayCurrency = selectedAccountId?.let { accountCurrencyMap[it] } ?: appCurrency
    val totalSpent = remember(filteredTransactions, accountCurrencyMap, displayCurrency) {
        filteredTransactions
            .filter { it.amount < 0 }
            .sumOf { tx -> CurrencyConverter.convert(-tx.amount, accountCurrencyMap[tx.account_id] ?: displayCurrency, displayCurrency) ?: 0.0 }
    }
    val totalIncome = remember(filteredTransactions, accountCurrencyMap, displayCurrency) {
        filteredTransactions
            .filter { it.amount > 0 }
            .sumOf { tx -> CurrencyConverter.convert(tx.amount, accountCurrencyMap[tx.account_id] ?: displayCurrency, displayCurrency) ?: 0.0 }
    }

    val hasActiveFilters = selectedAccountId != null ||
        selectedTypeFilter != TxTypeFilter.ALL ||
        selectedTimeFilter != TxTimeFilter.ALL_TIME ||
        selectedCategoryKey != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MinimalCanvasBg)
            .statusBarsPadding()
    ) {
        // Minimalist Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, MinimalHairline),
                modifier = Modifier
                    .size(44.dp)
                    .testTag("all_tx_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back_icon),
                        tint = NavyDark,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val allTransactionsTitle = stringResource(R.string.all_transactions)
                Text(
                    text = allTransactionsTitle,
                    fontSize = responsiveTitleSize(18f, allTransactionsTitle),
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                selectedAccountId?.let { accId ->
                    accounts.find { it.id == accId }?.name?.let { accName ->
                        Text(
                            text = accName,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MinimalHintText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask()
                        )
                    }
                }
            }

            Box {
                Surface(
                    onClick = { showFilterSheet = true },
                    shape = CircleShape,
                    color = if (hasActiveFilters) PinkPrimary.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, if (hasActiveFilters) PinkPrimary.copy(alpha = 0.35f) else MinimalHairline),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("all_tx_filter_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = stringResource(R.string.filter_options),
                            tint = if (hasActiveFilters) PinkPrimary else NavyDark,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                if (hasActiveFilters) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(PinkPrimary)
                            .align(Alignment.TopEnd)
                    )
                }
            }
        }

        // Minimalist Pill Search Bar (matching AI Chat History style)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color.White.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MinimalHairline),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 46.dp)
                    .testTag("all_tx_search_container")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = stringResource(R.string.search_transactions_hint),
                        tint = MinimalHintText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_transactions_hint),
                                color = MinimalHintText,
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = NavyDark,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(NavyDark),
                            modifier = Modifier
                                .fillMaxWidth()
                                .piggyReplayMask()
                                .piggyAutocaptureIgnore()
                                .testTag("all_tx_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable { searchQuery = "" }
                                .testTag("all_tx_search_clear"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = MinimalHintText,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        // Minimalist Inline Type Pills + Quiet Summary Line
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MinimalFilterPill(
                label = stringResource(R.string.type_all),
                selected = selectedTypeFilter == TxTypeFilter.ALL,
                onClick = { selectedTypeFilter = TxTypeFilter.ALL }
            )
            MinimalFilterPill(
                label = stringResource(R.string.type_expense),
                selected = selectedTypeFilter == TxTypeFilter.EXPENSE,
                onClick = { selectedTypeFilter = TxTypeFilter.EXPENSE }
            )
            MinimalFilterPill(
                label = stringResource(R.string.type_income),
                selected = selectedTypeFilter == TxTypeFilter.INCOME,
                onClick = { selectedTypeFilter = TxTypeFilter.INCOME }
            )

            if (selectedTimeFilter != TxTimeFilter.ALL_TIME) {
                MinimalFilterPill(
                    label = when (selectedTimeFilter) {
                        TxTimeFilter.ALL_TIME -> stringResource(R.string.time_all_time)
                        TxTimeFilter.THIS_MONTH -> stringResource(R.string.time_this_month)
                        TxTimeFilter.LAST_MONTH -> stringResource(R.string.time_last_month)
                        TxTimeFilter.LAST_3_MONTHS -> stringResource(R.string.time_last_3_months)
                        TxTimeFilter.THIS_YEAR -> stringResource(R.string.time_this_year)
                    },
                    selected = true,
                    onClick = { showFilterSheet = true }
                )
            }

            if (hasActiveFilters) {
                Surface(
                    onClick = {
                        selectedAccountId = null
                        selectedTypeFilter = TxTypeFilter.ALL
                        selectedTimeFilter = TxTimeFilter.ALL_TIME
                        selectedCategoryKey = null
                        searchQuery = ""
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = PinkPrimary.copy(alpha = 0.08f),
                    modifier = Modifier.height(32.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = PinkPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.reset_filters),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PinkPrimary
                        )
                    }
                }
            }
        }

        // Quiet Inline Editorial Summary Strip (no heavy card)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.transaction_count_badge, filteredTransactions.size),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MinimalHintText
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (totalSpent > 0 || totalIncome == 0.0) {
                    Text(
                        text = if (isPrivacyMode) "••••" else "-${getCurrencySymbol(displayCurrency)} ${String.format(Locale.getDefault(), "%,.0f", totalSpent)}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark,
                        modifier = Modifier.piggyReplayMask()
                    )
                }
                if (totalIncome > 0) {
                    Text(
                        text = if (isPrivacyMode) "••••" else "+${getCurrencySymbol(displayCurrency)} ${String.format(Locale.getDefault(), "%,.0f", totalIncome)}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF10B981),
                        modifier = Modifier.piggyReplayMask()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Transactions List or Empty State
        if (filteredTransactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                com.oryno.piggy_ledger.ui.components.MinimalEmptyState(
                    icon = com.oryno.piggy_ledger.ui.components.MinimalEmptyIcons.Receipt,
                    title = if (hasActiveFilters || searchQuery.isNotEmpty()) {
                        stringResource(R.string.empty_tx_filter_title)
                    } else {
                        stringResource(R.string.empty_tx_title)
                    },
                    subtitle = if (hasActiveFilters || searchQuery.isNotEmpty()) {
                        stringResource(R.string.empty_tx_filter_subtitle)
                    } else {
                        stringResource(R.string.empty_tx_subtitle)
                    },
                    accentColor = PinkPrimary,
                    ctaLabel = if (hasActiveFilters || searchQuery.isNotEmpty()) {
                        stringResource(R.string.reset_filters)
                    } else null,
                    ctaIcon = if (hasActiveFilters || searchQuery.isNotEmpty()) {
                        com.oryno.piggy_ledger.ui.components.MinimalEmptyIcons.Refresh
                    } else null,
                    onCtaClick = if (hasActiveFilters || searchQuery.isNotEmpty()) {
                        {
                            selectedAccountId = null
                            selectedTypeFilter = TxTypeFilter.ALL
                            selectedTimeFilter = TxTimeFilter.ALL_TIME
                            selectedCategoryKey = null
                            searchQuery = ""
                        }
                    } else null,
                    ctaTestTag = "all_tx_reset_filters_btn",
                    useDarkCta = true
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 6.dp,
                    bottom = 28.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredTransactions, key = { it.id }) { tx ->
                    MinimalTransactionRow(
                        tx = tx,
                        accounts = accounts,
                        customCategories = customCategories,
                        appCurrency = appCurrency,
                        isPrivacyMode = isPrivacyMode,
                        onClick = { selectedTxForDetails = tx }
                    )
                }
            }
        }
    }

    // FILTER BOTTOM SHEET
    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            containerColor = Color.White,
            dragHandle = { BottomSheetDefaults.DragHandle(color = MinimalHairline) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.filter_options),
                        fontSize = responsiveTextSize(20f, stringResource(R.string.filter_options), minSp = 16f),
                        fontWeight = FontWeight.Black,
                        color = NavyDark,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(onClick = {
                        selectedAccountId = null
                        selectedTypeFilter = TxTypeFilter.ALL
                        selectedTimeFilter = TxTimeFilter.ALL_TIME
                        selectedCategoryKey = null
                    }) {
                        Text(stringResource(R.string.reset_filters), color = PinkPrimary, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.filter_by_account_label),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedAccountId == null,
                        onClick = { selectedAccountId = null },
                        label = { Text(stringResource(R.string.all_accounts_option)) }
                    )
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
                            label = { Text(acc.name, modifier = Modifier.piggyReplayMask()) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(R.string.filter_by_type),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTypeFilter == TxTypeFilter.ALL,
                        onClick = { selectedTypeFilter = TxTypeFilter.ALL },
                        label = { Text(stringResource(R.string.type_all)) }
                    )
                    FilterChip(
                        selected = selectedTypeFilter == TxTypeFilter.EXPENSE,
                        onClick = { selectedTypeFilter = TxTypeFilter.EXPENSE },
                        label = { Text(stringResource(R.string.type_expense)) }
                    )
                    FilterChip(
                        selected = selectedTypeFilter == TxTypeFilter.INCOME,
                        onClick = { selectedTypeFilter = TxTypeFilter.INCOME },
                        label = { Text(stringResource(R.string.type_income)) }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(R.string.filter_by_date),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTimeFilter == TxTimeFilter.ALL_TIME,
                        onClick = { selectedTimeFilter = TxTimeFilter.ALL_TIME },
                        label = { Text(stringResource(R.string.time_all_time)) }
                    )
                    FilterChip(
                        selected = selectedTimeFilter == TxTimeFilter.THIS_MONTH,
                        onClick = { selectedTimeFilter = TxTimeFilter.THIS_MONTH },
                        label = { Text(stringResource(R.string.time_this_month)) }
                    )
                    FilterChip(
                        selected = selectedTimeFilter == TxTimeFilter.LAST_MONTH,
                        onClick = { selectedTimeFilter = TxTimeFilter.LAST_MONTH },
                        label = { Text(stringResource(R.string.time_last_month)) }
                    )
                    FilterChip(
                        selected = selectedTimeFilter == TxTimeFilter.LAST_3_MONTHS,
                        onClick = { selectedTimeFilter = TxTimeFilter.LAST_3_MONTHS },
                        label = { Text(stringResource(R.string.time_last_3_months)) }
                    )
                    FilterChip(
                        selected = selectedTimeFilter == TxTimeFilter.THIS_YEAR,
                        onClick = { selectedTimeFilter = TxTimeFilter.THIS_YEAR },
                        label = { Text(stringResource(R.string.time_this_year)) }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(R.string.filter_by_category),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryKey == null,
                        onClick = { selectedCategoryKey = null },
                        label = { Text(stringResource(R.string.type_all)) }
                    )
                    CategoryRegistry.mergeCategories(customCategories, includeTransfer = false).forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryKey == cat.key,
                            onClick = { selectedCategoryKey = cat.key },
                            label = { Text(resolveCategoryDisplayNameWithCustom(cat.key, customCategories)) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                ) {
                    Text(
                        text = stringResource(R.string.apply_filters),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }

    // TRANSACTION DETAILS BOTTOM SHEET
    var showCategoryPickerSheet by remember { mutableStateOf(false) }

    selectedTxForDetails?.let { tx ->
        val formattedDateOnly = remember(tx.timestamp) {
            SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                .format(Date(tx.timestamp))
                .uppercase(Locale.getDefault())
        }
        val formattedTimeOnly = remember(tx.timestamp) {
            SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(tx.timestamp))
        }

        val isParsed = tx.merchant.contains("|")
        val rawCategoryKey = if (isParsed) tx.merchant.substringBefore("|") else ""
        val (txTitle, txIcon, txCategoryDisplay) = if (isParsed) {
            val parts = tx.merchant.split("|", limit = 2)
            val key = parts[0]
            val desc = parts.getOrNull(1) ?: ""
            val localizedCatName = resolveCategoryDisplayNameWithCustom(key, customCategories)
            val icon = CategoryRegistry.resolveIcon(key, customCategories)
            val title = if (desc.isNotBlank()) desc else localizedCatName
            Triple(title, icon, localizedCatName)
        } else {
            val legacyMeta = getCategoryAndIconForMerchant(tx.merchant)
            Triple(tx.merchant, legacyMeta.second, legacyMeta.first)
        }

        val txAccount = accounts.find { it.id == tx.account_id }
        val isExpense = tx.amount < 0
        val amountColor = if (isExpense) NavyDark else Color(0xFF10B981)
        val amountSign = if (isExpense) "-" else "+"
        val rawAmountStr = String.format(Locale.getDefault(), "%,.2f", kotlin.math.abs(tx.amount))
        val currencySymbolDetails = txAccount?.currency?.let { getCurrencySymbol(it) } ?: getCurrencySymbol(appCurrency)

        ModalBottomSheet(
            onDismissRequest = { selectedTxForDetails = null },
            containerColor = Color.White,
            dragHandle = { BottomSheetDefaults.DragHandle(color = MinimalHairline) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PinkPrimary.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = txIcon,
                        contentDescription = null,
                        tint = PinkPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isPrivacyMode) "••••••" else "$amountSign$currencySymbolDetails $rawAmountStr",
                        fontSize = responsiveTextSize(
                            baseSp = 28f,
                            text = if (isPrivacyMode) "••••••" else "$amountSign$currencySymbolDetails $rawAmountStr",
                            minSp = 20f
                        ),
                        fontWeight = FontWeight.Black,
                        color = amountColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (tx.amount < 0) "Expense" else "Income",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (tx.amount < 0) Color(0xFFEF4444) else Color(0xFF10B981)
                    )
                }

                HorizontalDivider(color = MinimalHairline, thickness = 1.dp)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    DetailRow(label = "Title", value = txTitle, maskValue = true)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showCategoryPickerSheet = true }
                            .testTag("tx_detail_change_category"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.detail_label_category),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextLight
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = txCategoryDisplay.ifBlank { stringResource(R.string.category_other) },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = PinkPrimary
                            )
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.change_category_title),
                                tint = PinkPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    if (txAccount != null) {
                        DetailRow(
                            label = "Account",
                            value = txAccount.name,
                            maskValue = true,
                            icon = {
                                BrandLogo(
                                    provider = txAccount.provider,
                                    accountType = txAccount.type,
                                    iconColorHex = txAccount.icon_color,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }

                    DetailRow(
                        label = stringResource(R.string.detail_label_date),
                        value = formattedDateOnly
                    )

                    DetailRow(
                        label = stringResource(R.string.detail_label_time),
                        value = formattedTimeOnly
                    )

                    DetailRow(
                        label = "Logged Via",
                        value = when (tx.source) {
                            "AUTOMATIC_SMS" -> stringResource(R.string.source_logged_sms)
                            "AUTOMATIC_NOTIFICATION" -> stringResource(R.string.source_logged_app_notification)
                            "LOAN_SYNC" -> stringResource(R.string.source_logged_loan_sync)
                            else -> stringResource(R.string.source_logged_manual)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { selectedTxForDetails = null },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyDark),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.close), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (showCategoryPickerSheet) {
            TransactionCategoryPickerSheet(
                currentCategoryKey = rawCategoryKey,
                customCategories = customCategories,
                onCategorySelected = { chosenKey ->
                    viewModel.updateAccountTransactionCategory(tx, chosenKey)
                    val cleanMerchant = if (tx.merchant.contains("|")) {
                        tx.merchant.substringAfter("|").trim()
                    } else {
                        tx.merchant.trim()
                    }
                    selectedTxForDetails = tx.copy(
                        merchant = "$chosenKey|${cleanMerchant.ifBlank { "Transaction" }}"
                    )
                    showCategoryPickerSheet = false
                },
                onDismiss = { showCategoryPickerSheet = false }
            )
        }
    }
}

@Composable
private fun MinimalFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) NavyDark else MinimalPillBg,
        modifier = Modifier.height(32.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MinimalHintText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MinimalTransactionRow(
    tx: AccountTransaction,
    accounts: List<Account>,
    customCategories: List<com.oryno.piggy_ledger.data.CustomCategoryRecord>,
    appCurrency: String,
    isPrivacyMode: Boolean,
    onClick: () -> Unit
) {
    val formattedDate = remember(tx.timestamp) {
        SimpleDateFormat("MMM d · hh:mm a", Locale.getDefault()).format(Date(tx.timestamp))
    }

    val isParsed = tx.merchant.contains("|")
    val (catDisplayName, txIcon, txDesc) = if (isParsed) {
        val parts = tx.merchant.split("|", limit = 2)
        val key = parts[0]
        val desc = parts.getOrNull(1) ?: ""
        val localizedCatName = resolveCategoryDisplayNameWithCustom(key, customCategories)
        val icon = CategoryRegistry.resolveIcon(key, customCategories)
        Triple(localizedCatName, icon, desc)
    } else {
        val legacyMeta = getCategoryAndIconForMerchant(tx.merchant)
        Triple(legacyMeta.first, legacyMeta.second, tx.merchant)
    }

    val txAccount = accounts.find { it.id == tx.account_id }
    val accountCurrency = txAccount?.currency?.let { getCurrencySymbol(it) } ?: getCurrencySymbol(appCurrency)
    val isExpense = tx.amount < 0
    val amountColor = if (isExpense) NavyDark else Color(0xFF10B981)
    val amountSign = if (isExpense) "-" else "+"
    val absAmount = kotlin.math.abs(tx.amount)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MinimalHairline),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isExpense) PinkPrimary.copy(alpha = 0.08f) else Color(0xFF10B981).copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = txIcon,
                    contentDescription = null,
                    tint = if (isExpense) PinkPrimary else Color(0xFF10B981),
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (txDesc.isNotBlank()) txDesc else catDisplayName,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NavyDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.piggyReplayMask(txDesc.isNotBlank())
                )
                Spacer(modifier = Modifier.height(2.dp))
                val metaLine = if (txAccount != null) "$formattedDate · ${txAccount.name}" else formattedDate
                Text(
                    text = metaLine,
                    fontSize = 11.5.sp,
                    color = MinimalHintText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.piggyReplayMask(txAccount != null)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = if (isPrivacyMode) "••••••" else "$amountSign$accountCurrency ${String.format(Locale.getDefault(), "%,.2f", absAmount)}",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = amountColor,
                maxLines = 1,
                modifier = Modifier.piggyReplayMask()
            )
        }
    }
}
