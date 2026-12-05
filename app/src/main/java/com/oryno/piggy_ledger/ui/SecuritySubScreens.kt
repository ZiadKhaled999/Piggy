package com.oryno.piggy_ledger.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class SecurityLightGrain(
    val nx: Float,
    val ny: Float,
    val radiusPx: Float,
    val alpha: Float
)

@Composable
fun BiometricLockSetupScreen(
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit
) {
    val isBiometricEnabled by viewModel.isBiometricLockEnabled.collectAsStateWithLifecycle()

    BiometricLockSetupContent(
        isBiometricEnabled = isBiometricEnabled,
        onToggleBiometric = {
            viewModel.setBiometricLockEnabled(!isBiometricEnabled)
            onBack()
        },
        onBack = onBack
    )
}

@Composable
fun BiometricLockSetupContent(
    isBiometricEnabled: Boolean,
    onToggleBiometric: () -> Unit,
    onBack: () -> Unit
) {
    SecurityLightPageShell(
        onBack = onBack,
        heroIcon = { iconSize ->
            BiometricBracketGlyph(
                modifier = Modifier
                    .size(iconSize)
                    .testTag("security_biometric_hero_icon")
            )
        },
        title = stringResource(R.string.security_biometric_page_title),
        titleTag = "security_biometric_title",
        subtitle = stringResource(R.string.security_biometric_page_subtitle),
        subtitleTag = "security_biometric_subtitle",
        middleContent = {
            Surface(
                shape = CircleShape,
                color = if (isBiometricEnabled) Color(0xFFFFE4EE) else Color(0xFFF8FAFC),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isBiometricEnabled) Color(0xFFF43F5E).copy(alpha = 0.35f) else Color(0xFFE2E8F0)
                ),
                modifier = Modifier.testTag("security_biometric_status_badge")
            ) {
                Text(
                    text = stringResource(
                        if (isBiometricEnabled) R.string.security_status_enabled else R.string.security_status_disabled
                    ),
                    color = if (isBiometricEnabled) Color(0xFFBE185D) else Color(0xFF475569),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        },
        primaryButtonText = stringResource(
            if (isBiometricEnabled) R.string.security_biometric_disable_cta else R.string.security_biometric_enable_cta
        ),
        primaryButtonTag = "security_biometric_primary_button",
        onPrimaryClick = onToggleBiometric
    )
}

@Composable
fun LockTimeoutSetupScreen(
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit
) {
    val currentTimeout by viewModel.lockTimeoutSeconds.collectAsStateWithLifecycle()

    LockTimeoutSetupContent(
        currentTimeoutSeconds = currentTimeout,
        onSaveTimeout = { selectedSeconds ->
            viewModel.setLockTimeout(selectedSeconds)
            onBack()
        },
        onBack = onBack
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockTimeoutSetupContent(
    currentTimeoutSeconds: Long,
    onSaveTimeout: (Long) -> Unit,
    onBack: () -> Unit
) {
    var selectedSeconds by remember(currentTimeoutSeconds) {
        mutableLongStateOf(currentTimeoutSeconds)
    }
    var showWheelSheet by remember { mutableStateOf(false) }

    val isInstant = selectedSeconds == 0L

    SecurityLightPageShell(
        onBack = onBack,
        heroIcon = { iconSize ->
            TimerBracketGlyph(
                modifier = Modifier
                    .size(iconSize)
                    .testTag("security_timeout_hero_icon")
            )
        },
        title = stringResource(R.string.security_timeout_page_title),
        titleTag = "security_timeout_title",
        subtitle = stringResource(R.string.security_timeout_page_subtitle),
        subtitleTag = "security_timeout_subtitle",
        middleContent = { isCompactWidth ->
            Column(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Card 1: Full-width Instant card
                Surface(
                    onClick = { selectedSeconds = 0L },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .testTag("timeout_card_instant"),
                    shape = RoundedCornerShape(18.dp),
                    color = if (isInstant) Color(0xFFFFEEF4) else Color(0xFFF8FAFC),
                    border = BorderStroke(
                        width = if (isInstant) 2.dp else 1.dp,
                        color = if (isInstant) Color(0xFFF43F5E) else Color(0xFFE2E8F0)
                    ),
                    shadowElevation = if (isInstant) 3.dp else 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.instant),
                                color = if (isInstant) Color(0xFFBE185D) else Color(0xFF0F172A),
                                fontSize = if (isCompactWidth) 15.sp else 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.instant_desc),
                                color = Color(0xFF64748B),
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                        if (isInstant) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFF43F5E)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Card 2: Full-width Custom Duration card -> opens Wheel Picker Bottom Sheet
                Surface(
                    onClick = { showWheelSheet = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .testTag("timeout_card_custom"),
                    shape = RoundedCornerShape(18.dp),
                    color = if (!isInstant) Color(0xFFFFEEF4) else Color(0xFFF8FAFC),
                    border = BorderStroke(
                        width = if (!isInstant) 2.dp else 1.dp,
                        color = if (!isInstant) Color(0xFFF43F5E) else Color(0xFFE2E8F0)
                    ),
                    shadowElevation = if (!isInstant) 3.dp else 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.security_custom_timeout),
                                color = if (!isInstant) Color(0xFFBE185D) else Color(0xFF0F172A),
                                fontSize = if (isCompactWidth) 15.sp else 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (!isInstant) formatTimeout(selectedSeconds) else stringResource(R.string.security_custom_timeout_desc),
                                color = if (!isInstant) Color(0xFFBE185D) else Color(0xFF64748B),
                                fontSize = 12.5.sp,
                                fontWeight = if (!isInstant) FontWeight.SemiBold else FontWeight.Normal,
                                lineHeight = 16.sp
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = null,
                                tint = if (!isInstant) Color(0xFFF43F5E) else Color(0xFF64748B),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (!isInstant) Color(0xFFF43F5E) else Color(0xFF94A3B8),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        primaryButtonText = stringResource(R.string.security_timeout_save_cta),
        primaryButtonTag = "security_timeout_save_button",
        onPrimaryClick = { onSaveTimeout(selectedSeconds) }
    )

    if (showWheelSheet) {
        TimeoutWheelPickerSheet(
            initialSeconds = selectedSeconds,
            onDismiss = { showWheelSheet = false },
            onConfirm = { totalSecs ->
                selectedSeconds = totalSecs
                showWheelSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeoutWheelPickerSheet(
    initialSeconds: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pickerHours by remember(initialSeconds) {
        mutableIntStateOf((initialSeconds / 3600).toInt().coerceIn(0, 12))
    }
    var pickerMinutes by remember(initialSeconds) {
        mutableIntStateOf(
            ((initialSeconds % 3600) / 60).toInt().let { mins ->
                if (mins == 0 && (initialSeconds / 3600) == 0L) 5 else mins.coerceIn(0, 59)
            }
        )
    }

    val hours = remember { (0..12).toList() }
    val minutes = remember { (0..59).toList() }

    val formattedPreview = remember(pickerHours, pickerMinutes) {
        val effectiveTotalMins = (pickerHours * 60 + pickerMinutes).coerceAtLeast(1)
        val displayH = effectiveTotalMins / 60
        val displayM = effectiveTotalMins % 60
        when {
            displayH > 0 && displayM > 0 -> "${displayH}h ${String.format(Locale.US, "%02d", displayM)}min"
            displayH > 0 -> "${displayH}h"
            else -> "${displayM}min"
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = NavyDark.copy(alpha = 0.2f)) },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("timeout_wheel_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 4.dp, bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.security_timeout_picker_title),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PinkPrimary.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = formattedPreview,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PinkPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close_btn),
                        tint = TextLight,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.security_timeout_hours),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextLight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.security_timeout_minutes),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextLight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 2-Column Wheel Area (Hours | Minutes) cloning BirthdayWheelPickerSheet
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(PinkPrimary.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .border(1.dp, PinkPrimary.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DateWheelColumn(
                        items = hours,
                        selectedItem = pickerHours,
                        onItemSelected = { pickerHours = it },
                        labelProvider = { h -> String.format(Locale.US, "%02d", h) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wheel_hours_column")
                    )

                    DateWheelColumn(
                        items = minutes,
                        selectedItem = pickerMinutes,
                        onItemSelected = { pickerMinutes = it },
                        labelProvider = { m -> String.format(Locale.US, "%02d", m) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wheel_minutes_column")
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("wheel_picker_cancel_button")
                ) {
                    Text(
                        text = stringResource(R.string.cancel_btn),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextLight
                    )
                }

                Button(
                    onClick = {
                        val totalSecs = (pickerHours * 3600L + pickerMinutes * 60L).coerceAtLeast(60L)
                        onConfirm(totalSecs)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PinkPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("wheel_picker_save_button")
                ) {
                    Text(
                        text = stringResource(R.string.save_btn),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SecurityLightPageShell(
    onBack: () -> Unit,
    heroIcon: @Composable (iconSize: androidx.compose.ui.unit.Dp) -> Unit,
    title: String,
    titleTag: String,
    subtitle: String,
    subtitleTag: String,
    middleContent: @Composable (isCompactWidth: Boolean) -> Unit,
    primaryButtonText: String,
    primaryButtonTag: String,
    onPrimaryClick: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(view) {
        val window = context.findSecurityActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        if (controller != null) {
            controller.isAppearanceLightStatusBars = true
            controller.isAppearanceLightNavigationBars = true
        }
        onDispose {
            if (controller != null) {
                if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
                if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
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
            // Top minimal back control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, Color(0xFFFBCFE8)),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("security_subpage_back_button")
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

            // Scrollable upper + middle body for safety on compact screens while anchoring single primary CTA at bottom
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (isCompactWidth) 20.dp else 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(if (isCompactHeight) 14.dp else 36.dp))

                val iconSize = when {
                    isCompactHeight -> 68.dp
                    isCompactWidth -> 74.dp
                    else -> 86.dp
                }
                heroIcon(iconSize)

                Spacer(modifier = Modifier.height(if (isCompactHeight) 22.dp else 34.dp))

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
                    text = title,
                    color = Color(0xFF0F172A),
                    fontSize = titleSize,
                    lineHeight = titleLineHeight,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .testTag(titleTag)
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 14.dp))

                Text(
                    text = subtitle,
                    color = Color(0xFF475569),
                    fontSize = if (isCompactWidth) 14.sp else 15.5.sp,
                    lineHeight = if (isCompactWidth) 20.sp else 23.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .testTag(subtitleTag)
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 18.dp else 24.dp))

                middleContent(isCompactWidth)

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Bottom Primary Pill CTA ONLY (strictly no "Not now" / "later" secondary button)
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
                    onClick = onPrimaryClick,
                    modifier = Modifier
                        .widthIn(max = 500.dp)
                        .fillMaxWidth()
                        .height(if (isCompactHeight) 54.dp else 58.dp)
                        .testTag(primaryButtonTag),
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
                            text = primaryButtonText,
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

/**
 * Light-theme pink stromal canvas matching the auth welcome aesthetic:
 * pure white base with an upper luminous pink stromal bloom + subtle bottom thermal wisps.
 */
@Composable
fun PinkLightStromalBackground(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pinkLightStromal")

    val phaseA by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lightStromalA"
    )
    val phaseB by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "lightStromalB"
    )
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lightStromalBreath"
    )

    val grainPoints = remember {
        val rng = Random(20261209)
        List(520) {
            SecurityLightGrain(
                nx = rng.nextFloat(),
                ny = rng.nextFloat(),
                radiusPx = 0.65f + rng.nextFloat() * 1.0f,
                alpha = 0.02f + rng.nextFloat() * 0.035f
            )
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val baseDim = maxOf(w, h)

        // Crisp luminous white base
        drawRect(color = Color.White)

        // Top-center vibrant pink aurora envelope fading cleanly into white
        val mainCenter = Offset(
            x = w * 0.50f + sin(phaseA) * w * 0.05f,
            y = h * 0.14f + cos(phaseB) * h * 0.03f
        )
        withTransform({
            rotate(degrees = -16f + sin(phaseB) * 5f, pivot = mainCenter)
            scale(scaleX = 1.15f, scaleY = 0.92f, pivot = mainCenter)
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFF5C97).copy(alpha = 0.44f + 0.06f * breath),
                        0.28f to Color(0xFFFF9EC2).copy(alpha = 0.36f),
                        0.58f to Color(0xFFFFD6E5).copy(alpha = 0.24f),
                        0.82f to Color(0xFFFFF0F6).copy(alpha = 0.12f),
                        1.0f to Color.Transparent
                    ),
                    center = mainCenter,
                    radius = baseDim * 0.62f
                ),
                center = mainCenter,
                radius = baseDim * 0.62f
            )
        }

        // Secondary diagonal upper-right stromal plume
        val upperRightCenter = Offset(
            x = w * 0.72f + cos(phaseA) * w * 0.06f,
            y = h * 0.08f + sin(phaseA) * h * 0.04f
        )
        withTransform({
            rotate(degrees = -26f + cos(phaseA) * 5f, pivot = upperRightCenter)
            scale(scaleX = 0.78f, scaleY = 1.24f, pivot = upperRightCenter)
        }) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFF43F5E).copy(alpha = 0.28f),
                        0.45f to Color(0xFFFF85B3).copy(alpha = 0.18f),
                        1.0f to Color.Transparent
                    ),
                    center = upperRightCenter,
                    radius = baseDim * 0.46f
                ),
                center = upperRightCenter,
                radius = baseDim * 0.46f
            )
        }

        // Soft glowing blush core centered behind the geometric icon
        val iconHaloCenter = Offset(
            x = w * 0.50f + cos(phaseB) * w * 0.03f,
            y = h * 0.23f + sin(phaseA) * h * 0.02f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFFFFB3CE).copy(alpha = 0.36f + 0.06f * breath),
                    0.45f to Color(0xFFFFDDE9).copy(alpha = 0.22f),
                    1.0f to Color.Transparent
                ),
                center = iconHaloCenter,
                radius = baseDim * (0.34f + 0.02f * breath)
            ),
            center = iconHaloCenter,
            radius = baseDim * (0.34f + 0.02f * breath)
        )

        // Subtle atmospheric film grain in the upper pink glow
        for (pt in grainPoints) {
            if (pt.ny <= 0.52f) {
                drawCircle(
                    color = Color(0xFFBE185D).copy(alpha = pt.alpha),
                    radius = pt.radiusPx,
                    center = Offset(pt.nx * w, pt.ny * h)
                )
            }
        }

        // Soft wobbling pink thermal wisp near bottom corners
        val bottomWisp = Offset(
            x = w * (0.28f + 0.14f * sin(phaseA)),
            y = h * (0.90f + 0.03f * cos(phaseB))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFFFF9EC2).copy(alpha = 0.14f),
                    0.6f to Color(0xFFFFDFEB).copy(alpha = 0.08f),
                    1.0f to Color.Transparent
                ),
                center = bottomWisp,
                radius = baseDim * 0.28f
            ),
            center = bottomWisp,
            radius = baseDim * 0.28f
        )
    }
}

@Composable
private fun BiometricBracketGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.085f
        val cornerLen = w * 0.23f
        val inset = strokeWidth * 0.55f
        val inkColor = Color(0xFF141219)
        val pinkAccent = Color(0xFFF43F5E)

        val strokeStyle = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        // Four corner scan brackets
        val bracketsPath = Path().apply {
            // Top-left
            moveTo(inset, inset + cornerLen)
            lineTo(inset, inset + cornerLen * 0.36f)
            quadraticTo(inset, inset, inset + cornerLen * 0.36f, inset)
            lineTo(inset + cornerLen, inset)

            // Top-right
            moveTo(w - inset - cornerLen, inset)
            lineTo(w - inset - cornerLen * 0.36f, inset)
            quadraticTo(w - inset, inset, w - inset, inset + cornerLen * 0.36f)
            lineTo(w - inset, inset + cornerLen)

            // Bottom-right
            moveTo(w - inset, h - inset - cornerLen)
            lineTo(w - inset, h - inset - cornerLen * 0.36f)
            quadraticTo(w - inset, h - inset, w - inset - cornerLen * 0.36f, h - inset)
            lineTo(w - inset - cornerLen, h - inset)

            // Bottom-left
            moveTo(inset + cornerLen, h - inset)
            lineTo(inset + cornerLen * 0.36f, h - inset)
            quadraticTo(inset, h - inset, inset, h - inset - cornerLen * 0.36f)
            lineTo(inset, h - inset - cornerLen)
        }
        drawPath(path = bracketsPath, color = inkColor, style = strokeStyle)

        // Inner biometric face/glance emblem (matching reference silhouette)
        // Left & right eyes
        drawLine(
            color = inkColor,
            start = Offset(w * 0.34f, h * 0.36f),
            end = Offset(w * 0.34f, h * 0.46f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = inkColor,
            start = Offset(w * 0.66f, h * 0.36f),
            end = Offset(w * 0.66f, h * 0.46f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        // Center nose bridge in subtle pink accent
        val nosePath = Path().apply {
            moveTo(w * 0.50f, h * 0.36f)
            lineTo(w * 0.50f, h * 0.53f)
            quadraticTo(w * 0.50f, h * 0.57f, w * 0.44f, h * 0.57f)
        }
        drawPath(path = nosePath, color = pinkAccent, style = strokeStyle)

        // Warm smile arc
        val smilePath = Path().apply {
            moveTo(w * 0.36f, h * 0.67f)
            quadraticTo(w * 0.50f, h * 0.76f, w * 0.64f, h * 0.67f)
        }
        drawPath(path = smilePath, color = inkColor, style = strokeStyle)
    }
}

@Composable
private fun TimerBracketGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.08f
        val inkColor = Color(0xFF141219)
        val pinkAccent = Color(0xFFF43F5E)

        val strokeStyle = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        val center = Offset(w * 0.5f, h * 0.5f)
        val radius = (w * 0.5f) - strokeWidth

        // Scaled circular clock face filling the canvas (four edges/brackets removed)
        drawCircle(
            color = inkColor,
            center = center,
            radius = radius,
            style = strokeStyle
        )

        // 12, 3, 6, 9 hour tick marks
        val tickInset = strokeWidth * 1.2f
        val tickLength = w * 0.09f
        // 12 o'clock tick
        drawLine(
            color = inkColor.copy(alpha = 0.45f),
            start = Offset(center.x, center.y - radius + tickInset),
            end = Offset(center.x, center.y - radius + tickInset + tickLength),
            strokeWidth = strokeWidth * 0.75f,
            cap = StrokeCap.Round
        )
        // 6 o'clock tick
        drawLine(
            color = inkColor.copy(alpha = 0.45f),
            start = Offset(center.x, center.y + radius - tickInset),
            end = Offset(center.x, center.y + radius - tickInset - tickLength),
            strokeWidth = strokeWidth * 0.75f,
            cap = StrokeCap.Round
        )
        // 3 o'clock tick
        drawLine(
            color = inkColor.copy(alpha = 0.45f),
            start = Offset(center.x + radius - tickInset, center.y),
            end = Offset(center.x + radius - tickInset - tickLength, center.y),
            strokeWidth = strokeWidth * 0.75f,
            cap = StrokeCap.Round
        )
        // 9 o'clock tick
        drawLine(
            color = inkColor.copy(alpha = 0.45f),
            start = Offset(center.x - radius + tickInset, center.y),
            end = Offset(center.x - radius + tickInset + tickLength, center.y),
            strokeWidth = strokeWidth * 0.75f,
            cap = StrokeCap.Round
        )

        // Center pivot dot in pink
        drawCircle(
            color = pinkAccent,
            center = center,
            radius = strokeWidth * 0.95f
        )

        // Hour hand pointing to ~10 o'clock
        drawLine(
            color = inkColor,
            start = center,
            end = Offset(center.x - radius * 0.38f, center.y - radius * 0.32f),
            strokeWidth = strokeWidth * 1.1f,
            cap = StrokeCap.Round
        )

        // Minute hand pointing to ~2 o'clock in pink accent
        drawLine(
            color = pinkAccent,
            start = center,
            end = Offset(center.x + radius * 0.46f, center.y - radius * 0.52f),
            strokeWidth = strokeWidth * 0.95f,
            cap = StrokeCap.Round
        )
    }
}

private tailrec fun Context.findSecurityActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findSecurityActivity()
    else -> null
}
