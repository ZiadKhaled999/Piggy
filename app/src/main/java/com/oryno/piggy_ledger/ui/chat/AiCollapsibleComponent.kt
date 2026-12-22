package com.oryno.piggy_ledger.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ai.UiBlock
import com.oryno.piggy_ledger.analytics.piggyReplayMask

data class AiBlockHeaderMeta(
    val title: String,
    val summary: String?,
    val icon: ImageVector,
    val accentColor: Color,
    val key: String,
    val maskSummary: Boolean = false
)

/**
 * Wraps any AI-generated rich component, chart, table, or card in a sleek warm-paper
 * collapsible container with an accessible toggle pill and smooth expand/collapse motion.
 */
@Composable
fun AiCollapsibleComponentCard(
    title: String,
    summary: String? = null,
    icon: ImageVector = Icons.Default.AutoAwesome,
    accentColor: Color = Color(0xFF1F1E1C),
    expanded: Boolean,
    onToggle: () -> Unit,
    testTagKey: String,
    maskSummary: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "AiComponentChevron"
    )
    val toggleDesc = if (expanded) {
        stringResource(R.string.ai_component_collapse_cd, title)
    } else {
        stringResource(R.string.ai_component_expand_cd, title)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Surface(
            onClick = onToggle,
            shape = RoundedCornerShape(14.dp),
            color = if (expanded) Color(0xFFF3F0EA) else Color.White,
            border = BorderStroke(
                1.dp,
                if (expanded) Color(0xFFE5E0D8) else accentColor.copy(alpha = 0.25f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("ai_component_toggle_$testTagKey")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.11f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = title,
                    color = Color(0xFF1F1E1C),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.SansSerif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (!summary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, Color(0xFFE6E2DC))
                    ) {
                        Text(
                            text = summary,
                            color = Color(0xFF57534E),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.SansSerif,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .widthIn(max = 120.dp)
                                .piggyReplayMask(maskSummary)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = toggleDesc,
                    tint = Color(0xFF6B6862),
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(140))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .testTag("ai_component_content_$testTagKey")
            ) {
                content()
            }
        }
    }
}

/**
 * Self-contained state overload for Markdown-embedded blocks (tables, code, stats, steps, callouts).
 */
@Composable
fun AiCollapsibleComponentCard(
    title: String,
    summary: String? = null,
    icon: ImageVector = Icons.Default.AutoAwesome,
    accentColor: Color = Color(0xFF1F1E1C),
    defaultExpanded: Boolean = true,
    testTagKey: String,
    maskSummary: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var expanded by rememberSaveable(testTagKey) { mutableStateOf(defaultExpanded) }
    AiCollapsibleComponentCard(
        title = title,
        summary = summary,
        icon = icon,
        accentColor = accentColor,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        testTagKey = testTagKey,
        maskSummary = maskSummary,
        modifier = modifier,
        content = content
    )
}

@Composable
fun resolveAiBlockHeaderMeta(block: UiBlock, index: Int): AiBlockHeaderMeta {
    val pinkAccent = Color(0xFFDB2777)
    val blueAccent = Color(0xFF1A73E8)
    val emeraldAccent = Color(0xFF059669)
    val amberAccent = Color(0xFFD97706)
    val slateAccent = Color(0xFF1F1E1C)

    return when (block) {
        is UiBlock.KpiCardBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_comp_kpi_fallback) },
            summary = block.primaryValue.ifBlank { null },
            icon = Icons.Default.TrendingUp,
            accentColor = pinkAccent,
            key = "kpi_$index",
            maskSummary = true
        )
        is UiBlock.StreakStatusBlock -> AiBlockHeaderMeta(
            title = stringResource(R.string.discipline_streak),
            summary = stringResource(R.string.ai_streak_days_unit, block.currentStreak),
            icon = Icons.Default.LocalFireDepartment,
            accentColor = amberAccent,
            key = "streak_status_$index"
        )
        is UiBlock.MetricGridBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_comp_kpi_fallback) },
            summary = block.metrics.size.takeIf { it > 0 }?.toString(),
            icon = Icons.Default.GridView,
            accentColor = blueAccent,
            key = "metric_grid_$index"
        )
        is UiBlock.InteractiveChartBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_comp_chart) },
            summary = block.dataPoints.size.takeIf { it > 0 }?.toString(),
            icon = Icons.Default.ShowChart,
            accentColor = blueAccent,
            key = "interactive_chart_$index"
        )
        is UiBlock.ReflectivePollBlock -> AiBlockHeaderMeta(
            title = stringResource(R.string.ai_comp_reflective_prompt),
            summary = block.options.size.takeIf { it > 0 }?.toString(),
            icon = Icons.Default.Poll,
            accentColor = pinkAccent,
            key = "reflective_poll_$index"
        )
        is UiBlock.LedgerItemBlock -> AiBlockHeaderMeta(
            title = block.merchant.ifBlank { stringResource(R.string.ai_comp_note) },
            summary = block.amount.ifBlank { null },
            icon = Icons.Default.ReceiptLong,
            accentColor = slateAccent,
            key = "ledger_item_$index",
            maskSummary = true
        )
        is UiBlock.ConnectionErrorBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_connection_issue_title) },
            summary = null,
            icon = Icons.Default.Info,
            accentColor = Color(0xFFDC2626),
            key = "connection_error_$index"
        )
        is UiBlock.ActionBannerBlock -> AiBlockHeaderMeta(
            title = block.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.ai_comp_banner),
            summary = block.actionPayload.ifBlank { null },
            icon = Icons.Default.Info,
            accentColor = pinkAccent,
            key = "action_banner_$index"
        )
        is UiBlock.HighlightTextBlock -> AiBlockHeaderMeta(
            title = stringResource(R.string.ai_comp_highlight),
            summary = block.text.take(24).ifBlank { null },
            icon = Icons.Default.AutoAwesome,
            accentColor = pinkAccent,
            key = "highlight_$index",
            maskSummary = true
        )
        is UiBlock.GroupBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_comp_stat) },
            summary = block.items.size.takeIf { it > 0 }?.toString(),
            icon = Icons.Default.ViewAgenda,
            accentColor = blueAccent,
            key = "group_$index"
        )
        is UiBlock.TransactionsTableBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_table_ledger_title) },
            summary = stringResource(R.string.ai_table_entries_count, block.rows.size),
            icon = Icons.Default.TableChart,
            accentColor = slateAccent,
            key = "tx_table_$index"
        )
        is UiBlock.LoanContactsBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_loans_people_title) },
            summary = if (block.contacts.size == 1) {
                stringResource(R.string.ai_loans_one_record)
            } else {
                stringResource(R.string.ai_loans_records_count, block.contacts.size)
            },
            icon = Icons.Default.People,
            accentColor = pinkAccent,
            key = "loan_contacts_$index"
        )
        is UiBlock.GoalHivesBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_goals_hives_title) },
            summary = block.goals.size.takeIf { it > 0 }?.toString(),
            icon = Icons.Default.Hexagon,
            accentColor = emeraldAccent,
            key = "goal_hives_$index"
        )
        is UiBlock.InsightsChartBlock -> AiBlockHeaderMeta(
            title = block.periodLabel.ifBlank { stringResource(R.string.ai_insights_spent_title) },
            summary = null,
            icon = Icons.Default.Assessment,
            accentColor = pinkAccent,
            key = "insights_chart_$index"
        )
        is UiBlock.AccountLeaderboardBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_accounts_leaderboard_title) },
            summary = block.accounts.size.takeIf { it > 0 }?.toString(),
            icon = Icons.Default.AccountBalance,
            accentColor = slateAccent,
            key = "account_leaderboard_$index"
        )
        is UiBlock.ScenarioForecastBlock -> AiBlockHeaderMeta(
            title = block.scenarioTitle.ifBlank { stringResource(R.string.ai_scenario_runway_title) },
            summary = block.headlineRunway.ifBlank { null },
            icon = Icons.Default.Lightbulb,
            accentColor = amberAccent,
            key = "scenario_forecast_$index"
        )
        is UiBlock.StreakHeroBlock -> AiBlockHeaderMeta(
            title = stringResource(R.string.ai_comp_streak_hero),
            summary = stringResource(R.string.ai_streak_days_unit, block.currentStreak),
            icon = Icons.Default.LocalFireDepartment,
            accentColor = amberAccent,
            key = "streak_hero_$index"
        )
        is UiBlock.StreakCalendarBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_streak_calendar_title) },
            summary = block.months.size.takeIf { it > 0 }?.toString(),
            icon = Icons.Default.CalendarMonth,
            accentColor = emeraldAccent,
            key = "streak_calendar_$index"
        )
        is UiBlock.InvestmentsTableBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_invest_portfolio_title) },
            summary = block.totalValueFormatted.ifBlank { null },
            icon = Icons.Default.TrendingUp,
            accentColor = amberAccent,
            key = "investments_table_$index",
            maskSummary = true
        )
        is UiBlock.CommodityLiveChartBlock -> AiBlockHeaderMeta(
            title = if (block.metalType.equals("SILVER", ignoreCase = true)) {
                stringResource(R.string.ai_comp_commodity_silver)
            } else {
                stringResource(R.string.ai_comp_commodity_gold)
            },
            summary = block.selectedPurity.ifBlank { null },
            icon = Icons.Default.ShowChart,
            accentColor = amberAccent,
            key = "commodity_chart_$index"
        )
        is UiBlock.SubscriptionCardsBlock -> AiBlockHeaderMeta(
            title = block.title.ifBlank { stringResource(R.string.ai_sub_cards_title) },
            summary = block.monthlyTotalFormatted.ifBlank { null },
            icon = Icons.Default.Subscriptions,
            accentColor = pinkAccent,
            key = "subscription_cards_$index",
            maskSummary = true
        )
    }
}

val UiMarkdownCodeIcon: ImageVector = Icons.Default.Code
val UiMarkdownStepsIcon: ImageVector = Icons.Default.FormatListNumbered
val UiMarkdownTableIcon: ImageVector = Icons.Default.TableChart
val UiMarkdownProgressIcon: ImageVector = Icons.Default.TrendingUp
val UiMarkdownStatIcon: ImageVector = Icons.Default.Assessment
val UiMarkdownNoteIcon: ImageVector = Icons.Default.Info
