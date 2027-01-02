package com.oryno.piggy_ledger.ui

import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Comment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.graphics.Bitmap
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.AchievementBadgeState
import com.oryno.piggy_ledger.data.AchievementsManager
import com.oryno.piggy_ledger.data.StreakManager
import com.oryno.piggy_ledger.ui.components.AchievementUnlockedBottomSheet
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import androidx.compose.ui.res.stringResource
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun StreakAchievementsScreen(
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val reactiveStreakCount by viewModel.streakCount.collectAsStateWithLifecycle()
    val streakUpdateTick by StreakManager.streakUpdates.collectAsStateWithLifecycle()

    val streakPair = remember(reactiveStreakCount, streakUpdateTick) { StreakManager.getStreakAndFrozenDates(context) }
    val currentStreak = streakPair.first
    val frozenDates = streakPair.second
    val longestStreak = remember(currentStreak, streakUpdateTick) { StreakManager.getLongestStreak(context) }
    val hasActionToday = remember(currentStreak, streakUpdateTick) { StreakManager.hasActionToday(context) }
    var displayCalendar by remember { mutableStateOf(Calendar.getInstance()) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Streaks, 1 = Achievements
    val badges by AchievementsManager.badges.collectAsStateWithLifecycle()
    val appCurrency by viewModel.appCurrency.collectAsStateWithLifecycle()
    var inspectedBadge by remember { mutableStateOf<AchievementBadgeState?>(null) }

    var showShareModal by remember { mutableStateOf(false) }
    var streakBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val composition by rememberLottieComposition(LottieCompositionSpec.Asset("streak.json"))
    val lottieProgress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever
    )

    // Pulsing animation for flame glow
    val infiniteTransition = rememberInfiniteTransition(label = "FlamePulse")
    val flameScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FlameScale"
    )

    val effectiveSignupDateStr = remember(currentStreak, streakUpdateTick) {
        StreakManager.getEffectiveSignupDateStr(context)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val availH = maxHeight
        val isCompact = maxWidth < 360.dp
        val isUltraCompact = maxWidth < 340.dp
        val needsScrollFallback = availH < 600.dp

        // Scale vertical elements smoothly so everything fits on one viewport without scrolling
        val flameContainerSize = when {
            availH < 680.dp -> 100.dp
            availH < 760.dp -> 118.dp
            availH < 840.dp -> 136.dp
            else -> 156.dp
        }
        val sectionGap = when {
            availH < 700.dp -> 6.dp
            availH < 780.dp -> 8.dp
            else -> 12.dp
        }
        val rowHeight = when {
            availH < 700.dp -> 32.dp
            availH < 780.dp -> 35.dp
            availH < 860.dp -> 38.dp
            else -> 40.dp
        }
        val rowSpacing = if (availH < 760.dp) 4.dp else 6.dp
        val calendarPadV = if (availH < 740.dp) 10.dp else 12.dp
        val shareBtnHeight = if (availH < 720.dp) 48.dp else 52.dp

        val columnModifier = Modifier
            .fillMaxSize()
            .let { if (selectedTab == 0 && needsScrollFallback) it.verticalScroll(rememberScrollState()) else it }
            .padding(horizontal = if (isCompact) 10.dp else 14.dp)
            .padding(top = 6.dp, bottom = if (selectedTab == 0) (if (availH < 700.dp) 10.dp else 16.dp) else 0.dp)

        Column(
            modifier = columnModifier,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar (renamed to "Streaks" with minimalist Streaks / Achievements switcher below)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("streak_back_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color.White, CircleShape)
                            .border(1.dp, Color(0xFFE2E8F0), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_icon),
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                val headerTitle = stringResource(
                    if (selectedTab == 0) R.string.streaks_title else R.string.achievements_title
                )
                Text(
                    text = headerTitle,
                    color = Color(0xFF0F172A),
                    fontSize = responsiveTitleSize(20f, headerTitle),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 48.dp)
                        .testTag("streak_screen_header_title")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Minimalist Pill Tab Switcher (Streaks | Achievements)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("streak_tab_switcher"),
                shape = RoundedCornerShape(100.dp),
                color = Color(0xFFEFF3F8)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabItems = listOf(
                        stringResource(R.string.streaks_title) to "streak_tab_streaks",
                        stringResource(R.string.achievements_title) to "streak_tab_achievements"
                    )
                    val fontScale = LocalDensity.current.fontScale
                    val isUltraCompactTab = isUltraCompact
                    val tabFontDamp = if (fontScale > 1.1f) (1.1f / fontScale).coerceAtLeast(0.76f) else 1f
                    val showTabCountPill = !isUltraCompactTab && fontScale <= 1.2f
                    val tabTextSize = (when {
                        isUltraCompactTab -> 12f
                        isCompact -> 13f
                        else -> 14f
                    } * tabFontDamp).sp

                    tabItems.forEachIndexed { idx, (label, tag) ->
                        val isSelected = selectedTab == idx
                        Surface(
                            onClick = { selectedTab = idx },
                            shape = RoundedCornerShape(100.dp),
                            color = if (isSelected) Color.White else Color.Transparent,
                            shadowElevation = if (isSelected) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag(tag)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(
                                    horizontal = if (isUltraCompactTab) 6.dp else 8.dp,
                                    vertical = 10.dp
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) Color(0xFF0F172A) else Color(0xFF64748B),
                                        fontSize = tabTextSize,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (idx == 1 && badges.isNotEmpty() && showTabCountPill) {
                                        val earned = badges.count { it.isUnlocked }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    if (isSelected) Color(0xFFFFF1F2) else Color(0xFFE2E8F0),
                                                    RoundedCornerShape(100.dp)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "$earned/${badges.size}",
                                                color = if (isSelected) Color(0xFFE11D48) else Color(0xFF475569),
                                                fontSize = (10f * tabFontDamp).sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (selectedTab == 1) {
                AchievementsTabContent(
                    badges = badges,
                    onBadgeClick = { inspectedBadge = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 6.dp)
                )
            } else {

            Spacer(modifier = Modifier.height(sectionGap))

            // Hero Flame Artwork with Glow
            Box(
                modifier = Modifier.size(flameContainerSize),
                contentAlignment = Alignment.Center
            ) {
                // Glow layer 1
                Box(
                    modifier = Modifier
                        .size(flameContainerSize * 0.90f)
                        .scale(flameScale)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFF7A00).copy(alpha = 0.25f),
                                    Color(0xFFFFD54F).copy(alpha = 0.12f),
                                    Color.Transparent
                                )
                            ),
                            CircleShape
                        )
                )

                // Glow layer 2
                Box(
                    modifier = Modifier
                        .size(flameContainerSize * 0.64f)
                        .scale(flameScale * 0.98f)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFD54F).copy(alpha = 0.35f),
                                    Color(0xFFFF7A00).copy(alpha = 0.15f),
                                    Color.Transparent
                                )
                            ),
                            CircleShape
                        )
                )

                // Lottie Animation or Big 3D Flame Icon Fallback
                if (composition != null) {
                    LottieAnimation(
                        composition = composition,
                        progress = { lottieProgress },
                        modifier = Modifier
                            .size(flameContainerSize * 0.95f)
                            .scale(flameScale)
                    )
                } else {
                    Text(
                        text = "🔥",
                        fontSize = if (availH < 700.dp) 64.sp else 80.sp,
                        modifier = Modifier.scale(flameScale)
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (availH < 720.dp) 4.dp else 8.dp))

            // Streak Title (no "A week of wins!" subtitle or extra fire emoji)
            Text(
                text = stringResource(R.string.streak_days_format, currentStreak),
                fontSize = responsiveTextSize(
                    baseSp = if (availH < 720.dp) 26f else 30f,
                    text = stringResource(R.string.streak_days_format, currentStreak),
                    minSp = 21f
                ),
                fontWeight = FontWeight.Black,
                color = Color(0xFF0F172A),
                letterSpacing = (-0.5).sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(sectionGap))

            // Top Details & Legend Card:
            // Row 1 (full width): Missed | Frozen | Active
            // Row 2 (full width): Longest
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("streak_legend_card"),
                shape = RoundedCornerShape(18.dp),
                color = Color.White
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isCompact) 8.dp else 14.dp,
                                vertical = if (availH < 720.dp) 8.dp else 10.dp
                            ),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Missed
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.streak_missed),
                                contentDescription = null,
                                modifier = Modifier.size(if (isCompact) 17.dp else 19.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.streak_legend_missed),
                                fontSize = if (isCompact) 11.sp else 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFE11D48),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Frozen
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.streak_frozen),
                                contentDescription = null,
                                modifier = Modifier.size(if (isCompact) 17.dp else 19.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.streak_legend_frozen),
                                fontSize = if (isCompact) 11.sp else 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0284C7),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Active
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.streak),
                                contentDescription = null,
                                modifier = Modifier.size(if (isCompact) 17.dp else 19.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.streak_legend_active),
                                fontSize = if (isCompact) 11.sp else 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF334155),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )

                    // Longest Streak — full width row below
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isCompact) 10.dp else 14.dp,
                                vertical = if (availH < 720.dp) 7.dp else 9.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = Color(0xFFFFF7ED),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp, horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.streak_legend_longest_days, longestStreak),
                                    fontSize = if (isCompact) 12.sp else 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFC2410C),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(sectionGap))

            // Monthly Streak Calendar Grid (Border removed, full-width responsive canvas)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isCompact) 8.dp else 14.dp, vertical = calendarPadV)
                ) {
                    val monthNameFormat = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }
                    val monthTitle = monthNameFormat.format(displayCalendar.time)

                    val todayCal = Calendar.getInstance()
                    val isCurrentMonth = displayCalendar.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
                            displayCalendar.get(Calendar.MONTH) == todayCal.get(Calendar.MONTH)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val nextCal = displayCalendar.clone() as Calendar
                                nextCal.add(Calendar.MONTH, -1)
                                displayCalendar = nextCal
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("streak_prev_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.back_icon),
                                tint = Color(0xFF0F172A),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Text(
                            text = monthTitle,
                            color = Color(0xFF0F172A),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )

                        IconButton(
                            onClick = {
                                if (!isCurrentMonth) {
                                    val nextCal = displayCalendar.clone() as Calendar
                                    nextCal.add(Calendar.MONTH, 1)
                                    displayCalendar = nextCal
                                }
                            },
                            enabled = !isCurrentMonth,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("streak_next_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = if (!isCurrentMonth) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (availH < 720.dp) 6.dp else 10.dp))

                    // Day Name Headers (Mon - Sun, balanced across 7 columns)
                    val daysOfWeek = if (Locale.getDefault().language.startsWith("ar")) {
                        listOf("ن", "ث", "ر", "خ", "ج", "س", "ح")
                    } else {
                        listOf("M", "T", "W", "T", "F", "S", "S")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        daysOfWeek.forEach { dayLabel ->
                            Text(
                                text = dayLabel,
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (availH < 720.dp) 4.dp else 8.dp))

                    // Month days computation
                    val cal = displayCalendar.clone() as Calendar
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
                    val offset = (firstDayOfWeek + 5) % 7

                    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val todayStr = dateFormat.format(Calendar.getInstance().time)
                    val actionDates = remember(currentStreak, streakUpdateTick) {
                        StreakManager.getActionDates(context)
                    }

                    val totalGridCells = maxDays + offset
                    val numRows = (totalGridCells + 6) / 7

                    data class LocalDayCell(
                        val dayNum: Int,
                        val isCompleted: Boolean,
                        val isFrozen: Boolean,
                        val isToday: Boolean,
                        val isMissed: Boolean
                    )

                    val gridCells = List(totalGridCells) { index ->
                        if (index < offset || index - offset >= maxDays) {
                            null
                        } else {
                            val dayNum = index - offset + 1
                            cal.set(Calendar.DAY_OF_MONTH, dayNum)
                            val cellDateStr = dateFormat.format(cal.time)
                            val isCompleted = actionDates.contains(cellDateStr)
                            val isFrozen = frozenDates.contains(cellDateStr)
                            val isToday = cellDateStr == todayStr
                            val isMissed = StreakManager.shouldMarkDayMissed(
                                cellDateStr = cellDateStr,
                                todayStr = todayStr,
                                effectiveSignupDateStr = effectiveSignupDateStr,
                                isCompleted = isCompleted,
                                isFrozen = isFrozen
                            )
                            LocalDayCell(dayNum, isCompleted, isFrozen, isToday, isMissed)
                        }
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(rowSpacing)
                    ) {
                        for (rowIndex in 0 until numRows) {
                            val rowCells = (0 until 7).map { colIndex ->
                                val idx = rowIndex * 7 + colIndex
                                if (idx < gridCells.size) gridCells[idx] else null
                            }

                            // Contiguous streak segments in this row
                            val completedCols = (0 until 7).filter { col -> rowCells[col]?.isCompleted == true }
                            val streakSegments = mutableListOf<Pair<Int, Int>>()
                            if (completedCols.isNotEmpty()) {
                                var start = completedCols.first()
                                var prev = start
                                for (i in 1 until completedCols.size) {
                                    val curr = completedCols[i]
                                    if (curr == prev + 1) {
                                        prev = curr
                                    } else {
                                        streakSegments.add(Pair(start, prev))
                                        start = curr
                                        prev = curr
                                    }
                                }
                                streakSegments.add(Pair(start, prev))
                            }

                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(rowHeight)
                            ) {
                                val colWidth = maxWidth / 7
                                val cellSize = minOf(colWidth * 0.86f, rowHeight - 2.dp, 36.dp)

                                // Background pills for streak segments
                                streakSegments.forEach { (startCol, endCol) ->
                                    val pillWidth = colWidth * (endCol - startCol) + cellSize
                                    val startOffset = colWidth * startCol + (colWidth - cellSize) / 2
                                    Box(
                                        modifier = Modifier
                                            .offset(x = startOffset)
                                            .width(pillWidth)
                                            .height(cellSize)
                                            .align(Alignment.CenterStart)
                                            .background(Color(0xFFFFF7ED), RoundedCornerShape(cellSize / 2))
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(rowHeight),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    for (colIndex in 0 until 7) {
                                        val cell = rowCells[colIndex]
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(rowHeight),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (cell != null) {
                                                when {
                                                    cell.isCompleted -> {
                                                        Image(
                                                            painter = painterResource(id = R.drawable.streak),
                                                            contentDescription = stringResource(R.string.streak_active_label),
                                                            modifier = Modifier.size(minOf(cellSize * 0.88f, 32.dp))
                                                        )
                                                    }
                                                    cell.isFrozen -> {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(cellSize)
                                                                .background(Color(0xFFF0F9FF), CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Image(
                                                                painter = painterResource(id = R.drawable.streak_frozen),
                                                                contentDescription = stringResource(R.string.streak_frozen_label),
                                                                modifier = Modifier.size(minOf(cellSize * 0.78f, 28.dp))
                                                            )
                                                        }
                                                    }
                                                    cell.isMissed -> {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(cellSize)
                                                                .background(Color(0xFFFEF2F2), CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Image(
                                                                painter = painterResource(id = R.drawable.streak_missed),
                                                                contentDescription = stringResource(R.string.streak_missed_label),
                                                                modifier = Modifier.size(minOf(cellSize * 0.75f, 26.dp))
                                                            )
                                                        }
                                                    }
                                                    else -> {
                                                        val todayRingColor = Color(0xFFFF5518)
                                                        Box(
                                                            modifier = Modifier
                                                                .size(cellSize)
                                                                .background(
                                                                    if (cell.isToday) Color(0xFFFFF7ED) else Color(0xFFF8FAFC),
                                                                    CircleShape
                                                                ),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            if (cell.isToday) {
                                                                Canvas(modifier = Modifier.fillMaxSize()) {
                                                                    val strokePx = if (isCompact) 1.7.dp.toPx() else 2.dp.toPx()
                                                                    val dashPx = if (isCompact) 3.4.dp.toPx() else 4.dp.toPx()
                                                                    val gapPx = if (isCompact) 3.0.dp.toPx() else 3.4.dp.toPx()
                                                                    drawCircle(
                                                                        color = todayRingColor,
                                                                        radius = (size.minDimension - strokePx) / 2f,
                                                                        style = Stroke(
                                                                            width = strokePx,
                                                                            cap = StrokeCap.Round,
                                                                            pathEffect = PathEffect.dashPathEffect(
                                                                                intervals = floatArrayOf(dashPx, gapPx),
                                                                                phase = 0f
                                                                            )
                                                                        )
                                                                    )
                                                                }
                                                            }
                                                            Text(
                                                                text = "${cell.dayNum}",
                                                                fontSize = if (isCompact) 11.sp else 12.sp,
                                                                fontWeight = if (cell.isToday) FontWeight.Bold else FontWeight.Medium,
                                                                color = if (cell.isToday) todayRingColor else Color(0xFF94A3B8)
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
                    }

                    Spacer(modifier = Modifier.height(if (availH < 740.dp) 10.dp else 14.dp))

                    HorizontalDivider(
                        thickness = 1.dp,
                        color = Color(0xFFF1F5F9)
                    )

                    Spacer(modifier = Modifier.height(if (availH < 740.dp) 10.dp else 12.dp))

                    // Bottom calendar dot legend (Completed · Today · Upcoming)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isCompact) 0.dp else 4.dp)
                            .testTag("streak_calendar_footer_legend"),
                        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val dotSize = if (isCompact) 10.dp else 12.dp
                        val labelGap = if (isCompact) 4.dp else 6.dp
                        val labelFontSize = if (isCompact) 11.sp else 13.sp
                        val completedColor = Color(0xFFFF5518)
                        val upcomingBorderColor = Color(0xFF94A3B8)
                        val labelColor = Color(0xFF64748B)

                        // Completed
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(dotSize)
                                    .background(completedColor, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(labelGap))
                            Text(
                                text = stringResource(R.string.streak_legend_completed),
                                fontSize = labelFontSize,
                                fontWeight = FontWeight.Normal,
                                color = labelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Today (dashed orange ring)
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Canvas(modifier = Modifier.size(dotSize)) {
                                val strokePx = if (isCompact) 1.5.dp.toPx() else 1.8.dp.toPx()
                                drawCircle(
                                    color = completedColor,
                                    radius = (size.minDimension - strokePx) / 2f,
                                    style = Stroke(
                                        width = strokePx,
                                        cap = StrokeCap.Round,
                                        pathEffect = PathEffect.dashPathEffect(
                                            intervals = floatArrayOf(
                                                if (isCompact) 2.2.dp.toPx() else 2.8.dp.toPx(),
                                                if (isCompact) 2.2.dp.toPx() else 2.6.dp.toPx()
                                            ),
                                            phase = 0f
                                        )
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.width(labelGap))
                            Text(
                                text = stringResource(R.string.streak_legend_today),
                                fontSize = labelFontSize,
                                fontWeight = FontWeight.Normal,
                                color = labelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Upcoming (solid gray border only)
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(dotSize)
                                    .border(
                                        width = if (isCompact) 1.4.dp else 1.6.dp,
                                        color = upcomingBorderColor,
                                        shape = CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.width(labelGap))
                            Text(
                                text = stringResource(R.string.streak_legend_upcoming),
                                fontSize = labelFontSize,
                                fontWeight = FontWeight.Normal,
                                color = labelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (needsScrollFallback) {
                Spacer(modifier = Modifier.height(16.dp))
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // Share My Streak Button
            Button(
                onClick = {
                    streakBitmap = StreakShareHelper.createStreakImageBitmap(context, currentStreak)
                    showShareModal = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(shareBtnHeight)
                    .testTag("streak_share_button"),
                shape = RoundedCornerShape(32.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFEC4899),
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 4.dp,
                    pressedElevation = 2.dp
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = stringResource(R.string.streak_share_btn),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.streak_share_btn),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            } // end else (Streaks tab)
        }
    }

    inspectedBadge?.let { badge ->
        AchievementUnlockedBottomSheet(
            badge = badge,
            isFreshUnlock = false,
            currencyCode = appCurrency,
            onDismiss = { inspectedBadge = null }
        )
    }

    // Custom Share Preview Sheet Modal
    if (showShareModal && streakBitmap != null) {
        Dialog(
            onDismissRequest = { showShareModal = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable { showShareModal = false },
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(enabled = false) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top area for centered preview image card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.White,
                            shadowElevation = 16.dp,
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .wrapContentHeight()
                        ) {
                            Image(
                                bitmap = streakBitmap!!.asImageBitmap(),
                                contentDescription = stringResource(R.string.streak_preview),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1080f / 1280f)
                                    .clip(RoundedCornerShape(24.dp))
                            )
                        }
                    }

                    // Bottom Share Sheet Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                        color = Color.White
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 20.dp)
                        ) {
                            // Header Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.streak_share_modal_title),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A)
                                )
                                IconButton(
                                    onClick = { showShareModal = false },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(Color(0xFFF1F5F9), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.close),
                                        tint = Color(0xFF334155),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // Action Buttons Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Messages Button
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .background(Color(0xFF22C55E), CircleShape)
                                            .clickable {
                                                StreakShareHelper.shareToMessages(context, streakBitmap!!)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Comment,
                                            contentDescription = stringResource(R.string.streak_share_messages),
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.streak_share_messages),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF475569)
                                    )
                                }

                                // Save Image Button
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .background(Color(0xFFF1F5F9), CircleShape)
                                            .clickable {
                                                val saved = StreakShareHelper.saveImageToGallery(context, streakBitmap!!)
                                                if (saved) {
                                                    Toast.makeText(context, context.getString(R.string.streak_saved_to_gallery), Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(context, context.getString(R.string.streak_failed_save_image), Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowDownward,
                                            contentDescription = stringResource(R.string.streak_share_save_image),
                                            tint = Color(0xFF0F172A),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.streak_share_save_image),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF475569)
                                    )
                                }

                                // More Button
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .background(Color(0xFFF1F5F9), CircleShape)
                                            .clickable {
                                                StreakShareHelper.shareNativeImage(context, streakBitmap!!)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreHoriz,
                                            contentDescription = stringResource(R.string.streak_share_more),
                                            tint = Color(0xFF0F172A),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.streak_share_more),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF475569)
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
