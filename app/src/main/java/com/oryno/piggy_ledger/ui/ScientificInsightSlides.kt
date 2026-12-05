package com.oryno.piggy_ledger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.SlateDark
import com.oryno.piggy_ledger.ui.theme.TextLight

private val EditorialCreamBg = Color(0xFFFFFAEE)
private val EditorialAmberHighlight = Color(0xFFD97706)

@Composable
fun PwcInsightSlide(
    onContinue: () -> Unit,
    onBack: () -> Unit,
    isSmallScreen: Boolean = false,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val highlightText = stringResource(R.string.onboarding_pwc_title_highlight)
    val restText = stringResource(R.string.onboarding_pwc_title_rest)
    val bodyText = stringResource(R.string.onboarding_pwc_body)
    val sourceText = stringResource(R.string.onboarding_pwc_source)
    val insightTag = stringResource(R.string.onboarding_insight_tag)

    val progressAnim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progressAnim.animateTo(0.52f, animationSpec = tween(durationMillis = 800))
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(EditorialCreamBg)
    ) {
        val widthScale = (maxWidth / 380.dp).coerceIn(0.75f, 1.12f)
        val heightScale = (maxHeight / 740.dp).coerceIn(0.68f, 1.08f)
        val scale = minOf(widthScale, heightScale)
        val compact = isSmallScreen || maxWidth < 360.dp || maxHeight < 680.dp
        val veryCompact = maxHeight < 580.dp || maxWidth < 330.dp

        val hPad = if (veryCompact) 16.dp else if (compact) 20.dp else 24.dp
        val titleSize = (35f * scale).coerceIn(21f, 36f).sp
        val titleLine = (42f * scale).coerceIn(26f, 43f).sp
        val bodySize = (17.5f * scale).coerceIn(13f, 18f).sp
        val bodyLine = (25f * scale).coerceIn(18f, 26f).sp
        val statSize = (32f * scale).coerceIn(22f, 34f).sp
        val statLabelSize = (12.5f * scale).coerceIn(10f, 13f).sp
        val btnHeight = when {
            veryCompact -> 48.dp
            compact -> 50.dp
            else -> 56.dp
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(
                    top = if (veryCompact) 6.dp else if (compact) 10.dp else 16.dp,
                    bottom = if (veryCompact) 10.dp else if (compact) 14.dp else 22.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar: Back button + Official PwC Logo on left, INSIGHT tag on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (veryCompact) 10.dp else 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("onboarding_pwc_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.back_btn),
                            tint = NavyDark,
                            modifier = Modifier.size(if (veryCompact) 22.dp else 26.dp)
                        )
                    }

                    Image(
                        painter = painterResource(id = R.drawable.ic_logo_pwc),
                        contentDescription = "PwC Official Logo",
                        modifier = Modifier.height((30f * scale).coerceIn(20f, 32f).dp),
                        contentScale = ContentScale.Fit
                    )
                }

                Text(
                    text = insightTag,
                    fontSize = (14.5f * scale).coerceIn(11.5f, 15f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = NavyDark,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }

            // Scrollable Editorial Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.Start
            ) {
                Spacer(modifier = Modifier.height(if (veryCompact) 6.dp else if (compact) 12.dp else 22.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(style = SpanStyle(color = EditorialAmberHighlight)) {
                            append(highlightText)
                        }
                        withStyle(style = SpanStyle(color = NavyDark)) {
                            append(restText)
                        }
                    },
                    fontSize = titleSize,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = titleLine,
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
                )

                Spacer(modifier = Modifier.height(if (veryCompact) 8.dp else if (compact) 12.dp else 18.dp))

                Text(
                    text = bodyText,
                    fontSize = bodySize,
                    fontWeight = FontWeight.Normal,
                    color = NavyDark.copy(alpha = 0.90f),
                    lineHeight = bodyLine,
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
                )

                Spacer(modifier = Modifier.height(if (veryCompact) 14.dp else if (compact) 20.dp else 32.dp))

                // Sleek Editorial 52% Metric Banner
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.70f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (veryCompact) 14.dp else 18.dp,
                                vertical = if (veryCompact) 10.dp else 14.dp
                            )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "52%",
                                fontSize = statSize,
                                fontWeight = FontWeight.Black,
                                color = EditorialAmberHighlight
                            )

                            Text(
                                text = stringResource(R.string.onboarding_pwc_stat_label),
                                fontSize = statLabelSize,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateDark,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFFE2E8F0))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressAnim.value)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(EditorialAmberHighlight, Color(0xFFEA580C))
                                        )
                                    )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (veryCompact) 12.dp else 18.dp))
            }

            // Footer & Continue Button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = if (veryCompact) 2.dp else 4.dp)
            ) {
                Text(
                    text = sourceText,
                    fontSize = (13f * scale).coerceIn(11f, 13.5f).sp,
                    fontWeight = FontWeight.Medium,
                    color = TextLight,
                    modifier = Modifier.padding(bottom = if (veryCompact) 8.dp else 12.dp)
                )

                Button(
                    onClick = onContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(btnHeight)
                        .testTag("onboarding_pwc_continue_button"),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NavyDark,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.continue_btn),
                        fontSize = (16.5f * scale).coerceIn(14f, 17f).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun GallupInsightSlide(
    onContinue: () -> Unit,
    onBack: () -> Unit,
    isSmallScreen: Boolean = false,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val highlightText = stringResource(R.string.onboarding_gallup_title_highlight)
    val restText = stringResource(R.string.onboarding_gallup_title_rest)
    val bodyText = stringResource(R.string.onboarding_gallup_body)
    val sourceText = stringResource(R.string.onboarding_gallup_source)
    val insightTag = stringResource(R.string.onboarding_insight_tag)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(EditorialCreamBg)
    ) {
        val widthScale = (maxWidth / 380.dp).coerceIn(0.75f, 1.12f)
        val heightScale = (maxHeight / 740.dp).coerceIn(0.68f, 1.08f)
        val scale = minOf(widthScale, heightScale)
        val compact = isSmallScreen || maxWidth < 360.dp || maxHeight < 680.dp
        val veryCompact = maxHeight < 580.dp || maxWidth < 330.dp

        val hPad = if (veryCompact) 16.dp else if (compact) 20.dp else 24.dp
        val titleSize = (35f * scale).coerceIn(21f, 36f).sp
        val titleLine = (42f * scale).coerceIn(26f, 43f).sp
        val bodySize = (17.5f * scale).coerceIn(13f, 18f).sp
        val bodyLine = (25f * scale).coerceIn(18f, 26f).sp
        val statSize = (32f * scale).coerceIn(22f, 34f).sp
        val statLabelSize = (12.5f * scale).coerceIn(10f, 13f).sp
        val btnHeight = when {
            veryCompact -> 48.dp
            compact -> 50.dp
            else -> 56.dp
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(
                    top = if (veryCompact) 6.dp else if (compact) 10.dp else 16.dp,
                    bottom = if (veryCompact) 10.dp else if (compact) 14.dp else 22.dp
                ),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar: Back button + Official Gallup Logo on left, INSIGHT tag on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (veryCompact) 10.dp else 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("onboarding_gallup_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.back_btn),
                            tint = NavyDark,
                            modifier = Modifier.size(if (veryCompact) 22.dp else 26.dp)
                        )
                    }

                    Image(
                        painter = painterResource(id = R.drawable.ic_logo_gallup),
                        contentDescription = "Gallup Official Logo",
                        modifier = Modifier.height((21f * scale).coerceIn(15f, 22f).dp),
                        contentScale = ContentScale.Fit
                    )
                }

                Text(
                    text = insightTag,
                    fontSize = (14.5f * scale).coerceIn(11.5f, 15f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = NavyDark,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }

            // Scrollable Editorial Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.Start
            ) {
                Spacer(modifier = Modifier.height(if (veryCompact) 6.dp else if (compact) 12.dp else 22.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(style = SpanStyle(color = EditorialAmberHighlight)) {
                            append(highlightText)
                        }
                        withStyle(style = SpanStyle(color = NavyDark)) {
                            append(restText)
                        }
                    },
                    fontSize = titleSize,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = titleLine,
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
                )

                Spacer(modifier = Modifier.height(if (veryCompact) 8.dp else if (compact) 12.dp else 18.dp))

                Text(
                    text = bodyText,
                    fontSize = bodySize,
                    fontWeight = FontWeight.Normal,
                    color = NavyDark.copy(alpha = 0.90f),
                    lineHeight = bodyLine,
                    textAlign = TextAlign.Start,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
                )

                Spacer(modifier = Modifier.height(if (veryCompact) 14.dp else if (compact) 20.dp else 32.dp))

                // Sleek Editorial 41% Metric Banner
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad),
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.70f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (veryCompact) 14.dp else 18.dp,
                                vertical = if (veryCompact) 10.dp else 14.dp
                            )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "41%",
                                fontSize = statSize,
                                fontWeight = FontWeight.Black,
                                color = EditorialAmberHighlight
                            )

                            Text(
                                text = stringResource(R.string.onboarding_gallup_stat_label),
                                fontSize = statLabelSize,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateDark,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (veryCompact) 4.dp else 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 1..10) {
                                val isStressed = i <= 4
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            if (isStressed) EditorialAmberHighlight else Color(0xFFE2E8F0)
                                        )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (veryCompact) 12.dp else 18.dp))
            }

            // Footer & Continue Button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = hPad, vertical = if (veryCompact) 2.dp else 4.dp)
            ) {
                Text(
                    text = sourceText,
                    fontSize = (13f * scale).coerceIn(11f, 13.5f).sp,
                    fontWeight = FontWeight.Medium,
                    color = TextLight,
                    modifier = Modifier.padding(bottom = if (veryCompact) 8.dp else 12.dp)
                )

                Button(
                    onClick = onContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(btnHeight)
                        .testTag("onboarding_gallup_continue_button"),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NavyDark,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.continue_btn),
                        fontSize = (16.5f * scale).coerceIn(14f, 17f).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
