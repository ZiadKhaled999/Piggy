package com.oryno.piggy_ledger.ui.subscription

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class SubResponsiveSpec(
    val availableWidth: Dp
) {
    val isUltraCompact: Boolean = availableWidth < 340.dp
    val isCompact: Boolean = availableWidth < 380.dp
    val isWide: Boolean = availableWidth >= 600.dp

    val textScale: Float = (availableWidth.value / 390f).coerceIn(0.74f, 1.08f)
    val dimScale: Float = (availableWidth.value / 390f).coerceIn(0.74f, 1.12f)

    val maxContentWidth: Dp = 640.dp
    val maxSheetWidth: Dp = 560.dp

    val screenHorizontalPadding: Dp = when {
        availableWidth < 330.dp -> 12.dp
        availableWidth < 380.dp -> 14.dp
        else -> 18.dp
    }

    val cardPadding: Dp = when {
        availableWidth < 330.dp -> 14.dp
        availableWidth < 380.dp -> 16.dp
        else -> 20.dp
    }

    val sectionSpacing: Dp = when {
        availableWidth < 340.dp -> 12.dp
        availableWidth < 380.dp -> 14.dp
        else -> 16.dp
    }

    fun sp(
        base: Float,
        min: Float = base * 0.72f,
        max: Float = base * 1.10f
    ): TextUnit = (base * textScale).coerceIn(min, max).sp

    fun dp(
        base: Float,
        min: Float = base * 0.72f,
        max: Float = base * 1.14f
    ): Dp = (base * dimScale).coerceIn(min, max).dp
}

@Immutable
data class CalendarCellSpec(
    val cellSize: Dp
) {
    val cornerRadius: Dp = (cellSize * 0.30f).coerceIn(8.dp, 16.dp)
    val dayNumberSize: TextUnit = (cellSize.value * 0.25f).coerceIn(8.5f, 13f).sp
    val dayTopPadding: Dp = (cellSize * 0.085f).coerceIn(2.dp, 6.dp)
    val dayStartPadding: Dp = (cellSize * 0.115f).coerceIn(3.dp, 7.dp)
    val logoBottomPadding: Dp = (cellSize * 0.075f).coerceIn(2.dp, 5.dp)

    val singleLogoSize: Dp = (cellSize * 0.43f).coerceIn(12.dp, 28.dp)
    val pairLogoSize: Dp = (cellSize * 0.39f).coerceIn(10.5.dp, 25.dp)
    val trioLogoSize: Dp = (cellSize * 0.34f).coerceIn(9.5.dp, 22.dp)

    fun avatarBorderWidth(avatarSize: Dp): Dp = (avatarSize * 0.075f).coerceIn(0.75.dp, 1.5.dp)
    fun avatarOverlap(avatarSize: Dp): Dp = -(avatarSize * 0.34f)
    fun plusBadgeFontSize(avatarSize: Dp): TextUnit = (avatarSize.value * 0.42f).coerceIn(6.5f, 10.5f).sp
    fun fallbackInitialFontSize(avatarSize: Dp): TextUnit = (avatarSize.value * 0.46f).coerceIn(6.5f, 11.5f).sp
}

fun rememberSubResponsiveSpec(availableWidth: Dp): SubResponsiveSpec {
    return SubResponsiveSpec(availableWidth)
}
