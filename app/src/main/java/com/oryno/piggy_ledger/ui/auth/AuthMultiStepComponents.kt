package com.oryno.piggy_ledger.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieAnimatable
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import androidx.compose.ui.input.pointer.pointerInput
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.DateWheelColumn
import com.oryno.piggy_ledger.ui.daysInMonth
import com.oryno.piggy_ledger.ui.parseBirthDate
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.PinkPrimaryContainer
import com.oryno.piggy_ledger.ui.theme.TextLight
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

@Composable
internal fun UseAnimationsLottieIcon(
    assetFileName: String,
    tint: Color,
    playTrigger: Int = 0,
    modifier: Modifier = Modifier,
    speed: Float = 1.0f
) {
    val composition by rememberLottieComposition(
        LottieCompositionSpec.Asset("useanimations/$assetFileName")
    )
    val animatable = rememberLottieAnimatable()
    LaunchedEffect(composition, playTrigger) {
        val loaded = composition ?: return@LaunchedEffect
        if (playTrigger > 0) {
            animatable.animate(
                composition = loaded,
                iterations = 1,
                initialProgress = 0f,
                speed = speed
            )
        } else {
            animatable.snapTo(composition = loaded, progress = 0f)
        }
    }
    val dynamicProperties = rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(
            property = LottieProperty.STROKE_COLOR,
            value = tint.toArgb(),
            keyPath = arrayOf("**")
        )
    )

    LottieAnimation(
        composition = composition,
        progress = { animatable.progress },
        dynamicProperties = dynamicProperties,
        modifier = modifier
    )
}

@Composable
internal fun UseAnimationsBadge(
    assetFileName: String,
    playTrigger: Int = 0,
    tint: Color = PinkPrimary,
    containerColor: Color = PinkPrimaryContainer.copy(alpha = 0.42f),
    badgeSize: Dp = 46.dp,
    iconSize: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        UseAnimationsLottieIcon(
            assetFileName = assetFileName,
            tint = tint,
            playTrigger = playTrigger,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
internal fun AuthSegmentedProgressBar(
    totalSteps: Int,
    currentStep: Int,
    modifier: Modifier = Modifier
) {
    val progressDescription = stringResource(
        R.string.auth_step_progress_a11y,
        currentStep.coerceIn(1, totalSteps.coerceAtLeast(1)),
        totalSteps.coerceAtLeast(1)
    )
    val activeDashWidth = when {
        totalSteps >= 7 -> 24.dp
        totalSteps >= 6 -> 28.dp
        else -> 32.dp
    }
    val inactiveDashWidth = when {
        totalSteps >= 7 -> 14.dp
        totalSteps >= 6 -> 17.dp
        else -> 21.dp
    }
    Row(
        modifier = modifier
            .semantics { contentDescription = progressDescription }
            .testTag("auth_step_progress_bar"),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (step in 1..totalSteps) {
            val isActive = step == currentStep
            val isCompleted = step < currentStep
            val width by animateDpAsState(
                targetValue = if (isActive) activeDashWidth else inactiveDashWidth,
                animationSpec = tween(durationMillis = 240),
                label = "stepDashWidth_$step"
            )
            val color by animateColorAsState(
                targetValue = when {
                    isActive -> PinkPrimary
                    isCompleted -> PinkPrimary.copy(alpha = 0.42f)
                    else -> Color(0xFFE2E8F0)
                },
                animationSpec = tween(durationMillis = 240),
                label = "stepDashColor_$step"
            )
            Box(
                modifier = Modifier
                    .width(width)
                    .height(if (isActive) 3.5.dp else 2.5.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
internal fun AuthMultiStepScaffold(
    totalSteps: Int,
    currentStep: Int,
    title: String,
    subtitle: String,
    primaryButtonText: String,
    onBackClick: () -> Unit,
    onPrimaryClick: () -> Unit,
    primaryEnabled: Boolean = true,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    headerIconAsset: String? = null,
    headerIconPlayTrigger: Int = 0,
    onHeaderIconClick: (() -> Unit)? = null,
    secondaryActionText: String? = null,
    onSecondaryActionClick: (() -> Unit)? = null,
    primaryButtonTestTag: String = "auth_step_primary_button",
    secondaryButtonTestTag: String = "auth_step_secondary_button",
    backButtonTestTag: String = "auth_step_back_button",
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        val isCompactWidth = maxWidth < 360.dp
        val isCompactHeight = maxHeight < 620.dp
        val horizontalPadding = if (isCompactWidth) 18.dp else 24.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .padding(horizontal = horizontalPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Back icon on left + Centered Segmented Progress Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isCompactHeight) 6.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(backButtonTestTag)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.auth_back),
                        tint = NavyDark,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    AuthSegmentedProgressBar(
                        totalSteps = totalSteps,
                        currentStep = currentStep
                    )
                }

                // Symmetry spacer keeps segmented dashes centered
                Spacer(modifier = Modifier.size(48.dp))
            }

            // Scrollable editorial body matching uploaded screenshot rhythm
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.Start
            ) {
                Spacer(modifier = Modifier.height(if (isCompactHeight) 14.dp else 20.dp))

                if (headerIconAsset != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UseAnimationsBadge(
                            assetFileName = headerIconAsset,
                            playTrigger = headerIconPlayTrigger,
                            badgeSize = 38.dp,
                            iconSize = 20.dp,
                            modifier = if (onHeaderIconClick != null) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onHeaderIconClick
                                )
                            } else {
                                Modifier
                            }
                        )
                        Text(
                            text = title,
                            fontSize = if (isCompactWidth) 22.sp else 25.sp,
                            lineHeight = if (isCompactWidth) 28.sp else 31.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                            color = NavyDark,
                            textAlign = TextAlign.Start,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("auth_step_title")
                        )
                    }
                } else {
                    Text(
                        text = title,
                        fontSize = if (isCompactWidth) 23.sp else 26.sp,
                        lineHeight = if (isCompactWidth) 29.sp else 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        color = NavyDark,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.testTag("auth_step_title")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = subtitle,
                    fontSize = if (isCompactWidth) 13.5.sp else 14.5.sp,
                    lineHeight = 20.sp,
                    color = TextLight,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.testTag("auth_step_subtitle")
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 22.dp else 30.dp))

                content()

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Bottom error banner + pinned pill CTA
            AnimatedVisibility(
                visible = !errorMessage.isNullOrBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("auth_step_error_banner"),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = errorMessage.orEmpty(),
                            color = Color(0xFFDC2626),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            val isButtonInteractive = primaryEnabled && !isLoading
            Button(
                onClick = onPrimaryClick,
                enabled = isButtonInteractive,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PinkPrimary,
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFFE2E8F0),
                    disabledContentColor = Color(0xFF94A3B8)
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                    disabledElevation = 0.dp
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag(primaryButtonTestTag)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.2.dp
                    )
                } else {
                    Text(
                        text = primaryButtonText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (secondaryActionText != null && onSecondaryActionClick != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .clickable(enabled = !isLoading) { onSecondaryActionClick() }
                        .testTag(secondaryButtonTestTag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = secondaryActionText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
internal fun AuthMinimalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    fontSize: TextUnit = 22.sp,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingContent: (@Composable (playTrigger: Int) -> Unit)? = null,
    leadingAssetIcon: String? = null,
    inputTestTag: String? = null,
    isError: Boolean = false,
    showUnderline: Boolean = false,
    autoFocus: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    var clickPlayTrigger by remember { mutableIntStateOf(0) }
    val fieldInteractionSource = remember { MutableInteractionSource() }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }
    LaunchedEffect(fieldInteractionSource) {
        fieldInteractionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Press) {
                clickPlayTrigger++
            }
        }
    }

    val underlineColor by animateColorAsState(
        targetValue = when {
            isError -> Color(0xFFDC2626)
            isFocused -> PinkPrimary
            else -> Color(0xFFE2E8F0)
        },
        animationSpec = tween(durationMillis = 180),
        label = "minimalFieldUnderline"
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            isError -> Color(0xFFDC2626)
            isFocused -> PinkPrimary
            else -> TextLight
        },
        animationSpec = tween(durationMillis = 180),
        label = "minimalFieldLabel"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (leadingAssetIcon != null) {
                    UseAnimationsLottieIcon(
                        assetFileName = leadingAssetIcon,
                        tint = labelColor,
                        playTrigger = clickPlayTrigger,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = label,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = labelColor
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    clickPlayTrigger++
                    runCatching { focusRequester.requestFocus() }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            val baseFieldModifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = fontSize,
                    fontWeight = FontWeight.Medium,
                    color = NavyDark
                ),
                cursorBrush = SolidColor(PinkPrimary),
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                interactionSource = fieldInteractionSource,
                modifier = baseFieldModifier
                    .onFocusChanged { isFocused = it.isFocused }
                    .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                fontSize = fontSize,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFBDC5D1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )

            if (trailingContent != null) {
                trailingContent(clickPlayTrigger)
            }
        }

        if (showUnderline) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isFocused) 2.dp else 1.dp)
                    .background(underlineColor)
            )
        }
    }
}

@Composable
internal fun AuthInlineBirthDateWheel(
    birthDateIso: String,
    onBirthDateChanged: (isoDate: String, displayDate: String) -> Unit,
    onWheelInteracted: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentCalendar = remember { Calendar.getInstance() }
    val currentYear = remember { currentCalendar.get(Calendar.YEAR) }
    val minYear = 1920

    val initialParts = remember(birthDateIso) {
        parseBirthDate(birthDateIso, minYear, currentYear)
    }

    var selectedYear by remember { mutableIntStateOf(initialParts.first) }
    var selectedMonth by remember { mutableIntStateOf(initialParts.second) }
    var selectedDay by remember { mutableIntStateOf(initialParts.third) }

    val years = remember(minYear, currentYear) { (minYear..currentYear).toList() }
    val months = remember { (1..12).toList() }
    val locale = remember { Locale.getDefault() }
    val fullMonthNames = remember(locale) {
        val symbols = DateFormatSymbols.getInstance(locale).months
        (0 until 12).map { idx ->
            symbols.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: (idx + 1).toString()
        }
    }

    val maxDaysInMonth = remember(selectedYear, selectedMonth) {
        daysInMonth(selectedYear, selectedMonth)
    }
    LaunchedEffect(maxDaysInMonth) {
        if (selectedDay > maxDaysInMonth) {
            selectedDay = maxDaysInMonth
        }
    }
    val days = remember(maxDaysInMonth) { (1..maxDaysInMonth).toList() }

    LaunchedEffect(selectedYear, selectedMonth, selectedDay, maxDaysInMonth) {
        val safeDay = selectedDay.coerceIn(1, maxDaysInMonth)
        val iso = formatBirthDateIso(selectedYear, selectedMonth, safeDay)
        val display = formatBirthDateDisplay(selectedYear, selectedMonth, safeDay, locale)
        onBirthDateChanged(iso, display)
    }

    val surfaceBg = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onWheelInteracted()
                }
            }
            .testTag("auth_birthdate_wheel"),
        contentAlignment = Alignment.Center
    ) {
        // Soft centered pill highlight across Day | Month | Year (in Piggy Ledger theme colors)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(PinkPrimary.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                .border(1.dp, PinkPrimary.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DateWheelColumn(
                items = days,
                selectedItem = selectedDay.coerceIn(1, maxDaysInMonth),
                onItemSelected = { selectedDay = it },
                labelProvider = { d -> "$d." },
                modifier = Modifier
                    .weight(0.75f)
                    .testTag("auth_wheel_day"),
                selectedTextColor = NavyDark
            )

            DateWheelColumn(
                items = months,
                selectedItem = selectedMonth,
                onItemSelected = { selectedMonth = it },
                labelProvider = { m -> fullMonthNames[m - 1] },
                modifier = Modifier
                    .weight(1.45f)
                    .testTag("auth_wheel_month"),
                selectedTextColor = NavyDark
            )

            DateWheelColumn(
                items = years,
                selectedItem = selectedYear,
                onItemSelected = { selectedYear = it },
                labelProvider = { it.toString() },
                modifier = Modifier
                    .weight(0.95f)
                    .testTag("auth_wheel_year"),
                selectedTextColor = NavyDark
            )
        }

        // Top & bottom subtle fade overlays to match the fading scroll edge in Screenshot 1
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(surfaceBg, surfaceBg.copy(alpha = 0.65f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, surfaceBg.copy(alpha = 0.65f), surfaceBg)
                    )
                )
        )
    }
}
