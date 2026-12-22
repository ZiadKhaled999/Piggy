package com.oryno.piggy_ledger.analytics

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PiggyReplayModifiersTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun replayModifiers_returnIdentityWhenDisabled_andAttachWhenEnabled() {
        assertSame(Modifier, Modifier.piggyReplayMask(false))
        assertSame(Modifier, Modifier.piggyReplayUnmask(false))
        assertSame(Modifier, Modifier.piggyAutocaptureIgnore(false))

        assertNotSame(Modifier, Modifier.piggyReplayMask(true))
        assertNotSame(Modifier, Modifier.piggyReplayUnmask(true))
        assertNotSame(Modifier, Modifier.piggyAutocaptureIgnore(true))
    }

    @Test
    fun replayModifiers_composeCleanlyAcrossMaskedUnmaskedAndIgnoredNodes() {
        composeRule.setContent {
            PiggyLedgerTheme {
                Column(modifier = Modifier.piggyReplayUnmask()) {
                    Text(
                        text = "Account Balance Header",
                        modifier = Modifier
                            .piggyReplayUnmask()
                            .testTag("replay_unmasked_label")
                    )
                    Text(
                        text = "12,500 EGP",
                        modifier = Modifier
                            .piggyReplayMask()
                            .testTag("replay_masked_amount")
                    )
                    OutlinedTextField(
                        value = "1234",
                        onValueChange = {},
                        modifier = Modifier
                            .piggyReplayMask()
                            .piggyAutocaptureIgnore()
                            .testTag("replay_ignored_input")
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("replay_unmasked_label").assertIsDisplayed()
        composeRule.onNodeWithTag("replay_masked_amount").assertIsDisplayed()
        composeRule.onNodeWithTag("replay_ignored_input").assertIsDisplayed()
    }
}
