package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.auth.AuthWelcomeShowcase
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
class AuthWelcomeShowcaseTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun authWelcomeShowcase_rendersCenteredHeaderMotivatingHeroWithoutSloganAndSingleGetStarted() {
        val context = RuntimeEnvironment.getApplication()
        var getStartedClicks = 0

        // The feature wheel runs a continuous frame loop, so drive the clock manually.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PiggyLedgerTheme {
                AuthWelcomeShowcase(
                    onGetStartedClick = { getStartedClicks++ }
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(800L)
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithTag("auth_brand_header").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.app_name)).assertIsDisplayed()
        composeRule.onNodeWithText("Today").assertDoesNotExist()
        composeRule.onNodeWithText("MRR").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_welcome_signin_button").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_pagination_dots").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_quote_pager").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_hero_slogan").assertDoesNotExist()

        composeRule.onNodeWithText(context.getString(R.string.auth_hero_single_title)).assertIsDisplayed()
        composeRule.onNodeWithTag("auth_hero_subtitle").assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.auth_hero_single_subtitle)).assertDoesNotExist()

        composeRule.onNodeWithTag("auth_welcome_get_started_button").performClick()
        assertEquals(1, getStartedClicks)
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun authWelcomeShowcase_compactDevice_rendersMotivatingHeroAndGetStarted() {
        // The feature wheel runs a continuous frame loop, so drive the clock manually.
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PiggyLedgerTheme {
                AuthWelcomeShowcase(
                    onGetStartedClick = {}
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(800L)
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("auth_brand_header").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_hero_slogan").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_hero_title").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_hero_subtitle").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_welcome_get_started_button").assertIsDisplayed()
    }
}
