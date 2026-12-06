package com.oryno.piggy_ledger.ui

import com.oryno.piggy_ledger.ai.SovereignAiResponse
import com.oryno.piggy_ledger.ai.UiBlock
import com.oryno.piggy_ledger.data.AccountTransaction
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AccountsMonthlyComparisonAndAiBlocksTest {

    private val aiJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        classDiscriminator = "type"
        encodeDefaults = true
        @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
        explicitNulls = false
    }

    private fun calMillis(year: Int, month: Int, day: Int, hour: Int = 12): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun computePreviousMonthRange_handlesMidYearAndJanuaryRollover() {
        // Selected: December 2026 -> Previous: November 2026 [Nov 1 00:00:00.000, Dec 1 00:00:00.000)
        val (novStart, decStart) = computePreviousMonthRange(selectedYear = 2026, selectedMonth = Calendar.DECEMBER)
        val expectedNovStart = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val expectedDecStart = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expectedNovStart, novStart)
        assertEquals(expectedDecStart, decStart)

        // Selected: January 2026 -> Previous: December 2025 [Dec 1 2025, Jan 1 2026)
        val (prevDecStart, janStart) = computePreviousMonthRange(selectedYear = 2026, selectedMonth = Calendar.JANUARY)
        val expectedPrevDecStart = Calendar.getInstance().apply {
            set(2025, Calendar.DECEMBER, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val expectedJanStart = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(expectedPrevDecStart, prevDecStart)
        assertEquals(expectedJanStart, janStart)
    }

    @Test
    fun computeSpentInRange_excludesOlderMonthsDeletedIncomeAndExcludedAccounts() {
        val (novStart, decStart) = computePreviousMonthRange(selectedYear = 2026, selectedMonth = Calendar.DECEMBER)

        val txs = listOf(
            // Included: November expense on acc-1
            AccountTransaction(id = "t1", account_id = "acc-1", amount = -450.0, merchant = "Groceries", timestamp = calMillis(2026, Calendar.NOVEMBER, 10)),
            // Included: November expense on acc-2
            AccountTransaction(id = "t2", account_id = "acc-2", amount = -150.0, merchant = "Coffee", timestamp = calMillis(2026, Calendar.NOVEMBER, 22)),
            // Excluded: October (older month must NOT inflate comparison!)
            AccountTransaction(id = "t3", account_id = "acc-1", amount = -5000.0, merchant = "Rent Oct", timestamp = calMillis(2026, Calendar.OCTOBER, 15)),
            // Excluded: August (older month)
            AccountTransaction(id = "t4", account_id = "acc-1", amount = -9000.0, merchant = "Trip Aug", timestamp = calMillis(2026, Calendar.AUGUST, 5)),
            // Excluded: December (selected month, not last month)
            AccountTransaction(id = "t5", account_id = "acc-1", amount = -300.0, merchant = "Dec spend", timestamp = calMillis(2026, Calendar.DECEMBER, 2)),
            // Excluded: Income in November
            AccountTransaction(id = "t6", account_id = "acc-1", amount = 8000.0, merchant = "Salary", timestamp = calMillis(2026, Calendar.NOVEMBER, 1)),
            // Excluded: Deleted expense in November
            AccountTransaction(id = "t7", account_id = "acc-1", amount = -700.0, merchant = "Deleted", timestamp = calMillis(2026, Calendar.NOVEMBER, 12), is_deleted = true),
            // Excluded when acc-excluded is filtered out in ALL view
            AccountTransaction(id = "t8", account_id = "acc-excluded", amount = -999.0, merchant = "Hidden", timestamp = calMillis(2026, Calendar.NOVEMBER, 15))
        )

        val allAccountsSpentNov = computeSpentInRange(
            transactions = txs,
            selectedAccountId = null,
            excludedAccountIds = setOf("acc-excluded"),
            rangeStart = novStart,
            rangeEnd = decStart
        )
        assertEquals(600.0, allAccountsSpentNov, 0.01)

        val singleAccountSpentNov = computeSpentInRange(
            transactions = txs,
            selectedAccountId = "acc-1",
            excludedAccountIds = setOf("acc-excluded"),
            rangeStart = novStart,
            rangeEnd = decStart
        )
        assertEquals(450.0, singleAccountSpentNov, 0.01)
    }

    @Test
    fun sovereignAiResponse_roundTripsTransactionsTableAndLoanContactsBlocks() {
        val original = SovereignAiResponse(
            archetypeRationale = "Here is your spending summary and active balances.",
            currentArchetype = "ANALYST",
            uiBlocks = listOf(
                UiBlock.TransactionsTableBlock(
                    title = "Transaction Breakdown",
                    headers = listOf("Amount", "Account", "Category", "Date"),
                    rows = listOf(
                        UiBlock.TransactionsTableBlock.TransactionRowItem(
                            amount = "-250 EGP",
                            account = "CIB Wallet",
                            category = "Food · Dinner",
                            date = "Dec 04, 2026",
                            isExpense = true
                        ),
                        UiBlock.TransactionsTableBlock.TransactionRowItem(
                            amount = "+5,000 EGP",
                            account = "Bank",
                            category = "Salary",
                            date = "Dec 01, 2026",
                            isExpense = false
                        )
                    )
                ),
                UiBlock.LoanContactsBlock(
                    title = "Loans & Balances",
                    initialFilter = "I_OWE",
                    contacts = listOf(
                        UiBlock.LoanContactsBlock.LoanContactItem(
                            name = "Omar",
                            direction = "I_OWE",
                            remainingAmount = "1,200 EGP",
                            principalAmount = "1,500 EGP",
                            currency = "EGP",
                            logsCount = 2,
                            allPaid = false,
                            entries = listOf(
                                UiBlock.LoanContactsBlock.LoanEntryDetail(
                                    principal = "1,500 EGP",
                                    paid = "300 EGP",
                                    remaining = "1,200 EGP",
                                    dateLabel = "Dec 15, 2026",
                                    note = "Laptop split",
                                    isOwedToMe = false,
                                    isPaidOff = false
                                )
                            )
                        )
                    )
                )
            )
        )

        val encoded = aiJson.encodeToString(original)
        val decoded = aiJson.decodeFromString<SovereignAiResponse>(encoded)

        assertEquals(2, decoded.uiBlocks.size)
        val table = decoded.uiBlocks[0] as UiBlock.TransactionsTableBlock
        assertEquals("Transaction Breakdown", table.title)
        assertEquals(2, table.rows.size)
        assertEquals("-250 EGP", table.rows[0].amount)
        assertTrue(table.rows[0].isExpense)

        val loans = decoded.uiBlocks[1] as UiBlock.LoanContactsBlock
        assertEquals("I_OWE", loans.initialFilter)
        assertEquals(1, loans.contacts.size)
        assertEquals("Omar", loans.contacts[0].name)
        assertEquals(1, loans.contacts[0].entries.size)
    }

    @Test
    fun parseMarkdownBlocks_extractsSwipeableTableColumnsAndRows() {
        val md = """
            Your spending pace decreased by 12% this week.

            | Amount | Account | Category | Date |
            | --- | --- | --- | --- |
            | -120 EGP | Cash | Coffee | Dec 05, 2026 |
            | -850 EGP | Visa | Groceries | Dec 03, 2026 |
        """.trimIndent()

        val blocks = parseMarkdownBlocks(md)
        val tableBlock = blocks.filterIsInstance<MarkdownBlock.Table>().single()
        assertEquals(listOf("Amount", "Account", "Category", "Date"), tableBlock.headers)
        assertEquals(2, tableBlock.rows.size)
        assertEquals(listOf("-120 EGP", "Cash", "Coffee", "Dec 05, 2026"), tableBlock.rows[0])
        assertEquals(listOf("-850 EGP", "Visa", "Groceries", "Dec 03, 2026"), tableBlock.rows[1])
    }
}
