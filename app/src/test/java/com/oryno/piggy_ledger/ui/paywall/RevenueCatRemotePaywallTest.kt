package com.oryno.piggy_ledger.ui.paywall

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class RevenueCatRemotePaywallTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun errorView_displaysRetryAndCloseWithoutHardcodedCustomPaywall() {
        var retried = false
        var closed = false

        composeRule.setContent {
            PiggyLedgerTheme {
                RevenueCatRemotePaywallErrorView(
                    message = "Unable to load RevenueCat paywall.",
                    onRetry = { retried = true },
                    onClose = { closed = true }
                )
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("revenuecat_paywall_error_view").assertIsDisplayed()
        composeRule.onNodeWithText("Unable to load RevenueCat paywall.").assertIsDisplayed()
        composeRule.onNodeWithTag("revenuecat_paywall_retry_button").assertIsDisplayed().performClick()
        assertTrue(retried)

        composeRule.onNodeWithTag("revenuecat_paywall_close_button").assertIsDisplayed().performClick()
        assertTrue(closed)

        composeRule.onNodeWithText("Slide to Unlock Pro").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun compactScreenAndLargeFont_keepsRetryAndCloseAccessible() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current.density
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity, fontScale = 1.4f)
            ) {
                PiggyLedgerTheme {
                    RevenueCatRemotePaywallErrorView(
                        message = "",
                        onRetry = {},
                        onClose = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("revenuecat_paywall_retry_button").assertIsDisplayed()
        composeRule.onNodeWithTag("revenuecat_paywall_close_button").assertIsDisplayed()
    }
}
