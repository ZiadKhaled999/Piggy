package com.oryno.piggy_ledger.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.ui.analytics.InsightsPeriodMode
import com.oryno.piggy_ledger.ui.analytics.SpendingVelocityMatrixData
import com.oryno.piggy_ledger.ui.analytics.SpendingVelocityShareHelper
import com.oryno.piggy_ledger.ui.analytics.buildSpendingVelocityMatrixData
import com.oryno.piggy_ledger.ui.analytics.VelocityBenchmarkMode
import com.oryno.piggy_ledger.ui.analytics.computeInsightsWindow
import com.oryno.piggy_ledger.ui.analytics.computeLitRows
import com.oryno.piggy_ledger.ui.analytics.dailyVelocityQuoteResId
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class SpendingVelocityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun computeLitRows_clampsAndRoundsAccurately() {
        assertEquals(0, computeLitRows(0.0, 1000.0, 24))
        assertEquals(0, computeLitRows(-50.0, 1000.0, 24))
        assertEquals(0, computeLitRows(100.0, 0.0, 24))
        assertEquals(12, computeLitRows(500.0, 1000.0, 24))
        assertEquals(24, computeLitRows(1000.0, 1000.0, 24))
        assertEquals(24, computeLitRows(2500.0, 1000.0, 24))
    }

    @Test
    fun buildSpendingVelocityMatrixData_handlesWeeklyMonthlyAndYearlyBuckets() {
        val locale = Locale.US
        val now = System.currentTimeMillis()

        // Monthly current period
        val monthlyWindow = computeInsightsWindow(InsightsPeriodMode.MONTHLY, 0, locale)
        val monthlyTx = listOf(
            AccountTransaction(
                id = "m_today",
                account_id = "acc1",
                amount = -123.0,
                merchant = "food|Cafe",
                timestamp = now
            ),
            AccountTransaction(
                id = "m_prev",
                account_id = "acc1",
                amount = -2500.0,
                merchant = "bills|Rent",
                timestamp = monthlyWindow.prevStartMillis + 1000L
            )
        )
        val monthlyData = buildSpendingVelocityMatrixData(
            expenses = monthlyTx,
            mode = InsightsPeriodMode.MONTHLY,
            offset = 0,
            nowMillis = now,
            locale = locale
        )
        assertTrue("Columns count should match calendar days in active month (28..31)", monthlyData.columnsCount in 28..31)
        assertEquals(123.0, monthlyData.headlineAmount, 0.01)
        assertTrue(monthlyData.isCurrentOngoingPeriod)
        assertEquals(123.0, monthlyData.activeTotalSoFar, 0.01)
        assertEquals(2500.0, monthlyData.benchmarkFullTotal, 0.01)
        assertTrue(monthlyData.activeTotalSoFar <= monthlyData.benchmarkTotalAtCutoff)
        for (i in 1..monthlyData.activeCutoffIndex) {
            assertTrue(monthlyData.activeCumulativeSeries[i] >= monthlyData.activeCumulativeSeries[i - 1])
        }

        // Weekly current period -> 21 eight-hour buckets
        val weeklyData = buildSpendingVelocityMatrixData(
            expenses = monthlyTx,
            mode = InsightsPeriodMode.WEEKLY,
            offset = 0,
            nowMillis = now,
            locale = locale
        )
        assertEquals(21, weeklyData.columnsCount)
        assertEquals(weeklyData.activeTotalSoFar, weeklyData.headlineAmount, 0.01)

        // Yearly past period -> 24 half-month buckets, not ongoing
        val yearlyWindowPast = computeInsightsWindow(InsightsPeriodMode.YEARLY, -1, locale)
        val pastTx = listOf(
            AccountTransaction(
                id = "y_past",
                account_id = "acc1",
                amount = -4200.0,
                merchant = "travel|Flight",
                timestamp = (yearlyWindowPast.startMillis + yearlyWindowPast.endMillis) / 2L
            )
        )
        val yearlyData = buildSpendingVelocityMatrixData(
            expenses = pastTx,
            mode = InsightsPeriodMode.YEARLY,
            offset = -1,
            nowMillis = now,
            locale = locale
        )
        assertEquals(24, yearlyData.columnsCount)
        assertEquals(23, yearlyData.activeCutoffIndex)
        assertFalse(yearlyData.isCurrentOngoingPeriod)
        assertEquals(4200.0, yearlyData.headlineAmount, 0.01)
    }

    @Test
    fun velocityShareHelper_rendersBitmapMatchingCardDimensions() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val data = sampleVelocityData(activeTotal = 9256.0, benchAtCutoff = 9567.0, benchTotal = 9567.0)
        val bitmap = SpendingVelocityShareHelper.createVelocityCardBitmap(
            context = context,
            data = data,
            currencySymbol = "$",
            isPrivacyMode = false
        )
        assertEquals(1080, bitmap.width)
        assertEquals(1350, bitmap.height)
    }

    @Test
    fun spendingVelocityScreen_rendersChartAndOpensShareModal() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val data = sampleVelocityData(activeTotal = 9256.0, benchAtCutoff = 9400.0, benchTotal = 9567.0)
        val bitmap = SpendingVelocityShareHelper.createVelocityCardBitmap(
            context = context,
            data = data,
            currencySymbol = "$",
            isPrivacyMode = false
        )

        var showModal by mutableStateOf(false)
        var backCalled = false
        var messagesClicked = false
        var saveClicked = false
        var moreClicked = false

        composeRule.setContent {
            PiggyLedgerTheme {
                SpendingVelocityContent(
                    data = data,
                    currencySymbol = "$",
                    isPrivacyMode = false,
                    onBack = { backCalled = true },
                    onShareClick = { showModal = true }
                )
                if (showModal) {
                    SpendingVelocityShareModal(
                        bitmap = bitmap,
                        onDismiss = { showModal = false },
                        onShareMessages = { messagesClicked = true },
                        onSaveImage = { saveClicked = true },
                        onShareMore = { moreClicked = true }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spending_velocity_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("velocity_headline_amount").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.velocity_spent_this_month)).assertIsDisplayed()
        composeRule.onNodeWithTag("velocity_pixel_matrix_canvas").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.velocity_spending_less)).assertIsDisplayed()

        // Open Share Modal
        composeRule.onNodeWithTag("velocity_share_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("velocity_share_modal").assertIsDisplayed()
        composeRule.onNodeWithTag("velocity_share_preview_image").assertIsDisplayed()

        composeRule.onNodeWithTag("velocity_share_messages_btn").performClick()
        composeRule.onNodeWithTag("velocity_share_save_btn").performClick()
        composeRule.onNodeWithTag("velocity_share_more_btn").performClick()
        assertTrue(messagesClicked)
        assertTrue(saveClicked)
        assertTrue(moreClicked)

        composeRule.onNodeWithTag("velocity_share_close_button").performClick()
        composeRule.waitForIdle()
        assertFalse(showModal)

        composeRule.onNodeWithTag("velocity_back_button").performClick()
        assertTrue(backCalled)
    }

    @Test
    @Config(sdk = [35], qualifiers = "w320dp-h568dp")
    fun spendingVelocityScreen_compactPhoneDisplaysWeeklyAndYearlyLabelsWithoutClipping() {
        val context: Context = ApplicationProvider.getApplicationContext()
        var periodMode by mutableStateOf(InsightsPeriodMode.WEEKLY)

        composeRule.setContent {
            PiggyLedgerTheme {
                SpendingVelocityContent(
                    data = sampleVelocityData(
                        activeTotal = 1450.0,
                        benchAtCutoff = 1900.0,
                        benchTotal = 2200.0,
                        periodMode = periodMode
                    ),
                    currencySymbol = "$",
                    isPrivacyMode = false,
                    onBack = {},
                    onShareClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spending_velocity_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("velocity_headline_amount").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.velocity_spent_this_week)).assertIsDisplayed()
        composeRule.onNodeWithTag("velocity_pixel_matrix_canvas").assertIsDisplayed()

        composeRule.runOnUiThread { periodMode = InsightsPeriodMode.YEARLY }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.velocity_spent_this_year)).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "ar-rEG-w411dp-h915dp")
    fun spendingVelocityScreen_arabicSpendingMoreRendersCleanly() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val data = sampleVelocityData(activeTotal = 10400.0, benchAtCutoff = 9000.0, benchTotal = 9567.0)

        composeRule.setContent {
            PiggyLedgerTheme {
                SpendingVelocityContent(
                    data = data,
                    currencySymbol = "$",
                    isPrivacyMode = false,
                    onBack = {},
                    onShareClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spending_velocity_screen").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.velocity_spending_more)).assertIsDisplayed()
    }

    @Test
    fun velocityBenchmarkCascade_budgetPaceAndNone() {
        val locale = Locale.US
        val now = System.currentTimeMillis()
        val tx = listOf(
            AccountTransaction(id = "tx1", account_id = "acc1", amount = -500.0, merchant = "groceries", timestamp = now)
        )

        val budgetData = buildSpendingVelocityMatrixData(
            expenses = tx,
            mode = InsightsPeriodMode.MONTHLY,
            offset = 0,
            nowMillis = now,
            locale = locale,
            benchmarkMode = VelocityBenchmarkMode.BUDGET_PACE,
            monthlyBudget = 3000.0
        )
        assertEquals(3000.0, budgetData.benchmarkFullTotal, 0.01)
        assertTrue(budgetData.benchmarkCumulativeSeries.last() == 3000.0)

        val noneData = buildSpendingVelocityMatrixData(
            expenses = tx,
            mode = InsightsPeriodMode.MONTHLY,
            offset = 0,
            nowMillis = now,
            locale = locale,
            benchmarkMode = VelocityBenchmarkMode.NONE
        )
        assertEquals(0.0, noneData.benchmarkFullTotal, 0.01)
        assertEquals(VelocityBenchmarkMode.NONE, noneData.benchmarkMode)
    }

    @Test
    fun velocityTransferExclusion_filtersTransfers() {
        val locale = Locale.US
        val now = System.currentTimeMillis()
        val txs = listOf(
            AccountTransaction(id = "exp", account_id = "acc1", amount = -200.0, merchant = "Food", timestamp = now),
            AccountTransaction(id = "tr1", account_id = "acc1", amount = -500.0, merchant = "transfer to savings", timestamp = now),
            AccountTransaction(id = "tr2", account_id = "acc1", amount = -300.0, merchant = "ATM - loan_sync", timestamp = now)
        )

        val excludedData = buildSpendingVelocityMatrixData(
            expenses = txs,
            mode = InsightsPeriodMode.MONTHLY,
            offset = 0,
            nowMillis = now,
            locale = locale,
            excludeTransfers = true
        )
        assertEquals(200.0, excludedData.activeTotalSoFar, 0.01)

        val includedData = buildSpendingVelocityMatrixData(
            expenses = txs,
            mode = InsightsPeriodMode.MONTHLY,
            offset = 0,
            nowMillis = now,
            locale = locale,
            excludeTransfers = false
        )
        assertEquals(1000.0, includedData.activeTotalSoFar, 0.01)
    }

    @Test
    fun dailyVelocityQuote_cyclesAcrossConsecutiveDaysAndRepeats() {
        val utc = TimeZone.getTimeZone("UTC")
        val dayMs = 86_400_000L
        val q0 = dailyVelocityQuoteResId(0L, utc)
        val q1 = dailyVelocityQuoteResId(dayMs, utc)
        val q2 = dailyVelocityQuoteResId(2 * dayMs, utc)
        val q3 = dailyVelocityQuoteResId(3 * dayMs, utc)

        assertEquals(R.string.ai_quote_1, q0)
        assertEquals(R.string.ai_quote_2, q1)
        assertEquals(R.string.ai_quote_3, q2)
        assertEquals(q0, q3)
    }

    @Test
    fun spendingVelocityScreen_showsDailyQuoteInsteadOfTrackingYourPace() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val data = sampleVelocityData(activeTotal = 450.0, benchAtCutoff = 0.0, benchTotal = 0.0)
        val expectedQuote = context.getString(dailyVelocityQuoteResId())

        composeRule.setContent {
            PiggyLedgerTheme {
                SpendingVelocityContent(
                    data = data,
                    currencySymbol = "$",
                    isPrivacyMode = false,
                    onBack = {},
                    onShareClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText(expectedQuote).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.velocity_spending_neutral)).assertDoesNotExist()
    }

    private fun sampleVelocityData(
        activeTotal: Double,
        benchAtCutoff: Double,
        benchTotal: Double,
        periodMode: InsightsPeriodMode = InsightsPeriodMode.MONTHLY
    ): SpendingVelocityMatrixData {
        val cols = 21
        val cutoff = 16
        val activeSeries = List(cols) { idx ->
            if (idx <= cutoff) activeTotal * ((idx + 1).toDouble() / (cutoff + 1).toDouble()) else activeTotal
        }
        val benchSeries = List(cols) { idx ->
            if (idx <= cutoff) benchAtCutoff * ((idx + 1).toDouble() / (cutoff + 1).toDouble())
            else benchAtCutoff + (benchTotal - benchAtCutoff) * ((idx - cutoff).toDouble() / (cols - 1 - cutoff).toDouble())
        }
        return SpendingVelocityMatrixData(
            periodMode = periodMode,
            columnsCount = cols,
            rowsCount = 30,
            activeCumulativeSeries = activeSeries,
            benchmarkCumulativeSeries = benchSeries,
            activeCutoffIndex = cutoff,
            maxScaleValue = maxOf(activeTotal, benchTotal) * 1.04,
            activeLabelPrefix = "May",
            benchmarkLabelPrefix = "Apr",
            activeTotalSoFar = activeTotal,
            benchmarkTotalAtCutoff = benchAtCutoff,
            benchmarkFullTotal = benchTotal,
            headlineAmount = activeTotal,
            isCurrentOngoingPeriod = true,
            periodRangeLabel = "May 2026"
        )
    }
}
