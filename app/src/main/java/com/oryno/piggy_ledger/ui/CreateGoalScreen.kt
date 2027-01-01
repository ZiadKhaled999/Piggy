package com.oryno.piggy_ledger.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.posthog.PostHog
import kotlinx.coroutines.delay

private val GoalBrand50 = Color(0xFFFFF1F2)
private val GoalBrand100 = Color(0xFFFFE4E6)
private val GoalBrand500 = Color(0xFFF43F5E)
private val GoalBrand600 = Color(0xFFE11D48)

private val GoalSlate50 = Color(0xFFF8FAFC)
private val GoalSlate100 = Color(0xFFF1F5F9)
private val GoalSlate200 = Color(0xFFE2E8F0)
private val GoalSlate300 = Color(0xFFCBD5E1)
private val GoalSlate400 = Color(0xFF94A3B8)
private val GoalSlate500 = Color(0xFF64748B)
private val GoalSlate600 = Color(0xFF475569)
private val GoalSlate700 = Color(0xFF334155)
private val GoalSlate900 = Color(0xFF0F172A)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateGoalScreen(
    onGoalCreated: (String, Double) -> Unit,
    onBack: () -> Unit,
    appCurrency: String = "USD"
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currencySymbol = getCurrencySymbol(appCurrency)
    val currencyCodeDisplay = remember(appCurrency) {
        appCurrency.trim().ifBlank { currencySymbol }.uppercase()
    }
    val responsive = rememberResponsiveSpec()

    var goalName by remember { mutableStateOf("") }
    var targetAmount by remember { mutableStateOf("") }
    var isOpenedBalance by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }

    var isNameFocused by remember { mutableStateOf(false) }
    var isAmountFocused by remember { mutableStateOf(false) }

    val nameFocusRequester = remember { FocusRequester() }
    val amountFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isSubmitting) {
        if (isSubmitting) {
            delay(800)
            isSubmitting = false
        }
    }

    val submitGoal: () -> Unit = {
        if (!isSubmitting) {
            focusManager.clearFocus()
            try {
                PostHog.capture(
                    event = "button_clicked",
                    properties = mapOf("button_name" to "Create Goal", "screen" to "CreateGoalScreen")
                )
            } catch (_: Exception) {
            }
            val trimmedName = goalName.trim()
            if (trimmedName.isBlank()) {
                ToastUtil.show(
                    context,
                    context.getString(R.string.error_enter_goal_name),
                    Toast.LENGTH_SHORT
                )
            } else if (isOpenedBalance) {
                isSubmitting = true
                ToastUtil.show(
                    context,
                    context.getString(R.string.toast_goal_created),
                    Toast.LENGTH_SHORT
                )
                onGoalCreated(trimmedName, 0.0)
            } else {
                val sanitized = targetAmount
                    .replace(currencySymbol, "", ignoreCase = true)
                    .replace(appCurrency, "", ignoreCase = true)
                    .replace(Regex("[^0-9.]"), "")
                val amount = sanitized.toDoubleOrNull()
                if (amount != null && amount.isValidAmount()) {
                    isSubmitting = true
                    ToastUtil.show(
                        context,
                        context.getString(R.string.toast_goal_created),
                        Toast.LENGTH_SHORT
                    )
                    onGoalCreated(trimmedName, amount)
                } else {
                    ToastUtil.show(
                        context,
                        context.getString(R.string.error_enter_valid_target_amount),
                        Toast.LENGTH_SHORT
                    )
                }
            }
        }
    }

    val horizontalPad = responsive.horizontalPadding
    val sectionGap = if (responsive.isCompactHeight) 22.dp else 28.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("create_goal_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        // Subtle top ambient coral glow matching the design
        Canvas(modifier = Modifier.fillMaxSize()) {
            val glowCenter = Offset(
                x = if (isRtl) size.width * 0.10f else size.width * 0.90f,
                y = size.height * 0.04f
            )
            val glowRadius = size.minDimension * 0.55f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        GoalBrand50.copy(alpha = 0.85f),
                        GoalBrand50.copy(alpha = 0.35f),
                        Color.Transparent
                    ),
                    center = glowCenter,
                    radius = glowRadius
                ),
                center = glowCenter,
                radius = glowRadius
            )
        }

        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = horizontalPad)
                .padding(top = 8.dp, bottom = 20.dp)
        ) {
            // Scrollable form body + spacer that pushes CTA to the bottom cleanly on tall screens
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Navigation Bar: chevron back button + New Goal heading beside it, subtitle below
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .offset(x = if (isRtl) 12.dp else (-12).dp)
                            .testTag("create_goal_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.back_icon),
                            tint = GoalSlate700,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.new_goal),
                        fontSize = responsive.sp(26f, min = 22f),
                        lineHeight = responsive.sp(32f, min = 26f),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = GoalSlate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .offset(x = if (isRtl) 8.dp else (-8).dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.new_goal_subtitle),
                    fontSize = responsive.sp(15f, min = 13f),
                    color = GoalSlate500
                )

                Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 22.dp else 28.dp))

                // 1. Segmented Control: Goal Type
                SectionUppercaseLabel(text = stringResource(R.string.goal_type))
                Spacer(modifier = Modifier.height(10.dp))

                GoalTypeSegmentedControl(
                    isOpenedBalance = isOpenedBalance,
                    onSelectTargetGoal = { isOpenedBalance = false },
                    onSelectOpenSavings = { isOpenedBalance = true }
                )

                Spacer(modifier = Modifier.height(10.dp))
                AnimatedContent(
                    targetState = isOpenedBalance,
                    transitionSpec = {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                    },
                    label = "goal_type_caption"
                ) { openSavings ->
                    Text(
                        text = if (openSavings) {
                            stringResource(R.string.open_savings_desc)
                        } else {
                            stringResource(R.string.target_goal_desc)
                        },
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = GoalSlate500,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(sectionGap))

                // 2. Goal Name Input + Quick Preset Chips
                SectionUppercaseLabel(text = stringResource(R.string.what_are_you_saving_for))
                Spacer(modifier = Modifier.height(8.dp))

                val nameBgColor by animateColorAsState(
                    targetValue = if (isNameFocused) Color.White else GoalSlate50,
                    animationSpec = tween(180),
                    label = "name_bg"
                )
                val nameBorderColor by animateColorAsState(
                    targetValue = if (isNameFocused) GoalBrand500 else GoalSlate200.copy(alpha = 0.8f),
                    animationSpec = tween(180),
                    label = "name_border"
                )
                val nameHaloColor by animateColorAsState(
                    targetValue = if (isNameFocused) GoalBrand500.copy(alpha = 0.10f) else Color.Transparent,
                    animationSpec = tween(180),
                    label = "name_halo"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(nameHaloColor, RoundedCornerShape(20.dp))
                        .padding(if (isNameFocused) 3.dp else 0.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(nameBgColor)
                        .border(
                            width = if (isNameFocused) 1.5.dp else 1.dp,
                            color = nameBorderColor,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    if (goalName.isEmpty()) {
                        Text(
                            text = stringResource(R.string.goal_name_placeholder),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                            color = GoalSlate400,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = goalName,
                        onValueChange = { goalName = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = GoalSlate900
                        ),
                        cursorBrush = SolidColor(GoalBrand500),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = if (isOpenedBalance) ImeAction.Done else ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                if (!isOpenedBalance) {
                                    amountFocusRequester.requestFocus()
                                }
                            },
                            onDone = { submitGoal() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(nameFocusRequester)
                            .onFocusChanged { isNameFocused = it.isFocused }
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore()
                            .testTag("create_goal_name_field")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val presets = listOf(
                    stringResource(R.string.goal_preset_emergency_chip) to stringResource(R.string.goal_preset_emergency_value),
                    stringResource(R.string.goal_preset_travel) to stringResource(R.string.goal_preset_travel),
                    stringResource(R.string.goal_preset_new_home) to stringResource(R.string.goal_preset_new_home),
                    stringResource(R.string.goal_preset_car) to stringResource(R.string.goal_preset_car)
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    presets.forEach { (chipLabel, fillValue) ->
                        val isSelected = goalName.trim().equals(fillValue, ignoreCase = true)
                        GoalPresetChip(
                            label = chipLabel,
                            isSelected = isSelected,
                            onClick = {
                                goalName = fillValue
                                nameFocusRequester.requestFocus()
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 16.dp else 20.dp))

                // 3. Target Amount Section (Collapses smoothly when Open Savings is selected)
                AnimatedVisibility(
                    visible = !isOpenedBalance,
                    enter = expandVertically(tween(320, easing = FastOutSlowInEasing)) + fadeIn(tween(260)),
                    exit = shrinkVertically(tween(300, easing = FastOutSlowInEasing)) + fadeOut(tween(180))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SectionUppercaseLabel(text = stringResource(R.string.target_amount_label))
                        Spacer(modifier = Modifier.height(8.dp))

                        val amountBgColor by animateColorAsState(
                            targetValue = if (isAmountFocused) Color.White else GoalSlate50,
                            animationSpec = tween(180),
                            label = "amount_bg"
                        )
                        val amountBorderColor by animateColorAsState(
                            targetValue = if (isAmountFocused) GoalBrand500 else GoalSlate200.copy(alpha = 0.8f),
                            animationSpec = tween(180),
                            label = "amount_border"
                        )
                        val amountHaloColor by animateColorAsState(
                            targetValue = if (isAmountFocused) GoalBrand500.copy(alpha = 0.10f) else Color.Transparent,
                            animationSpec = tween(180),
                            label = "amount_halo"
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(amountHaloColor, RoundedCornerShape(20.dp))
                                .padding(if (isAmountFocused) 3.dp else 0.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(amountBgColor)
                                .border(
                                    width = if (isAmountFocused) 1.5.dp else 1.dp,
                                    color = amountBorderColor,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 16.dp, vertical = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = currencyCodeDisplay,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = GoalSlate400,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (targetAmount.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.zero_amount),
                                            fontSize = responsive.sp(30f, min = 26f),
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.5).sp,
                                            color = GoalSlate300
                                        )
                                    }
                                    BasicTextField(
                                        value = targetAmount,
                                        onValueChange = { input ->
                                            val filtered = buildString {
                                                var seenDot = false
                                                for (ch in input) {
                                                    if (ch.isDigit()) {
                                                        append(ch)
                                                    } else if (ch == '.' && !seenDot) {
                                                        seenDot = true
                                                        append(ch)
                                                    }
                                                }
                                            }
                                            targetAmount = filtered
                                        },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontSize = responsive.sp(30f, min = 26f),
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.5).sp,
                                            color = GoalSlate900
                                        ),
                                        cursorBrush = SolidColor(GoalBrand500),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Decimal,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = { submitGoal() }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(amountFocusRequester)
                                            .onFocusChanged { isAmountFocused = it.isFocused }
                                            .piggyReplayMask()
                                            .piggyAutocaptureIgnore()
                                            .testTag("create_goal_amount_field")
                                    )
                                }
                            }
                        }
                    }
                }

                // Alternative Info Box for Open Savings
                AnimatedVisibility(
                    visible = isOpenedBalance,
                    enter = expandVertically(tween(300, easing = FastOutSlowInEasing)) + fadeIn(tween(260)),
                    exit = shrinkVertically(tween(240, easing = FastOutSlowInEasing)) + fadeOut(tween(150))
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = GoalBrand50.copy(alpha = 0.70f),
                        border = BorderStroke(1.dp, GoalBrand100)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.open_savings_flexible_title),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GoalSlate900
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.open_savings_flexible_desc),
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = GoalSlate600
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }

            // Primary Action Button pinned cleanly to the bottom
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = submitGoal,
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoalBrand500,
                    contentColor = Color.White,
                    disabledContainerColor = GoalBrand500.copy(alpha = 0.6f),
                    disabledContentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = RoundedCornerShape(16.dp),
                        ambientColor = GoalBrand500.copy(alpha = 0.45f),
                        spotColor = GoalBrand500.copy(alpha = 0.45f)
                    )
                    .testTag("create_goal_submit")
            ) {
                Text(
                    text = stringResource(R.string.lets_get_saving),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SectionUppercaseLabel(text: String) {
    Text(
        text = text.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        color = GoalSlate400,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun GoalTypeSegmentedControl(
    isOpenedBalance: Boolean,
    onSelectTargetGoal: () -> Unit,
    onSelectOpenSavings: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(GoalSlate100.copy(alpha = 0.90f))
            .padding(4.dp)
    ) {
        val segmentWidth = maxWidth / 2f
        val pillOffset by animateDpAsState(
            targetValue = if (isOpenedBalance) segmentWidth else 0.dp,
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            label = "goal_type_slider"
        )

        val pillHeight = 44.dp

        // Sliding white pill
        Surface(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segmentWidth)
                .height(pillHeight),
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            shadowElevation = 2.dp
        ) {}

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(pillHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val targetColor by animateColorAsState(
                targetValue = if (!isOpenedBalance) GoalSlate900 else GoalSlate500,
                animationSpec = tween(200),
                label = "target_text_color"
            )
            val openColor by animateColorAsState(
                targetValue = if (isOpenedBalance) GoalSlate900 else GoalSlate500,
                animationSpec = tween(200),
                label = "open_text_color"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSelectTargetGoal
                    )
                    .testTag("goal_type_target"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.target_goal_title),
                    fontSize = 14.sp,
                    fontWeight = if (!isOpenedBalance) FontWeight.SemiBold else FontWeight.Medium,
                    color = targetColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSelectOpenSavings
                    )
                    .testTag("goal_type_open_savings"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.open_savings),
                    fontSize = 14.sp,
                    fontWeight = if (isOpenedBalance) FontWeight.SemiBold else FontWeight.Medium,
                    color = openColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun GoalPresetChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) GoalBrand50 else GoalSlate50,
        animationSpec = tween(160),
        label = "chip_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) GoalBrand100 else GoalSlate200.copy(alpha = 0.70f),
        animationSpec = tween(160),
        label = "chip_border"
    )
    val textColor by animateColorAsState(
        targetValue = if (isSelected) GoalBrand600 else GoalSlate600,
        animationSpec = tween(160),
        label = "chip_text"
    )

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = bgColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = textColor,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}
