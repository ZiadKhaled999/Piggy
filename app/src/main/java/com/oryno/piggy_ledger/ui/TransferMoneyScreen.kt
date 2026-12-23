package com.oryno.piggy_ledger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.PiggyLedgerRepository
import com.oryno.piggy_ledger.ui.transfer.TransferReceipt
import com.oryno.piggy_ledger.ui.transfer.TransferViewModel
import com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider
import com.oryno.piggy_ledger.widget.HeatmapWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

// Design tokens matching the approved Transfer Screen UI design
private val TransferPageBg = Color(0xFFF9FAFB)
private val TransferSurfaceWhite = Color.White
private val TransferBorderSubtle = Color(0xFFE5E7EB).copy(alpha = 0.75f)
private val TransferDividerColor = Color(0xFFE5E7EB).copy(alpha = 0.85f)
private val TransferDividerSoft = Color(0xFFF3F4F6)
private val TransferTextPrimary = Color(0xFF111827)
private val TransferTextStrong = Color(0xFF1F2937)
private val TransferTextBody = Color(0xFF374151)
private val TransferTextIcon = Color(0xFF4B5563)
private val TransferTextMuted = Color(0xFF6B7280)
private val TransferTextHint = Color(0xFF9CA3AF)
private val TransferPlaceholder = Color(0xFFD1D5DB)
private val TransferPillBg = Color(0xFFF3F4F6)
private val TransferCloseCircleBg = Color(0xFFE5E7EB).copy(alpha = 0.72f)
private val TransferPinkAccent = Color(0xFFEC4899)
private val TransferPinkSoftBg = Color(0xFFFDF2F8)
private val TransferPinkSoftBorder = Color(0xFFFCE7F3)
private val TransferEmeraldBg = Color(0xFFECFDF5).copy(alpha = 0.88f)
private val TransferEmeraldText = Color(0xFF059669)
private val TransferRedBg = Color(0xFFFEF2F2)
private val TransferRedCardTint = Color(0xFFFEF2F2).copy(alpha = 0.35f)
private val TransferRedBorder = Color(0xFFFECACA)
private val TransferRedCardBorder = Color(0xFFFCA5A5)
private val TransferRedIcon = Color(0xFFEF4444)
private val TransferRedTitle = Color(0xFF7F1D1D)
private val TransferRedBody = Color(0xFFB91C1C)
private val TransferRedHint = Color(0xFFDC2626)

private val SwapOvershootEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
private val SwapGlideEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private fun formatTransferMoney(amount: Double): String =
    String.format(Locale.US, "%,.2f", amount)

private fun formatTransferReceiveAmount(amount: Double, sameCurrency: Boolean): String {
    return if (sameCurrency) {
        val raw = String.format(Locale.US, "%,.6f", amount)
        if (raw.contains('.')) raw.trimEnd('0').trimEnd('.') else raw
    } else {
        formatTransferMoney(amount)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferMoneyScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val dao = remember { PiggyLedgerDatabase.getInstance(context).piggyLedgerDao() }
    val repository = remember { PiggyLedgerRepository(dao, context) }

    val viewModel: TransferViewModel = viewModel(
        factory = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                return TransferViewModel(repository, dao) as T
            }
        }
    )

    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val amountFocusRequester = remember { FocusRequester() }

    var showFromAccountPicker by remember { mutableStateOf(false) }
    var showToAccountPicker by remember { mutableStateOf(false) }
    var showRateInfoSheet by remember { mutableStateOf(false) }
    var showAmountRequiredError by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }

    var swapRotationTarget by remember { mutableFloatStateOf(0f) }
    val swapRotation by animateFloatAsState(
        targetValue = swapRotationTarget,
        animationSpec = tween(durationMillis = 380, easing = SwapOvershootEasing),
        label = "swapIconRotation"
    )
    val sendCardOffsetY = remember { Animatable(0f) }
    val receiveCardOffsetY = remember { Animatable(0f) }
    val cardAlpha = remember { Animatable(1f) }
    var isSwapping by remember { mutableStateOf(false) }

    val fromAccount = uiState.accounts.find { it.id == uiState.fromAccountId }
    val toAccount = uiState.accounts.find { it.id == uiState.toAccountId }
    val hasEnoughAccounts = uiState.accounts.size >= 2
    val isCrossCurrency = fromAccount != null && toAccount != null &&
        !fromAccount.currency.equals(toAccount.currency, ignoreCase = true)

    val enteredAmount = uiState.amountText.toDoubleOrNull() ?: 0.0
    val parsedRateInput = uiState.customRateText.toDoubleOrNull()
    val isInvalidRate = isCrossCurrency && (
        parsedRateInput == null ||
            !parsedRateInput.isFinite() ||
            parsedRateInput <= 0.0 ||
            !uiState.activeExchangeRate.isFinite() ||
            uiState.activeExchangeRate <= 0.0
        )
    val isOverdraft = fromAccount != null &&
        fromAccount.type != AccountType.CARD &&
        fromAccount.type != AccountType.LIABILITY &&
        enteredAmount > fromAccount.current_balance

    val convertedAmount = remember(enteredAmount, isCrossCurrency, uiState.activeExchangeRate, isInvalidRate) {
        when {
            enteredAmount <= 0.0 -> 0.0
            !isCrossCurrency -> enteredAmount
            isInvalidRate -> 0.0
            else -> enteredAmount * uiState.activeExchangeRate
        }
    }

    val clearedToastLabel = stringResource(R.string.transfer_cleared_toast)
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2200L)
            toastMessage = null
        }
    }

    LaunchedEffect(uiState.amountText) {
        if ((uiState.amountText.toDoubleOrNull() ?: 0.0) > 0.0) {
            showAmountRequiredError = false
        }
    }

    LaunchedEffect(uiState.completedReceipt) {
        if (uiState.completedReceipt != null) {
            HeatmapWidgetProvider.triggerUpdate(context)
            FinancialRingsWidgetProvider.triggerUpdate(context)
        }
    }

    BackHandler {
        if (uiState.completedReceipt != null) {
            viewModel.resetAfterReceipt()
        } else {
            onBack()
        }
    }

    val errorState: Pair<String, String>? = when {
        uiState.errorMessage != null -> stringResource(R.string.transfer_screen_title) to uiState.errorMessage!!
        isInvalidRate -> stringResource(R.string.transfer_err_invalid_rate_title) to stringResource(R.string.transfer_err_invalid_rate_msg)
        isOverdraft && fromAccount != null -> {
            val availableStr = "${formatTransferMoney(fromAccount.current_balance)} ${fromAccount.currency}"
            val shortfallStr = "${formatTransferMoney(enteredAmount - fromAccount.current_balance)} ${fromAccount.currency}"
            stringResource(R.string.transfer_err_not_enough_title) to stringResource(
                R.string.transfer_err_not_enough_msg,
                availableStr,
                fromAccount.name,
                shortfallStr
            )
        }
        showAmountRequiredError -> stringResource(R.string.transfer_err_amount_required_title) to stringResource(R.string.transfer_err_amount_required_msg)
        !hasEnoughAccounts && uiState.accounts.isNotEmpty() -> stringResource(R.string.transfer_screen_title) to stringResource(R.string.transfer_need_two_accounts)
        else -> null
    }

    val shouldHideSubmitButton = isInvalidRate || isOverdraft

    Scaffold(
        containerColor = TransferPageBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TransferPageBg)
                .padding(padding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val receipt = uiState.completedReceipt
            if (receipt != null) {
                TransferReceiptView(
                    receipt = receipt,
                    onDone = onBack,
                    onLogAnother = { viewModel.resetAfterReceipt() },
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 480.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 480.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Scrollable Transfer Form Body
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp)
                            .padding(top = 18.dp, bottom = 20.dp)
                    ) {
                        // Top Header: Circular X on left, centered Transfer title
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .size(48.dp)
                                    .offset(x = (-6).dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (uiState.amountText.isNotEmpty()) {
                                            viewModel.clearAmount()
                                            showAmountRequiredError = false
                                            toastMessage = clearedToastLabel
                                        } else {
                                            onBack()
                                        }
                                    }
                                    .testTag("transfer_back_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(TransferCloseCircleBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.back_icon),
                                        tint = TransferTextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            val transferTitle = stringResource(R.string.transfer_screen_title)
                            Text(
                                text = transferTitle,
                                fontSize = responsiveTitleSize(17f, transferTitle, minSp = 15f, maxSp = 18f),
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.2).sp,
                                color = TransferTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // FROM Section
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp)
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.transfer_from_label).uppercase(Locale.getDefault()),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.8.sp,
                                    color = TransferTextHint
                                )
                                val fromBalText = if (fromAccount != null) {
                                    stringResource(
                                        R.string.transfer_bal_prefix,
                                        "${formatTransferMoney(fromAccount.current_balance)} ${fromAccount.currency}"
                                    )
                                } else {
                                    ""
                                }
                                Text(
                                    text = fromBalText,
                                    fontSize = 11.sp,
                                    fontWeight = if (isOverdraft) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isOverdraft) TransferRedHint else TransferTextHint,
                                    modifier = Modifier.piggyReplayMask(fromAccount != null)
                                )
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset { IntOffset(0, sendCardOffsetY.value.dp.roundToPx()) }
                                    .alpha(cardAlpha.value)
                                    .testTag("transfer_source_card"),
                                shape = RoundedCornerShape(24.dp),
                                color = if (isOverdraft) TransferRedCardTint else TransferSurfaceWhite,
                                border = BorderStroke(
                                    1.dp,
                                    if (isOverdraft) TransferRedCardBorder else TransferBorderSubtle
                                ),
                                shadowElevation = 0.5.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp)
                                ) {
                                    // Top Row: "Account" label + selector pill
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.transfer_account_word),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = TransferTextHint
                                        )

                                        AccountSelectorPill(
                                            account = fromAccount,
                                            placeholderText = stringResource(R.string.select_account),
                                            onClick = { showFromAccountPicker = true }
                                        )
                                    }

                                    // Full-Width Amount Input Row
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (uiState.amountText.isEmpty()) {
                                            Text(
                                                text = "0",
                                                fontSize = 34.sp,
                                                fontWeight = FontWeight.Normal,
                                                letterSpacing = (-0.5).sp,
                                                color = TransferPlaceholder
                                            )
                                        }
                                        BasicTextField(
                                            value = uiState.amountText,
                                            onValueChange = { next ->
                                                viewModel.updateAmount(next)
                                            },
                                            singleLine = true,
                                            textStyle = TextStyle(
                                                fontSize = 34.sp,
                                                fontWeight = FontWeight.Normal,
                                                letterSpacing = (-0.5).sp,
                                                color = TransferTextPrimary
                                            ),
                                            cursorBrush = SolidColor(TransferPinkAccent),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(amountFocusRequester)
                                                .piggyReplayMask(uiState.amountText.isNotEmpty())
                                        )
                                    }

                                    // Bottom Fiat Equivalent Row
                                    val sendCurrency = fromAccount?.currency ?: ""
                                    Text(
                                        text = "${formatTransferMoney(enteredAmount)} $sendCurrency".trim(),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TransferTextHint,
                                        modifier = Modifier.piggyReplayMask(enteredAmount > 0.0)
                                    )
                                }
                            }
                        }

                        // Center Swap Divider
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                                .height(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(TransferDividerColor)
                            )

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = hasEnoughAccounts && !isSwapping) {
                                        isSwapping = true
                                        swapRotationTarget += 180f
                                        coroutineScope.launch {
                                            launch {
                                                sendCardOffsetY.animateTo(8f, tween(130, easing = SwapGlideEasing))
                                            }
                                            launch {
                                                receiveCardOffsetY.animateTo(-8f, tween(130, easing = SwapGlideEasing))
                                            }
                                            cardAlpha.animateTo(0.75f, tween(130, easing = FastOutSlowInEasing))
                                            viewModel.swapAccounts()
                                            launch {
                                                sendCardOffsetY.animateTo(0f, tween(220, easing = SwapGlideEasing))
                                            }
                                            launch {
                                                receiveCardOffsetY.animateTo(0f, tween(220, easing = SwapGlideEasing))
                                            }
                                            cardAlpha.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                                            isSwapping = false
                                        }
                                    }
                                    .testTag("transfer_swap_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    modifier = Modifier.size(40.dp),
                                    shape = CircleShape,
                                    color = TransferSurfaceWhite,
                                    shadowElevation = 2.dp,
                                    border = BorderStroke(1.dp, Color(0xFFE5E7EB).copy(alpha = 0.92f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.SwapVert,
                                            contentDescription = stringResource(R.string.transfer_swap_desc),
                                            tint = if (hasEnoughAccounts) TransferTextIcon else TransferTextHint,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .rotate(swapRotation)
                                        )
                                    }
                                }
                            }
                        }

                        // TO Section (Read-Only Amount Display)
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp)
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.transfer_to_label).uppercase(Locale.getDefault()),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.8.sp,
                                    color = TransferTextHint
                                )
                                val toBalText = if (toAccount != null) {
                                    stringResource(
                                        R.string.transfer_bal_prefix,
                                        "${formatTransferMoney(toAccount.current_balance)} ${toAccount.currency}"
                                    )
                                } else {
                                    ""
                                }
                                Text(
                                    text = toBalText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TransferTextHint,
                                    modifier = Modifier.piggyReplayMask(toAccount != null)
                                )
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset { IntOffset(0, receiveCardOffsetY.value.dp.roundToPx()) }
                                    .alpha(cardAlpha.value)
                                    .testTag("transfer_destination_card"),
                                shape = RoundedCornerShape(24.dp),
                                color = TransferSurfaceWhite,
                                border = BorderStroke(1.dp, TransferBorderSubtle),
                                shadowElevation = 0.5.dp
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp)
                                ) {
                                    // Top Row: "Account" label + selector pill
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.transfer_account_word),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = TransferTextHint
                                        )

                                        AccountSelectorPill(
                                            account = toAccount,
                                            placeholderText = stringResource(R.string.select_account),
                                            onClick = { showToAccountPicker = true }
                                        )
                                    }

                                    // Read-only receive amount display
                                    val receiveDisplayText = if (enteredAmount > 0.0 && !isInvalidRate) {
                                        formatTransferReceiveAmount(convertedAmount, !isCrossCurrency)
                                    } else {
                                        "0"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp)
                                            .horizontalScroll(rememberScrollState()),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = receiveDisplayText,
                                            fontSize = 34.sp,
                                            fontWeight = FontWeight.Normal,
                                            letterSpacing = (-0.5).sp,
                                            color = if (enteredAmount > 0.0 && !isInvalidRate) TransferTextPrimary else TransferPlaceholder,
                                            maxLines = 1,
                                            modifier = Modifier.piggyReplayMask(enteredAmount > 0.0)
                                        )
                                    }

                                    // Bottom Fiat Equivalent Row
                                    val receiveCurrency = toAccount?.currency ?: ""
                                    Text(
                                        text = "${formatTransferMoney(convertedAmount)} $receiveCurrency".trim(),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TransferTextHint,
                                        modifier = Modifier.piggyReplayMask(convertedAmount > 0.0)
                                    )
                                }
                            }
                        }

                        // Minimalist Red Validation Banner
                        AnimatedVisibility(
                            visible = errorState != null,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(140))
                        ) {
                            errorState?.let { (title, message) ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 16.dp, start = 2.dp, end = 2.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    color = TransferRedBg,
                                    border = BorderStroke(1.dp, TransferRedBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = TransferRedIcon,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .padding(top = 1.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = title,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TransferRedTitle
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = message,
                                                fontSize = 12.sp,
                                                lineHeight = 17.sp,
                                                color = TransferRedBody
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Exchange Rate Bar (Only shown when currencies differ)
                        if (isCrossCurrency && fromAccount != null && toAccount != null) {
                            val higherCurrency = if (uiState.rateInverted) toAccount.currency else fromAccount.currency
                            val lowerCurrency = if (uiState.rateInverted) fromAccount.currency else toAccount.currency
                            var rateFocused by remember { mutableStateOf(false) }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp, start = 2.dp, end = 2.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = TransferSurfaceWhite,
                                border = BorderStroke(1.dp, TransferBorderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f, fill = false)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.transfer_exchange_rate_label),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = TransferTextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(48.dp)
                                                .clickable { showRateInfoSheet = true },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFE5E7EB).copy(alpha = 0.85f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Info,
                                                    contentDescription = stringResource(R.string.transfer_rate_info_title),
                                                    tint = TransferTextIcon,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "1 $higherCurrency =",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TransferTextStrong,
                                            maxLines = 1
                                        )

                                        Box(
                                            modifier = Modifier
                                                .widthIn(min = 68.dp, max = 92.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (rateFocused) Color.White else TransferPillBg)
                                                .border(
                                                    width = 1.dp,
                                                    color = if (rateFocused) TransferPinkAccent else Color.Transparent,
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.CenterEnd
                                        ) {
                                            BasicTextField(
                                                value = uiState.customRateText,
                                                onValueChange = { viewModel.updateCustomRate(it) },
                                                singleLine = true,
                                                textStyle = TextStyle(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = TransferTextPrimary,
                                                    textAlign = TextAlign.End
                                                ),
                                                cursorBrush = SolidColor(TransferPinkAccent),
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onFocusChanged { rateFocused = it.isFocused }
                                            )
                                        }

                                        Text(
                                            text = lowerCurrency,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TransferTextStrong,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Action Button (hidden on overdraft or invalid exchange rate)
                    if (!shouldHideSubmitButton) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .padding(top = 12.dp, bottom = 28.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (enteredAmount <= 0.0) {
                                        showAmountRequiredError = true
                                        runCatching { amountFocusRequester.requestFocus() }
                                    } else {
                                        showAmountRequiredError = false
                                        viewModel.executeTransfer()
                                    }
                                },
                                enabled = !uiState.isSubmitting && hasEnoughAccounts,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("transfer_confirm_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TransferTextPrimary,
                                    contentColor = Color.White,
                                    disabledContainerColor = TransferTextPrimary.copy(alpha = 0.4f),
                                    disabledContentColor = Color.White.copy(alpha = 0.85f)
                                ),
                                elevation = ButtonDefaults.buttonElevation(
                                    defaultElevation = 4.dp,
                                    pressedElevation = 1.dp
                                )
                            ) {
                                if (uiState.isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.transfer_log_btn),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating dark pill toast (matches HTML top toast)
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = fadeIn(tween(180)) + slideInVertically { -it / 2 },
                exit = fadeOut(tween(240)) + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = TransferTextPrimary,
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = toastMessage.orEmpty(),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }

    // Select Account Bottom Sheet
    if (showFromAccountPicker) {
        TransferAccountPickerSheet(
            accounts = uiState.accounts,
            selectedAccountId = uiState.fromAccountId,
            onSelect = { account ->
                viewModel.selectFromAccount(account.id)
                showFromAccountPicker = false
            },
            onDismiss = { showFromAccountPicker = false }
        )
    }

    if (showToAccountPicker) {
        TransferAccountPickerSheet(
            accounts = uiState.accounts,
            selectedAccountId = uiState.toAccountId,
            onSelect = { account ->
                viewModel.selectToAccount(account.id)
                showToAccountPicker = false
            },
            onDismiss = { showToAccountPicker = false }
        )
    }

    // Exchange Rate Info Bottom Sheet
    if (showRateInfoSheet) {
        ExchangeRateInfoBottomSheet(
            onDismiss = { showRateInfoSheet = false }
        )
    }
}

@Composable
private fun AccountSelectorPill(
    account: Account?,
    placeholderText: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = TransferPillBg,
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (account != null) {
                BrandLogo(
                    provider = account.provider ?: account.name,
                    accountType = account.type,
                    iconColorHex = account.icon_color,
                    logoUrl = account.logo_url,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(TransferPlaceholder)
                )
            }

            Text(
                text = account?.name ?: placeholderText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = TransferTextStrong,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = 156.dp)
                    .piggyReplayMask(account != null)
            )

            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = TransferTextHint,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun TransferReceiptView(
    receipt: TransferReceipt,
    onDone: () -> Unit,
    onLogAnother: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enterAlpha = remember { Animatable(0f) }
    val enterScale = remember { Animatable(0.96f) }
    val enterOffsetY = remember { Animatable(14f) }

    LaunchedEffect(receipt) {
        launch { enterAlpha.animateTo(1f, tween(340, easing = SwapGlideEasing)) }
        launch { enterScale.animateTo(1f, tween(360, easing = SwapGlideEasing)) }
        launch { enterOffsetY.animateTo(0f, tween(360, easing = SwapGlideEasing)) }
    }

    Column(
        modifier = modifier
            .alpha(enterAlpha.value)
            .scale(enterScale.value)
            .offset { IntOffset(0, enterOffsetY.value.dp.roundToPx()) }
            .padding(horizontal = 20.dp)
            .padding(top = 32.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Improved animated soft-pink checkmark badge
            AnimatedPinkReceiptCheckmark(modifier = Modifier.padding(bottom = 20.dp))

            Text(
                text = stringResource(R.string.transfer_logged_title).uppercase(Locale.getDefault()),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.4.sp,
                color = TransferTextHint,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            Text(
                text = "- ${formatTransferMoney(receipt.sentAmount)} ${receipt.fromAccount.currency}",
                fontSize = responsiveTitleSize(32f, "- ${formatTransferMoney(receipt.sentAmount)} ${receipt.fromAccount.currency}", minSp = 24f, maxSp = 34f),
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.6).sp,
                color = TransferTextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.piggyReplayMask()
            )

            if (receipt.isCrossCurrency) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = CircleShape,
                    color = TransferEmeraldBg
                ) {
                    Text(
                        text = "+ ${formatTransferMoney(receipt.receivedAmount)} ${receipt.toAccount.currency}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = TransferEmeraldText,
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                            .piggyReplayMask()
                    )
                }
            }

            // Minimalist Summary Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp),
                shape = RoundedCornerShape(24.dp),
                color = TransferSurfaceWhite,
                border = BorderStroke(1.dp, TransferBorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ReceiptAccountRow(
                        roleLabel = stringResource(R.string.transfer_from_label),
                        account = receipt.fromAccount,
                        newBalance = receipt.fromNewBalance
                    )

                    HorizontalDivider(color = TransferDividerSoft, thickness = 1.dp)

                    ReceiptAccountRow(
                        roleLabel = stringResource(R.string.transfer_to_label),
                        account = receipt.toAccount,
                        newBalance = receipt.toNewBalance
                    )

                    if (receipt.isCrossCurrency && !receipt.appliedRateText.isNullOrBlank()) {
                        HorizontalDivider(color = TransferDividerSoft, thickness = 1.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.transfer_applied_rate),
                                fontSize = 12.sp,
                                color = TransferTextHint
                            )
                            Text(
                                text = receipt.appliedRateText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = TransferTextBody
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("transfer_receipt_done_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TransferTextPrimary,
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.transfer_done_btn),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            TextButton(
                onClick = onLogAnother,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("transfer_log_another_button")
            ) {
                Text(
                    text = stringResource(R.string.transfer_log_another),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = TransferTextMuted
                )
            }
        }
    }
}

@Composable
private fun ReceiptAccountRow(
    roleLabel: String,
    account: Account,
    newBalance: Double
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BrandLogo(
                provider = account.provider ?: account.name,
                accountType = account.type,
                iconColorHex = account.icon_color,
                logoUrl = account.logo_url,
                modifier = Modifier.size(34.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = roleLabel.uppercase(Locale.getDefault()),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.7.sp,
                    color = TransferTextHint
                )
                Text(
                    text = account.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = TransferTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.piggyReplayMask()
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stringResource(R.string.transfer_new_balance),
                fontSize = 11.sp,
                color = TransferTextHint
            )
            Text(
                text = "${formatTransferMoney(newBalance)} ${account.currency}",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TransferTextBody,
                modifier = Modifier.piggyReplayMask()
            )
        }
    }
}

@Composable
private fun AnimatedPinkReceiptCheckmark(
    modifier: Modifier = Modifier
) {
    val badgeScale = remember { Animatable(0.78f) }
    val ringProgress = remember { Animatable(0f) }
    val checkProgress = remember { Animatable(0f) }
    val pulseRadius = remember { Animatable(0f) }
    val pulseAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            badgeScale.animateTo(1.06f, tween(240, easing = SwapOvershootEasing))
            badgeScale.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
        }
        launch {
            ringProgress.animateTo(1f, tween(360, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
        }
        launch {
            delay(140L)
            checkProgress.animateTo(1f, tween(420, easing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)))
        }
        launch {
            delay(280L)
            pulseAlpha.snapTo(0.45f)
            launch { pulseRadius.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
            launch { pulseAlpha.animateTo(0f, tween(650, easing = FastOutSlowInEasing)) }
        }
    }

    Box(
        modifier = modifier
            .size(76.dp)
            .scale(badgeScale.value),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = 29.dp.toPx()

            // Soft expanding outer pulse ring
            if (pulseAlpha.value > 0.01f) {
                drawCircle(
                    color = TransferPinkAccent.copy(alpha = pulseAlpha.value),
                    radius = baseRadius + (10.dp.toPx() * pulseRadius.value),
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            // Soft pink circular badge background
            drawCircle(
                color = TransferPinkSoftBg,
                radius = baseRadius,
                center = center
            )

            // Crisp soft-pink ring stroke
            drawCircle(
                color = TransferPinkSoftBorder,
                radius = baseRadius,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Animated inner accent arc for extra polish
            if (ringProgress.value > 0f) {
                drawArc(
                    color = TransferPinkAccent.copy(alpha = 0.22f),
                    startAngle = -90f,
                    sweepAngle = 360f * ringProgress.value,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius, center.y - baseRadius),
                    size = androidx.compose.ui.geometry.Size(baseRadius * 2f, baseRadius * 2f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Smooth rounded checkmark stroke draw
            val path = Path().apply {
                moveTo(center.x - 10.dp.toPx(), center.y + 0.5.dp.toPx())
                lineTo(center.x - 3.dp.toPx(), center.y + 7.5.dp.toPx())
                lineTo(center.x + 11.dp.toPx(), center.y - 7.5.dp.toPx())
            }
            val measure = PathMeasure().apply { setPath(path, false) }
            val segment = Path()
            measure.getSegment(0f, measure.length * checkProgress.value, segment, true)
            drawPath(
                path = segment,
                color = TransferPinkAccent,
                style = Stroke(
                    width = 3.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransferAccountPickerSheet(
    accounts: List<Account>,
    selectedAccountId: String?,
    onSelect: (Account) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE5E7EB))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            // Sheet Header: Circular X left, centered title
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(48.dp)
                        .offset(x = (-8).dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(TransferPillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.transfer_done_btn),
                            tint = TransferTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.transfer_select_account_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TransferTextPrimary
                )
            }

            if (accounts.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = TransferPageBg
                ) {
                    Text(
                        text = stringResource(R.string.transfer_no_accounts_msg),
                        fontSize = 13.sp,
                        color = TransferTextMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 380.dp)
                ) {
                    items(accounts, key = { it.id }) { acc ->
                        val isSelected = acc.id == selectedAccountId
                        Surface(
                            onClick = { onSelect(acc) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) TransferPinkSoftBg.copy(alpha = 0.72f) else Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    BrandLogo(
                                        provider = acc.provider ?: acc.name,
                                        accountType = acc.type,
                                        iconColorHex = acc.icon_color,
                                        logoUrl = acc.logo_url,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = acc.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TransferTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.piggyReplayMask()
                                    )
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = stringResource(R.string.selected_badge),
                                        tint = TransferPinkAccent,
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExchangeRateInfoBottomSheet(
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 10.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFE5E7EB))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp)
                .padding(bottom = 32.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.transfer_rate_info_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    color = TransferTextPrimary
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .offset(x = 8.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(TransferPillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.transfer_done_btn),
                            tint = TransferTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Section 1: Cross-Currency Math
            Column(modifier = Modifier.padding(bottom = 18.dp)) {
                Text(
                    text = stringResource(R.string.transfer_rate_info_cross_label).uppercase(Locale.getDefault()),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp,
                    color = TransferTextHint,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Text(
                    text = stringResource(R.string.transfer_rate_info_cross_desc),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = TransferTextMuted
                )
            }

            HorizontalDivider(color = TransferDividerSoft, thickness = 1.dp)

            // Section 2: Readable Formatting
            Column(modifier = Modifier.padding(vertical = 18.dp)) {
                Text(
                    text = stringResource(R.string.transfer_rate_info_format_label).uppercase(Locale.getDefault()),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp,
                    color = TransferTextHint,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Text(
                    text = stringResource(R.string.transfer_rate_info_format_desc),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = TransferTextMuted,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = TransferPageBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "1 USD = 50.50 EGP",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TransferTextPrimary
                        )
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                                    append("1 EGP = 0.0198 USD")
                                }
                            },
                            fontSize = 12.sp,
                            color = TransferTextHint
                        )
                    }
                }
            }

            HorizontalDivider(color = TransferDividerSoft, thickness = 1.dp)

            // Section 3: Editable Note
            Text(
                text = stringResource(R.string.transfer_rate_info_edit_note),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = TransferTextHint,
                modifier = Modifier.padding(top = 14.dp)
            )
        }
    }
}
