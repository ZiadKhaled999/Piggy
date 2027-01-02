package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h580dp")
class PermissionHealthBottomSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun permissionBottomSheet_compactDevice_allControlsDisplayedAndClickable() {
        var dismissClicked = 0
        var refreshCount = 0

        composeRule.setContent {
            PiggyLedgerTheme {
                PermissionHealthBottomSheet(
                    hasSms = false,
                    hasNotification = false,
                    hasNotificationAccess = false,
                    hasContacts = false,
                    hasMic = false,
                    onRefreshPermissions = { refreshCount++ },
                    onDismiss = { dismissClicked++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("permission_health_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("permission_sheet_close_button").assertIsDisplayed().performClick()
        assertEquals(1, dismissClicked)

        composeRule.onNodeWithTag("permission_grant_missing_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()

        composeRule.onNodeWithTag("permission_sheet_maybe_later_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
    }

    @Test
    fun permissionBottomSheet_allCriticalGranted_showsContinueButton() {
        var dismissClicked = 0

        composeRule.setContent {
            PiggyLedgerTheme {
                PermissionHealthBottomSheet(
                    hasSms = true,
                    hasNotification = true,
                    hasNotificationAccess = true,
                    hasContacts = true,
                    hasMic = false,
                    onRefreshPermissions = {},
                    onDismiss = { dismissClicked++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("permission_continue_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        assertEquals(1, dismissClicked)
    }

    @Test
    fun permissionBottomSheet_missingNotificationAccess_showsGrantMissingButton() {
        composeRule.setContent {
            PiggyLedgerTheme {
                PermissionHealthBottomSheet(
                    hasSms = true,
                    hasNotification = true,
                    hasNotificationAccess = false,
                    hasContacts = false,
                    hasMic = false,
                    onRefreshPermissions = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("permission_grant_missing_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
    }
}
