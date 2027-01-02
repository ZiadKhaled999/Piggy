package com.oryno.piggy_ledger.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Test

class NavBarResponsiveTest {

    @Test
    fun computeNavBarMetrics_scalesFontsIconsAndPaddingSmallerOnSmallDevices() {
        val ultraCompact = computeNavBarMetrics(availableWidthDp = 320f, screenHeightDp = 580f, isTablet = false)
        val standard = computeNavBarMetrics(availableWidthDp = 412f, screenHeightDp = 860f, isTablet = false)
        val tablet = computeNavBarMetrics(availableWidthDp = 800f, screenHeightDp = 1200f, isTablet = true)

        assertTrue(ultraCompact.baseFontSp < standard.baseFontSp)
        assertTrue(standard.baseFontSp < tablet.baseFontSp)
        assertTrue(ultraCompact.iconSize < standard.iconSize)
        assertTrue(ultraCompact.selectedHorizontalPad < standard.selectedHorizontalPad)
        assertTrue(ultraCompact.outerHorizontalPad < standard.outerHorizontalPad)
        assertTrue(ultraCompact.pillCornerRadius < standard.pillCornerRadius)
        assertTrue(ultraCompact.itemVerticalPad < standard.itemVerticalPad)
        assertTrue(ultraCompact.maxLabelWidth < standard.maxLabelWidth)
    }

    @Test
    fun computeNavBarItemFontSp_clampsLongLabelsAndHighSystemFontScale() {
        val tinyMetrics = computeNavBarMetrics(availableWidthDp = 320f, screenHeightDp = 640f, isTablet = false)
        val shortNormal = computeNavBarItemFontSp(tinyMetrics, labelLength = 4, fontScale = 1.0f)
        val longNormal = computeNavBarItemFontSp(tinyMetrics, labelLength = 8, fontScale = 1.0f)
        val hugeSystemScale = computeNavBarItemFontSp(tinyMetrics, labelLength = 8, fontScale = 1.5f)

        assertTrue(longNormal < shortNormal)
        assertTrue(hugeSystemScale < longNormal)
        // Effective rendered size stays bounded near tiny font target even at 1.5x OS font scale
        assertTrue((hugeSystemScale * 1.5f) <= (shortNormal * 1.15f))
        assertTrue(tinyMetrics.iconSize >= 16.dp)
    }
}
