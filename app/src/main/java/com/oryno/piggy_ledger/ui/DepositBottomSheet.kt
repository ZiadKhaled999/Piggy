package com.oryno.piggy_ledger.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.ui.theme.NavyDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DepositBottomSheet(
    goal: Goal,
    currentSavedAmount: Double,
    currencySymbol: String,
    onConfirm: (amount: Double, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val responsive = rememberResponsiveSpec()

    var amountStr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var isSuccess by remember { mutableStateOf(false) }
    var hasCommitted by remember { mutableStateOf(false) }
    var confirmedAmount by remember { mutableDoubleStateOf(0.0) }
    var showNoteSheet by remember { mutableStateOf(false) }

    val currentAmount = amountStr.toDoubleOrNull() ?: 0.0

    fun commitOnceAndDismiss() {
        if (!hasCommitted) {
            hasCommitted = true
            onConfirm(confirmedAmount, note)
        }
        onDismiss()
    }

    // Auto-dismiss and commit after success screen
    LaunchedEffect(isSuccess) {
        if (isSuccess) {
            delay(1700)
            commitOnceAndDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (isSuccess) {
                commitOnceAndDismiss()
            } else {
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = if (isSuccess) Color(0xFF10B981) else MaterialTheme.colorScheme.surface,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        AnimatedContent(
            targetState = isSuccess,
            transitionSpec = {
                fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(200))
            },
            label = "DepositSheetTransition"
        ) { targetSuccess ->
            if (targetSuccess) {
                // Success Screen (Vivid Green Checkmark State)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 520.dp)
                        .background(Color(0xFF10B981))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            commitOnceAndDismiss()
                        }
                        .padding(horizontal = 24.dp, vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Spacer(modifier = Modifier.weight(1f))

                        // Large White Checkmark Icon
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .background(Color.White.copy(alpha = 0.2f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Success",
                                tint = Color.White,
                                modifier = Modifier.size(54.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Stamped Deposited Amount
                        Text(
                            text = "$currencySymbol ${String.format(Locale.US, "%,.2f", confirmedAmount)}",
                            fontSize = responsiveTextSize(
                                baseSp = 42f,
                                text = String.format(Locale.US, "%,.2f", confirmedAmount),
                                minSp = 28f
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.piggyReplayMask()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Goal name
                        Text(
                            text = goal.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.piggyReplayMask()
                        )

                        if (note.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "“$note”",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Normal,
                                color = Color.White.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }

                        Spacer(modifier = Modifier.weight(1.2f))

                        // Tap anywhere to close text
                        Text(
                            text = stringResource(R.string.tap_anywhere_to_close),
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                // Keypad & Entry Screen
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 24.dp)
                        .padding(top = 12.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top Drag Pill Indicator
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFCBD5E1))
                    )

                    Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 8.dp else 14.dp))

                    // 1. Top Header: Goal Name & Current Balance
                    Text(
                        text = "${goal.name} • $currencySymbol${String.format(Locale.US, "%,.2f", currentSavedAmount)}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.piggyReplayMask()
                    )

                    Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 10.dp else 18.dp))

                    // 2. Hero Amount Display
                    val displayAmount = if (amountStr.isEmpty()) "0" else amountStr
                    val amountColor = if (currentAmount > 0.0) Color(0xFF15803D) else NavyDark

                    Text(
                        text = "$currencySymbol $displayAmount",
                        fontSize = responsiveTextSize(44f, displayAmount, minSp = 28f),
                        fontWeight = FontWeight.Bold,
                        color = amountColor,
                        textAlign = TextAlign.Center,
                        letterSpacing = (-0.5).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.piggyReplayMask()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // 3. Animated Add Note Button (opens nested note editor sheet over this sheet)
                    val hasNote = note.isNotBlank()
                    val noteButtonInteraction = remember { MutableInteractionSource() }
                    val isNotePressed by noteButtonInteraction.collectIsPressedAsState()
                    val noteButtonScale by animateFloatAsState(
                        targetValue = if (isNotePressed) 0.94f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "DepositNoteButtonScale"
                    )
                    val noteBgColor by animateColorAsState(
                        targetValue = if (hasNote) Color(0xFFECFDF5) else Color(0xFFF1F3F6),
                        animationSpec = tween(220),
                        label = "NoteBgColor"
                    )
                    val noteBorderColor by animateColorAsState(
                        targetValue = if (hasNote) Color(0xFF10B981).copy(alpha = 0.45f) else Color(0xFFE2E6ED),
                        animationSpec = tween(220),
                        label = "NoteBorderColor"
                    )
                    val noteContentColor by animateColorAsState(
                        targetValue = if (hasNote) Color(0xFF047857) else Color(0xFF64748B),
                        animationSpec = tween(220),
                        label = "NoteContentColor"
                    )

                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showNoteSheet = true
                        },
                        interactionSource = noteButtonInteraction,
                        shape = RoundedCornerShape(22.dp),
                        color = noteBgColor,
                        border = BorderStroke(1.dp, noteBorderColor),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = noteButtonScale
                                scaleY = noteButtonScale
                            }
                            .testTag("deposit_note_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = noteContentColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.deposit_add_note_btn),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = noteContentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            AnimatedVisibility(
                                visible = hasNote,
                                enter = fadeIn(tween(180)) + scaleIn(
                                    initialScale = 0.4f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ),
                                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.5f)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF10B981))
                                            .testTag("deposit_note_saved_check"),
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

                    Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 12.dp else 20.dp))

                    // 4. Swipe Right to Confirm Area
                    SwipeRightToConfirmBar(
                        isEnabled = currentAmount > 0.0,
                        onConfirmed = {
                            if (currentAmount > 0.0) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                confirmedAmount = currentAmount
                                isSuccess = true
                            } else {
                                ToastUtil.show(context, context.getString(R.string.enter_amount_first), Toast.LENGTH_SHORT)
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 10.dp else 18.dp))

                    // 5. Sleek, Smooth Custom Numeric Keypad
                    CustomNumericKeypad(
                        onDigitClick = { digit ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (amountStr.length < 9) {
                                if (amountStr == "0") {
                                    amountStr = digit.toString()
                                } else {
                                    val parts = amountStr.split(".")
                                    if (parts.size == 2 && parts[1].length >= 2) {
                                        // Max 2 decimal digits
                                    } else {
                                        amountStr += digit
                                    }
                                }
                            }
                        },
                        onDecimalClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!amountStr.contains(".")) {
                                amountStr = if (amountStr.isEmpty()) "0." else "$amountStr."
                            }
                        },
                        onBackspaceClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (amountStr.isNotEmpty()) {
                                amountStr = amountStr.dropLast(1)
                            }
                        }
                    )
                }
            }
        }
    }

    if (showNoteSheet) {
        DepositNoteEditorBottomSheet(
            initialNote = note,
            onDone = { savedNote ->
                note = savedNote
                showNoteSheet = false
            },
            onDismiss = { showNoteSheet = false }
        )
    }
}

private const val MAX_DEPOSIT_NOTE_LENGTH = 1000

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DepositNoteEditorBottomSheet(
    initialNote: String,
    onDone: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var draftNote by remember(initialNote) { mutableStateOf(initialNote.take(MAX_DEPOSIT_NOTE_LENGTH)) }
    val focusRequester = remember { FocusRequester() }
    var isEditorFocused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(180L)
        runCatching { focusRequester.requestFocus() }
    }

    val closeWithAnimation: () -> Unit = {
        scope.launch {
            runCatching { sheetState.hide() }
            onDismiss()
        }
    }

    val saveWithAnimation: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val trimmed = draftNote.trim().take(MAX_DEPOSIT_NOTE_LENGTH)
        scope.launch {
            runCatching { sheetState.hide() }
            onDone(trimmed)
        }
    }

    val editorBorderColor by animateColorAsState(
        targetValue = if (isEditorFocused) Color(0xFF111827) else Color(0xFFE2E8F0),
        animationSpec = tween(200),
        label = "DepositNoteEditorBorder"
    )
    val countNearLimit = draftNote.length >= 900

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        scrimColor = Color.Black.copy(alpha = 0.42f),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFCBD5E1))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(top = 6.dp, bottom = 22.dp)
                .testTag("deposit_note_editor_sheet")
        ) {
            // Header: Close X left, centered title, optional Clear right
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(48.dp)
                        .offset(x = (-8).dp)
                        .clip(CircleShape)
                        .clickable(onClick = closeWithAnimation)
                        .testTag("deposit_note_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF1F5F9)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = Color(0xFF475569),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.deposit_note_sheet_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF111827)
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = draftNote.isNotEmpty(),
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.85f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.85f),
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    TextButton(
                        onClick = { draftNote = "" },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.deposit_note_clear),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }

            // Free-form Note Editor Surface
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 260.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(
                    width = if (isEditorFocused) 1.5.dp else 1.dp,
                    color = editorBorderColor
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    if (draftNote.isEmpty()) {
                        Text(
                            text = stringResource(R.string.deposit_note_editor_placeholder),
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    BasicTextField(
                        value = draftNote,
                        onValueChange = { incoming ->
                            draftNote = incoming.take(MAX_DEPOSIT_NOTE_LENGTH)
                        },
                        textStyle = TextStyle(
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Normal,
                            color = Color(0xFF111827)
                        ),
                        cursorBrush = SolidColor(Color(0xFF111827)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 128.dp)
                            .verticalScroll(rememberScrollState())
                            .focusRequester(focusRequester)
                            .onFocusChanged { isEditorFocused = it.isFocused }
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore()
                            .testTag("deposit_note_text_field")
                    )
                }
            }

            // Character Counter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, end = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = stringResource(R.string.deposit_note_char_count, draftNote.length, MAX_DEPOSIT_NOTE_LENGTH),
                    fontSize = 12.sp,
                    fontWeight = if (countNearLimit) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (draftNote.length >= MAX_DEPOSIT_NOTE_LENGTH) Color(0xFFDC2626)
                    else if (countNearLimit) Color(0xFFD97706)
                    else Color(0xFF94A3B8)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Full-width Black Done Button
            Button(
                onClick = saveWithAnimation,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("deposit_note_done_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF111827),
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 2.dp,
                    pressedElevation = 0.dp
                )
            ) {
                Text(
                    text = stringResource(R.string.deposit_note_done),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Modern "Swipe right to confirm" track with a smooth sliding thumb and fill effect.
 */
@Composable
private fun SwipeRightToConfirmBar(
    isEnabled: Boolean,
    onConfirmed: () -> Unit
) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
    ) {
        val density = LocalDensity.current
        var trackWidthPx by remember { mutableFloatStateOf(0f) }
        val thumbSizeDp = 48.dp
        val thumbSizePx = with(density) { thumbSizeDp.toPx() }
        val maxDragPx = (trackWidthPx - thumbSizePx - with(density) { 8.dp.toPx() }).coerceAtLeast(0f)

        val dragOffset = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()

        LaunchedEffect(isEnabled) {
            if (!isEnabled) {
                dragOffset.snapTo(0f)
            }
        }

        val progress = if (maxDragPx > 0f) (dragOffset.value / maxDragPx).coerceIn(0f, 1f) else 0f

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFFF1F5F9))
                .border(BorderStroke(1.dp, Color(0xFFE2E8F0)), RoundedCornerShape(28.dp))
                .onSizeChanged { size ->
                    trackWidthPx = size.width.toFloat()
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // Green fill behind thumb as it slides
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(with(density) { (dragOffset.value + thumbSizePx + with(density) { 4.dp.toPx() }).toDp() })
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF10B981).copy(alpha = 0.15f + (progress * 0.45f)))
            )

            // Center Guide Text
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.swipe_right_to_confirm),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isEnabled) Color(0xFF475569) else Color(0xFF94A3B8),
                    modifier = Modifier.padding(start = 24.dp)
                )
            }

            // Draggable Arrow Thumb
            Box(
                modifier = Modifier
                    .offset { IntOffset(dragOffset.value.roundToInt() + with(density) { 4.dp.roundToPx() }, 0) }
                    .size(thumbSizeDp)
                    .shadow(elevation = 3.dp, shape = CircleShape)
                    .clip(CircleShape)
                    .background(if (progress > 0.8f) Color(0xFF10B981) else Color.White)
                    .pointerInput(maxDragPx, isEnabled) {
                        if (!isEnabled) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (!isEnabled) return@detectHorizontalDragGestures
                                scope.launch {
                                    if (maxDragPx > 0f && dragOffset.value >= maxDragPx * 0.65f) {
                                        // Successfully completed swipe
                                        dragOffset.animateTo(
                                            targetValue = maxDragPx,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                        )
                                        onConfirmed()
                                        // Reset back after confirmation triggers
                                        delay(200)
                                        dragOffset.snapTo(0f)
                                    } else {
                                        // Snap back
                                        dragOffset.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                        )
                                    }
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                if (!isEnabled) return@detectHorizontalDragGestures
                                change.consume()
                                scope.launch {
                                    val newOffset = (dragOffset.value + dragAmount).coerceIn(0f, maxDragPx)
                                    dragOffset.snapTo(newOffset)
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (progress > 0.8f) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Swipe to confirm",
                    tint = if (progress > 0.8f) Color.White else Color(0xFF10B981),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Ultra-smooth, rounded capsule numeric keypad matching modern fintech designs.
 */
@Composable
private fun CustomNumericKeypad(
    onDigitClick: (Int) -> Unit,
    onDecimalClick: () -> Unit,
    onBackspaceClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0x00F8FAFC),
                        Color(0xFFF8FAFC).copy(alpha = 0.5f)
                    )
                )
            )
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Row 1: 1, 2, 3
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SmoothKeypadPillButton(text = "1", modifier = Modifier.weight(1f)) { onDigitClick(1) }
            SmoothKeypadPillButton(text = "2", modifier = Modifier.weight(1f)) { onDigitClick(2) }
            SmoothKeypadPillButton(text = "3", modifier = Modifier.weight(1f)) { onDigitClick(3) }
        }

        // Row 2: 4, 5, 6
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SmoothKeypadPillButton(text = "4", modifier = Modifier.weight(1f)) { onDigitClick(4) }
            SmoothKeypadPillButton(text = "5", modifier = Modifier.weight(1f)) { onDigitClick(5) }
            SmoothKeypadPillButton(text = "6", modifier = Modifier.weight(1f)) { onDigitClick(6) }
        }

        // Row 3: 7, 8, 9
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SmoothKeypadPillButton(text = "7", modifier = Modifier.weight(1f)) { onDigitClick(7) }
            SmoothKeypadPillButton(text = "8", modifier = Modifier.weight(1f)) { onDigitClick(8) }
            SmoothKeypadPillButton(text = "9", modifier = Modifier.weight(1f)) { onDigitClick(9) }
        }

        // Row 4: ., 0, ⌫
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SmoothKeypadPillButton(
                text = ".",
                modifier = Modifier.weight(1f),
                isDot = true
            ) { onDecimalClick() }
            SmoothKeypadPillButton(text = "0", modifier = Modifier.weight(1f)) { onDigitClick(0) }
            SmoothKeypadIconButton(
                modifier = Modifier.weight(1f),
                onClick = onBackspaceClick
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Backspace",
                    tint = Color(0xFF334155),
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}

@Composable
private fun SmoothKeypadPillButton(
    text: String,
    modifier: Modifier = Modifier,
    isDot: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            stiffness = Spring.StiffnessMediumLow,
            dampingRatio = Spring.DampingRatioMediumBouncy
        ),
        label = "KeypadScale"
    )

    val buttonBgColor by animateColorAsState(
        targetValue = if (isPressed) Color(0xFFDFE4EA) else Color(0xFFEFF2F6),
        animationSpec = tween(100),
        label = "KeypadBgColor"
    )

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(58.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(29.dp),
        color = buttonBgColor,
        contentColor = Color(0xFF0F172A),
        interactionSource = interactionSource,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = if (isDot) 28.sp else 25.sp,
                fontWeight = if (isDot) FontWeight.Bold else FontWeight.SemiBold,
                color = Color(0xFF0F172A),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SmoothKeypadIconButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            stiffness = Spring.StiffnessMediumLow,
            dampingRatio = Spring.DampingRatioMediumBouncy
        ),
        label = "KeypadIconScale"
    )

    val buttonBgColor by animateColorAsState(
        targetValue = if (isPressed) Color(0xFFDFE4EA) else Color(0xFFEFF2F6),
        animationSpec = tween(100),
        label = "KeypadIconBgColor"
    )

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(58.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(29.dp),
        color = buttonBgColor,
        contentColor = Color(0xFF0F172A),
        interactionSource = interactionSource,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}
