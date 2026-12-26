package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h580dp")
class OnboardingResponsivenessTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun languageSelectionScreen_compactDevice_allPrimaryControlsDisplayedAndClickable() {
        var languageSelectedCount = 0
        var alreadyHaveAccountCount = 0

        composeRule.setContent {
            PiggyLedgerTheme {
                LanguageSelectionScreen(
                    onLanguageSelected = { languageSelectedCount++ },
                    onAlreadyHaveAccount = { alreadyHaveAccountCount++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("language_selection_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("language_title").assertIsDisplayed()
        composeRule.onNodeWithTag("language_option_en").assertIsDisplayed()
        composeRule.onNodeWithTag("language_option_ar").assertIsDisplayed()
        composeRule.onNodeWithTag("language_option_ar_eg").assertIsDisplayed()
        composeRule.onNodeWithTag("language_continue_button").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("language_already_account_button").assertIsDisplayed().assertIsEnabled()

        composeRule.onNodeWithTag("language_option_en").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("language_already_account_button").performClick()
        assertEquals(1, alreadyHaveAccountCount)
    }

    @Test
    @Config(qualifiers = "ar-w320dp-h580dp")
    fun languageSelectionScreen_arabicCompactDevice_displaysAllControlsCleanly() {
        composeRule.setContent {
            PiggyLedgerTheme {
                LanguageSelectionScreen(
                    onLanguageSelected = {},
                    onAlreadyHaveAccount = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("language_title").assertIsDisplayed()
        composeRule.onNodeWithTag("language_option_en").assertIsDisplayed()
        composeRule.onNodeWithTag("language_option_ar").assertIsDisplayed()
        composeRule.onNodeWithTag("language_option_ar_eg").assertIsDisplayed()
        composeRule.onNodeWithTag("language_continue_button").assertIsDisplayed()
        composeRule.onNodeWithTag("language_already_account_button").assertIsDisplayed()
    }

    @Test
    fun hearAboutUsScreen_compactDevice_selectOptionEnablesContinue() {
        var selectedResult: String? = null

        composeRule.setContent {
            PiggyLedgerTheme {
                HearAboutUsScreen(
                    onContinue = { selectedResult = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hear_about_us_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("hear_about_us_title").assertIsDisplayed()
        composeRule.onNodeWithTag("hear_about_us_continue_button").assertIsDisplayed().assertIsNotEnabled()

        composeRule.onNodeWithTag("hear_about_us_option_0").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hear_about_us_continue_button").assertIsEnabled().performClick()

        assertTrue(selectedResult != null)
    }

    @Test
    @Config(qualifiers = "ar-w320dp-h580dp")
    fun hearAboutUsScreen_arabicCompactDevice_rendersWithoutClipping() {
        composeRule.setContent {
            PiggyLedgerTheme {
                HearAboutUsScreen(onContinue = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hear_about_us_title").assertIsDisplayed()
        composeRule.onNodeWithTag("hear_about_us_option_0").assertIsDisplayed()
        composeRule.onNodeWithTag("hear_about_us_continue_button").assertIsDisplayed()
    }

    @Test
    fun onboardingScreen_compactDevice_navigatesAllSlidesWithoutOverflow() {
        val context = RuntimeEnvironment.getApplication()
        var completed = false

        composeRule.setContent {
            PiggyLedgerTheme {
                OnboardingScreen(
                    onComplete = { _, _, _, _, _, _ -> completed = true }
                )
            }
        }
        composeRule.waitForIdle()

        // Pages 0, 1, 2 (Hero slides)
        repeat(3) {
            composeRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed().performClick()
            composeRule.mainClock.advanceTimeBy(400L)
            composeRule.waitForIdle()
        }

        // Page 3 (SMS permission)
        composeRule.onNodeWithTag("grant_sms_permission_button").assertIsDisplayed()
        composeRule.onNodeWithTag("skip_sms_permission_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Page 4 (Notifications permission)
        composeRule.onNodeWithTag("grant_notif_permission_button").assertIsDisplayed()
        composeRule.onNodeWithTag("skip_notif_permission_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Page 5 (Intent)
        composeRule.onNodeWithTag("intent_card_0").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Page 6 (Intensity)
        composeRule.onNodeWithTag("intensity_card_1").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Page 7 (Financial Stress CNBC Slide)
        composeRule.onNodeWithTag("onboarding_insight_continue_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Pages 8, 9, 10 (Relatable statements)
        repeat(3) {
            composeRule.onNodeWithText(context.getString(R.string.yes_label)).assertIsDisplayed().performClick()
            composeRule.mainClock.advanceTimeBy(400L)
            composeRule.waitForIdle()
        }

        // Page 11 (PwC Insight)
        composeRule.onNodeWithTag("onboarding_pwc_continue_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Page 12 (Habit Streak)
        composeRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Page 13 (Gallup Insight)
        composeRule.onNodeWithTag("onboarding_gallup_continue_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Page 14 (Solutions Reviews Social Proof — hidden while SHOW_ONBOARDING_REVIEWS_SLIDE is false)
        if (SHOW_ONBOARDING_REVIEWS_SLIDE) {
            composeRule.onNodeWithTag("onboarding_reviews_screen").assertIsDisplayed()
            repeat(4) { idx ->
                composeRule.onNodeWithTag("onboarding_review_card_$idx").performTouchInput {
                    swipeRight(startX = 40f, endX = 280f, durationMillis = 120L)
                }
                composeRule.mainClock.advanceTimeBy(400L)
                composeRule.waitForIdle()
            }
            composeRule.onNodeWithTag("onboarding_review_card_4").performTouchInput {
                swipeLeft(startX = 280f, endX = 40f, durationMillis = 120L)
            }
            composeRule.mainClock.advanceTimeBy(1600L)
            composeRule.waitForIdle()
        } else {
            composeRule.onNodeWithTag("onboarding_reviews_screen").assertDoesNotExist()
        }

        // Page 15 (Personalized Roadmap -> wait for completion -> Next)
        composeRule.mainClock.advanceTimeBy(8000L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(1200L)
        composeRule.waitForIdle()

        // Page 16 (Supercharge x1 vs x7)
        composeRule.onNodeWithText("x7").assertIsDisplayed()
        composeRule.onNodeWithText("x1").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()

        // Page 17 (Ready to start -> Finish)
        composeRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed().performClick()
        assertTrue(completed)
    }

    @Test
    fun solutionsReviewSlide_fiveSwipes_finishesOnlyAfterFinalWaterDropAnimation() {
        var finishedCount = 0

        composeRule.setContent {
            PiggyLedgerTheme {
                SolutionsReviewSlide(
                    onFinished = { finishedCount++ },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("onboarding_reviews_title").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_reviews_pagination").assertIsDisplayed()
        composeRule.onNodeWithText("Moobliy").assertIsDisplayed()

        // Swipes 1-4 advance cards without triggering finale
        repeat(4) { idx ->
            composeRule.onNodeWithTag("onboarding_review_card_$idx").performTouchInput {
                swipeRight(startX = 40f, endX = 280f, durationMillis = 120L)
            }
            composeRule.mainClock.advanceTimeBy(400L)
            composeRule.waitForIdle()
            assertEquals(0, finishedCount)
        }

        // 5th swipe starts edge impact + comeback bounce + water-drop ripple
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("onboarding_review_card_4").performTouchInput {
            swipeRight(startX = 40f, endX = 280f, durationMillis = 120L)
        }
        composeRule.mainClock.advanceTimeBy(500L)
        // Mid-animation: water-drop active, not yet finished
        composeRule.onNodeWithTag("onboarding_reviews_water_drop").assertExists()
        assertFalse(finishedCount > 0)

        composeRule.mainClock.advanceTimeBy(1100L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals(1, finishedCount)
    }

    @Test
    @Config(qualifiers = "ar-w320dp-h580dp")
    fun solutionsReviewSlide_arabicCompactDevice_rendersCleanly() {
        val context = RuntimeEnvironment.getApplication()
        composeRule.setContent {
            PiggyLedgerTheme {
                SolutionsReviewSlide(
                    onFinished = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.onboarding_reviews_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.onboarding_review_1_author)).assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_reviews_pagination").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-w320dp-h580dp")
    fun insightSlidesAndFlashSale_arabicCompactDevice_renderCleanly() {
        composeRule.setContent {
            PiggyLedgerTheme {
                OnboardingFlashSaleScreen(
                    titleFontSize = 20.sp,
                    subtitleFontSize = 12.sp,
                    titleLineHeight = 25.sp,
                    subtitleLineHeight = 16.sp,
                    isSmallScreen = true
                )
            }
        }
        composeRule.waitForIdle()

        val context = RuntimeEnvironment.getApplication()
        composeRule.onNodeWithText(context.getString(R.string.onboarding_flash_sale_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.onboarding_flash_sale_discount)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.onboarding_flash_sale_annual)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.onboarding_flash_sale_monthly)).assertIsDisplayed()
    }
}
