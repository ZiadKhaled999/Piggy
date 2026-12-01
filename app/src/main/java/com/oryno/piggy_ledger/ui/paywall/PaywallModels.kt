package com.oryno.piggy_ledger.ui.paywall

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color

enum class PaywallReason(val analyticsValue: String) {
    LIMIT_REACHED("limit_reached"),
    GATED_TAP("gated_tap"),
    EXPLORE("explore")
}

enum class PaywallVisualType {
    PHONE_DEMO,
    FLOATING_DEMO
}

enum class PaywallPattern {
    NONE,
    STARS,
    GEARS,
    COINS,
    CHART_GRID,
    SPARKLES
}

enum class PaywallDemoType {
    UNLIMITED_ACCOUNTS,
    UNLIMITED_GOALS,
    PIGGY_AI,
    UNLIMITED_LOANS,
    CUSTOM_CATEGORIES,
    DATA_EXPORT,
    ADVANCED_ANALYTICS,
    PRO_THEMES
}

object PaywallFeatureIds {
    const val UNLIMITED_ACCOUNTS = "unlimited_accounts"
    const val UNLIMITED_GOALS = "unlimited_goals"
    const val PIGGY_AI = "piggy_ai"
    const val UNLIMITED_LOANS = "unlimited_loans"
    const val CUSTOM_CATEGORIES = "custom_categories"
    const val DATA_EXPORT = "data_export"
    const val ADVANCED_ANALYTICS = "advanced_analytics"
    const val PRO_THEMES = "pro_themes"
}

data class PaywallBackgroundSpec(
    val gradientStart: Color,
    val gradientMid: Color,
    val gradientEnd: Color,
    val accentColor: Color,
    val pattern: PaywallPattern,
    val decorativeSeed: Int
)

data class PaywallSlideSpec(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val background: PaywallBackgroundSpec,
    val visualType: PaywallVisualType,
    val demoType: PaywallDemoType
)

data class PaywallPlanOption(
    val id: String,
    val label: String,
    val priceFormatted: String,
    val badgeText: String? = null,
    val legalText: String,
    val isRecommended: Boolean = false
)

data class PaywallTrigger(
    val startFeatureId: String = PaywallFeatureIds.PIGGY_AI,
    val reason: PaywallReason = PaywallReason.EXPLORE,
    val limitContext: String? = null
)
