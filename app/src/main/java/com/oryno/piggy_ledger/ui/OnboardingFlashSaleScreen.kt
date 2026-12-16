package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight

@Composable
fun OnboardingFlashSaleScreen(
    titleFontSize: androidx.compose.ui.unit.TextUnit,
    subtitleFontSize: androidx.compose.ui.unit.TextUnit,
    titleLineHeight: androidx.compose.ui.unit.TextUnit,
    subtitleLineHeight: androidx.compose.ui.unit.TextUnit,
    isSmallScreen: Boolean
) {
    var selectedPlan by remember { mutableStateOf("annual") }

    LaunchedEffect(Unit) {
        com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackScreen("onboarding_flash_sale")
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val widthScale = (maxWidth / 380.dp).coerceIn(0.76f, 1.1f)
        val compact = isSmallScreen || maxWidth < 360.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (compact) 12.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(if (compact) 8.dp else 16.dp))

            Text(
                text = stringResource(R.string.onboarding_flash_sale_title),
                fontSize = titleFontSize,
                fontWeight = FontWeight.ExtraBold,
                color = NavyDark,
                textAlign = TextAlign.Center,
                lineHeight = titleLineHeight
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.onboarding_flash_sale_subtitle),
                fontSize = subtitleFontSize,
                color = TextLight,
                textAlign = TextAlign.Center,
                lineHeight = subtitleLineHeight,
                modifier = Modifier.padding(horizontal = if (compact) 6.dp else 12.dp)
            )

            Spacer(modifier = Modifier.height(if (compact) 16.dp else 28.dp))

            // Large -50% Text
            Text(
                text = stringResource(R.string.onboarding_flash_sale_discount),
                fontSize = (60f * widthScale).coerceIn(38f, 64f).sp,
                fontWeight = FontWeight.Black,
                color = PinkPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(if (compact) 14.dp else 28.dp))

            // Don't Miss It Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(text = "🌿", fontSize = (22f * widthScale).coerceIn(18f, 24f).sp)
                Spacer(modifier = Modifier.width(if (compact) 8.dp else 12.dp))
                Text(
                    text = stringResource(R.string.onboarding_flash_sale_expires),
                    fontSize = (26f * widthScale).coerceIn(19f, 28f).sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.width(if (compact) 8.dp else 12.dp))
                Text(text = "🌿", fontSize = (22f * widthScale).coerceIn(18f, 24f).sp)
            }

            Spacer(modifier = Modifier.height(if (compact) 20.dp else 36.dp))

            SubscriptionCard(
                title = stringResource(R.string.onboarding_flash_sale_annual),
                description = stringResource(
                    R.string.onboarding_flash_sale_annual_desc,
                    stringResource(R.string.piggy_ledger_brand)
                ),
                newPrice = "$49.99",
                oldPrice = "$99.99",
                isSelected = selectedPlan == "annual",
                scale = widthScale,
                compact = compact,
                onClick = {
                    selectedPlan = "annual"
                    com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent(
                        "onboarding_flash_sale_plan_selected",
                        mapOf("plan" to "annual")
                    )
                }
            )

            Spacer(modifier = Modifier.height(if (compact) 8.dp else 12.dp))

            SubscriptionCard(
                title = stringResource(R.string.onboarding_flash_sale_monthly),
                description = stringResource(R.string.onboarding_flash_sale_monthly_desc),
                newPrice = "$4.99",
                oldPrice = "$9.99",
                isSelected = selectedPlan == "monthly",
                scale = widthScale,
                compact = compact,
                onClick = {
                    selectedPlan = "monthly"
                    com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent(
                        "onboarding_flash_sale_plan_selected",
                        mapOf("plan" to "monthly")
                    )
                }
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SubscriptionCard(
    title: String,
    description: String,
    newPrice: String,
    oldPrice: String,
    isSelected: Boolean,
    scale: Float = 1f,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val backgroundColor = if (isSelected) NavyDark else Color(0xFFF8FAFC)
    val borderColor = if (isSelected) NavyDark else Color(0xFFE2E8F0)
    val titleColor = if (isSelected) Color.White else NavyDark
    val descColor = if (isSelected) Color(0xFF94A3B8) else TextLight
    val newPriceColor = if (isSelected) Color.White else NavyDark
    val oldPriceColor = if (isSelected) Color(0xFF94A3B8) else TextLight

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .border(2.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(if (compact) 12.dp else 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = (17.5f * scale).coerceIn(14.5f, 18f).sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = description,
                    fontSize = (13f * scale).coerceIn(11f, 13.5f).sp,
                    color = descColor,
                    lineHeight = (17f * scale).coerceIn(14f, 18f).sp
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = newPrice,
                    fontSize = (19.5f * scale).coerceIn(16f, 20f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = newPriceColor
                )
                Text(
                    text = oldPrice,
                    fontSize = (13.5f * scale).coerceIn(11.5f, 14f).sp,
                    fontWeight = FontWeight.Bold,
                    color = oldPriceColor,
                    textDecoration = TextDecoration.LineThrough
                )
            }
        }
    }
}
