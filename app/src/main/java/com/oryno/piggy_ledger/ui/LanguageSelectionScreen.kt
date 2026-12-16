package com.oryno.piggy_ledger.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight

@Composable
fun LanguageSelectionScreen(
    onLanguageSelected: () -> Unit,
    onAlreadyHaveAccount: () -> Unit
) {
    var selectedLanguage by remember { mutableStateOf<String?>("ar-EG") }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackScreen("language_selection")
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("language_selection_screen")
    ) {
        val widthScale = (maxWidth / 380.dp).coerceIn(0.76f, 1.12f)
        val heightScale = (maxHeight / 760.dp).coerceIn(0.70f, 1.08f)
        val scale = minOf(widthScale, heightScale)

        val isSmallWidth = maxWidth < 360.dp
        val isSmallHeight = maxHeight < 680.dp
        val isVeryCompact = maxHeight < 580.dp || maxWidth < 330.dp

        val horizontalPadding = when {
            isVeryCompact -> 14.dp
            isSmallWidth -> 16.dp
            else -> 24.dp
        }
        val titleFontSize = (30f * scale).coerceIn(20f, 32f).sp
        val titleLineHeight = (36f * scale).coerceIn(25f, 38f).sp
        val descFontSize = (15f * scale).coerceIn(12f, 16f).sp
        val descLineHeight = (21f * scale).coerceIn(16f, 24f).sp
        val topSpacerHeight = when {
            isVeryCompact -> 6.dp
            isSmallHeight -> 14.dp
            else -> 36.dp
        }
        val middleSpacerHeight = when {
            isVeryCompact -> 14.dp
            isSmallHeight -> 20.dp
            else -> 40.dp
        }
        val optionSpacing = when {
            isVeryCompact -> 8.dp
            isSmallHeight || isSmallWidth -> 10.dp
            else -> 14.dp
        }

        val btnHeight = when {
            isVeryCompact -> 48.dp
            isSmallHeight || isSmallWidth -> 52.dp
            else -> 60.dp
        }
        val btnFontSize = (17f * scale).coerceIn(13.5f, 18f).sp
        val secondaryBtnFontSize = (15f * scale).coerceIn(12.5f, 16f).sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = horizontalPadding)
                    .padding(top = if (isVeryCompact) 8.dp else if (isSmallHeight) 14.dp else 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(topSpacerHeight))

                Text(
                    text = stringResource(id = R.string.select_language),
                    fontSize = titleFontSize,
                    lineHeight = titleLineHeight,
                    fontWeight = FontWeight.Black,
                    color = NavyDark,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("language_title")
                )

                Spacer(modifier = Modifier.height(if (isVeryCompact) 6.dp else 10.dp))

                Text(
                    text = stringResource(id = R.string.choose_language_desc),
                    fontSize = descFontSize,
                    color = TextLight,
                    textAlign = TextAlign.Center,
                    lineHeight = descLineHeight,
                    modifier = Modifier.padding(horizontal = if (isSmallWidth) 6.dp else 14.dp)
                )

                Spacer(modifier = Modifier.height(middleSpacerHeight))

                LanguageOption(
                    title = stringResource(id = R.string.english),
                    subtitle = stringResource(id = R.string.united_states),
                    flagResId = R.drawable.ic_flag_us,
                    isSelected = selectedLanguage == "en",
                    scale = scale,
                    isCompact = isSmallHeight || isSmallWidth,
                    isVeryCompact = isVeryCompact,
                    onClick = {
                        selectedLanguage = "en"
                        com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent("language_option_selected", mapOf("language" to "en"))
                    },
                    modifier = Modifier.testTag("language_option_en")
                )

                Spacer(modifier = Modifier.height(optionSpacing))

                LanguageOption(
                    title = stringResource(id = R.string.arabic),
                    subtitle = stringResource(id = R.string.saudi_arabia),
                    flagResId = R.drawable.ic_flag_sa,
                    isSelected = selectedLanguage == "ar",
                    scale = scale,
                    isCompact = isSmallHeight || isSmallWidth,
                    isVeryCompact = isVeryCompact,
                    onClick = {
                        selectedLanguage = "ar"
                        com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent("language_option_selected", mapOf("language" to "ar"))
                    },
                    modifier = Modifier.testTag("language_option_ar")
                )

                Spacer(modifier = Modifier.height(optionSpacing))

                LanguageOption(
                    title = stringResource(id = R.string.egyptian),
                    subtitle = stringResource(id = R.string.egypt),
                    flagResId = R.drawable.ic_flag_eg,
                    isSelected = selectedLanguage == "ar-EG",
                    scale = scale,
                    isCompact = isSmallHeight || isSmallWidth,
                    isVeryCompact = isVeryCompact,
                    onClick = {
                        selectedLanguage = "ar-EG"
                        com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent("language_option_selected", mapOf("language" to "ar-EG"))
                    },
                    modifier = Modifier.testTag("language_option_ar_eg")
                )

                Spacer(modifier = Modifier.height(if (isVeryCompact) 10.dp else if (isSmallHeight) 14.dp else 22.dp))

                androidx.compose.animation.AnimatedVisibility(visible = selectedLanguage != null) {
                    val message = when (selectedLanguage) {
                        "ar" -> "يمكنك تغيير اللغة لاحقاً من الإعدادات."
                        "ar-EG" -> "تقدر تغير اللغة بعدين من الإعدادات."
                        else -> "You can change this later in settings."
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(if (isVeryCompact) 14.dp else 18.dp),
                        color = Color(0xFFFFF1F5),
                        border = BorderStroke(1.dp, PinkPrimary.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = message,
                            color = PinkPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = (13.5f * scale).coerceIn(11f, 14f).sp,
                            textAlign = TextAlign.Center,
                            lineHeight = (18f * scale).coerceIn(15f, 20f).sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = if (isVeryCompact) 10.dp else 14.dp,
                                    vertical = if (isVeryCompact) 8.dp else 12.dp
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isVeryCompact) 10.dp else 18.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .padding(
                        top = if (isVeryCompact) 4.dp else 8.dp,
                        bottom = if (isVeryCompact) 12.dp else if (isSmallHeight) 16.dp else 28.dp
                    )
            ) {
                Button(
                    onClick = {
                        selectedLanguage?.let { lang ->
                            com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent(
                                "language_continue_clicked",
                                mapOf("language" to lang)
                            )
                            try {
                                com.oryno.piggy_ledger.data.UserPreferences.saveLanguageSelectedSync(context, true)
                                com.oryno.piggy_ledger.data.UserPreferences(context).saveAppLanguageSync(lang)
                                val currentLocales = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                                if (!currentLocales.equals(lang, ignoreCase = true)) {
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
                                }
                                java.util.Locale.setDefault(java.util.Locale.forLanguageTag(lang))
                                com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
                                com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
                                com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
                                com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
                            } catch (e: Exception) {
                                android.util.Log.e("LanguageSelectionScreen", "Error saving language selection", e)
                            }
                            onLanguageSelected()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(btnHeight)
                        .testTag("language_continue_button"),
                    enabled = selectedLanguage != null,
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

                Spacer(modifier = Modifier.height(if (isVeryCompact) 8.dp else 10.dp))

                OutlinedButton(
                    onClick = {
                        com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackEvent(
                            "language_already_have_account_clicked",
                            mapOf("selected_language" to (selectedLanguage ?: "none"))
                        )
                        selectedLanguage?.let { lang ->
                            try {
                                com.oryno.piggy_ledger.data.UserPreferences.saveLanguageSelectedSync(context, true)
                                com.oryno.piggy_ledger.data.UserPreferences.saveHeardAboutUsSync(context, true)
                                com.oryno.piggy_ledger.data.UserPreferences.saveOnboardedSync(context, true)
                                com.oryno.piggy_ledger.data.UserPreferences(context).saveAppLanguageSync(lang)
                                val currentLocales = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                                if (!currentLocales.equals(lang, ignoreCase = true)) {
                                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
                                }
                                java.util.Locale.setDefault(java.util.Locale.forLanguageTag(lang))
                                com.oryno.piggy_ledger.widget.SummaryWidgetProvider.triggerUpdate(context)
                                com.oryno.piggy_ledger.widget.GoalsWidgetProvider.triggerUpdate(context)
                                com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
                                com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
                            } catch (e: Exception) {
                                android.util.Log.e("LanguageSelectionScreen", "Error saving language for existing account", e)
                            }
                        }
                        onAlreadyHaveAccount()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(btnHeight)
                        .testTag("language_already_account_button"),
                    enabled = true,
                    shape = RoundedCornerShape(if (isVeryCompact) 16.dp else 20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = NavyDark
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = NavyDark
                    )
                ) {
                    Text(
                        text = stringResource(id = R.string.already_have_account),
                        fontSize = secondaryBtnFontSize,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun LanguageOption(
    title: String,
    subtitle: String,
    flagResId: Int,
    isSelected: Boolean,
    scale: Float = 1f,
    isCompact: Boolean = false,
    isVeryCompact: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val minHeight: Dp = when {
        isVeryCompact -> 56.dp
        isCompact -> 66.dp
        else -> 80.dp
    }
    val flagSize: Dp = when {
        isVeryCompact -> 30.dp
        isCompact -> 36.dp
        else -> 46.dp
    }
    val titleSize: TextUnit = (17.5f * scale).coerceIn(13.5f, 18.5f).sp
    val subtitleSize: TextUnit = (13.5f * scale).coerceIn(11f, 14f).sp
    val innerHorizontalPad: Dp = if (isVeryCompact) 12.dp else if (isCompact) 14.dp else 20.dp
    val innerVerticalPad: Dp = if (isVeryCompact) 8.dp else if (isCompact) 10.dp else 14.dp
    val cornerRadius: Dp = if (isVeryCompact) 16.dp else 20.dp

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
            containerColor = if (isSelected) PinkPrimary.copy(alpha = 0.06f) else Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = innerHorizontalPad, vertical = innerVerticalPad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = flagResId),
                contentDescription = null,
                modifier = Modifier
                    .size(flagSize)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )

            Spacer(modifier = Modifier.width(if (isVeryCompact) 10.dp else 14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = subtitleSize,
                    color = TextLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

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
