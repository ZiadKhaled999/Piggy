package com.oryno.piggy_ledger.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.ContentScale
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BottomSheetType {
    NONE,
    PROVIDER_SELECT,
    CURRENCY_SELECT,
    COLOR_SELECT,
    BANK_SELECT
}

data class ProviderInfo(val name: String, val color: Color, val iconColorHex: String)

@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = NavyDark
            )
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAccountScreen(
    accountId: String,
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val allAccounts by viewModel.allAccounts.collectAsState()
    val account = remember(allAccounts, accountId) {
        allAccounts.find { it.id == accountId && !it.is_deleted }
    }
    var hasInitializedFields by remember(accountId) { mutableStateOf(false) }
    
    var name by remember { mutableStateOf("") }
    var accountLabel by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AccountType.BANK) }
    var currency by remember { mutableStateOf("EGP") }
    var startingBalance by remember { mutableStateOf("") }
    var currentBalance by remember { mutableStateOf("") }
    var excludeFromAll by remember { mutableStateOf(false) }
    
    // Card specific
    var creditLimit by remember { mutableStateOf("") }
    var availableCredit by remember { mutableStateOf("") }
    var paymentDueDay by remember { mutableStateOf("") }
    var cardNumbers by remember { mutableStateOf("") }
    
    // Bank specific
    var bankAccountNo by remember { mutableStateOf("") }
    
    // Wallet specific
    var provider by remember { mutableStateOf("") }
    
    // Fees
    var instaPayFee by remember { mutableStateOf(true) }

    // Color & Icon Picker State
    var selectedColorHex by remember { mutableStateOf("#3B82F6") }
    var selectedIconName by remember { mutableStateOf("AccountBalance") }
    var userCustomizedColor by remember { mutableStateOf(false) }

    // Bottom Sheet State
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showBottomSheet by remember { mutableStateOf(false) }
    var bottomSheetType by remember { mutableStateOf(BottomSheetType.NONE) }
    var currencySearchQuery by remember { mutableStateOf("") }
    var bankSearchQuery by remember { mutableStateOf("") }
    
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var confirmNameInput by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }


    val packageAccountMap by viewModel.packageAccountMap.collectAsState()
    val customIdentifiers by viewModel.customIdentifiers.collectAsState()

    var linkedNotificationPackage by remember { mutableStateOf<String?>(null) }
    var linkedNotificationAppLabel by remember { mutableStateOf<String?>(null) }
    var isPackageInitialized by remember { mutableStateOf(false) }
    var customKeywordsInput by remember { mutableStateOf("") }
    var isKeywordsInitialized by remember { mutableStateOf(false) }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var showAppPickerSheet by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    val availableProviders = remember {
        val egyptWallets = listOf(
            ProviderInfo("Vodafone Cash", Color(0xFFE11D48), "#E11D48"),
            ProviderInfo("Orange Cash", Color(0xFFEA580C), "#EA580C"),
            ProviderInfo("e& Cash", Color(0xFF16A34A), "#16A34A"),
            ProviderInfo("WE Pay", Color(0xFF7C3AED), "#7C3AED"),
            ProviderInfo("InstaPay", Color(0xFF701A75), "#701A75"),
            ProviderInfo("Telda", Color(0xFF0F172A), "#0F172A"),
            ProviderInfo("Nexta", Color(0xFF0D9488), "#0D9488"),
            ProviderInfo("Klivvr", Color(0xFF2563EB), "#2563EB")
        )
        val catalogWallets = newProviderOptions()
            .filter { it.category in setOf("E-Wallet", "Fintech") }
            .map { opt ->
                val parsedColor = try {
                    Color(android.graphics.Color.parseColor(opt.defaultColorHex))
                } catch (_: Exception) {
                    Color(0xFF0D9488)
                }
                ProviderInfo(opt.name, parsedColor, opt.defaultColorHex)
            }
        (egyptWallets + catalogWallets).distinctBy { it.name.lowercase() }
    }

    val availableBanks = remember {
        val localBanks = listOf(
            "Commercial International Bank (CIB)",
            "National Bank of Egypt (NBE)",
            "Banque Misr",
            "QNB Alahli",
            "Banque Du Caire",
            "Arab African International Bank (AAIB)",
            "HSBC Egypt",
            "Alex Bank",
            "Faisal Islamic Bank",
            "Abu Dhabi Islamic Bank (ADIB)",
            "Credit Agricole Egypt",
            "Egyptian Gulf Bank (EG Bank)",
            "SAIB Bank",
            "Al Baraka Bank",
            "Housing and Development Bank (HDB)",
            "Attijariwafa Bank Egypt",
            "Arab Bank",
            "Abu Dhabi Commercial Bank (ADCB)",
            "EBank (Export Development Bank of Egypt)",
            "The United Bank of Egypt",
            "Suez Canal Bank",
            "Mashreq Bank",
            "Emirates NBD Egypt",
            "Citibank Egypt",
            "First Abu Dhabi Bank (FAB)",
            "Al Ahli Bank of Kuwait (ABK)",
            "National Bank of Kuwait (NBK)",
            "Ahli United Bank (AUB)",
            "Bank ABC Egypt",
            "aiBank (Arab Investment Bank)",
            "MIDBANK",
            "Arab International Bank (AIB)"
        )
        val catalogBanks = newProviderOptions()
            .filter { it.category in setOf("Bank", "Fintech", "Infrastructure") }
            .map { it.name }
        (localBanks + catalogBanks).distinct()
    }

    val customColors = listOf(
        "#3B82F6" to "Blue",
        "#8B5CF6" to "Purple",
        "#10B981" to "Emerald",
        "#F59E0B" to "Amber",
        "#EF4444" to "Red",
        "#EC4899" to "Pink",
        "#06B6D4" to "Cyan",
        "#14B8A6" to "Teal",
        "#6366F1" to "Indigo",
        "#22C55E" to "Green",
        "#F43F5E" to "Rose",
        "#1E293B" to "Slate"
    )

    LaunchedEffect(account?.id) {
        val current = account ?: return@LaunchedEffect
        if (!hasInitializedFields) {
            name = current.name
            type = current.type
            currency = current.currency
            startingBalance = current.starting_balance.toString()
            currentBalance = current.current_balance.toString()
            excludeFromAll = current.exclude_from_all
            creditLimit = current.credit_limit?.toString() ?: ""
            availableCredit = current.available_credit?.toString() ?: ""
            paymentDueDay = current.payment_due_day?.toString() ?: ""
            cardNumbers = current.card_numbers ?: ""
            bankAccountNo = current.bank_account_no ?: ""
            provider = current.provider ?: ""
            instaPayFee = current.insta_pay_fee
            selectedColorHex = current.icon_color
            selectedIconName = current.icon_name
            accountLabel = current.label ?: ""
            hasInitializedFields = true
        }
    }

    LaunchedEffect(packageAccountMap, accountId) {
        if (!isPackageInitialized) {
            val mappedPkg = packageAccountMap.entries.firstOrNull { accountId in it.value }?.key
            if (mappedPkg != null || packageAccountMap.isNotEmpty()) {
                linkedNotificationPackage = mappedPkg
                isPackageInitialized = true
            }
        }
    }

    LaunchedEffect(customIdentifiers, account?.id) {
        if (!isKeywordsInitialized && account != null) {
            val key = account.provider?.takeIf { it.isNotBlank() } ?: account.name
            val existing = customIdentifiers[account.id]
                ?: customIdentifiers[key]
                ?: customIdentifiers[account.name]
            if (!existing.isNullOrEmpty()) {
                customKeywordsInput = existing.joinToString(", ")
                isKeywordsInitialized = true
            }
        }
    }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) {
            loadInstalledApps(context, null)
        }
    }

    LaunchedEffect(provider, linkedNotificationPackage, installedApps) {
        if (installedApps.isNotEmpty()) {
            linkedNotificationAppLabel = linkedNotificationPackage?.let { pkg ->
                installedApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
            }
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PinkPrimary,
        unfocusedBorderColor = Color(0xFFE2E8F0),
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White,
        focusedLabelColor = PinkPrimary,
        unfocusedLabelColor = TextLight
    )

    fun openSheet(type: BottomSheetType) {
        bottomSheetType = type
        showBottomSheet = true
    }

    if (account == null) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.edit_account),
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            color = NavyDark
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.close), tint = NavyDark)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
                )
            },
            containerColor = Color(0xFFF8FAFC)
        ) { missingPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(missingPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.account_not_found_message),
                    fontSize = 15.sp,
                    color = TextLight,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                ) {
                    Text(stringResource(R.string.go_back), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        return
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    val editAccountTitle = stringResource(R.string.edit_account)
                    Text(
                        text = editAccountTitle,
                        fontWeight = FontWeight.Black,
                        fontSize = responsiveTitleSize(20f, editAccountTitle),
                        color = NavyDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = NavyDark)
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            if (name.isNotBlank() && account != null) {
                                val parsedLimit = creditLimit.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
                                val parsedAvailable = availableCredit.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
                                val parsedStarting = startingBalance.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
                                val parsedCurrent = currentBalance.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
                                if (type == AccountType.CARD && creditLimit.isNotBlank() && parsedLimit == null) {
                                    ToastUtil.show(context, context.getString(R.string.invalid_amount_error), Toast.LENGTH_SHORT)
                                    return@Button
                                }
                                if (type == AccountType.CARD && availableCredit.isNotBlank() && parsedAvailable == null) {
                                    ToastUtil.show(context, context.getString(R.string.invalid_amount_error), Toast.LENGTH_SHORT)
                                    return@Button
                                }
                                if (type != AccountType.CARD && currentBalance.isNotBlank() && parsedCurrent == null) {
                                    ToastUtil.show(context, context.getString(R.string.invalid_amount_error), Toast.LENGTH_SHORT)
                                    return@Button
                                }

                                isSaving = true
                                val currentEdited = parsedCurrent != null && parsedCurrent != account.current_balance
                                val startingEdited = parsedStarting != null && parsedStarting != account.starting_balance
                                val clampedDueDay = paymentDueDay.trim().toIntOrNull()?.coerceIn(1, 31)
                                val trimmedName = name.trim()
                                val trimmedProvider = provider.trim()
                                val updatedLogo = if (trimmedProvider.isNotBlank()) {
                                    getOnlineProviderLogoUrl(trimmedProvider) ?: account.logo_url
                                } else {
                                    account.logo_url
                                }
                                val snapshot = account

                                viewModel.updateAccountEdits(
                                    accountId = accountId,
                                    analyticsType = type.name,
                                    analyticsProvider = trimmedProvider.takeIf { it.isNotBlank() },
                                    analyticsCurrency = currency
                                ) { latest ->
                                    val resolvedLimit = if (creditLimit.isBlank()) null else parsedLimit ?: latest.credit_limit
                                    val resolvedAvailable = if (availableCredit.isBlank()) {
                                        if (latest.type != AccountType.CARD && type == AccountType.CARD) resolvedLimit else latest.available_credit
                                    } else {
                                        parsedAvailable
                                    }
                                    val initialBalance = if (type == AccountType.CARD) {
                                        latest.starting_balance
                                    } else if (startingEdited) {
                                        parsedStarting ?: latest.starting_balance
                                    } else {
                                        latest.starting_balance
                                    }
                                    val currentBalanceVal = computeEditedAccountBalance(
                                        original = latest,
                                        newType = type,
                                        newLimit = resolvedLimit,
                                        newAvailable = resolvedAvailable,
                                        parsedCurrentBalance = if (currentEdited) parsedCurrent else null,
                                        fallbackInitialBalance = latest.current_balance
                                    )
                                    latest.copy(
                                        name = trimmedName,
                                        type = type,
                                        icon_color = selectedColorHex,
                                        icon_name = selectedIconName,
                                        logo_url = updatedLogo,
                                        currency = currency,
                                        starting_balance = initialBalance,
                                        current_balance = currentBalanceVal,
                                        exclude_from_all = excludeFromAll,
                                        credit_limit = resolvedLimit,
                                        available_credit = resolvedAvailable,
                                        payment_due_day = clampedDueDay,
                                        card_numbers = cardNumbers.trim().takeIf { it.isNotBlank() },
                                        bank_account_no = bankAccountNo.trim().takeIf { it.isNotBlank() },
                                        provider = trimmedProvider.takeIf { it.isNotBlank() },
                                        insta_pay_fee = if (currency == "EGP") instaPayFee else false,
                                        label = accountLabel.trim().takeIf { it.isNotBlank() }
                                    )
                                }
                                viewModel.setAccountNotificationPackage(
                                    accountId = accountId,
                                    packageName = if (type != AccountType.CASH) linkedNotificationPackage else null
                                )
                                val parsedKeywords = customKeywordsInput
                                    .split(',', ';', '\n')
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                if (type != AccountType.CASH) {
                                    viewModel.setCustomIdentifierKeywords(accountId, parsedKeywords)
                                }
                                com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.toast_account_updated), Toast.LENGTH_SHORT)
                                onBack()
                            }
                        },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("save_account_button"),
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary, disabledContainerColor = PinkPrimary.copy(alpha = 0.5f)),
                        enabled = name.isNotBlank() && !isSaving
                    ) {
                        Text(stringResource(R.string.save), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = Color(0xFFF8FAFC)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // SECTION: General Info
            SectionCard(title = stringResource(R.string.general_info)) {
                // Account Name
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.account_name), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = { Text(stringResource(R.string.account_name_placeholder), color = TextLight) },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontWeight = FontWeight.Medium, color = NavyDark, fontSize = 16.sp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore(),
                        shape = RoundedCornerShape(12.dp),
                        colors = textFieldColors
                    )
                }

                // Account Label
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.account_label), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                    OutlinedTextField(
                        value = accountLabel,
                        onValueChange = { accountLabel = it },
                        placeholder = { Text(stringResource(R.string.account_label_placeholder), color = TextLight) },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontWeight = FontWeight.Medium, color = NavyDark, fontSize = 16.sp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore(),
                        shape = RoundedCornerShape(12.dp),
                        colors = textFieldColors
                    )
                }

                // Account Type
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.account_type), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val types = listOf<Triple<AccountType, String, androidx.compose.ui.graphics.vector.ImageVector>>(
                            Triple(AccountType.BANK, stringResource(R.string.bank), Icons.Default.AccountBalance),
                            Triple(AccountType.CARD, stringResource(R.string.card), Icons.Default.CreditCard),
                            Triple(AccountType.CASH, stringResource(R.string.cash), Icons.Default.Payments),
                            Triple(AccountType.WALLET, stringResource(R.string.e_wallet), Icons.Default.AccountBalanceWallet)
                        )
                        types.forEach { (accType, label, icon) ->
                            val isSelected = type == accType
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) PinkPrimary.copy(alpha = 0.1f) else Color.White)
                                    .clickable { 
                                        type = accType 
                                        provider = ""
                                        if (!userCustomizedColor) {
                                            selectedColorHex = when (accType) {
                                                AccountType.BANK -> "#3B82F6"
                                                AccountType.CARD -> "#8B5CF6"
                                                AccountType.CASH -> "#10B981"
                                                AccountType.WALLET -> "#F59E0B"
                                                else -> "#6366F1"
                                            }
                                            selectedIconName = when (accType) {
                                                AccountType.BANK -> "AccountBalance"
                                                AccountType.CARD -> "CreditCard"
                                                AccountType.CASH -> "Payments"
                                                AccountType.WALLET -> "AccountBalanceWallet"
                                                else -> "AccountBalance"
                                            }
                                        }
                                    }
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) PinkPrimary else Color(0xFFE2E8F0),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 4.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (isSelected) PinkPrimary else Color(0xFF64748B),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = if (isSelected) PinkPrimary else Color(0xFF334155)
                                    )
                                }
                            }
                        }
                    }
                }

                // Bank selection for BANK/CARD
                if (type == AccountType.BANK || type == AccountType.CARD) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.bank_card_issuer), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF8FAFC))
                                .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                                .clickable { openSheet(BottomSheetType.BANK_SELECT) }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AccountBalance, contentDescription = null, tint = PinkPrimary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = provider.ifBlank { stringResource(R.string.select_bank) },
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 16.sp,
                                    color = if (provider.isBlank()) TextLight else NavyDark
                                )
                            }
                            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextLight)
                        }
                    }
                }

                // Wallet provider selection for WALLET
                if (type == AccountType.WALLET) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.wallet_provider), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF8FAFC))
                                .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                                .clickable { openSheet(BottomSheetType.PROVIDER_SELECT) }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = PinkPrimary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = provider.ifBlank { stringResource(R.string.select_wallet_provider) },
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 16.sp,
                                    color = if (provider.isBlank()) TextLight else NavyDark
                                )
                            }
                            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextLight)
                        }
                    }
                }

                // Balance
                if (type != AccountType.CARD) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.current_balance), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                        OutlinedTextField(
                            value = currentBalance,
                            onValueChange = { input -> 
                                if (input.isEmpty() || input.toDoubleOrNull() != null || input == "-" || input == "-." || input == ".") {
                                    currentBalance = input 
                                }
                            },
                            placeholder = { Text("0.00", color = TextLight) },
                            singleLine = true,
                            textStyle = LocalTextStyle.current.copy(fontWeight = FontWeight.Medium, color = NavyDark, fontSize = 16.sp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .piggyReplayMask()
                                .piggyAutocaptureIgnore(),
                            shape = RoundedCornerShape(12.dp),
                            colors = textFieldColors,
                            leadingIcon = {
                                Text(
                                    text = availableCurrencies.find { it.code == currency }?.symbol ?: "$",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PinkPrimary,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        )
                    }
                }
                
                // Currency Selection
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.currency), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(androidx.compose.ui.graphics.Color(0xFFF8FAFC))
                            .border(1.dp, androidx.compose.ui.graphics.Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                            .clickable { showBottomSheet = true; bottomSheetType = BottomSheetType.CURRENCY_SELECT }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val currInfo = availableCurrencies.find { it.code == currency }
                            Text(
                                text = currInfo?.flag ?: "🇪🇬",
                                fontSize = 24.sp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (currInfo != null) "${currInfo.code} - ${currInfo.name}" else "EGP - Egyptian Pound",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = NavyDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextLight)
                    }
                }
            }

            // SECTION: Advanced Settings
            if (type == AccountType.CARD) {
                SectionCard(title = stringResource(R.string.credit_card_details)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.credit_limit), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                            OutlinedTextField(
                                value = creditLimit,
                                onValueChange = { creditLimit = it },
                                placeholder = { Text("0.00", color = TextLight) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .piggyReplayMask()
                                    .piggyAutocaptureIgnore(),
                                shape = RoundedCornerShape(12.dp),
                                colors = textFieldColors
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.available), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                            OutlinedTextField(
                                value = availableCredit,
                                onValueChange = { availableCredit = it },
                                placeholder = { Text("0.00", color = TextLight) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .piggyReplayMask()
                                    .piggyAutocaptureIgnore(),
                                shape = RoundedCornerShape(12.dp),
                                colors = textFieldColors
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.payment_due_day), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                            OutlinedTextField(
                                value = paymentDueDay,
                                onValueChange = { paymentDueDay = it },
                                placeholder = { Text("1 - 28", color = TextLight) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(12.dp),
                                colors = textFieldColors
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.card_numbers_optional), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                            OutlinedTextField(
                                value = cardNumbers,
                                onValueChange = { cardNumbers = it },
                                placeholder = { Text(stringResource(R.string.eg_card_numbers), color = TextLight) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .piggyReplayMask()
                                    .piggyAutocaptureIgnore(),
                                shape = RoundedCornerShape(12.dp),
                                colors = textFieldColors
                            )
                            Text(
                                text = stringResource(R.string.link_card_digits_desc),
                                fontSize = 12.sp,
                                color = TextLight,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }

            if (type == AccountType.BANK) {
                SectionCard(title = stringResource(R.string.bank_account_details)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.bank_account_number_optional), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                        OutlinedTextField(
                            value = bankAccountNo,
                            onValueChange = { bankAccountNo = it },
                            placeholder = { Text(stringResource(R.string.eg_account_number), color = TextLight) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .piggyReplayMask()
                                .piggyAutocaptureIgnore(),
                            shape = RoundedCornerShape(12.dp),
                            colors = textFieldColors
                        )
                        Text(
                            text = stringResource(R.string.bank_account_desc),
                            fontSize = 12.sp,
                            color = TextLight,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }

            // SECTION: Transaction Alerts (SMS & App Notifications)
            if (type != AccountType.CASH) {
                SectionCard(title = stringResource(R.string.sms_and_notification_automation_title)) {
                    NotificationAutomationSection(
                        providerOrName = provider.ifBlank { name },
                        customKeywords = customKeywordsInput,
                        onCustomKeywordsChange = { customKeywordsInput = it }
                    )

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.add_instapay_fee_label),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = NavyDark
                            )
                            Text(
                                text = stringResource(R.string.instapay_fee_desc_detail),
                                fontSize = 11.sp,
                                color = TextLight
                            )
                        }
                        Switch(
                            checked = instaPayFee,
                            onCheckedChange = { instaPayFee = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PinkPrimary
                            )
                        )
                    }
                }
            }

            // SECTION: Style & Customization
            SectionCard(title = stringResource(R.string.visual_style)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.card_theme_color), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(48.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(customColors) { (hex, label) ->
                            val isSelected = selectedColorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor(hex)))
                                    .clickable { 
                                        selectedColorHex = hex 
                                        userCustomizedColor = true
                                    }
                                    .border(
                                        width = 3.dp,
                                        color = if (isSelected) PinkPrimary else Color.Transparent,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // SECTION: Delete Account
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDeleteConfirmDialog = true }
                    .border(1.dp, Color(0xFFFEE2E2), RoundedCornerShape(20.dp)),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(painterResource(id = R.drawable.ic_chat_delete), contentDescription = stringResource(R.string.delete_account), tint = Color(0xFFEF4444), modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.delete_account), fontWeight = FontWeight.Bold, color = Color(0xFFEF4444), fontSize = 16.sp)
                }
            }

            Spacer(modifier = Modifier.height(60.dp))
        }
    }

    // Confirmation dialog for deletion
    if (showDeleteConfirmDialog) {
        ModalBottomSheet(
            onDismissRequest = { 
                showDeleteConfirmDialog = false
                confirmNameInput = ""
            },
            sheetState = sheetState,
            containerColor = Color.White,
            dragHandle = { BottomSheetDefaults.DragHandle(color = NavyDark.copy(alpha = 0.2f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.delete_account_confirm_title),
                    fontSize = responsiveTextSize(24f, stringResource(R.string.delete_account_confirm_title), minSp = 18f),
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = account?.name ?: "",
                        fontSize = responsiveTextSize(20f, account?.name ?: "", minSp = 15f),
                        fontWeight = FontWeight.SemiBold,
                        color = PinkPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .piggyReplayMask()
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(account?.name ?: ""))
                            com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.copied), Toast.LENGTH_SHORT)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy",
                            tint = PinkPrimary.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = stringResource(R.string.delete_account_confirm_msg),
                    fontSize = 14.sp,
                    color = TextLight,
                    textAlign = TextAlign.Center
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                Text(
                    text = stringResource(R.string.delete_account_confirm_hint),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = NavyDark,
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                OutlinedTextField(
                    value = confirmNameInput,
                    onValueChange = { confirmNameInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.delete_account_confirm_placeholder)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PinkPrimary,
                        unfocusedBorderColor = NavyDark.copy(alpha = 0.1f)
                    ),
                    singleLine = true
                )
                
                Spacer(modifier = Modifier.height(32.dp))
                
                val canDelete = confirmNameInput.trim() == account?.name?.trim()
                
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        viewModel.deleteAccount(accountId)
                        com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.toast_account_deleted), Toast.LENGTH_SHORT)
                        onBack()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    enabled = canDelete,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF4D4D),
                        disabledContainerColor = Color(0xFFFF4D4D).copy(alpha = 0.3f)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }

    // Modal Bottom Sheet
    if (showBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBottomSheet = false },
            sheetState = sheetState,
            containerColor = Color.White
        ) {
            when (bottomSheetType) {
                BottomSheetType.CURRENCY_SELECT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.8f)
                            .padding(bottom = 24.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.select_currency),
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = NavyDark,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                        OutlinedTextField(
                            value = currencySearchQuery,
                            onValueChange = { currencySearchQuery = it },
                            placeholder = { Text(stringResource(R.string.search_ellipsis), color = TextLight) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextLight) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = textFieldColors
                        )
                        val filteredCurrencies = availableCurrencies.filter {
                            it.code.contains(currencySearchQuery, ignoreCase = true) ||
                            it.name.contains(currencySearchQuery, ignoreCase = true) ||
                            it.symbol.contains(currencySearchQuery, ignoreCase = true)
                        }
                        LazyColumn {
                            items(filteredCurrencies) { item ->
                                val isSelected = currency == item.code
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            currency = item.code
                                            showBottomSheet = false
                                        }
                                        .background(if (isSelected) PinkPrimary.copy(alpha = 0.05f) else Color.Transparent)
                                        .padding(horizontal = 24.dp, vertical = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = item.flag, fontSize = 28.sp, modifier = Modifier.padding(end = 16.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = item.code, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NavyDark)
                                        Text(text = item.name, fontSize = 13.sp, color = TextLight)
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = PinkPrimary)
                                    } else {
                                        Text(text = item.symbol, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = TextLight)
                                    }
                                }
                            }
                        }
                    }
                }
                BottomSheetType.BANK_SELECT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.8f)
                            .padding(bottom = 24.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.select_bank),
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = NavyDark,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                        OutlinedTextField(
                            value = bankSearchQuery,
                            onValueChange = { bankSearchQuery = it },
                            placeholder = { Text(stringResource(R.string.search_banks_ellipsis), color = TextLight) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextLight) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = textFieldColors
                        )
                        val filteredBanks = availableBanks.filter {
                            it.contains(bankSearchQuery, ignoreCase = true)
                        }
                        LazyColumn {
                            items(filteredBanks) { bankName ->
                                val isSelected = provider == bankName
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            provider = bankName
                                            showBottomSheet = false
                                        }
                                        .background(if (isSelected) PinkPrimary.copy(alpha = 0.05f) else Color.Transparent)
                                        .padding(horizontal = 24.dp, vertical = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BrandLogo(
                                        provider = bankName,
                                        accountType = AccountType.BANK,
                                        iconColorHex = null,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(
                                        text = bankName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = NavyDark,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = PinkPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
                BottomSheetType.PROVIDER_SELECT -> {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.select_wallet_provider), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = NavyDark, modifier = Modifier.padding(bottom = 16.dp))
                        availableProviders.forEach { info ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        provider = info.name
                                        selectedColorHex = info.iconColorHex
                                        showBottomSheet = false
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(info.color))
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(info.name, fontWeight = FontWeight.Bold, color = NavyDark, fontSize = 16.sp, modifier = Modifier.weight(1f))
                                if (provider == info.name) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = PinkPrimary)
                                }
                            }
                        }
                    }
                }
                BottomSheetType.COLOR_SELECT -> {}
                BottomSheetType.NONE -> {}
            }
        }
    }

    if (showAppPickerSheet) {
        AppPickerBottomSheet(
            apps = installedApps,
            selectedPackage = linkedNotificationPackage,
            onAppSelected = { picked ->
                linkedNotificationPackage = picked?.packageName
                linkedNotificationAppLabel = picked?.label
            },
            onDismiss = { showAppPickerSheet = false }
        )
    }
}

internal fun computeEditedAccountBalance(
    original: com.oryno.piggy_ledger.data.Account,
    newType: AccountType,
    newLimit: Double?,
    newAvailable: Double?,
    parsedCurrentBalance: Double?,
    fallbackInitialBalance: Double
): Double {
    if (newType != AccountType.CARD) {
        return parsedCurrentBalance ?: fallbackInitialBalance
    }
    val typeChangedToCard = original.type != AccountType.CARD
    val limitChanged = original.credit_limit != newLimit
    val availableChanged = original.available_credit != newAvailable
    return if (typeChangedToCard || limitChanged || availableChanged) {
        (newAvailable ?: 0.0) - (newLimit ?: 0.0)
    } else {
        original.current_balance
    }
}
