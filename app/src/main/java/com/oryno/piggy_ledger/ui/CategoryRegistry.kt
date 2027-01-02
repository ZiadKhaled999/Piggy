package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.CustomCategoryRecord
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight

object CategoryRegistry {

    val customCategoryIconEntries: List<Pair<String, ImageVector>> = listOf(
        "ShoppingCart" to Icons.Default.ShoppingCart,
        "Store" to Icons.Default.Store,
        "ShoppingBag" to Icons.Default.ShoppingBag,
        "LocalOffer" to Icons.Default.LocalOffer,
        "Restaurant" to Icons.Default.Restaurant,
        "LocalCafe" to Icons.Default.LocalCafe,
        "Fastfood" to Icons.Default.Fastfood,
        "Liquor" to Icons.Default.Liquor,
        "BakeryDining" to Icons.Default.BakeryDining,
        "DirectionsCar" to Icons.Default.DirectionsCar,
        "Flight" to Icons.Default.Flight,
        "DirectionsBus" to Icons.Default.DirectionsBus,
        "Train" to Icons.Default.Train,
        "Commute" to Icons.Default.Commute,
        "Movie" to Icons.Default.Movie,
        "SportsEsports" to Icons.Default.SportsEsports,
        "MusicNote" to Icons.Default.MusicNote,
        "Brush" to Icons.Default.Brush,
        "CameraAlt" to Icons.Default.CameraAlt,
        "FitnessCenter" to Icons.Default.FitnessCenter,
        "Favorite" to Icons.Default.Favorite,
        "Spa" to Icons.Default.Spa,
        "MedicalServices" to Icons.Default.MedicalServices,
        "LocalPharmacy" to Icons.Default.LocalPharmacy,
        "Pets" to Icons.Default.Pets,
        "Home" to Icons.Default.Home,
        "Lightbulb" to Icons.Default.Lightbulb,
        "Computer" to Icons.Default.Computer,
        "Smartphone" to Icons.Default.Smartphone,
        "Tv" to Icons.Default.Tv,
        "Wifi" to Icons.Default.Wifi,
        "AccountBalance" to Icons.Default.AccountBalance,
        "CreditCard" to Icons.Default.CreditCard,
        "Work" to Icons.Default.Work,
        "School" to Icons.Default.School,
        "TrendingUp" to Icons.Default.TrendingUp,
        "Payments" to Icons.Default.Payments,
        "Star" to Icons.Default.Star
    )

    private val iconMap: Map<String, ImageVector> = customCategoryIconEntries.toMap()

    fun iconForName(iconName: String?): ImageVector {
        if (iconName.isNullOrBlank()) return Icons.Default.Star
        return iconMap[iconName] ?: Icons.Default.Star
    }

    fun nameForIcon(icon: ImageVector): String {
        return customCategoryIconEntries.firstOrNull { it.second == icon }?.first ?: "Star"
    }

    fun mergeCategories(
        customRecords: List<CustomCategoryRecord>,
        includeTransfer: Boolean = false
    ): List<TransactionCategory> {
        val builtIns = if (includeTransfer) {
            categoriesList
        } else {
            categoriesList.filter { it.key != "cat_transfer" && it.key != "transfer" }
        }
        val customCats = customRecords.map { rec ->
            TransactionCategory(
                key = rec.key,
                customName = rec.name,
                icon = iconForName(rec.iconName)
            )
        }
        return customCats + builtIns
    }

    fun findCategoryItem(
        rawKey: String,
        customRecords: List<CustomCategoryRecord> = emptyList()
    ): TransactionCategory? {
        val cleaned = cleanCategoryKey(rawKey)
        customRecords.firstOrNull {
            it.key.equals(rawKey, ignoreCase = true) ||
                cleanCategoryKey(it.key).equals(cleaned, ignoreCase = true) ||
                it.name.equals(rawKey.trim(), ignoreCase = true)
        }?.let { rec ->
            return TransactionCategory(
                key = rec.key,
                customName = rec.name,
                icon = iconForName(rec.iconName)
            )
        }
        return categoriesList.find {
            it.key.equals(rawKey, ignoreCase = true) ||
                it.key.equals("cat_$cleaned", ignoreCase = true) ||
                cleanCategoryKey(it.key).equals(cleaned, ignoreCase = true)
        }
    }

    fun resolveIcon(
        rawKey: String,
        customRecords: List<CustomCategoryRecord> = emptyList()
    ): ImageVector {
        val cleaned = cleanCategoryKey(rawKey)
        if (cleaned.equals("loans", ignoreCase = true)) return Icons.Default.Payments
        return findCategoryItem(rawKey, customRecords)?.icon ?: Icons.Default.Category
    }
}

@Composable
fun resolveCategoryDisplayNameWithCustom(
    rawKey: String,
    customRecords: List<CustomCategoryRecord>
): String {
    val customMatch = CategoryRegistry.findCategoryItem(rawKey, customRecords)
    if (customMatch?.customName != null) {
        return customMatch.customName
    }
    return resolveCategoryDisplayName(rawKey)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionCategoryPickerSheet(
    currentCategoryKey: String,
    customCategories: List<CustomCategoryRecord>,
    onCategorySelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val allChoices = remember(customCategories) {
        CategoryRegistry.mergeCategories(customCategories, includeTransfer = true)
    }
    val cleanedCurrent = cleanCategoryKey(currentCategoryKey)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFFE2E8F0)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.change_category_title),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = NavyDark
                    )
                    Text(
                        text = stringResource(R.string.change_category_subtitle),
                        fontSize = 12.sp,
                        color = TextLight
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = Color(0xFF64748B)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                items(allChoices, key = { it.key }) { cat ->
                    val isSelected = cleanCategoryKey(cat.key).equals(cleanedCurrent, ignoreCase = true)
                    val label = resolveCategoryDisplayNameWithCustom(cat.key, customCategories)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 76.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onCategorySelected(cat.key)
                                onDismiss()
                            }
                            .testTag("pick_tx_category_${cat.key}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) PinkPrimary.copy(alpha = 0.08f) else Color(0xFFF8FAFC),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) PinkPrimary else Color(0xFFE2E8F0)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) PinkPrimary else Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = label,
                                    tint = if (isSelected) Color.White else NavyDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) PinkPrimary else NavyDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
