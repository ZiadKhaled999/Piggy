@file:OptIn(ExperimentalMaterial3Api::class)

package com.oryno.piggy_ledger.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ai.UiBlock
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.ui.responsiveTextSize
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import java.util.Locale

private val SubCardBg = Color(0xFFFFFFFF)
private val SubCardBorder = Color(0xFFE6E2DC)
private val SubHeaderBg = Color(0xFFFAF9F6)

/**
 * Renders Subscription Cards inside AI Chat, faithful to SubscriptionsScreen.kt's SubscriptionCardItem,
 * complete with status filter chips, due badges, brand logos, linked wallet pills, and detail sheet.
 */
@Composable
fun SubscriptionCardsBlockView(block: UiBlock.SubscriptionCardsBlock) {
    var activeFilter by remember(block) {
        mutableStateOf(block.initialStatusFilter.ifBlank { "ALL" })
    }
    var selectedSub by remember(block) {
        mutableStateOf<UiBlock.SubscriptionCardsBlock.SubscriptionCardData?>(null)
    }

    val statusBucketsCount = listOf(block.activeCount, block.pausedCount, block.archivedCount).count { it > 0 }
    val visibleItems = remember(block.items, activeFilter) {
        when (activeFilter) {
            "ACTIVE" -> block.items.filter { it.status.equals("ACTIVE", ignoreCase = true) }
            "PAUSED" -> block.items.filter { it.status.equals("PAUSED", ignoreCase = true) }
            "ARCHIVED" -> block.items.filter { it.status.equals("ARCHIVED", ignoreCase = true) }
            else -> block.items
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SubCardBg,
        border = BorderStroke(1.dp, SubCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ai_subscription_cards_block")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header Summary Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(PinkPrimary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Subscriptions,
                            contentDescription = null,
                            tint = PinkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = block.title.ifBlank { stringResource(R.string.ai_sub_cards_title) },
                        color = NavyDark,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (block.items.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = PinkPrimary.copy(alpha = 0.10f)
                    ) {
                        Text(
                            text = stringResource(R.string.ai_sub_monthly_total, block.monthlyTotalFormatted),
                            color = PinkPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                .piggyReplayMask()
                        )
                    }
                }
            }

            // Status Filter Chips (when multiple statuses exist)
            if (statusBucketsCount > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                val filters = buildList {
                    add("ALL" to "${stringResource(R.string.ai_loans_filter_all)} (${block.items.size})")
                    if (block.activeCount > 0) add("ACTIVE" to "${stringResource(R.string.sub_tab_active)} (${block.activeCount})")
                    if (block.pausedCount > 0) add("PAUSED" to "${stringResource(R.string.sub_tab_paused)} (${block.pausedCount})")
                    if (block.archivedCount > 0) add("ARCHIVED" to "${stringResource(R.string.sub_tab_archived)} (${block.archivedCount})")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filters.forEach { (key, label) ->
                        val isSelected = activeFilter == key
                        Surface(
                            onClick = { activeFilter = key },
                            shape = RoundedCornerShape(999.dp),
                            color = if (isSelected) NavyDark else SubHeaderBg,
                            border = if (isSelected) null else BorderStroke(1.dp, SubCardBorder),
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) Color.White else NavyDark,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (visibleItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.ai_sub_empty),
                        color = TextLight,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleItems.forEach { item ->
                        AiSubscriptionCardItem(
                            item = item,
                            onClick = { selectedSub = item }
                        )
                    }
                }
            }
        }
    }

    selectedSub?.let { sub ->
        ModalBottomSheet(
            onDismissRequest = { selectedSub = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SubCardBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        SubscriptionLogoAvatar(name = sub.name, logoUrl = sub.logoUrl, sizeDp = 46)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = sub.name,
                                color = NavyDark,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${sub.billingCycle.lowercase(Locale.getDefault()).replaceFirstChar { it.uppercase() }} • ${cleanSubCategory(sub.category)}",
                                color = TextLight,
                                fontSize = 12.sp
                            )
                        }
                    }
                    IconButton(
                        onClick = { selectedSub = null },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = TextLight
                        )
                    }
                }

                HorizontalDivider(color = SubCardBorder)

                SubDetailRow(stringResource(R.string.ai_table_col_amount), sub.amountFormatted, maskValue = true)
                SubDetailRow(stringResource(R.string.ai_sub_monthly_equiv), sub.monthlyEquivFormatted, maskValue = true)
                SubDetailRow(stringResource(R.string.ai_sub_billing_cycle), sub.billingCycle)
                SubDetailRow(stringResource(R.string.ai_sub_next_renewal), sub.renewalDateLabel)
                SubDetailRow(
                    label = stringResource(R.string.ai_sub_linked_wallet),
                    value = sub.linkedAccountName ?: stringResource(R.string.sub_no_wallet_linked),
                    valueColor = if (sub.linkedAccountName != null) NavyDark else Color(0xFFDC2626),
                    maskValue = sub.linkedAccountName != null
                )
                SubDetailRow(
                    label = stringResource(R.string.ai_sub_auto_debit),
                    value = if (sub.autoDebit) stringResource(R.string.ai_sub_auto_debit) else stringResource(R.string.ai_sub_manual)
                )
                SubDetailRow(
                    label = stringResource(R.string.ai_table_col_category),
                    value = stringResource(R.string.sub_lifetime_spent, sub.totalSpentFormatted, sub.totalPaidCount),
                    maskValue = true
                )
            }
        }
    }
}

@Composable
private fun AiSubscriptionCardItem(
    item: UiBlock.SubscriptionCardsBlock.SubscriptionCardData,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .testTag("ai_subscription_card_${item.id}"),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Top status/due pill matching SubscriptionsScreen
            val statusUpper = item.status.uppercase(Locale.US)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    statusUpper == "ARCHIVED" -> {
                        Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFF1F5F9)) {
                            Text(
                                text = stringResource(R.string.sub_tab_archived),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextLight,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    statusUpper == "PAUSED" -> {
                        Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFFEF3C7)) {
                            Text(
                                text = stringResource(R.string.sub_tab_paused),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFB45309),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    item.hasFreeTrial && item.diffDays >= 0 -> {
                        Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFEDE9FE)) {
                            Text(
                                text = stringResource(R.string.sub_trial_days_left, item.diffDays),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF6D28D9),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    else -> {
                        val (badgeText, badgeColor, badgeBg) = when {
                            item.diffDays < 0 -> Triple(stringResource(R.string.sub_overdue), Color(0xFFDC2626), Color(0xFFFEF2F2))
                            item.diffDays == 0 -> Triple(stringResource(R.string.sub_due_today), Color(0xFFDC2626), Color(0xFFFEF2F2))
                            item.diffDays == 1 -> Triple(stringResource(R.string.sub_due_tomorrow), Color(0xFFD97706), Color(0xFFFFFBEB))
                            item.diffDays in 2..5 -> Triple(stringResource(R.string.sub_due_in_days, item.diffDays), Color(0xFF2563EB), Color(0xFFEFF6FF))
                            else -> Triple(item.renewalDateLabel, TextLight, Color(0xFFF1F5F9))
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                            Text(
                                text = badgeText,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (item.autoDebit) {
                    Text(
                        text = stringResource(R.string.ai_sub_auto_debit),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF059E63)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Brand Logo + Name + Amount
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SubscriptionLogoAvatar(name = item.name, logoUrl = item.logoUrl, sizeDp = 44)
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = item.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${item.billingCycle.lowercase(Locale.getDefault()).replaceFirstChar { it.uppercase() }} • ${cleanSubCategory(item.category)}",
                        fontSize = 11.5.sp,
                        color = TextLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = item.amountFormatted,
                        fontSize = responsiveTextSize(baseSp = 15f, text = item.amountFormatted, minSp = 12f),
                        fontWeight = FontWeight.Black,
                        color = NavyDark,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.piggyReplayMask()
                    )
                    Text(
                        text = stringResource(R.string.ai_sub_per_mo_short),
                        fontSize = 10.5.sp,
                        color = TextLight,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color(0xFFF1F5F9))
            Spacer(modifier = Modifier.height(8.dp))

            // Linked Wallet & Renewal / Lifetime Spent
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val hasWallet = !item.linkedAccountName.isNullOrBlank()
                Surface(
                    modifier = Modifier.weight(1f, fill = false),
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasWallet) Color(0xFFF8FAFC) else Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, if (hasWallet) Color(0xFFE2E8F0) else Color(0xFFFECACA))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (hasWallet) Icons.Default.AccountBalanceWallet else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (hasWallet) NavyDark else Color(0xFFDC2626),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = item.linkedAccountName ?: stringResource(R.string.sub_no_wallet_linked),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasWallet) NavyDark else Color(0xFFDC2626),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask(hasWallet)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = if (statusUpper == "ARCHIVED") {
                        stringResource(R.string.sub_lifetime_spent, item.totalSpentFormatted, item.totalPaidCount)
                    } else {
                        item.renewalDateLabel
                    },
                    fontSize = 11.sp,
                    color = TextLight,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.piggyReplayMask(statusUpper == "ARCHIVED")
                )
            }
        }
    }
}

@Composable
private fun SubscriptionLogoAvatar(
    name: String,
    logoUrl: String?,
    sizeDp: Int
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Color(0xFFF1F5F9)),
        contentAlignment = Alignment.Center
    ) {
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(logoUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size((sizeDp - 10).dp)
                    .clip(RoundedCornerShape(9.dp))
            )
        } else {
            Text(
                text = name.take(1).uppercase(Locale.getDefault()),
                fontWeight = FontWeight.Black,
                color = PinkPrimary,
                fontSize = (sizeDp / 2.4f).sp
            )
        }
    }
}

@Composable
private fun SubDetailRow(
    label: String,
    value: String,
    valueColor: Color = NavyDark,
    maskValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextLight,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.piggyReplayMask(maskValue)
        )
    }
}

private fun cleanSubCategory(raw: String): String {
    return raw.replace("cat_", "").replace("_", " ").trim()
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
}
