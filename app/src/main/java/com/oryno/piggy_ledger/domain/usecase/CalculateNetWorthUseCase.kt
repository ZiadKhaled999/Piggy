package com.oryno.piggy_ledger.domain.usecase

import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.ui.CurrencyConverter

data class NetWorthBreakdown(
    val totalNetWorth: Double,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val liquidCash: Double,
    val investmentsAndAssets: Double,
    val hasUnavailableRates: Boolean = false
)

class CalculateNetWorthUseCase {

    operator fun invoke(
        accounts: List<Account>,
        appCurrency: String = "EGP"
    ): NetWorthBreakdown {
        var totalAssets = 0.0
        var totalLiabilities = 0.0
        var liquidCash = 0.0
        var investmentsAndAssets = 0.0
        var hasUnavailableRates = false
        val targetCurrency = appCurrency.ifBlank { "EGP" }

        accounts.filter { !it.exclude_from_all && !it.isSystemAccount && !it.is_deleted }.forEach { account ->
            val srcCurrency = account.currency.ifBlank { targetCurrency }
            val convertedBalance = CurrencyConverter.convert(account.current_balance, srcCurrency, targetCurrency)
            if (convertedBalance == null) {
                hasUnavailableRates = true
                return@forEach
            }
            when (account.type) {
                AccountType.BANK, AccountType.CASH, AccountType.WALLET -> {
                    if (convertedBalance >= 0) {
                        totalAssets += convertedBalance
                        liquidCash += convertedBalance
                    } else {
                        totalLiabilities += kotlin.math.abs(convertedBalance)
                    }
                }
                AccountType.INVESTMENT, AccountType.ASSET_GOLD, AccountType.ASSET_SILVER, AccountType.ASSET_PROPERTY, AccountType.CERTIFICATE -> {
                    totalAssets += convertedBalance
                    investmentsAndAssets += convertedBalance
                }
                AccountType.CARD, AccountType.LIABILITY -> {
                    if (convertedBalance < 0) {
                        totalLiabilities += kotlin.math.abs(convertedBalance)
                    } else if (account.type == AccountType.CARD && account.credit_limit != null && account.available_credit != null) {
                        val rawUsed = account.credit_limit - account.available_credit
                        if (rawUsed > 0) {
                            val convertedUsed = CurrencyConverter.convert(rawUsed, srcCurrency, targetCurrency)
                            if (convertedUsed == null) {
                                hasUnavailableRates = true
                            } else {
                                totalLiabilities += convertedUsed
                            }
                        }
                    } else if (convertedBalance > 0 && account.type == AccountType.LIABILITY) {
                        totalLiabilities += convertedBalance
                    }
                }
                AccountType.EXPENSE_SYSTEM, AccountType.INCOME_SYSTEM, AccountType.EQUITY_SYSTEM -> {
                    // System accounts ignored for net worth calculation
                }
            }
        }

        val totalNetWorth = totalAssets - totalLiabilities

        return NetWorthBreakdown(
            totalNetWorth = totalNetWorth,
            totalAssets = totalAssets,
            totalLiabilities = totalLiabilities,
            liquidCash = liquidCash,
            investmentsAndAssets = investmentsAndAssets,
            hasUnavailableRates = hasUnavailableRates
        )
    }
}
