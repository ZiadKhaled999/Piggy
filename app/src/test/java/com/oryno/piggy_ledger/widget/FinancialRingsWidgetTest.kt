package com.oryno.piggy_ledger.widget

import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountTransaction
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.data.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FinancialRingsWidgetTest {

    @Test
    fun buildFinancialRingsMetrics_formatsDateAndAggregatesGoalsAndCashflow() {
        val dec3 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 3, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val nov15 = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 15, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val accounts = listOf(
            Account(
                id = "acc_main",
                name = "Main Bank",
                type = AccountType.BANK,
                icon_color = "#10B981",
                currency = "USD",
                starting_balance = 1000.0
            ),
            Account(
                id = "acc_sys",
                name = "System Expense",
                type = AccountType.EXPENSE_SYSTEM,
                icon_color = "#000000",
                currency = "USD",
                starting_balance = 0.0,
                isSystemAccount = true
            ),
            Account(
                id = "acc_del",
                name = "Deleted",
                type = AccountType.CASH,
                icon_color = "#000000",
                currency = "USD",
                starting_balance = 0.0,
                is_deleted = true
            )
        )

        val txs = listOf(
            // Current month income & spending
            AccountTransaction(id = "t1", account_id = "acc_main", amount = 4200.0, merchant = "Salary", timestamp = dec3),
            AccountTransaction(id = "t2", account_id = "acc_main", amount = -1500.0, merchant = "Rent", timestamp = dec3 - 3600_000L),
            // Ignored: deleted tx, system account tx, and previous month tx (used only as benchmark)
            AccountTransaction(id = "t3", account_id = "acc_main", amount = -999.0, merchant = "Void", timestamp = dec3, is_deleted = true),
            AccountTransaction(id = "t4", account_id = "acc_sys", amount = 5000.0, merchant = "Sys", timestamp = dec3),
            AccountTransaction(id = "t5", account_id = "acc_main", amount = 5000.0, merchant = "PrevSalary", timestamp = nov15)
        )

        val goals = listOf(
            Goal(id = "g1", name = "Emergency Fund", targetAmount = 10_000.0),
            Goal(id = "g_del", name = "Old Goal", targetAmount = 5_000.0, is_deleted = true)
        )
        val goalTxs = listOf(
            Transaction(id = "gt1", goalId = "g1", amount = 6_500.0, note = "Saved", timestamp = dec3),
            Transaction(id = "gt2", goalId = "g_del", amount = 4_000.0, note = "Ignored", timestamp = dec3)
        )

        val snapshot = FinancialRingsWidgetData.buildFinancialRingsMetrics(
            accounts = accounts,
            transactions = txs,
            goals = goals,
            goalTransactions = goalTxs,
            currencySymbol = "$",
            nowMillis = dec3,
            locale = Locale.US,
            targetCurrency = "USD"
        )

        assertEquals("3", snapshot.dayNumber)
        assertEquals("DEC", snapshot.monthAbbrev)
        assertEquals(4200.0, snapshot.incomeAmount, 0.01)
        assertEquals(6500.0, snapshot.savingsAmount, 0.01)
        assertEquals(1500.0, snapshot.spendingAmount, 0.01)
        assertEquals(84, snapshot.incomePct)   // 4200 / 5000 = 84%
        assertEquals(65, snapshot.savingsPct)  // 6500 / 10000 = 65%
        assertEquals(36, snapshot.spendingPct) // 1500 / 4200 = 35.7% -> 36%
    }

    @Test
    fun buildFinancialRingsMetrics_fallsBackToMonthlyNetSavingsWhenNoGoalsExist() {
        val dec3 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 3, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val accounts = listOf(
            Account(
                id = "acc_main",
                name = "Wallet",
                type = AccountType.WALLET,
                icon_color = "#10B981",
                currency = "EGP",
                starting_balance = 0.0
            )
        )
        val txs = listOf(
            AccountTransaction(id = "t1", account_id = "acc_main", amount = 10_000.0, merchant = "Income", timestamp = dec3),
            AccountTransaction(id = "t2", account_id = "acc_main", amount = -2_500.0, merchant = "Food", timestamp = dec3)
        )

        val snapshot = FinancialRingsWidgetData.buildFinancialRingsMetrics(
            accounts = accounts,
            transactions = txs,
            goals = emptyList(),
            goalTransactions = emptyList(),
            currencySymbol = "EGP",
            nowMillis = dec3,
            locale = Locale.US
        )

        assertEquals(7500.0, snapshot.savingsAmount, 0.01)
        assertEquals(75, snapshot.savingsPct)
        assertEquals(25, snapshot.spendingPct)
        assertEquals(100, snapshot.incomePct)
    }

    @Test
    fun renderer_producesCrispLtrAndRtlBitmapsWithinBinderByteBudget() {
        val ltrSnapshot = FinancialRingsSnapshot(
            dayNumber = "3",
            monthAbbrev = "DEC",
            incomeAmount = 12_500.0,
            savingsAmount = 8_400.0,
            spendingAmount = 5_300.0,
            incomePct = 84,
            savingsPct = 67,
            spendingPct = 42,
            currencySymbol = "$",
            isPrivacyMode = false,
            incomeLabel = "Income",
            savingsLabel = "Savings",
            spendingLabel = "Spending",
            isRtl = false
        )

        val ltrBmp = FinancialRingsWidgetRenderer.render(
            snapshot = ltrSnapshot,
            widthPx = 984,
            heightPx = 456,
            density = 3f,
            maxBitmapBytes = 350_000L
        )
        assertTrue(ltrBmp.allocationByteCount <= 360_000)
        assertTrue(ltrBmp.width > ltrBmp.height)
        assertEquals(android.graphics.Bitmap.Config.ARGB_8888, ltrBmp.config)
        assertTrue(ltrBmp.width in 120..984)

        // Test compact RTL rendering with Arabic labels & currency
        val rtlSnapshot = ltrSnapshot.copy(
            monthAbbrev = "ديس",
            currencySymbol = "ج.م",
            incomeLabel = "الدخل",
            savingsLabel = "الادخار",
            spendingLabel = "الإنفاق",
            isRtl = true
        )
        val rtlBmp = FinancialRingsWidgetRenderer.render(
            snapshot = rtlSnapshot,
            widthPx = 440,
            heightPx = 208,
            density = 2f,
            maxBitmapBytes = 200_000L
        )
        assertTrue(rtlBmp.allocationByteCount <= 210_000)
        assertTrue(rtlBmp.width > 120)

        // Test privacy mode + 0% edge case
        val privacyBmp = FinancialRingsWidgetRenderer.render(
            snapshot = ltrSnapshot.copy(
                incomePct = 0,
                savingsPct = 0,
                spendingPct = 100,
                isPrivacyMode = true
            ),
            widthPx = 300,
            heightPx = 150,
            density = 1.5f,
            maxBitmapBytes = 350_000L
        )
        assertEquals(300, privacyBmp.width)
        assertEquals(150, privacyBmp.height)
    }

    @Test
    fun visibleArcSpan_keepsAllTipPositionsInsideCardBoundsInLtrAndRtlAcrossSizes() {
        val sizes = listOf(
            328f to 152f, // Standard 4x2
            180f to 90f,  // Minimum compact resize
            520f to 180f, // Wide horizontal resize
            220f to 300f  // Tall vertical resize
        )
        for (isRtl in listOf(false, true)) {
            for ((wf, hf) in sizes) {
                val unit = minOf(hf, (wf * 0.50f) / 1.02f)
                val rWhite = unit * 0.255f
                val strokeW = unit * 0.112f
                val ringGap = unit * 0.022f
                val rInner = rWhite + unit * 0.032f + strokeW * 0.5f
                val rMiddle = rInner + strokeW + ringGap
                val rOuter = rMiddle + strokeW + ringGap
                val cx = if (isRtl) unit * 0.305f else wf - unit * 0.305f
                val cy = hf - unit * 0.225f
                val cornerRadius = minOf(wf, hf) * 0.165f
                val capRadius = strokeW * 0.5f

                for (r in listOf(rInner, rMiddle, rOuter)) {
                    val span = FinancialRingsWidgetRenderer.computeVisibleArcSpan(
                        cx = cx,
                        cy = cy,
                        radius = r,
                        strokeW = strokeW,
                        cardWidth = wf,
                        cardHeight = hf,
                        cornerRadius = cornerRadius,
                        isRtl = isRtl
                    )
                    assertTrue(
                        "Expected visible sweep >= 80 deg for r=$r size=${wf}x$hf rtl=$isRtl, got ${span.sweepAngleDeg}",
                        kotlin.math.abs(span.sweepAngleDeg) >= 80f
                    )
                    for (pct in listOf(0, 50, 90, 100)) {
                        val angle = span.startAngleDeg + span.sweepAngleDeg * (pct / 100f)
                        val rad = Math.toRadians(angle.toDouble())
                        val tipX = cx + r * kotlin.math.cos(rad).toFloat()
                        val tipY = cy + r * kotlin.math.sin(rad).toFloat()
                        assertTrue(
                            "Tip X=$tipX out of bounds [$capRadius, ${wf - capRadius}] at pct=$pct size=${wf}x$hf rtl=$isRtl",
                            tipX >= capRadius && tipX <= wf - capRadius
                        )
                        assertTrue(
                            "Tip Y=$tipY out of bounds [$capRadius, ${hf - capRadius}] at pct=$pct size=${wf}x$hf rtl=$isRtl",
                            tipY >= capRadius && tipY <= hf - capRadius
                        )
                    }
                }
            }
        }
    }

    @Test
    fun renderer_formatsNumbersWithoutCurrencyLettersAcrossTallAndLargeValues() {
        val formatted = WidgetUtils.formatWidgetNumber(1_250_840.0)
        assertEquals("1,250,840", formatted)
        assertTrue(formatted.none { it.isLetter() || it == '$' || it == '€' || it == '£' })

        val snapshot = FinancialRingsSnapshot(
            dayNumber = "5",
            monthAbbrev = "DEC",
            incomeAmount = 12_450_800.0,
            savingsAmount = 345_000.0,
            spendingAmount = 9_250.0,
            incomePct = 90,
            savingsPct = 50,
            spendingPct = 30,
            currencySymbol = "EGP",
            isPrivacyMode = false,
            incomeLabel = "Income",
            savingsLabel = "Savings",
            spendingLabel = "Spending",
            isRtl = false
        )

        val tallBmp = FinancialRingsWidgetRenderer.render(
            snapshot = snapshot,
            widthPx = 440,
            heightPx = 600,
            density = 2f,
            maxBitmapBytes = 350_000L
        )
        assertTrue(tallBmp.height > tallBmp.width)
        assertTrue(tallBmp.allocationByteCount <= 360_000)

        val smallBmp = FinancialRingsWidgetRenderer.render(
            snapshot = snapshot,
            widthPx = 360,
            heightPx = 180,
            density = 2f,
            maxBitmapBytes = 350_000L
        )
        assertEquals(360, smallBmp.width)
        assertEquals(180, smallBmp.height)
    }
}
