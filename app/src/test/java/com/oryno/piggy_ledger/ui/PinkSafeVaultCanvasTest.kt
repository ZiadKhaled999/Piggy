package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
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
@Config(sdk = [35], qualifiers = "w320dp-h580dp")
class PinkSafeVaultCanvasTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun biometricLockScreen_compactDevice_rendersVaultCanvasAndUnlockButton() {
        val context = RuntimeEnvironment.getApplication()
        var unlockClicks = 0

        composeRule.setContent {
            PiggyLedgerTheme {
                BiometricLockScreen(
                    onUnlockClick = { unlockClicks++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("biometric_lock_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("biometric_vault_canvas")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.biometric_vault_animation_desc)
        ).assertIsDisplayed()

        composeRule.onNodeWithText("Piggy Ledger").assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.app_locked_privacy_desc)
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("biometric_unlock_button")
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, unlockClicks)
    }

    @Test
    fun pinkSafeVaultCanvas_animatesToLockedStateAndReplaysOnClick() {
        composeRule.mainClock.autoAdvance = false

        composeRule.setContent {
            PiggyLedgerTheme {
                PinkSafeVaultCanvas(
                    contentDescription = "Animated pink vault",
                    modifier = Modifier
                        .width(240.dp)
                        .aspectRatio(420f / 340f)
                )
            }
        }

        // Advance through Stage 1 (0 -> 1.3s), transition (1.3s -> 2.0s), and settled locked state
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.mainClock.advanceTimeBy(1000L)
        composeRule.mainClock.advanceTimeBy(600L)

        composeRule.onNodeWithTag("biometric_vault_canvas")
            .assertIsDisplayed()
            .performClick()

        // Advance through full replay timeline (2.0s) again
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.mainClock.advanceTimeBy(1100L)
        composeRule.mainClock.advanceTimeBy(600L)

        composeRule.onNodeWithTag("biometric_vault_canvas").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ar-w320dp-h580dp")
    fun biometricLockScreen_arabicCompactDevice_rendersCleanly() {
        val context = RuntimeEnvironment.getApplication()

        composeRule.setContent {
            PiggyLedgerTheme {
                BiometricLockScreen(onUnlockClick = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("biometric_vault_canvas").assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.app_locked_privacy_desc)
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("biometric_unlock_button").assertIsDisplayed()
    }
}
