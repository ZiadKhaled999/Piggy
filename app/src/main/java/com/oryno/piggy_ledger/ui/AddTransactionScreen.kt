package com.oryno.piggy_ledger.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor

data class TransactionCategory(
    val key: String,
    val nameRes: Int? = null,
    val customName: String? = null,
    val icon: ImageVector,
    val descRes: Int? = null
)

val categoriesList = listOf(
    TransactionCategory("atm_withdrawal", R.string.cat_atm_withdrawal, null, Icons.Default.LocalAtm),
    TransactionCategory("bonus", R.string.cat_bonus, null, Icons.Default.CardMembership),
    TransactionCategory("cashback", R.string.cat_cashback, null, Icons.Default.LocalOffer),
    TransactionCategory("credit_card_settlement", R.string.cat_credit_card_settlement, null, Icons.Default.CreditCard, R.string.cat_credit_card_settlement_desc),
    TransactionCategory("education", R.string.cat_education, null, Icons.Default.School),
    TransactionCategory("entertainment", R.string.cat_entertainment, null, Icons.Default.Movie),
    TransactionCategory("food", R.string.cat_food, null, Icons.Default.Restaurant),
    TransactionCategory("freelance", R.string.cat_freelance, null, Icons.Default.Computer),
    TransactionCategory("fuel", R.string.cat_fuel, null, Icons.Default.LocalGasStation),
    TransactionCategory("health", R.string.cat_health, null, Icons.Default.Favorite),
    TransactionCategory("home", R.string.cat_home, null, Icons.Default.Home),
    TransactionCategory("investment", R.string.cat_investment, null, Icons.Default.TrendingUp),
    TransactionCategory("other", R.string.cat_other, null, Icons.Default.Payments),
    TransactionCategory("personal_care", R.string.cat_personal_care, null, Icons.Default.Spa),
    TransactionCategory("refund", R.string.cat_refund, null, Icons.Default.Undo),
    TransactionCategory("salary", R.string.cat_salary, null, Icons.Default.AccountBalanceWallet),
    TransactionCategory("shopping", R.string.cat_shopping, null, Icons.Default.ShoppingCart),
    TransactionCategory("subscriptions", R.string.cat_subscriptions, null, Icons.Default.Subscriptions),
    TransactionCategory("transfer", R.string.cat_transfer, null, Icons.Default.SwapHoriz),
    TransactionCategory("transportation", R.string.cat_transportation, null, Icons.Default.DirectionsCar),
    TransactionCategory("travel", R.string.cat_travel, null, Icons.Default.Flight),
    TransactionCategory("utilities", R.string.cat_utilities, null, Icons.Default.Lightbulb),
    TransactionCategory("work", R.string.cat_work, null, Icons.Default.Business)
)

fun cleanCategoryKey(rawKey: String): String {
    var cleaned = rawKey.trim()
    while (cleaned.startsWith("cat_", ignoreCase = true) ||
           cleaned.startsWith("cat ", ignoreCase = true) ||
           cleaned.startsWith("cat-", ignoreCase = true) ||
           cleaned.startsWith("custom_", ignoreCase = true) ||
           cleaned.startsWith("custom ", ignoreCase = true)) {
        cleaned = when {
            cleaned.startsWith("cat_", ignoreCase = true) -> cleaned.substring(4)
            cleaned.startsWith("cat ", ignoreCase = true) -> cleaned.substring(4)
            cleaned.startsWith("cat-", ignoreCase = true) -> cleaned.substring(4)
            cleaned.startsWith("custom_", ignoreCase = true) -> cleaned.substring(7)
            cleaned.startsWith("custom ", ignoreCase = true) -> cleaned.substring(7)
            else -> cleaned
        }.trim()
    }
    return cleaned
}

@Composable
fun resolveCategoryDisplayName(rawKey: String): String {
    if (rawKey == "Other" || rawKey == "category_other_marker" || rawKey.equals("cat_other", ignoreCase = true)) {
        return stringResource(R.string.category_other)
    }
    val cleaned = cleanCategoryKey(rawKey)
    if (cleaned.equals("loans", ignoreCase = true)) {
        return stringResource(R.string.nav_loans)
    }
    val catItem = categoriesList.find { 
        it.key.equals(rawKey, ignoreCase = true) || 
        it.key.equals("cat_$cleaned", ignoreCase = true) ||
        cleanCategoryKey(it.key).equals(cleaned, ignoreCase = true)
    }
    return if (catItem != null && catItem.nameRes != null) {
        stringResource(catItem.nameRes)
    } else {
        cleaned.replace("_", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            }
    }
}

fun showNativeDatePicker(context: Context, initialTimestamp: Long, onDateSelected: (Long) -> Unit) {
    try {
        val cal = Calendar.getInstance().apply { timeInMillis = initialTimestamp }
        android.app.DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val newCal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                }
                onDateSelected(newCal.timeInMillis)
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    } catch (e: Exception) {
        android.util.Log.e("DatePicker", "Error showing date picker", e)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionScreen(
    viewModel: PiggyLedgerViewModel,
    selectedAccountId: String?,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onNavigateToAddAccount: () -> Unit = {},
    onNavigateToSettingsPro: () -> Unit = {},
    onNavigateToTransfer: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isPremium by viewModel.isPremium.collectAsState()

    // 0: Amount & Type (Poster), 1: Category (Arc Wheel), 2: Account, 3: Description, 4: Date & Fee
    var currentStep by remember { mutableIntStateOf(0) }

    // Core Data
    var isExpense by remember { mutableStateOf(true) }
    var txAmountStr by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<TransactionCategory?>(categoriesList.find { it.key == "food" } ?: categoriesList.first()) }
    var sourceAccountId by remember { mutableStateOf(selectedAccountId ?: accounts.firstOrNull()?.id ?: "") }
    var txDescription by remember { mutableStateOf("") }
    var txHint by remember { mutableStateOf("") }
    var selectedTimestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var applyInstaPayFee by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }

    val allCategories = remember { mutableStateListOf<TransactionCategory>().apply { addAll(categoriesList.filter { it.key != "cat_transfer" && it.key != "transfer" }) } }
    var showCreateCategorySheet by remember { mutableStateOf(false) }
    var showCategoryPaywallSheet by remember { mutableStateOf(false) }

    val appCurrency by viewModel.appCurrency.collectAsState()
    val activeSourceAccount = accounts.find { it.id == sourceAccountId }
    val currencySymbol = activeSourceAccount?.currency?.let { getCurrencySymbol(it) } ?: "EGP"
    val currencyCode = (activeSourceAccount?.currency ?: appCurrency).ifBlank { "EGP" }.uppercase(Locale.US)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = if (currentStep == 0) Color.White else Color(0xFFF8FAFC)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // TOP BAR: Back Action + Centered 5 Pagination Dots + Empty Spacer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = if (currentStep == 0) 10.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = {
                                    if (currentStep > 0) {
                                        currentStep--
                                    } else {
                                        onDismiss()
                                    }
                                })
                                .testTag("add_tx_back_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back_icon),
                                tint = if (currentStep == 0) Color(0xFF0A0B0D) else NavyDark,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    // 5 Pagination Dots (Pink active dot matching reference HTML)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (i in 0..4) {
                            val isActive = i == currentStep
                            val isPassed = i < currentStep
                            val dotSize by animateDpAsState(
                                targetValue = if (isActive) 10.dp else 8.dp,
                                animationSpec = tween(220),
                                label = "TxStepDotSize"
                            )
                            Box(
                                modifier = Modifier
                                    .size(dotSize)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isActive -> Color(0xFFE11D48)
                                            isPassed -> Color(0xFFE11D48).copy(alpha = 0.35f)
                                            else -> Color(0xFFE5E7EB)
                                        }
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.size(48.dp))
                }

                // SCREEN SLIDE CONTENT WITH ANIMATED CONTENT TRANSITION
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = {
                            if (targetState > initialState) {
                                slideInHorizontally(animationSpec = tween(300)) { width -> width } + fadeIn() togetherWith
                                        slideOutHorizontally(animationSpec = tween(300)) { width -> -width } + fadeOut()
                            } else {
                                slideInHorizontally(animationSpec = tween(300)) { width -> -width } + fadeIn() togetherWith
                                        slideOutHorizontally(animationSpec = tween(300)) { width -> width } + fadeOut()
                            }
                        },
                        label = "SlideTransition"
                    ) { step ->
                        when (step) {
                            0 -> Step0AmountScreen(
                                isExpense = isExpense,
                                onTypeChanged = { isExpense = it },
                                amountStr = txAmountStr,
                                onAmountChanged = { txAmountStr = it },
                                currencyCode = currencyCode,
                                onNext = { if (txAmountStr.toDoubleOrNull()?.isValidAmount() == true) currentStep = 1 }
                            )
                            1 -> Step1CategoryArcWheelScreen(
                                isExpense = isExpense,
                                categories = allCategories,
                                selectedCategory = selectedCategory,
                                onCategorySelected = { selectedCategory = it },
                                onCreateCategoryClicked = {
                                    if (viewModel.canUseCustomCategories()) {
                                        showCreateCategorySheet = true
                                    } else {
                                        showCategoryPaywallSheet = true
                                    }
                                },
                                onNext = { if (selectedCategory != null) currentStep = 2 }
                            )
                            2 -> Step2AccountSelectionScreen(
                                accounts = accounts,
                                selectedAccountId = sourceAccountId,
                                onAccountSelected = { sourceAccountId = it },
                                onNavigateToAddAccount = onNavigateToAddAccount,
                                onNext = { if (sourceAccountId.isNotEmpty()) currentStep = 3 }
                            )
                            3 -> Step3DescriptionHintScreen(
                                description = txDescription,
                                onDescriptionChanged = { txDescription = it },
                                hint = txHint,
                                onHintChanged = { txHint = it },
                                isExpense = isExpense,
                                onNext = { currentStep = 4 }
                            )
                            4 -> Step4ConfirmationScreen(
                                isExpense = isExpense,
                                amountStr = txAmountStr,
                                currencySymbol = currencySymbol,
                                selectedCategory = selectedCategory,
                                selectedAccount = activeSourceAccount,
                                description = txDescription,
                                hint = txHint,
                                timestamp = selectedTimestamp,
                                onPickDateClicked = {
                                    showNativeDatePicker(context, selectedTimestamp) { newTs ->
                                        selectedTimestamp = newTs
                                    }
                                },
                                applyInstaPayFee = applyInstaPayFee,
                                onInstaPayFeeToggled = { applyInstaPayFee = it },
                                isSubmitting = isSubmitting,
                                onConfirm = {
                                    if (isSubmitting) return@Step4ConfirmationScreen
                                    val amt = txAmountStr.toDoubleOrNull()
                                    if (amt != null && amt.isValidAmount() && sourceAccountId.isNotEmpty()) {
                                        isSubmitting = true
                                        var finalAmt = if (isExpense) -amt else amt
                                        if (
                                            isExpense &&
                                            applyInstaPayFee &&
                                            activeSourceAccount?.insta_pay_fee == true &&
                                            activeSourceAccount.currency.equals("EGP", ignoreCase = true)
                                        ) {
                                            val feeAmt = minOf(amt * 0.001, 20.0)
                                            finalAmt -= feeAmt
                                        }
                                        val categoryKey = selectedCategory?.key ?: "cat_other"
                                        val combinedNote = listOf(txDescription.trim(), txHint.trim())
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • ")
                                        val finalMerchant = "$categoryKey|$combinedNote"

                                        viewModel.addAccountTransaction(
                                            sourceAccountId,
                                            finalAmt,
                                            finalMerchant,
                                            "MANUAL",
                                            selectedTimestamp
                                        )
                                        com.oryno.piggy_ledger.ui.ToastUtil.show(
                                            context,
                                            context.getString(R.string.toast_transaction_added),
                                            Toast.LENGTH_SHORT
                                        )
                                        onDismiss()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // CREATE CUSTOM CATEGORY 2-SLIDE BOTTOM SHEET
    if (showCreateCategorySheet) {
        CreateCustomCategoryBottomSheet(
            onDismiss = { showCreateCategorySheet = false },
            onCategoryCreated = { newCat ->
                allCategories.add(0, newCat)
                selectedCategory = newCat
                showCreateCategorySheet = false
            }
        )
    }

    if (showCategoryPaywallSheet) {
        com.oryno.piggy_ledger.ui.paywall.StatefulPiggyPaywallSheet(
            trigger = com.oryno.piggy_ledger.ui.paywall.PaywallTrigger(
                startFeatureId = com.oryno.piggy_ledger.ui.paywall.PaywallFeatureIds.CUSTOM_CATEGORIES,
                reason = com.oryno.piggy_ledger.ui.paywall.PaywallReason.GATED_TAP
            ),
            viewModel = viewModel,
            onDismiss = { showCategoryPaywallSheet = false },
            onProUnlocked = {
                showCategoryPaywallSheet = false
                showCreateCategorySheet = true
            }
        )
    }
}

// Reference design palette for Step 1 (100% clone of Transaction_Entry_UI_cfe05362.html)
private val TxSurface = Color(0xFFFFFFFF)
private val TxSubtle = Color(0xFFF4F5F7)
private val TxInk = Color(0xFF0A0B0D)
private val TxMuted = Color(0xFF5B616E)
private val TxBorder = Color(0xFFE5E7EB)
private val TxCurrencyMuted = Color(0xFFD1D5DB)
private val TxExpense = Color(0xFFE11D48)
private val TxIncome = Color(0xFF059669)
private val TxDisabledText = Color(0xFF9CA3AF)

private enum class RoundingDirection { ASC, DESC }

private fun formatExactTxAmount(raw: String): String {
    val safeRaw = raw.ifEmpty { "0" }
    val parts = safeRaw.split(".")
    val intPart = parts[0].toLongOrNull() ?: 0L
    val intFormatted = NumberFormat.getNumberInstance(Locale.US).format(intPart)
    return if (parts.size > 1) "$intFormatted.${parts[1]}" else intFormatted
}

private fun formatCompactTxAmount(num: Double, direction: RoundingDirection, rawFallback: String): String {
    val tiers = listOf(
        1_000_000_000.0 to "B",
        1_000_000.0 to "M",
        1_000.0 to "K"
    )
    for ((threshold, suffix) in tiers) {
        if (num >= threshold) {
            val scaled = num / threshold
            val factor = 10.0
            val scaledTen = String.format(Locale.US, "%.6f", scaled * factor).toDouble()
            val roundedTen = if (direction == RoundingDirection.ASC) ceil(scaledTen) else floor(scaledTen)
            val finalVal = roundedTen / factor

            if (suffix == "K" && finalVal >= 1000.0) {
                val mVal = finalVal / 1000.0
                return if (mVal % 1.0 == 0.0) "${mVal.toLong()}M" else String.format(Locale.US, "%.1fM", mVal)
            }
            if (suffix == "M" && finalVal >= 1000.0) {
                val bVal = finalVal / 1000.0
                return if (bVal % 1.0 == 0.0) "${bVal.toLong()}B" else String.format(Locale.US, "%.1fB", bVal)
            }

            val displayNum = if (finalVal % 1.0 == 0.0) {
                finalVal.toLong().toString()
            } else {
                String.format(Locale.US, "%.1f", finalVal)
            }
            return "$displayNum$suffix"
        }
    }
    return formatExactTxAmount(rawFallback)
}

// SLIDE 0: 100% CLONE OF Transaction_Entry_UI_cfe05362.html (Responsive, Zero Toast Alerts)
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Step0AmountScreen(
    isExpense: Boolean,
    onTypeChanged: (Boolean) -> Unit,
    amountStr: String,
    onAmountChanged: (String) -> Unit,
    currencyCode: String,
    onNext: () -> Unit
) {
    val plusJakartaFamily = remember {
        FontFamily(Font(R.font.plus_jakarta_sans))
    }
    val rawAmount = amountStr.ifEmpty { "0" }
    val numericVal = rawAmount.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0

    var justUsedQuickAdd by remember { mutableStateOf(false) }
    var showExactDigits by remember { mutableStateOf(false) }
    var roundingDirection by remember { mutableStateOf(RoundingDirection.ASC) }
    var digitAnimTrigger by remember { mutableIntStateOf(0) }
    var isQuickAddAnim by remember { mutableStateOf(false) }
    var quickAddBump by remember { mutableStateOf(false) }

    LaunchedEffect(quickAddBump) {
        if (quickAddBump) {
            delay(135L)
            quickAddBump = false
        }
    }

    val bumpScale by animateFloatAsState(
        targetValue = if (quickAddBump) 1.04f else 1f,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "TxAmountBump"
    )

    val activeAccent by animateColorAsState(
        targetValue = if (isExpense) TxExpense else TxIncome,
        animationSpec = tween(220),
        label = "TxAccentColor"
    )

    // Blinking caret cursor (1.1s step cycle)
    var caretVisible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(550L)
            caretVisible = !caretVisible
        }
    }

    val isThousandsOrMore = numericVal >= 1000.0
    val exactFormatted = remember(rawAmount) { formatExactTxAmount(rawAmount) }
    val compactFormatted = remember(numericVal, roundingDirection, rawAmount) {
        formatCompactTxAmount(numericVal, roundingDirection, rawAmount)
    }
    val displayString = if (isThousandsOrMore && !showExactDigits) compactFormatted else exactFormatted

    val appendDigit: (String) -> Unit = { digit ->
        if (justUsedQuickAdd) {
            val next = numericVal + (digit.toIntOrNull() ?: 0)
            if (next <= 999_999_999.0) {
                val formatted = if (next % 1.0 == 0.0) {
                    next.toLong().toString()
                } else {
                    String.format(Locale.US, "%.2f", next)
                }
                onAmountChanged(formatted)
            }
            justUsedQuickAdd = false
            isQuickAddAnim = true
            quickAddBump = true
            digitAnimTrigger++
        } else {
            val next = when {
                rawAmount == "0" -> digit
                rawAmount.contains(".") -> {
                    val dec = rawAmount.substringAfter(".")
                    if (dec.length >= 2) rawAmount else rawAmount + digit
                }
                rawAmount.length >= 9 -> rawAmount
                else -> rawAmount + digit
            }
            if (next != rawAmount) {
                onAmountChanged(next)
                isQuickAddAnim = false
                digitAnimTrigger++
            }
        }
    }

    val appendDecimal: () -> Unit = {
        justUsedQuickAdd = false
        if (!rawAmount.contains(".")) {
            onAmountChanged("$rawAmount.")
            isQuickAddAnim = false
            digitAnimTrigger++
        }
    }

    val addQuickAmount: (Int) -> Unit = { value ->
        val next = numericVal + value
        if (next <= 999_999_999.0) {
            val formatted = if (next % 1.0 == 0.0) {
                next.toLong().toString()
            } else {
                String.format(Locale.US, "%.2f", next)
            }
            onAmountChanged(formatted)
            justUsedQuickAdd = true
            isQuickAddAnim = true
            quickAddBump = true
            digitAnimTrigger++
        }
    }

    val backspace: () -> Unit = {
        justUsedQuickAdd = false
        val next = if (rawAmount.length <= 1) "0" else rawAmount.dropLast(1)
        onAmountChanged(if (next == "0") "" else next)
    }

    val clearAmount: () -> Unit = {
        justUsedQuickAdd = false
        showExactDigits = false
        onAmountChanged("")
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(TxSurface)
    ) {
        val isCompactH = maxHeight < 620.dp
        val isTinyW = maxWidth < 340.dp
        val horizontalPad = if (isTinyW) 14.dp else 20.dp
        val keyHeight = when {
            maxHeight < 560.dp -> 48.dp
            maxHeight < 660.dp -> 52.dp
            else -> 58.dp
        }
        val toggleTabWidth = ((maxWidth - horizontalPad * 2 - 12.dp) / 2f).coerceIn(104.dp, 128.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 460.dp)
                .align(Alignment.Center)
                .padding(horizontal = horizontalPad),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. COMPACT SEGMENTED PILL TOGGLE (Expense / Income with sliding semantic pill)
            val pillOffsetFraction by animateFloatAsState(
                targetValue = if (isExpense) 0f else 1f,
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
                label = "TxToggleSlide"
            )
            val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

            Box(
                modifier = Modifier
                    .padding(top = if (isCompactH) 2.dp else 6.dp)
                    .clip(CircleShape)
                    .background(TxSubtle)
                    .border(BorderStroke(1.dp, TxBorder.copy(alpha = 0.7f)), CircleShape)
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier.width(toggleTabWidth * 2)
                ) {
                    // Sliding background pill
                    Box(
                        modifier = Modifier
                            .offset {
                                val slidePx = toggleTabWidth.toPx() * pillOffsetFraction
                                val xPx = if (isRtl) -slidePx else slidePx
                                androidx.compose.ui.unit.IntOffset(xPx.toInt(), 0)
                            }
                            .width(toggleTabWidth)
                            .height(38.dp)
                            .shadow(elevation = 2.dp, shape = CircleShape, spotColor = activeAccent.copy(alpha = 0.25f))
                            .clip(CircleShape)
                            .background(activeAccent)
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TxToggleTab(
                            label = stringResource(R.string.expense),
                            icon = Icons.Default.ArrowDownward,
                            selected = isExpense,
                            modifier = Modifier
                                .width(toggleTabWidth)
                                .height(38.dp)
                                .testTag("tx_type_expense"),
                            onClick = { onTypeChanged(true) }
                        )
                        TxToggleTab(
                            label = stringResource(R.string.income),
                            icon = Icons.Default.ArrowUpward,
                            selected = !isExpense,
                            modifier = Modifier
                                .width(toggleTabWidth)
                                .height(38.dp)
                                .testTag("tx_type_income"),
                            onClick = { onTypeChanged(false) }
                        )
                    }
                }
            }

            // 2. HERO AMOUNT DISPLAY (Animated digits, blinking caret, muted currency code, responsive fit)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = if (isCompactH) 6.dp else 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .scale(bumpScale),
                        contentAlignment = Alignment.Center
                    ) {
                        val density = LocalDensity.current
                        val textMeasurer = rememberTextMeasurer()
                        val availablePx = with(density) { (maxWidth - 12.dp).toPx() }.coerceAtLeast(1f)

                        // Fit font size dynamically from 64sp down to 24sp so digits + caret + code never overflow
                        val fittedSp = remember(displayString, currencyCode, availablePx, isCompactH) {
                            val maxSp = if (isCompactH) 52 else 64
                            val minSp = 24
                            var size = maxSp
                            while (size > minSp) {
                                val currSp = (size * 0.56f).coerceAtLeast(18f)
                                val amountW = textMeasurer.measure(
                                    text = displayString,
                                    style = TextStyle(
                                        fontFamily = plusJakartaFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = size.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                ).size.width
                                val currW = textMeasurer.measure(
                                    text = currencyCode,
                                    style = TextStyle(
                                        fontFamily = plusJakartaFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = currSp.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                ).size.width
                                val extraPx = with(density) { 18.dp.toPx() }
                                if (amountW + currW + extraPx <= availablePx) break
                                size -= 2
                            }
                            size
                        }

                        val currencySp = (fittedSp * 0.56f).coerceAtLeast(18f)
                        val caretHeightDp = (fittedSp * 0.74f).coerceAtLeast(20f).dp

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.piggyReplayMask()
                        ) {
                            // Animated per-character digits
                            Row(verticalAlignment = Alignment.Bottom) {
                                displayString.forEachIndexed { idx, ch ->
                                    val shouldAnimate = digitAnimTrigger > 0 &&
                                        (isQuickAddAnim || idx == displayString.lastIndex)
                                    AnimatedDigitChar(
                                        char = ch,
                                        triggerKey = if (shouldAnimate) digitAnimTrigger else 0,
                                        delayMillis = if (isQuickAddAnim) idx * 18 else 0,
                                        fontFamily = plusJakartaFamily,
                                        fontSizeSp = fittedSp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            // Blinking caret cursor
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .height(caretHeightDp)
                                    .alpha(if (caretVisible) 1f else 0f)
                                    .clip(CircleShape)
                                    .background(activeAccent)
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            // Large muted currency code
                            Text(
                                text = currencyCode,
                                fontFamily = plusJakartaFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = currencySp.sp,
                                color = TxCurrencyMuted,
                                maxLines = 1,
                                softWrap = false,
                                letterSpacing = (-0.5).sp
                            )
                        }
                    }
                }

                // Compact / Exact toggle + Asc / Desc rounding controls (when >= 1,000, zero alerts)
                if (isThousandsOrMore) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val previewText = if (showExactDigits) {
                            "$compactFormatted $currencyCode"
                        } else {
                            "$exactFormatted $currencyCode"
                        }
                        val badgeText = stringResource(
                            if (showExactDigits) R.string.tx_compact_badge else R.string.tx_exact_badge
                        )

                        Surface(
                            onClick = { showExactDigits = !showExactDigits },
                            shape = CircleShape,
                            color = TxSubtle,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tx_exact_compact_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = previewText,
                                    color = TxInk,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(TxSurface)
                                        .border(0.75.dp, TxBorder, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                ) {
                                    Text(
                                        text = badgeText.uppercase(Locale.getDefault()),
                                        color = TxMuted,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = 0.4.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (!showExactDigits) {
                            Surface(
                                onClick = {
                                    roundingDirection = if (roundingDirection == RoundingDirection.ASC) {
                                        RoundingDirection.DESC
                                    } else {
                                        RoundingDirection.ASC
                                    }
                                },
                                shape = CircleShape,
                                color = TxSubtle,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("tx_rounding_mode_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = if (roundingDirection == RoundingDirection.ASC) "↑" else "↓",
                                        color = TxMuted,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(
                                            if (roundingDirection == RoundingDirection.ASC) R.string.tx_rounding_asc
                                            else R.string.tx_rounding_desc
                                        ),
                                        color = TxMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. QUICK AMOUNT CHIPS (+50, +100, +200, +500)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isCompactH) 8.dp else 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(50, 100, 200, 500).forEach { chipValue ->
                    TxQuickChip(
                        label = "+$chipValue",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_quick_chip_$chipValue"),
                        onClick = { addQuickAmount(chipValue) }
                    )
                }
            }

            // 4. BORDERLESS CLEAN NUMPAD
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isCompactH) 6.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val keyRows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf(".", "0", "⌫")
                )
                keyRows.forEach { rowKeys ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowKeys.forEach { key ->
                            TxNumpadKey(
                                key = key,
                                fontFamily = plusJakartaFamily,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(keyHeight)
                                    .testTag(if (key == "⌫") "tx_key_backspace" else "tx_key_$key"),
                                onClick = {
                                    when (key) {
                                        "⌫" -> backspace()
                                        "." -> appendDecimal()
                                        else -> appendDigit(key)
                                    }
                                },
                                onLongClick = if (key == "⌫") clearAmount else null
                            )
                        }
                    }
                }
            }

            // 5. PRIMARY PILL CTA FOOTER (High-contrast ink pill when enabled)
            val isAmountValid = numericVal > 0.0 && numericVal.isValidAmount()
            val ctaBg by animateColorAsState(
                targetValue = if (isAmountValid) TxInk else TxSubtle,
                animationSpec = tween(200),
                label = "TxCtaBg"
            )
            val ctaContent by animateColorAsState(
                targetValue = if (isAmountValid) Color.White else TxDisabledText,
                animationSpec = tween(200),
                label = "TxCtaContent"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = if (isCompactH) 14.dp else 22.dp)
            ) {
                Surface(
                    onClick = onNext,
                    enabled = isAmountValid,
                    shape = CircleShape,
                    color = ctaBg,
                    contentColor = ctaContent,
                    shadowElevation = if (isAmountValid) 6.dp else 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("tx_next_step_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = stringResource(R.string.next_select_category),
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TxToggleTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) Color.White else TxMuted,
        animationSpec = tween(200),
        label = "TxToggleTabText"
    )
    Row(
        modifier = modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AnimatedDigitChar(
    char: Char,
    triggerKey: Int,
    delayMillis: Int,
    fontFamily: FontFamily,
    fontSizeSp: Int
) {
    val progress = remember { Animatable(1f) }
    LaunchedEffect(triggerKey) {
        if (triggerKey > 0) {
            progress.snapTo(0f)
            if (delayMillis > 0) delay(delayMillis.toLong())
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 180, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
            )
        }
    }
    val p = progress.value
    Text(
        text = char.toString(),
        fontFamily = fontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = fontSizeSp.sp,
        color = TxInk,
        lineHeight = fontSizeSp.sp,
        letterSpacing = (-1.5).sp,
        modifier = Modifier.graphicsLayer {
            alpha = p
            translationY = (1f - p) * 20f
            val s = 0.85f + (0.15f * p)
            scaleX = s
            scaleY = s
        }
    )
}

@Composable
private fun TxQuickChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(90),
        label = "TxChipScale"
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .scale(scale)
            .defaultMinSize(minHeight = 40.dp)
            .clip(CircleShape)
            .background(if (pressed) Color(0xFFE5E7EB) else TxSubtle)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = TxInk,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TxNumpadKey(
    key: String,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing),
        label = "TxKeyScale"
    )
    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(16.dp))
            .background(if (pressed) TxSubtle else Color.Transparent)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (key == "⌫") {
            Icon(
                imageVector = Icons.Outlined.Backspace,
                contentDescription = stringResource(R.string.clear_all),
                tint = TxInk,
                modifier = Modifier.size(23.dp)
            )
        } else {
            Text(
                text = key,
                fontFamily = fontFamily,
                fontSize = 25.sp,
                fontWeight = FontWeight.SemiBold,
                color = TxInk
            )
        }
    }
}

// SLIDE 1: CATEGORY SELECTION (simple vertical scrollable list, tap to choose)
@Composable
fun Step1CategoryArcWheelScreen(
    isExpense: Boolean,
    categories: List<TransactionCategory>,
    selectedCategory: TransactionCategory?,
    onCategorySelected: (TransactionCategory) -> Unit,
    onCreateCategoryClicked: () -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.select_category_caps),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF94A3B8),
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(categories) { cat ->
                val isSelected = selectedCategory?.key == cat.key
                val catDisplayName = if (cat.customName != null) {
                    cat.customName
                } else if (cat.nameRes != null) {
                    stringResource(cat.nameRes)
                } else {
                    resolveCategoryDisplayName(cat.key)
                }
                
                val highlightColor = if (isExpense) PinkPrimary else Color(0xFF10B981)
                val selectedBg = Color(0xFFE2E8F0)

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onCategorySelected(cat) },
                    color = if (isSelected) Color(0xFFE2E8F0) else Color.White,
                    shape = RoundedCornerShape(16.dp),
                    border = if (isSelected) BorderStroke(1.5.dp, highlightColor) else BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSelected) Color(0xFFE2E8F0) else Color.White)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) Color.Transparent else Color(0xFFF1F5F9)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = catDisplayName,
                                tint = if (isSelected) highlightColor else Color(0xFF94A3B8),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = catDisplayName,
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) NavyDark else Color(0xFF475569),
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = highlightColor, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onCreateCategoryClicked() },
                    color = PinkPrimary.copy(alpha = 0.06f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, PinkPrimary.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = PinkPrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.new_category_plus),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = PinkPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onNext,
            enabled = selectedCategory != null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
        ) {
            Text(stringResource(R.string.next_select_account), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}
// SLIDE 2: ACCOUNT SELECTION
@Composable
fun Step2AccountSelectionScreen(
    accounts: List<Account>,
    selectedAccountId: String,
    onAccountSelected: (String) -> Unit,
    onNavigateToAddAccount: () -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.target_account_caps),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF94A3B8),
            letterSpacing = 1.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(accounts) { acc ->
                val isSelected = selectedAccountId == acc.id
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onAccountSelected(acc.id) },
                    color = if (isSelected) Color(0xFFE2E8F0) else Color.White,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) PinkPrimary else Color(0xFFE2E8F0)),
                    shadowElevation = if (isSelected) 2.dp else 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSelected) Color(0xFFE2E8F0) else Color.White)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrandLogo(
                            provider = acc.provider ?: acc.name,
                            accountType = acc.type,
                            iconColorHex = acc.icon_color,
                            logoUrl = acc.logo_url,
                            modifier = Modifier.size(44.dp)
                        )

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            val nameWithLabel = if (!acc.label.isNullOrBlank()) "${acc.name} (${acc.label})" else acc.name
                            Text(
                                text = nameWithLabel,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = NavyDark,
                                modifier = Modifier.piggyReplayMask()
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${getCurrencySymbol(acc.currency)} ${String.format(Locale.getDefault(), "%,.2f", acc.current_balance)}",
                                fontSize = 13.sp,
                                color = Color(0xFF64748B),
                                modifier = Modifier.piggyReplayMask()
                            )
                        }

                        RadioButton(
                            selected = isSelected,
                            onClick = { onAccountSelected(acc.id) },
                            colors = RadioButtonDefaults.colors(selectedColor = PinkPrimary)
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onNavigateToAddAccount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, PinkPrimary)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = PinkPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.add_new_account_btn), color = PinkPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onNext,
            enabled = selectedAccountId.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
        ) {
            Text(stringResource(R.string.next_add_description), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

// SLIDE 3: DESCRIPTION & HINT
@Composable
fun Step3DescriptionHintScreen(
    description: String,
    onDescriptionChanged: (String) -> Unit,
    hint: String,
    onHintChanged: (String) -> Unit,
    isExpense: Boolean,
    onNext: () -> Unit
) {
    val quickSuggestions = if (isExpense) listOf("Coffee ☕", "Groceries 🛒", "Uber 🚗", "Dinner 🍽️", "Rent 🏠", "Shopping 🛍️")
    else listOf("Salary 💰", "Freelance 💻", "Transfer 🔄", "Refund ↩️", "Bonus 🎁")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.description_merchant).uppercase(),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF94A3B8),
                letterSpacing = 1.2.sp
            )
            Text(
                text = stringResource(R.string.review_details_before_logging),
                fontSize = 14.sp,
                color = TextLight,
                modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
            )

            // Description Input
            Text(stringResource(R.string.description_merchant), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyDark)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = description,
                onValueChange = onDescriptionChanged,
                placeholder = { Text(if (isExpense) stringResource(R.string.where_did_you_spend_placeholder) else stringResource(R.string.source_of_income_placeholder)) },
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
                ),
                singleLine = true
            )

            // Quick Suggestion Chips (scrollable so all options remain accessible)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickSuggestions.forEach { sug ->
                    SuggestionChip(
                        onClick = { onDescriptionChanged(sug) },
                        label = { Text(sug, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                        colors = SuggestionChipDefaults.suggestionChipColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Hint/Note Input
            Text(stringResource(R.string.notes_extra_hint_optional), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NavyDark)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = hint,
                onValueChange = onHintChanged,
                placeholder = { Text(stringResource(R.string.add_extra_note_memo)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .piggyReplayMask()
                    .piggyAutocaptureIgnore(),
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = PinkPrimary,
                    unfocusedBorderColor = Color(0xFFE2E8F0)
                )
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onNext,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
        ) {
            Text(stringResource(R.string.next_date_fees), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

// SLIDE 4: DATE, INSTAPAY FEE & CONFIRMATION
@Composable
fun Step4ConfirmationScreen(
    isExpense: Boolean,
    amountStr: String,
    currencySymbol: String,
    selectedCategory: TransactionCategory?,
    selectedAccount: Account?,
    description: String,
    hint: String,
    timestamp: Long,
    onPickDateClicked: () -> Unit,
    applyInstaPayFee: Boolean,
    onInstaPayFeeToggled: (Boolean) -> Unit,
    isSubmitting: Boolean = false,
    onConfirm: () -> Unit
) {
    val formattedDate = remember(timestamp) {
        SimpleDateFormat("EEE, MMM dd, yyyy", Locale.getDefault()).format(Date(timestamp))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.confirm_and_save_caps),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF94A3B8),
                letterSpacing = 1.2.sp
            )
            Text(
                text = stringResource(R.string.review_details_before_logging),
                fontSize = 14.sp,
                color = TextLight,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
            )

            // DATE PICKER ROW
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onPickDateClicked() },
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, tint = PinkPrimary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(R.string.date_label_caps), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NavyDark)
                    }

                    Text(formattedDate, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = PinkPrimary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // INSTAPAY FEE OPTION (IF APPLICABLE - EGP ONLY)
            if (isExpense && selectedAccount?.insta_pay_fee == true && selectedAccount.currency.equals("EGP", ignoreCase = true)) {
                val rawAmt = amountStr.toDoubleOrNull()?.takeIf { it.isValidAmount() } ?: 0.0
                val feeAmt = minOf(rawAmt * 0.001, 20.0)

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onInstaPayFeeToggled(!applyInstaPayFee) },
                    color = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = applyInstaPayFee,
                            onCheckedChange = onInstaPayFeeToggled,
                            colors = CheckboxDefaults.colors(checkedColor = PinkPrimary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.add_instapay_fee), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = NavyDark)
                            if (applyInstaPayFee && feeAmt > 0) {
                                Text(
                                    text = stringResource(R.string.fee_format, currencySymbol, String.format(Locale.getDefault(), "%,.2f", feeAmt)),
                                    fontSize = 12.sp,
                                    color = PinkPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.piggyReplayMask()
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // TRANSACTION SUMMARY CARD
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header Amount
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.total_amount), fontSize = 13.sp, color = TextLight, fontWeight = FontWeight.Medium)
                        Text(
                            text = "${if (isExpense) "-" else "+"}$currencySymbol $amountStr",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isExpense) PinkPrimary else Color(0xFF10B981),
                            modifier = Modifier.piggyReplayMask()
                        )
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    // Summary Rows
                    SummaryDetailRow(label = stringResource(R.string.category_title), value = selectedCategory?.let { resolveCategoryDisplayName(it.key) } ?: stringResource(R.string.cat_other))
                    SummaryDetailRow(
                        label = stringResource(R.string.select_account),
                        value = selectedAccount?.name ?: stringResource(R.string.select_account),
                        maskValue = selectedAccount != null
                    )
                    if (description.isNotBlank()) {
                        SummaryDetailRow(
                            label = stringResource(R.string.merchant_description),
                            value = description,
                            maskValue = true
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))

        // CONFIRM BUTTON
        Button(
            onClick = onConfirm,
            enabled = !isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (isExpense) PinkPrimary else Color(0xFF10B981))
        ) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.confirm_and_add_transaction), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
fun SummaryDetailRow(label: String, value: String, maskValue: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 13.sp, color = TextLight)
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = NavyDark,
            modifier = Modifier.piggyReplayMask(maskValue)
        )
    }
}

// 2-SLIDE MODAL BOTTOM SHEET TO CREATE CUSTOM CATEGORY
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateCustomCategoryBottomSheet(
    onDismiss: () -> Unit,
    onCategoryCreated: (TransactionCategory) -> Unit
) {
    var sheetStep by remember { mutableIntStateOf(0) } // 0: Name, 1: Icons
    var categoryName by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf<ImageVector>(Icons.Default.Star) }

    val iconList = listOf(
        Icons.Default.ShoppingCart, Icons.Default.Store, Icons.Default.ShoppingBag, Icons.Default.LocalOffer,
        Icons.Default.Restaurant, Icons.Default.LocalCafe, Icons.Default.Fastfood, Icons.Default.Liquor, Icons.Default.BakeryDining,
        Icons.Default.DirectionsCar, Icons.Default.Flight, Icons.Default.DirectionsBus, Icons.Default.Train, Icons.Default.Commute,
        Icons.Default.Movie, Icons.Default.SportsEsports, Icons.Default.MusicNote, Icons.Default.Brush, Icons.Default.CameraAlt, Icons.Default.FitnessCenter,
        Icons.Default.Favorite, Icons.Default.Spa, Icons.Default.MedicalServices, Icons.Default.LocalPharmacy, Icons.Default.Pets,
        Icons.Default.Home, Icons.Default.Lightbulb, Icons.Default.Computer, Icons.Default.Smartphone, Icons.Default.Tv, Icons.Default.Wifi,
        Icons.Default.AccountBalance, Icons.Default.CreditCard, Icons.Default.Work, Icons.Default.School, Icons.Default.TrendingUp, Icons.Default.Payments
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFFCBD5E1)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 36.dp, top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Progress / Back
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (sheetStep == 1) {
                    IconButton(onClick = { sheetStep = 0 }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NavyDark)
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }

                Text(
                    text = if (sheetStep == 0) stringResource(R.string.step_format, 1, 2) + ": " + stringResource(R.string.new_category_name_title) else stringResource(R.string.step_format, 2, 2) + ": " + stringResource(R.string.next_choose_icon),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = PinkPrimary
                )

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF94A3B8))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(targetState = sheetStep, label = "SheetStepAnimation") { step ->
                if (step == 0) {
                    // SLIDE 1: CATEGORY NAME
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.new_category_name_title),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = NavyDark
                        )
                        Text(
                            text = stringResource(R.string.enter_title_custom_cat),
                            fontSize = 13.sp,
                            color = TextLight,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
                        )

                        OutlinedTextField(
                            value = categoryName,
                            onValueChange = { categoryName = it },
                            placeholder = { Text(stringResource(R.string.custom_cat_placeholder)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PinkPrimary,
                                unfocusedBorderColor = Color(0xFFCBD5E1),
                                cursorColor = PinkPrimary
                            )
                        )

                        Spacer(modifier = Modifier.height(28.dp))

                        Button(
                            onClick = { if (categoryName.isNotBlank()) sheetStep = 1 },
                            enabled = categoryName.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                        ) {
                            Text(stringResource(R.string.next_choose_icon), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                } else {
                    // SLIDE 2: RICH ICON SELECTOR
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.choose_icon_for_format, categoryName),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = NavyDark
                        )
                        Text(
                            text = stringResource(R.string.select_from_symbols_desc),
                            fontSize = 13.sp,
                            color = TextLight,
                            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                        )

                        // Rich Icon Grid
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(52.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        ) {
                            items(iconList) { ic ->
                                val isSelected = selectedIcon == ic
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) PinkPrimary else Color(0xFFF1F5F9))
                                        .border(
                                            width = if (isSelected) 2.dp else 0.dp,
                                            color = if (isSelected) PinkPrimary else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { selectedIcon = ic },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = ic,
                                        contentDescription = null,
                                        tint = if (isSelected) Color.White else NavyDark,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = {
                                val cleanKey = "custom_${categoryName.trim().lowercase().replace(" ", "_")}"
                                val newCat = TransactionCategory(
                                    key = cleanKey,
                                    customName = categoryName.trim(),
                                    icon = selectedIcon
                                )
                                onCategoryCreated(newCat)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.create_category), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }
}
