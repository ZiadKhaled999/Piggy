package com.oryno.piggy_ledger.ui.photoeditor

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.PinkPrimaryContainer
import com.oryno.piggy_ledger.ui.theme.RoseTintSoft
import com.oryno.piggy_ledger.ui.theme.SlateBorder
import com.oryno.piggy_ledger.ui.theme.SlateSubtle
import com.oryno.piggy_ledger.ui.theme.TextLight
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Top Chrome matching Screenshots 1, 3, 4, 5 in Piggy Ledger Light Pink Mist style.
 */
@Composable
fun PhotoEditorTopUtilityBar(
    subMode: EditorSubMode,
    canUndo: Boolean,
    canRedo: Boolean,
    isMirrored: Boolean,
    straightenDegrees: Float,
    aspectPreset: CropAspectPreset,
    onCloseClick: () -> Unit,
    onUndoClick: () -> Unit,
    onRedoClick: () -> Unit,
    onToggleStraightenClick: () -> Unit,
    onOpenAspectSheetClick: () -> Unit,
    onMirrorClick: () -> Unit,
    onRotate90Click: () -> Unit,
    onOpenPerspectiveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Row 1: Close X (left) & Undo/Redo (right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FrostedCirclePillButton(
                icon = Icons.Default.Close,
                contentDescription = stringResource(R.string.photo_editor_cancel),
                onClick = onCloseClick,
                testTag = "photo_editor_top_close"
            )

            if (subMode == EditorSubMode.MAIN_CROP) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FrostedCirclePillButton(
                        icon = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.action_undo),
                        enabled = canUndo,
                        onClick = onUndoClick,
                        testTag = "photo_editor_undo"
                    )
                    FrostedCirclePillButton(
                        icon = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = stringResource(R.string.action_redo),
                        enabled = canRedo,
                        onClick = onRedoClick,
                        testTag = "photo_editor_redo"
                    )
                }
            }
        }

        // Row 2: Utility bar (Straighten left; Aspect Sheet, Mirror, Rotate 90°, Perspective right)
        if (subMode != EditorSubMode.PERSPECTIVE_QUAD) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (subMode == EditorSubMode.MAIN_CROP) {
                    FrostedCirclePillButton(
                        icon = Icons.Default.Straighten,
                        contentDescription = stringResource(R.string.photo_tool_straighten),
                        isActive = abs(straightenDegrees) >= 0.5f,
                        onClick = onToggleStraightenClick,
                        testTag = "photo_editor_top_straighten"
                    )
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Aspect ratio selector pill -> always opens BottomSheet
                    Surface(
                        onClick = onOpenAspectSheetClick,
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.90f),
                        border = BorderStroke(
                            1.dp,
                            if (aspectPreset != CropAspectPreset.FREEFORM) PinkPrimary.copy(alpha = 0.45f)
                            else RoseTintSoft
                        ),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                            .testTag("photo_editor_aspect_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AspectRatio,
                                contentDescription = stringResource(R.string.aspect_ratio_label),
                                tint = NavyDark,
                                modifier = Modifier.size(20.dp)
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = TextLight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    FrostedCirclePillButton(
                        icon = Icons.Default.Flip,
                        contentDescription = stringResource(R.string.photo_tool_mirror),
                        isActive = isMirrored,
                        onClick = onMirrorClick,
                        testTag = "photo_editor_top_mirror"
                    )

                    FrostedCirclePillButton(
                        icon = Icons.Default.Rotate90DegreesCw,
                        contentDescription = stringResource(R.string.photo_tool_rotate),
                        onClick = onRotate90Click,
                        testTag = "photo_editor_top_rotate"
                    )

                    if (subMode == EditorSubMode.STRAIGHTEN_FRAMING) {
                        FrostedCirclePillButton(
                            icon = Icons.Default.CropFree,
                            contentDescription = stringResource(R.string.photo_tool_perspective),
                            onClick = onOpenPerspectiveClick,
                            testTag = "photo_editor_top_perspective"
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tactile horizontal Framing / Straighten tick-ruler matching Screenshot 5 in Light Pink Mist theme.
 */
@Composable
fun StraightenRulerScrubber(
    degrees: Float,
    onDragStart: () -> Unit,
    onDegreesChange: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dpPerDegree = 6.dp
    val pxPerDegree = with(density) { dpPerDegree.toPx() }
    val roundedDeg = degrees.roundToInt()

    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, PinkPrimaryContainer),
        shadowElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("photo_editor_straighten_ruler")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(38.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = if (roundedDeg > 0) "+$roundedDeg" else "$roundedDeg",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (roundedDeg == 0) NavyDark else PinkPrimary
                )
            }

            val currentDegrees by rememberUpdatedState(degrees)
            val currentOnDragStart by rememberUpdatedState(onDragStart)
            val currentOnDegreesChange by rememberUpdatedState(onDegreesChange)
            val currentOnDragEnd by rememberUpdatedState(onDragEnd)

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                currentOnDragStart()
                                currentOnDegreesChange(0f)
                                currentOnDragEnd()
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        var accumDeg = currentDegrees
                        var lastInt = currentDegrees.roundToInt()
                        detectDragGestures(
                            onDragStart = {
                                accumDeg = currentDegrees
                                lastInt = currentDegrees.roundToInt()
                                currentOnDragStart()
                            },
                            onDragEnd = { currentOnDragEnd() },
                            onDragCancel = { currentOnDragEnd() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val rawNext = (accumDeg - dragAmount.x / pxPerDegree).coerceIn(-45f, 45f)
                                accumDeg = rawNext
                                val snapped = if (abs(rawNext) < 0.65f) 0f else rawNext
                                val newInt = snapped.roundToInt()
                                if (newInt != lastInt) {
                                    lastInt = newInt
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                currentOnDegreesChange(snapped)
                            }
                        )
                    }
            ) {
                val centerX = size.width / 2f
                val midY = size.height / 2f

                // Draw scrolling -45°..+45° ticks
                for (deg in -45..45 step 2) {
                    val x = centerX + (deg - degrees) * pxPerDegree
                    if (x < 4f || x > size.width - 4f) continue
                    val isMajor = deg % 10 == 0
                    val halfTickH = if (isMajor) 10.dp.toPx() else 5.dp.toPx()
                    val distRatio = (abs(x - centerX) / (size.width / 2f)).coerceIn(0f, 1f)
                    val fadeAlpha = (1f - distRatio * 0.75f).coerceIn(0.15f, 1f)
                    val tickColor = if (deg == 0) {
                        PinkPrimary.copy(alpha = fadeAlpha)
                    } else if (isMajor) {
                        NavyDark.copy(alpha = 0.55f * fadeAlpha)
                    } else {
                        SlateSubtle.copy(alpha = 0.65f * fadeAlpha)
                    }
                    drawLine(
                        color = tickColor,
                        start = Offset(x, midY - halfTickH),
                        end = Offset(x, midY + halfTickH),
                        strokeWidth = if (isMajor) 1.75.dp.toPx() else 1.25.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Fixed center indicator needle
                drawLine(
                    color = PinkPrimary,
                    start = Offset(centerX, 2.dp.toPx()),
                    end = Offset(centerX, size.height - 2.dp.toPx()),
                    strokeWidth = 2.25.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Bottom Dock matching Screenshots 1, 2, 4, 5 in Light Pink Mist Theme.
 */
@Composable
fun PhotoEditorBottomDock(
    subMode: EditorSubMode,
    activeTool: EditorTool,
    isMirrored: Boolean,
    hasModifications: Boolean,
    isReady: Boolean,
    isProcessing: Boolean,
    straightenDegrees: Float,
    onToolSelected: (EditorTool) -> Unit,
    onHoldOriginalChanged: (Boolean) -> Unit,
    onStraightenDragStart: () -> Unit,
    onStraightenChange: (Float) -> Unit,
    onStraightenDragEnd: () -> Unit,
    onResetClick: () -> Unit,
    onCancelClick: () -> Unit,
    onConfirmClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // "Tap and hold to see original" pill (Screenshot 2) shown whenever modified or in sub-mode
        if (hasModifications || subMode != EditorSubMode.MAIN_CROP) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, RoseTintSoft),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onHoldOriginalChanged(true)
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    onHoldOriginalChanged(false)
                                }
                            }
                        )
                    }
                    .testTag("photo_editor_hold_original")
            ) {
                Text(
                    text = stringResource(R.string.photo_editor_hold_original),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = NavyDark,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }

        when (subMode) {
            EditorSubMode.MAIN_CROP -> {
                // Horizontal Tool Carousel with label ABOVE rounded card (Screenshots 1 & 4)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    EditorTool.entries.forEach { tool ->
                        val isActive = when (tool) {
                            EditorTool.MIRROR -> isMirrored
                            EditorTool.STRAIGHTEN -> abs(straightenDegrees) >= 0.5f
                            else -> activeTool == tool
                        }
                        EditorToolTile(
                            label = stringResource(tool.labelRes),
                            icon = toolIcon(tool),
                            isActive = isActive,
                            enabled = isReady && !isProcessing,
                            onClick = { onToolSelected(tool) },
                            testTag = "photo_tool_${tool.name.lowercase()}"
                        )
                    }
                }
            }

            EditorSubMode.STRAIGHTEN_FRAMING -> {
                Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                    StraightenRulerScrubber(
                        degrees = straightenDegrees,
                        onDragStart = onStraightenDragStart,
                        onDegreesChange = onStraightenChange,
                        onDragEnd = onStraightenDragEnd
                    )
                }
            }

            EditorSubMode.PERSPECTIVE_QUAD -> {
                // No extra bar needed; perspective quad + hold original pill sit above X / Reset / Check
            }
        }

        // Bottom X / Center / Check Row (Screenshots 2 & 5)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FrostedCirclePillButton(
                icon = Icons.Default.Close,
                contentDescription = stringResource(R.string.photo_editor_cancel),
                onClick = onCancelClick,
                sizeDp = 50,
                testTag = "photo_editor_bottom_cancel"
            )

            when (subMode) {
                EditorSubMode.STRAIGHTEN_FRAMING -> {
                    Text(
                        text = stringResource(R.string.photo_editor_framing),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NavyDark
                    )
                }
                EditorSubMode.PERSPECTIVE_QUAD, EditorSubMode.MAIN_CROP -> {
                    Surface(
                        onClick = onResetClick,
                        enabled = hasModifications,
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 72.dp, minHeight = 48.dp)
                            .testTag("photo_editor_reset_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.reset_transform_label),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasModifications) NavyDark else SlateSubtle
                            )
                        }
                    }
                }
            }

            Surface(
                onClick = onConfirmClick,
                enabled = isReady && !isProcessing,
                shape = CircleShape,
                color = if (isReady) PinkPrimary else PinkPrimary.copy(alpha = 0.45f),
                shadowElevation = if (isReady) 4.dp else 0.dp,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("photo_editor_done_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.photo_editor_save),
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorToolTile(
    label: String,
    icon: ImageVector,
    isActive: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    testTag: String
) {
    val bgColor by animateColorAsState(
        targetValue = if (isActive) RoseTintSoft else Color.White.copy(alpha = 0.90f),
        label = "toolTileBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) PinkPrimary else SlateBorder,
        label = "toolTileBorder"
    )
    val contentTint by animateColorAsState(
        targetValue = when {
            !enabled -> SlateSubtle
            isActive -> PinkPrimary
            else -> NavyDark
        },
        label = "toolTileTint"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            color = contentTint,
            maxLines = 1
        )
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(18.dp),
            color = bgColor,
            border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
            shadowElevation = if (isActive) 3.dp else 1.dp,
            modifier = Modifier
                .size(width = 78.dp, height = 54.dp)
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentTint,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
    }
}

@Composable
private fun FrostedCirclePillButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isActive: Boolean = false,
    sizeDp: Int = 48,
    testTag: String? = null
) {
    val bgColor = when {
        isActive -> RoseTintSoft
        else -> Color.White.copy(alpha = 0.90f)
    }
    val borderColor = when {
        isActive -> PinkPrimary.copy(alpha = 0.6f)
        else -> RoseTintSoft
    }
    val iconTint = when {
        !enabled -> SlateSubtle.copy(alpha = 0.55f)
        isActive -> PinkPrimary
        else -> NavyDark
    }

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 2.dp,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(sizeDp.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

private fun toolIcon(tool: EditorTool): ImageVector = when (tool) {
    EditorTool.CROP -> Icons.Default.Crop
    EditorTool.STRAIGHTEN -> Icons.Default.Straighten
    EditorTool.ROTATE -> Icons.Default.Rotate90DegreesCw
    EditorTool.PERSPECTIVE -> Icons.Default.CropFree
    EditorTool.MIRROR -> Icons.Default.Flip
}
