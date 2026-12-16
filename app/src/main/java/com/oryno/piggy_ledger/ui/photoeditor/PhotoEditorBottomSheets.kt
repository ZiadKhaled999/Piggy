package com.oryno.piggy_ledger.ui.photoeditor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.oryno.piggy_ledger.ui.theme.SlatePageBg
import com.oryno.piggy_ledger.ui.theme.TextLight

/**
 * Bottom sheet menu for selecting any of the 11 aspect ratios (Screenshot 3)
 * plus toggling the circular profile avatar preview guide.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AspectRatioBottomSheet(
    selectedPreset: CropAspectPreset,
    showCircleGuide: Boolean,
    onSelectPreset: (CropAspectPreset) -> Unit,
    onToggleCircleGuide: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        dragHandle = { BottomSheetDefaults.DragHandle(color = PinkPrimary.copy(alpha = 0.35f)) },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("photo_editor_aspect_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.photo_editor_aspect_sheet_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyDark
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("aspect_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close_btn),
                        tint = TextLight,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Profile Circle Guide switch card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RoseTintSoft.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, PinkPrimaryContainer.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.photo_editor_circle_guide),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NavyDark
                        )
                        Text(
                            text = stringResource(R.string.photo_editor_circle_guide_desc),
                            fontSize = 12.sp,
                            color = TextLight
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = showCircleGuide,
                        onCheckedChange = onToggleCircleGuide,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PinkPrimary,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = SlateBorder
                        ),
                        modifier = Modifier.testTag("aspect_sheet_circle_guide_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Scrollable list of all 11 aspect ratios
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CropAspectPreset.entries.forEach { preset ->
                    val isSelected = preset == selectedPreset
                    val label = stringResource(preset.labelRes)
                    Surface(
                        onClick = { onSelectPreset(preset) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) RoseTintSoft else SlatePageBg,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) PinkPrimary else SlateBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("aspect_preset_${preset.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AspectPreviewBadge(
                                preset = preset,
                                isSelected = isSelected
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = label,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) PinkPrimary else NavyDark,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(PinkPrimary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AspectPreviewBadge(
    preset: CropAspectPreset,
    isSelected: Boolean
) {
    val borderColor = if (isSelected) PinkPrimary else TextLight
    val fillColor = if (isSelected) PinkPrimary.copy(alpha = 0.14f) else Color.White

    val (wDp, hDp) = when (preset) {
        CropAspectPreset.FREEFORM -> 22.dp to 16.dp
        CropAspectPreset.ORIGINAL -> 22.dp to 17.dp
        CropAspectPreset.SQUARE -> 18.dp to 18.dp
        CropAspectPreset.RATIO_5_4 -> 20.dp to 16.dp
        CropAspectPreset.RATIO_4_3 -> 20.dp to 15.dp
        CropAspectPreset.RATIO_3_2 -> 21.dp to 14.dp
        CropAspectPreset.RATIO_16_9 -> 22.dp to 12.5.dp
        CropAspectPreset.RATIO_4_5 -> 16.dp to 20.dp
        CropAspectPreset.RATIO_3_4 -> 15.dp to 20.dp
        CropAspectPreset.RATIO_2_3 -> 14.dp to 21.dp
        CropAspectPreset.RATIO_9_16 -> 12.5.dp to 22.dp
    }

    Box(
        modifier = Modifier.size(26.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = wDp, height = hDp)
                .background(fillColor, RoundedCornerShape(4.dp))
                .border(1.5.dp, borderColor, RoundedCornerShape(4.dp))
        )
    }
}
