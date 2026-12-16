package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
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
    fun openSourceLicensesScreen_hasFloatingBackButton_andOpensLicenseUrlDirectly() {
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

        val firstTag = "license_item_Jetpack Compose (UI, Material 3, Foundation, Navigation)"
        composeRule.onNodeWithTag(firstTag)
            .assertIsDisplayed()
            .performClick()

        composeRule.waitForIdle()
        assertEquals("Jetpack Compose (UI, Material 3, Foundation, Navigation)", openedName)
        assertEquals("https://developer.android.com/jetpack/compose", openedUrl)

        composeRule.onNodeWithTag("licenses_back_button").performClick()
        composeRule.waitForIdle()
        assertTrue(backClicked)
    }
}
