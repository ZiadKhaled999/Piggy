package com.oryno.piggy_ledger.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h740dp")
class SlideMessageChannelTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun slideMessageChannel_rendersOptions_andTogglesChannel() {
        var selectedChannel = AccountTrackingChannel.SMS
        var nextClicked = false
        var openAppPickerClicked = false

        composeRule.setContent {
            var channel by remember { mutableStateOf(AccountTrackingChannel.SMS) }
            PiggyLedgerTheme {
                SlideMessageChannel(
                    accountType = AccountType.BANK,
                    provider = "Banque du Caire",
                    logoUrl = null,
                    selectedChannel = channel,
                    onChannelSelected = {
                        channel = it
                        selectedChannel = it
                    },
                    linkedPackage = null,
                    linkedAppLabel = null,
                    onOpenAppPicker = { openAppPickerClicked = true },
                    onNext = { nextClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tracking_channel_sms_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_channel_notif_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_channel_continue_button").assertIsDisplayed()

        // Switch to Notification
        composeRule.onNodeWithTag("tracking_channel_notif_card").performClick()
        composeRule.waitForIdle()
        assertEquals(AccountTrackingChannel.NOTIFICATION, selectedChannel)

        // Select app button should now be visible
        composeRule.onNodeWithTag("tracking_channel_select_app_button").assertIsDisplayed().performClick()
        assertTrue(openAppPickerClicked)

        // Click continue
        composeRule.onNodeWithTag("tracking_channel_continue_button").performClick()
        assertTrue(nextClicked)
    }

    @Test
    fun notificationAccessPrompt_displaysAndAllowsDismiss() {
        var accessGranted = false
        var dismissed = false

        composeRule.setContent {
            PiggyLedgerTheme {
                NotificationAccessPromptBottomSheet(
                    providerName = "Banque du Caire",
                    onAccessGranted = { accessGranted = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("notification_access_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("notification_access_open_settings_button").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("notification_access_dismiss_button").assertIsDisplayed().performClick()
        assertTrue(dismissed)
    }
}
