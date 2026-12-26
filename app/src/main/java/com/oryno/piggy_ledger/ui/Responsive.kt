package com.oryno.piggy_ledger.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared responsiveness spec for screens that need to adapt to small devices.
 *
 * Breakpoints are intentionally conservative: many Android phones report a width of
 * 320-360dp, and 320dp is the practical floor we support.
 */
@Immutable
data class ResponsiveSpec(
    val width: Dp,
    val height: Dp
) {
    val isTinyWidth: Boolean = width < 330.dp
    val isCompactWidth: Boolean = width < 360.dp
    val isCompactHeight: Boolean = height < 640.dp
    val isVeryCompactHeight: Boolean = height < 560.dp
    val isTablet: Boolean = width >= 600.dp
    val isExpanded: Boolean = width >= 600.dp

    val textScale: Float = (width.value / 390f).coerceIn(0.78f, 1.08f)
    val dimScale: Float = (width.value / 390f).coerceIn(0.80f, 1.12f)

    val horizontalPadding: Dp = when {
        width < 330.dp -> 14.dp
        width < 360.dp -> 18.dp
        else -> 24.dp
    }

    val cardPadding: Dp = when {
        width < 330.dp -> 14.dp
        width < 360.dp -> 16.dp
        else -> 20.dp
    }

    val sectionSpacing: Dp = if (isCompactHeight) 12.dp else 16.dp

    fun sp(base: Float, min: Float = base * 0.78f, max: Float = base * 1.08f): TextUnit =
        (base * textScale).coerceIn(min, max).sp

    fun dp(base: Float, min: Float = base * 0.80f, max: Float = base * 1.12f): Dp =
        (base * dimScale).coerceIn(min, max).dp
}

@Composable
fun rememberResponsiveSpec(): ResponsiveSpec {
    val configuration = LocalConfiguration.current
    return remember(configuration.screenWidthDp, configuration.screenHeightDp) {
        ResponsiveSpec(
            width = configuration.screenWidthDp.dp,
            height = configuration.screenHeightDp.dp
        )
    }
}

/**
 * Font size that adapts to both the device width and the length of the rendered text.
 * Useful for hero balances, prices and other single-line numbers that must not clip.
 */
@Composable
fun responsiveTextSize(
    baseSp: Float,
    text: String? = null,
    minSp: Float = baseSp * 0.62f,
    maxSp: Float = baseSp
): TextUnit {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val widthScale = (screenWidthDp / 390f).coerceIn(0.78f, 1.08f)
    val lengthScale = when {
        text == null -> 1f
        text.length >= 13 -> 0.76f
        text.length >= 11 -> 0.84f
        text.length >= 9 -> 0.91f
        else -> 1f
    }
    return (baseSp * widthScale * lengthScale).coerceIn(minSp, maxSp).sp
}

/**
 * Pure width- and length-aware font size calculation for screen, top-bar, and header titles.
 * Uses a 390dp phone baseline: scales down cleanly on narrow (320-360dp) phones and gently up on tablets,
 * while tightening long localized strings (e.g. Arabic/English multi-word headings) to avoid clipping.
 */
fun calculateResponsiveTitleSize(
    screenWidthDp: Int,
    baseSp: Float,
    text: String? = null,
    minSp: Float = baseSp * 0.74f,
    maxSp: Float = baseSp * 1.08f
): TextUnit {
    val widthScale = (screenWidthDp / 390f).coerceIn(0.78f, 1.08f)
    val lengthScale = when {
        text == null -> 1f
        text.length >= 26 -> 0.84f
        text.length >= 20 -> 0.90f
        text.length >= 16 -> 0.95f
        else -> 1f
    }
    return (baseSp * widthScale * lengthScale).coerceIn(minSp, maxSp).sp
}

/**
 * Composable wrapper around [calculateResponsiveTitleSize] using the current configuration width.
 */
@Composable
fun responsiveTitleSize(
    baseSp: Float,
    text: String? = null,
    minSp: Float = baseSp * 0.74f,
    maxSp: Float = baseSp * 1.08f
): TextUnit {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    return calculateResponsiveTitleSize(
        screenWidthDp = screenWidthDp,
        baseSp = baseSp,
        text = text,
        minSp = minSp,
        maxSp = maxSp
    )
}

/**
 * Pure container-width- and length-aware font size calculation for search bar placeholders.
 * Reserves leading-icon and field horizontal padding (~72dp), then sizes the placeholder so
 * it stays readable on a single line across narrow phones, split-screen windows, and tablets.
 */
fun calculateSearchPlaceholderFontSize(
    availableWidthDp: Float,
    text: String,
    baseSp: Float = 13.5f,
    minSp: Float = 9.5f,
    maxSp: Float = 14.5f
): TextUnit {
    val usableWidthDp = (availableWidthDp - 72f).coerceAtLeast(100f)
    val widthScale = (availableWidthDp / 360f).coerceIn(0.74f, 1.08f)
    val scaledBase = (baseSp * widthScale).coerceIn(minSp, maxSp)
    if (text.isEmpty()) return scaledBase.sp

    // Approximate average character width factor (slightly wider safety margin for Latin/Arabic glyphs).
    val avgCharWidthFactor = if (text.any { it in '\u0600'..'\u06FF' }) 0.56f else 0.53f
    val maxFitSp = usableWidthDp / (text.length * avgCharWidthFactor)
    return minOf(scaledBase, maxFitSp).coerceIn(minSp, maxSp).sp
}
