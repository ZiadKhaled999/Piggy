package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        composeRule.onNodeWithTag("timeout_card_custom").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Not now", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Later", ignoreCase = true).assertDoesNotExist()

        // Click Instant card then click Save Lock Timer
        composeRule.onNodeWithTag("timeout_options_card").assertIsDisplayed()
        composeRule.onNodeWithTag("timeout_option_15m").performClick()
        composeRule.onNodeWithTag("timeout_card_instant").performClick()
        composeRule.onNodeWithTag("security_timeout_save_button").performClick()
        assertEquals(0L, savedSeconds)
    }

    @Test
    fun lockTimeoutSetup_selectsPresetOption15Minutes() {
        var savedSeconds = -1L

        composeRule.setContent {
            PiggyLedgerTheme {
                LockTimeoutSetupContent(
                    currentTimeoutSeconds = 3600L,
                    onSaveTimeout = { savedSeconds = it },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("timeout_option_15m").performClick()
        composeRule.onNodeWithTag("security_timeout_save_button").performClick()
        assertEquals(900L, savedSeconds)
    }

    @Test
    fun screenProtectionSetup_rendersLightPinkLayoutAndTriggersToggle() {
        val context = RuntimeEnvironment.getApplication()
        var toggled = 0
        var backed = 0

        composeRule.setContent {
            PiggyLedgerTheme {
                ScreenProtectionSetupContent(
                    isScreenshotProtected = false,
                    onToggleScreenProtection = { toggled++ },
                    onBack = { backed++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("security_screen_protection_hero_icon").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.security_screen_protection_page_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.security_screen_protection_page_subtitle)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.security_screen_protection_enable_cta)).assertIsDisplayed()

        composeRule.onNodeWithTag("security_screen_protection_primary_button").performClick()
        assertEquals(1, toggled)

        composeRule.onNodeWithTag("security_subpage_back_button").performClick()
        assertEquals(1, backed)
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

        composeRule.onNodeWithTag("timeout_card_custom").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("timeout_wheel_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("wheel_value_column").assertIsDisplayed()
        composeRule.onNodeWithTag("wheel_unit_column").assertIsDisplayed()

        // Click Done inside bottom sheet
        composeRule.onNodeWithTag("wheel_picker_save_button").performClick()
        composeRule.waitForIdle()

        // Click primary Save Lock Timer button
        composeRule.onNodeWithTag("security_timeout_save_button").performClick()
        // Default picker starts at 10 Minutes (600L) or >= 1L
        assert(savedSeconds >= 1L)
    }

    @Test
    fun securitySettings_cardsStayCompactAndTriggerNavigation_360dp() {
        val context = RuntimeEnvironment.getApplication()
        var timeoutClicks = 0
        var biometricClicks = 0
        var screenProtectionClicks = 0

        composeRule.setContent {
            PiggyLedgerTheme {
                SecuritySettingsContent(
                    isBiometricEnabled = true,
                    isScreenshotProtected = false,
                    lockTimeoutSeconds = 0L,
                    onNavigateToTimeout = { timeoutClicks++ },
                    onNavigateToBiometric = { biometricClicks++ },
                    onNavigateToScreenProtection = { screenProtectionClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.lock_timeout)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.biometric_lock)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.screenshot_protection)).assertIsDisplayed()

        listOf(
            "security_lock_timeout_card",
            "security_biometric_lock_card",
            "security_screen_protection_card"
        ).forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            val heightDp = with(composeRule.density) { bounds.height.toDp() }
            assertTrue("Expected $tag height <= 135dp on 360dp screen, was $heightDp", heightDp <= 135.dp)
        }

        composeRule.onNodeWithTag("security_lock_timeout_card").performClick()
        composeRule.onNodeWithTag("security_biometric_lock_card").performClick()
        composeRule.onNodeWithTag("security_screen_protection_card").performClick()

        assertEquals(1, timeoutClicks)
        assertEquals(1, biometricClicks)
        assertEquals(1, screenProtectionClicks)
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun securitySettings_cardsStayCompactOnNarrow320dpScreen() {
        val context = RuntimeEnvironment.getApplication()

        composeRule.setContent {
            PiggyLedgerTheme {
                SecuritySettingsContent(
                    isBiometricEnabled = false,
                    isScreenshotProtected = true,
                    lockTimeoutSeconds = 900L,
                    onNavigateToTimeout = {},
                    onNavigateToBiometric = {},
                    onNavigateToScreenProtection = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("security_lock_timeout_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("security_biometric_lock_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("security_screen_protection_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.screenshot_protection_desc)).assertIsDisplayed()

        listOf(
            "security_lock_timeout_card",
            "security_biometric_lock_card",
            "security_screen_protection_card"
        ).forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
            val heightDp = with(composeRule.density) { bounds.height.toDp() }
            assertTrue("Expected $tag height <= 145dp on 320dp screen, was $heightDp", heightDp <= 145.dp)
        }
    }
}
