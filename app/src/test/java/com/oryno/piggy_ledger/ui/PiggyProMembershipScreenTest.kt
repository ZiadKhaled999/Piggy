package com.oryno.piggy_ledger.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class PiggyProMembershipScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun proMembershipScreen_rendersHeroCardsSingleSlideDemosAndPlayManage() {
        val context = RuntimeEnvironment.getApplication()
        var closed = 0
        var managedPlay = 0

        composeRule.setContent {
            PiggyLedgerTheme {
                PiggyProMembershipContent(
                    statusSubtitle = context.getString(R.string.pro_yours_status_active),
                    onClose = { closed++ },
                    onManagePlaySubscription = { managedPlay++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pro_membership_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("subscription_celebration_overlay").assertDoesNotExist()
        composeRule.onNodeWithTag("pro_membership_emblem").assertIsDisplayed()
        composeRule.onNodeWithTag("pro_membership_headline").assertIsDisplayed()
        composeRule.onNodeWithTag("pro_membership_status_check").assertIsDisplayed()
        composeRule.onNodeWithTag("pro_membership_status_subtitle").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.pro_yours_headline)).assertIsDisplayed()
        composeRule.onNodeWithTag("pro_membership_card_power").assertIsDisplayed()
        composeRule.onNodeWithTag("pro_membership_card_insights").performScrollTo().assertIsDisplayed()

        // Tap App Logos row -> opens single-slide Logos demo sheet without dots or CTA
        composeRule.onNodeWithTag("pro_perk_logos_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("paywall_single_demo_sheet_container").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.pw_slide_themes_huge)).assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_dots").assertDoesNotExist()
        composeRule.onNodeWithTag("paywall_cta_button").assertDoesNotExist()
        composeRule.onNodeWithTag("paywall_single_demo_close_button").performClick()
        composeRule.waitForIdle()

        // Tap Export & Backup row -> opens single-slide Export demo sheet without dots or CTA
        composeRule.onNodeWithTag("pro_perk_backup_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("paywall_single_demo_sheet_container").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.pw_slide_export_huge)).assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_dots").assertDoesNotExist()
        composeRule.onNodeWithTag("paywall_cta_button").assertDoesNotExist()
        composeRule.onNodeWithTag("paywall_single_demo_close_button").performClick()
        composeRule.waitForIdle()

        // Tap Manage subscription row -> triggers Play Store handler
        composeRule.onNodeWithTag("pro_perk_restore_row").performScrollTo().performClick()
        assertEquals(1, managedPlay)

        // Close button works
        composeRule.onNodeWithTag("pro_membership_close_button").performScrollTo().performClick()
        assertEquals(1, closed)

        // Tap Accounts perk row -> opens detail bottom sheet
        composeRule.onNodeWithTag("pro_perk_accounts_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(
            context.getString(R.string.pro_yours_perk_accounts_detail)
        ).assertIsDisplayed()
    }

    @Test
    fun proMembershipScreen_newSubscriptionCelebration_playsOnceWithoutBlockingUi() {
        val context = RuntimeEnvironment.getApplication()
        var celebrationCompletedCount = 0
        var closedCount = 0

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            var showCelebration by remember { mutableStateOf(true) }
            PiggyLedgerTheme {
                PiggyProMembershipContent(
                    statusSubtitle = context.getString(R.string.pro_yours_status_active),
                    showSubscriptionCelebration = showCelebration,
                    onSubscriptionCelebrationFinished = {
                        celebrationCompletedCount++
                        showCelebration = false
                    },
                    onClose = { closedCount++ }
                )
            }
        }

        // Initial composition shows the overlay without blocking touches to underlying controls
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("subscription_celebration_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("pro_membership_close_button").performClick()
        assertEquals(1, closedCount)

        // Advance halfway (~1.5s past impact): confetti celebration is still running, not finished yet
        repeat(95) {
            composeRule.mainClock.advanceTimeBy(16L)
            composeRule.mainClock.advanceTimeByFrame()
        }
        composeRule.waitForIdle()
        assertEquals(0, celebrationCompletedCount)
        composeRule.onNodeWithTag("subscription_celebration_overlay").assertIsDisplayed()

        // Advance past full 4.2s single cycle: completes once and removes overlay
        repeat(190) {
            composeRule.mainClock.advanceTimeBy(16L)
            composeRule.mainClock.advanceTimeByFrame()
        }
        composeRule.waitForIdle()
        assertEquals(1, celebrationCompletedCount)
        composeRule.onNodeWithTag("subscription_celebration_overlay").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ar-w360dp-h780dp")
    fun proMembershipScreen_arabicRtl_rendersProperly() {
        val context = RuntimeEnvironment.getApplication()

        composeRule.setContent {
            PiggyLedgerTheme {
                PiggyProMembershipContent(
                    statusSubtitle = context.getString(R.string.pro_yours_status_active),
                    onClose = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pro_membership_screen").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.pro_yours_headline)).assertIsDisplayed()
    }
}
