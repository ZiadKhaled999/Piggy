package com.oryno.piggy_ledger.ui.paywall

import androidx.compose.ui.graphics.Color
import com.oryno.piggy_ledger.R

object PaywallCatalog {

    // Cohesive indigo -> royal purple -> magenta/rose gradient family across all slides
    val slides: List<PaywallSlideSpec> = listOf(
        PaywallSlideSpec(
            id = PaywallFeatureIds.PIGGY_AI,
            titleRes = R.string.pw_slide_ai_title,
            subtitleRes = R.string.pw_slide_ai_sub,
            background = PaywallBackgroundSpec(
                gradientStart = Color(0xFF1E3A8A),
                gradientMid = Color(0xFF6366F1),
                gradientEnd = Color(0xFFEC4899),
                accentColor = Color(0xFF6366F1),
                pattern = PaywallPattern.NONE,
                decorativeSeed = 1
            ),
            visualType = PaywallVisualType.PHONE_DEMO,
            demoType = PaywallDemoType.PIGGY_AI
        ),
        PaywallSlideSpec(
            id = PaywallFeatureIds.UNLIMITED_ACCOUNTS,
            titleRes = R.string.pw_slide_accounts_title,
            subtitleRes = R.string.pw_slide_accounts_sub,
            background = PaywallBackgroundSpec(
                gradientStart = Color(0xFF2563EB),
                gradientMid = Color(0xFF4F46E5),
                gradientEnd = Color(0xFFA855F7),
                accentColor = Color(0xFF4F46E5),
                pattern = PaywallPattern.COINS,
                decorativeSeed = 2
            ),
            visualType = PaywallVisualType.PHONE_DEMO,
            demoType = PaywallDemoType.UNLIMITED_ACCOUNTS
        ),
        PaywallSlideSpec(
            id = PaywallFeatureIds.UNLIMITED_GOALS,
            titleRes = R.string.pw_slide_goals_title,
            subtitleRes = R.string.pw_slide_goals_sub,
            background = PaywallBackgroundSpec(
                gradientStart = Color(0xFF3730A3),
                gradientMid = Color(0xFF7C3AED),
                gradientEnd = Color(0xFFF43F5E),
                accentColor = Color(0xFF7C3AED),
                pattern = PaywallPattern.STARS,
                decorativeSeed = 3
            ),
            visualType = PaywallVisualType.PHONE_DEMO,
            demoType = PaywallDemoType.UNLIMITED_GOALS
        ),
        PaywallSlideSpec(
            id = PaywallFeatureIds.CUSTOM_CATEGORIES,
            titleRes = R.string.pw_slide_categories_title,
            subtitleRes = R.string.pw_slide_categories_sub,
            background = PaywallBackgroundSpec(
                gradientStart = Color(0xFF4338CA),
                gradientMid = Color(0xFF9333EA),
                gradientEnd = Color(0xFFEC4899),
                accentColor = Color(0xFFEC4899),
                pattern = PaywallPattern.SPARKLES,
                decorativeSeed = 4
            ),
            visualType = PaywallVisualType.FLOATING_DEMO,
            demoType = PaywallDemoType.CUSTOM_CATEGORIES
        ),
        PaywallSlideSpec(
            id = PaywallFeatureIds.UNLIMITED_LOANS,
            titleRes = R.string.pw_slide_loans_title,
            subtitleRes = R.string.pw_slide_loans_sub,
            background = PaywallBackgroundSpec(
                gradientStart = Color(0xFF1D4ED8),
                gradientMid = Color(0xFF6D28D9),
                gradientEnd = Color(0xFFDB2777),
                accentColor = Color(0xFF6D28D9),
                pattern = PaywallPattern.GEARS,
                decorativeSeed = 5
            ),
            visualType = PaywallVisualType.PHONE_DEMO,
            demoType = PaywallDemoType.UNLIMITED_LOANS
        ),
        PaywallSlideSpec(
            id = PaywallFeatureIds.DATA_EXPORT,
            titleRes = R.string.pw_slide_export_title,
            subtitleRes = R.string.pw_slide_export_sub,
            background = PaywallBackgroundSpec(
                gradientStart = Color(0xFF312E81),
                gradientMid = Color(0xFF6366F1),
                gradientEnd = Color(0xFFF43F5E),
                accentColor = Color(0xFF6366F1),
                pattern = PaywallPattern.GEARS,
                decorativeSeed = 6
            ),
            visualType = PaywallVisualType.PHONE_DEMO,
            demoType = PaywallDemoType.DATA_EXPORT
        ),
        PaywallSlideSpec(
            id = PaywallFeatureIds.ADVANCED_ANALYTICS,
            titleRes = R.string.pw_slide_analytics_title,
            subtitleRes = R.string.pw_slide_analytics_sub,
            background = PaywallBackgroundSpec(
                gradientStart = Color(0xFF1E40AF),
                gradientMid = Color(0xFF7C3AED),
                gradientEnd = Color(0xFFE11D48),
                accentColor = Color(0xFF7C3AED),
                pattern = PaywallPattern.CHART_GRID,
                decorativeSeed = 7
            ),
            visualType = PaywallVisualType.PHONE_DEMO,
            demoType = PaywallDemoType.ADVANCED_ANALYTICS
        ),
        PaywallSlideSpec(
            id = PaywallFeatureIds.PRO_THEMES,
            titleRes = R.string.pw_slide_themes_title,
            subtitleRes = R.string.pw_slide_themes_sub,
            background = PaywallBackgroundSpec(
                gradientStart = Color(0xFF4F46E5),
                gradientMid = Color(0xFFA855F7),
                gradientEnd = Color(0xFFF43F5E),
                accentColor = Color(0xFFF43F5E),
                pattern = PaywallPattern.STARS,
                decorativeSeed = 8
            ),
            visualType = PaywallVisualType.FLOATING_DEMO,
            demoType = PaywallDemoType.PRO_THEMES
        )
    )

    fun resolveStartSlideIndex(
        slides: List<PaywallSlideSpec>,
        startFeatureId: String?
    ): Int {
        if (startFeatureId.isNullOrBlank() || slides.isEmpty()) return 0
        val directIndex = slides.indexOfFirst { it.id.equals(startFeatureId, ignoreCase = true) }
        if (directIndex >= 0) return directIndex

        val normalized = startFeatureId.lowercase().trim()
        val alias = when {
            normalized.contains("ai") -> PaywallFeatureIds.PIGGY_AI
            normalized.contains("account") -> PaywallFeatureIds.UNLIMITED_ACCOUNTS
            normalized.contains("goal") -> PaywallFeatureIds.UNLIMITED_GOALS
            normalized.contains("loan") || normalized.contains("debt") || normalized.contains("payoff") -> PaywallFeatureIds.UNLIMITED_LOANS
            normalized.contains("categor") -> PaywallFeatureIds.CUSTOM_CATEGORIES
            normalized.contains("export") || normalized.contains("import") || normalized.contains("backup") -> PaywallFeatureIds.DATA_EXPORT
            normalized.contains("analytic") || normalized.contains("chart") -> PaywallFeatureIds.ADVANCED_ANALYTICS
            normalized.contains("theme") || normalized.contains("icon") || normalized.contains("badge") -> PaywallFeatureIds.PRO_THEMES
            else -> null
        }
        if (alias != null) {
            val aliasIdx = slides.indexOfFirst { it.id == alias }
            if (aliasIdx >= 0) return aliasIdx
        }
        return 0
    }

    fun getDemoIconRes(demoType: PaywallDemoType): Int {
        return when (demoType) {
            PaywallDemoType.PIGGY_AI -> R.drawable.demo_ai
            PaywallDemoType.UNLIMITED_GOALS -> R.drawable.demo_goals
            PaywallDemoType.UNLIMITED_ACCOUNTS -> R.drawable.demo_accounts
            PaywallDemoType.UNLIMITED_LOANS -> R.drawable.demo_loans
            PaywallDemoType.CUSTOM_CATEGORIES -> R.drawable.demo_categories
            PaywallDemoType.DATA_EXPORT -> R.drawable.demo_export
            PaywallDemoType.ADVANCED_ANALYTICS -> R.drawable.demo_analytics
            PaywallDemoType.PRO_THEMES -> R.drawable.demo_themes
        }
    }

    fun getHugeTitleRes(demoType: PaywallDemoType): Int {
        return when (demoType) {
            PaywallDemoType.PIGGY_AI -> R.string.pw_slide_ai_huge
            PaywallDemoType.UNLIMITED_ACCOUNTS -> R.string.pw_slide_accounts_huge
            PaywallDemoType.UNLIMITED_GOALS -> R.string.pw_slide_goals_huge
            PaywallDemoType.CUSTOM_CATEGORIES -> R.string.pw_slide_categories_huge
            PaywallDemoType.UNLIMITED_LOANS -> R.string.pw_slide_loans_huge
            PaywallDemoType.DATA_EXPORT -> R.string.pw_slide_export_huge
            PaywallDemoType.ADVANCED_ANALYTICS -> R.string.pw_slide_analytics_huge
            PaywallDemoType.PRO_THEMES -> R.string.pw_slide_themes_huge
        }
    }
}
