package com.oryno.piggy_ledger.domain.usecase

import com.oryno.piggy_ledger.data.AssetEntity
import com.oryno.piggy_ledger.data.AssetType
import com.oryno.piggy_ledger.data.LiveMarketRatesEntity

data class PortfolioValuation(
    val totalValue: Double,
    val goldValue: Double,
    val silverValue: Double,
    val certificateValue: Double,
    val assetValuations: Map<String, Double>, // Map of Asset ID -> Current Valuation
    val hasUnavailableRates: Boolean = false
)

class CalculatePortfolioValueUseCase {

    operator fun invoke(
        assets: List<AssetEntity>,
        marketRates: LiveMarketRatesEntity,
        currentDate: Long = System.currentTimeMillis()
    ): PortfolioValuation {
        var totalGold = 0.0
        var totalSilver = 0.0
        var totalCerts = 0.0
        var hasUnavailableRates = false
        val valuationMap = mutableMapOf<String, Double>()

        assets.filter { !it.is_deleted }.forEach { asset ->
            val value = when (asset.type) {
                AssetType.GOLD -> {
                    if (!marketRates.isAvailable) {
                        hasUnavailableRates = true
                        0.0
                    } else {
                        val v = calculateGoldValue(asset, marketRates)
                        if (asset.weightGrams > 0.0 && v <= 0.0) hasUnavailableRates = true
                        v
                    }
                }
                AssetType.SILVER -> {
                    if (!marketRates.isAvailable) {
                        hasUnavailableRates = true
                        0.0
                    } else {
                        val v = calculateSilverValue(asset, marketRates)
                        if (asset.weightGrams > 0.0 && v <= 0.0) hasUnavailableRates = true
                        v
                    }
                }
                AssetType.CERTIFICATE -> calculateCertificateValue(asset, currentDate)
            }

            valuationMap[asset.id] = value

            when (asset.type) {
                AssetType.GOLD -> totalGold += value
                AssetType.SILVER -> totalSilver += value
                AssetType.CERTIFICATE -> totalCerts += value
            }
        }

        val grandTotal = totalGold + totalSilver + totalCerts

        return PortfolioValuation(
            totalValue = grandTotal,
            goldValue = totalGold,
            silverValue = totalSilver,
            certificateValue = totalCerts,
            assetValuations = valuationMap,
            hasUnavailableRates = hasUnavailableRates
        )
    }

    private fun calculateGoldValue(asset: AssetEntity, rates: LiveMarketRatesEntity): Double {
        val cleaned = asset.purity.lowercase().trim()
        val rateForPurity = when (cleaned) {
            "24k", "24" -> rates.gold24k
            "22k", "22" -> if (rates.gold24k > 0.0) rates.gold24k * (22.0 / 24.0) else rates.gold21k * (22.0 / 21.0)
            "21k", "21" -> rates.gold21k
            "18k", "18" -> rates.gold18k
            "14k", "14" -> if (rates.gold24k > 0.0) rates.gold24k * (14.0 / 24.0) else rates.gold18k * (14.0 / 18.0)
            "9k", "9" -> if (rates.gold24k > 0.0) rates.gold24k * (9.0 / 24.0) else rates.gold18k * (9.0 / 18.0)
            else -> {
                val numericKarat = cleaned.removeSuffix("k").toDoubleOrNull()
                if (numericKarat != null && numericKarat in 1.0..24.0 && rates.gold24k > 0.0) {
                    rates.gold24k * (numericKarat / 24.0)
                } else {
                    rates.gold21k
                }
            }
        }
        return if (rateForPurity > 0.0 && asset.weightGrams.isFinite() && asset.weightGrams > 0.0) {
            asset.weightGrams * rateForPurity
        } else {
            0.0
        }
    }

    private fun calculateSilverValue(asset: AssetEntity, rates: LiveMarketRatesEntity): Double {
        val rateForPurity = when (asset.purity.trim()) {
            "925" -> rates.silver925
            "900" -> rates.silver900
            else -> rates.silver999
        }
        return if (rateForPurity > 0.0 && asset.weightGrams.isFinite() && asset.weightGrams > 0.0) {
            asset.weightGrams * rateForPurity
        } else {
            0.0
        }
    }

    private fun calculateCertificateValue(asset: AssetEntity, currentDate: Long): Double {
        val effectiveEndDate = asset.maturityDate?.let { minOf(currentDate, it) } ?: currentDate
        val daysElapsed = maxOf(0.0, (effectiveEndDate - asset.startDate) / 86400000.0)
        val dailyRate = (asset.annualRate / 100.0) / 365.0
        val accruedInterest = asset.principalAmount * dailyRate * daysElapsed
        return asset.principalAmount + accruedInterest
    }
}
