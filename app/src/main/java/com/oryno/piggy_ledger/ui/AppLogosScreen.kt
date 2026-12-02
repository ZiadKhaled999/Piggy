package com.oryno.piggy_ledger.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.paywall.PaywallFeatureIds
import com.oryno.piggy_ledger.ui.paywall.PaywallReason

@Composable
fun AppLogosScreen(
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit
) {
    val isPremium by viewModel.isPremium.collectAsStateWithLifecycle()
    val savedIconKey by viewModel.selectedAppIcon.collectAsStateWithLifecycle()
    val context = LocalContext.current

    BackHandler { onBack() }

    AppLogosContent(
        isPremium = isPremium,
        currentIconKey = savedIconKey,
        onBack = onBack,
        onApplyIcon = { iconKey ->
            if (!isPremium) {
                viewModel.openPaywall(
                    startFeatureId = PaywallFeatureIds.PIGGY_AI,
                    reason = PaywallReason.GATED_TAP
                )
            } else {
                viewModel.setSelectedAppIcon(iconKey)
                Toast.makeText(
                    context,
                    context.getString(R.string.app_logos_saved_restart),
                    Toast.LENGTH_SHORT
                ).show()
                AppIconHelper.applyAppIcon(context, iconKey, restart = true)
            }
        }
    )
}

@Composable
fun AppLogosContent(
    isPremium: Boolean,
    currentIconKey: String,
    onBack: () -> Unit,
    onApplyIcon: (String) -> Unit
) {
    var selectedKey by remember(currentIconKey) { mutableStateOf(currentIconKey) }
    val selectedOption = AppIconHelper.AVAILABLE_ICONS.firstOrNull { it.key == selectedKey }
        ?: AppIconHelper.AVAILABLE_ICONS.first()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("app_logos_screen")
    ) {
        val isCompactWidth = maxWidth < 360.dp
        val isCompactHeight = maxHeight < 640.dp
        val isWideScreen = maxWidth >= 600.dp

        PinkLightStromalBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top minimal floating back button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, Color(0xFFFBCFE8)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("app_logos_back_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_icon),
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Scrollable upper & middle body with centered hero preview
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (isCompactWidth) 20.dp else 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 28.dp))

                // Centered Hero Logo Preview with smooth glow and border
                val heroSize = when {
                    isCompactHeight -> 88.dp
                    isCompactWidth -> 94.dp
                    else -> 108.dp
                }
                Box(
                    modifier = Modifier
                        .size(heroSize)
                        .shadow(12.dp, RoundedCornerShape(26.dp), spotColor = Color(0xFFF43F5E).copy(alpha = 0.35f))
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color.White)
                        .border(2.5.dp, Color(0xFFF43F5E), RoundedCornerShape(26.dp))
                        .testTag("app_logos_hero_preview"),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = selectedOption.drawableRes),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(24.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Premium PRO Pill
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFFFEEF4),
                    border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.35f))
                ) {
                    Text(
                        text = stringResource(R.string.app_logos_pro_badge),
                        color = Color(0xFFBE185D),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 18.dp else 26.dp))

                // Bold Uppercase Headline
                val titleSize = when {
                    isCompactWidth -> 26.sp
                    isWideScreen -> 36.sp
                    else -> 31.sp
                }
                val titleLineHeight = when {
                    isCompactWidth -> 31.sp
                    isWideScreen -> 42.sp
                    else -> 36.sp
                }
                Text(
                    text = stringResource(R.string.app_logos_page_title),
                    color = Color(0xFF0F172A),
                    fontSize = titleSize,
                    lineHeight = titleLineHeight,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .testTag("app_logos_title")
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 14.dp))

                // Subtitle
                Text(
                    text = stringResource(R.string.app_logos_page_subtitle),
                    color = Color(0xFF475569),
                    fontSize = if (isCompactWidth) 14.sp else 15.sp,
                    lineHeight = if (isCompactWidth) 20.sp else 23.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .testTag("app_logos_subtitle")
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 22.dp else 32.dp))

                // 4 App Logo Selection Options (Pure images without names, all marked PRO)
                val itemSize = if (isCompactWidth) 66.dp else 74.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_logos_options_row"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIconHelper.AVAILABLE_ICONS.forEachIndexed { index, option ->
                        if (index > 0) {
                            Spacer(modifier = Modifier.width(if (isCompactWidth) 10.dp else 14.dp))
                        }
                        val isSelected = selectedKey == option.key

                        Box(
                            modifier = Modifier
                                .size(itemSize)
                                .shadow(
                                    elevation = if (isSelected) 8.dp else 2.dp,
                                    shape = RoundedCornerShape(20.dp),
                                    spotColor = if (isSelected) Color(0xFFF43F5E).copy(alpha = 0.4f) else Color.Black.copy(alpha = 0.08f)
                                )
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White)
                                .border(
                                    width = if (isSelected) 3.dp else 1.5.dp,
                                    color = if (isSelected) Color(0xFFF43F5E) else Color(0xFFE2E8F0),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable { selectedKey = option.key }
                                .testTag("app_logo_option_${option.key}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = option.drawableRes),
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(if (isSelected) 4.dp else 5.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )

                            // Top-right check badge on active selection
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFF43F5E)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }

            // Bottom Primary Pill CTA: Save App Logo
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        PaddingValues(
                            start = if (isCompactWidth) 20.dp else 24.dp,
                            end = if (isCompactWidth) 20.dp else 24.dp,
                            top = 8.dp,
                            bottom = if (isCompactHeight) 16.dp else 24.dp
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    onClick = { onApplyIcon(selectedKey) },
                    modifier = Modifier
                        .widthIn(max = 500.dp)
                        .fillMaxWidth()
                        .height(if (isCompactHeight) 54.dp else 58.dp)
                        .testTag("app_logos_save_button"),
                    shape = CircleShape,
                    color = Color(0xFF141219),
                    contentColor = Color.White,
                    border = BorderStroke(1.dp, Color(0xFF272430)),
                    shadowElevation = 4.dp
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.app_logos_save_cta),
                            fontSize = if (isCompactWidth) 15.sp else 16.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
