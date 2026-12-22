package com.oryno.piggy_ledger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.PiggyLedgerRepository
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.oryno.piggy_ledger.ui.transfer.TransferViewModel
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferMoneyScreen(
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val dao = remember { PiggyLedgerDatabase.getInstance(context).piggyLedgerDao() }
    val repository = remember { PiggyLedgerRepository(dao, context) }

    val viewModel: TransferViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            return TransferViewModel(repository, dao) as T
        }
    })

    val uiState by viewModel.uiState.collectAsState()

    var showFromAccountPicker by remember { mutableStateOf(false) }
    var showToAccountPicker by remember { mutableStateOf(false) }
    var rotatedAngle by remember { mutableFloatStateOf(0f) }
    val rotation by animateFloatAsState(targetValue = rotatedAngle, animationSpec = tween(300), label = "rotation")

    val fromAccount = uiState.accounts.find { it.id == uiState.fromAccountId }
    val toAccount = uiState.accounts.find { it.id == uiState.toAccountId }

    val enteredAmount = uiState.amountText.toDoubleOrNull() ?: 0.0
    val isOverdraft = fromAccount != null &&
        fromAccount.type != AccountType.CARD &&
        fromAccount.type != AccountType.LIABILITY &&
        enteredAmount > fromAccount.current_balance
    val hasEnoughAccounts = uiState.accounts.size >= 2

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        containerColor = Color(0xFFF8FAFC),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(top = 56.dp, start = 16.dp, end = 16.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
            // Upper section: Top card is ALWAYS Source (From), Second card is ALWAYS Destination (To)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Top Card = SOURCE (FROM)
                    TransferAccountSlotCard(
                        roleLabel = stringResource(R.string.transfer_source_badge),
                        roleAccentColor = PinkPrimary,
                        account = fromAccount,
                        fallbackSubtitle = stringResource(R.string.select_source_account),
                        onClick = { showFromAccountPicker = true },
                        modifier = Modifier.testTag("transfer_source_card")
                    )

                    // Swap Button Row
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(
                            onClick = {
                                if (hasEnoughAccounts) {
                                    rotatedAngle += 180f
                                    viewModel.swapAccounts()
                                }
                            },
                            enabled = hasEnoughAccounts,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hasEnoughAccounts) Color(0xFFEEF2FF) else Color(0xFFF1F5F9)
                                )
                                .testTag("transfer_swap_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = stringResource(R.string.transfer_swap_desc),
                                tint = if (hasEnoughAccounts) Color(0xFF4F46E5) else TextLight.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .rotate(rotation)
                                    .size(18.dp)
                            )
                        }
                    }

                    // Second Card = DESTINATION (TO)
                    TransferAccountSlotCard(
                        roleLabel = stringResource(R.string.transfer_destination_badge),
                        roleAccentColor = Color(0xFF0F766E),
                        account = toAccount,
                        fallbackSubtitle = if (hasEnoughAccounts) {
                            stringResource(R.string.select_target_account)
                        } else {
                            stringResource(R.string.transfer_need_two_accounts)
                        },
                        onClick = { showToAccountPicker = true },
                        modifier = Modifier.testTag("transfer_destination_card")
                    )
                }

                // Amount Display Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, if (isOverdraft) Color(0xFFEF4444) else Color(0xFFE2E8F0))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.amount_label).uppercase(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextLight,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (uiState.amountText.isEmpty()) "0.00" else uiState.amountText,
                            fontSize = responsiveTextSize(28f, uiState.amountText, minSp = 20f),
                            fontWeight = FontWeight.Black,
                            color = if (isOverdraft) Color(0xFFEF4444) else NavyDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask()
                        )
                        if (isOverdraft) {
                            Text(
                                text = stringResource(R.string.transfer_insufficient_funds),
                                fontSize = 11.sp,
                                color = Color(0xFFEF4444),
                                fontWeight = FontWeight.Bold
                            )
                        } else if (!hasEnoughAccounts) {
                            Text(
                                text = stringResource(R.string.transfer_need_two_accounts),
                                fontSize = 11.sp,
                                color = Color(0xFFD97706),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Light Theme Compact Numeric Keypad
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val buttons = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf(".", "0", "DEL")
                    )

                    buttons.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { label ->
                                Button(
                                    onClick = {
                                        val current = uiState.amountText
                                        when (label) {
                                            "DEL" -> {
                                                if (current.isNotEmpty()) {
                                                    viewModel.updateAmount(current.dropLast(1))
                                                }
                                            }
                                            "." -> {
                                                if (!current.contains(".")) {
                                                    viewModel.updateAmount(current + ".")
                                                }
                                            }
                                            else -> {
                                                if (current == "0") {
                                                    viewModel.updateAmount(label)
                                                } else {
                                                    viewModel.updateAmount(current + label)
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFF1F5F9),
                                        contentColor = NavyDark
                                    ),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    if (label == "DEL") {
                                        Icon(Icons.Default.Backspace, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                                    } else {
                                        Text(text = label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Confirm Transfer Button
                    Button(
                        onClick = {
                            viewModel.executeTransfer {
                                onBack()
                            }
                        },
                        enabled = !uiState.isSubmitting &&
                            !isOverdraft &&
                            enteredAmount > 0 &&
                            fromAccount != null &&
                            toAccount != null &&
                            fromAccount.id != toAccount.id,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("transfer_confirm_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                    ) {
                        if (uiState.isSubmitting) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.confirm_btn), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            }

            // Floating back button matching AiChatScreen style
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 12.dp, top = 6.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.80f),
                    border = BorderStroke(1.dp, Color(0xFFF3D5E5)),
                    modifier = Modifier
                        .size(48.dp)
                        .padding(3.dp)
                        .testTag("transfer_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_icon),
                            tint = NavyDark,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    // Account Picker Modals
    if (showFromAccountPicker) {
        AccountPickerBottomSheet(
            title = stringResource(R.string.select_source_account),
            accounts = uiState.accounts,
            selectedAccountId = uiState.fromAccountId,
            otherSlotAccountId = uiState.toAccountId,
            otherSlotTag = stringResource(R.string.transfer_current_dest_tag),
            emptyMessage = stringResource(R.string.transfer_no_accounts_msg),
            onSelect = {
                viewModel.selectFromAccount(it.id)
                showFromAccountPicker = false
            },
            onDismiss = { showFromAccountPicker = false }
        )
    }

    if (showToAccountPicker) {
        AccountPickerBottomSheet(
            title = stringResource(R.string.select_target_account),
            accounts = uiState.accounts,
            selectedAccountId = uiState.toAccountId,
            otherSlotAccountId = uiState.fromAccountId,
            otherSlotTag = stringResource(R.string.transfer_current_source_tag),
            emptyMessage = if (uiState.accounts.size < 2) {
                stringResource(R.string.transfer_need_two_accounts)
            } else {
                stringResource(R.string.transfer_no_accounts_msg)
            },
            onSelect = {
                viewModel.selectToAccount(it.id)
                showToAccountPicker = false
            },
            onDismiss = { showToAccountPicker = false }
        )
    }
}

@Composable
private fun TransferAccountSlotCard(
    roleLabel: String,
    roleAccentColor: Color,
    account: Account?,
    fallbackSubtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = roleAccentColor.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = roleLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = roleAccentColor,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = fallbackSubtitle,
                    tint = TextLight,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (account != null) {
                    BrandLogo(
                        provider = account.provider ?: account.name,
                        accountType = account.type,
                        iconColorHex = account.icon_color,
                        logoUrl = account.logo_url,
                        modifier = Modifier.size(34.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(roleAccentColor.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = roleAccentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account?.name ?: stringResource(R.string.select_account),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = NavyDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask(account != null)
                    )
                    Text(
                        text = if (account != null) {
                            "${String.format(Locale.getDefault(), "%,.2f", account.current_balance)} ${account.currency}"
                        } else {
                            fallbackSubtitle
                        },
                        fontSize = 11.sp,
                        color = TextLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask(account != null)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountPickerBottomSheet(
    title: String,
    accounts: List<Account>,
    selectedAccountId: String?,
    otherSlotAccountId: String?,
    otherSlotTag: String,
    emptyMessage: String,
    onSelect: (Account) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = NavyDark
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (accounts.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Text(
                        text = emptyMessage,
                        fontSize = 13.sp,
                        color = TextLight,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 380.dp)
                ) {
                    items(accounts, key = { it.id }) { acc ->
                        val isSelected = acc.id == selectedAccountId
                        val isOtherSlot = acc.id == otherSlotAccountId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(acc) },
                            color = if (isSelected) PinkPrimary.copy(alpha = 0.08f) else Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, if (isSelected) PinkPrimary else Color(0xFFE2E8F0))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BrandLogo(
                                    provider = acc.provider ?: acc.name,
                                    accountType = acc.type,
                                    iconColorHex = acc.icon_color,
                                    logoUrl = acc.logo_url,
                                    modifier = Modifier.size(36.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = acc.name,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp,
                                        color = NavyDark,
                                        modifier = Modifier.piggyReplayMask()
                                    )
                                    Text(
                                        text = "${acc.type.name} • ${String.format(Locale.getDefault(), "%,.2f", acc.current_balance)} ${acc.currency}",
                                        fontSize = 12.sp,
                                        color = TextLight,
                                        modifier = Modifier.piggyReplayMask()
                                    )
                                }
                                when {
                                    isSelected -> Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = stringResource(R.string.selected_badge),
                                        tint = PinkPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    isOtherSlot -> Surface(
                                        color = Color(0xFFE2E8F0),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = otherSlotTag,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = NavyDark,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
