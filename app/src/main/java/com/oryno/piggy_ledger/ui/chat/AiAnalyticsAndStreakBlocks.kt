package com.oryno.piggy_ledger.ui.chat

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.oryno.piggy_ledger.ui.responsiveTextSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ai.UiBlock
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import com.oryno.piggy_ledger.ui.analytics.CategoryBreakdownItem
import com.oryno.piggy_ledger.ui.analytics.IncomeNetDualBarChart
import com.oryno.piggy_ledger.ui.analytics.IncomeNetPoint
import com.oryno.piggy_ledger.ui.analytics.InsightsBarPoint
import com.oryno.piggy_ledger.ui.analytics.InsightsPalette
import com.oryno.piggy_ledger.ui.analytics.SegmentedCategoryBar
import com.oryno.piggy_ledger.ui.analytics.SpentCapsuleBarChart
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private val ChatBorderLight = Color(0xFFE6E2DC)

private fun formatChartAmount(value: Double, currencySymbol: String): String {
    val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = 0
    }
    return "$currencySymbol${formatter.format(value)}"
}

/**
 * Renders the real Insights charts from InsightsCharts.kt inside AI Chat responses.
 */
@Composable
fun InsightsChartCard(block: UiBlock.InsightsChartBlock) {
    val barPoints = remember(block.barPoints) {
        block.barPoints.map {
            InsightsBarPoint(
                axisLabel = it.axisLabel,
                showAxisLabel = it.showAxisLabel,
                fullDateLabel = it.fullDateLabel,
                value = it.value
            )
        }
    }
    val incomeNetPoints = remember(block.incomeNetPoints) {
        block.incomeNetPoints.map {
            IncomeNetPoint(
                label = it.label,
                income = it.income,
                spent = it.spent,
                isCurrent = it.isCurrent
            )
        }
    }
    val categoryItems = remember(block.categories) {
        block.categories.map {
            CategoryBreakdownItem(
                key = it.name,
                rawKey = it.name,
                icon = Icons.Default.Category,
                amount = it.amount,
                percentage = it.percentage,
                color = Color(it.colorArgb),
                txCount = it.txCount
            )
        }
    }

    var selectedBarIndex by remember(block) { mutableStateOf<Int?>(null) }

    val showSpent = block.chartKind == "BUNDLE" || block.chartKind == "SPENT_BARS"
    val showIncomeNet = (block.chartKind == "BUNDLE" || block.chartKind == "INCOME_NET") && incomeNetPoints.isNotEmpty()
    val showCategories = (block.chartKind == "BUNDLE" || block.chartKind == "CATEGORY_BREAKDOWN") && categoryItems.isNotEmpty()

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ai_insights_chart_card")
    ) {
        // 1. Spent Overview Bar Chart
        if (showSpent && barPoints.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = InsightsPalette.CardBg,
                border = BorderStroke(1.dp, InsightsPalette.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.ai_insights_spent_title),
                                color = InsightsPalette.SecondaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (selectedBarIndex != null && selectedBarIndex!! in barPoints.indices) {
                                    "${barPoints[selectedBarIndex!!].fullDateLabel}: ${formatChartAmount(barPoints[selectedBarIndex!!].value, block.currencySymbol)}"
                                } else {
                                    formatChartAmount(block.totalSpent, block.currencySymbol)
                                },
                                color = InsightsPalette.PrimaryText,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }
                        if (block.avgPerSlot > 0.0) {
                            Surface(
                                color = InsightsPalette.AvgBadgeBg,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "${stringResource(R.string.insights_avg_prefix)} ${formatChartAmount(block.avgPerSlot, block.currencySymbol)}",
                                    color = InsightsPalette.SecondaryText,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .piggyReplayMask()
                                )
                            }
                        }
                    }

                    if (block.periodLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = block.periodLabel,
                            color = InsightsPalette.SecondaryText,
                            fontSize = 11.5.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    SpentCapsuleBarChart(
                        points = barPoints,
                        avgValue = block.avgPerSlot,
                        currencySymbol = block.currencySymbol,
                        isPrivacyMode = false,
                        selectedIndex = selectedBarIndex,
                        onSelectIndex = { selectedBarIndex = it },
                        compactMode = true
                    )
                }
            }
        }

        // 2. Income vs Net Dual Bar Chart
        if (showIncomeNet) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = InsightsPalette.CardBg,
                border = BorderStroke(1.dp, InsightsPalette.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.ai_insights_income_net_title),
                        color = InsightsPalette.PrimaryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.insights_income),
                                color = InsightsPalette.SecondaryText,
                                fontSize = 11.sp
                            )
                            Text(
                                text = formatChartAmount(block.totalIncome, block.currencySymbol),
                                color = InsightsPalette.TrendGreen,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.insights_net),
                                color = InsightsPalette.SecondaryText,
                                fontSize = 11.sp
                            )
                            Text(
                                text = formatChartAmount(block.netAmount, block.currencySymbol),
                                color = if (block.netAmount >= 0) InsightsPalette.TrendGreen else InsightsPalette.TrendRed,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.piggyReplayMask()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    IncomeNetDualBarChart(
                        points = incomeNetPoints,
                        compactMode = true
                    )
                }
            }
        }

        // 3. Categories Segmented Bar + Legend
        if (showCategories) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = InsightsPalette.CardBg,
                border = BorderStroke(1.dp, InsightsPalette.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.insights_categories_title),
                        color = InsightsPalette.PrimaryText,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SegmentedCategoryBar(categories = categoryItems)
                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        categoryItems.take(5).forEach { cat ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .background(cat.color, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = cat.key,
                                        color = InsightsPalette.PrimaryText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${formatChartAmount(cat.amount, block.currencySymbol)} (${cat.percentage.roundToInt()}%)",
                                    color = InsightsPalette.SecondaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.piggyReplayMask()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Graceful financial stress-test / What-If Scenario forecast card (layoff runway, loan delays, lean mode).
 */
@Composable
fun ScenarioForecastCard(block: UiBlock.ScenarioForecastBlock) {
    val (statusLabelRes, statusColor) = when (block.statusLevel.uppercase(Locale.US)) {
        "COMFORTABLE" -> R.string.ai_scenario_comfort_comfortable to Color(0xFF059E63)
        "MODERATE" -> R.string.ai_scenario_comfort_moderate to Color(0xFFD97706)
        "TIGHT" -> R.string.ai_scenario_comfort_tight to Color(0xFFEA580C)
        else -> R.string.ai_scenario_comfort_critical to Color(0xFFEF4444)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, ChatBorderLight),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ai_scenario_forecast_card")
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = block.scenarioTitle.ifBlank { stringResource(R.string.ai_scenario_runway_title) },
                    color = Color(0xFF1F1E1C),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    color = statusColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = stringResource(statusLabelRes),
                        color = statusColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3 Runway Scenarios Comparison
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = statusColor.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = stringResource(R.string.ai_scenario_baseline_runway),
                            color = Color(0xFF6B6862),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = block.headlineRunway,
                            color = statusColor,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    color = Color(0xFFF6F4F0),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = stringResource(R.string.ai_scenario_lean_runway),
                            color = Color(0xFF6B6862),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = block.leanRunway,
                            color = Color(0xFF0F172A),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    color = Color(0xFFF6F4F0),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = stringResource(R.string.ai_scenario_loan_stress_runway),
                            color = Color(0xFF6B6862),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = block.loanStressRunway,
                            color = Color(0xFF0F172A),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2x2 Key Telemetry Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = stringResource(R.string.ai_scenario_liquid_cash),
                    value = block.liquidCashFormatted,
                    valueColor = Color(0xFF0F172A),
                    maskValue = true,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = stringResource(R.string.ai_scenario_monthly_burn),
                    value = block.monthlyBurnFormatted,
                    valueColor = Color(0xFF0F172A),
                    maskValue = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = stringResource(R.string.ai_scenario_monthly_subs),
                    value = block.monthlySubsFormatted,
                    valueColor = Color(0xFF0F172A),
                    maskValue = true,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = stringResource(R.string.ai_scenario_loans_exposure),
                    value = block.loansExposureFormatted,
                    valueColor = Color(0xFF0F172A),
                    maskValue = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (block.narrativeSummary.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = block.narrativeSummary,
                    color = Color(0xFF334155),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.piggyReplayMask()
                )
            }

            if (block.actionItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = ChatBorderLight)
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    block.actionItems.forEach { tip ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier
                                    .size(15.dp)
                                    .padding(top = 2.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tip,
                                color = Color(0xFF475569),
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Streak & Longest Streak Hero Card featuring the Lottie flame animation ("streak.json"),
 * large H1-style headline numbers matching monetary totals, and clear live vs record distinction.
 */
@Composable
fun StreakHeroCard(block: UiBlock.StreakHeroBlock) {
    val composition by rememberLottieComposition(LottieCompositionSpec.Asset("streak.json"))
    val lottieProgress by animateLottieCompositionAsState(
        composition = composition,
        iterations = LottieConstants.IterateForever
    )

    val infiniteTransition = rememberInfiniteTransition(label = "AiStreakPulse")
    val flameScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "AiStreakScale"
    )

    val focusLongest = block.focusMode.equals("LONGEST", ignoreCase = true)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        border = BorderStroke(1.dp, ChatBorderLight),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ai_streak_hero_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Lottie Animation + Radial Flame Glow
                Box(
                    modifier = Modifier.size(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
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
                    if (composition != null) {
                        LottieAnimation(
                            composition = composition,
                            progress = { lottieProgress },
                            modifier = Modifier
                                .size(86.dp)
                                .scale(flameScale)
                        )
                    } else {
                        Text(
                            text = "🔥",
                            fontSize = 46.sp,
                            modifier = Modifier.scale(flameScale)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    // Primary Headline Figure (Big Number like H1 money totals)
                    val headlineLabel = if (focusLongest) {
                        stringResource(R.string.ai_streak_longest_label)
                    } else {
                        stringResource(R.string.ai_streak_live_label)
                    }
                    val headlineDays = if (focusLongest) block.longestStreak else block.currentStreak

                    Text(
                        text = headlineLabel,
                        color = Color(0xFF64748B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.ai_streak_days_unit, headlineDays),
                        color = Color(0xFF0F172A),
                        fontSize = responsiveTextSize(
                            baseSp = 30f,
                            text = stringResource(R.string.ai_streak_days_unit, headlineDays),
                            minSp = 22f
                        ),
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.6).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = if (block.hasActionToday) Color(0xFFECFDF5) else Color(0xFFFFF7ED),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (block.hasActionToday) {
                                stringResource(R.string.ai_streak_logged_today)
                            } else {
                                stringResource(R.string.ai_streak_pending_today)
                            },
                            color = if (block.hasActionToday) Color(0xFF059669) else Color(0xFFC2410C),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Side-by-side Live vs Longest Big Numbers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = if (!focusLongest) Color(0xFFFFF7ED) else Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = stringResource(R.string.ai_streak_live_label),
                            color = Color(0xFF64748B),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.ai_streak_days_unit, block.currentStreak),
                            color = Color(0xFF0F172A),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                Surface(
                    color = if (focusLongest) Color(0xFFFFF7ED) else Color(0xFFF8FAFC),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = stringResource(R.string.ai_streak_longest_label),
                            color = Color(0xFF64748B),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.ai_streak_days_unit, block.longestStreak),
                            color = Color(0xFFC2410C),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            if (block.clarificationNote.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = Color(0xFFFFF7ED),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = block.clarificationNote,
                        color = Color(0xFF9A3412),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

/**
 * Generative Streak Calendar Card replicating StreakAchievementsScreen's exact calendar visuals
 * (active flame, frozen icicle, missed badge, connected streak pills, today ring).
 * Locks strictly to the requested single month if allowNavigation=false or months.size<=1,
 * and allows bounded navigation only across the requested multi-month range if allowNavigation=true.
 */
@Composable
fun StreakCalendarCard(block: UiBlock.StreakCalendarBlock) {
    if (block.months.isEmpty()) return

    var currentIndex by remember(block) {
        mutableIntStateOf(block.months.lastIndex)
    }
    val safeIndex = currentIndex.coerceIn(0, block.months.lastIndex)
    val monthData = block.months[safeIndex]
    val canNavigate = block.allowNavigation && block.months.size > 1

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        border = BorderStroke(1.dp, ChatBorderLight),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("ai_streak_calendar_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp)
        ) {
            // Header with bounded navigation (only shown when multi-month range was requested)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canNavigate) {
                    IconButton(
                        onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                        enabled = safeIndex > 0,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .testTag("ai_streak_cal_prev")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.insights_previous_period),
                            tint = if (safeIndex > 0) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Text(
                    text = monthData.monthTitle,
                    color = Color(0xFF0F172A),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )

                if (canNavigate) {
                    IconButton(
                        onClick = { if (safeIndex < block.months.lastIndex) currentIndex = safeIndex + 1 },
                        enabled = safeIndex < block.months.lastIndex,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .testTag("ai_streak_cal_next")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.insights_next_period),
                            tint = if (safeIndex < block.months.lastIndex) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Compact Legend Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.streak),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.streak_legend_active),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF334155)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.streak_frozen),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.streak_legend_frozen),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0284C7)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.streak_missed),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.streak_legend_missed),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFE11D48)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Day Name Headers (Mon - Sun)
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
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val cal = remember(monthData.year, monthData.monthZeroBased) {
                Calendar.getInstance().apply {
                    set(Calendar.YEAR, monthData.year)
                    set(Calendar.MONTH, monthData.monthZeroBased)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
            }
            val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            val offset = (firstDayOfWeek + 5) % 7

            val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
            val todayStr = remember { dateFormat.format(Calendar.getInstance().time) }
            val actionSet = remember(monthData.actionDates) { monthData.actionDates.toSet() }
            val frozenSet = remember(monthData.frozenDates) { monthData.frozenDates.toSet() }

            val totalGridCells = maxDays + offset
            val numRows = (totalGridCells + 6) / 7

            data class DayCell(
                val dayNum: Int,
                val isCompleted: Boolean,
                val isFrozen: Boolean,
                val isToday: Boolean,
                val isMissed: Boolean
            )

            val gridCells = remember(monthData, todayStr) {
                val iterCal = cal.clone() as Calendar
                List(totalGridCells) { index ->
                    if (index < offset || index - offset >= maxDays) {
                        null
                    } else {
                        val dayNum = index - offset + 1
                        iterCal.set(Calendar.DAY_OF_MONTH, dayNum)
                        val cellDateStr = dateFormat.format(iterCal.time)
                        val isCompleted = actionSet.contains(cellDateStr)
                        val isFrozen = frozenSet.contains(cellDateStr)
                        val isToday = cellDateStr == todayStr
                        val isPast = cellDateStr < todayStr
                        val isMissed = isPast && !isCompleted && !isFrozen
                        DayCell(dayNum, isCompleted, isFrozen, isToday, isMissed)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (rowIndex in 0 until numRows) {
                    val rowCells = (0 until 7).map { colIndex ->
                        val idx = rowIndex * 7 + colIndex
                        if (idx < gridCells.size) gridCells[idx] else null
                    }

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
                            .height(42.dp)
                    ) {
                        val colWidth = maxWidth / 7
                        val cellSize = minOf(colWidth * 0.88f, 36.dp)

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
                                .height(42.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (colIndex in 0 until 7) {
                                val cell = rowCells[colIndex]
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp),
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
                                                Box(
                                                    modifier = Modifier
                                                        .size(cellSize)
                                                        .background(
                                                            if (cell.isToday) Color(0xFFFFF7ED) else Color(0xFFF8FAFC),
                                                            CircleShape
                                                        )
                                                        .then(
                                                            if (cell.isToday) Modifier.border(2.dp, Color(0xFFFF7A00), CircleShape)
                                                            else Modifier
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "${cell.dayNum}",
                                                        fontSize = 12.sp,
                                                        fontWeight = if (cell.isToday) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (cell.isToday) Color(0xFFFF7A00) else Color(0xFF94A3B8)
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
        }
    }
}
