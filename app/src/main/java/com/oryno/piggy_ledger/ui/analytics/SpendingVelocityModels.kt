package com.oryno.piggy_ledger.ui.analytics

import com.oryno.piggy_ledger.data.AccountTransaction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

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
    val periodRangeLabel: String
)

fun computeLitRows(cumulativeValue: Double, maxScaleValue: Double, rows: Int): Int {
    if (rows <= 0 || maxScaleValue <= 0.0 || cumulativeValue <= 0.0) return 0
    val normalized = (cumulativeValue / maxScaleValue).coerceIn(0.0, 1.0)
    return (normalized * rows.toDouble()).roundToInt().coerceIn(0, rows)
}

fun buildSpendingVelocityMatrixData(
    expenses: List<AccountTransaction>,
    mode: InsightsPeriodMode,
    offset: Int,
    nowMillis: Long = System.currentTimeMillis(),
    locale: Locale = Locale.getDefault()
): SpendingVelocityMatrixData {
    val window = computeInsightsWindow(mode, offset, locale)

    val currExpenses = expenses.filter { it.amount < 0 && it.timestamp in window.startMillis..window.endMillis }
    val prevExpenses = expenses.filter { it.amount < 0 && it.timestamp in window.prevStartMillis..window.prevEndMillis }

    val cols: Int
    val currBucketSums: DoubleArray
    val prevBucketSums: DoubleArray
    val activeCutoff: Int
    val activePrefix: String
    val benchPrefix: String

    when (mode) {
        InsightsPeriodMode.WEEKLY -> {
            cols = 21 // 7 days * 3 eight-hour buckets so pixel cells render crisp & proportional
            currBucketSums = DoubleArray(cols)
            prevBucketSums = DoubleArray(cols)

            val currSpan = (window.endMillis - window.startMillis + 1L).coerceAtLeast(1L)
            currExpenses.forEach { tx ->
                val rel = (tx.timestamp - window.startMillis).toDouble() / currSpan.toDouble()
                val idx = (rel * cols).toInt().coerceIn(0, cols - 1)
                currBucketSums[idx] += abs(tx.amount)
            }

            val prevSpan = (window.prevEndMillis - window.prevStartMillis + 1L).coerceAtLeast(1L)
            prevExpenses.forEach { tx ->
                val rel = (tx.timestamp - window.prevStartMillis).toDouble() / prevSpan.toDouble()
                val idx = (rel * cols).toInt().coerceIn(0, cols - 1)
                prevBucketSums[idx] += abs(tx.amount)
            }

            activeCutoff = if (offset == 0 && nowMillis in window.startMillis..window.endMillis) {
                val rel = (nowMillis - window.startMillis).toDouble() / currSpan.toDouble()
                (rel * cols).toInt().coerceIn(0, cols - 1)
            } else {
                cols - 1
            }

            val fmt = SimpleDateFormat("d MMM", locale)
            activePrefix = fmt.format(Date(window.startMillis))
            benchPrefix = fmt.format(Date(window.prevStartMillis))
        }

        InsightsPeriodMode.MONTHLY -> {
            cols = 21 // 21 even cumulative time buckets across the month (matching 20-21 col pixel chart)
            currBucketSums = DoubleArray(cols)
            prevBucketSums = DoubleArray(cols)

            val currSpan = (window.endMillis - window.startMillis + 1L).coerceAtLeast(1L)
            currExpenses.forEach { tx ->
                val rel = (tx.timestamp - window.startMillis).toDouble() / currSpan.toDouble()
                val idx = (rel * cols).toInt().coerceIn(0, cols - 1)
                currBucketSums[idx] += abs(tx.amount)
            }

            val prevSpan = (window.prevEndMillis - window.prevStartMillis + 1L).coerceAtLeast(1L)
            prevExpenses.forEach { tx ->
                val rel = (tx.timestamp - window.prevStartMillis).toDouble() / prevSpan.toDouble()
                val idx = (rel * cols).toInt().coerceIn(0, cols - 1)
                prevBucketSums[idx] += abs(tx.amount)
            }

            activeCutoff = if (offset == 0 && nowMillis in window.startMillis..window.endMillis) {
                val rel = (nowMillis - window.startMillis).toDouble() / currSpan.toDouble()
                (rel * cols).toInt().coerceIn(0, cols - 1)
            } else {
                cols - 1
            }

            val fmt = SimpleDateFormat("MMM", locale)
            activePrefix = fmt.format(Date(window.startMillis))
            benchPrefix = fmt.format(Date(window.prevStartMillis))
        }

        InsightsPeriodMode.YEARLY -> {
            cols = 24 // 12 months * 2 half-month buckets
            currBucketSums = DoubleArray(cols)
            prevBucketSums = DoubleArray(cols)

            currExpenses.forEach { tx ->
                val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                val m = cal.get(Calendar.MONTH).coerceIn(0, 11)
                val half = if (cal.get(Calendar.DAY_OF_MONTH) <= 15) 0 else 1
                currBucketSums[(m * 2 + half).coerceIn(0, cols - 1)] += abs(tx.amount)
            }
            prevExpenses.forEach { tx ->
                val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                val m = cal.get(Calendar.MONTH).coerceIn(0, 11)
                val half = if (cal.get(Calendar.DAY_OF_MONTH) <= 15) 0 else 1
                prevBucketSums[(m * 2 + half).coerceIn(0, cols - 1)] += abs(tx.amount)
            }

            val todayCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
            activeCutoff = if (offset == 0 && nowMillis in window.startMillis..window.endMillis) {
                val m = todayCal.get(Calendar.MONTH).coerceIn(0, 11)
                val half = if (todayCal.get(Calendar.DAY_OF_MONTH) <= 15) 0 else 1
                (m * 2 + half).coerceIn(0, cols - 1)
            } else {
                cols - 1
            }

            val fmt = SimpleDateFormat("yyyy", locale)
            activePrefix = fmt.format(Date(window.startMillis))
            benchPrefix = fmt.format(Date(window.prevStartMillis))
        }
    }

    val activeCumulative = MutableList(cols) { 0.0 }
    val benchmarkCumulative = MutableList(cols) { 0.0 }

    var runningCurr = 0.0
    var runningPrev = 0.0
    for (i in 0 until cols) {
        if (i <= activeCutoff) {
            runningCurr += currBucketSums[i]
        }
        activeCumulative[i] = runningCurr

        runningPrev += prevBucketSums[i]
        benchmarkCumulative[i] = runningPrev
    }

    val activeSoFar = activeCumulative[activeCutoff]
    val benchAtCutoff = benchmarkCumulative[activeCutoff]
    val benchTotal = benchmarkCumulative.lastOrNull() ?: 0.0
    val maxScale = max(activeSoFar, benchTotal).let { if (it <= 0.0) 100.0 else it * 1.04 }
    val isOngoing = offset == 0 && nowMillis in window.startMillis..window.endMillis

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
        periodRangeLabel = window.rangeLabel
    )
}
