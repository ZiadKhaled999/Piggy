package com.oryno.piggy_ledger.ui.paywall

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class PaywallSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testPlans = listOf(
        PaywallPlanOption(
            id = "yearly",
            label = "Yearly",
            priceFormatted = "$49.99 / yr",
            badgeText = "SAVE 17%",
            legalText = "Renews for $49.99/year. Cancel anytime.",
            isRecommended = true
        ),
        PaywallPlanOption(
            id = "monthly",
            label = "Monthly",
            priceFormatted = "$4.99 / mo",
            badgeText = null,
            legalText = "Renews for $4.99/month. Cancel anytime.",
            isRecommended = false
        )
    )

    @Test
    fun resolveStartSlideIndex_targetsExactFeatureAndAliases() {
        val slides = PaywallCatalog.slides
        assertEquals(0, PaywallCatalog.resolveStartSlideIndex(slides, PaywallFeatureIds.PIGGY_AI))
        assertEquals(1, PaywallCatalog.resolveStartSlideIndex(slides, PaywallFeatureIds.UNLIMITED_ACCOUNTS))
        assertEquals(2, PaywallCatalog.resolveStartSlideIndex(slides, PaywallFeatureIds.UNLIMITED_GOALS))
        assertEquals(3, PaywallCatalog.resolveStartSlideIndex(slides, PaywallFeatureIds.CUSTOM_CATEGORIES))
        assertEquals(4, PaywallCatalog.resolveStartSlideIndex(slides, PaywallFeatureIds.UNLIMITED_LOANS))
        assertEquals(5, PaywallCatalog.resolveStartSlideIndex(slides, PaywallFeatureIds.DATA_EXPORT))
        assertEquals(6, PaywallCatalog.resolveStartSlideIndex(slides, PaywallFeatureIds.ADVANCED_ANALYTICS))
        assertEquals(7, PaywallCatalog.resolveStartSlideIndex(slides, PaywallFeatureIds.PRO_THEMES))
        assertEquals(5, PaywallCatalog.resolveStartSlideIndex(slides, "export_csv"))
    }

    @Test
    fun limitReachedTrigger_startsOnTargetSlide_showsContextPill_andEmitsAnalytics() {
        var shownFeature: String? = null
        var shownReason: PaywallReason? = null
        val viewedSlides = mutableListOf<String>()

        composeRule.setContent {
            PiggyLedgerTheme {
                TelegramPaywallSheetContent(
                    trigger = PaywallTrigger(
                        startFeatureId = PaywallFeatureIds.UNLIMITED_GOALS,
                        reason = PaywallReason.LIMIT_REACHED,
                        limitContext = "You have used 2 of 2 free goals"
                    ),
                    slides = PaywallCatalog.slides,
                    plans = testPlans,
                    selectedPlanId = "yearly",
                    onSelectPlan = {},
                    onPurchaseClick = {},
                    onRestoreClick = {},
                    onShown = { f, r ->
                        shownFeature = f
                        shownReason = r
                    },
                    onSlideViewed = { viewedSlides.add(it) },
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("paywall_limit_pill").assertIsDisplayed()
        composeRule.onNodeWithText("You have used 2 of 2 free goals").assertIsDisplayed()
        composeRule.onNodeWithText("Unlimited Goals").assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_phone_${PaywallFeatureIds.UNLIMITED_GOALS}").assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_close_button").assertIsDisplayed()

        assertEquals(PaywallFeatureIds.UNLIMITED_GOALS, shownFeature)
        assertEquals(PaywallReason.LIMIT_REACHED, shownReason)
        assertTrue(viewedSlides.contains(PaywallFeatureIds.UNLIMITED_GOALS))
    }

    @Test
    fun customCategoriesTrigger_rendersFloatingDemoWithoutPhoneFrame() {
        composeRule.setContent {
            PiggyLedgerTheme {
                TelegramPaywallSheetContent(
                    trigger = PaywallTrigger(
                        startFeatureId = PaywallFeatureIds.CUSTOM_CATEGORIES,
                        reason = PaywallReason.GATED_TAP
                    ),
                    slides = PaywallCatalog.slides,
                    plans = testPlans,
                    selectedPlanId = "yearly",
                    onSelectPlan = {},
                    onPurchaseClick = {},
                    onRestoreClick = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithText("Custom Categories").assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_floating_${PaywallFeatureIds.CUSTOM_CATEGORIES}").assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_phone_${PaywallFeatureIds.CUSTOM_CATEGORIES}").assertDoesNotExist()
        composeRule.onNodeWithTag("paywall_limit_pill").assertDoesNotExist()
    }

    @Test
    fun selectingPlanUpdatesPriceInFixedCtaAndCloseDismisses() {
        var selectedPlan by mutableStateOf("yearly")
        var dismissed = false
        var purchased = false

        composeRule.setContent {
            PiggyLedgerTheme {
                TelegramPaywallSheetContent(
                    trigger = PaywallTrigger(
                        startFeatureId = PaywallFeatureIds.DATA_EXPORT,
                        reason = PaywallReason.EXPLORE
                    ),
                    slides = PaywallCatalog.slides,
                    plans = testPlans,
                    selectedPlanId = selectedPlan,
                    onSelectPlan = { selectedPlan = it },
                    onPurchaseClick = { purchased = true },
                    onRestoreClick = {},
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("paywall_cta_button")
            .assertIsDisplayed()
            .assertTextContains("Upgrade to Pro", substring = true)
            .assertTextContains("$49.99 / yr", substring = true)

        composeRule.onNodeWithTag("paywall_plan_monthly").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("paywall_cta_button")
            .assertTextContains("Upgrade to Pro", substring = true)
            .assertTextContains("$4.99 / mo", substring = true)

        composeRule.onNodeWithTag("paywall_cta_button").performClick()
        assertTrue(purchased)

        composeRule.onNodeWithTag("paywall_close_button").performClick()
        assertTrue(dismissed)
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun compactScreenAndLargeFont_keepsFixedCtaAndCloseVisible() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current.density
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity, fontScale = 1.4f)
            ) {
                PiggyLedgerTheme {
                    TelegramPaywallSheetContent(
                        trigger = PaywallTrigger(
                            startFeatureId = PaywallFeatureIds.PIGGY_AI,
                            reason = PaywallReason.LIMIT_REACHED,
                            limitContext = "You have used 3 of 3 free AI messages"
                        ),
                        slides = PaywallCatalog.slides,
                        plans = testPlans,
                        selectedPlanId = "yearly",
                        onSelectPlan = {},
                        onPurchaseClick = {},
                        onRestoreClick = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("paywall_close_button").assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_cta_button").assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_restore_button").assertIsDisplayed()
    }
}
