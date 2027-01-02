package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.oryno.piggy_ledger.data.AchievementSnapshot
import com.oryno.piggy_ledger.data.AchievementsManager
import com.oryno.piggy_ledger.data.StreakManager
import com.oryno.piggy_ledger.ui.components.AchievementUnlockedBottomSheet
import com.oryno.piggy_ledger.ui.components.StreakCelebrationFullScreen
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp")
class StreakAndAchievementsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun achievementsTabContent_displaysSummaryFiltersAndHandlesBadgeClick() {
        val badges = AchievementsManager.evaluateSnapshot(
            AchievementSnapshot(
                currentStreak = 10,
                longestStreak = 10,
                paidOffLoansCount = 2,
                userAccountsCount = 2
            )
        )
        var clickedId: String? = null

        composeRule.setContent {
            PiggyLedgerTheme {
                AchievementsTabContent(
                    badges = badges,
                    onBadgeClick = { clickedId = it.definition.id }
                )
            }
        }

        composeRule.onNodeWithTag("achievements_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ach_filter_streaks").assertIsDisplayed()
        composeRule.onNodeWithTag("achievement_card_streak_5").assertIsDisplayed().performClick()
        assertEquals("streak_5", clickedId)
    }

    @Test
    fun achievementUnlockedBottomSheet_displaysBadgeAndDismisses() {
        val badge = AchievementsManager.evaluateSnapshot(
            AchievementSnapshot(currentStreak = 5, longestStreak = 5)
        ).first { it.definition.id == "streak_5" }
        var dismissed = 0

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PiggyLedgerTheme {
                AchievementUnlockedBottomSheet(
                    badge = badge,
                    isFreshUnlock = true,
                    currencyCode = "EGP",
                    onDismiss = { dismissed++ }
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithTag("achievement_bottom_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("achievement_sheet_next_button").performClick()
        assertEquals(1, dismissed)
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun streakCelebrationFullScreen_compactDevice_rendersNextButtonAndReturns() {
        var nextClicks = 0
        val event = StreakManager.StreakCelebrationEvent(
            streakDays = 7,
            previousStreakDays = 6,
            isNewRecord = true,
            isFirstDay = false
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PiggyLedgerTheme {
                StreakCelebrationFullScreen(
                    event = event,
                    onNext = { nextClicks++ }
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(800L)
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithTag("streak_celebration_full_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("streak_celebration_number").assertIsDisplayed()
        composeRule.onNodeWithTag("streak_celebration_next_button").assertIsDisplayed().performClick()
        assertEquals(1, nextClicks)
    }

    @Test
    fun computeAchievementsMetrics_scalesDownOnCompactAndHighFontScale() {
        val compact = computeAchievementsMetrics(availableWidthDp = 320f, fontScale = 1f)
        val regular = computeAchievementsMetrics(availableWidthDp = 412f, fontScale = 1f)
        val tablet = computeAchievementsMetrics(availableWidthDp = 640f, fontScale = 1f)
        val largeFont = computeAchievementsMetrics(availableWidthDp = 320f, fontScale = 1.45f)

        assertEquals(2, compact.columns)
        assertEquals(3, tablet.columns)
        assertEquals(true, compact.medallionSize < regular.medallionSize)
        assertEquals(true, compact.badgeTitleSp < regular.badgeTitleSp)
        assertEquals(true, largeFont.badgeTitleSp < compact.badgeTitleSp)
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun achievementsTabContent_compact320dp_rendersCleanly() {
        val badges = AchievementsManager.evaluateSnapshot(
            AchievementSnapshot(currentStreak = 15, longestStreak = 15, completedGoalsCount = 2)
        )

        composeRule.setContent {
            PiggyLedgerTheme {
                AchievementsTabContent(
                    badges = badges,
                    onBadgeClick = {}
                )
            }
        }

        composeRule.onNodeWithTag("achievements_summary_card").assertIsDisplayed()
        composeRule.onNodeWithTag("achievement_card_streak_5").assertIsDisplayed()
    }

    @Test
    fun achievementsTabContent_displaysInvitesFilterAndMomentumNudge() {
        val badges = AchievementsManager.evaluateSnapshot(
            AchievementSnapshot(
                currentStreak = 3,
                longestStreak = 3,
                giftSharesCount = 1,
                invitedFriendsCount = 2
            )
        )

        composeRule.setContent {
            PiggyLedgerTheme {
                AchievementsTabContent(
                    badges = badges,
                    onBadgeClick = {}
                )
            }
        }

        // Momentum nudge surfaces naturally when 3/5 on 5-Day Spark (60% >= 40%)
        composeRule.onNodeWithTag("achievements_momentum_nudge").assertIsDisplayed()
        // New Invites category chip filters to invite badges cleanly
        composeRule.onNodeWithTag("ach_filter_invites").performClick()
        composeRule.onNodeWithTag("achievement_card_invite_gift_sent").assertIsDisplayed()
        composeRule.onNodeWithTag("achievement_card_invite_friend_1").assertIsDisplayed()
    }
}
