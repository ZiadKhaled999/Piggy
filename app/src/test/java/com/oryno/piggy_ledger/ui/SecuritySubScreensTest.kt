package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class SecuritySubScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun biometricLockSetup_rendersLightPinkLayoutWithoutLaterButtonAndTriggersToggle() {
        val context = RuntimeEnvironment.getApplication()
        var toggled = 0
        var backed = 0

        composeRule.setContent {
            PiggyLedgerTheme {
                BiometricLockSetupContent(
                    isBiometricEnabled = false,
                    onToggleBiometric = { toggled++ },
                    onBack = { backed++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("security_biometric_hero_icon").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.security_biometric_page_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.security_biometric_page_subtitle)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.security_biometric_enable_cta)).assertIsDisplayed()

        // Must strictly omit any "Not now" or "Later" secondary dismiss action
        composeRule.onNodeWithText("Not now", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Later", ignoreCase = true).assertDoesNotExist()

        composeRule.onNodeWithTag("security_biometric_primary_button").performClick()
        assertEquals(1, toggled)

        composeRule.onNodeWithTag("security_subpage_back_button").performClick()
        assertEquals(1, backed)
    }

    @Test
    fun lockTimeoutSetup_rendersInstantAndCustomCards_andSavesInstant() {
        val context = RuntimeEnvironment.getApplication()
        var savedSeconds = -1L

        composeRule.setContent {
            PiggyLedgerTheme {
                LockTimeoutSetupContent(
                    currentTimeoutSeconds = 300L,
                    onSaveTimeout = { savedSeconds = it },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("security_timeout_hero_icon").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.security_timeout_page_title)).assertIsDisplayed()
        composeRule.onNodeWithTag("timeout_card_instant").assertIsDisplayed()
        composeRule.onNodeWithTag("timeout_card_custom").assertIsDisplayed()

        composeRule.onNodeWithText("Not now", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Later", ignoreCase = true).assertDoesNotExist()

        // Click Instant card then click Save Lock Timer
        composeRule.onNodeWithTag("timeout_card_instant").performClick()
        composeRule.onNodeWithTag("security_timeout_save_button").performClick()
        assertEquals(0L, savedSeconds)
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun lockTimeoutSetup_opensWheelPickerBottomSheet_savesCustomTimeout() {
        var savedSeconds = -1L

        composeRule.setContent {
            PiggyLedgerTheme {
                LockTimeoutSetupContent(
                    currentTimeoutSeconds = 0L,
                    onSaveTimeout = { savedSeconds = it },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("timeout_card_custom").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("timeout_wheel_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("wheel_hours_column").assertIsDisplayed()
        composeRule.onNodeWithTag("wheel_minutes_column").assertIsDisplayed()

        // Click Save inside bottom sheet
        composeRule.onNodeWithTag("wheel_picker_save_button").performClick()
        composeRule.waitForIdle()

        // Click primary Save Lock Timer button
        composeRule.onNodeWithTag("security_timeout_save_button").performClick()
        // Default picker has minutes >= 1 (e.g. 5 minutes = 300L or >= 60L)
        assert(savedSeconds >= 60L)
    }
}
