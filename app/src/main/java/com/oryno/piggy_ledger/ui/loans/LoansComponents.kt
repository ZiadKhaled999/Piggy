package com.oryno.piggy_ledger.ui.loans

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanType
import com.oryno.piggy_ledger.ui.getCurrencySymbol
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
internal fun LoanSummaryCardsSection(
    owedToMe: Double,
    iOwe: Double,
    netLedger: Double,
    isPrivacyMode: Boolean
) {
    val owedStr = if (isPrivacyMode) "••••" else owedToMe.roundToLong().toString()
    val iOweStr = if (isPrivacyMode) "••••" else iOwe.roundToLong().toString()
    val netRounded = netLedger.roundToLong()
    val netStr = when {
        isPrivacyMode -> "••••"
        netRounded > 0L -> "+$netRounded"
        netRounded < 0L -> "-${abs(netRounded)}"
        else -> "0"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, LoanBorderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryMetricCard(
                label = stringResource(R.string.owed_to_me),
                value = owedStr,
                labelColor = LoanCoralColor,
                valueColor = LoanInkColor,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricCard(
                label = stringResource(R.string.i_owe),
                value = iOweStr,
                labelColor = LoanInkColor,
                valueColor = LoanInkColor,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricCard(
                label = stringResource(R.string.net_ledger),
                value = netStr,
                labelColor = LoanMutedSlateColor,
                valueColor = if (netLedger >= 0.0) LoanCoralColor else LoanInkColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SummaryMetricCard(
    label: String,
    value: String,
    labelColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.defaultMinSize(minHeight = 82.dp),
        color = Color.White,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, LoanBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label.uppercase(Locale.getDefault()),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.piggyReplayMask()
            )
        }
    }
}

@Composable
internal fun LoansSearchAndAddBar(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    placeholderText: String,
    searchTestTag: String,
    addButtonTestTag: String,
    onAddClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (isFocused) Color(0xFFF9FAFB) else Color.Transparent)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = LoanSlateTextColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = placeholderText,
                            color = LoanSlateTextColor,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = LoanInkColor
                        ),
                        cursorBrush = SolidColor(LoanCoralColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore()
                            .testTag(searchTestTag)
                            .onFocusChanged { isFocused = it.isFocused }
                    )
                }
            }
        }

        Button(
            onClick = onAddClick,
            modifier = Modifier
                .height(48.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(18.dp),
                    ambientColor = LoanCoralColor.copy(alpha = 0.35f),
                    spotColor = LoanCoralColor.copy(alpha = 0.35f)
                )
                .testTag(addButtonTestTag),
            colors = ButtonDefaults.buttonColors(
                containerColor = LoanCoralColor,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.add_record),
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun LoansFilterTabs(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    val responsive = com.oryno.piggy_ledger.ui.rememberResponsiveSpec()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val tabs = listOf(
            stringResource(R.string.active_tab),
            stringResource(R.string.paid_off_tab),
            stringResource(R.string.show_all_tab)
        )
        tabs.forEachIndexed { idx, label ->
            val isSelected = selectedTab == idx
            Surface(
                onClick = { onTabSelected(idx) },
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) Color.White else Color.Transparent,
                shadowElevation = if (isSelected) 2.dp else 0.dp,
                border = if (isSelected) BorderStroke(1.dp, Color(0xFFF3F4F6)) else null
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        fontSize = responsive.sp(12.5f, min = 10f),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isSelected) LoanInkColor else LoanSlateTextColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun LoanDrillDownCard(
    loan: Loan,
    index: Int,
    remainingAmount: Double,
    appCurrency: String,
    isPrivacyMode: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    var visible by remember(loan.id) { mutableStateOf(false) }
    LaunchedEffect(loan.id) {
        delay((index.coerceAtMost(8) * 55).toLong())
        visible = true
    }

    val isOwed = loan.type == LoanType.LENT
    val isPaid = loan.isPaidOff
    val prefix = if (isOwed) "+" else "-"
    val currencySymbol = getCurrencySymbol(appCurrency)
    val displayAmount = if (isPaid) loan.amount else remainingAmount
    val amountText = if (isPrivacyMode) {
        "$prefix $currencySymbol••••"
    } else {
        "$prefix $currencySymbol${String.format(Locale.US, "%.2f", displayAmount)}"
    }

    val formattedDate = remember(loan.deadline) {
        loan.deadline?.let {
            try {
                SimpleDateFormat("MMM dd", Locale.getDefault()).format(Date(it))
            } catch (_: Exception) {
                ""
            }
        }.orEmpty()
    }
    val dateSubtitle = if (formattedDate.isNotBlank()) {
        stringResource(R.string.due_date, formattedDate)
    } else {
        stringResource(R.string.open_ended)
    }

    val accentColor = if (isOwed) LoanCoralColor else LoanInkColor
    val badgeBg = if (isOwed) Color(0xFFFFF1F2) else Color(0xFFF3F4F6)
    val cardBg = if (isPaid) Color(0xFFF9FAFB).copy(alpha = 0.75f) else Color.White

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(
            animationSpec = tween(320, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
        ) + slideInVertically(
            initialOffsetY = { it / 4 },
            animationSpec = tween(320, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .clickable(onClick = onClick),
            color = cardBg,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color(0xFFF1F5F9)),
            shadowElevation = if (isPaid) 0.dp else 1.5.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_nav_loans),
                            contentDescription = null,
                            tint = if (isPaid) Color(0xFF9CA3AF) else accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = loan.note.ifBlank { loan.contactName },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isPaid) LoanSlateTextColor else LoanInkColor,
                            textDecoration = if (isPaid) TextDecoration.LineThrough else null,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask()
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dateSubtitle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = LoanSlateTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = amountText,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isPaid) accentColor.copy(alpha = 0.65f) else accentColor,
                            textDecoration = if (isPaid) TextDecoration.LineThrough else null,
                            maxLines = 1,
                            modifier = Modifier.piggyReplayMask()
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when {
                                isPaid -> stringResource(R.string.paid_off_tab).uppercase(Locale.getDefault())
                                isOwed -> stringResource(R.string.owed_to_me).uppercase(Locale.getDefault())
                                else -> stringResource(R.string.i_owe).uppercase(Locale.getDefault())
                            },
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            color = when {
                                isPaid -> Color(0xFF9CA3AF)
                                isOwed -> LoanCoralColor
                                else -> LoanSlateTextColor
                            },
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.details_badge),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp,
                        color = if (isPaid) Color(0xFF9CA3AF) else LoanCoralColor
                    )
                }
            }
        }
    }
}

@Composable
internal fun LoansEmptyStateCard(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color(0xFFF8FAFC).copy(alpha = 0.7f),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, LoanBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 44.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(Color.White, CircleShape)
                    .border(1.dp, LoanBorderColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.HelpOutline,
                    contentDescription = null,
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.no_records_found),
                fontWeight = FontWeight.Bold,
                color = Color(0xFF334155),
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.log_lent_borrowed_desc),
                color = LoanSlateTextColor,
                textAlign = TextAlign.Center,
                fontSize = 12.5.sp
            )
        }
    }
}
