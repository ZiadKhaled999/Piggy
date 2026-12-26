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

    @Test
    fun searchPlaceholder_scalesAcrossNarrowStandardAndTabletWidths() {
        val placeholder = "Search bank, e-wallet, or SMS keyword..."
        val tiny = calculateSearchPlaceholderFontSize(260f, placeholder).value
        val phone = calculateSearchPlaceholderFontSize(360f, placeholder).value
        val tablet = calculateSearchPlaceholderFontSize(600f, placeholder).value
        val arabicNarrow = calculateSearchPlaceholderFontSize(
            availableWidthDp = 260f,
            text = "ابحث عن بنك، محفظة، أو كلمة مفتاحية..."
        ).value

        assertTrue("Expected tiny ($tiny) < phone ($phone)", tiny < phone)
        assertTrue("Expected phone ($phone) <= tablet ($tablet)", phone <= tablet)
        assertTrue("Expected tiny ($tiny) >= 9.5f", tiny >= 9.5f)
        assertTrue("Expected tablet ($tablet) <= 14.5f", tablet <= 14.5f)
        assertTrue("Expected arabicNarrow ($arabicNarrow) >= 9.5f", arabicNarrow >= 9.5f)
    }
}
