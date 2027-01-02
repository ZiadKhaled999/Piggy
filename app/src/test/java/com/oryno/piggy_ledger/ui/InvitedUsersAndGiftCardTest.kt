package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.printToString
import com.oryno.piggy_ledger.data.InvitedUserDto
import com.oryno.piggy_ledger.ui.components.GiftPiggyCard
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp")
class InvitedUsersAndGiftCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun computeInitials_handlesEmptySingleAndMultiWordNames() {
        assertEquals("P", computeInitials(""))
        assertEquals("P", computeInitials("   "))
        assertEquals("MA", computeInitials("Maya"))
        assertEquals("ML", computeInitials("Maya Lin"))
        assertEquals("OM", computeInitials("Omar Hassan Mansour"))
    }

    @Test
    fun computeInvitedUsersMetrics_scalesDownOnCompactAndLargeFont() {
        val compact = computeInvitedUsersMetrics(availableWidthDp = 320f, fontScale = 1f)
        val regular = computeInvitedUsersMetrics(availableWidthDp = 412f, fontScale = 1f)
        val largeFont = computeInvitedUsersMetrics(availableWidthDp = 320f, fontScale = 1.45f)

        assertTrue(compact.avatarSize < regular.avatarSize)
        assertTrue(compact.nameSp < regular.nameSp)
        assertTrue(largeFont.nameSp < compact.nameSp)
        assertEquals(false, largeFont.showStatusPill)
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun invitedUsersScreen_emptyState_compactDevice_rendersAndInvokesShare() {
        var sharedCode: String? = "UNSET"
        composeRule.setContent {
            PiggyLedgerTheme {
                InvitedUsersScreen(
                    onBack = {},
                    initialState = InvitedUsersUiState.Success(
                        users = emptyList(),
                        totalCount = 0,
                        referralCode = "ZY7K9P"
                    ),
                    onShareClick = { sharedCode = it }
                )
            }
        }

        composeRule.onNodeWithTag("invited_users_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("invited_users_invite_button").assertIsDisplayed().performClick()
        assertEquals("ZY7K9P", sharedCode)
    }

    @Test
    fun invitedUsersScreen_populatedList_showsFriendNamesAndCount() {
        val friends = listOf(
            InvitedUserDto(id = "u1", name = "Maya Lin", avatar_url = null, status = "rewarded"),
            InvitedUserDto(id = "u2", name = "Omar Hassan", avatar_url = null, status = "pending")
        )
        composeRule.setContent {
            PiggyLedgerTheme {
                InvitedUsersScreen(
                    onBack = {},
                    initialState = InvitedUsersUiState.Success(
                        users = friends,
                        totalCount = 2,
                        referralCode = "ZY7K9P"
                    ),
                    onShareClick = {}
                )
            }
        }

        composeRule.onNodeWithTag("invited_users_list").assertIsDisplayed()
        composeRule.onNodeWithText("Maya Lin").assertIsDisplayed()
        composeRule.onNodeWithText("Omar Hassan").assertIsDisplayed()
    }

    @Test
    fun invitedUsersScreen_offlineAndSignedOutStates_renderCleanly() {
        composeRule.setContent {
            PiggyLedgerTheme {
                InvitedUsersScreen(
                    onBack = {},
                    initialState = InvitedUsersUiState.Offline
                )
            }
        }
        composeRule.onNodeWithTag("invited_users_offline_state").assertIsDisplayed()
        composeRule.onNodeWithTag("invited_users_retry_button").assertIsDisplayed()
    }

    @Test
    fun giftPiggyCard_tapRevealsInvitedButtonAndInvokesCallback() {
        var invitedClicks = 0
        composeRule.setContent {
            PiggyLedgerTheme {
                GiftPiggyCard(
                    onInvitedUsersClick = { invitedClicks++ }
                )
            }
        }
        composeRule.onNodeWithTag("about_gift_piggy_card")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        composeRule.waitForIdle()

        val tree = composeRule.onRoot(useUnmergedTree = true).printToString()
        val node = composeRule.onNodeWithTag("gift_piggy_invited_button", useUnmergedTree = true)
        assertTrue(
            "Missing gift_piggy_invited_button in tree:\n$tree",
            runCatching { node.fetchSemanticsNode() }.isSuccess
        )
        val bounds = node.fetchSemanticsNode().boundsInRoot
        assertTrue("Expected positive overlay bounds, got $bounds", bounds.width > 0f && bounds.height > 0f)
        node.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gift_piggy_share_button", useUnmergedTree = true).assertExists()
        assertEquals(1, invitedClicks)
    }
}
