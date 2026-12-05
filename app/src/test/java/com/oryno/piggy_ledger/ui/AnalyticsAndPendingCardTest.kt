package com.oryno.piggy_ledger.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.PendingTransaction
import com.oryno.piggy_ledger.ui.analytics.CategoriesBreakdownSheet
import com.oryno.piggy_ledger.ui.analytics.IncomeNetDualBarChart
import com.oryno.piggy_ledger.ui.analytics.InsightsPeriodMode
import com.oryno.piggy_ledger.ui.analytics.SegmentedCategoryBar
import com.oryno.piggy_ledger.ui.analytics.SpentCapsuleBarChart
import com.oryno.piggy_ledger.ui.analytics.buildCategoryBreakdown
import com.oryno.piggy_ledger.ui.analytics.buildIncomeNetSeries
import com.oryno.piggy_ledger.ui.analytics.buildSpentBarPoints
import com.oryno.piggy_ledger.ui.analytics.computeInsightsWindow
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class AnalyticsAndPendingCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun insightsModels_aggregatesWeeklyAndCategoriesAccurately() {
        val locale = Locale.US
        val window = computeInsightsWindow(InsightsPeriodMode.WEEKLY, 0, locale)
        val midTime = (window.startMillis + window.endMillis) / 2L

        val txs = listOf(
            AccountTransaction(
                id = "t1",
                account_id = "acc1",
                amount = -250.0,
                merchant = "food|Whole Foods",
                timestamp = midTime
            ),
            AccountTransaction(
                id = "t2",
                account_id = "acc1",
                amount = -150.0,
                merchant = "transport|Uber",
                timestamp = midTime
            ),
            AccountTransaction(
                id = "t3",
                account_id = "acc1",
                amount = 1000.0,
                merchant = "Salary",
                timestamp = midTime
            )
        )

        val expenses = txs.filter { it.amount < 0 }
        val bars = buildSpentBarPoints(expenses, InsightsPeriodMode.WEEKLY, window, locale)
        assertEquals(7, bars.size)
        assertEquals(400.0, bars.sumOf { it.value }, 0.01)

        val incomeNet = buildIncomeNetSeries(txs, InsightsPeriodMode.WEEKLY, 0, locale)
        assertEquals(6, incomeNet.size)
        assertEquals(1000.0, incomeNet.last().income, 0.01)
        assertEquals(400.0, incomeNet.last().spent, 0.01)

        val categories = buildCategoryBreakdown(expenses)
        assertEquals(2, categories.size)
        assertEquals("food", categories[0].key)
        assertEquals(250.0, categories[0].amount, 0.01)
        assertTrue(categories[0].percentage > 60f)
    }

    @Test
    fun analyticsCharts_renderAllComponentsCleanly() {
        val locale = Locale.US
        val window = computeInsightsWindow(InsightsPeriodMode.MONTHLY, 0, locale)
        val midTime = (window.startMillis + window.endMillis) / 2L
        val expenses = listOf(
            AccountTransaction(
                id = "e1",
                account_id = "acc1",
                amount = -120.0,
                merchant = "food|Cafe",
                timestamp = midTime
            )
        )
        val points = buildSpentBarPoints(expenses, InsightsPeriodMode.MONTHLY, window, locale)
        val categories = buildCategoryBreakdown(expenses)
        val series = buildIncomeNetSeries(expenses, InsightsPeriodMode.MONTHLY, 0, locale)

        composeRule.setContent {
            PiggyLedgerTheme {
                androidx.compose.foundation.layout.Column {
                    SpentCapsuleBarChart(
                        points = points,
                        avgValue = 10.0,
                        currencySymbol = "$",
                        isPrivacyMode = false,
                        selectedIndex = null,
                        onSelectIndex = {},
                        modifier = androidx.compose.ui.Modifier.testTag("insights_spent_chart")
                    )
                    IncomeNetDualBarChart(
                        points = series,
                        modifier = androidx.compose.ui.Modifier.testTag("insights_income_net_chart")
                    )
                    SegmentedCategoryBar(
                        categories = categories,
                        modifier = androidx.compose.ui.Modifier.testTag("insights_segmented_category_bar")
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("insights_spent_chart").assertIsDisplayed()
        composeRule.onNodeWithTag("insights_income_net_chart").assertIsDisplayed()
        composeRule.onNodeWithTag("insights_segmented_category_bar").assertIsDisplayed()
    }

    @Test
    fun pendingTransactionDashboardCard_rendersLightCardAndQuickAssigns() {
        var assignedAccountId: String? = null
        var openedSheet = false

        val pending = PendingTransaction(
            id = "p1",
            amount = -320.50,
            merchant = "Talabat",
            sender = "CIB",
            raw_sms_body = "Purchase of EGP 320.50 at Talabat using card ending 1234",
            timestamp = System.currentTimeMillis()
        )
        val accounts = listOf(
            Account(
                id = "a1",
                name = "CIB Smart",
                type = AccountType.BANK,
                icon_color = "#F43F5E",
                currency = "EGP",
                starting_balance = 5000.0,
                provider = "CIB"
            ),
            Account(
                id = "a2",
                name = "Cash Wallet",
                type = AccountType.CASH,
                icon_color = "#10B981",
                currency = "EGP",
                starting_balance = 1200.0,
                provider = "Cash"
            )
        )

        composeRule.setContent {
            PiggyLedgerTheme {
                PendingTransactionDashboardCard(
                    tx = pending,
                    totalPendingCount = 3,
                    accounts = accounts,
                    fallbackCurrency = "EGP",
                    onResolve = { assignedAccountId = it },
                    onOpenSheet = { openedSheet = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_pending_tx_card").assertIsDisplayed()
        composeRule.onNodeWithText("+2").assertIsDisplayed()
        composeRule.onNodeWithText("CIB").assertIsDisplayed()
        composeRule.onNodeWithTag("pending_quick_assign_a1").performClick()
        assertEquals("a1", assignedAccountId)

        composeRule.onNodeWithTag("dashboard_pending_tx_card").performClick()
        assertTrue(openedSheet)
    }

    @Test
    fun analyticsScreen_freeUserShowsBasicCardsAndUpgradeBanner_hidesProCards() {
        var upgradeClicked = 0
        var gatedVelocityClicked = 0
        var velocityOpened = 0
        val account = Account(
            id = "a1",
            name = "Main Bank",
            type = AccountType.BANK,
            icon_color = "#F43F5E",
            currency = "USD",
            starting_balance = 2000.0
        )

        composeRule.setContent {
            PiggyLedgerTheme {
                AnalyticsScreenContent(
                    isPremium = false,
                    userAccounts = listOf(account),
                    allTransactionsRaw = emptyList(),
                    isPrivacyMode = false,
                    appCurrency = "USD",
                    monthlyBudget = 1000.0,
                    categoryLimits = emptyMap(),
                    subscriptions = emptyList(),
                    goals = emptyList(),
                    goalTransactions = emptyList(),
                    loans = emptyList(),
                    loanPayments = emptyList(),
                    onBack = {},
                    onOpenShareVelocityChart = { _, _, _ -> velocityOpened++ },
                    onGateVelocityChart = { gatedVelocityClicked++ },
                    onOpenMainPaywall = { upgradeClicked++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("insights_account_filter").assertIsDisplayed()
        composeRule.onNodeWithTag("insights_spent_card").assertIsDisplayed()
        composeRule.onNodeWithTag("insights_income_net_card").assertIsDisplayed()
        composeRule.onNodeWithTag("insights_top_categories_card").assertDoesNotExist()
        composeRule.onNodeWithTag("insights_monthly_budget_card").assertDoesNotExist()
        composeRule.onNodeWithTag("insights_category_budgets_card").assertDoesNotExist()

        // Dock chart button must gate free users to paywall rather than opening velocity chart
        composeRule.onNodeWithTag("insights_share_velocity_button").performClick()
        assertEquals(0, velocityOpened)
        assertEquals(1, gatedVelocityClicked)

        // Scroll to commitments & pink upgrade banner
        composeRule.onNodeWithTag("insights_lazy_column")
            .performScrollToNode(hasTestTag("insights_commitments_card"))
        composeRule.onNodeWithTag("insights_commitments_card").assertIsDisplayed()

        composeRule.onNodeWithTag("insights_lazy_column")
            .performScrollToNode(hasTestTag("insights_upgrade_banner_card"))
        composeRule.onNodeWithTag("insights_upgrade_banner_card").assertIsDisplayed().performClick()
        assertEquals(1, upgradeClicked)
    }

    @Test
    fun analyticsScreen_proUserShowsAllCardsAndHidesUpgradeBanner() {
        val account = Account(
            id = "a1",
            name = "Main Bank",
            type = AccountType.BANK,
            icon_color = "#F43F5E",
            currency = "USD",
            starting_balance = 2000.0
        )

        composeRule.setContent {
            PiggyLedgerTheme {
                AnalyticsScreenContent(
                    isPremium = true,
                    userAccounts = listOf(account),
                    allTransactionsRaw = emptyList(),
                    isPrivacyMode = false,
                    appCurrency = "USD",
                    monthlyBudget = 1000.0,
                    categoryLimits = emptyMap(),
                    subscriptions = emptyList(),
                    goals = emptyList(),
                    goalTransactions = emptyList(),
                    loans = emptyList(),
                    loanPayments = emptyList(),
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("insights_spent_card").assertIsDisplayed()
        composeRule.onNodeWithTag("insights_income_net_card").assertIsDisplayed()
        composeRule.onNodeWithTag("insights_top_categories_card").assertIsDisplayed()
        composeRule.onNodeWithTag("insights_upgrade_banner_card").assertDoesNotExist()
    }
}
