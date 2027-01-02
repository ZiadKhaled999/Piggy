package com.oryno.piggy_ledger.data

import com.oryno.piggy_ledger.ui.parseCreatedAtValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakBaselineTest {

    @Test
    fun computeEffectiveSignupDateStr_picksEarliestValidDate() {
        assertEquals(
            "2026-12-10",
            StreakManager.computeEffectiveSignupDateStr(
                storedSignupDateStr = "2026-12-15",
                actionDates = setOf("2026-12-10", "2026-12-20")
            )
        )
        assertEquals(
            "2026-12-01",
            StreakManager.computeEffectiveSignupDateStr(
                storedSignupDateStr = "2026-12-01",
                actionDates = setOf("2026-12-10")
            )
        )
        assertNull(
            StreakManager.computeEffectiveSignupDateStr(
                storedSignupDateStr = null,
                actionDates = emptySet()
            )
        )
    }

    @Test
    fun shouldMarkDayMissed_treatsPreSignupDaysAsNormal() {
        assertFalse(
            StreakManager.shouldMarkDayMissed(
                cellDateStr = "2026-12-19",
                todayStr = "2026-12-25",
                effectiveSignupDateStr = "2026-12-20",
                isCompleted = false,
                isFrozen = false
            )
        )
        assertTrue(
            StreakManager.shouldMarkDayMissed(
                cellDateStr = "2026-12-21",
                todayStr = "2026-12-25",
                effectiveSignupDateStr = "2026-12-20",
                isCompleted = false,
                isFrozen = false
            )
        )
        assertFalse(
            StreakManager.shouldMarkDayMissed(
                cellDateStr = "2026-12-25",
                todayStr = "2026-12-25",
                effectiveSignupDateStr = "2026-12-20",
                isCompleted = false,
                isFrozen = false
            )
        )
        assertFalse(
            StreakManager.shouldMarkDayMissed(
                cellDateStr = "2026-12-22",
                todayStr = "2026-12-25",
                effectiveSignupDateStr = "2026-12-20",
                isCompleted = true,
                isFrozen = false
            )
        )
        assertFalse(
            StreakManager.shouldMarkDayMissed(
                cellDateStr = "2026-12-22",
                todayStr = "2026-12-25",
                effectiveSignupDateStr = null,
                isCompleted = false,
                isFrozen = false
            )
        )
    }

    @Test
    fun parseCreatedAtValue_handlesSecondsMillisAndIso() {
        assertEquals(1_700_000_000_000L, parseCreatedAtValue(1_700_000_000L))
        assertEquals(1_700_000_000_000L, parseCreatedAtValue(1_700_000_000_000L))
        val parsedIso = parseCreatedAtValue("2026-12-20T10:15:30Z")
        assertNotNull(parsedIso)
        assertTrue(parsedIso!! > 0L)
        val parsedDateOnly = parseCreatedAtValue("2026-12-20")
        assertNotNull(parsedDateOnly)
        assertTrue(parsedDateOnly!! > 0L)
    }
}
