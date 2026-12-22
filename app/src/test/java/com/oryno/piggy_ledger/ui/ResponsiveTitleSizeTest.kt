package com.oryno.piggy_ledger.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponsiveTitleSizeTest {

    @Test
    fun baselineWidth_shortTitle_preservesBaseSp() {
        val result = calculateResponsiveTitleSize(
            screenWidthDp = 390,
            baseSp = 20f,
            text = "Edit Account"
        )
        assertEquals(20f, result.value, 0.01f)
    }

    @Test
    fun narrowWidth_scalesDownBelowBaseline() {
        val baseline = calculateResponsiveTitleSize(
            screenWidthDp = 390,
            baseSp = 20f,
            text = "Edit Account"
        ).value
        val narrow = calculateResponsiveTitleSize(
            screenWidthDp = 320,
            baseSp = 20f,
            text = "Edit Account"
        ).value

        assertTrue("Expected narrow ($narrow) < baseline ($baseline)", narrow < baseline)
        assertTrue("Expected narrow ($narrow) >= minSp (14.8f)", narrow >= 14.8f)
    }

    @Test
    fun longLocalizedTitle_tightensWithoutViolatingMinSp() {
        val shortTitle = calculateResponsiveTitleSize(
            screenWidthDp = 360,
            baseSp = 20f,
            text = "History"
        ).value
        val mediumTitle = calculateResponsiveTitleSize(
            screenWidthDp = 360,
            baseSp = 20f,
            text = "Pending Transactions"
        ).value
        val veryLongTitle = calculateResponsiveTitleSize(
            screenWidthDp = 320,
            baseSp = 20f,
            text = "This is a very long localized screen header title"
        ).value

        assertTrue("Expected medium ($mediumTitle) < short ($shortTitle)", mediumTitle < shortTitle)
        assertTrue("Expected veryLong ($veryLongTitle) <= medium ($mediumTitle)", veryLongTitle <= mediumTitle)
        assertEquals(14.8f, veryLongTitle, 0.01f)
    }

    @Test
    fun tabletWidth_scalesUpGentlyAndClampsAtMaxSp() {
        val tablet = calculateResponsiveTitleSize(
            screenWidthDp = 840,
            baseSp = 20f,
            text = "Settings"
        ).value
        assertEquals(21.6f, tablet, 0.01f)
    }
}
