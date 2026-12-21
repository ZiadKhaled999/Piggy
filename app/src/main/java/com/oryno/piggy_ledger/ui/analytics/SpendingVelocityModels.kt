package com.oryno.piggy_ledger.ui.analytics

import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.AccountTransaction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class VelocityBenchmarkMode {
    PRIOR_PERIOD,
    THREE_PERIOD_AVG,
    BUDGET_PACE,
    NONE
}

data class SpendingVelocityMatrixData(
    val periodMode: InsightsPeriodMode,
    val columnsCount: Int,
    val rowsCount: Int = 30,
    val activeCumulativeSeries: List<Double>,
    val benchmarkCumulativeSeries: List<Double>,
    val activeCutoffIndex: Int,
    val maxScaleValue: Double,
    val activeLabelPrefix: String,
    val benchmarkLabelPrefix: String,
    val activeTotalSoFar: Double,
    val benchmarkTotalAtCutoff: Double,
    val benchmarkFullTotal: Double,
    val headlineAmount: Double,
    val isCurrentOngoingPeriod: Boolean,
    val periodRangeLabel: String,
    val benchmarkMode: VelocityBenchmarkMode = VelocityBenchmarkMode.PRIOR_PERIOD,
    val dailyBurnRate: Double = 0.0,
    val projectedTotal: Double = 0.0,
    val bucketLabels: List<String> = emptyList(),
    val bucketSpends: List<Double> = emptyList(),
    val bucketDateRanges: List<String> = emptyList()
)

fun computeLitRows(cumulativeValue: Double, maxScaleValue: Double, rows: Int): Int {
    if (rows <= 0 || maxScaleValue <= 0.0 || cumulativeValue <= 0.0) return 0
    val normalized = (cumulativeValue / maxScaleValue).coerceIn(0.0, 1.0)
    return (normalized * rows.toDouble()).roundToInt().coerceIn(0, rows)
}

fun isTransferOrExcludedTx(tx: AccountTransaction): Boolean {
    val m = tx.merchant.lowercase(Locale.ROOT)
    if (m.startsWith("transfer") || m.contains("transfer|") || m.contains("تحويل") || m.contains("سداد بطاقة") || m.contains("credit card payment") || m.contains("loan_sync")) return true
    if (tx.source.equals("TRANSFER", ignoreCase = true)) return true
    return false
}

internal fun scaleMonthlyBudgetForPeriod(monthlyBudget: Double, mode: InsightsPeriodMode): Double {
    if (monthlyBudget <= 0.0) return 0.0
    return when (mode) {
        InsightsPeriodMode.WEEKLY -> monthlyBudget * (7.0 / 30.0)
        InsightsPeriodMode.MONTHLY -> monthlyBudget
        InsightsPeriodMode.YEARLY -> monthlyBudget * 12.0
    }
}

fun buildSpendingVelocityMatrixData(
    expenses: List<AccountTransaction>,
    mode: InsightsPeriodMode,
    offset: Int,
    nowMillis: Long = System.currentTimeMillis(),
    locale: Locale = Locale.getDefault(),
    benchmarkMode: VelocityBenchmarkMode = VelocityBenchmarkMode.PRIOR_PERIOD,
    monthlyBudget: Double = 0.0,
    allHistoricalExpenses: List<AccountTransaction> = expenses,
    excludeTransfers: Boolean = true
): SpendingVelocityMatrixData {
    val window = computeInsightsWindow(mode, offset, locale)

    val filteredExpenses = if (excludeTransfers) {
        expenses.filter { !isTransferOrExcludedTx(it) }
    } else {
        expenses
    }
    val filteredAllHistorical = if (excludeTransfers) {
        allHistoricalExpenses.filter { !isTransferOrExcludedTx(it) }
    } else {
        allHistoricalExpenses
    }

    val currExpenses = filteredExpenses.filter { it.amount < 0 && it.timestamp in window.startMillis..window.endMillis }

    val cols: Int
    val currBucketSums: DoubleArray
    val prevBucketSums: DoubleArray
    val activeCutoff: Int
    val activePrefix: String
    val benchPrefix: String
    val bucketLabels = mutableListOf<String>()
    val bucketDateRanges = mutableListOf<String>()

    when (mode) {
        InsightsPeriodMode.WEEKLY -> {
            cols = 21 // 7 days * 3 eight-hour buckets
            currBucketSums = DoubleArray(cols)
            prevBucketSums = DoubleArray(cols)

            val currSpan = (window.endMillis - window.startMillis + 1L).coerceAtLeast(1L)
            currExpenses.forEach { tx ->
                val rel = (tx.timestamp - window.startMillis).toDouble() / currSpan.toDouble()
                val idx = (rel * cols).toInt().coerceIn(0, cols - 1)
                currBucketSums[idx] += abs(tx.amount)
            }

            activeCutoff = if (offset == 0 && nowMillis in window.startMillis..window.endMillis) {
                val rel = (nowMillis - window.startMillis).toDouble() / currSpan.toDouble()
                (rel * cols).toInt().coerceIn(0, cols - 1)
            } else {
                cols - 1
            }

            val dayFmt = SimpleDateFormat("EEE", locale)
            val fullDateFmt = SimpleDateFormat("d MMM", locale)
            val bucketMs = currSpan / cols
            for (i in 0 until cols) {
                val bStart = window.startMillis + (i * bucketMs)
                val dayName = dayFmt.format(Date(bStart))
                val subIdx = (i % 3) + 1
                bucketLabels.add("$dayName $subIdx/3")
                bucketDateRanges.add(fullDateFmt.format(Date(bStart)))
            }

            val fmt = SimpleDateFormat("d MMM", locale)
            activePrefix = fmt.format(Date(window.startMillis))
            benchPrefix = fmt.format(Date(window.prevStartMillis))
        }

        InsightsPeriodMode.MONTHLY -> {
            val cal = Calendar.getInstance(locale).apply { timeInMillis = window.startMillis }
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            cols = daysInMonth // Exactly matches calendar days in this specific month (28..31)
            currBucketSums = DoubleArray(cols)
            prevBucketSums = DoubleArray(cols)

            val monthFmt = SimpleDateFormat("MMM", locale)
            val dayNumberFmt = SimpleDateFormat("d MMM", locale)

            currExpenses.forEach { tx ->
                val txCal = Calendar.getInstance(locale).apply { timeInMillis = tx.timestamp }
                val dayOfMonth = txCal.get(Calendar.DAY_OF_MONTH) - 1 // 0-indexed
                val idx = dayOfMonth.coerceIn(0, cols - 1)
                currBucketSums[idx] += abs(tx.amount)
            }

            val todayCal = Calendar.getInstance(locale).apply { timeInMillis = nowMillis }
            activeCutoff = if (offset == 0 && nowMillis in window.startMillis..window.endMillis) {
                (todayCal.get(Calendar.DAY_OF_MONTH) - 1).coerceIn(0, cols - 1)
            } else {
                cols - 1
            }

            val dayCal = Calendar.getInstance(locale).apply { timeInMillis = window.startMillis }
            for (i in 0 until cols) {
                dayCal.set(Calendar.DAY_OF_MONTH, i + 1)
                bucketLabels.add("${i + 1}")
                bucketDateRanges.add(dayNumberFmt.format(dayCal.time))
            }

            activePrefix = monthFmt.format(Date(window.startMillis))
            benchPrefix = monthFmt.format(Date(window.prevStartMillis))
        }

        InsightsPeriodMode.YEARLY -> {
            cols = 24 // 12 months * 2 half-month buckets
            currBucketSums = DoubleArray(cols)
            prevBucketSums = DoubleArray(cols)

            currExpenses.forEach { tx ->
                val cal = Calendar.getInstance(locale).apply { timeInMillis = tx.timestamp }
                val m = cal.get(Calendar.MONTH).coerceIn(0, 11)
                val half = if (cal.get(Calendar.DAY_OF_MONTH) <= 15) 0 else 1
                currBucketSums[(m * 2 + half).coerceIn(0, cols - 1)] += abs(tx.amount)
            }

            val todayCal = Calendar.getInstance(locale).apply { timeInMillis = nowMillis }
            activeCutoff = if (offset == 0 && nowMillis in window.startMillis..window.endMillis) {
                val m = todayCal.get(Calendar.MONTH).coerceIn(0, 11)
                val half = if (todayCal.get(Calendar.DAY_OF_MONTH) <= 15) 0 else 1
                (m * 2 + half).coerceIn(0, cols - 1)
            } else {
                cols - 1
            }

            val monthNameFmt = SimpleDateFormat("MMM", locale)
            val monthCal = Calendar.getInstance(locale).apply { timeInMillis = window.startMillis }
            for (i in 0 until cols) {
                val m = i / 2
                val half = (i % 2) + 1
                monthCal.set(Calendar.MONTH, m)
                val mName = monthNameFmt.format(monthCal.time)
                bucketLabels.add("$mName H$half")
                bucketDateRanges.add("$mName ${if (half == 1) "1-15" else "16-end"}")
            }

            val fmt = SimpleDateFormat("yyyy", locale)
            activePrefix = fmt.format(Date(window.startMillis))
            benchPrefix = fmt.format(Date(window.prevStartMillis))
        }
    }

    // Benchmark Cumulative Series Construction
    val benchmarkCumulative = MutableList(cols) { 0.0 }

    when (benchmarkMode) {
        VelocityBenchmarkMode.NONE -> {
            // All zeros
        }

        VelocityBenchmarkMode.BUDGET_PACE -> {
            val budget = if (monthlyBudget > 0.0) {
                scaleMonthlyBudgetForPeriod(monthlyBudget, mode)
            } else {
                // If no budget set, fall back to prior period total
                val prevWindow = computeInsightsWindow(mode, offset - 1, locale)
                filteredAllHistorical
                    .filter { it.amount < 0 && it.timestamp in prevWindow.startMillis..prevWindow.endMillis }
                    .sumOf { abs(it.amount) }
            }
            if (budget > 0.0) {
                for (i in 0 until cols) {
                    benchmarkCumulative[i] = budget * ((i + 1).toDouble() / cols.toDouble())
                }
            }
        }

        VelocityBenchmarkMode.THREE_PERIOD_AVG -> {
            // Average over the 3 prior periods (offset - 1, offset - 2, offset - 3)
            val priorSeriesList = mutableListOf<DoubleArray>()
            for (p in 1..3) {
                val pWindow = computeInsightsWindow(mode, offset - p, locale)
                val pExpenses = filteredAllHistorical.filter { it.amount < 0 && it.timestamp in pWindow.startMillis..pWindow.endMillis }
                if (pExpenses.isNotEmpty()) {
                    val pBuckets = DoubleArray(cols)
                    val pSpan = (pWindow.endMillis - pWindow.startMillis + 1L).coerceAtLeast(1L)
                    pExpenses.forEach { tx ->
                        val rel = (tx.timestamp - pWindow.startMillis).toDouble() / pSpan.toDouble()
                        val idx = (rel * cols).toInt().coerceIn(0, cols - 1)
                        pBuckets[idx] += abs(tx.amount)
                    }
                    priorSeriesList.add(pBuckets)
                }
            }

            if (priorSeriesList.isNotEmpty()) {
                var running = 0.0
                for (i in 0 until cols) {
                    val avgInBucket = priorSeriesList.sumOf { it[i] } / priorSeriesList.size.toDouble()
                    running += avgInBucket
                    benchmarkCumulative[i] = running
                }
            } else {
                // Fallback to single prior period
                val prevWindow = computeInsightsWindow(mode, offset - 1, locale)
                val prevExpenses = filteredAllHistorical.filter { it.amount < 0 && it.timestamp in prevWindow.startMillis..prevWindow.endMillis }
                val prevSpan = (prevWindow.endMillis - prevWindow.startMillis + 1L).coerceAtLeast(1L)
                prevExpenses.forEach { tx ->
                    val rel = (tx.timestamp - prevWindow.startMillis).toDouble() / prevSpan.toDouble()
                    val idx = (rel * cols).toInt().coerceIn(0, cols - 1)
                    prevBucketSums[idx] += abs(tx.amount)
                }
                var running = 0.0
                for (i in 0 until cols) {
                    running += prevBucketSums[i]
                    benchmarkCumulative[i] = running
                }
            }
        }

        VelocityBenchmarkMode.PRIOR_PERIOD -> {
            val prevExpenses = filteredAllHistorical.filter { it.amount < 0 && it.timestamp in window.prevStartMillis..window.prevEndMillis }
            val prevSpan = (window.prevEndMillis - window.prevStartMillis + 1L).coerceAtLeast(1L)
            prevExpenses.forEach { tx ->
                val rel = (tx.timestamp - window.prevStartMillis).toDouble() / prevSpan.toDouble()
                val idx = (rel * cols).toInt().coerceIn(0, cols - 1)
                prevBucketSums[idx] += abs(tx.amount)
            }
            var running = 0.0
            for (i in 0 until cols) {
                running += prevBucketSums[i]
                benchmarkCumulative[i] = running
            }
        }
    }

    val activeCumulative = MutableList(cols) { 0.0 }
    var runningCurr = 0.0
    for (i in 0 until cols) {
        if (i <= activeCutoff) {
            runningCurr += currBucketSums[i]
        }
        activeCumulative[i] = runningCurr
    }

    val activeSoFar = if (activeCutoff in 0 until cols) activeCumulative[activeCutoff] else 0.0

    // Time-normalized Cutoff Interpolation for Benchmark Pace
    val isOngoing = offset == 0 && nowMillis in window.startMillis..window.endMillis
    val benchAtCutoff = if (isOngoing && activeCutoff in 0 until cols && benchmarkMode != VelocityBenchmarkMode.NONE) {
        val currSpan = (window.endMillis - window.startMillis + 1L).coerceAtLeast(1L)
        val bucketSpan = currSpan.toDouble() / cols.toDouble()
        val bucketStart = window.startMillis + (activeCutoff * bucketSpan)
        val bucketProgress = ((nowMillis - bucketStart) / bucketSpan).coerceIn(0.0, 1.0)

        val prevCumulative = if (activeCutoff > 0) benchmarkCumulative[activeCutoff - 1] else 0.0
        val inBucket = (benchmarkCumulative[activeCutoff] - prevCumulative).coerceAtLeast(0.0)
        prevCumulative + (inBucket * bucketProgress)
    } else {
        if (activeCutoff in 0 until cols) benchmarkCumulative[activeCutoff] else 0.0
    }

    val benchTotal = benchmarkCumulative.lastOrNull() ?: 0.0
    val maxScale = max(activeSoFar, max(benchTotal, benchAtCutoff)).let { if (it <= 0.0) 100.0 else it * 1.04 }

    // Daily Burn & Projection
    val daysElapsed = when (mode) {
        InsightsPeriodMode.MONTHLY -> (activeCutoff + 1).coerceAtLeast(1)
        InsightsPeriodMode.WEEKLY -> maxOf(1, ((activeCutoff + 1) / 3))
        InsightsPeriodMode.YEARLY -> maxOf(1, (activeCutoff + 1) * 15)
    }
    val dailyBurn = if (daysElapsed > 0) activeSoFar / daysElapsed else 0.0
    val totalPeriodDays = when (mode) {
        InsightsPeriodMode.MONTHLY -> cols
        InsightsPeriodMode.WEEKLY -> 7
        InsightsPeriodMode.YEARLY -> 365
    }
    val projectedTotal = if (isOngoing) dailyBurn * totalPeriodDays else activeSoFar

    return SpendingVelocityMatrixData(
        periodMode = mode,
        columnsCount = cols,
        rowsCount = 30,
        activeCumulativeSeries = activeCumulative,
        benchmarkCumulativeSeries = benchmarkCumulative,
        activeCutoffIndex = activeCutoff,
        maxScaleValue = maxScale,
        activeLabelPrefix = activePrefix,
        benchmarkLabelPrefix = benchPrefix,
        activeTotalSoFar = activeSoFar,
        benchmarkTotalAtCutoff = benchAtCutoff,
        benchmarkFullTotal = benchTotal,
        headlineAmount = activeSoFar,
        isCurrentOngoingPeriod = isOngoing,
        periodRangeLabel = window.rangeLabel,
        benchmarkMode = benchmarkMode,
        dailyBurnRate = dailyBurn,
        projectedTotal = projectedTotal,
        bucketLabels = bucketLabels,
        bucketSpends = currBucketSums.toList(),
        bucketDateRanges = bucketDateRanges
    )
}

fun dailyVelocityQuoteResId(
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault()
): Int {
    val quotes = listOf(
        R.string.ai_quote_1,
        R.string.ai_quote_2,
        R.string.ai_quote_3
    )
    val localEpochDays = (nowMillis + timeZone.getOffset(nowMillis)) / 86_400_000L
    val count = quotes.size.toLong()
    val index = (((localEpochDays % count) + count) % count).toInt()
    return quotes[index]
}
