package com.oryno.piggy_ledger.ui.analytics

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.ui.categoriesList
import com.oryno.piggy_ledger.ui.cleanCategoryKey
import com.oryno.piggy_ledger.ui.getCategoryAndIconForMerchant
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class InsightsPeriodMode(val labelRes: Int) {
    WEEKLY(R.string.period_weekly),
    MONTHLY(R.string.period_monthly),
    YEARLY(R.string.period_yearly)
}

object InsightsPalette {
    val ScreenBg = Color(0xFFF3F3F7)
    val CardBg = Color(0xFFFFFFFF)
    val CardBorder = Color(0xFFEBEBF0)
    val PillBg = Color(0xFFE6E6EC)
    val PrimaryText = Color(0xFF0F1115)
    val SecondaryText = Color(0xFF8A8A93)
    val CurrencyMuted = Color(0xFFA1A1AA)
    val BarTrack = Color(0xFFECECF0)
    val BarFill = Color(0xFF0B0C10)
    val BarSelected = Color(0xFFF43F5E)
    val AvgLine = Color(0xFFB4B4BE)
    val AvgBadgeBg = Color(0xFFF3F3F7)
    val TrendGreen = Color(0xFF10B981)
    val TrendRed = Color(0xFFEF4444)
    val TrendAmber = Color(0xFFF59E0B)
    val IncomeMint = Color(0xFF6AE3AE)
    val NetMutedBar = Color(0xFFD1D5DB)

    val CategoryColors = listOf(
        Color(0xFF60B59D), // Teal / Groceries
        Color(0xFFC06FF2), // Purple / Shopping
        Color(0xFFE87453), // Coral / Food
        Color(0xFF3B82F6), // Blue / Transport
        Color(0xFFF59E0B), // Amber / Utilities
        Color(0xFFEC4899), // Rose / Subscriptions
        Color(0xFF6366F1), // Indigo / Education
        Color(0xFF14B8A6), // Cyan / Travel
        Color(0xFF94A3B8)  // Slate / Other
    )
}

data class InsightsBarPoint(
    val axisLabel: String,
    val showAxisLabel: Boolean,
    val fullDateLabel: String,
    val value: Double
)

data class IncomeNetPoint(
    val label: String,
    val income: Double,
    val spent: Double,
    val isCurrent: Boolean
)

data class CategoryBreakdownItem(
    val key: String,
    val rawKey: String,
    val icon: ImageVector,
    val amount: Double,
    val percentage: Float,
    val color: Color,
    val txCount: Int
)

data class AccountSpendingItem(
    val account: Account,
    val spent: Double,
    val txCount: Int,
    val percentage: Float
)

data class InsightsPeriodWindow(
    val startMillis: Long,
    val endMillis: Long,
    val prevStartMillis: Long,
    val prevEndMillis: Long,
    val rangeLabel: String
)

fun computeInsightsWindow(
    mode: InsightsPeriodMode,
    offset: Int,
    locale: Locale = Locale.getDefault()
): InsightsPeriodWindow {
    return when (mode) {
        InsightsPeriodMode.WEEKLY -> {
            val startCal = Calendar.getInstance().apply {
                firstDayOfWeek = Calendar.SUNDAY
                set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
                add(Calendar.WEEK_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val endCal = (startCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 6)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            val prevStart = (startCal.clone() as Calendar).apply { add(Calendar.WEEK_OF_YEAR, -1) }
            val prevEnd = (endCal.clone() as Calendar).apply { add(Calendar.WEEK_OF_YEAR, -1) }

            val dayNumFmt = SimpleDateFormat("d", locale)
            val dayMonthFmt = SimpleDateFormat("d MMM", locale)
            val sameMonth = startCal.get(Calendar.MONTH) == endCal.get(Calendar.MONTH)
            val label = if (sameMonth) {
                "${dayNumFmt.format(startCal.time)} – ${dayMonthFmt.format(endCal.time)}"
            } else {
                "${dayMonthFmt.format(startCal.time)} – ${dayMonthFmt.format(endCal.time)}"
            }

            InsightsPeriodWindow(
                startMillis = startCal.timeInMillis,
                endMillis = endCal.timeInMillis,
                prevStartMillis = prevStart.timeInMillis,
                prevEndMillis = prevEnd.timeInMillis,
                rangeLabel = label
            )
        }

        InsightsPeriodMode.MONTHLY -> {
            val startCal = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, offset)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val endCal = (startCal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            val prevStart = (startCal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
            val prevEnd = (prevStart.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            val monthYearFmt = SimpleDateFormat("MMMM yyyy", locale)
            InsightsPeriodWindow(
                startMillis = startCal.timeInMillis,
                endMillis = endCal.timeInMillis,
                prevStartMillis = prevStart.timeInMillis,
                prevEndMillis = prevEnd.timeInMillis,
                rangeLabel = monthYearFmt.format(startCal.time)
            )
        }

        InsightsPeriodMode.YEARLY -> {
            val startCal = Calendar.getInstance().apply {
                add(Calendar.YEAR, offset)
                set(Calendar.MONTH, Calendar.JANUARY)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val endCal = (startCal.clone() as Calendar).apply {
                set(Calendar.MONTH, Calendar.DECEMBER)
                set(Calendar.DAY_OF_MONTH, 31)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            val prevStart = (startCal.clone() as Calendar).apply { add(Calendar.YEAR, -1) }
            val prevEnd = (endCal.clone() as Calendar).apply { add(Calendar.YEAR, -1) }
            val yearFmt = SimpleDateFormat("yyyy", locale)
            InsightsPeriodWindow(
                startMillis = startCal.timeInMillis,
                endMillis = endCal.timeInMillis,
                prevStartMillis = prevStart.timeInMillis,
                prevEndMillis = prevEnd.timeInMillis,
                rangeLabel = yearFmt.format(startCal.time)
            )
        }
    }
}

fun buildSpentBarPoints(
    expenses: List<AccountTransaction>,
    mode: InsightsPeriodMode,
    window: InsightsPeriodWindow,
    locale: Locale = Locale.getDefault()
): List<InsightsBarPoint> {
    val result = mutableListOf<InsightsBarPoint>()
    when (mode) {
        InsightsPeriodMode.WEEKLY -> {
            val shortDayFmt = SimpleDateFormat("EEEEE", locale)
            val fullDayFmt = SimpleDateFormat("EEE, d MMM", locale)
            val cursor = Calendar.getInstance().apply { timeInMillis = window.startMillis }
            for (dayIndex in 0 until 7) {
                val dayStart = (cursor.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val dayEnd = (cursor.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                val sum = expenses.filter { it.timestamp in dayStart..dayEnd }.sumOf { abs(it.amount) }
                result.add(
                    InsightsBarPoint(
                        axisLabel = shortDayFmt.format(cursor.time),
                        showAxisLabel = true,
                        fullDateLabel = fullDayFmt.format(cursor.time),
                        value = sum
                    )
                )
                cursor.add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        InsightsPeriodMode.MONTHLY -> {
            val fullDayFmt = SimpleDateFormat("d MMM", locale)
            val cursor = Calendar.getInstance().apply { timeInMillis = window.startMillis }
            val daysInMonth = cursor.getActualMaximum(Calendar.DAY_OF_MONTH)
            val labelDays = setOf(1, 8, 15, 22, 29)
            for (day in 1..daysInMonth) {
                val dayStart = (cursor.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val dayEnd = (cursor.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                val sum = expenses.filter { it.timestamp in dayStart..dayEnd }.sumOf { abs(it.amount) }
                result.add(
                    InsightsBarPoint(
                        axisLabel = day.toString(),
                        showAxisLabel = day in labelDays,
                        fullDateLabel = fullDayFmt.format(cursor.time),
                        value = sum
                    )
                )
                cursor.add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        InsightsPeriodMode.YEARLY -> {
            val shortMonthFmt = SimpleDateFormat("MMMMM", locale)
            val fullMonthFmt = SimpleDateFormat("MMM yyyy", locale)
            val cursor = Calendar.getInstance().apply { timeInMillis = window.startMillis }
            for (m in 0 until 12) {
                val monthStart = (cursor.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val monthEnd = (cursor.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                val sum = expenses.filter { it.timestamp in monthStart..monthEnd }.sumOf { abs(it.amount) }
                result.add(
                    InsightsBarPoint(
                        axisLabel = shortMonthFmt.format(cursor.time),
                        showAxisLabel = true,
                        fullDateLabel = fullMonthFmt.format(cursor.time),
                        value = sum
                    )
                )
                cursor.add(Calendar.MONTH, 1)
            }
        }
    }
    return result
}

fun buildIncomeNetSeries(
    transactions: List<AccountTransaction>,
    mode: InsightsPeriodMode,
    offset: Int,
    locale: Locale = Locale.getDefault()
): List<IncomeNetPoint> {
    val result = mutableListOf<IncomeNetPoint>()
    val slots = 6
    when (mode) {
        InsightsPeriodMode.WEEKLY -> {
            val fmt = SimpleDateFormat("d MMM", locale)
            for (i in (slots - 1) downTo 0) {
                val w = computeInsightsWindow(InsightsPeriodMode.WEEKLY, offset - i, locale)
                val slice = transactions.filter { it.timestamp in w.startMillis..w.endMillis }
                val inc = slice.filter { it.amount > 0 }.sumOf { it.amount }
                val sp = slice.filter { it.amount < 0 }.sumOf { abs(it.amount) }
                result.add(
                    IncomeNetPoint(
                        label = fmt.format(Date(w.startMillis)),
                        income = inc,
                        spent = sp,
                        isCurrent = i == 0
                    )
                )
            }
        }

        InsightsPeriodMode.MONTHLY -> {
            val fmt = SimpleDateFormat("MMM", locale)
            for (i in (slots - 1) downTo 0) {
                val w = computeInsightsWindow(InsightsPeriodMode.MONTHLY, offset - i, locale)
                val slice = transactions.filter { it.timestamp in w.startMillis..w.endMillis }
                val inc = slice.filter { it.amount > 0 }.sumOf { it.amount }
                val sp = slice.filter { it.amount < 0 }.sumOf { abs(it.amount) }
                result.add(
                    IncomeNetPoint(
                        label = fmt.format(Date(w.startMillis)),
                        income = inc,
                        spent = sp,
                        isCurrent = i == 0
                    )
                )
            }
        }

        InsightsPeriodMode.YEARLY -> {
            val fmt = SimpleDateFormat("yyyy", locale)
            for (i in (slots - 1) downTo 0) {
                val w = computeInsightsWindow(InsightsPeriodMode.YEARLY, offset - i, locale)
                val slice = transactions.filter { it.timestamp in w.startMillis..w.endMillis }
                val inc = slice.filter { it.amount > 0 }.sumOf { it.amount }
                val sp = slice.filter { it.amount < 0 }.sumOf { abs(it.amount) }
                result.add(
                    IncomeNetPoint(
                        label = fmt.format(Date(w.startMillis)),
                        income = inc,
                        spent = sp,
                        isCurrent = i == 0
                    )
                )
            }
        }
    }
    return result
}

fun buildCategoryBreakdown(expenses: List<AccountTransaction>): List<CategoryBreakdownItem> {
    if (expenses.isEmpty()) return emptyList()
    data class Acc(val rawKey: String, val icon: ImageVector, var amount: Double, var count: Int)

    val grouped = linkedMapOf<String, Acc>()
    expenses.forEach { tx ->
        val rawKey: String
        val cleanedKey: String
        val icon: ImageVector
        if (tx.merchant.contains("|")) {
            val part = tx.merchant.split("|", limit = 2)[0]
            cleanedKey = cleanCategoryKey(part).lowercase(Locale.ROOT).ifBlank { "other" }
            rawKey = part
            val matched = categoriesList.find {
                it.key.equals(part, ignoreCase = true) ||
                    it.key.equals("cat_$cleanedKey", ignoreCase = true) ||
                    cleanCategoryKey(it.key).equals(cleanedKey, ignoreCase = true)
            }
            icon = matched?.icon ?: Icons.Default.Category
        } else {
            val legacy = getCategoryAndIconForMerchant(tx.merchant)
            cleanedKey = legacy.first.lowercase(Locale.ROOT)
            rawKey = legacy.first
            icon = legacy.second
        }
        val entry = grouped.getOrPut(cleanedKey) { Acc(rawKey, icon, 0.0, 0) }
        entry.amount += abs(tx.amount)
        entry.count += 1
    }

    val total = grouped.values.sumOf { it.amount }.coerceAtLeast(0.01)
    return grouped.entries
        .sortedByDescending { it.value.amount }
        .mapIndexed { idx, (cleanedKey, acc) ->
            CategoryBreakdownItem(
                key = cleanedKey,
                rawKey = acc.rawKey,
                icon = acc.icon,
                amount = acc.amount,
                percentage = ((acc.amount / total) * 100.0).toFloat(),
                color = InsightsPalette.CategoryColors[idx % InsightsPalette.CategoryColors.size],
                txCount = acc.count
            )
        }
}
