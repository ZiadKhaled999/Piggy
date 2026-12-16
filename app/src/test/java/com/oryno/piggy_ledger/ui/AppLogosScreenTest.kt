package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private fun advanceSplashTransitionFrames() {
        composeRule.waitForIdle()
        repeat(60) {
            composeRule.mainClock.advanceTimeBy(16L)
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }
    }

    @Test
    fun appLogosContent_rendersParallaxWheelOpensPreviewAndAppliesSelectedLogo() {
        val context = RuntimeEnvironment.getApplication()
        var appliedKey: String? = null
        var backed = 0

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PiggyLedgerTheme {
                AppLogosContent(
                    isPremium = true,
                    currentIconKey = "haa",
                    onBack = { backed++ },
                    onApplyIcon = { appliedKey = it }
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithTag("app_logos_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_options_row").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_wheel_title").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_back_button").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.big_logo_logos)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.app_logos_wheel_subtitle)).assertIsDisplayed()

        // Verify logo filenames are NOT displayed to the user
        composeRule.onNodeWithText("haa.png", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("weird.png", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("classic.png", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("wow.png", ignoreCase = true).assertDoesNotExist()

        // Back button on Screen 1 invokes onBack
        composeRule.onNodeWithTag("app_logos_back_button").performClick()
        assertEquals(1, backed)

        // Tap the centered "haa" circle to trigger the liquid splash transition to Screen 2
        composeRule.onNodeWithTag("app_logo_option_haa").assertIsDisplayed().performClick()
        advanceSplashTransitionFrames()

        // Screen 2 phone preview, labels, back chevron, and save CTA are displayed
        composeRule.onNodeWithTag("app_logos_back_button").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_hero_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_title").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.app_logos_preview_title)).assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_subtitle").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_save_button").assertIsDisplayed()

        // Clicking save triggers real app apply callback with the active logo key
        composeRule.onNodeWithTag("app_logos_save_button").performClick()
        assertEquals("haa", appliedKey)

        // Back button closes Screen 2 back to the parallax wheel without popping the route
        composeRule.onNodeWithTag("app_logos_back_button").performClick()
        advanceSplashTransitionFrames()
        composeRule.onNodeWithTag("app_logos_wheel_title").assertIsDisplayed()
        assertEquals(1, backed)
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun appLogosContent_compactDevice_rendersWheelAndPreviewProperly() {
        composeRule.mainClock.autoAdvance = false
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
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithTag("app_logos_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_options_row").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logo_option_wow").assertIsDisplayed().performClick()
        advanceSplashTransitionFrames()

        composeRule.onNodeWithTag("app_logos_hero_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_save_button").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-w360dp-h780dp")
    fun appLogosContent_arabic_rendersLocalizedHeaderAndTriggersSave() {
        val context = RuntimeEnvironment.getApplication()
        var appliedKey: String? = null
        val wheelTitle = context.getString(R.string.big_logo_logos)
        val previewTitle = context.getString(R.string.app_logos_preview_title)
        assertFalse("Title must not contain hardcoded newline stacking", wheelTitle.contains("\n"))

        composeRule.mainClock.autoAdvance = false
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
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithTag("app_logos_wheel_title").assertIsDisplayed()
        composeRule.onNodeWithText(wheelTitle).assertIsDisplayed()

        composeRule.onNodeWithTag("app_logo_option_classic").performClick()
        advanceSplashTransitionFrames()

        composeRule.onNodeWithTag("app_logos_title").assertIsDisplayed()
        composeRule.onNodeWithText(previewTitle).assertIsDisplayed()
        composeRule.onNodeWithTag("app_logos_save_button").performClick()
        assertEquals("classic", appliedKey)
    }
}
