package com.oryno.piggy_ledger.ui

import com.oryno.piggy_ledger.data.Goal
import com.oryno.piggy_ledger.data.Transaction
import com.oryno.piggy_ledger.ui.goals.distributeGoalsIntoHoneycomb
import com.oryno.piggy_ledger.ui.goals.formatAmountShort
import com.oryno.piggy_ledger.ui.goals.generateAutoHivePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiveDistributionAndMathTest {

    @Test
    fun distributeGoalsIntoHoneycomb_mapsRealGoalsAcrossStaggeredColumns() {
        val goals = listOf(
            Goal(id = "g1", name = "Desert journey", targetAmount = 0.0),
            Goal(id = "g2", name = "new laptop", targetAmount = 50000.0),
            Goal(id = "g3", name = "desk setup", targetAmount = 12000.0),
            Goal(id = "g4", name = "book collection", targetAmount = 2000.0),
            Goal(id = "g5", name = "car fund", targetAmount = 100000.0)
        )
        val txs = listOf(
            Transaction(id = "t1", goalId = "g1", amount = 2000.0, note = "init", timestamp = 1L),
            Transaction(id = "t2", goalId = "g2", amount = 33020.0, note = "deposit", timestamp = 2L),
            Transaction(id = "t3", goalId = "g4", amount = 1450.0, note = "books", timestamp = 3L)
        )

        val columns = distributeGoalsIntoHoneycomb(
            goals = goals,
            allTransactions = txs,
            appCurrency = "EGP",
            openSavingsLabel = "Open Savings"
        )

        assertEquals(listOf(0, 1, 2), columns.map { it.colIndex })
        val col0 = columns.first { it.colIndex == 0 }
        val col1 = columns.first { it.colIndex == 1 }
        val col2 = columns.first { it.colIndex == 2 }

        assertFalse(col0.staggerDown)
        assertTrue(col1.staggerDown)
        assertFalse(col2.staggerDown)

        assertEquals("Desert journey", col0.hexes[0].title)
        assertTrue(col0.hexes[0].isOpenSavings)
        assertFalse(col0.hexes[0].isTargetCompleted)
        assertEquals("Open Savings", col0.hexes[0].subtitle)
        assertEquals(2000.0, col0.hexes[0].savedAmount, 0.01)

        assertEquals("new laptop", col0.hexes[1].title)
        assertFalse(col0.hexes[1].isTargetCompleted)
        assertEquals("66% • EGP 50,000", col0.hexes[1].subtitle)
        assertEquals("••% • EGP ••••", col0.hexes[1].maskedSubtitle)
    }

    @Test
    fun distributeGoalsIntoHoneycomb_marksCompletedTargetGoalWithDoneState() {
        val goals = listOf(
            Goal(id = "g4", name = "book collection", targetAmount = 2000.0)
        )
        val txs = listOf(
            Transaction(id = "t1", goalId = "g4", amount = 2000.0, note = "done", timestamp = 1L)
        )
        val columns = distributeGoalsIntoHoneycomb(
            goals = goals,
            allTransactions = txs,
            appCurrency = "EGP",
            openSavingsLabel = "Open Savings",
            completedDoneLabel = "100% DONE"
        )
        val node = columns.first().hexes.first()
        assertTrue(node.isTargetCompleted)
        assertEquals("100% DONE", node.subtitle)
        assertEquals(1f, node.targetProgressRatio, 0.001f)
    }

    @Test
    fun distributeGoalsIntoHoneycomb_prioritizesUncompletedAndGroupsCompletedTogether() {
        val goals = listOf(
            Goal(id = "c1", name = "Done 1", targetAmount = 1000.0),
            Goal(id = "u1", name = "Active 1", targetAmount = 5000.0),
            Goal(id = "c2", name = "Done 2", targetAmount = 1000.0),
            Goal(id = "u2", name = "Active 2", targetAmount = 5000.0),
            Goal(id = "u3", name = "Open Active", targetAmount = 0.0),
            Goal(id = "c3", name = "Done 3", targetAmount = 1000.0),
            Goal(id = "u4", name = "Active 4", targetAmount = 5000.0)
        )
        val txs = listOf(
            Transaction(id = "t1", goalId = "c1", amount = 1000.0, note = "done", timestamp = 1L),
            Transaction(id = "t2", goalId = "c2", amount = 1200.0, note = "done", timestamp = 2L),
            Transaction(id = "t3", goalId = "c3", amount = 1000.0, note = "done", timestamp = 3L),
            Transaction(id = "t4", goalId = "u3", amount = 500.0, note = "open", timestamp = 4L)
        )

        val columns = distributeGoalsIntoHoneycomb(
            goals = goals,
            allTransactions = txs,
            appCurrency = "USD",
            openSavingsLabel = "Open Savings",
            completedDoneLabel = "100% DONE"
        )

        val col0 = columns.first { it.colIndex == 0 }
        val col1 = columns.first { it.colIndex == 1 }
        val col2 = columns.first { it.colIndex == 2 }
        val col3 = columns.first { it.colIndex == 3 }

        // Primary columns (0 and 1) show only uncompleted goals first
        assertTrue(col0.hexes.none { it.isTargetCompleted })
        assertTrue(col1.hexes.none { it.isTargetCompleted })
        assertEquals(listOf("u1", "u2"), col0.hexes.map { it.goalId })
        assertEquals(listOf("u3", "u4"), col1.hexes.map { it.goalId })

        // Completed goals cluster contiguously right next to each other (col 2 & col 3)
        assertEquals(listOf("c1", "c2"), col2.hexes.map { it.goalId })
        assertEquals(listOf("c3"), col3.hexes.map { it.goalId })
        assertTrue(col2.hexes.all { it.isTargetCompleted })
        assertTrue(col3.hexes.all { it.isTargetCompleted })
        assertTrue(columns.none { it.colIndex < 0 })
    }

    @Test
    fun distributeGoalsIntoHoneycomb_handlesEmptyAndLargeGoalSets() {
        assertTrue(distributeGoalsIntoHoneycomb(emptyList(), emptyList(), "EGP", "Open Savings").isEmpty())

        val manyGoals = (1..14).map { i ->
            Goal(id = "g$i", name = "Goal $i", targetAmount = 1000.0 * i)
        }
        val columns = distributeGoalsIntoHoneycomb(manyGoals, emptyList(), "USD", "Open Savings")
        assertEquals(manyGoals.size, columns.sumOf { it.hexes.size })
        assertTrue(columns.any { it.colIndex < 0 })
        assertTrue(columns.any { it.colIndex > 1 })
    }

    @Test
    fun formatAmountShort_formatsWithoutDecimals() {
        assertEquals("33,020", formatAmountShort(33020.4))
        assertEquals("0", formatAmountShort(0.0))
    }

    @Test
    fun generateAutoHivePalette_returnsNonEmptyGradient() {
        val goal = Goal(id = "g99", name = "Tokyo Trip", targetAmount = 25000.0)
        val (grad, _) = generateAutoHivePalette(goal, savedAmount = 5000.0, index = 7)
        assertTrue(grad.size >= 2)
    }
}
