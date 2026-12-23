package com.oryno.piggy_ledger.data.repository

import com.oryno.piggy_ledger.data.LiveMarketRatesEntity
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.remote.ZahabClient
import com.oryno.piggy_ledger.data.remote.ZahabError
import com.oryno.piggy_ledger.ui.wealth.MarketCountries
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

class MarketRatesRepository(
    private val dao: PiggyLedgerDao,
    private val client: ZahabClient = ZahabClient()
) {

    val liveRatesFlow: Flow<LiveMarketRatesEntity?> = dao.getLiveMarketRatesFlow()

    @Volatile
    var currentMarketCurrency: String = ""
        private set

    @Volatile
    var lastFetchUsedCache: Boolean = false
        private set

    suspend fun getOrFetchMarketRates(countryCode: String = "EG", forceRefresh: Boolean = false): LiveMarketRatesEntity {
        val cached = dao.getLiveMarketRatesSync()
        val now = System.currentTimeMillis()
        val normalizedCountry = countryCode.lowercase().trim()
        val expectedCurrency = MarketCountries.findByCode(normalizedCountry).currency
        val cachedMatchesCountryAndCurrency = cached != null &&
            cached.isAvailable &&
            cached.countryCode.equals(normalizedCountry, ignoreCase = true) &&
            cached.currency.equals(expectedCurrency, ignoreCase = true)

        if (!forceRefresh && cachedMatchesCountryAndCurrency && (now - cached!!.lastUpdated) < 60_000L) {
            currentMarketCurrency = cached.currency
            lastFetchUsedCache = false
            return cached
        }

        return try {
            val snapshot = client.fetchPrices(normalizedCountry, forceRefresh = true)
            val resolvedCurrency = snapshot.currency.takeIf { it.isNotBlank() && it != "???" } ?: expectedCurrency
            currentMarketCurrency = resolvedCurrency

            val matchingCache = cached?.takeIf {
                it.countryCode.equals(normalizedCountry, ignoreCase = true) &&
                    it.currency.equals(resolvedCurrency, ignoreCase = true) &&
                    it.isAvailable
            }
            val rawGold24 = snapshot.goldPerGram(24)?.takeIf { it.isFinite() && it > 0.0 }
            val rawGold21 = snapshot.goldPerGram(21)?.takeIf { it.isFinite() && it > 0.0 }
            val rawGold18 = snapshot.goldPerGram(18)?.takeIf { it.isFinite() && it > 0.0 }

            val gold24 = rawGold24
                ?: rawGold21?.let { it * (24.0 / 21.0) }
                ?: rawGold18?.let { it * (24.0 / 18.0) }
                ?: matchingCache?.gold24k
                ?: 0.0
            val gold21 = rawGold21
                ?: rawGold24?.let { it * (21.0 / 24.0) }
                ?: rawGold18?.let { it * (21.0 / 18.0) }
                ?: matchingCache?.gold21k
                ?: 0.0
            val gold18 = rawGold18
                ?: rawGold21?.let { it * (18.0 / 21.0) }
                ?: rawGold24?.let { it * (18.0 / 24.0) }
                ?: matchingCache?.gold18k
                ?: 0.0

            val rawSilver999 = snapshot.silverPerGram(999)?.takeIf { it.isFinite() && it > 0.0 }
            val silver999 = rawSilver999 ?: matchingCache?.silver999 ?: 0.0
            val silver925 = snapshot.silverPerGram(925)?.takeIf { it.isFinite() && it > 0.0 }
                ?: if (silver999 > 0.0) silver999 * 0.925 else (matchingCache?.silver925 ?: 0.0)
            val silver900 = snapshot.silverPerGram(900)?.takeIf { it.isFinite() && it > 0.0 }
                ?: if (silver999 > 0.0) silver999 * 0.900 else (matchingCache?.silver900 ?: 0.0)

            val updatedEntity = LiveMarketRatesEntity(
                id = "singleton_rates",
                gold24k = gold24,
                gold21k = gold21,
                gold18k = gold18,
                silver999 = silver999,
                silver925 = silver925,
                silver900 = silver900,
                currency = resolvedCurrency,
                countryCode = normalizedCountry,
                lastUpdated = now
            )

            if (updatedEntity.isAvailable) {
                dao.insertOrUpdateMarketRates(updatedEntity)
                lastFetchUsedCache = false
            } else {
                lastFetchUsedCache = false
            }
            updatedEntity
        } catch (e: CancellationException) {
            throw e
        } catch (e: ZahabError) {
            if (cachedMatchesCountryAndCurrency) {
                currentMarketCurrency = cached!!.currency
                lastFetchUsedCache = true
                cached
            } else {
                lastFetchUsedCache = false
                LiveMarketRatesEntity(
                    currency = "",
                    countryCode = normalizedCountry,
                    lastUpdated = now
                )
            }
        } catch (e: Exception) {
            if (cachedMatchesCountryAndCurrency) {
                currentMarketCurrency = cached!!.currency
                lastFetchUsedCache = true
                cached
            } else {
                lastFetchUsedCache = false
                LiveMarketRatesEntity(
                    currency = "",
                    countryCode = normalizedCountry,
                    lastUpdated = now
                )
            }
        }
    }
}
