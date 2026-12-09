package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp")
class AiChatAndGoalOverviewUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyChatState_rendersWelcomePhraseWithInlineUsernameAndPunctuation() {
        val context = RuntimeEnvironment.getApplication()

        composeRule.setContent {
            PiggyLedgerTheme {
                EmptyChatState(
                    userName = "Ziad",
                    isLimitReached = false,
                    onSuggestionClick = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ai_welcome_headline").assertIsDisplayed()
        composeRule.onNodeWithText("Ziad", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("ai_inspirational_quote").assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.ai_quote_1)).assertDoesNotExist()
        composeRule.onNodeWithText(
            context.getString(R.string.ai_welcome_headline)
        ).assertDoesNotExist()
    }

    @Test
    fun goalOverviewContent_rendersUnifiedDetailCardWithAllMetadataRows() {
        val context = RuntimeEnvironment.getApplication()
        val goal = Goal(
            id = "goal-1",
            name = "Emergency Fund",
            targetAmount = 5000.0
        )

        composeRule.setContent {
            PiggyLedgerTheme {
                LazyColumn {
                    overviewContent(
                        goal = goal,
                        daysRunning = 3L,
                        avgDaily = 200.0,
                        estCompletionDate = "Dec 28, 2026",
                        establishedDate = "Dec 06, 2026",
                        savedAmount = 600.0,
                        isPrivacyMode = false,
                        currencySymbol = "EGP"
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("goal_overview_info_card").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.established_date_label)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.days_since_start_label)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.avg_daily_saving_label)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.est_completion_date_label)).assertIsDisplayed()
        composeRule.onNodeWithText("Dec 06, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("3 days").assertIsDisplayed()
        composeRule.onNodeWithText("EGP200.00").assertIsDisplayed()
        composeRule.onNodeWithText("Dec 28, 2026").assertIsDisplayed()
    }
}
