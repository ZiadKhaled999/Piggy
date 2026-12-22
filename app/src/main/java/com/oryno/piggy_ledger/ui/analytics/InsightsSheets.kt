package com.oryno.piggy_ledger.ui.analytics

import com.oryno.piggy_ledger.ui.responsiveTitleSize

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.ui.BrandLogo
import com.oryno.piggy_ledger.ui.TransactionCategory
import com.oryno.piggy_ledger.ui.categoriesList
import com.oryno.piggy_ledger.ui.cleanCategoryKey
import com.oryno.piggy_ledger.ui.resolveCategoryDisplayName
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesBreakdownSheet(
    categories: List<CategoryBreakdownItem>,
    totalSpent: Double,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    categoryLimits: Map<String, Double>,
    onCategoryClick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .testTag("insights_categories_modal"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(InsightsPalette.PillBg)
                        .testTag("insights_categories_close")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = InsightsPalette.PrimaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.insights_categories_title),
                    color = InsightsPalette.PrimaryText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            CategoriesHalfCircleArc(
                categories = categories,
                totalSpent = totalSpent,
                currencySymbol = currencySymbol,
                isPrivacyMode = isPrivacyMode
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (categories.isEmpty()) {
                Text(
                    text = stringResource(R.string.insights_no_spending_period),
                    color = InsightsPalette.SecondaryText,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    categories.forEach { cat ->
                        val limit = categoryLimits[cat.key]
                        CategoryBreakdownRow(
                            item = cat,
                            currencySymbol = currencySymbol,
                            isPrivacyMode = isPrivacyMode,
                            budgetLimit = limit,
                            onClick = { onCategoryClick(cat.key) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun CategoryBreakdownRow(
    item: CategoryBreakdownItem,
    currencySymbol: String,
    isPrivacyMode: Boolean,
    budgetLimit: Double? = null,
    onClick: () -> Unit
) {
    val displayName = resolveCategoryDisplayName(item.rawKey)
    val pctInt = item.percentage.roundToInt().coerceIn(0, 100)
    val formattedAmt = if (isPrivacyMode) {
        "••••"
    } else {
        String.format(Locale.getDefault(), "%,.2f", item.amount)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(item.color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = displayName,
                tint = item.color,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayName,
                color = InsightsPalette.PrimaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.insights_pct_of_spending, pctInt),
                    color = InsightsPalette.SecondaryText,
                    fontSize = 12.5.sp,
                    maxLines = 1
                )
                if (budgetLimit != null && budgetLimit > 0.0) {
                    val over = item.amount > budgetLimit
                    Text(
                        text = "• ${currencySymbol}${String.format(Locale.getDefault(), "%,.0f", budgetLimit)}",
                        color = if (over) InsightsPalette.TrendRed else InsightsPalette.TrendGreen,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.piggyReplayMask()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = InsightsPalette.CurrencyMuted, fontWeight = FontWeight.SemiBold)) {
                    append(currencySymbol)
                }
                withStyle(SpanStyle(color = InsightsPalette.PrimaryText, fontWeight = FontWeight.Bold)) {
                    append(formattedAmt)
                }
            },
            fontSize = 15.sp,
            maxLines = 1,
            modifier = Modifier.piggyReplayMask()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSelectorSheet(
    accounts: List<Account>,
    selectedAccountId: String?,
    onSelectAccount: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            val switchAccountSheetTitle = stringResource(R.string.switch_account)
            Text(
                text = switchAccountSheetTitle,
                fontSize = responsiveTitleSize(19f, switchAccountSheetTitle),
                fontWeight = FontWeight.Bold,
                color = InsightsPalette.PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(14.dp))

            val allSelected = selectedAccountId == null
            Surface(
                onClick = {
                    onSelectAccount(null)
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                color = if (allSelected) Color(0xFFF3F4F6) else Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(InsightsPalette.PillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalanceWallet,
                            contentDescription = null,
                            tint = InsightsPalette.PrimaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.all_accounts),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = InsightsPalette.PrimaryText
                        )
                        Text(
                            text = stringResource(R.string.all_accounts_sub),
                            fontSize = 12.sp,
                            color = InsightsPalette.SecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (allSelected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = InsightsPalette.PrimaryText)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            accounts.forEach { acc ->
                val isSel = selectedAccountId == acc.id
                Surface(
                    onClick = {
                        onSelectAccount(acc.id)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSel) Color(0xFFF3F4F6) else Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrandLogo(
                            provider = acc.provider ?: acc.name,
                            accountType = acc.type,
                            iconColorHex = acc.icon_color,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            logoUrl = acc.logo_url
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = acc.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = InsightsPalette.PrimaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.piggyReplayMask()
                            )
                            Text(
                                text = "${acc.type.name} • ${acc.currency}",
                                fontSize = 12.sp,
                                color = InsightsPalette.SecondaryText
                            )
                        }
                        if (isSel) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = InsightsPalette.PrimaryText)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodModeSheet(
    selectedMode: InsightsPeriodMode,
    onSelectMode: (InsightsPeriodMode) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            val selectPeriodSheetTitle = stringResource(R.string.analytics_select_period)
            Text(
                text = selectPeriodSheetTitle,
                fontSize = responsiveTitleSize(19f, selectPeriodSheetTitle),
                fontWeight = FontWeight.Bold,
                color = InsightsPalette.PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(12.dp))
            InsightsPeriodMode.entries.forEach { mode ->
                val isSelected = mode == selectedMode
                Surface(
                    onClick = {
                        onSelectMode(mode)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) Color(0xFFF3F4F6) else Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 15.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(mode.labelRes),
                            fontSize = 16.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = InsightsPalette.PrimaryText
                        )
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = InsightsPalette.PrimaryText)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditMonthlyBudgetSheet(
    currentBudget: Double,
    currencySymbol: String,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var budgetText by remember(currentBudget) {
        mutableStateOf(if (currentBudget > 0) currentBudget.toLong().toString() else "")
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val updateBudgetSheetTitle = stringResource(R.string.update_budget)
            Text(
                text = updateBudgetSheetTitle,
                fontSize = responsiveTitleSize(19f, updateBudgetSheetTitle),
                fontWeight = FontWeight.Bold,
                color = InsightsPalette.PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            OutlinedTextField(
                value = budgetText,
                onValueChange = { budgetText = it },
                label = { Text("${stringResource(R.string.budget_amount)} ($currencySymbol)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .piggyReplayMask()
                    .piggyAutocaptureIgnore()
            )
            Button(
                onClick = {
                    val parsed = budgetText.replace(",", "").trim().toDoubleOrNull()
                    if (parsed != null && parsed >= 0.0) {
                        onSave(parsed)
                    }
                    onDismiss()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = InsightsPalette.BarFill, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(stringResource(R.string.save), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryLimitEditorSheet(
    initialCategoryKey: String?,
    categoryLimits: Map<String, Double>,
    currencySymbol: String,
    onSaveLimit: (String, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val editableCategories = remember {
        categoriesList.filter { it.key != "transfer" && it.key != "cat_transfer" }
    }
    var selectedCat by remember(initialCategoryKey) {
        val matched = initialCategoryKey?.let { key ->
            val clean = cleanCategoryKey(key)
            editableCategories.find { cleanCategoryKey(it.key).equals(clean, ignoreCase = true) }
        }
        mutableStateOf<TransactionCategory>(matched ?: editableCategories.first())
    }
    val cleanedKey = cleanCategoryKey(selectedCat.key).lowercase(Locale.ROOT)
    var limitInput by remember(cleanedKey, categoryLimits) {
        val existing = categoryLimits[cleanedKey] ?: 0.0
        mutableStateOf(if (existing > 0) existing.toLong().toString() else "")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val setSpendLimitSheetTitle = stringResource(R.string.set_spend_limit)
            Text(
                text = setSpendLimitSheetTitle,
                fontSize = responsiveTitleSize(19f, setSpendLimitSheetTitle),
                fontWeight = FontWeight.Bold,
                color = InsightsPalette.PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Selectable chips across ALL editable categories (grouped cleanly into rows of 3)
            editableCategories.chunked(3).forEach { rowCats ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowCats.forEach { cat ->
                        val isSel = cat.key == selectedCat.key
                        Surface(
                            onClick = { selectedCat = cat },
                            shape = CircleShape,
                            color = if (isSel) InsightsPalette.BarFill else InsightsPalette.BarTrack,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = resolveCategoryDisplayName(cat.key),
                                    color = if (isSel) Color.White else InsightsPalette.PrimaryText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    repeat(3 - rowCats.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            Text(
                text = resolveCategoryDisplayName(selectedCat.key),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = PinkPrimary
            )

            OutlinedTextField(
                value = limitInput,
                onValueChange = { limitInput = it },
                label = { Text("${stringResource(R.string.limit_amount)} ($currencySymbol)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .piggyReplayMask()
                    .piggyAutocaptureIgnore()
            )

            Button(
                onClick = {
                    val parsed = limitInput.replace(",", "").trim().toDoubleOrNull() ?: 0.0
                    onSaveLimit(cleanedKey, parsed.coerceAtLeast(0.0))
                    onDismiss()
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = InsightsPalette.BarFill, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(stringResource(R.string.save), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
