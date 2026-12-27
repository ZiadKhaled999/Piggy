package com.oryno.piggy_ledger.ui.loans

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.oryno.piggy_ledger.ui.responsiveTextSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanType
import com.oryno.piggy_ledger.ui.BrandLogo
import com.oryno.piggy_ledger.ui.PiggyLedgerViewModel
import com.oryno.piggy_ledger.ui.ToastUtil
import com.oryno.piggy_ledger.ui.getCurrencySymbol
import com.oryno.piggy_ledger.ui.theme.BlackAccent
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkAccent
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LoanDetailBottomSheet(
    loan: Loan,
    viewModel: PiggyLedgerViewModel,
    appCurrency: String,
    isPrivacyMode: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showTimeline by remember(loan.id) { mutableStateOf(false) }
    var showDeleteConfirm by remember(loan.id) { mutableStateOf(false) }
    var showMarkPaidPanel by remember(loan.id) { mutableStateOf(false) }
    var settleAccountId by remember(loan.id, loan.accountId) { mutableStateOf(loan.accountId) }

    val linkableAccounts by viewModel.linkableAccounts.collectAsState()
    val allAccounts by viewModel.allAccounts.collectAsState()
    val linkedAccount = remember(allAccounts, loan.accountId) {
        loan.accountId?.let { id -> allAccounts.find { it.id == id } }
    }

    val payments by viewModel.getPaymentsForLoan(loan.id).collectAsState(initial = emptyList())
    val paidAmount = payments.sumOf { it.amount }
    val remainingAmount = (loan.amount - paidAmount).coerceAtLeast(0.0)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = detailSheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .background(Color(0xFFE2E8F0), CircleShape)
            )
        }
    ) {
        if (showTimeline) {
            LoanTimelineSheetContent(
                loan = loan,
                accounts = linkableAccounts,
                remainingAmount = remainingAmount,
                payments = payments,
                viewModel = viewModel,
                appCurrency = appCurrency,
                isPrivacyMode = isPrivacyMode,
                onBackToDetails = { showTimeline = false }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val typeText = if (loan.type == LoanType.LENT) {
                    stringResource(R.string.owed_to_me)
                } else {
                    stringResource(R.string.i_owe_this)
                }
                val typeColor = if (loan.type == LoanType.LENT) PinkAccent else BlackAccent
                val prefix = if (loan.type == LoanType.LENT) "+" else "-"
                val currencySymbol = getCurrencySymbol(appCurrency)

                Surface(
                    color = typeColor.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = typeText,
                        color = typeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = if (isPrivacyMode) {
                        "$prefix $currencySymbol••••••"
                    } else {
                        "$prefix $currencySymbol${String.format(Locale.US, "%.2f", remainingAmount)}"
                    },
                    fontSize = responsiveTextSize(
                        baseSp = 34f,
                        text = if (isPrivacyMode) "••••••" else String.format(Locale.US, "%.2f", remainingAmount),
                        minSp = 24f
                    ),
                    fontWeight = FontWeight.Black,
                    color = typeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.piggyReplayMask()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isPrivacyMode) {
                        stringResource(R.string.remaining_of_prefix, "$currencySymbol••••••")
                    } else {
                        stringResource(
                            R.string.remaining_of_prefix,
                            "$currencySymbol${String.format(Locale.US, "%.2f", loan.amount)}"
                        )
                    },
                    fontSize = 13.sp,
                    color = TextLight,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.piggyReplayMask()
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Logs Timeline Card
                Surface(
                    onClick = { showTimeline = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loan_detail_timeline_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFFF8FAFC),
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
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(typeColor.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.ReceiptLong,
                                    contentDescription = null,
                                    tint = typeColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.logs_timeline),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = NavyDark
                                )
                                Text(
                                    text = "${payments.size} ${if (payments.size == 1) "payment" else "payments"} recorded",
                                    fontSize = 12.sp,
                                    color = TextLight
                                )
                            }
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Card 1: Redesigned Person / Phone / Email / Social / Due Date Card (matching uploaded design)
                val formattedDetailDeadline = remember(loan.deadline) {
                    loan.deadline?.let { deadline ->
                        try {
                            SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(deadline))
                        } catch (_: Exception) {
                            ""
                        }
                    }.orEmpty()
                }
                val dueDateDisplay = if (formattedDetailDeadline.isNotBlank()) {
                    formattedDetailDeadline
                } else {
                    stringResource(R.string.open_no_due_date)
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loan_detail_info_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = LoanInfoSurfaceColor
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp)
                    ) {
                        // Person row
                        DetailInfoRow(
                            label = stringResource(R.string.detail_label_person),
                            value = loan.contactName,
                            maskValue = true
                        )

                        // Phone Number row (with copy icon)
                        if (!loan.phone.isNullOrBlank()) {
                            HorizontalDivider(
                                color = Color(0xFFE2E8F0).copy(alpha = 0.65f),
                                thickness = 1.dp
                            )
                            val phoneCopiedMsg = stringResource(R.string.phone_copied_toast)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 15.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.phone_label),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Normal,
                                    color = LoanMutedSlateColor,
                                    lineHeight = 19.sp,
                                    modifier = Modifier
                                        .weight(0.42f)
                                        .padding(end = 12.dp)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.End,
                                    modifier = Modifier.weight(0.58f)
                                ) {
                                    Text(
                                        text = loan.phone,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LoanInkColor,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .piggyReplayMask()
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .testTag("loan_detail_copy_phone")
                                            .clickable {
                                                clipboardManager.setText(AnnotatedString(loan.phone))
                                                ToastUtil.show(context, phoneCopiedMsg, Toast.LENGTH_SHORT)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = stringResource(R.string.copy_phone_desc),
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Email row (if present)
                        if (!loan.email.isNullOrBlank()) {
                            HorizontalDivider(
                                color = Color(0xFFE2E8F0).copy(alpha = 0.65f),
                                thickness = 1.dp
                            )
                            DetailInfoRow(
                                label = stringResource(R.string.email_label),
                                value = loan.email,
                                maskValue = true
                            )
                        }

                        // Social row (if present)
                        if (!loan.social.isNullOrBlank()) {
                            HorizontalDivider(
                                color = Color(0xFFE2E8F0).copy(alpha = 0.65f),
                                thickness = 1.dp
                            )
                            DetailInfoRow(
                                label = stringResource(R.string.detail_label_social),
                                value = loan.social,
                                maskValue = true
                            )
                        }

                        HorizontalDivider(
                            color = Color(0xFFE2E8F0).copy(alpha = 0.65f),
                            thickness = 1.dp
                        )

                        // Linked Account row
                        DetailInfoRow(
                            label = stringResource(R.string.loan_linked_account_label),
                            value = linkedAccount?.let { "${it.name} (${it.type.name})" }
                                ?: stringResource(R.string.general_ledger),
                            maskValue = linkedAccount != null
                        )

                        HorizontalDivider(
                            color = Color(0xFFE2E8F0).copy(alpha = 0.65f),
                            thickness = 1.dp
                        )

                        // Due Date row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 15.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.detail_label_due_date),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Normal,
                                color = LoanMutedSlateColor,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            Text(
                                text = dueDateDisplay,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = LoanInkColor,
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Card 2: Redesigned Note Card (matching uploaded design)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loan_detail_note_card"),
                    shape = RoundedCornerShape(20.dp),
                    color = LoanInfoSurfaceColor
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = LoanMutedSlateColor,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.detail_label_note),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                                color = LoanMutedSlateColor
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = loan.note,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Normal,
                            color = LoanInkColor,
                            lineHeight = 22.sp,
                            modifier = Modifier.piggyReplayMask()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!loan.isPaidOff) {
                        Button(
                            onClick = {
                                if (remainingAmount > 0.0001) {
                                    showMarkPaidPanel = !showMarkPaidPanel
                                    showDeleteConfirm = false
                                } else {
                                    viewModel.markLoanAsPaid(loan.id, null)
                                    ToastUtil.show(
                                        context,
                                        context.getString(R.string.toast_loan_closed),
                                        Toast.LENGTH_SHORT
                                    )
                                    onDismiss()
                                }
                            },
                            modifier = Modifier
                                .weight(2f)
                                .height(50.dp)
                                .testTag("loan_detail_mark_paid_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (loan.type == LoanType.LENT) PinkAccent else NavyDark,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.mark_as_paid_off),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = {
                            showDeleteConfirm = true
                            showMarkPaidPanel = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("loan_detail_delete_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFFEBEE),
                            contentColor = Color(0xFFD32F2F)
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chat_delete),
                            contentDescription = null,
                            tint = Color(0xFFD32F2F),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.delete_button),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD32F2F),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                AnimatedVisibility(visible = showMarkPaidPanel && !loan.isPaidOff) {
                    val currencySymbol = getCurrencySymbol(appCurrency)
                    val formattedRemaining = "$currencySymbol${String.format(Locale.US, "%.2f", remainingAmount)}"
                    val selectedSettleAccount = remember(linkableAccounts, settleAccountId) {
                        linkableAccounts.find { it.id == settleAccountId }
                    }
                    Surface(
                        color = Color(0xFFF8FAFC),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                            .testTag("loan_mark_paid_account_panel")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settle_remaining_fmt, formattedRemaining),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyDark,
                                modifier = Modifier.piggyReplayMask()
                            )
                            Text(
                                text = stringResource(R.string.payoff_account_label),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextLight
                            )
                            LoanAccountSelectorStrip(
                                accounts = linkableAccounts,
                                selectedAccountId = settleAccountId,
                                accentColor = if (loan.type == LoanType.LENT) PinkAccent else NavyDark,
                                chipTagPrefix = "settle_account_chip",
                                onSelect = { settleAccountId = it }
                            )
                            if (selectedSettleAccount != null && remainingAmount > 0.0001) {
                                val isAddition = loan.type == LoanType.LENT
                                val effectText = if (isAddition) {
                                    stringResource(R.string.loan_effect_add_fmt, formattedRemaining, selectedSettleAccount.name)
                                } else {
                                    stringResource(R.string.loan_effect_deduct_fmt, formattedRemaining, selectedSettleAccount.name)
                                }
                                val effectColor = if (isAddition) Color(0xFF059669) else Color(0xFFDC2626)
                                Surface(
                                    color = effectColor.copy(alpha = 0.09f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, effectColor.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = effectText,
                                        color = effectColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 7.dp)
                                            .piggyReplayMask()
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    viewModel.markLoanAsPaid(loan.id, settleAccountId)
                                    ToastUtil.show(
                                        context,
                                        context.getString(R.string.toast_loan_closed),
                                        Toast.LENGTH_SHORT
                                    )
                                    showMarkPaidPanel = false
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("loan_confirm_mark_paid_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (loan.type == LoanType.LENT) PinkAccent else NavyDark,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.confirm_payoff_btn),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

            }
        }
    }

    if (showDeleteConfirm) {
        var confirmDeleteNameInput by remember(loan.id) { mutableStateOf("") }
        val deleteSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                showDeleteConfirm = false
                confirmDeleteNameInput = ""
            },
            sheetState = deleteSheetState,
            containerColor = Color.White,
            dragHandle = { BottomSheetDefaults.DragHandle(color = NavyDark.copy(alpha = 0.2f)) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 36.dp)
                    .testTag("delete_loan_confirm_sheet"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val titleText = stringResource(R.string.delete_loan_title)
                Text(
                    text = titleText,
                    fontSize = responsiveTextSize(24f, titleText, minSp = 18f),
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = loan.contactName,
                        fontSize = responsiveTextSize(20f, loan.contactName, minSp = 15f),
                        fontWeight = FontWeight.SemiBold,
                        color = PinkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .piggyReplayMask()
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(loan.contactName))
                            ToastUtil.show(context, context.getString(R.string.copied), Toast.LENGTH_SHORT)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("copy_loan_name_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.copy_loan_name_desc),
                            tint = PinkPrimary.copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.delete_loan_warning),
                    fontSize = 14.sp,
                    color = TextLight,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = stringResource(R.string.delete_loan_confirm_hint),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = NavyDark,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = confirmDeleteNameInput,
                    onValueChange = { confirmDeleteNameInput = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .piggyReplayMask()
                        .piggyAutocaptureIgnore()
                        .testTag("delete_loan_confirm_input"),
                    placeholder = { Text(stringResource(R.string.delete_loan_confirm_placeholder)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PinkPrimary,
                        unfocusedBorderColor = NavyDark.copy(alpha = 0.1f)
                    ),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(28.dp))

                val canDelete = confirmDeleteNameInput.trim() == loan.contactName.trim()

                Button(
                    onClick = {
                        viewModel.deleteLoan(loan.id)
                        ToastUtil.show(
                            context,
                            context.getString(R.string.toast_loan_deleted),
                            Toast.LENGTH_SHORT
                        )
                        showDeleteConfirm = false
                        confirmDeleteNameInput = ""
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirm_delete_loan_button"),
                    enabled = canDelete,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF4D4D),
                        disabledContainerColor = Color(0xFFFF4D4D).copy(alpha = 0.3f)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.delete_button),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String,
    maskValue: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Normal,
            color = LoanMutedSlateColor,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = LoanInkColor,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .piggyReplayMask(maskValue)
        )
    }
}

@Composable
private fun LoanTimelineSheetContent(
    loan: Loan,
    accounts: List<Account>,
    remainingAmount: Double,
    payments: List<com.oryno.piggy_ledger.data.LoanPayment>,
    viewModel: PiggyLedgerViewModel,
    appCurrency: String,
    isPrivacyMode: Boolean,
    onBackToDetails: () -> Unit
) {
    val screenContext = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        var showAddPayment by remember { mutableStateOf(false) }

        if (showAddPayment) {
            val currencySymbol = getCurrencySymbol(appCurrency)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showAddPayment = false },
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color(0xFFF1F5F9), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NavyDark)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    stringResource(R.string.add_payment),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = NavyDark
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            var payAmount by remember { mutableStateOf("") }
            var payNote by remember { mutableStateOf("") }
            var selectedPayAccountId by remember(loan.id, loan.accountId) { mutableStateOf(loan.accountId) }
            val parsedAmount = payAmount
                .replace(currencySymbol, "")
                .replace("$", "")
                .trim()
                .toDoubleOrNull() ?: 0.0
            val selectedAccount = remember(accounts, selectedPayAccountId) {
                accounts.find { it.id == selectedPayAccountId }
            }

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = payAmount,
                    onValueChange = { if (it.all { c -> c.isDigit() || c == '.' }) payAmount = it },
                    label = { Text(stringResource(R.string.payment_amount)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .piggyReplayMask()
                        .piggyAutocaptureIgnore()
                        .testTag("payoff_amount_input"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PinkPrimary,
                        unfocusedBorderColor = Color(0xFFE2E8F0)
                    ),
                    leadingIcon = {
                        Text(
                            currencySymbol,
                            fontWeight = FontWeight.Bold,
                            color = NavyDark,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                )

                if (remainingAmount > 0.0001) {
                    val formattedRem = "$currencySymbol${String.format(Locale.US, "%.2f", remainingAmount)}"
                    Surface(
                        onClick = { payAmount = String.format(Locale.US, "%.2f", remainingAmount) },
                        color = PinkPrimary.copy(alpha = 0.09f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PinkPrimary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("payoff_full_remaining_chip")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.payoff_full_remaining_btn, formattedRem),
                                color = PinkPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = payNote,
                    onValueChange = { payNote = it },
                    label = { Text(stringResource(R.string.payment_note)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .piggyReplayMask()
                        .piggyAutocaptureIgnore()
                        .testTag("payoff_note_input"),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PinkPrimary,
                        unfocusedBorderColor = Color(0xFFE2E8F0)
                    )
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.payoff_account_label),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark
                    )
                    LoanAccountSelectorStrip(
                        accounts = accounts,
                        selectedAccountId = selectedPayAccountId,
                        accentColor = PinkPrimary,
                        chipTagPrefix = "payoff_account_chip",
                        onSelect = { selectedPayAccountId = it }
                    )
                }

                if (selectedAccount != null && parsedAmount > 0.0) {
                    val isAddition = loan.type == LoanType.LENT
                    val formattedPay = "$currencySymbol${String.format(Locale.US, "%.2f", parsedAmount)}"
                    val effectText = if (isAddition) {
                        stringResource(R.string.loan_effect_add_fmt, formattedPay, selectedAccount.name)
                    } else {
                        stringResource(R.string.loan_effect_deduct_fmt, formattedPay, selectedAccount.name)
                    }
                    val effectColor = if (isAddition) Color(0xFF059669) else Color(0xFFDC2626)
                    Surface(
                        color = effectColor.copy(alpha = 0.09f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, effectColor.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payoff_balance_effect_pill")
                    ) {
                        Text(
                            text = effectText,
                            color = effectColor,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .piggyReplayMask()
                        )
                    }
                }

                Button(
                    onClick = {
                        if (parsedAmount > 0) {
                            viewModel.addLoanPayment(
                                loanId = loan.id,
                                amount = parsedAmount,
                                note = payNote.takeIf { it.isNotBlank() },
                                accountId = selectedPayAccountId
                            )
                            ToastUtil.show(
                                screenContext,
                                screenContext.getString(R.string.toast_loan_payment_added),
                                Toast.LENGTH_SHORT
                            )
                            showAddPayment = false
                        } else {
                            ToastUtil.show(
                                screenContext,
                                screenContext.getString(R.string.payment_amount_invalid_toast),
                                Toast.LENGTH_SHORT
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirm_payoff_payment_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
                ) {
                    Text(stringResource(R.string.confirm_payment), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBackToDetails,
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color(0xFFF1F5F9), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NavyDark)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        stringResource(R.string.logs_timeline),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = NavyDark
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = { showAddPayment = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PinkPrimary.copy(alpha = 0.12f),
                    contentColor = PinkPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.add_payment), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (payments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.no_payments_yet),
                            color = TextLight,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(payments) { payment ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .border(1.dp, Color(0xFFE2E8F0), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.AttachMoney,
                                        contentDescription = null,
                                        tint = PinkPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPrivacyMode) {
                                            "${getCurrencySymbol(appCurrency)}••••••"
                                        } else {
                                            "${getCurrencySymbol(appCurrency)}${String.format(Locale.US, "%.2f", payment.amount)}"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = NavyDark,
                                        modifier = Modifier.piggyReplayMask()
                                    )
                                    if (!payment.note.isNullOrBlank()) {
                                        Text(
                                            text = payment.note,
                                            fontSize = 13.sp,
                                            color = TextLight,
                                            modifier = Modifier.piggyReplayMask()
                                        )
                                    }
                                    val sdf = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                                    Text(
                                        text = sdf.format(Date(payment.timestamp)),
                                        fontSize = 11.sp,
                                        color = Color(0xFF94A3B8),
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteLoanPayment(payment.id) }) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_chat_delete),
                                        contentDescription = "Delete",
                                        tint = Color(0xFFEF4444),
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

@Composable
private fun LoanAccountSelectorStrip(
    accounts: List<Account>,
    selectedAccountId: String?,
    accentColor: Color,
    chipTagPrefix: String,
    onSelect: (String?) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            val isSelected = selectedAccountId == null
            Surface(
                onClick = { onSelect(null) },
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) accentColor.copy(alpha = 0.12f) else Color.White,
                border = BorderStroke(1.2.dp, if (isSelected) accentColor else Color(0xFFE2E8F0)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${chipTagPrefix}_none")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        tint = if (isSelected) accentColor else TextLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.general_ledger),
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) accentColor else NavyDark,
                        maxLines = 1
                    )
                }
            }
        }
        items(accounts, key = { it.id }) { account ->
            val isSelected = selectedAccountId == account.id
            Surface(
                onClick = { onSelect(account.id) },
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) accentColor.copy(alpha = 0.12f) else Color.White,
                border = BorderStroke(1.2.dp, if (isSelected) accentColor else Color(0xFFE2E8F0)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${chipTagPrefix}_${account.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandLogo(
                        provider = account.provider ?: account.name,
                        accountType = account.type,
                        iconColorHex = account.icon_color,
                        logoUrl = account.logo_url,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = account.name,
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isSelected) accentColor else NavyDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask()
                        )
                        Text(
                            text = "${getCurrencySymbol(account.currency)}${String.format(Locale.US, "%,.0f", account.current_balance)}",
                            fontSize = 10.5.sp,
                            color = TextLight,
                            maxLines = 1,
                            modifier = Modifier.piggyReplayMask()
                        )
                    }
                }
            }
        }
    }
}
