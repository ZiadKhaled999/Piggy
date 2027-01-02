@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package com.oryno.piggy_ledger.ai

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator

@Serializable
data class ToolStepRecord(
    val id: String = "",
    val title: String = "",
    val detail: String? = null,
    val isCompleted: Boolean = true,
    val totalSteps: Int = 0,
    @SerialName("tool_name") val toolName: String = "",
    @SerialName("arguments_summary") val argumentsSummary: String = ""
)

@Serializable
@JsonClassDiscriminator("segment_type")
sealed class ChatTimelineItem {
    @Serializable
    @SerialName("TEXT")
    data class Text(
        val id: String = "",
        val content: String = ""
    ) : ChatTimelineItem()

    @Serializable
    @SerialName("TOOL")
    data class Tool(
        val id: String = "",
        val step: ToolStepRecord
    ) : ChatTimelineItem()
}

data class ParsedToolCall(
    val id: String,
    val name: String,
    val arguments: Map<String, String> = emptyMap()
)

data class AgentRoundResult(
    val spokenText: String,
    val toolCalls: List<ParsedToolCall>,
    val rawAssistantMessage: String
)

data class ToolExecutionResult(
    val title: String,
    val detailSummary: String,
    val argumentsSummary: String,
    val llmPayload: String
)

@Serializable
data class SovereignAiResponse(
    @SerialName("thinking_process") val thinkingProcess: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("current_archetype") val currentArchetype: String = "",
    @SerialName("archetype_rationale") val archetypeRationale: String = "",
    @SerialName("ui_blocks") val uiBlocks: List<UiBlock> = emptyList(),
    @SerialName("completed_steps") val completedSteps: List<String> = emptyList(),
    @SerialName("tool_steps") val toolSteps: List<ToolStepRecord> = emptyList(),
    @SerialName("timeline") val timeline: List<ChatTimelineItem> = emptyList()
)

sealed interface AssistantStatus {
    data object Idle : AssistantStatus
    data object Thinking : AssistantStatus
    data class RunningTool(val label: String) : AssistantStatus
    data object Streaming : AssistantStatus
}

data class ChatUiState(
    val status: AssistantStatus = AssistantStatus.Idle,
    val streamingText: String = "",
    val completedSteps: List<String> = emptyList(),
    val toolSteps: List<ToolStepRecord> = emptyList(),
    val liveTimeline: List<ChatTimelineItem> = emptyList(),
    val activeConversationId: String = ""
)

@Serializable
@JsonClassDiscriminator("type")
sealed class UiBlock {
    @Serializable
    @SerialName("KPI_CARD")
    data class KpiCardBlock(
        val title: String = "",
        @SerialName("primary_value") val primaryValue: String = "",
        @SerialName("sub_value") val subValue: String = "",
        val trend: String = ""
    ) : UiBlock()

    @Serializable
    @SerialName("STREAK_STATUS")
    data class StreakStatusBlock(
        @SerialName("current_streak") val currentStreak: Int = 0,
        @SerialName("streak_freezes_available") val streakFreezesAvailable: Int = 0,
        @SerialName("status_message") val statusMessage: String = ""
    ) : UiBlock()

    @Serializable
    @SerialName("METRIC_GRID")
    data class MetricGridBlock(
        val title: String = "",
        val metrics: List<Metric> = emptyList()
    ) : UiBlock() {
        @Serializable
        data class Metric(val label: String = "", val value: String = "", val status: String = "")
    }

    @Serializable
    @SerialName("INTERACTIVE_CHART")
    data class InteractiveChartBlock(
        @SerialName("chart_type") val chartType: String = "",
        val title: String = "",
        @SerialName("x_axis_label") val xAxisLabel: String = "",
        @SerialName("y_axis_label") val yAxisLabel: String = "",
        @SerialName("data_points") val dataPoints: List<DataPoint> = emptyList()
    ) : UiBlock() {
        @Serializable
        data class DataPoint(val label: String = "", val value: Double = 0.0)
    }

    @Serializable
    @SerialName("REFLECTIVE_POLL")
    data class ReflectivePollBlock(
        @SerialName("target_transaction_id") val targetTransactionId: String = "",
        @SerialName("cool_down_days") val coolDownDays: Int = 0,
        @SerialName("prompt_message") val promptMessage: String = "",
        val options: List<String> = emptyList()
    ) : UiBlock()

    @Serializable
    @SerialName("LEDGER_ITEM")
    data class LedgerItemBlock(
        @SerialName("transaction_id") val transactionId: String = "",
        val merchant: String = "",
        val amount: String = "",
        @SerialName("impact_on_runway") val impactOnRunway: String = "",
        @SerialName("flag_reason") val flagReason: String = ""
    ) : UiBlock()

    @Serializable
    @SerialName("CONNECTION_ERROR")
    data class ConnectionErrorBlock(
        val title: String = "Connection Issue",
        val message: String = "Connection failed. Check network connection and try again.",
        @SerialName("action_payload") val actionPayload: String = "Retry"
    ) : UiBlock()

    @Serializable
    @SerialName("ACTION_BANNER")
    data class ActionBannerBlock(
        val message: String = "",
        @SerialName("action_payload") val actionPayload: String = "",
        val title: String? = null
    ) : UiBlock()

    @Serializable
    @SerialName("HIGHLIGHT_TEXT")
    data class HighlightTextBlock(
        val text: String = "",
        val color: String = "PINK"
    ) : UiBlock()

    @Serializable
    @SerialName("GROUP_BLOCK")
    data class GroupBlock(
        val title: String = "",
        val type: String = "CARD", // CARD or CIRCLE
        val items: List<GroupItem> = emptyList()
    ) : UiBlock() {
        @Serializable
        data class GroupItem(val title: String = "", val value: String = "")
    }

    @Serializable
    @SerialName("TRANSACTIONS_TABLE")
    data class TransactionsTableBlock(
        val title: String = "",
        val headers: List<String> = emptyList(),
        val rows: List<TransactionRowItem> = emptyList()
    ) : UiBlock() {
        @Serializable
        data class TransactionRowItem(
            val amount: String = "",
            val account: String = "",
            val category: String = "",
            val date: String = "",
            @SerialName("is_expense") val isExpense: Boolean = true
        )
    }

    @Serializable
    @SerialName("LOAN_CONTACTS")
    data class LoanContactsBlock(
        val title: String = "",
        @SerialName("initial_filter") val initialFilter: String = "ALL", // ALL, I_OWE, OWED_TO_ME
        val contacts: List<LoanContactItem> = emptyList()
    ) : UiBlock() {
        @Serializable
        data class LoanContactItem(
            val name: String = "",
            val direction: String = "OWED_TO_ME", // OWED_TO_ME or I_OWE
            @SerialName("remaining_amount") val remainingAmount: String = "",
            @SerialName("principal_amount") val principalAmount: String = "",
            val currency: String = "",
            @SerialName("logs_count") val logsCount: Int = 1,
            @SerialName("all_paid") val allPaid: Boolean = false,
            val entries: List<LoanEntryDetail> = emptyList()
        )

        @Serializable
        data class LoanEntryDetail(
            val principal: String = "",
            val paid: String = "",
            val remaining: String = "",
            @SerialName("date_label") val dateLabel: String = "",
            val note: String = "",
            @SerialName("is_owed_to_me") val isOwedToMe: Boolean = true,
            @SerialName("is_paid_off") val isPaidOff: Boolean = false
        )
    }

    @Serializable
    @SerialName("GOAL_HIVES")
    data class GoalHivesBlock(
        val title: String = "",
        val goals: List<GoalHiveItem> = emptyList()
    ) : UiBlock() {
        @Serializable
        data class GoalHiveItem(
            @SerialName("goal_id") val goalId: String = "",
            val title: String = "",
            @SerialName("saved_amount") val savedAmount: Double = 0.0,
            @SerialName("target_amount") val targetAmount: Double = 0.0,
            @SerialName("currency_code") val currencyCode: String = "EGP",
            @SerialName("progress_ratio") val progressRatio: Float = 0f,
            @SerialName("is_open_savings") val isOpenSavings: Boolean = false,
            @SerialName("is_completed") val isCompleted: Boolean = false,
            @SerialName("palette_index") val paletteIndex: Int = 0,
            val brief: String = "",
            @SerialName("remaining_text") val remainingText: String = "",
            @SerialName("deposits_count") val depositsCount: Int = 0,
            val contributions: List<GoalContributionItem> = emptyList()
        )

        @Serializable
        data class GoalContributionItem(
            val amount: String = "",
            val note: String = "",
            @SerialName("date_label") val dateLabel: String = ""
        )
    }

    @Serializable
    @SerialName("INSIGHTS_CHART")
    data class InsightsChartBlock(
        @SerialName("chart_kind") val chartKind: String = "BUNDLE", // SPENT_BARS, INCOME_NET, CATEGORY_BREAKDOWN, BUNDLE
        @SerialName("period_label") val periodLabel: String = "",
        @SerialName("currency_symbol") val currencySymbol: String = "EGP ",
        @SerialName("total_spent") val totalSpent: Double = 0.0,
        @SerialName("avg_per_slot") val avgPerSlot: Double = 0.0,
        @SerialName("trend_pct") val trendPct: Int? = null,
        @SerialName("total_income") val totalIncome: Double = 0.0,
        @SerialName("net_amount") val netAmount: Double = 0.0,
        @SerialName("bar_points") val barPoints: List<BarPointData> = emptyList(),
        @SerialName("income_net_points") val incomeNetPoints: List<IncomeNetData> = emptyList(),
        val categories: List<CategorySliceData> = emptyList()
    ) : UiBlock() {
        @Serializable
        data class BarPointData(
            @SerialName("axis_label") val axisLabel: String = "",
            @SerialName("show_axis_label") val showAxisLabel: Boolean = true,
            @SerialName("full_date_label") val fullDateLabel: String = "",
            val value: Double = 0.0
        )

        @Serializable
        data class IncomeNetData(
            val label: String = "",
            val income: Double = 0.0,
            val spent: Double = 0.0,
            @SerialName("is_current") val isCurrent: Boolean = false
        )

        @Serializable
        data class CategorySliceData(
            val name: String = "",
            val amount: Double = 0.0,
            val percentage: Float = 0f,
            @SerialName("color_argb") val colorArgb: Long = 0xFF60B59D,
            @SerialName("tx_count") val txCount: Int = 0
        )
    }

    @Serializable
    @SerialName("ACCOUNT_LEADERBOARD")
    data class AccountLeaderboardBlock(
        val title: String = "",
        val subtitle: String = "",
        val accounts: List<AccountRankItem> = emptyList()
    ) : UiBlock() {
        @Serializable
        data class AccountRankItem(
            val rank: Int = 1,
            @SerialName("account_id") val accountId: String = "",
            val name: String = "",
            val provider: String? = null,
            @SerialName("account_type") val accountType: String = "CASH",
            @SerialName("icon_color_hex") val iconColorHex: String = "#111827",
            @SerialName("logo_url") val logoUrl: String? = null,
            val currency: String = "EGP",
            @SerialName("tx_count") val txCount: Int = 0,
            @SerialName("expense_count") val expenseCount: Int = 0,
            @SerialName("income_count") val incomeCount: Int = 0,
            @SerialName("usage_share_pct") val usageSharePct: Float = 0f,
            @SerialName("total_spent_formatted") val totalSpentFormatted: String = "",
            @SerialName("total_income_formatted") val totalIncomeFormatted: String = "",
            @SerialName("current_balance_formatted") val currentBalanceFormatted: String = "",
            @SerialName("avg_tx_formatted") val avgTxFormatted: String = "",
            @SerialName("top_category") val topCategory: String = "",
            @SerialName("last_activity_date") val lastActivityDate: String = ""
        )
    }

    @Serializable
    @SerialName("SCENARIO_FORECAST")
    data class ScenarioForecastBlock(
        @SerialName("scenario_title") val scenarioTitle: String = "",
        @SerialName("status_level") val statusLevel: String = "MODERATE", // COMFORTABLE, MODERATE, TIGHT, CRITICAL
        @SerialName("headline_runway") val headlineRunway: String = "",
        @SerialName("lean_runway") val leanRunway: String = "",
        @SerialName("loan_stress_runway") val loanStressRunway: String = "",
        @SerialName("liquid_cash_formatted") val liquidCashFormatted: String = "",
        @SerialName("monthly_burn_formatted") val monthlyBurnFormatted: String = "",
        @SerialName("monthly_subs_formatted") val monthlySubsFormatted: String = "",
        @SerialName("loans_exposure_formatted") val loansExposureFormatted: String = "",
        @SerialName("narrative_summary") val narrativeSummary: String = "",
        @SerialName("action_items") val actionItems: List<String> = emptyList()
    ) : UiBlock()

    @Serializable
    @SerialName("STREAK_HERO")
    data class StreakHeroBlock(
        @SerialName("current_streak") val currentStreak: Int = 0,
        @SerialName("longest_streak") val longestStreak: Int = 0,
        @SerialName("has_action_today") val hasActionToday: Boolean = false,
        @SerialName("focus_mode") val focusMode: String = "CURRENT", // CURRENT or LONGEST
        @SerialName("clarification_note") val clarificationNote: String = ""
    ) : UiBlock()

    @Serializable
    @SerialName("STREAK_CALENDAR")
    data class StreakCalendarBlock(
        val title: String = "",
        @SerialName("allow_navigation") val allowNavigation: Boolean = false,
        val months: List<StreakMonthData> = emptyList()
    ) : UiBlock() {
        @Serializable
        data class StreakMonthData(
            val year: Int = 2026,
            @SerialName("month_zero_based") val monthZeroBased: Int = 0,
            @SerialName("month_title") val monthTitle: String = "",
            @SerialName("action_dates") val actionDates: List<String> = emptyList(),
            @SerialName("frozen_dates") val frozenDates: List<String> = emptyList()
        )
    }

    @Serializable
    @SerialName("INVESTMENTS_TABLE")
    data class InvestmentsTableBlock(
        val title: String = "",
        @SerialName("currency_code") val currencyCode: String = "EGP",
        @SerialName("total_value_formatted") val totalValueFormatted: String = "",
        @SerialName("total_cost_formatted") val totalCostFormatted: String = "",
        @SerialName("net_gain_loss_formatted") val netGainLossFormatted: String = "",
        @SerialName("net_gain_loss_pct") val netGainLossPct: String = "",
        @SerialName("is_profit") val isProfit: Boolean = true,
        @SerialName("gold_value_formatted") val goldValueFormatted: String = "",
        @SerialName("silver_value_formatted") val silverValueFormatted: String = "",
        @SerialName("cert_value_formatted") val certValueFormatted: String = "",
        val headers: List<String> = emptyList(),
        val rows: List<InvestmentRowItem> = emptyList()
    ) : UiBlock() {
        @Serializable
        data class InvestmentRowItem(
            @SerialName("asset_id") val assetId: String = "",
            @SerialName("asset_name") val assetName: String = "",
            @SerialName("asset_type") val assetType: String = "GOLD",
            @SerialName("purity_or_rate") val purityOrRate: String = "",
            @SerialName("qty_or_principal") val qtyOrPrincipal: String = "",
            @SerialName("cost_formatted") val costFormatted: String = "",
            @SerialName("live_value_formatted") val liveValueFormatted: String = "",
            @SerialName("gain_loss_formatted") val gainLossFormatted: String = "",
            @SerialName("gain_loss_pct") val gainLossPct: String = "",
            @SerialName("is_profit") val isProfit: Boolean = true,
            @SerialName("start_date_label") val startDateLabel: String = ""
        )
    }

    @Serializable
    @SerialName("COMMODITY_LIVE_CHART")
    data class CommodityLiveChartBlock(
        @SerialName("metal_type") val metalType: String = "GOLD",
        @SerialName("selected_purity") val selectedPurity: String = "21k",
        @SerialName("currency_code") val currencyCode: String = "EGP",
        val gold24k: Double = 4120.0,
        val gold21k: Double = 3605.0,
        val gold18k: Double = 3090.0,
        val silver999: Double = 52.0,
        val silver925: Double = 48.0,
        val silver900: Double = 46.8,
        @SerialName("last_updated_millis") val lastUpdatedMillis: Long = 0L
    ) : UiBlock()

    @Serializable
    @SerialName("SUBSCRIPTION_CARDS")
    data class SubscriptionCardsBlock(
        val title: String = "",
        @SerialName("monthly_total_formatted") val monthlyTotalFormatted: String = "",
        @SerialName("active_count") val activeCount: Int = 0,
        @SerialName("paused_count") val pausedCount: Int = 0,
        @SerialName("archived_count") val archivedCount: Int = 0,
        @SerialName("currency_code") val currencyCode: String = "EGP",
        @SerialName("initial_status_filter") val initialStatusFilter: String = "ALL",
        val items: List<SubscriptionCardData> = emptyList()
    ) : UiBlock() {
        @Serializable
        data class SubscriptionCardData(
            val id: String = "",
            val name: String = "",
            @SerialName("logo_url") val logoUrl: String? = null,
            @SerialName("amount_formatted") val amountFormatted: String = "",
            @SerialName("monthly_equiv_formatted") val monthlyEquivFormatted: String = "",
            @SerialName("billing_cycle") val billingCycle: String = "MONTHLY",
            val category: String = "subscriptions",
            val status: String = "ACTIVE",
            @SerialName("has_free_trial") val hasFreeTrial: Boolean = false,
            @SerialName("diff_days") val diffDays: Int = 0,
            @SerialName("renewal_date_label") val renewalDateLabel: String = "",
            @SerialName("linked_account_name") val linkedAccountName: String? = null,
            @SerialName("total_paid_count") val totalPaidCount: Int = 0,
            @SerialName("total_spent_formatted") val totalSpentFormatted: String = "",
            @SerialName("auto_debit") val autoDebit: Boolean = false
        )
    }
}

// DeepSeek / OpenAI-Compatible Chat API Models
@Serializable
data class ChatMessageRequest(
    val role: String,
    val content: String
)

@Serializable
data class GroqRequest(
    val model: String = "deepseek-chat",
    val messages: List<ChatMessageRequest>,
    val temperature: Double? = 0.6,
    @SerialName("max_tokens") val maxTokens: Int? = 1024,
    @SerialName("top_p") val topP: Double? = 0.95,
    val stream: Boolean = false,
    @SerialName("response_format") val responseFormat: ResponseFormat? = null
)

@Serializable
data class ResponseFormat(
    val type: String = "json_object"
)

@Serializable
data class GroqResponse(
    val id: String = "",
    val choices: List<Choice> = emptyList()
)

@Serializable
data class Choice(
    val message: ChatMessageResponse
)

@Serializable
data class ChatMessageResponse(
    val role: String = "assistant",
    val content: String? = null,
    @SerialName("reasoning_content") val reasoningContent: String? = null,
    @SerialName("reasoning") val reasoning: String? = null
)
