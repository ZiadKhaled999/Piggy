package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.NavyDark
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BirthdayWheelPickerSheet(
    initialDate: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val currentCalendar = remember { Calendar.getInstance() }
    val currentYear = remember { currentCalendar.get(Calendar.YEAR) }
    val minYear = 1920

    val initialParts = remember(initialDate) {
        parseBirthDate(initialDate, minYear, currentYear)
    }

    var selectedYear by remember { mutableIntStateOf(initialParts.first) }
    var selectedMonth by remember { mutableIntStateOf(initialParts.second) } // 1..12
    var selectedDay by remember { mutableIntStateOf(initialParts.third) }

    val years = remember(minYear, currentYear) { (minYear..currentYear).toList() }
    val months = remember { (1..12).toList() }
    val shortMonthNames = remember {
        val symbols = DateFormatSymbols.getInstance(Locale.getDefault()).shortMonths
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

    val formattedPreview = remember(selectedYear, selectedMonth, selectedDay, maxDaysInMonth) {
        String.format(Locale.US, "%04d-%02d-%02d", selectedYear, selectedMonth, selectedDay.coerceAtMost(maxDaysInMonth))
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = Color(0xFFDDE2E8),
                width = 36.dp,
                height = 4.dp
            )
        },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("birthday_wheel_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss)
                        .testTag("birthday_wheel_cancel_button"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = stringResource(R.string.cancel_btn),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF64748B)
                    )
                }

                Text(
                    text = stringResource(R.string.profile_select_birthday),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )

                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onConfirm(formattedPreview) }
                        .testTag("birthday_wheel_save_button"),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Text(
                        text = stringResource(R.string.security_timeout_picker_done),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE11D48)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3-Column Wheel Area (Day | Month | Year) matching TimeoutWheelPickerSheet styling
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
                        .background(Color(0xFFF3F4F6), RoundedCornerShape(14.dp))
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
                        labelProvider = { d -> String.format(Locale.US, "%02d", d) },
                        selectedTextColor = Color(0xFF0F172A),
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("birthday_wheel_day")
                    )

                    DateWheelColumn(
                        items = months,
                        selectedItem = selectedMonth,
                        onItemSelected = { selectedMonth = it },
                        labelProvider = { m -> shortMonthNames[m - 1] },
                        selectedTextColor = Color(0xFF0F172A),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("birthday_wheel_month")
                    )

                    DateWheelColumn(
                        items = years,
                        selectedItem = selectedYear,
                        onItemSelected = { selectedYear = it },
                        labelProvider = { it.toString() },
                        selectedTextColor = Color(0xFF0F172A),
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("birthday_wheel_year")
                    )
                }
            }
        }
    }
}

@Composable
internal fun <T> DateWheelColumn(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    labelProvider: (T) -> String,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center,
    contentAlignment: Alignment = Alignment.Center,
    selectedTextColor: Color = NavyDark
) {
    val itemHeight = 44.dp
    val initialIndex = remember(items.size) {
        items.indexOf(selectedItem).coerceAtLeast(0)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val coroutineScope = rememberCoroutineScope()

    val centeredIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) {
                listState.firstVisibleItemIndex
            } else {
                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                visibleItems.minByOrNull { item ->
                    abs((item.offset + item.size / 2) - viewportCenter)
                }?.index ?: listState.firstVisibleItemIndex
            }
        }
    }

    LaunchedEffect(centeredIndex, items.size) {
        if (centeredIndex in items.indices) {
            val item = items[centeredIndex]
            if (item != selectedItem) {
                onItemSelected(item)
            }
        }
    }

    LaunchedEffect(selectedItem, items.size) {
        val targetIndex = items.indexOf(selectedItem)
        if (targetIndex in items.indices && !listState.isScrollInProgress && targetIndex != centeredIndex) {
            listState.scrollToItem(targetIndex)
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = snapFlingBehavior,
        contentPadding = PaddingValues(vertical = 88.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.height(220.dp)
    ) {
        items(count = items.size) { index ->
            val distance = abs(index - centeredIndex)
            val textColor = when (distance) {
                0 -> selectedTextColor
                1 -> selectedTextColor.copy(alpha = 0.48f)
                else -> Color(0xFF94A3B8).copy(alpha = 0.55f)
            }
            val textSize = when (distance) {
                0 -> 18.sp
                1 -> 15.sp
                else -> 13.sp
            }
            val weight = if (distance == 0) FontWeight.Bold else FontWeight.Medium

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        coroutineScope.launch {
                            listState.animateScrollToItem(index)
                        }
                    },
                contentAlignment = contentAlignment
            ) {
                Text(
                    text = labelProvider(items[index]),
                    color = textColor,
                    fontSize = textSize,
                    fontWeight = weight,
                    textAlign = textAlign,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal fun parseBirthDate(raw: String, minYear: Int, maxYear: Int): Triple<Int, Int, Int> {
    val defaultYear = (maxYear - 25).coerceIn(minYear, maxYear)
    val parts = raw.trim().split("-")
    if (parts.size == 3) {
        val y = parts[0].toIntOrNull()?.coerceIn(minYear, maxYear)
        val m = parts[1].toIntOrNull()?.coerceIn(1, 12)
        val d = parts[2].toIntOrNull()
        if (y != null && m != null && d != null) {
            return Triple(y, m, d.coerceIn(1, daysInMonth(y, m)))
        }
    }
    return Triple(defaultYear, 1, 1)
}

internal fun daysInMonth(year: Int, month: Int): Int {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}
