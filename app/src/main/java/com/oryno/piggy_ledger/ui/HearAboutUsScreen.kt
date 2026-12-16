package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary

private data class OptionItem(
    val id: String,
    val title: String,
    val iconRes: Int
)

@Composable
fun HearAboutUsScreen(
    onContinue: (String) -> Unit
) {
    var selectedSource by remember { mutableStateOf<String?>(null) }
    var selectedSourceId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackScreen("hear_about_us")
    }

    val brandName = stringResource(id = R.string.piggy_ledger_brand)
    val fullTitleText = stringResource(id = R.string.how_did_you_hear_about_us, brandName)
    val annotatedTitle = remember(fullTitleText, brandName) {
        buildAnnotatedString {
            val startIndex = fullTitleText.indexOf(brandName)
            if (startIndex != -1) {
                append(fullTitleText.substring(0, startIndex))
                withStyle(style = SpanStyle(color = PinkPrimary)) {
                    append(brandName)
                }
                append(fullTitleText.substring(startIndex + brandName.length))
            } else {
                append(fullTitleText)
            }
        }
    }

    val options = listOf(
        OptionItem("facebook", stringResource(id = R.string.source_facebook), R.drawable.ic_logo_facebook),
        OptionItem("tiktok", stringResource(id = R.string.source_tiktok), R.drawable.ic_logo_tiktok),
        OptionItem("youtube", stringResource(id = R.string.source_youtube), R.drawable.ic_logo_youtube),
        OptionItem("friend_or_family", stringResource(id = R.string.source_friend_or_family), R.drawable.ic_logo_friend),
        OptionItem("creator_or_influencer", stringResource(id = R.string.source_creator_or_influencer), R.drawable.ic_logo_influencer),
        OptionItem("search_engine", stringResource(id = R.string.source_search_engine), R.drawable.ic_logo_search),
        OptionItem("google_play", stringResource(id = R.string.source_google_play), R.drawable.ic_logo_google_play),
        OptionItem("other", stringResource(id = R.string.source_other), R.drawable.ic_logo_other)
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("hear_about_us_screen")
    ) {
        val widthScale = (maxWidth / 380.dp).coerceIn(0.76f, 1.12f)
        val heightScale = (maxHeight / 760.dp).coerceIn(0.70f, 1.08f)
        val scale = minOf(widthScale, heightScale)

        val isSmallWidth = maxWidth < 360.dp
        val isSmallHeight = maxHeight < 680.dp
        val isCompact = isSmallWidth || isSmallHeight
        val isVeryCompact = maxHeight < 580.dp || maxWidth < 330.dp

        val horizontalPadding = when {
            isVeryCompact -> 14.dp
            isSmallWidth -> 16.dp
            else -> 24.dp
        }
        val verticalPadding = when {
            isVeryCompact -> 10.dp
            isSmallHeight -> 12.dp
            else -> 16.dp
        }
        val titleFontSize = (29f * scale).coerceIn(19f, 30f).sp
        val titleLineHeight = (36f * scale).coerceIn(24f, 38f).sp
        val itemSpacing = when {
            isVeryCompact -> 8.dp
            isCompact -> 10.dp
            else -> 12.dp
        }
        val btnHeight = when {
            isVeryCompact -> 48.dp
            isCompact -> 52.dp
            else -> 60.dp
        }
        val btnFontSize = (17f * scale).coerceIn(14f, 18f).sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(if (isVeryCompact) 4.dp else 8.dp))

            Text(
                text = annotatedTitle,
                fontSize = titleFontSize,
                fontWeight = FontWeight.Black,
                color = NavyDark,
                textAlign = TextAlign.Center,
                lineHeight = titleLineHeight,
                modifier = Modifier.testTag("hear_about_us_title")
            )

            Spacer(modifier = Modifier.height(if (isVeryCompact) 10.dp else if (isCompact) 16.dp else 22.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(itemSpacing),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                itemsIndexed(options) { index, item ->
                    HearAboutUsOption(
                        title = item.title,
                        iconRes = item.iconRes,
                        isSelected = selectedSource == item.title,
                        scale = scale,
                        isCompact = isCompact,
                        isVeryCompact = isVeryCompact,
                        onClick = {
                            selectedSource = item.title
                            selectedSourceId = item.id
                            com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent(
                                "hear_about_us_option_selected",
                                mapOf("source_id" to item.id, "position" to index)
                            )
                        },
                        modifier = Modifier.testTag("hear_about_us_option_$index")
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isVeryCompact) 10.dp else if (isCompact) 14.dp else 20.dp))

            Button(
                onClick = {
                    selectedSource?.let { label ->
                        com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent(
                            "hear_about_us_continue_clicked",
                            mapOf("source_id" to (selectedSourceId ?: "unknown"))
                        )
                        onContinue(label)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(btnHeight)
                    .testTag("hear_about_us_continue_button"),
                enabled = selectedSource != null,
                shape = RoundedCornerShape(if (isVeryCompact) 16.dp else 20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NavyDark,
                    disabledContainerColor = Color(0xFFE2E8F0),
                    disabledContentColor = Color(0xFF94A3B8)
                )
            ) {
                Text(
                    text = stringResource(id = R.string.continue_btn),
                    fontSize = btnFontSize,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun HearAboutUsOption(
    title: String,
    iconRes: Int,
    isSelected: Boolean,
    scale: Float = 1f,
    isCompact: Boolean = false,
    isVeryCompact: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val minHeight: Dp = when {
        isVeryCompact -> 52.dp
        isCompact -> 60.dp
        else -> 70.dp
    }
    val iconSize: Dp = when {
        isVeryCompact -> 22.dp
        isCompact -> 24.dp
        else -> 28.dp
    }
    val titleSize: TextUnit = (16f * scale).coerceIn(13f, 16.5f).sp
    val cornerRadius: Dp = if (isVeryCompact) 16.dp else 20.dp
    val hPad: Dp = if (isVeryCompact) 14.dp else if (isCompact) 16.dp else 20.dp
    val vPad: Dp = if (isVeryCompact) 8.dp else if (isCompact) 10.dp else 12.dp

    Card(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = minHeight)
            .border(
                width = if (isSelected) 2.5.dp else 1.5.dp,
                color = if (isSelected) PinkPrimary else Color(0xFFCBD5E1),
                shape = RoundedCornerShape(cornerRadius)
            )
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) PinkPrimary.copy(alpha = 0.05f) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = vPad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                modifier = Modifier.size(iconSize)
            )

            Spacer(modifier = Modifier.width(if (isVeryCompact) 10.dp else 14.dp))

            Text(
                text = title,
                fontSize = titleSize,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = NavyDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            RadioButton(
                selected = isSelected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = PinkPrimary,
                    unselectedColor = Color(0xFFCBD5E1)
                )
            )
        }
    }
}
