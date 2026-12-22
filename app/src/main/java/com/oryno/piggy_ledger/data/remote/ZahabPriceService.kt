package com.oryno.piggy_ledger.data.remote

import android.util.Log
import com.oryno.piggy_ledger.data.ApiClient
import com.oryno.piggy_ledger.ui.wealth.MarketCountries
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class ZahabMcpRequest(
    val name: String,
    val arguments: Map<String, String> = emptyMap()
)

@Serializable
data class ZahabMcpContent(
    val type: String = "text",
    val text: String = ""
)

@Serializable
data class ZahabMcpResponse(
    val content: List<ZahabMcpContent> = emptyList()
)

data class LiveGoldPrices(
    val price24k: Double,
    val price21k: Double,
    val price18k: Double,
    val currency: String = "EGP",
    val timestamp: Long = System.currentTimeMillis(),
    val isLive: Boolean = true,
    val rawText: String = ""
)

data class LiveSilverPrices(
    val pricePerGram: Double,
    val currency: String = "EGP",
    val timestamp: Long = System.currentTimeMillis(),
    val isLive: Boolean = true,
    val rawText: String = ""
)

object ZahabPriceService {
    private const val BASE_URL = "https://zahabprice.com"
    private const val TAG = "MarketRateService"
    private const val CACHE_DURATION_MS = 50_000L // 50 seconds cache requirement

    private data class CachedEntry<T>(val value: T, val fetchedAtMs: Long)

    private val cachedGoldPricesByCountry = ConcurrentHashMap<String, CachedEntry<LiveGoldPrices>>()
    private val cachedSilverPricesByCountry = ConcurrentHashMap<String, CachedEntry<LiveSilverPrices>>()

    // Default fallback rates (EGP) in case device is offline or endpoint fails
    val FALLBACK_GOLD = LiveGoldPrices(
        price24k = 4120.0,
        price21k = 3605.0,
        price18k = 3090.0,
        currency = "EGP",
        isLive = false,
        rawText = "Market fallback rates"
    )

    val FALLBACK_SILVER = LiveSilverPrices(
        pricePerGram = 52.0,
        currency = "EGP",
        isLive = false,
        rawText = "Market fallback rates"
    )

    private fun resolveCurrency(countryCode: String): String =
        MarketCountries.findByCode(countryCode).currency

    private fun fallbackGoldFor(currency: String): LiveGoldPrices =
        if (currency == FALLBACK_GOLD.currency) {
            FALLBACK_GOLD
        } else {
            FALLBACK_GOLD.copy(currency = currency, isLive = false)
        }

    private fun fallbackSilverFor(currency: String): LiveSilverPrices =
        if (currency == FALLBACK_SILVER.currency) {
            FALLBACK_SILVER
        } else {
            FALLBACK_SILVER.copy(currency = currency, isLive = false)
        }

    suspend fun getGoldPrice(countryCode: String = "EG", forceRefresh: Boolean = false): LiveGoldPrices {
        val normalizedCountry = countryCode.trim().uppercase(Locale.US).ifBlank { "EG" }
        val currency = resolveCurrency(normalizedCountry)
        val now = System.currentTimeMillis()
        val cached = cachedGoldPricesByCountry[normalizedCountry]
        if (!forceRefresh && cached != null && (now - cached.fetchedAtMs) < CACHE_DURATION_MS) {
            return cached.value
        }

        return try {
            val response: ZahabMcpResponse = ApiClient.ktorClient.post(BASE_URL) {
                contentType(ContentType.Application.Json)
                setBody(
                    ZahabMcpRequest(
                        name = "get_gold_price",
                        arguments = mapOf("country" to normalizedCountry)
                    )
                )
            }.body()

            val textContent = response.content.firstOrNull()?.text.orEmpty()
            val parsed = if (textContent.isNotBlank()) {
                parseGoldPrices(textContent, currency)
            } else {
                fallbackGoldFor(currency)
            }
            cachedGoldPricesByCountry[normalizedCountry] = CachedEntry(parsed, System.currentTimeMillis())
            parsed
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch market gold price", e)
            cached?.value ?: fallbackGoldFor(currency)
        }
    }

    suspend fun getSilverPrice(countryCode: String = "EG", forceRefresh: Boolean = false): LiveSilverPrices {
        val normalizedCountry = countryCode.trim().uppercase(Locale.US).ifBlank { "EG" }
        val currency = resolveCurrency(normalizedCountry)
        val now = System.currentTimeMillis()
        val cached = cachedSilverPricesByCountry[normalizedCountry]
        if (!forceRefresh && cached != null && (now - cached.fetchedAtMs) < CACHE_DURATION_MS) {
            return cached.value
        }

        return try {
            val response: ZahabMcpResponse = ApiClient.ktorClient.post(BASE_URL) {
                contentType(ContentType.Application.Json)
                setBody(
                    ZahabMcpRequest(
                        name = "get_silver_price",
                        arguments = mapOf("country" to normalizedCountry)
                    )
                )
            }.body()

            val textContent = response.content.firstOrNull()?.text.orEmpty()
            val parsed = if (textContent.isNotBlank()) {
                parseSilverPrices(textContent, currency)
            } else {
                fallbackSilverFor(currency)
            }
            cachedSilverPricesByCountry[normalizedCountry] = CachedEntry(parsed, System.currentTimeMillis())
            parsed
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch market silver price", e)
            cached?.value ?: fallbackSilverFor(currency)
        }
    }

    internal fun parseGoldPrices(text: String, currency: String = "EGP"): LiveGoldPrices {
        var p24 = 0.0
        var p21 = 0.0
        var p18 = 0.0

        // Match 24K / 24k pattern
        val regex24 = Regex("""24\s*(?:k|karat)?\s*[:=\-]?\s*([0-9,]+(?:\.[0-9]+)?)""", RegexOption.IGNORE_CASE)
        val regex21 = Regex("""21\s*(?:k|karat)?\s*[:=\-]?\s*([0-9,]+(?:\.[0-9]+)?)""", RegexOption.IGNORE_CASE)
        val regex18 = Regex("""18\s*(?:k|karat)?\s*[:=\-]?\s*([0-9,]+(?:\.[0-9]+)?)""", RegexOption.IGNORE_CASE)

        regex24.find(text)?.groupValues?.get(1)?.let { raw ->
            val v = raw.replace(",", "").toDoubleOrNull()
            if (v != null && v.isFinite() && v > 0.0) p24 = v
        }
        regex21.find(text)?.groupValues?.get(1)?.let { raw ->
            val v = raw.replace(",", "").toDoubleOrNull()
            if (v != null && v.isFinite() && v > 0.0) p21 = v
        }
        regex18.find(text)?.groupValues?.get(1)?.let { raw ->
            val v = raw.replace(",", "").toDoubleOrNull()
            if (v != null && v.isFinite() && v > 0.0) p18 = v
        }

        // If specific Karats were found
        if (p24 > 0.0 || p21 > 0.0 || p18 > 0.0) {
            if (p21 > 0.0 && p24 == 0.0) p24 = p21 * (24.0 / 21.0)
            if (p24 > 0.0 && p21 == 0.0) p21 = p24 * (21.0 / 24.0)
            if (p21 > 0.0 && p18 == 0.0) p18 = p21 * (18.0 / 21.0)

            return LiveGoldPrices(
                price24k = p24,
                price21k = p21,
                price18k = p18,
                currency = currency,
                isLive = true,
                rawText = text
            )
        }

        // Alternative generic positive numbers extractor without EGP-only magnitude thresholds
        val numbers = Regex("""(?<![\d.])([0-9,]+(?:\.[0-9]+)?)""")
            .findAll(text)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .filter { it.isFinite() && it > 0.0 }
            .toList()

        return if (numbers.isNotEmpty()) {
            val primary = numbers.first()
            LiveGoldPrices(
                price24k = primary * (24.0 / 21.0),
                price21k = primary,
                price18k = primary * (18.0 / 21.0),
                currency = currency,
                isLive = true,
                rawText = text
            )
        } else {
            fallbackGoldFor(currency)
        }
    }

    internal fun parseSilverPrices(text: String, currency: String = "EGP"): LiveSilverPrices {
        val numbers = Regex("""(?<![\d.])([0-9,]+(?:\.[0-9]+)?)""")
            .findAll(text)
            .mapNotNull { it.groupValues[1].replace(",", "").toDoubleOrNull() }
            .filter { it.isFinite() && it > 0.0 }
            .toList()

        val price = numbers.firstOrNull()
        return if (price != null) {
            LiveSilverPrices(
                pricePerGram = price,
                currency = currency,
                isLive = true,
                rawText = text
            )
        } else {
            fallbackSilverFor(currency)
        }
    }
}
