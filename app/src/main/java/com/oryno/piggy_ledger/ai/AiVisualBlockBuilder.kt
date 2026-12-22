package com.oryno.piggy_ledger.ai

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.AssetType
import com.oryno.piggy_ledger.data.LiveMarketRatesEntity
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanPayment
import com.oryno.piggy_ledger.data.LoanType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.StreakManager
import com.oryno.piggy_ledger.data.SubscriptionEntity
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.data.repository.MarketRatesRepository
import com.oryno.piggy_ledger.domain.usecase.CalculatePortfolioValueUseCase
import com.oryno.piggy_ledger.service.DeadlineAndReminderUtils
import com.oryno.piggy_ledger.ui.CurrencyConverter
import com.oryno.piggy_ledger.ui.analytics.InsightsPeriodMode
import com.oryno.piggy_ledger.ui.analytics.buildCategoryBreakdown
import com.oryno.piggy_ledger.ui.analytics.buildIncomeNetSeries
import com.oryno.piggy_ledger.ui.analytics.buildSpentBarPoints
import com.oryno.piggy_ledger.ui.analytics.computeInsightsWindow
import com.oryno.piggy_ledger.ui.cleanCategoryKey
import com.oryno.piggy_ledger.ui.goals.formatAmountShort
import com.oryno.piggy_ledger.ui.wealth.MarketCountries
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure domain builders & query detectors for rich visual generative AI blocks:
 * Goals Hives, Scenario Stress-Testing ("What-if"), Real Insights Charts,
 * Most-Used Accounts Leaderboard, Streak Lottie Hero, and Streak Activity Calendars.
 */
object AiVisualBlockBuilder {

    internal fun isGoalsQuery(userText: String): Boolean {
        val lower = userText.lowercase(Locale.ROOT)
        val keywords = listOf(
            "goal", "goals", "hive", "hives", "savings", "save for", "saving target",
            "piggy bank", "target amount",
            "هدف", "أهداف", "اهداف", "حصالة", "ادخار", "تحويش", "خلية", "خلايا"
        )
        return keywords.any { lower.contains(it) }
    }

    internal fun isWhatIfScenarioQuery(userText: String): Boolean {
        val lower = userText.lowercase(Locale.ROOT)
        val keywords = listOf(
            "what if", "what happens", "what would happen", "what's going to happen",
            "laid off", "layoff", "lose my job", "lost job", "job loss", "unemployed",
            "runway", "survive", "live comfortably", "upcoming months", "emergency buffer",
            "cut 20", "cut spending", "reduce spending", "lean mode",
            "loan stalls", "delays repaying", "repayments overlap",
            "لو اتفصلت", "فصل من الشغل", "لو خسرت شغلي", "هيكفي كام شهر",
            "أقدر أعيش", "اقدر اعيش", "يحصل إيه", "يحصل ايه", "ماذا سيحدث",
            "لو القرض اتأخر", "قللت مصاريفي"
        )
        return keywords.any { lower.contains(it) }
    }

    internal fun isStreakQuery(userText: String): Boolean {
        val lower = userText.lowercase(Locale.ROOT)
        val keywords = listOf(
            "streak", "streaks", "longest streak", "best streak", "habit forecast",
            "daily logging", "consistency",
            "شعلة", "الشعلة", "ستريك", "الستريك", "سلسلة", "السلسلة", "التزام", "استمرارية"
        )
        return keywords.any { lower.contains(it) }
    }

    internal fun isLongestStreakQuery(userText: String): Boolean {
        val lower = userText.lowercase(Locale.ROOT)
        val keywords = listOf(
            "longest", "best streak", "max streak", "record streak", "highest streak",
            "أطول", "اطول", "أعلى", "اعلى", "رقم قياسي"
        )
        return keywords.any { lower.contains(it) }
    }

    internal fun isMostUsedAccountQuery(userText: String): Boolean {
        val lower = userText.lowercase(Locale.ROOT)
        val keywords = listOf(
            "most used account", "most account", "which account", "top account",
            "favorite account", "most used wallet", "most used card", "account usage",
            "use the most", "use more", "accounts breakdown", "rank my accounts",
            "أكتر حساب", "أكثر حساب", "اكتر حساب", "أي حساب", "اي حساب",
            "أكثر محفظة", "اكتر محفظة", "ترتيب الحسابات", "استخدام الحسابات"
        )
        return keywords.any { lower.contains(it) }
    }

    internal fun isInvestmentsQuery(userText: String): Boolean {
        val lower = userText.lowercase(Locale.ROOT)
        val keywords = listOf(
            "investment", "investments", "invest", "portfolio", "asset", "assets",
            "certificate", "certificates", "wealth", "bullion", "gold", "silver",
            "karat", "24k", "21k", "18k", "999", "925", "900", "roi", "holdings",
            "استثمار", "استثمارات", "استثماري", "محفظة", "محفظه", "أصول", "اصول",
            "شهادة", "شهادات", "ثروة", "ذهب", "دهب", "فضة", "فضه", "عيار", "سبيكة", "سبائك"
        )
        return keywords.any { lower.contains(it) }
    }

    internal fun isCommodityChartQuery(userText: String): Boolean {
        val lower = userText.lowercase(Locale.ROOT)
        val mentionsMetalOrPurity = listOf(
            "gold", "silver", "karat", "24k", "21k", "18k", "999", "925", "900",
            "ذهب", "دهب", "فضة", "فضه", "عيار"
        ).any { lower.contains(it) }
        if (!mentionsMetalOrPurity) return false

        val hasMarketOrChartIntent = listOf(
            "chart", "graph", "live", "price", "prices", "rate", "rates", "market",
            "24h", "history", "purity", "overall", "trend", "gram",
            "24k", "21k", "18k", "999", "925", "900",
            "رسم", "مخطط", "سعر", "أسعار", "اسعار", "لايف", "مباشر", "بكام", "كام النهارده",
            "عيار 24", "عيار 21", "عيار 18", "عيار 999", "عيار 925", "عيار 900", "الجرام", "جرام"
        ).any { lower.contains(it) }
        return hasMarketOrChartIntent
    }

    internal fun isMarketCommodityOnlyQuery(userText: String): Boolean {
        if (!isCommodityChartQuery(userText)) return false
        val lower = userText.lowercase(Locale.ROOT)
        val mentionsPersonalHoldings = listOf(
            "my investment", "my investments", "my portfolio", "my assets",
            "my gold", "my silver", "my holdings", "table", "certificate", "certificates",
            "profit", "gain", "loss", "cost basis", "how much did i make",
            "استثماراتي", "محفظتي", "أصولي", "اصولي", "دهبي", "ذهبي", "فضتي", "شهاداتي",
            "جدول", "مكسب", "أرباح", "ارباح", "خسارة"
        ).any { lower.contains(it) }
        return !mentionsPersonalHoldings
    }

    internal fun detectRequestedCommodities(userText: String): List<Pair<String, String>> {
        val lower = userText.lowercase(Locale.ROOT)
        val wantsGold = lower.contains("gold") || lower.contains("24k") || lower.contains("21k") ||
            lower.contains("18k") || lower.contains("ذهب") || lower.contains("دهب") || lower.contains("karat")
        val wantsSilver = lower.contains("silver") || lower.contains("999") || lower.contains("925") ||
            lower.contains("900") || lower.contains("فضة") || lower.contains("فضه")

        val isOverall = lower.contains("overall") || lower.contains("average") ||
            lower.contains("all gold") || lower.contains("all silver") ||
            lower.contains("متوسط") || lower.contains("إجمالي") || lower.contains("اجمالي")

        val goldPurity = when {
            Regex("""(?<!\d)24\s*k|عيار\s*24|(?<!\d)24(?!\d)""").containsMatchIn(lower) -> "24k"
            Regex("""(?<!\d)18\s*k|عيار\s*18|(?<!\d)18(?!\d)""").containsMatchIn(lower) -> "18k"
            Regex("""(?<!\d)21\s*k|عيار\s*21|(?<!\d)21(?!\d)""").containsMatchIn(lower) -> "21k"
            isOverall -> "Overall"
            else -> "21k"
        }

        val silverPurity = when {
            lower.contains("925") -> "925"
            lower.contains("900") -> "900"
            lower.contains("999") -> "999"
            isOverall -> "Overall"
            else -> "999"
        }

        val result = mutableListOf<Pair<String, String>>()
        if (wantsGold) result.add("GOLD" to goldPurity)
        if (wantsSilver) result.add("SILVER" to silverPurity)
        if (result.isEmpty()) result.add("GOLD" to goldPurity)
        return result
    }

    internal fun isSubscriptionsQuery(userText: String): Boolean {
        val lower = userText.lowercase(Locale.ROOT)
        val keywords = listOf(
            "subscription", "subscriptions", "recurring bill", "recurring bills",
            "recurring payment", "recurring payments", "renewal", "renewals",
            "membership", "memberships", "monthly subs", "my subs",
            "netflix", "spotify", "youtube premium", "icloud",
            "اشتراك", "اشتراكات", "الاشتراكات", "اشتراكى", "اشتراكي",
            "تجديد", "التجديدات", "فواتير دورية", "مدفوعات متكررة"
        )
        return keywords.any { lower.contains(it) }
    }

    internal fun detectRequestedSubscriptionFilter(userText: String): String {
        val lower = userText.lowercase(Locale.ROOT)
        return when {
            lower.contains("paused") || lower.contains("موقف") || lower.contains("موقوف") || lower.contains("متوقف") -> "PAUSED"
            lower.contains("archived") || lower.contains("cancel") || lower.contains("مؤرشف") || lower.contains("ملغي") -> "ARCHIVED"
            lower.contains("active") || lower.contains("upcoming") || lower.contains("due") ||
                lower.contains("نشط") || lower.contains("مستحق") || lower.contains("قادم") -> "ACTIVE"
            else -> "ALL"
        }
    }

    internal fun isAnalyticsOrChartQuery(userText: String): Boolean {
        val lower = userText.lowercase(Locale.ROOT)
        // Pure streak forecast queries use the Streak Hero + Streak Calendar instead of spent bar charts
        // unless explicit analytics/spending/income chart terms are present.
        val hasChartOrAnalyticsWords = listOf(
            "analytics", "insights", "chart", "charts", "graph", "visual",
            "spent overview", "spending trend", "income vs", "net flow", "cash flow",
            "category breakdown", "top category", "top categories", "spending breakdown",
            "forecast", "weekly spend", "monthly spend", "yearly spend",
            "تحليل", "تحليلات", "رسم بياني", "رسوم", "مخطط", "تدفق", "مقارنة الدخل",
            "تصنيف", "توقع", "توقعات"
        ).any { lower.contains(it) }

        if (!hasChartOrAnalyticsWords) return false
        val asksFinancialAnalytics = listOf(
            "spend", "spending", "income", "cash flow", "category", "categories",
            "expense", "expenses", "insights",
            "مصاريف", "صرف", "دخل", "تصنيف"
        ).any { lower.contains(it) }

        if (isCommodityChartQuery(userText) && !asksFinancialAnalytics) {
            return false
        }
        if (isStreakQuery(userText)) {
            val alsoAsksWithChart = asksFinancialAnalytics || lower.contains("chart") ||
                lower.contains("graph") || lower.contains("رسم بياني")
            if (!alsoAsksWithChart) return false
        }
        return true
    }

    internal fun detectAnalyticsPeriodMode(userText: String): InsightsPeriodMode {
        val lower = userText.lowercase(Locale.ROOT)
        return when {
            lower.contains("week") || lower.contains("weekly") ||
                lower.contains("أسبوع") || lower.contains("اسبوع") -> InsightsPeriodMode.WEEKLY
            lower.contains("year") || lower.contains("yearly") || lower.contains("annual") ||
                lower.contains("سنة") || lower.contains("سنوي") -> InsightsPeriodMode.YEARLY
            else -> InsightsPeriodMode.MONTHLY
        }
    }

    internal fun detectAnalyticsChartKind(userText: String): String {
        val lower = userText.lowercase(Locale.ROOT)
        val wantsIncomeNet = lower.contains("income") || lower.contains("net") || lower.contains("cash flow") ||
            lower.contains("الدخل") || lower.contains("الصافي") || lower.contains("التدفق")
        val wantsCategory = lower.contains("category") || lower.contains("categories") ||
            lower.contains("التصنيف") || lower.contains("الفئات")
        val wantsSpent = lower.contains("spend") || lower.contains("spent") || lower.contains("expense") ||
            lower.contains("صرف") || lower.contains("مصروف")
        val count = listOf(wantsIncomeNet, wantsCategory, wantsSpent).count { it }
        return when {
            count > 1 || count == 0 -> "BUNDLE"
            wantsIncomeNet -> "INCOME_NET"
            wantsCategory -> "CATEGORY_BREAKDOWN"
            else -> "SPENT_BARS"
        }
    }

    /**
     * Parses requested streak calendar months:
     * - Named months (1 month -> locked, 2+ months -> navigable strictly across those months)
     * - "two months" / "2 months" / "N months" -> navigable across those N months
     * - "last month" -> 1 locked previous month
     * - "this month" / general calendar/forecast -> 1 locked current month
     */
    internal fun extractRequestedStreakMonths(
        userText: String,
        now: Calendar = Calendar.getInstance()
    ): Pair<List<Pair<Int, Int>>, Boolean> {
        val lower = userText.lowercase(Locale.ROOT)
        val currentYear = now.get(Calendar.YEAR)
        val currentMonth = now.get(Calendar.MONTH)

        val monthAliases = listOf(
            Calendar.JANUARY to listOf("january", "jan", "يناير"),
            Calendar.FEBRUARY to listOf("february", "feb", "فبراير"),
            Calendar.MARCH to listOf("march", "mar", "مارس"),
            Calendar.APRIL to listOf("april", "apr", "أبريل", "ابريل"),
            Calendar.MAY to listOf("may", "مايو"),
            Calendar.JUNE to listOf("june", "jun", "يونيو", "يونية"),
            Calendar.JULY to listOf("july", "jul", "يوليو", "يولية"),
            Calendar.AUGUST to listOf("august", "aug", "أغسطس", "اغسطس"),
            Calendar.SEPTEMBER to listOf("september", "sep", "sept", "سبتمبر"),
            Calendar.OCTOBER to listOf("october", "oct", "أكتوبر", "اكتوبر"),
            Calendar.NOVEMBER to listOf("november", "nov", "نوفمبر"),
            Calendar.DECEMBER to listOf("december", "dec", "ديسمبر")
        )

        val matchedMonthNums = mutableListOf<Int>()
        monthAliases.forEach { (calMonth, aliases) ->
            val found = aliases.any { alias ->
                Regex("""(?<!\p{L})${Regex.escape(alias)}(?!\p{L})""").containsMatchIn(lower)
            }
            if (found) matchedMonthNums.add(calMonth)
        }

        if (matchedMonthNums.isNotEmpty()) {
            val resolved = matchedMonthNums.distinct().map { m ->
                val yr = if (m > currentMonth) currentYear - 1 else currentYear
                yr to m
            }.sortedWith(compareBy<Pair<Int, Int>> { it.first }.thenBy { it.second })
            return resolved to (resolved.size > 1)
        }

        // Multi-month numeric requests (e.g., "2 months", "two months", "شهرين")
        val twoMonthsEn = lower.contains("two months") || lower.contains("couple of months") ||
            lower.contains("شهرين")
        val numMatch = Regex("""(\d+)\s*(?:months?|mos?|شهر|شهور|أشهر)""").find(lower)
        val multiCount = when {
            numMatch != null -> (numMatch.groupValues[1].toIntOrNull() ?: 1).coerceIn(1, 12)
            twoMonthsEn -> 2
            else -> 0
        }
        if (multiCount >= 2) {
            val list = ((multiCount - 1) downTo 0).map { offsetBack ->
                val c = (now.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -offsetBack)
                }
                c.get(Calendar.YEAR) to c.get(Calendar.MONTH)
            }
            return list to true
        }

        // Single previous month
        if (lower.contains("last month") || lower.contains("previous month") ||
            lower.contains("الشهر اللي فات") || lower.contains("الشهر الماضي") ||
            lower.contains("الشهر السابق")
        ) {
            val prev = (now.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -1)
            }
            return listOf(prev.get(Calendar.YEAR) to prev.get(Calendar.MONTH)) to false
        }

        // Explicit current month / forecast / calendar -> single locked current month
        val wantsCalendar = lower.contains("this month") || lower.contains("current month") ||
            lower.contains("calendar") || lower.contains("forecast") || lower.contains("month") ||
            lower.contains("الشهر") || lower.contains("تقويم") || lower.contains("توقع") ||
            lower.contains("نشاط") || lower.contains("جدول")
        return if (wantsCalendar) {
            listOf(currentYear to currentMonth) to false
        } else {
            emptyList<Pair<Int, Int>>() to false
        }
    }

    internal data class ScenarioComputationResult(
        val statusLevel: String,
        val headlineRunwayMonths: Double,
        val leanRunwayMonths: Double,
        val loanStressRunwayMonths: Double,
        val liquidCash: Double,
        val monthlyBurn: Double,
        val monthlySubs: Double,
        val owedToMe: Double,
        val iOwe: Double
    )

    internal fun computeScenarioMetrics(
        accounts: List<Account>,
        transactions: List<AccountTransaction>,
        subscriptions: List<SubscriptionEntity>,
        loans: List<Loan>,
        loanPayments: List<LoanPayment>,
        primaryCurrency: String = "EGP"
    ): ScenarioComputationResult {
        val activeAccounts = accounts.filter { !it.is_deleted && !it.isSystemAccount && !it.exclude_from_all }
        val accountCurrencyMap = accounts.associate { it.id to it.currency }
        val liquidTypes = setOf(
            AccountType.BANK,
            AccountType.CASH,
            AccountType.WALLET,
            AccountType.INVESTMENT
        )
        val liquidCash = activeAccounts
            .filter { it.type in liquidTypes }
            .sumOf { acc ->
                CurrencyConverter.convert(acc.current_balance, acc.currency, primaryCurrency) ?: acc.current_balance
            }
            .coerceAtLeast(0.0)

        val excludedIds = accounts.filter { it.exclude_from_all || it.isSystemAccount }.map { it.id }.toSet()
        val expenses = transactions.filter { !it.is_deleted && it.amount < 0 && it.account_id !in excludedIds }
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        val sixMonthsAgo = System.currentTimeMillis() - 180L * 86_400_000L
        val recentExpenses = expenses.filter { it.timestamp >= sixMonthsAgo }.ifEmpty { expenses }

        val monthlySums = recentExpenses
            .groupBy { monthFormat.format(Date(it.timestamp)) }
            .values
            .map { group ->
                group.sumOf { tx ->
                    val srcCurrency = accountCurrencyMap[tx.account_id] ?: primaryCurrency
                    val amt = abs(tx.amount)
                    CurrencyConverter.convert(amt, srcCurrency, primaryCurrency) ?: amt
                }
            }

        val monthlySubs = subscriptions
            .filter { !it.is_deleted && it.isActive && it.status.equals("ACTIVE", ignoreCase = true) }
            .sumOf { sub ->
                val rawMonthly = when (sub.billingCycle.uppercase(Locale.US)) {
                    "WEEKLY" -> sub.amount * 4.33
                    "QUARTERLY" -> sub.amount / 3.0
                    "YEARLY", "ANNUAL" -> sub.amount / 12.0
                    else -> sub.amount
                }
                CurrencyConverter.convert(rawMonthly, sub.currency, primaryCurrency) ?: rawMonthly
            }

        val historicalAvgBurn = if (monthlySums.isNotEmpty()) {
            monthlySums.average()
        } else {
            monthlySubs
        }
        val effectiveBurn = maxOf(historicalAvgBurn, monthlySubs)

        val paymentsByLoan = loanPayments.filter { !it.is_deleted }.groupBy { it.loanId }
        val activeLoans = loans.filter { !it.is_deleted && !it.isPaidOff }
        var owedToMe = 0.0
        var iOwe = 0.0
        activeLoans.forEach { loan ->
            val paid = paymentsByLoan[loan.id]?.sumOf { it.amount } ?: 0.0
            val rem = maxOf(0.0, loan.amount - paid)
            if (loan.type == LoanType.LENT) owedToMe += rem else iOwe += rem
        }

        val baselineRunway = if (effectiveBurn > 0.0) liquidCash / effectiveBurn else if (liquidCash > 0.0) 12.0 else 0.0
        val leanBurn = effectiveBurn * 0.75
        val leanRunway = if (leanBurn > 0.0) liquidCash / leanBurn else if (liquidCash > 0.0) 12.0 else 0.0
        val stressCash = maxOf(0.0, liquidCash - iOwe)
        val loanStressRunway = if (effectiveBurn > 0.0) stressCash / effectiveBurn else if (stressCash > 0.0) 12.0 else 0.0

        val statusLevel = when {
            baselineRunway >= 6.0 -> "COMFORTABLE"
            baselineRunway >= 3.0 -> "MODERATE"
            baselineRunway >= 1.0 -> "TIGHT"
            else -> "CRITICAL"
        }

        return ScenarioComputationResult(
            statusLevel = statusLevel,
            headlineRunwayMonths = baselineRunway,
            leanRunwayMonths = leanRunway,
            loanStressRunwayMonths = loanStressRunway,
            liquidCash = liquidCash,
            monthlyBurn = effectiveBurn,
            monthlySubs = monthlySubs,
            owedToMe = owedToMe,
            iOwe = iOwe
        )
    }

    internal data class AccountRankComputation(
        val account: Account,
        val txCount: Int,
        val expenseCount: Int,
        val incomeCount: Int,
        val usageSharePct: Float,
        val totalSpent: Double,
        val totalIncome: Double,
        val avgTx: Double,
        val topCategory: String,
        val lastTimestamp: Long?
    )

    internal fun rankAccountsByUsage(
        accounts: List<Account>,
        transactions: List<AccountTransaction>,
        isArabic: Boolean,
        primaryCurrency: String = "EGP"
    ): List<AccountRankComputation> {
        val activeAccounts = accounts.filter { !it.is_deleted && !it.isSystemAccount }
        if (activeAccounts.isEmpty()) return emptyList()

        val activeTxs = transactions.filter { !it.is_deleted }
        val txByAcc = activeTxs.groupBy { it.account_id }
        val totalTxAll = activeTxs.size.coerceAtLeast(1)

        val computed = activeAccounts.map { acc ->
            val list = txByAcc[acc.id].orEmpty()
            val expList = list.filter { it.amount < 0 }
            val incList = list.filter { it.amount > 0 }
            val totalSpent = expList.sumOf { abs(it.amount) }
            val totalInc = incList.sumOf { it.amount }
            val avgTx = if (list.isNotEmpty()) list.sumOf { abs(it.amount) } / list.size else 0.0
            val share = if (activeTxs.isNotEmpty()) (list.size.toFloat() / totalTxAll) * 100f else 0f

            val topCatRaw = expList
                .groupBy { tx ->
                    if (tx.merchant.contains("|")) {
                        cleanCategoryKey(tx.merchant.split("|", limit = 2)[0]).replace("_", " ")
                    } else {
                        tx.merchant.trim()
                    }
                }
                .maxByOrNull { it.value.sumOf { t -> abs(t.amount) } }
                ?.key
                .orEmpty()
                .ifBlank { if (isArabic) "عام" else "General" }
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }

            AccountRankComputation(
                account = acc,
                txCount = list.size,
                expenseCount = expList.size,
                incomeCount = incList.size,
                usageSharePct = share,
                totalSpent = totalSpent,
                totalIncome = totalInc,
                avgTx = avgTx,
                topCategory = topCatRaw,
                lastTimestamp = list.maxOfOrNull { it.timestamp }
            )
        }

        return computed.sortedWith(
            compareByDescending<AccountRankComputation> { it.txCount }
                .thenByDescending {
                    val cur = it.account.currency.ifBlank { primaryCurrency }
                    CurrencyConverter.convert(it.totalSpent, cur, primaryCurrency) ?: it.totalSpent
                }
                .thenByDescending {
                    val cur = it.account.currency.ifBlank { primaryCurrency }
                    CurrencyConverter.convert(it.account.current_balance, cur, primaryCurrency) ?: it.account.current_balance
                }
        )
    }

    private fun formatMonthsValue(months: Double): String {
        val capped = months.coerceIn(0.0, 99.9)
        return if (capped >= 10.0 && capped % 1.0 < 0.1) {
            capped.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", capped)
        }
    }

    private fun safeStr(context: Context?, resId: Int, fallback: String, vararg args: Any): String {
        return try {
            if (context != null) {
                if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args)
            } else fallback
        } catch (_: Exception) {
            fallback
        }
    }

    suspend fun buildExtendedVisualBlocks(
        dao: PiggyLedgerDao,
        context: Context?,
        userText: String,
        isArabic: Boolean,
        primaryCurrency: String,
        formatCompact: (Double, String) -> String
    ): List<UiBlock> {
        val blocks = mutableListOf<UiBlock>()
        val dateFmt = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

        // 1. Streak Hero + Generative Calendar
        if (isStreakQuery(userText) && context != null) {
            val (currentStreak, frozenDates) = StreakManager.getStreakAndFrozenDates(context)
            val longestStreak = StreakManager.getLongestStreak(context)
            val hasActionToday = StreakManager.hasActionToday(context)
            val actionDates = StreakManager.getActionDates(context)
            val asksLongest = isLongestStreakQuery(userText)

            val clarificationNote = if (asksLongest) {
                safeStr(
                    context,
                    R.string.ai_streak_longest_record_note,
                    "Personal best record — not your current live streak."
                )
            } else ""

            blocks.add(
                UiBlock.StreakHeroBlock(
                    currentStreak = currentStreak,
                    longestStreak = longestStreak,
                    hasActionToday = hasActionToday,
                    focusMode = if (asksLongest) "LONGEST" else "CURRENT",
                    clarificationNote = clarificationNote
                )
            )

            val (requestedMonths, allowNav) = extractRequestedStreakMonths(userText, Calendar.getInstance())
            if (requestedMonths.isNotEmpty()) {
                val monthNameFmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                val monthPrefixFmt = SimpleDateFormat("yyyy-MM", Locale.US)

                val monthDataList = requestedMonths.map { (yr, monthZero) ->
                    val c = Calendar.getInstance().apply {
                        set(Calendar.YEAR, yr)
                        set(Calendar.MONTH, monthZero)
                        set(Calendar.DAY_OF_MONTH, 1)
                    }
                    val ymPrefix = monthPrefixFmt.format(c.time)
                    UiBlock.StreakCalendarBlock.StreakMonthData(
                        year = yr,
                        monthZeroBased = monthZero,
                        monthTitle = monthNameFmt.format(c.time),
                        actionDates = actionDates.filter { it.startsWith(ymPrefix) }.sorted(),
                        frozenDates = frozenDates.filter { it.startsWith(ymPrefix) }.sorted()
                    )
                }

                blocks.add(
                    UiBlock.StreakCalendarBlock(
                        title = safeStr(context, R.string.ai_streak_calendar_title, "Streak Activity"),
                        allowNavigation = allowNav,
                        months = monthDataList
                    )
                )
            }
        }

        // 2. What-If Financial Stress-Test Scenario Block
        if (isWhatIfScenarioQuery(userText)) {
            val accounts = dao.getAllAccountsSync()
            val txs = dao.getAllAccountTransactionsSync()
            val subs = dao.getAllSubscriptionsSync()
            val loans = dao.getAllLoansSync()
            val payments = dao.getAllLoanPaymentsSync()

            val metrics = computeScenarioMetrics(accounts, txs, subs, loans, payments, primaryCurrency = primaryCurrency)
            val baselineLabel = safeStr(
                context,
                R.string.ai_scenario_months_unit,
                "${formatMonthsValue(metrics.headlineRunwayMonths)} mo",
                formatMonthsValue(metrics.headlineRunwayMonths)
            )
            val leanLabel = safeStr(
                context,
                R.string.ai_scenario_months_unit,
                "${formatMonthsValue(metrics.leanRunwayMonths)} mo",
                formatMonthsValue(metrics.leanRunwayMonths)
            )
            val stressLabel = safeStr(
                context,
                R.string.ai_scenario_months_unit,
                "${formatMonthsValue(metrics.loanStressRunwayMonths)} mo",
                formatMonthsValue(metrics.loanStressRunwayMonths)
            )

            val loansExposureStr = when {
                metrics.owedToMe > 0 && metrics.iOwe > 0 ->
                    "+${formatCompact(metrics.owedToMe, primaryCurrency)} / -${formatCompact(metrics.iOwe, primaryCurrency)}"
                metrics.owedToMe > 0 -> "+${formatCompact(metrics.owedToMe, primaryCurrency)}"
                metrics.iOwe > 0 -> "-${formatCompact(metrics.iOwe, primaryCurrency)}"
                else -> formatCompact(0.0, primaryCurrency)
            }

            val narrative = buildScenarioNarrative(metrics, primaryCurrency, formatCompact, isArabic)
            val tips = buildScenarioTips(metrics, primaryCurrency, formatCompact, isArabic)

            blocks.add(
                UiBlock.ScenarioForecastBlock(
                    scenarioTitle = safeStr(context, R.string.ai_scenario_runway_title, "Scenario Stress-Test"),
                    statusLevel = metrics.statusLevel,
                    headlineRunway = baselineLabel,
                    leanRunway = leanLabel,
                    loanStressRunway = stressLabel,
                    liquidCashFormatted = formatCompact(metrics.liquidCash, primaryCurrency),
                    monthlyBurnFormatted = formatCompact(metrics.monthlyBurn, primaryCurrency),
                    monthlySubsFormatted = formatCompact(metrics.monthlySubs, primaryCurrency),
                    loansExposureFormatted = loansExposureStr,
                    narrativeSummary = narrative,
                    actionItems = tips
                )
            )
        }

        // 3. Goals Hives Block (with Brief next to each Hexagon Hive + Bottom Sheet Detail)
        if (isGoalsQuery(userText)) {
            val activeGoals = dao.getActiveGoalsSync()
            if (activeGoals.isNotEmpty()) {
                val goalTxs = dao.getActiveTransactionsSync()
                val txsByGoal = goalTxs.groupBy { it.goalId }

                val items = activeGoals.mapIndexed { idx, goal ->
                    val list = txsByGoal[goal.id].orEmpty().sortedByDescending { it.timestamp }
                    val saved = list.sumOf { it.amount }
                    val isOpen = goal.targetAmount <= 0.0
                    val ratio = if (!isOpen && goal.targetAmount > 0.0) {
                        (saved / goal.targetAmount).toFloat().coerceIn(0f, 1f)
                    } else if (saved > 0.0) 1f else 0f
                    val isCompleted = !isOpen && goal.targetAmount > 0.0 && saved >= goal.targetAmount
                    val pct = (ratio * 100f).roundToInt()
                    val remainingVal = maxOf(0.0, goal.targetAmount - saved)

                    val remainingStr = when {
                        isCompleted -> safeStr(context, R.string.ai_goals_completed_badge, "100% DONE")
                        isOpen -> if (isArabic) "ادخار مفتوح" else "Open savings"
                        else -> formatCompact(remainingVal, primaryCurrency)
                    }

                    val brief = when {
                        isCompleted -> if (isArabic) {
                            "اكتمل بالكامل! جمعت ${formatAmountShort(saved)} $primaryCurrency من ${list.size} إيداعات."
                        } else {
                            "100% funded! Reached ${formatCompact(saved, primaryCurrency)} across ${list.size} deposit${if (list.size == 1) "" else "s"}."
                        }
                        isOpen -> if (isArabic) {
                            "حصالة مفتوحة · متجمع ${formatAmountShort(saved)} $primaryCurrency في ${list.size} إيداعات."
                        } else {
                            "Open savings hive · ${formatCompact(saved, primaryCurrency)} saved across ${list.size} deposit${if (list.size == 1) "" else "s"}."
                        }
                        else -> if (isArabic) {
                            "وصلت $pct% · متبقي ${formatAmountShort(remainingVal)} $primaryCurrency من هدف ${formatAmountShort(goal.targetAmount)}."
                        } else {
                            "$pct% funded · ${formatCompact(remainingVal, primaryCurrency)} left to reach ${formatCompact(goal.targetAmount, primaryCurrency)}."
                        }
                    }

                    val contributions = list.take(10).map { tx ->
                        UiBlock.GoalHivesBlock.GoalContributionItem(
                            amount = formatCompact(tx.amount, primaryCurrency),
                            note = tx.note.trim(),
                            dateLabel = dateFmt.format(Date(tx.timestamp))
                        )
                    }

                    UiBlock.GoalHivesBlock.GoalHiveItem(
                        goalId = goal.id,
                        title = goal.name,
                        savedAmount = saved,
                        targetAmount = goal.targetAmount,
                        currencyCode = primaryCurrency,
                        progressRatio = ratio,
                        isOpenSavings = isOpen,
                        isCompleted = isCompleted,
                        paletteIndex = idx,
                        brief = brief,
                        remainingText = remainingStr,
                        depositsCount = list.size,
                        contributions = contributions
                    )
                }

                blocks.add(
                    UiBlock.GoalHivesBlock(
                        title = safeStr(context, R.string.ai_goals_hives_title, "Savings Hives"),
                        goals = items
                    )
                )
            }
        }

        // 4. Most-Used Account Leaderboard (reusing BrandLogo + tap-to-open Bottom Sheet)
        if (isMostUsedAccountQuery(userText)) {
            val accounts = dao.getAllAccountsSync()
            val txs = dao.getAllAccountTransactionsSync()
            val ranked = rankAccountsByUsage(accounts, txs, isArabic, primaryCurrency = primaryCurrency)
            if (ranked.isNotEmpty()) {
                val items = ranked.mapIndexed { idx, entry ->
                    val cur = entry.account.currency.ifBlank { primaryCurrency }
                    UiBlock.AccountLeaderboardBlock.AccountRankItem(
                        rank = idx + 1,
                        accountId = entry.account.id,
                        name = entry.account.name,
                        provider = entry.account.provider,
                        accountType = entry.account.type.name,
                        iconColorHex = entry.account.icon_color,
                        logoUrl = entry.account.logo_url,
                        currency = cur,
                        txCount = entry.txCount,
                        expenseCount = entry.expenseCount,
                        incomeCount = entry.incomeCount,
                        usageSharePct = entry.usageSharePct,
                        totalSpentFormatted = formatCompact(entry.totalSpent, cur),
                        totalIncomeFormatted = formatCompact(entry.totalIncome, cur),
                        currentBalanceFormatted = formatCompact(entry.account.current_balance, cur),
                        avgTxFormatted = formatCompact(entry.avgTx, cur),
                        topCategory = entry.topCategory,
                        lastActivityDate = entry.lastTimestamp?.let { dateFmt.format(Date(it)) } ?: "—"
                    )
                }
                blocks.add(
                    UiBlock.AccountLeaderboardBlock(
                        title = safeStr(context, R.string.ai_accounts_leaderboard_title, "Most Used Accounts"),
                        subtitle = safeStr(context, R.string.ai_accounts_tap_hint, "Tap any account for full breakdown"),
                        accounts = items
                    )
                )
            }
        }

        // 5. Real Insights Charts Block
        if (isAnalyticsOrChartQuery(userText)) {
            val allAccounts = dao.getAllAccountsSync().filter { !it.is_deleted && !it.isSystemAccount }
            val accountCurrencyMap = allAccounts.associate { it.id to it.currency.ifBlank { primaryCurrency } }
            val excludedIds = allAccounts.filter { it.exclude_from_all }.map { it.id }.toSet()
            val rawTxs = dao.getAllAccountTransactionsSync().filter { !it.is_deleted && it.account_id !in excludedIds }
            val allTxs = rawTxs.map { tx ->
                val srcCurrency = accountCurrencyMap[tx.account_id] ?: primaryCurrency
                if (srcCurrency.equals(primaryCurrency, ignoreCase = true)) {
                    tx
                } else {
                    val convertedAbs = CurrencyConverter.convert(abs(tx.amount), srcCurrency, primaryCurrency) ?: abs(tx.amount)
                    val signedAmount = if (tx.amount < 0) -convertedAbs else convertedAbs
                    tx.copy(amount = signedAmount)
                }
            }

            if (allTxs.isNotEmpty()) {
                val mode = detectAnalyticsPeriodMode(userText)
                val chartKind = detectAnalyticsChartKind(userText)
                val window = computeInsightsWindow(mode, offset = 0)

                val periodTxs = allTxs.filter { it.timestamp in window.startMillis..window.endMillis }
                val periodExpenses = periodTxs.filter { it.amount < 0 }
                val periodIncome = periodTxs.filter { it.amount > 0 }

                val totalSpent = periodExpenses.sumOf { abs(it.amount) }
                val totalIncome = periodIncome.sumOf { it.amount }
                val netAmount = totalIncome - totalSpent

                val prevExpenses = allTxs.filter { it.amount < 0 && it.timestamp in window.prevStartMillis..window.prevEndMillis }
                val prevSpent = prevExpenses.sumOf { abs(it.amount) }
                val trendPct = if (prevSpent > 0.0) (((totalSpent - prevSpent) / prevSpent) * 100.0).roundToInt() else null

                val barPoints = buildSpentBarPoints(periodExpenses, mode, window)
                val activeSlots = barPoints.count { it.value > 0.0 }.coerceAtLeast(1)
                val avgPerSlot = if (totalSpent > 0.0) totalSpent / activeSlots else 0.0

                val incomeNetSeries = buildIncomeNetSeries(allTxs, mode, offset = 0)
                val categories = buildCategoryBreakdown(periodExpenses).take(7)

                blocks.add(
                    UiBlock.InsightsChartBlock(
                        chartKind = chartKind,
                        periodLabel = window.rangeLabel,
                        currencySymbol = "$primaryCurrency ",
                        totalSpent = totalSpent,
                        avgPerSlot = avgPerSlot,
                        trendPct = trendPct,
                        totalIncome = totalIncome,
                        netAmount = netAmount,
                        barPoints = barPoints.map {
                            UiBlock.InsightsChartBlock.BarPointData(
                                axisLabel = it.axisLabel,
                                showAxisLabel = it.showAxisLabel,
                                fullDateLabel = it.fullDateLabel,
                                value = it.value
                            )
                        },
                        incomeNetPoints = incomeNetSeries.map {
                            UiBlock.InsightsChartBlock.IncomeNetData(
                                label = it.label,
                                income = it.income,
                                spent = it.spent,
                                isCurrent = it.isCurrent
                            )
                        },
                        categories = categories.map { cat ->
                            val cleanName = cleanCategoryKey(cat.rawKey)
                                .replace("_", " ")
                                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                            UiBlock.InsightsChartBlock.CategorySliceData(
                                name = cleanName,
                                amount = cat.amount,
                                percentage = cat.percentage,
                                colorArgb = cat.color.toArgb().toLong() and 0xFFFFFFFFL,
                                txCount = cat.txCount
                            )
                        }
                    )
                )
            }
        }

        // 6. Investments Table & Live Commodity Purity Charts
        val wantsInvestments = isInvestmentsQuery(userText)
        val wantsCommodityChart = isCommodityChartQuery(userText)
        val marketOnlyCommodity = isMarketCommodityOnlyQuery(userText)

        if (wantsInvestments || wantsCommodityChart) {
            val countryCode = if (context != null) {
                UserPreferences(context).marketCountryCode.firstOrNull()?.takeIf { it.isNotBlank() } ?: "EG"
            } else {
                "EG"
            }
            val marketRepo = MarketRatesRepository(dao)
            val liveRates = withTimeoutOrNull(3000L) {
                marketRepo.getOrFetchMarketRates(countryCode = countryCode, forceRefresh = false)
            } ?: dao.getLiveMarketRatesSync() ?: LiveMarketRatesEntity()
            val ratesCurrency = liveRates.currency.takeIf { it.isNotBlank() && it != "???" }
                ?: MarketCountries.findByCode(countryCode).currency

            if (wantsInvestments && !marketOnlyCommodity) {
                val assets = dao.getAllAssetsSync().filter { !it.is_deleted }
                val valuation = CalculatePortfolioValueUseCase()(assets, liveRates)
                val totalCost = assets.sumOf {
                    if (it.type == AssetType.CERTIFICATE) it.principalAmount else it.purchasePrice
                }
                val netGainLoss = valuation.totalValue - totalCost
                val netPct = if (totalCost > 0.0) (netGainLoss / totalCost) * 100.0 else 0.0
                val netSign = if (netGainLoss >= 0) "+" else "-"
                val pctSign = if (netPct >= 0) "+" else ""

                val assetRows = assets
                    .sortedByDescending { valuation.assetValuations[it.id] ?: 0.0 }
                    .map { asset ->
                        val liveVal = valuation.assetValuations[asset.id] ?: 0.0
                        val costVal = if (asset.type == AssetType.CERTIFICATE) asset.principalAmount else asset.purchasePrice
                        val gain = liveVal - costVal
                        val gainPct = if (costVal > 0.0) (gain / costVal) * 100.0 else 0.0
                        val rSign = if (gain >= 0) "+" else "-"
                        val pSign = if (gainPct >= 0) "+" else ""

                        val purityOrRate = when (asset.type) {
                            AssetType.GOLD -> asset.purity.uppercase(Locale.US)
                            AssetType.SILVER -> asset.purity.uppercase(Locale.US)
                            AssetType.CERTIFICATE -> "${String.format(Locale.US, "%.1f", asset.annualRate)}% APY"
                        }
                        val qtyOrPrincipal = when (asset.type) {
                            AssetType.GOLD, AssetType.SILVER -> "${String.format(Locale.US, "%.1f", asset.weightGrams)}g"
                            AssetType.CERTIFICATE -> formatCompact(asset.principalAmount, primaryCurrency)
                        }
                        UiBlock.InvestmentsTableBlock.InvestmentRowItem(
                            assetId = asset.id,
                            assetName = asset.name,
                            assetType = asset.type.name,
                            purityOrRate = purityOrRate,
                            qtyOrPrincipal = qtyOrPrincipal,
                            costFormatted = formatCompact(costVal, primaryCurrency),
                            liveValueFormatted = formatCompact(liveVal, primaryCurrency),
                            gainLossFormatted = "$rSign${formatCompact(abs(gain), primaryCurrency)}",
                            gainLossPct = "$pSign${String.format(Locale.US, "%.1f", gainPct)}%",
                            isProfit = gain >= 0.0,
                            startDateLabel = dateFmt.format(Date(asset.startDate))
                        )
                    }

                blocks.add(
                    UiBlock.InvestmentsTableBlock(
                        title = safeStr(context, R.string.ai_invest_portfolio_title, "Investments Portfolio"),
                        currencyCode = primaryCurrency,
                        totalValueFormatted = formatCompact(valuation.totalValue, primaryCurrency),
                        totalCostFormatted = formatCompact(totalCost, primaryCurrency),
                        netGainLossFormatted = "$netSign${formatCompact(abs(netGainLoss), primaryCurrency)}",
                        netGainLossPct = "$pctSign${String.format(Locale.US, "%.1f", netPct)}%",
                        isProfit = netGainLoss >= 0.0,
                        goldValueFormatted = if (valuation.goldValue > 0.0) formatCompact(valuation.goldValue, primaryCurrency) else "",
                        silverValueFormatted = if (valuation.silverValue > 0.0) formatCompact(valuation.silverValue, primaryCurrency) else "",
                        certValueFormatted = if (valuation.certificateValue > 0.0) formatCompact(valuation.certificateValue, primaryCurrency) else "",
                        headers = listOf(
                            safeStr(context, R.string.ai_invest_col_asset, "Asset"),
                            safeStr(context, R.string.ai_invest_col_spec, "Purity / Rate"),
                            safeStr(context, R.string.ai_invest_col_qty, "Size"),
                            safeStr(context, R.string.ai_invest_col_cost, "Cost"),
                            safeStr(context, R.string.ai_invest_col_live, "Live Value"),
                            safeStr(context, R.string.ai_invest_col_return, "Return")
                        ),
                        rows = assetRows
                    )
                )
            }

            if (wantsCommodityChart) {
                val commodities = detectRequestedCommodities(userText)
                commodities.forEach { (metalType, purity) ->
                    blocks.add(
                        UiBlock.CommodityLiveChartBlock(
                            metalType = metalType,
                            selectedPurity = purity,
                            currencyCode = ratesCurrency,
                            gold24k = liveRates.gold24k,
                            gold21k = liveRates.gold21k,
                            gold18k = liveRates.gold18k,
                            silver999 = liveRates.silver999,
                            silver925 = liveRates.silver925,
                            silver900 = liveRates.silver900,
                            lastUpdatedMillis = liveRates.lastUpdated
                        )
                    )
                }
            }
        }

        // 7. Subscriptions Cards Block
        if (isSubscriptionsQuery(userText)) {
            val allSubs = dao.getAllSubscriptionsSync().filter { !it.is_deleted }
            val accountsMap = dao.getAllAccountsSync().filter { !it.is_deleted }.associateBy { it.id }
            val nowMs = System.currentTimeMillis()
            val subDateFmt = SimpleDateFormat("d MMM, yyyy", Locale.getDefault())

            val activeSubs = allSubs.filter { it.status.equals("ACTIVE", ignoreCase = true) && it.isActive }
            val pausedSubs = allSubs.filter { it.status.equals("PAUSED", ignoreCase = true) }
            val archivedSubs = allSubs.filter { it.status.equals("ARCHIVED", ignoreCase = true) }

            val monthlyTotal = activeSubs.sumOf { sub ->
                val rawMonthly = when (sub.billingCycle.uppercase(Locale.US)) {
                    "WEEKLY" -> sub.amount * 4.33
                    "QUARTERLY" -> sub.amount / 3.0
                    "YEARLY", "ANNUAL" -> sub.amount / 12.0
                    else -> sub.amount
                }
                CurrencyConverter.convert(rawMonthly, sub.currency, primaryCurrency) ?: rawMonthly
            }

            val requestedFilter = detectRequestedSubscriptionFilter(userText)
            val resolvedFilter = when (requestedFilter) {
                "PAUSED" -> if (pausedSubs.isNotEmpty()) "PAUSED" else "ALL"
                "ARCHIVED" -> if (archivedSubs.isNotEmpty()) "ARCHIVED" else "ALL"
                "ACTIVE" -> if (activeSubs.isNotEmpty()) "ACTIVE" else "ALL"
                else -> "ALL"
            }

            val sortedSubs = allSubs.sortedWith(
                compareBy<SubscriptionEntity> {
                    when (it.status.uppercase(Locale.US)) {
                        "ACTIVE" -> 0
                        "PAUSED" -> 1
                        else -> 2
                    }
                }.thenBy { it.nextRenewalDate }
            )

            val subItems = sortedSubs.map { sub ->
                val monthlyEquiv = when (sub.billingCycle.uppercase(Locale.US)) {
                    "WEEKLY" -> sub.amount * 4.33
                    "QUARTERLY" -> sub.amount / 3.0
                    "YEARLY", "ANNUAL" -> sub.amount / 12.0
                    else -> sub.amount
                }
                val diffDays = DeadlineAndReminderUtils.calendarDaysBetween(nowMs, sub.nextRenewalDate)
                val linkedName = accountsMap[sub.accountId]?.name?.takeIf { it.isNotBlank() }

                UiBlock.SubscriptionCardsBlock.SubscriptionCardData(
                    id = sub.id,
                    name = sub.name,
                    logoUrl = sub.logoUrl,
                    amountFormatted = "${com.oryno.piggy_ledger.ui.formatSubAmount(sub.amount)} ${sub.currency}",
                    monthlyEquivFormatted = formatCompact(monthlyEquiv, sub.currency),
                    billingCycle = sub.billingCycle,
                    category = sub.category,
                    status = sub.status.uppercase(Locale.US),
                    hasFreeTrial = sub.hasFreeTrial,
                    diffDays = diffDays,
                    renewalDateLabel = subDateFmt.format(Date(sub.nextRenewalDate)),
                    linkedAccountName = linkedName,
                    totalPaidCount = sub.totalPaidCount,
                    totalSpentFormatted = "${com.oryno.piggy_ledger.ui.formatSubAmount(sub.totalSpent)} ${sub.currency}",
                    autoDebit = sub.autoDebit
                )
            }

            blocks.add(
                UiBlock.SubscriptionCardsBlock(
                    title = safeStr(context, R.string.ai_sub_cards_title, "Subscriptions"),
                    monthlyTotalFormatted = formatCompact(monthlyTotal, primaryCurrency),
                    activeCount = activeSubs.size,
                    pausedCount = pausedSubs.size,
                    archivedCount = archivedSubs.size,
                    currencyCode = primaryCurrency,
                    initialStatusFilter = resolvedFilter,
                    items = subItems
                )
            )
        }

        return blocks
    }

    private fun buildScenarioNarrative(
        m: ScenarioComputationResult,
        currency: String,
        formatCompact: (Double, String) -> String,
        isArabic: Boolean
    ): String {
        val moStr = formatMonthsValue(m.headlineRunwayMonths)
        val leanStr = formatMonthsValue(m.leanRunwayMonths)
        val stressStr = formatMonthsValue(m.loanStressRunwayMonths)
        return if (isArabic) {
            buildString {
                append("بناءً على رصيدك المتاح (${formatCompact(m.liquidCash, currency)}) ومتوسط صرفك الشهري (${formatCompact(m.monthlyBurn, currency)}), سيولتك تغطي حوالي $moStr شهر.")
                append(" ولو خففت المصاريف 25% تمتد المدة لـ $leanStr شهر.")
                if (m.iOwe > 0 || m.owedToMe > 0) {
                    append(" وفي حالة تأخر تحصيل مستحقاتك مع وجود التزامات (${formatCompact(m.iOwe, currency)}), المدى الآمن يصبح $stressStr شهر.")
                }
            }
        } else {
            buildString {
                append("With ${formatCompact(m.liquidCash, currency)} in liquid cash against an average monthly burn of ${formatCompact(m.monthlyBurn, currency)}, your current cushion covers roughly $moStr months.")
                append(" Switching to a 25% leaner budget extends that runway to $leanStr months.")
                if (m.iOwe > 0 || m.owedToMe > 0) {
                    append(" Under loan stress (owed receivables delayed while paying ${formatCompact(m.iOwe, currency)} owed), your safeguarded runway shifts to $stressStr months.")
                }
            }
        }
    }

    private fun buildScenarioTips(
        m: ScenarioComputationResult,
        currency: String,
        formatCompact: (Double, String) -> String,
        isArabic: Boolean
    ): List<String> {
        val tips = mutableListOf<String>()
        if (m.monthlySubs > 0) {
            tips += if (isArabic) {
                "مراجعة الاشتراكات المتكررة (${formatCompact(m.monthlySubs, currency)}/شهر) لتوفير سيولة فورية."
            } else {
                "Audit active subscriptions (${formatCompact(m.monthlySubs, currency)}/mo) to freeze non-essential renewals immediately."
            }
        }
        if (m.owedToMe > 0) {
            tips += if (isArabic) {
                "متابعة تحصيل ${formatCompact(m.owedToMe, currency)} المستحقة لك لدعم صندوق الطوارئ."
            } else {
                "Follow up gently on ${formatCompact(m.owedToMe, currency)} owed to you to bolster emergency cash."
            }
        }
        if (m.iOwe > 0) {
            tips += if (isArabic) {
                "إعادة جدولة أو تقسيم سداد ${formatCompact(m.iOwe, currency)} على دفعات لتجنب ضغط السيولة."
            } else {
                "Ring-fence or stage ${formatCompact(m.iOwe, currency)} in payables so cash stays liquid during job transition."
            }
        }
        if (tips.isEmpty()) {
            tips += if (isArabic) {
                "حافظ على هدف طوارئ يغطي 6 أشهر من المصاريف الأساسية."
            } else {
                "Keep targeting a 6-month liquid emergency reserve alongside discretionary expense caps."
            }
        }
        return tips
    }
}
