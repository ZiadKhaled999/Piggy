package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp")
class AppLogosScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appLogosContent_rendersHeroAndOptionsWithoutNamesAndSelectsOption() {
        val context = RuntimeEnvironment.getApplication()
        var appliedKey: String? = null
        var backed = 0

        composeRule.setContent {
            PiggyLedgerTheme {
                AppLogosContent(
                    isPremium = true,
                    currentIconKey = "wow",
                    onBack = { backed++ },
                    onApplyIcon = { appliedKey = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_logos_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_hero_preview").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.app_logos_page_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.app_logos_page_subtitle)).assertIsDisplayed()

        // Verify logo filenames are NOT displayed to the user
        composeRule.onNodeWithText("haa.png", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("weird.png", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("classic.png", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("wow.png", ignoreCase = true).assertDoesNotExist()

        // All options are present in the row
        composeRule.onNodeWithTag("app_logo_option_haa").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logo_option_weird").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logo_option_classic").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logo_option_wow").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logo_option_search").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logo_option_swim").assertIsDisplayed()

        // Select "haa" option and click save
        composeRule.onNodeWithTag("app_logo_option_haa").performClick()
        composeRule.onNodeWithTag("app_logos_save_button").performClick()
        assertEquals("haa", appliedKey)

        // Test back button
        composeRule.onNodeWithTag("app_logos_back_button").performClick()
        assertEquals(1, backed)
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun appLogosContent_compactDevice_rendersProperly() {
        composeRule.setContent {
            PiggyLedgerTheme {
                AppLogosContent(
                    isPremium = false,
                    currentIconKey = "wow",
                    onBack = {},
                    onApplyIcon = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_logos_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_options_row").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_save_button").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-w360dp-h780dp")
    fun appLogosContent_arabic_rendersSingleLineTitleAndTriggersSave() {
        val context = RuntimeEnvironment.getApplication()
        var appliedKey: String? = null
        val title = context.getString(R.string.app_logos_page_title)
        org.junit.Assert.assertFalse("Title must not contain hardcoded newline stacking", title.contains("\n"))

        composeRule.setContent {
            PiggyLedgerTheme {
                AppLogosContent(
                    isPremium = false,
                    currentIconKey = "classic",
                    onBack = {},
                    onApplyIcon = { appliedKey = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_logos_title").assertIsDisplayed()
        composeRule.onNodeWithText(title).assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_save_button").performClick()
        assertEquals("classic", appliedKey)
    }
}
