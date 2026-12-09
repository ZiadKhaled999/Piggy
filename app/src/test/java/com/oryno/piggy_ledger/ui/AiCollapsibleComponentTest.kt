package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ai.SovereignAiResponse
import com.oryno.piggy_ledger.ai.UiBlock
import com.oryno.piggy_ledger.data.AiChatMessage
import com.oryno.piggy_ledger.ui.chat.AiCollapsibleComponentCard
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp")
class AiCollapsibleComponentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val aiJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        classDiscriminator = "type"
        encodeDefaults = true
    }

    @Test
    fun collapsibleComponentCard_togglesBetweenExpandedAndCollapsed() {
        composeRule.setContent {
            PiggyLedgerTheme {
                AiCollapsibleComponentCard(
                    title = "Spending Breakdown",
                    summary = "3 entries",
                    testTagKey = "sample_card"
                ) {
                    androidx.compose.material3.Text("Inside Body Content")
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ai_component_toggle_sample_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_component_content_sample_card").assertIsDisplayed()
        composeRule.onNodeWithText("Inside Body Content").assertIsDisplayed()

        // Collapse
        composeRule.onNodeWithTag("ai_component_toggle_sample_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_component_content_sample_card").assertDoesNotExist()

        // Expand again
        composeRule.onNodeWithTag("ai_component_toggle_sample_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_component_content_sample_card").assertIsDisplayed()
        composeRule.onNodeWithText("Inside Body Content").assertIsDisplayed()
    }

    @Test
    fun chatMessageItem_multiBlocksRenderCollapseAllAndToggleIndividualCards() {
        val context = RuntimeEnvironment.getApplication()
        val payload = SovereignAiResponse(
            currentArchetype = "ANALYST",
            archetypeRationale = "Here is your overview.",
            uiBlocks = listOf(
                UiBlock.KpiCardBlock(
                    title = "Monthly Net",
                    primaryValue = "4,500 EGP",
                    subValue = "Saved 30%",
                    trend = "UP"
                ),
                UiBlock.StreakHeroBlock(
                    currentStreak = 9,
                    longestStreak = 14,
                    hasActionToday = true
                )
            )
        )
        val msg = AiChatMessage(
            id = "msg-42",
            conversationId = "conv-1",
            role = "assistant",
            content = aiJson.encodeToString(payload),
            timestamp = 1_700_000_000_000L
        )

        composeRule.setContent {
            PiggyLedgerTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    ChatMessageItem(
                        message = msg,
                        shouldStream = false,
                        onAnimationComplete = {},
                        onCtaClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ai_blocks_toggle_all").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.ai_collapse_all)).assertIsDisplayed()
        composeRule.onNodeWithTag("ai_component_content_msg-42_block_kpi_0").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_component_content_msg-42_block_streak_hero_1").assertIsDisplayed()

        // Collapse all
        composeRule.onNodeWithTag("ai_blocks_toggle_all").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.ai_expand_all)).assertIsDisplayed()
        composeRule.onNodeWithTag("ai_component_content_msg-42_block_kpi_0").assertDoesNotExist()
        composeRule.onNodeWithTag("ai_component_content_msg-42_block_streak_hero_1").assertDoesNotExist()

        // Re-expand single component individually
        composeRule.onNodeWithTag("ai_component_toggle_msg-42_block_kpi_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_component_content_msg-42_block_kpi_0").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_component_content_msg-42_block_streak_hero_1").assertDoesNotExist()
    }

    @Test
    fun formattedMarkdownText_wrapsTablesInCollapsibleCard() {
        val markdown = """
            Here is your forecast:
            
            | Item | Cost |
            | --- | --- |
            | Coffee | 120 EGP |
        """.trimIndent()

        composeRule.setContent {
            PiggyLedgerTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    FormattedMarkdownText(markdown)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ai_component_toggle_md_table_1").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_component_content_md_table_1").assertIsDisplayed()

        composeRule.onNodeWithTag("ai_component_toggle_md_table_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ai_component_content_md_table_1").assertDoesNotExist()
    }
}
