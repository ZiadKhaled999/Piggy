package com.oryno.piggy_ledger.ui

import com.oryno.piggy_ledger.ai.AiVisualBlockBuilder
import com.oryno.piggy_ledger.ai.SovereignAiResponse
import com.oryno.piggy_ledger.ai.UiBlock
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanPayment
import com.oryno.piggy_ledger.data.LoanType
import com.oryno.piggy_ledger.data.SubscriptionEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AiVisualBlocksAndScenariosTest {

    private val aiJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        classDiscriminator = "type"
        encodeDefaults = true
        @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
        explicitNulls = false
    }

    private fun calAt(year: Int, monthZeroBased: Int, day: Int = 15): Calendar {
        return Calendar.getInstance().apply {
            set(year, monthZeroBased, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    @Test
    fun sovereignAiResponse_roundTripsAllSixExtendedVisualBlocks() {
        val original = SovereignAiResponse(
            archetypeRationale = "# 14 days\n\nYour streak is going strong.",
            currentArchetype = "COACH",
            uiBlocks = listOf(
                UiBlock.GoalHivesBlock(
                    title = "Savings Hives",
                    goals = listOf(
                        UiBlock.GoalHivesBlock.GoalHiveItem(
                            goalId = "g1",
                            title = "Emergency Reserve",
                            savedAmount = 15000.0,
                            targetAmount = 20000.0,
                            currencyCode = "EGP",
                            progressRatio = 0.75f,
                            isOpenSavings = false,
                            isCompleted = false,
                            paletteIndex = 0,
                            brief = "75% funded · 5,000 EGP left",
                            remainingText = "5,000 EGP",
                            depositsCount = 3
                        )
                    )
                ),
                UiBlock.InsightsChartBlock(
                    chartKind = "BUNDLE",
                    periodLabel = "December 2026",
                    currencySymbol = "EGP ",
                    totalSpent = 4200.0,
                    avgPerSlot = 600.0,
                    trendPct = -12,
                    totalIncome = 12000.0,
                    netAmount = 7800.0,
                    barPoints = listOf(
                        UiBlock.InsightsChartBlock.BarPointData("1", true, "Dec 1", 600.0)
                    ),
                    incomeNetPoints = listOf(
                        UiBlock.InsightsChartBlock.IncomeNetData("Dec", 12000.0, 4200.0, true)
                    ),
                    categories = listOf(
                        UiBlock.InsightsChartBlock.CategorySliceData("Groceries", 2100.0, 50f, 0xFF60B59D, 4)
                    )
                ),
                UiBlock.AccountLeaderboardBlock(
                    title = "Most Used Accounts",
                    subtitle = "Tap any account for full breakdown",
                    accounts = listOf(
                        UiBlock.AccountLeaderboardBlock.AccountRankItem(
                            rank = 1,
                            accountId = "a1",
                            name = "CIB Visa",
                            provider = "CIB",
                            accountType = "CARD",
                            iconColorHex = "#0F172A",
                            currency = "EGP",
                            txCount = 12,
                            expenseCount = 11,
                            incomeCount = 1,
                            usageSharePct = 60f,
                            totalSpentFormatted = "3,000 EGP",
                            totalIncomeFormatted = "1,000 EGP",
                            currentBalanceFormatted = "8,500 EGP",
                            avgTxFormatted = "333 EGP",
                            topCategory = "Groceries",
                            lastActivityDate = "Dec 05, 2026"
                        )
                    )
                ),
                UiBlock.ScenarioForecastBlock(
                    scenarioTitle = "Scenario Stress-Test",
                    statusLevel = "COMFORTABLE",
                    headlineRunway = "6.5 mo",
                    leanRunway = "8.7 mo",
                    loanStressRunway = "6.0 mo",
                    liquidCashFormatted = "65,000 EGP",
                    monthlyBurnFormatted = "10,000 EGP",
                    monthlySubsFormatted = "500 EGP",
                    loansExposureFormatted = "+2,000 EGP / -5,000 EGP",
                    narrativeSummary = "Your runway covers ~6.5 months.",
                    actionItems = listOf("Audit subscriptions")
                ),
                UiBlock.StreakHeroBlock(
                    currentStreak = 5,
                    longestStreak = 14,
                    hasActionToday = true,
                    focusMode = "LONGEST",
                    clarificationNote = "Personal best record — not your current live streak."
                ),
                UiBlock.StreakCalendarBlock(
                    title = "Streak Activity",
                    allowNavigation = false,
                    months = listOf(
                        UiBlock.StreakCalendarBlock.StreakMonthData(
                            year = 2026,
                            monthZeroBased = Calendar.DECEMBER,
                            monthTitle = "December 2026",
                            actionDates = listOf("2026-12-01", "2026-12-02"),
                            frozenDates = listOf("2026-12-03")
                        )
                    )
                )
            )
        )

        val encoded = aiJson.encodeToString(original)
        val decoded = aiJson.decodeFromString<SovereignAiResponse>(encoded)

        assertEquals(6, decoded.uiBlocks.size)
        val goal = decoded.uiBlocks[0] as UiBlock.GoalHivesBlock
        assertEquals("Emergency Reserve", goal.goals[0].title)
        assertEquals(0.75f, goal.goals[0].progressRatio, 0.001f)

        val chart = decoded.uiBlocks[1] as UiBlock.InsightsChartBlock
        assertEquals("BUNDLE", chart.chartKind)
        assertEquals(4200.0, chart.totalSpent, 0.01)

        val accs = decoded.uiBlocks[2] as UiBlock.AccountLeaderboardBlock
        assertEquals(1, accs.accounts[0].rank)
        assertEquals("CIB Visa", accs.accounts[0].name)

        val scenario = decoded.uiBlocks[3] as UiBlock.ScenarioForecastBlock
        assertEquals("COMFORTABLE", scenario.statusLevel)
        assertEquals("6.5 mo", scenario.headlineRunway)

        val streakHero = decoded.uiBlocks[4] as UiBlock.StreakHeroBlock
        assertEquals("LONGEST", streakHero.focusMode)
        assertEquals(14, streakHero.longestStreak)

        val streakCal = decoded.uiBlocks[5] as UiBlock.StreakCalendarBlock
        assertFalse(streakCal.allowNavigation)
        assertEquals(Calendar.DECEMBER, streakCal.months[0].monthZeroBased)
    }

    @Test
    fun extractRequestedStreakMonths_locksSingleMonthAndUnlocksMultiMonth() {
        val now = calAt(2026, Calendar.DECEMBER, 6)

        // Single current month
        val (curMonths, curNav) = AiVisualBlockBuilder.extractRequestedStreakMonths(
            "What is my streak forecast for this month?",
            now
        )
        assertFalse(curNav)
        assertEquals(listOf(2026 to Calendar.DECEMBER), curMonths)

        // Single previous month
        val (prevMonths, prevNav) = AiVisualBlockBuilder.extractRequestedStreakMonths(
            "How was my streak last month?",
            now
        )
        assertFalse(prevNav)
        assertEquals(listOf(2026 to Calendar.NOVEMBER), prevMonths)

        // Single explicit month name
        val (octMonths, octNav) = AiVisualBlockBuilder.extractRequestedStreakMonths(
            "Show my streak activity in October",
            now
        )
        assertFalse(octNav)
        assertEquals(listOf(2026 to Calendar.OCTOBER), octMonths)

        // Two months numeric
        val (twoMonths, twoNav) = AiVisualBlockBuilder.extractRequestedStreakMonths(
            "Show my streak for the last two months",
            now
        )
        assertTrue(twoNav)
        assertEquals(listOf(2026 to Calendar.NOVEMBER, 2026 to Calendar.DECEMBER), twoMonths)

        // Multiple explicit named months
        val (multiNamed, multiNav) = AiVisualBlockBuilder.extractRequestedStreakMonths(
            "Compare my October and November streaks",
            now
        )
        assertTrue(multiNav)
        assertEquals(listOf(2026 to Calendar.OCTOBER, 2026 to Calendar.NOVEMBER), multiNamed)
    }

    @Test
    fun computeScenarioMetrics_calculatesRunwayLeanAndLoanStressAccurately() {
        val accounts = listOf(
            Account(
                id = "bank1",
                name = "NBE",
                type = AccountType.BANK,
                icon_color = "#111827",
                currency = "EGP",
                starting_balance = 50000.0,
                current_balance = 50000.0
            ),
            Account(
                id = "cash1",
                name = "Cash",
                type = AccountType.CASH,
                icon_color = "#10B981",
                currency = "EGP",
                starting_balance = 10000.0,
                current_balance = 10000.0
            ),
            // Excluded account must NOT inflate emergency runway
            Account(
                id = "hidden1",
                name = "Locked Vault",
                type = AccountType.BANK,
                icon_color = "#000000",
                currency = "EGP",
                starting_balance = 200000.0,
                current_balance = 200000.0,
                exclude_from_all = true
            )
        )

        val nowMs = System.currentTimeMillis()
        val dayMs = 86_400_000L
        // Two expenses in the current month totaling 10,000 EGP burn
        val txs = listOf(
            AccountTransaction(id = "t1", account_id = "bank1", amount = -6000.0, merchant = "cat_rent|Rent", timestamp = nowMs - 2 * dayMs),
            AccountTransaction(id = "t2", account_id = "cash1", amount = -4000.0, merchant = "cat_groceries|Market", timestamp = nowMs - 1 * dayMs),
            AccountTransaction(id = "t_ex", account_id = "hidden1", amount = -50000.0, merchant = "Excluded", timestamp = nowMs - 1 * dayMs)
        )

        val subs = listOf(
            SubscriptionEntity(id = "s1", name = "Internet", amount = 500.0, billingCycle = "MONTHLY", isActive = true, status = "ACTIVE")
        )

        val loans = listOf(
            Loan(id = "l1", type = LoanType.LENT, amount = 5000.0, contactName = "Ali", note = "Help"),
            Loan(id = "l2", type = LoanType.BORROWED, amount = 10000.0, contactName = "Omar", note = "Rent split")
        )
        val payments = listOf(
            LoanPayment(id = "p1", loanId = "l2", amount = 2000.0) // 8,000 owed left
        )

        val res = AiVisualBlockBuilder.computeScenarioMetrics(accounts, txs, subs, loans, payments)
        // Liquid cash = 50,000 + 10,000 = 60,000
        assertEquals(60000.0, res.liquidCash, 0.01)
        // Burn = 10,000 (1 month active)
        assertEquals(10000.0, res.monthlyBurn, 0.01)
        // Baseline runway = 60,000 / 10,000 = 6.0 -> COMFORTABLE
        assertEquals(6.0, res.headlineRunwayMonths, 0.01)
        assertEquals("COMFORTABLE", res.statusLevel)
        // Lean runway (-25% burn = 7,500) = 60,000 / 7,500 = 8.0 mo
        assertEquals(8.0, res.leanRunwayMonths, 0.01)
        // Loan stress cash = 60,000 - 8,000 owed = 52,000 -> 5.2 mo
        assertEquals(5.2, res.loanStressRunwayMonths, 0.01)
        assertEquals(5000.0, res.owedToMe, 0.01)
        assertEquals(8000.0, res.iOwe, 0.01)
    }

    @Test
    fun rankAccountsByUsage_sortsDescendingAndComputesShares() {
        val acc1 = Account(id = "a1", name = "CIB", type = AccountType.BANK, icon_color = "#111111", currency = "EGP", starting_balance = 5000.0, current_balance = 4500.0)
        val acc2 = Account(id = "a2", name = "Cash", type = AccountType.CASH, icon_color = "#222222", currency = "EGP", starting_balance = 1000.0, current_balance = 700.0)
        val txs = listOf(
            AccountTransaction(id = "1", account_id = "a2", amount = -100.0, merchant = "cat_food|Coffee"),
            AccountTransaction(id = "2", account_id = "a2", amount = -100.0, merchant = "cat_food|Snack"),
            AccountTransaction(id = "3", account_id = "a2", amount = -100.0, merchant = "cat_transport|Uber"),
            AccountTransaction(id = "4", account_id = "a1", amount = -500.0, merchant = "cat_bills|Electric")
        )

        val ranked = AiVisualBlockBuilder.rankAccountsByUsage(listOf(acc1, acc2), txs, isArabic = false)
        assertEquals(2, ranked.size)
        assertEquals("Cash", ranked[0].account.name)
        assertEquals(3, ranked[0].txCount)
        assertEquals(75f, ranked[0].usageSharePct, 0.1f)
        assertEquals("Food", ranked[0].topCategory)

        assertEquals("CIB", ranked[1].account.name)
        assertEquals(1, ranked[1].txCount)
        assertEquals(25f, ranked[1].usageSharePct, 0.1f)
    }

    @Test
    fun queryRouting_distinguishesStreakForecastFromSpendingAnalytics() {
        val streakForecast = "What is my forecast about the streaks and what happens this month?"
        assertTrue(AiVisualBlockBuilder.isStreakQuery(streakForecast))
        assertFalse(AiVisualBlockBuilder.isAnalyticsOrChartQuery(streakForecast))

        val layoffPrompt = "What is going to happen to me if I was laid off from my company?"
        assertTrue(AiVisualBlockBuilder.isWhatIfScenarioQuery(layoffPrompt))

        val goalsPrompt = "Show my savings goals and hives"
        assertTrue(AiVisualBlockBuilder.isGoalsQuery(goalsPrompt))

        val accPrompt = "Which account do I use the most?"
        assertTrue(AiVisualBlockBuilder.isMostUsedAccountQuery(accPrompt))

        val chartPrompt = "Show my monthly spending insights chart"
        assertTrue(AiVisualBlockBuilder.isAnalyticsOrChartQuery(chartPrompt))
    }

    @Test
    fun commodityAndInvestmentsRouting_detectsExactPurityAndAvoidsSpendingChartConflict() {
        val gold24Chart = "Show me the live chart for 24k gold price"
        assertTrue(AiVisualBlockBuilder.isCommodityChartQuery(gold24Chart))
        assertTrue(AiVisualBlockBuilder.isMarketCommodityOnlyQuery(gold24Chart))
        assertFalse(AiVisualBlockBuilder.isAnalyticsOrChartQuery(gold24Chart))
        assertEquals(listOf("GOLD" to "24k"), AiVisualBlockBuilder.detectRequestedCommodities(gold24Chart))

        val silver925Chart = "What is the live price chart of silver 925 today?"
        assertTrue(AiVisualBlockBuilder.isCommodityChartQuery(silver925Chart))
        assertFalse(AiVisualBlockBuilder.isAnalyticsOrChartQuery(silver925Chart))
        assertEquals(listOf("SILVER" to "925"), AiVisualBlockBuilder.detectRequestedCommodities(silver925Chart))

        val overallGoldChart = "Live overall gold market chart"
        assertTrue(AiVisualBlockBuilder.isCommodityChartQuery(overallGoldChart))
        assertEquals(listOf("GOLD" to "Overall"), AiVisualBlockBuilder.detectRequestedCommodities(overallGoldChart))

        val myPortfolio = "Show a table of my investments and gold portfolio"
        assertTrue(AiVisualBlockBuilder.isInvestmentsQuery(myPortfolio))
        assertFalse(AiVisualBlockBuilder.isMarketCommodityOnlyQuery(myPortfolio))

        val subsQuery = "Show my paused subscriptions"
        assertTrue(AiVisualBlockBuilder.isSubscriptionsQuery(subsQuery))
        assertEquals("PAUSED", AiVisualBlockBuilder.detectRequestedSubscriptionFilter(subsQuery))
    }

    @Test
    fun sovereignAiResponse_roundTripsInvestmentsChartAndSubscriptionsBlocks() {
        val original = SovereignAiResponse(
            archetypeRationale = "# 85,400 EGP\n\nYour portfolio is up overall.",
            uiBlocks = listOf(
                UiBlock.InvestmentsTableBlock(
                    title = "Investments Portfolio",
                    currencyCode = "EGP",
                    totalValueFormatted = "85,400 EGP",
                    totalCostFormatted = "72,000 EGP",
                    netGainLossFormatted = "+13,400 EGP",
                    netGainLossPct = "+18.6%",
                    isProfit = true,
                    rows = listOf(
                        UiBlock.InvestmentsTableBlock.InvestmentRowItem(
                            assetId = "asset_1",
                            assetName = "BTC Gold Bar",
                            assetType = "GOLD",
                            purityOrRate = "24K",
                            qtyOrPrincipal = "10.0g",
                            costFormatted = "38,000 EGP",
                            liveValueFormatted = "45,000 EGP",
                            gainLossFormatted = "+7,000 EGP",
                            gainLossPct = "+18.4%",
                            isProfit = true,
                            startDateLabel = "Jan 10, 2026"
                        )
                    )
                ),
                UiBlock.CommodityLiveChartBlock(
                    metalType = "SILVER",
                    selectedPurity = "925",
                    currencyCode = "EGP",
                    silver999 = 55.0,
                    silver925 = 50.8,
                    silver900 = 49.5,
                    lastUpdatedMillis = 1765000000000L
                ),
                UiBlock.SubscriptionCardsBlock(
                    title = "Subscriptions",
                    monthlyTotalFormatted = "450 EGP",
                    activeCount = 1,
                    pausedCount = 0,
                    archivedCount = 0,
                    currencyCode = "EGP",
                    initialStatusFilter = "ACTIVE",
                    items = listOf(
                        UiBlock.SubscriptionCardsBlock.SubscriptionCardData(
                            id = "sub_1",
                            name = "Netflix",
                            amountFormatted = "250.00 EGP",
                            monthlyEquivFormatted = "250 EGP",
                            billingCycle = "MONTHLY",
                            category = "cat_entertainment",
                            status = "ACTIVE",
                            diffDays = 3,
                            renewalDateLabel = "Dec 10, 2026",
                            linkedAccountName = "CIB Visa",
                            autoDebit = true
                        )
                    )
                )
            )
        )

        val encoded = aiJson.encodeToString(original)
        val decoded = aiJson.decodeFromString<SovereignAiResponse>(encoded)

        assertEquals(3, decoded.uiBlocks.size)
        val invest = decoded.uiBlocks[0] as UiBlock.InvestmentsTableBlock
        assertEquals("85,400 EGP", invest.totalValueFormatted)
        assertEquals("24K", invest.rows[0].purityOrRate)

        val commodity = decoded.uiBlocks[1] as UiBlock.CommodityLiveChartBlock
        assertEquals("SILVER", commodity.metalType)
        assertEquals("925", commodity.selectedPurity)
        assertEquals(50.8, commodity.silver925, 0.01)

        val subs = decoded.uiBlocks[2] as UiBlock.SubscriptionCardsBlock
        assertEquals(1, subs.activeCount)
        assertEquals("Netflix", subs.items[0].name)
        assertTrue(subs.items[0].autoDebit)
    }
}
