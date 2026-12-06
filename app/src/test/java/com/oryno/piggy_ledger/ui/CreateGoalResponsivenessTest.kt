package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Guards the small-screen layout of the goal creation form. The form previously used a
 * non-scrolling Column with generous spacing, so the primary action could be pushed off
 * screen on short devices.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h480dp")
class CreateGoalResponsivenessTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun createGoalScreen_compactDevice_formScrollsAndSubmitReachable() {
        composeRule.setContent {
            PiggyLedgerTheme {
                CreateGoalScreen(
                    onGoalCreated = { _, _ -> },
                    onBack = {},
                    appCurrency = "USD"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("create_goal_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("create_goal_name_field").assertIsDisplayed()

        composeRule.onNodeWithTag("create_goal_name_field").performTextInput("Vacation")
        composeRule.waitForIdle()

        // The amount field and submit button live below the fold on a 320x480 device; scrolling
        // must be able to reach them without clipping.
        composeRule.onNodeWithTag("create_goal_amount_field").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("create_goal_amount_field").performTextInput("500")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("create_goal_submit").performScrollTo().assertIsDisplayed().assertIsEnabled()
    }
}
