package com.oryno.piggy_ledger.ui

import kotlinx.serialization.Serializable

enum class SettingsMode {
    MAIN, FEEDBACK, RATING, BACKUP, LANGUAGE, CURRENCY, SECURITY, BIOMETRIC_LOCK, LOCK_TIMEOUT, SCREEN_PROTECTION, APP_LOGOS, PRO, ACCOUNT_IDENTIFIERS, PROFILE, NOTIFICATION_PARSING
}

sealed class Screen {

    @Serializable data object LanguageSelection : Screen()
    @Serializable data object HearAboutUs : Screen()
    @Serializable data object Onboarding : Screen()
    @Serializable data object Auth : Screen()
    @Serializable data object MainContainer : Screen()
    @Serializable data object Dashboard : Screen()
    @Serializable data class Settings(val modeName: String = "MAIN") : Screen()
    @Serializable data object AppLogos : Screen()
    @Serializable data object About : Screen()
    @Serializable data object CreateGoal : Screen()
    @Serializable data object MyGoals : Screen()
    @Serializable data class GoalDetail(val goalId: String) : Screen()
    @Serializable data object Loans : Screen()
    @Serializable data object Accounts : Screen()
    @Serializable data object AddAccount : Screen()
    @Serializable data class EditAccount(val accountId: String) : Screen()
    @Serializable data class ChooseCardStyle(val initialAccountId: String? = null) : Screen()
    @Serializable data object Analytics : Screen()
    @Serializable data class SpendingVelocityChart(
        val periodModeName: String = "MONTHLY",
        val periodOffset: Int = 0,
        val accountId: String? = null
    ) : Screen()
    @Serializable data object PendingTransactions : Screen()
    @Serializable data object StreakAchievements : Screen()
    @Serializable data object AiChat : Screen()
    @Serializable data object Notifications : Screen()
    @Serializable data object ServicesHub : Screen()
    @Serializable data object TransferMoney : Screen()
    @Serializable data object Subscriptions : Screen()
    @Serializable data object WealthCommodities : Screen()
    @Serializable data class AssetDetail(val assetId: String) : Screen()
    @Serializable data class MarketCommodityDetail(val type: String, val variant: String) : Screen()
    @Serializable data class AllTransactions(val accountId: String? = null) : Screen()
}
