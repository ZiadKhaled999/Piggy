package com.oryno.piggy_ledger.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.service.BankProviderRegistry
import com.oryno.piggy_ledger.service.SmsParser
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun sanitizeAccountDecimalInput(input: String, allowNegative: Boolean = false): String {
    val normalized = SmsParser.convertArabicDigitsAndSymbols(input)
    val sb = StringBuilder()
    var hasDot = false
    for (ch in normalized) {
        when {
            ch.isDigit() -> sb.append(ch)
            ch == '.' && !hasDot -> {
                sb.append(ch)
                hasDot = true
            }
            ch == '-' && allowNegative && sb.isEmpty() -> sb.append(ch)
            ch == ',' || ch == ' ' || ch == '\u066C' || ch == '\u060C' || ch == '\u00A0' -> Unit // ignore grouping separators while typing
        }
    }
    return sb.toString()
}

internal fun parseAccountDecimalInput(raw: String): Double? {
    val cleaned = SmsParser.convertArabicDigitsAndSymbols(raw)
        .trim()
        .replace(",", "")
        .replace("\u066C", "")
        .replace("\u060C", "")
        .replace("\u00A0", "")
        .replace(" ", "")
    if (cleaned.isEmpty() || cleaned == "-" || cleaned == "." || cleaned == "-.") return null
    return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
}

data class ProviderOption(
    val name: String,
    val domain: String,
    val defaultColorHex: String,
    val region: String = "Middle East",
    val category: String = "Bank"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAccountScreen(
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val defaultCurrency by viewModel.appCurrency.collectAsState()
    var currentStep by rememberSaveable { mutableIntStateOf(0) } // 0: Type, 1: Provider, 2: Channel, 3: Name/Style, 4: Balance, 5: Automation/Review

    var name by rememberSaveable { mutableStateOf("") }
    var accountLabel by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(AccountType.BANK) }
    var currency by rememberSaveable { mutableStateOf(defaultCurrency.ifBlank { "EGP" }) }
    var startingBalance by rememberSaveable { mutableStateOf("") }
    var excludeFromAll by rememberSaveable { mutableStateOf(false) }

    // Card specific
    var creditLimit by rememberSaveable { mutableStateOf("") }
    var availableCredit by rememberSaveable { mutableStateOf("") }
    var paymentDueDay by rememberSaveable { mutableStateOf("") }
    var cardNumbers by rememberSaveable { mutableStateOf("") }

    // Bank specific
    var bankAccountNo by rememberSaveable { mutableStateOf("") }

    // Provider / Logo
    var provider by rememberSaveable { mutableStateOf("") }
    var logoUrl by rememberSaveable { mutableStateOf<String?>(null) }

    // Fees
    var instaPayFee by rememberSaveable { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }

    // Color & Icon Picker State
    var selectedColorHex by rememberSaveable { mutableStateOf("#1E3A8A") }
    var selectedIconName by rememberSaveable { mutableStateOf("AccountBalance") }
    var userCustomizedColor by rememberSaveable { mutableStateOf(false) }

    // Alert Tracking Channel
    var trackingChannel by rememberSaveable { mutableStateOf(AccountTrackingChannel.SMS) }
    var showNotificationAccessPrompt by remember { mutableStateOf(false) }

    // Automation: Linked App Notifications & Custom Keywords
    var linkedNotificationPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var linkedNotificationAppLabel by rememberSaveable { mutableStateOf<String?>(null) }
    var userManuallyPickedApp by rememberSaveable { mutableStateOf(false) }
    var isAutoSuggestedApp by rememberSaveable { mutableStateOf(false) }
    var customKeywordsInput by rememberSaveable { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var showAppPickerSheet by remember { mutableStateOf(false) }

    val accounts by viewModel.linkableAccounts.collectAsState()

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.any { it }
        if (!granted) {
            ToastUtil.show(
                context,
                context.getString(R.string.sms_permission_denied_notice),
                Toast.LENGTH_SHORT
            )
        }
    }

    // Load installed apps once (avoids scanning PackageManager on every keystroke)
    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) {
            loadInstalledApps(context, null)
        }
    }

    // Re-score already loaded apps in memory when type or provider changes
    LaunchedEffect(type, provider, installedApps, userManuallyPickedApp) {
        if (type == AccountType.CASH) {
            linkedNotificationPackage = null
            linkedNotificationAppLabel = null
            isAutoSuggestedApp = false
        } else if (installedApps.isNotEmpty()) {
            val query = provider.ifBlank { "" }
            val rescored = if (query.isBlank()) {
                installedApps
            } else {
                installedApps.map { app ->
                    val score = BankProviderRegistry.scorePackageMatchForProvider(query, app.packageName, app.label)
                    app.copy(matchScore = score, isFinancial = app.isFinancial || score >= 40)
                }.sortedWith(
                    compareByDescending<InstalledAppInfo> { it.matchScore }
                        .thenByDescending { it.isFinancial }
                        .thenBy { it.label.lowercase() }
                )
            }
            if (rescored != installedApps) {
                installedApps = rescored
            }
            if (!userManuallyPickedApp) {
                val bestMatch = if (query.isNotBlank()) rescored.firstOrNull { it.matchScore >= 75 } else null
                linkedNotificationPackage = bestMatch?.packageName
                linkedNotificationAppLabel = bestMatch?.label
                isAutoSuggestedApp = bestMatch != null
            } else if (linkedNotificationPackage != null) {
                linkedNotificationAppLabel = rescored.firstOrNull { it.packageName == linkedNotificationPackage }?.label
                    ?: linkedNotificationAppLabel
            }
        }
    }

    val isCash = type == AccountType.CASH

    LaunchedEffect(currentStep, isCash) {
        PiggyAnalytics.trackScreen(
            screenName = "add_account_step_$currentStep",
            properties = mapOf("step" to currentStep, "is_cash" to isCash)
        )
    }

    val navigateBack: () -> Unit = {
        when {
            currentStep == 3 && isCash -> currentStep = 0
            currentStep > 0 -> currentStep--
            else -> onBack()
        }
    }

    // Handle back stack navigation
    BackHandler {
        navigateBack()
    }

    Scaffold(
        containerColor = Color(0xFFF8FAFC),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        val newAccountTitle = stringResource(R.string.new_account)
                        Text(
                            text = newAccountTitle,
                            fontWeight = FontWeight.ExtraBold,
                            color = NavyDark,
                            fontSize = responsiveTitleSize(19f, newAccountTitle),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isCash) {
                                when (currentStep) {
                                    0 -> stringResource(R.string.account_step_type_cash)
                                    3 -> stringResource(R.string.account_step_details_cash)
                                    4 -> stringResource(R.string.account_step_balance_cash)
                                    else -> stringResource(R.string.account_step_save_cash)
                                }
                            } else {
                                when (currentStep) {
                                    0 -> stringResource(R.string.account_step_1_of_6)
                                    1 -> stringResource(R.string.account_step_2_of_6)
                                    2 -> stringResource(R.string.account_step_3_of_6)
                                    3 -> stringResource(R.string.account_step_4_of_6)
                                    4 -> stringResource(R.string.account_step_5_of_6)
                                    else -> stringResource(R.string.account_step_6_of_6)
                                }
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PinkPrimary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = navigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = NavyDark
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val progressFraction = if (isCash) {
                when (currentStep) {
                    0 -> 0.25f
                    3 -> 0.50f
                    4 -> 0.75f
                    else -> 1.0f
                }
            } else {
                ((currentStep + 1) / 6f)
            }

            // STEP PROGRESS INDICATOR
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = PinkPrimary,
                trackColor = Color(0xFFE2E8F0)
            )

            // SLIDE CONTAINER WITH ANIMATED TRANSITIONS
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { width -> width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> -width } + fadeOut()
                        )
                    } else {
                        (slideInHorizontally { width -> -width } + fadeIn()).togetherWith(
                            slideOutHorizontally { width -> width } + fadeOut()
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                label = "AccountStepTransition"
            ) { step ->
                when (step) {
                    0 -> Slide0AccountType(
                        selectedType = type,
                        onTypeSelected = { selected ->
                            val previousType = type
                            type = selected
                            provider = ""
                            logoUrl = null
                            userManuallyPickedApp = false
                            linkedNotificationPackage = null
                            linkedNotificationAppLabel = null
                            isAutoSuggestedApp = false

                            // Clear stale fields from the previous account type
                            if (previousType != selected) {
                                creditLimit = ""
                                availableCredit = ""
                                paymentDueDay = ""
                                cardNumbers = ""
                                bankAccountNo = ""
                                if (previousType == AccountType.CASH && name == "Cash Wallet") {
                                    name = ""
                                }
                            }

                            if (selected == AccountType.CASH) {
                                trackingChannel = AccountTrackingChannel.NONE
                                instaPayFee = false
                            } else {
                                trackingChannel = AccountTrackingChannel.SMS
                                if (previousType == AccountType.CASH) {
                                    instaPayFee = true
                                }
                            }
                            if (!userCustomizedColor) {
                                selectedColorHex = when (selected) {
                                    AccountType.BANK -> "#1E3A8A"
                                    AccountType.CARD -> "#8B5CF6"
                                    AccountType.CASH -> "#10B981"
                                    AccountType.WALLET -> "#EA580C"
                                    else -> "#6366F1"
                                }
                                selectedIconName = when (selected) {
                                    AccountType.BANK -> "AccountBalance"
                                    AccountType.CARD -> "CreditCard"
                                    AccountType.CASH -> "Payments"
                                    AccountType.WALLET -> "AccountBalanceWallet"
                                    else -> "AccountBalance"
                                }
                            }
                            if (selected == AccountType.CASH && name.isBlank()) {
                                name = "Cash Wallet"
                            }
                        },
                        onNext = {
                            if (!viewModel.canAddAccount(accounts.size)) {
                                PiggyAnalytics.trackPaywallEvent(
                                    "limit_paywall_triggered",
                                    "add_account",
                                    mapOf("account_count" to accounts.size)
                                )
                                viewModel.openPaywall(
                                    startFeatureId = com.oryno.piggy_ledger.ui.paywall.PaywallFeatureIds.UNLIMITED_ACCOUNTS,
                                    reason = com.oryno.piggy_ledger.ui.paywall.PaywallReason.LIMIT_REACHED,
                                    limitContext = context.getString(R.string.pw_limit_accounts, accounts.size)
                                )
                                return@Slide0AccountType
                            }
                            PiggyAnalytics.trackEvent(
                                "account_type_selected",
                                mapOf("type" to type.name.lowercase())
                            )
                            if (type == AccountType.CASH) {
                                currentStep = 3 // Skip provider and alert channel slides for physical cash
                            } else {
                                currentStep = 1
                            }
                        }
                    )

                    1 -> Slide1ProviderSelection(
                        accountType = type,
                        selectedProvider = provider,
                        onProviderSelected = { provName, provColor, provLogoUrl ->
                            PiggyAnalytics.trackEvent(
                                "account_provider_selected",
                                mapOf("is_custom" to false, "provider" to provName)
                            )
                            provider = provName
                            logoUrl = provLogoUrl
                            name = provName
                            userManuallyPickedApp = false
                            if (!userCustomizedColor) {
                                selectedColorHex = provColor
                            }
                            currentStep = 2
                        },
                        onSkipOrCustom = { customName ->
                            PiggyAnalytics.trackEvent(
                                "account_provider_selected",
                                mapOf("is_custom" to true, "skipped" to customName.isBlank())
                            )
                            if (customName.isNotBlank()) {
                                provider = customName
                                logoUrl = buildLogoDevUrl(customName)
                                name = customName
                                userManuallyPickedApp = false
                            }
                            currentStep = 2
                        }
                    )

                    2 -> SlideMessageChannel(
                        accountType = type,
                        provider = provider.ifBlank { name },
                        logoUrl = logoUrl,
                        selectedChannel = trackingChannel,
                        onChannelSelected = { selected ->
                            PiggyAnalytics.trackEvent(
                                "account_tracking_channel_selected",
                                mapOf("channel" to selected.name.lowercase())
                            )
                            trackingChannel = selected
                            if (selected == AccountTrackingChannel.SMS) {
                                linkedNotificationPackage = null
                                linkedNotificationAppLabel = null
                                isAutoSuggestedApp = false
                                if (!PermissionUtils.hasSmsPermission(context)) {
                                    smsPermissionLauncher.launch(
                                        arrayOf(
                                            android.Manifest.permission.RECEIVE_SMS,
                                            android.Manifest.permission.READ_SMS
                                        )
                                    )
                                }
                            } else if (selected == AccountTrackingChannel.NOTIFICATION) {
                                if (!isListenerAccessGranted(context)) {
                                    showNotificationAccessPrompt = true
                                } else {
                                    showAppPickerSheet = true
                                }
                            }
                        },
                        linkedPackage = linkedNotificationPackage,
                        linkedAppLabel = linkedNotificationAppLabel,
                        onOpenAppPicker = {
                            if (!isListenerAccessGranted(context)) {
                                showNotificationAccessPrompt = true
                            } else {
                                showAppPickerSheet = true
                            }
                        },
                        onNext = { currentStep = 3 }
                    )

                    3 -> Slide2NameAndCustomization(
                        name = name,
                        onNameChange = { name = it },
                        accountLabel = accountLabel,
                        onAccountLabelChange = { accountLabel = it },
                        selectedColorHex = selectedColorHex,
                        onColorSelected = {
                            selectedColorHex = it
                            userCustomizedColor = true
                        },
                        selectedIconName = selectedIconName,
                        onIconSelected = { selectedIconName = it },
                        provider = provider,
                        accountType = type,
                        logoUrl = logoUrl,
                        onNext = { currentStep = 4 }
                    )

                    4 -> Slide3CurrencyAndBalance(
                        currency = currency,
                        onCurrencySelected = { currency = it },
                        accountType = type,
                        startingBalance = startingBalance,
                        onStartingBalanceChange = { startingBalance = it },
                        creditLimit = creditLimit,
                        onCreditLimitChange = { creditLimit = it },
                        availableCredit = availableCredit,
                        onAvailableCreditChange = { availableCredit = it },
                        paymentDueDay = paymentDueDay,
                        onPaymentDueDayChange = { paymentDueDay = it },
                        onNext = { currentStep = 5 }
                    )

                    5 -> Slide4AutomationAndReview(
                        name = name,
                        accountLabel = accountLabel,
                        accountType = type,
                        currency = currency,
                        startingBalance = startingBalance,
                        creditLimit = creditLimit,
                        availableCredit = availableCredit,
                        provider = provider,
                        logoUrl = logoUrl,
                        selectedColorHex = selectedColorHex,
                        cardNumbers = cardNumbers,
                        onCardNumbersChange = { cardNumbers = it },
                        bankAccountNo = bankAccountNo,
                        onBankAccountNoChange = { bankAccountNo = it },
                        instaPayFee = instaPayFee,
                        onInstaPayFeeChange = { instaPayFee = it },
                        excludeFromAll = excludeFromAll,
                        onExcludeFromAllChange = { excludeFromAll = it },
                        trackingChannel = trackingChannel,
                        isSubmitting = isSubmitting,
                        linkedNotificationPackage = linkedNotificationPackage,
                        linkedNotificationAppLabel = linkedNotificationAppLabel,
                        isAutoSuggestedApp = isAutoSuggestedApp,
                        customKeywordsInput = customKeywordsInput,
                        onCustomKeywordsChange = { customKeywordsInput = it },
                        onOpenAppPicker = { showAppPickerSheet = true },
                        onClearLinkedApp = {
                            userManuallyPickedApp = true
                            linkedNotificationPackage = null
                            linkedNotificationAppLabel = null
                            isAutoSuggestedApp = false
                        },
                        onCreateAccount = {
                            if (isSubmitting) return@Slide4AutomationAndReview
                            PiggyAnalytics.trackEvent(
                                "add_account_submit_clicked",
                                mapOf(
                                    "account_type" to type.name.lowercase(),
                                    "tracking_channel" to trackingChannel.name.lowercase(),
                                    "has_custom_keywords" to customKeywordsInput.isNotBlank()
                                )
                            )

                            if (name.isNotBlank() && viewModel.canAddAccount(accounts.size)) {
                                val parsedCreditLimit = creditLimit.trim().takeIf { it.isNotEmpty() }
                                    ?.let { parseAccountDecimalInput(it) }
                                    ?.takeIf { it > 0.0 }
                                if (type == AccountType.CARD && parsedCreditLimit == null) {
                                    ToastUtil.show(context, context.getString(R.string.error_enter_valid_credit_limit), Toast.LENGTH_SHORT)
                                    return@Slide4AutomationAndReview
                                }
                                val limit = parsedCreditLimit ?: 0.0

                                val parsedAvailable = availableCredit.trim().takeIf { it.isNotEmpty() }
                                    ?.let { parseAccountDecimalInput(it) }
                                if (type == AccountType.CARD && availableCredit.isNotBlank() && parsedAvailable == null) {
                                    ToastUtil.show(context, context.getString(R.string.error_enter_valid_target_amount), Toast.LENGTH_SHORT)
                                    return@Slide4AutomationAndReview
                                }
                                val available = parsedAvailable ?: limit
                                if (type == AccountType.CARD && parsedAvailable != null && parsedAvailable > limit) {
                                    ToastUtil.show(context, context.getString(R.string.warning_available_exceeds_limit), Toast.LENGTH_SHORT)
                                }

                                val parsedStarting = startingBalance.trim().takeIf { it.isNotEmpty() }
                                    ?.let { parseAccountDecimalInput(it) }
                                if (type != AccountType.CARD && startingBalance.isNotBlank() && parsedStarting == null) {
                                    ToastUtil.show(context, context.getString(R.string.error_enter_valid_target_amount), Toast.LENGTH_SHORT)
                                    return@Slide4AutomationAndReview
                                }

                                val rawDueDay = paymentDueDay.trim()
                                val validatedDueDay = if (type == AccountType.CARD && rawDueDay.isNotEmpty()) {
                                    val dayInt = rawDueDay.toIntOrNull()
                                    if (dayInt == null || dayInt !in 1..31) {
                                        ToastUtil.show(context, context.getString(R.string.error_invalid_due_day), Toast.LENGTH_SHORT)
                                        return@Slide4AutomationAndReview
                                    }
                                    dayInt
                                } else {
                                    null
                                }

                                val initialBalance = if (type == AccountType.CARD) {
                                    (available - limit).takeIf { it.isFinite() } ?: 0.0
                                } else {
                                    parsedStarting ?: 0.0
                                }
                                val effectiveInstaPayFee = if (type != AccountType.CASH && currency.equals("EGP", ignoreCase = true)) {
                                    instaPayFee
                                } else {
                                    false
                                }

                                val finalLogoUrl = logoUrl ?: getOnlineProviderLogoUrl(provider)
                                val parsedKeywords = customKeywordsInput
                                    .split(',', ';', '\n')
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }

                                val finalLinkedPackage = if (type != AccountType.CASH && trackingChannel == AccountTrackingChannel.NOTIFICATION) {
                                    linkedNotificationPackage
                                } else {
                                    null
                                }

                                isSubmitting = true
                                viewModel.addAccount(
                                    account = Account(
                                        name = name.trim(),
                                        type = type,
                                        icon_color = selectedColorHex,
                                        icon_name = selectedIconName,
                                        logo_url = finalLogoUrl,
                                        currency = currency,
                                        starting_balance = initialBalance,
                                        exclude_from_all = excludeFromAll,
                                        credit_limit = parsedCreditLimit,
                                        available_credit = if (type == AccountType.CARD) available else null,
                                        payment_due_day = validatedDueDay,
                                        card_numbers = cardNumbers.takeIf { it.isNotBlank() },
                                        bank_account_no = bankAccountNo.takeIf { it.isNotBlank() },
                                        provider = provider.takeIf { it.isNotBlank() },
                                        insta_pay_fee = effectiveInstaPayFee,
                                        label = accountLabel.takeIf { it.isNotBlank() }
                                    ),
                                    linkedNotificationPackage = finalLinkedPackage,
                                    customKeywords = parsedKeywords,
                                    onResult = { result ->
                                        result.onSuccess {
                                            com.oryno.piggy_ledger.ui.ToastUtil.show(
                                                context,
                                                context.getString(R.string.toast_account_added),
                                                Toast.LENGTH_SHORT
                                            )
                                            onBack()
                                        }.onFailure {
                                            isSubmitting = false
                                            com.oryno.piggy_ledger.ui.ToastUtil.show(
                                                context,
                                                context.getString(R.string.error_could_not_save_account),
                                                Toast.LENGTH_SHORT
                                            )
                                        }
                                    }
                                )
                            } else if (name.isNotBlank()) {
                                PiggyAnalytics.trackPaywallEvent(
                                    "limit_paywall_triggered",
                                    "add_account",
                                    mapOf("account_count" to accounts.size)
                                )
                                viewModel.openPaywall(
                                    startFeatureId = com.oryno.piggy_ledger.ui.paywall.PaywallFeatureIds.UNLIMITED_ACCOUNTS,
                                    reason = com.oryno.piggy_ledger.ui.paywall.PaywallReason.LIMIT_REACHED,
                                    limitContext = context.getString(R.string.pw_limit_accounts, accounts.size)
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    if (showNotificationAccessPrompt) {
        NotificationAccessPromptBottomSheet(
            providerName = provider.ifBlank { name }.ifBlank { "your provider" },
            onAccessGranted = {
                showNotificationAccessPrompt = false
                showAppPickerSheet = true
            },
            onDismiss = { showNotificationAccessPrompt = false }
        )
    }

    if (showAppPickerSheet) {
        AppPickerBottomSheet(
            apps = installedApps,
            selectedPackage = linkedNotificationPackage,
            onAppSelected = { picked ->
                userManuallyPickedApp = true
                linkedNotificationPackage = picked?.packageName
                linkedNotificationAppLabel = picked?.label
                isAutoSuggestedApp = false
            },
            onDismiss = { showAppPickerSheet = false }
        )
    }
}

// ==========================================
// SLIDE 0: CHOOSE ACCOUNT TYPE
// ==========================================
@Composable
fun Slide0AccountType(
    selectedType: AccountType,
    onTypeSelected: (AccountType) -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "SELECT ACCOUNT TYPE",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF94A3B8),
            letterSpacing = 1.2.sp
        )
        Text(
            text = "What kind of account are you tracking?",
            fontSize = 15.sp,
            color = TextLight,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        val accountTypes = listOf(
            Triple(AccountType.BANK, "Bank Account", "Checking, Savings & CD accounts"),
            Triple(AccountType.CARD, "Credit / Debit Card", "Revolving credit, limit & due day tracking"),
            Triple(AccountType.WALLET, "E-Wallet", "Vodafone Cash, Orange, e&, WE & InstaPay"),
            Triple(AccountType.CASH, "Cash & Physical Wallet", "Track paper currency and physical spendings")
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            accountTypes.forEach { (type, title, subtitle) ->
                val isSelected = selectedType == type
                val icon = when (type) {
                    AccountType.BANK -> Icons.Default.AccountBalance
                    AccountType.CARD -> Icons.Default.CreditCard
                    AccountType.WALLET -> Icons.Default.AccountBalanceWallet
                    AccountType.CASH -> Icons.Default.Payments
                    else -> Icons.Default.AccountBalance
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onTypeSelected(type) },
                    color = Color.White,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) PinkPrimary else Color(0xFFE2E8F0)
                    ),
                    shadowElevation = if (isSelected) 3.dp else 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) PinkPrimary.copy(alpha = 0.12f) else Color(0xFFF1F5F9)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isSelected) PinkPrimary else NavyDark,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyDark
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                fontSize = 12.sp,
                                color = Color(0xFF64748B),
                                lineHeight = 16.sp
                            )
                        }

                        RadioButton(
                            selected = isSelected,
                            onClick = { onTypeSelected(type) },
                            colors = RadioButtonDefaults.colors(selectedColor = PinkPrimary)
                        )
                    }
                }
            }
        }

        Button(
            onClick = onNext,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
        ) {
            Text(stringResource(R.string.next_choose_provider), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

// ==========================================
// SLIDE 1: PROVIDER SELECTION WITH LOGO.DEV
// ==========================================
@Composable
fun Slide1ProviderSelection(
    accountType: AccountType,
    selectedProvider: String,
    onProviderSelected: (name: String, colorHex: String, logoUrl: String?) -> Unit,
    onSkipOrCustom: (customName: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var customInput by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf("All") }
    var selectedCategory by remember { mutableStateOf("All") }

    val walletProviders = remember {
        listOf(
            ProviderOption("Vodafone Cash", "vodafone.com", "#E11D48", "Middle East", "E-Wallet"),
            ProviderOption("Orange Cash", "orange.com", "#EA580C", "Middle East", "E-Wallet"),
            ProviderOption("e& Cash", "eand.com", "#16A34A", "Middle East", "E-Wallet"),
            ProviderOption("WE Pay", "te.eg", "#7C3AED", "Middle East", "E-Wallet"),
            ProviderOption("InstaPay", "instapay.eg", "#701A75", "Middle East", "E-Wallet"),
            ProviderOption("Telda", "telda.app", "#0F172A", "Middle East", "E-Wallet")
        )
    }

    val bankProviders = remember {
        listOf(
            ProviderOption("Commercial International Bank (CIB)", "cibeg.com", "#1E3A8A", "Middle East", "Bank"),
            ProviderOption("National Bank of Egypt (NBE)", "nbe.com.eg", "#005B41", "Middle East", "Bank"),
            ProviderOption("Banque Misr", "banquemisr.com", "#900C3F", "Middle East", "Bank"),
            ProviderOption("QNB Alahli", "qnbalahli.com", "#6F1E51", "Middle East", "Bank"),
            ProviderOption("Banque Du Caire", "bdc.com.eg", "#E05B00", "Middle East", "Bank"),
            ProviderOption("Arab African International Bank (AAIB)", "aaib.com", "#1E3A8A", "Middle East", "Bank"),
            ProviderOption("HSBC Egypt", "hsbc.com.eg", "#E50914", "Middle East", "Bank"),
            ProviderOption("Alex Bank", "alexbank.com", "#4D1A7F", "Middle East", "Bank"),
            ProviderOption("Faisal Islamic Bank", "faisalbank.com.eg", "#1B4D3E", "Middle East", "Bank"),
            ProviderOption("Abu Dhabi Islamic Bank (ADIB)", "adib.eg", "#0D9488", "Middle East", "Bank"),
            ProviderOption("Credit Agricole Egypt", "credit-agricole.com.eg", "#059669", "Middle East", "Bank"),
            ProviderOption("Emirates NBD Egypt", "emiratesnbd.com.eg", "#1E3A8A", "Middle East", "Bank"),
            ProviderOption("Housing and Development Bank (HDB)", "hdb-egypt.com", "#059669", "Middle East", "Bank"),
            ProviderOption("Egyptian Gulf Bank (EG Bank)", "eg-bank.com", "#0A2540", "Middle East", "Bank"),
            ProviderOption("SAIB Bank", "saib.com.eg", "#1E3A8A", "Middle East", "Bank"),
            ProviderOption("Al Baraka Bank", "albaraka.com.eg", "#8B5A2B", "Middle East", "Bank"),
            ProviderOption("Attijariwafa Bank Egypt", "attijariwafabank.com.eg", "#EAB308", "Middle East", "Bank"),
            ProviderOption("Arab Bank", "arabbank.com.eg", "#006400", "Middle East", "Bank"),
            ProviderOption("Abu Dhabi Commercial Bank (ADCB)", "adcb.com.eg", "#D32F2F", "Middle East", "Bank"),
            ProviderOption("Citibank Egypt", "citibank.com", "#0288D1", "Middle East", "Bank"),
            ProviderOption("Mashreq Bank", "mashreqbank.com", "#FF5722", "Middle East", "Bank"),
            ProviderOption("Suez Canal Bank", "scbank.com.eg", "#0D47A1", "Middle East", "Bank"),
            ProviderOption("The United Bank", "theubeg.com", "#1565C0", "Middle East", "Bank"),
            ProviderOption("EBank", "ebank.com.eg", "#008080", "Middle East", "Bank"),
            ProviderOption("First Abu Dhabi Bank (FAB)", "bankfab.com", "#C8102E", "Middle East", "Bank"),
            ProviderOption("Al Ahli Bank of Kuwait (ABK)", "abkegypt.com", "#003366", "Middle East", "Bank"),
            ProviderOption("National Bank of Kuwait (NBK)", "nbk.com", "#002A54", "Middle East", "Bank"),
            ProviderOption("Ahli United Bank (AUB)", "aub.com.eg", "#800020", "Middle East", "Bank"),
            ProviderOption("Bank ABC Egypt", "bank-abc.com", "#008080", "Middle East", "Bank"),
            ProviderOption("aiBank (Arab Investment Bank)", "aibank.com.eg", "#0F172A", "Middle East", "Bank"),
            ProviderOption("MIDBANK", "midbank.com.eg", "#4A154B", "Middle East", "Bank"),
            ProviderOption("Arab International Bank (AIB)", "aib.com.eg", "#102A43", "Middle East", "Bank")
        )
    }

    val newProviders = remember { newProviderOptions() }
    val allProviders = remember { walletProviders + bankProviders + newProviders }

    val regionOptions = remember { listOf("All") + allProviders.map { it.region }.distinct().sorted() }
    val categoryOptions = remember { listOf("All") + allProviders.map { it.category }.distinct().sorted() }

    val accountTypeCategories = if (accountType == AccountType.WALLET) {
        setOf("E-Wallet", "Fintech")
    } else {
        setOf("Bank", "Fintech", "Infrastructure")
    }

    val activeList = allProviders.filter { it.category in accountTypeCategories }
    val filteredList = activeList.filter {
        (selectedRegion == "All" || it.region == selectedRegion) &&
        (selectedCategory == "All" || it.category == selectedCategory) &&
        (it.name.contains(searchQuery, ignoreCase = true) || it.domain.contains(searchQuery, ignoreCase = true) || it.region.contains(searchQuery, ignoreCase = true))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactWidth = maxWidth < 360.dp
        val horizontalPadding = if (isCompactWidth) 14.dp else 20.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding, vertical = 8.dp)
        ) {
            // Compact Modern Search Bar at the very top
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = if (accountType == AccountType.WALLET) "Search e-wallet..." else "Search bank (CIB, NBE, Misr)...",
                        fontSize = if (isCompactWidth) 12.sp else 13.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("provider_search_input"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = PinkPrimary,
                    unfocusedBorderColor = Color(0xFFE2E8F0)
                ),
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = if (isCompactWidth) 12.5.sp else 13.5.sp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Combined Single-Row Filter Chips (Region & Type)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(regionOptions) { region ->
                    val isSel = selectedRegion == region
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedRegion = region },
                        label = { Text(region, fontSize = 11.5.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal) }
                    )
                }
                items(categoryOptions.filter { it != "All" }) { cat ->
                    val isSel = selectedCategory == cat
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedCategory = if (isSel) "All" else cat },
                        label = { Text(cat, fontSize = 11.5.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Providers List takes maximum screen space
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredList) { prov ->
                    val localRes = getProviderDrawableRes(prov.name)
                    val logoUrl = if (localRes != null) null else buildLogoDevUrl(prov.domain)
                    val isSelected = selectedProvider == prov.name

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onProviderSelected(prov.name, prov.defaultColorHex, logoUrl) }
                            .testTag("provider_item_${prov.name.take(10)}"),
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) PinkPrimary else Color(0xFFE2E8F0)
                        ),
                        shadowElevation = if (isSelected) 1.dp else 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BrandLogo(
                                provider = prov.name,
                                accountType = accountType,
                                iconColorHex = prov.defaultColorHex,
                                logoUrl = logoUrl,
                                modifier = Modifier.size(38.dp)
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = prov.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isCompactWidth) 13.5.sp else 14.5.sp,
                                    color = NavyDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = prov.domain,
                                    fontSize = if (isCompactWidth) 11.sp else 11.5.sp,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (isSelected) PinkPrimary else Color(0xFFCBD5E1),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Custom Provider / Other
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Can't find your institution?",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyDark
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = customInput,
                                    onValueChange = { customInput = it },
                                    placeholder = { Text(stringResource(R.string.enter_custom_provider_name), fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = PinkPrimary,
                                        unfocusedBorderColor = Color(0xFFCBD5E1)
                                    ),
                                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.5.sp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { onSkipOrCustom(customInput.trim()) },
                                    enabled = customInput.isNotBlank(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(stringResource(R.string.use_btn), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                // Skip button inside scrollable list
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { onSkipOrCustom("") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                    ) {
                        Text(stringResource(R.string.skip_enter_custom_details), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = NavyDark)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

// ==========================================
// SLIDE 2: NAME, LABEL & CUSTOMIZATION
// ==========================================
@Composable
fun Slide2NameAndCustomization(
    name: String,
    onNameChange: (String) -> Unit,
    accountLabel: String,
    onAccountLabelChange: (String) -> Unit,
    selectedColorHex: String,
    onColorSelected: (String) -> Unit,
    selectedIconName: String,
    onIconSelected: (String) -> Unit,
    provider: String,
    accountType: AccountType,
    logoUrl: String?,
    onNext: () -> Unit
) {
    var showColorPickerSheet by remember { mutableStateOf(false) }

    val quickPresets = listOf(
        "#1E3A8A" to "Navy",
        "#3B82F6" to "Blue",
        "#8B5CF6" to "Purple",
        "#10B981" to "Emerald",
        "#EA580C" to "Orange",
        "#E11D48" to "Rose",
        "#0F172A" to "Slate"
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactWidth = maxWidth < 360.dp
        val isCompactHeight = maxHeight < 640.dp
        val horizontalPadding = if (isCompactWidth) 16.dp else 24.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadding, vertical = if (isCompactHeight) 8.dp else 12.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "NAME & CUSTOMIZATION",
                fontSize = if (isCompactWidth) 11.sp else 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF94A3B8),
                letterSpacing = 1.2.sp
            )
            Text(
                text = "Give your account a recognizable title & styling",
                fontSize = if (isCompactWidth) 12.sp else 13.sp,
                color = TextLight,
                modifier = Modifier.padding(top = 2.dp, bottom = if (isCompactHeight) 10.dp else 16.dp),
                textAlign = TextAlign.Center
            )

            // Live Card Preview (Interactive - Tap to change color)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { showColorPickerSheet = true }
                    .testTag("details_live_preview_card"),
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 4.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(getAccountGradient(selectedColorHex))
                        .padding(if (isCompactWidth) 14.dp else 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrandLogo(
                            provider = provider.ifBlank { name },
                            accountType = accountType,
                            iconColorHex = selectedColorHex,
                            logoUrl = logoUrl,
                            modifier = Modifier.size(if (isCompactWidth) 40.dp else 46.dp)
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name.ifBlank { "Account Name" },
                                fontSize = if (isCompactWidth) 16.sp else 18.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (accountLabel.isNotBlank()) {
                                Text(
                                    text = accountLabel,
                                    fontSize = if (isCompactWidth) 11.5.sp else 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Subtle Tap to change indicator
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = "Change color",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 18.dp))

            // Account Name Field
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    stringResource(R.string.account_name_required),
                    fontSize = if (isCompactWidth) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = { Text(stringResource(R.string.account_name_hint), fontSize = if (isCompactWidth) 12.sp else 13.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .piggyReplayMask()
                        .piggyAutocaptureIgnore()
                        .testTag("account_name_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = PinkPrimary,
                        unfocusedBorderColor = Color(0xFFE2E8F0)
                    ),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = if (isCompactWidth) 13.sp else 14.sp)
                )
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 14.dp))

            // Label / Nickname Field
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    stringResource(R.string.account_label_optional),
                    fontSize = if (isCompactWidth) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )
                OutlinedTextField(
                    value = accountLabel,
                    onValueChange = onAccountLabelChange,
                    placeholder = { Text(stringResource(R.string.account_label_hint), fontSize = if (isCompactWidth) 12.sp else 13.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .piggyReplayMask()
                        .piggyAutocaptureIgnore()
                        .testTag("account_label_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = PinkPrimary,
                        unfocusedBorderColor = Color(0xFFE2E8F0)
                    ),
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = if (isCompactWidth) 13.sp else 14.sp)
                )
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 14.dp else 18.dp))

            // Brand Color Section with Quick Swatches + Custom Color Picker Button
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.brand_color_label),
                        fontSize = if (isCompactWidth) 12.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark
                    )
                    TextButton(
                        onClick = { showColorPickerSheet = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("open_color_picker_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = PinkPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Color Picker",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = PinkPrimary
                        )
                    }
                }

                // Swatches Row + "Custom +" Button
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(quickPresets) { (hex, _) ->
                        val color = parseHexColor(hex)
                        val isSelected = selectedColorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(if (isCompactWidth) 34.dp else 38.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { onColorSelected(hex) }
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) PinkPrimary else Color(0xFFCBD5E1),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    // Custom Color Button in Row
                    item {
                        Surface(
                            modifier = Modifier
                                .height(if (isCompactWidth) 34.dp else 38.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { showColorPickerSheet = true }
                                .testTag("custom_color_picker_chip"),
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.sweepGradient(
                                                listOf(
                                                    Color.Red, Color.Yellow, Color.Green,
                                                    Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                                                )
                                            )
                                        )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Custom",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyDark
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 20.dp else 28.dp))

            Button(
                onClick = onNext,
                enabled = name.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompactHeight) 48.dp else 54.dp)
                    .testTag("details_next_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
            ) {
                Text(
                    stringResource(R.string.next_balance_currency),
                    fontSize = if (isCompactWidth) 14.5.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White)
            }
        }
    }

    if (showColorPickerSheet) {
        CardColorPickerBottomSheet(
            account = null,
            initialHexColor = selectedColorHex,
            onDismiss = { showColorPickerSheet = false },
            onSelectColor = { pickedHex ->
                onColorSelected(pickedHex)
                showColorPickerSheet = false
            }
        )
    }
}

// ==========================================
// SLIDE 3: CURRENCY & BALANCE
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Slide3CurrencyAndBalance(
    currency: String,
    onCurrencySelected: (String) -> Unit,
    accountType: AccountType,
    startingBalance: String,
    onStartingBalanceChange: (String) -> Unit,
    creditLimit: String,
    onCreditLimitChange: (String) -> Unit,
    availableCredit: String,
    onAvailableCreditChange: (String) -> Unit,
    paymentDueDay: String,
    onPaymentDueDayChange: (String) -> Unit,
    onNext: () -> Unit
) {
    var showCurrencyDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "CURRENCY & BALANCE",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF94A3B8),
            letterSpacing = 1.2.sp
        )
        Text(
            text = "Set account currency and current balance or limits",
            fontSize = 13.sp,
            color = TextLight,
            modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
        )

        // Currency Selector Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { showCurrencyDialog = true },
            color = Color.White,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val currInfo = availableCurrencies.find { it.code == currency }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = currInfo?.flag ?: "🇪🇬", fontSize = 24.sp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "${currInfo?.code ?: "EGP"} (${currInfo?.symbol ?: "EGP"})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = NavyDark
                        )
                        Text(
                            text = currInfo?.name ?: "Egyptian Pound",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PinkPrimary.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = "Change",
                        color = PinkPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (accountType != AccountType.CARD) {
            // Starting Balance for Bank, Wallet, Cash
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.starting_current_balance), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                OutlinedTextField(
                    value = startingBalance,
                    onValueChange = { input ->
                        onStartingBalanceChange(sanitizeAccountDecimalInput(input, allowNegative = true))
                    },
                    placeholder = { Text(stringResource(R.string.zero_amount_placeholder)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .piggyReplayMask()
                        .piggyAutocaptureIgnore(),
                    shape = RoundedCornerShape(16.dp),
                    leadingIcon = {
                        Text(
                            text = availableCurrencies.find { it.code == currency }?.symbol ?: currency,
                            fontWeight = FontWeight.Bold,
                            color = NavyDark,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = PinkPrimary,
                        unfocusedBorderColor = Color(0xFFE2E8F0)
                    )
                )
            }
        } else {
            // Card Credit Limit & Available Credit
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.total_credit_limit_required), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                    OutlinedTextField(
                        value = creditLimit,
                        onValueChange = { input ->
                            onCreditLimitChange(sanitizeAccountDecimalInput(input, allowNegative = false))
                        },
                        placeholder = { Text(stringResource(R.string.credit_limit_hint)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore(),
                        shape = RoundedCornerShape(16.dp),
                        leadingIcon = {
                            Text(
                                text = currency,
                                fontWeight = FontWeight.Bold,
                                color = NavyDark,
                                modifier = Modifier.padding(start = 12.dp)
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = PinkPrimary,
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        )
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.currently_available_credit), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                    OutlinedTextField(
                        value = availableCredit,
                        onValueChange = { input ->
                            onAvailableCreditChange(sanitizeAccountDecimalInput(input, allowNegative = false))
                        },
                        placeholder = { Text(creditLimit.ifBlank { "Same as credit limit" }) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore(),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = PinkPrimary,
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        )
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.payment_due_day_label), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyDark)
                    OutlinedTextField(
                        value = paymentDueDay,
                        onValueChange = { input ->
                            if (input.isEmpty() || input.all { it.isDigit() }) onPaymentDueDayChange(input)
                        },
                        placeholder = { Text(stringResource(R.string.due_day_hint)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = PinkPrimary,
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = onNext,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
        ) {
            Text(stringResource(R.string.next_automation_review), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }

    // Currency Selection Modal BottomSheet
    if (showCurrencyDialog) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var query by remember { mutableStateOf("") }
        val filtered = availableCurrencies.filter {
            it.code.contains(query, ignoreCase = true) || it.name.contains(query, ignoreCase = true)
        }

        ModalBottomSheet(
            onDismissRequest = { showCurrencyDialog = false },
            sheetState = sheetState,
            containerColor = Color.White,
            dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFFCBD5E1)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.75f)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select Currency",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = NavyDark
                    )
                    IconButton(onClick = { showCurrencyDialog = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF94A3B8))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.search_currency_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextLight) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF8FAFC),
                        unfocusedContainerColor = Color(0xFFF8FAFC),
                        focusedBorderColor = PinkPrimary,
                        unfocusedBorderColor = Color(0xFFE2E8F0)
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered) { curr ->
                        val isSelected = curr.code.equals(currency, ignoreCase = true)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onCurrencySelected(curr.code)
                                    showCurrencyDialog = false
                                },
                            color = if (isSelected) PinkPrimary.copy(alpha = 0.08f) else Color.Transparent,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(curr.flag, fontSize = 26.sp)
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = curr.code,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = if (isSelected) PinkPrimary else NavyDark
                                    )
                                    Text(curr.name, fontSize = 12.sp, color = TextLight)
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = PinkPrimary)
                                } else {
                                    Text(
                                        text = curr.symbol,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF64748B),
                                        fontSize = 15.sp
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

// ==========================================
// SLIDE 4: AUTOMATION & REVIEW
// ==========================================
@Composable
fun Slide4AutomationAndReview(
    name: String,
    accountLabel: String,
    accountType: AccountType,
    currency: String,
    startingBalance: String,
    creditLimit: String,
    availableCredit: String,
    provider: String,
    logoUrl: String?,
    selectedColorHex: String,
    cardNumbers: String,
    onCardNumbersChange: (String) -> Unit,
    bankAccountNo: String,
    onBankAccountNoChange: (String) -> Unit,
    instaPayFee: Boolean,
    onInstaPayFeeChange: (Boolean) -> Unit,
    excludeFromAll: Boolean,
    onExcludeFromAllChange: (Boolean) -> Unit,
    linkedNotificationPackage: String?,
    linkedNotificationAppLabel: String?,
    isAutoSuggestedApp: Boolean,
    customKeywordsInput: String,
    onCustomKeywordsChange: (String) -> Unit,
    onOpenAppPicker: () -> Unit,
    onClearLinkedApp: () -> Unit,
    trackingChannel: AccountTrackingChannel = AccountTrackingChannel.SMS,
    isSubmitting: Boolean = false,
    onCreateAccount: () -> Unit
) {
    val currencySym = getCurrencySymbol(currency)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "AUTOMATION & REVIEW",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF94A3B8),
            letterSpacing = 1.2.sp
        )
        Text(
            text = stringResource(R.string.automation_review_subtitle),
            fontSize = 13.sp,
            color = TextLight,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            textAlign = TextAlign.Center
        )

        // FINAL CARD PREVIEW (Credit Card / Bank Card Aesthetic)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp)),
            color = try { Color(android.graphics.Color.parseColor(selectedColorHex)) } catch (e: Exception) { NavyDark },
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandLogo(
                        provider = provider.ifBlank { name },
                        accountType = accountType,
                        iconColorHex = selectedColorHex,
                        logoUrl = logoUrl,
                        modifier = Modifier.size(46.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = accountType.name,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                val displayBalance = if (accountType == AccountType.CARD) {
                    val limit = parseAccountDecimalInput(creditLimit) ?: 0.0
                    val avail = parseAccountDecimalInput(availableCredit) ?: limit
                    avail - limit
                } else {
                    parseAccountDecimalInput(startingBalance) ?: 0.0
                }

                Text(
                    text = "BALANCE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.7f),
                    letterSpacing = 1.sp
                )
                Text(
                    text = "$currencySym ${String.format(Locale.getDefault(), "%,.2f", displayBalance)}",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    modifier = Modifier.piggyReplayMask()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.piggyReplayMask()
                        )
                        if (accountLabel.isNotBlank()) {
                            Text(
                                text = accountLabel,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.piggyReplayMask()
                            )
                        }
                    }

                    if (cardNumbers.isNotBlank()) {
                        Text(
                            text = "•••• ${cardNumbers.takeLast(4)}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.piggyReplayMask()
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // SMS & App Notification Automation Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.sms_and_notification_automation_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = NavyDark
                )

                if (accountType == AccountType.CARD) {
                    OutlinedTextField(
                        value = cardNumbers,
                        onValueChange = onCardNumbersChange,
                        placeholder = { Text(stringResource(R.string.card_digits_hint)) },
                        leadingIcon = { Icon(Icons.Default.CreditCard, contentDescription = null, tint = TextLight) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore()
                            .testTag("card_digits_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                if (accountType == AccountType.BANK) {
                    OutlinedTextField(
                        value = bankAccountNo,
                        onValueChange = onBankAccountNoChange,
                        placeholder = { Text(stringResource(R.string.account_number_hint)) },
                        leadingIcon = { Icon(Icons.Default.AccountBalance, contentDescription = null, tint = TextLight) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore()
                            .testTag("bank_account_no_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                if (accountType != AccountType.CASH) {
                    if (trackingChannel == AccountTrackingChannel.SMS) {
                        // Custom SMS Sender Alert Keywords
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.custom_alert_keywords_label),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyDark
                            )
                            OutlinedTextField(
                                value = customKeywordsInput,
                                onValueChange = onCustomKeywordsChange,
                                placeholder = {
                                    val hintExample = provider.takeIf { it.isNotBlank() } ?: name.takeIf { it.isNotBlank() } ?: "CIB"
                                    Text(stringResource(R.string.custom_alert_keywords_hint, hintExample))
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Tag,
                                        contentDescription = null,
                                        tint = TextLight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .piggyReplayMask()
                                    .piggyAutocaptureIgnore()
                                    .testTag("custom_keywords_input"),
                                shape = RoundedCornerShape(12.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp)
                            )
                            Text(
                                text = stringResource(R.string.custom_alert_keywords_desc),
                                fontSize = 11.sp,
                                color = TextLight
                            )
                        }
                    } else {
                        // Push Notifications: Linked app indicator & permission/keywords section
                        if (!linkedNotificationPackage.isNullOrBlank()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenAppPicker() }
                                    .testTag("review_linked_app_card"),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppPackageIcon(
                                        packageName = linkedNotificationPackage,
                                        contentDescription = linkedNotificationAppLabel,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isAutoSuggestedApp) {
                                                "${stringResource(R.string.channel_notification_linked_app)} • ${stringResource(R.string.auto_suggested_label)}"
                                            } else {
                                                stringResource(R.string.channel_notification_linked_app)
                                            },
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextLight
                                        )
                                        Text(
                                            text = linkedNotificationAppLabel ?: linkedNotificationPackage,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NavyDark
                                        )
                                    }
                                    TextButton(
                                        onClick = onOpenAppPicker,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        colors = ButtonDefaults.textButtonColors(contentColor = PinkPrimary)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.channel_notification_change_app),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    IconButton(
                                        onClick = onClearLinkedApp,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("review_clear_linked_app_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = stringResource(R.string.remove_linked_app),
                                            tint = TextLight,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        NotificationAutomationSection(
                            providerOrName = provider.ifBlank { name },
                            customKeywords = customKeywordsInput,
                            onCustomKeywordsChange = onCustomKeywordsChange
                        )
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))
                }

                if (accountType != AccountType.CASH && currency.equals("EGP", ignoreCase = true)) {
                    // InstaPay Fee Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.add_instapay_fee_label), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NavyDark)
                            Text(stringResource(R.string.instapay_fee_desc_detail), fontSize = 11.sp, color = TextLight)
                        }
                        Switch(
                            checked = instaPayFee,
                            onCheckedChange = onInstaPayFeeChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PinkPrimary
                            )
                        )
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))
                }

                // Exclude from Total Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.exclude_from_total_balance), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NavyDark)
                        Text(stringResource(R.string.exclude_from_total_desc), fontSize = 11.sp, color = TextLight)
                    }
                    Switch(
                        checked = excludeFromAll,
                        onCheckedChange = onExcludeFromAllChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PinkPrimary
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Save Button
        Button(
            onClick = onCreateAccount,
            enabled = name.isNotBlank() && !isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("create_account_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
        ) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.create_account_btn), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}
