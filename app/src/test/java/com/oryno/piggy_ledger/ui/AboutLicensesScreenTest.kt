package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h640dp")
class AboutLicensesScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun openSourceLicensesScreen_showsOneCardPerLicense_andRedirectsToLicenseUrlDirectly() {
        var backClicked = false
        var openedName: String? = null
        var openedUrl: String? = null

        composeRule.setContent {
            PiggyLedgerTheme {
                OpenSourceLicensesScreen(
                    onBack = { backClicked = true },
                    onOpenUrl = { name, url ->
                        openedName = name
                        openedUrl = url
                    }
                )
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("open_source_licenses_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("licenses_back_button")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        // Ensure service/library names are not listed on the license cards
        assertTrue(composeRule.onAllNodesWithText("Jetpack Compose", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("PostHog", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Clerk", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("RevenueCat", substring = true).fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("license_item_Apache License 2.0")
            .assertIsDisplayed()
            .performClick()

        composeRule.waitForIdle()
        assertEquals("Apache License 2.0", openedName)
        assertEquals("https://www.apache.org/licenses/LICENSE-2.0", openedUrl)

        composeRule.onNodeWithTag("license_item_MIT License")
            .assertIsDisplayed()
            .performClick()
        assertEquals("https://opensource.org/license/mit", openedUrl)

        composeRule.onNodeWithTag("license_item_Eclipse Public License 1.0")
            .assertIsDisplayed()
            .performClick()
        assertEquals("https://www.eclipse.org/legal/epl-v10.html", openedUrl)

        composeRule.onNodeWithTag("license_item_Icons8 License")
            .assertIsDisplayed()
            .performClick()
        assertEquals("https://icons8.com/license", openedUrl)

        composeRule.onNodeWithTag("licenses_back_button").performClick()
        composeRule.waitForIdle()
        assertTrue(backClicked)
    }
}
