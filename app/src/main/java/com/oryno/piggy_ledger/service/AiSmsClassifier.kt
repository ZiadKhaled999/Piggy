package com.oryno.piggy_ledger.service

import android.content.Context
import android.util.Log
import com.oryno.piggy_ledger.BuildConfig
import com.oryno.piggy_ledger.ai.AiChatRepository
import com.oryno.piggy_ledger.ai.AiSanitizer
import com.oryno.piggy_ledger.ai.ChatMessageRequest
import com.oryno.piggy_ledger.ai.ClerkJwtResolution
import com.oryno.piggy_ledger.ai.GroqRequest
import com.oryno.piggy_ledger.ai.GroqResponse
import com.oryno.piggy_ledger.ai.ResponseFormat
import com.oryno.piggy_ledger.data.CustomCategoryRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class AiSmsClassification(
    @SerialName("is_transaction") val isTransaction: Boolean = true,
    @SerialName("is_promo") val isPromo: Boolean = false,
    val direction: String = "expense",
    @SerialName("action_type") val actionType: String = "UNKNOWN",
    @SerialName("category_key") val categoryKey: String = "other",
    @SerialName("clean_merchant") val cleanMerchant: String? = null,
    val amount: Double? = null,
    val confidence: Double = 0.0
)

sealed class AiSmsClassificationOutcome {
    data class Success(val result: AiSmsClassification) : AiSmsClassificationOutcome()
    data class RetryableFailure(val reason: String) : AiSmsClassificationOutcome()
    data class NonRetryableFailure(val reason: String) : AiSmsClassificationOutcome()
}

object SmsPiiRedactor {
    private val balancePhraseRegex = Regex(
        """(?i)(?:available\s+balance|avail\.?\s*bal|current\s+balance|balance|الرصيد(?:\s+المتاح)?|رصيدك(?:\s+الحالي)?)\s*(?:is|هو|:|=)?\s*(?:EGP|LE|USD|EUR|GBP|SAR|AED|ج\.?م\.?|جم|جنيه|ريال|درهم)?\s*[\d,،]+(?:\.\d{1,2})?\s*(?:EGP|LE|USD|EUR|GBP|SAR|AED|ج\.?م\.?|جم|جنيه|ريال|درهم)?"""
    )
    private val cardTokenRegex = Regex(
        """(?i)(?:card|ending\s*(?:in|with)?|بطاق[ةتك]*)\s*(?:no\.?|رقم|#|:|المنتهي[ةه]?\s*بـ?)?\s*[*xX.\-]*\s*\d{4,}"""
    )
    private val maskedDigitsRegex = Regex("""[*xX]{2,}\s*\d{4}""")
    private val accountNumRegex = Regex(
        """(?i)(?:account|acct|iban|حسابك?)\s*(?:no\.?|number|رقم|#|:)?\s*[*xX.\-]*[A-Za-z0-9]{4,}"""
    )
    private val phoneRegex = Regex("""(?:\+?\d{1,3}[\s-]?)?\b01\d{9}\b|\+\d{8,15}""")
    private val refRegex = Regex("""(?i)\b(?:ref(?:erence)?|rrn|txn|trx|auth)\s*(?:no\.?|id|#|:)?\s*[A-Za-z0-9\-_]{5,}""")
    private val longDigitsRegex = Regex("""\b\d{8,}\b""")
    private val urlRegex = Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE)

    fun redactForAi(rawBody: String): String {
        var text = SmsParser.convertArabicDigitsAndSymbols(rawBody).trim()
        if (text.isEmpty()) return ""
        text = urlRegex.replace(text, "<URL>")
        text = balancePhraseRegex.replace(text, "Balance <BAL>")
        text = cardTokenRegex.replace(text, "Card <CARD>")
        text = maskedDigitsRegex.replace(text, "<CARD>")
        text = accountNumRegex.replace(text, "Account <ACCT>")
        text = phoneRegex.replace(text, "<PHONE>")
        text = refRegex.replace(text, "<REF>")
        text = longDigitsRegex.replace(text, "<NUM_LONG>")
        return text.replace(Regex("""\s+"""), " ").trim().take(600)
    }
}

object AiSmsClassifier {
    private const val TAG = "AiSmsClassifier"

    val builtInCategoryDescriptors: List<Pair<String, String>> = listOf(
        "food" to "Food, restaurants, cafes, groceries, supermarkets, delivery (Talabat, Breadfast, Carrefour)",
        "subscriptions" to "Recurring digital or media subscriptions (Netflix, Spotify, YouTube, Apple, Adobe, gym)",
        "transportation" to "Ride-hailing, taxis, metro, buses, transit (Uber, Careem, InDrive, Swvl)",
        "fuel" to "Gas stations and fuel (TotalEnergies, ChillOut, Mobil, Emarat Misr)",
        "shopping" to "Retail, clothing, electronics, online stores (Amazon, Noon, Zara, IKEA, B.Tech)",
        "utilities" to "Electricity, water, gas, mobile recharge, internet bills (WE, Vodafone, Orange, Etisalat, Fawry bills)",
        "health" to "Pharmacies, clinics, hospitals, labs, medical (El Ezaby, Seif, Alfa Lab)",
        "entertainment" to "Cinema, gaming, events, streaming tickets, outings",
        "travel" to "Flights, hotels, booking, airlines, vacations",
        "education" to "Schools, courses, books, tuition, universities",
        "personal_care" to "Salons, barber, cosmetics, skincare, spa",
        "home" to "Rent, furniture, home maintenance, hardware",
        "work" to "Office expenses, business tools, work purchases",
        "investment" to "Stocks, gold, certificates, Thndr, mutual funds",
        "atm_withdrawal" to "ATM cash withdrawal",
        "credit_card_settlement" to "Credit card bill payment / settlement",
        "transfer" to "Bank transfer, InstaPay P2P transfer, wallet transfer",
        "salary" to "Monthly salary or payroll deposit",
        "freelance" to "Client payment or freelance income",
        "bonus" to "Work bonus or incentive payout",
        "cashback" to "Card or wallet cashback reward credited",
        "refund" to "Purchase refund or transaction reversal",
        "other" to "Only when no category above or custom category fits"
    )

    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    internal fun buildAllowedCategoryMap(customCategories: List<CustomCategoryRecord>): Map<String, String> {
        val allowed = linkedMapOf<String, String>()
        // Put user's custom categories first so prompt highlights them clearly
        for (custom in customCategories) {
            val cleanKey = custom.key.trim()
            if (cleanKey.isNotBlank() && custom.name.isNotBlank()) {
                allowed[cleanKey] = "User custom category: ${custom.name.trim()}"
            }
        }
        for ((key, desc) in builtInCategoryDescriptors) {
            allowed.putIfAbsent(key, desc)
        }
        return allowed
    }

    internal fun buildClassificationPrompt(
        redactedText: String,
        senderLabel: String,
        sourceChannel: String,
        notificationPackage: String?,
        regexBaseline: ParsedSms,
        allowedCategories: Map<String, String>,
        merchantHints: List<MerchantCategoryEntry>,
        promoHints: List<PromoPatternEntry>
    ): Pair<String, String> {
        val categoryBlock = allowedCategories.entries.joinToString("\n") { (key, desc) ->
            "- $key: $desc"
        }

        val merchantHintBlock = if (merchantHints.isNotEmpty()) {
            "\nKnown user merchant rules (prefer if merchant matches):\n" +
                merchantHints.joinToString("\n") { m ->
                    "- \"${m.normalizedMerchant}\" -> category_key=\"${m.categoryKey}\", direction=\"${m.direction}\""
                }
        } else {
            ""
        }

        val promoHintBlock = if (promoHints.isNotEmpty()) {
            "\nExamples of confirmed promos user previously discarded:\n" +
                promoHints.joinToString("\n") { p ->
                    "- [${p.senderOrPackage}] ${p.redactedTemplate.take(100)}"
                }
        } else {
            ""
        }

        val systemPrompt = """
            You are a fast, strict financial SMS and bank app notification classifier.
            Return ONLY a valid JSON object matching this exact schema (no markdown, no explanation, no thinking):
            {
              "is_transaction": boolean,
              "is_promo": boolean,
              "direction": "expense" | "income" | "transfer",
              "action_type": "PURCHASE" | "WITHDRAWAL" | "DEPOSIT" | "TRANSFER_OUT" | "UNKNOWN",
              "category_key": string,
              "clean_merchant": string | null,
              "amount": number | null,
              "confidence": number
            }

            Rules:
            1. Determine if the message describes an actual completed/authorized money movement (is_transaction=true, is_promo=false) OR a marketing/promotional offer, login/OTP/info alert, or spam (is_transaction=false or is_promo=true).
            2. Promotional offers mentioning cashback/discounts/installments you haven't spent yet MUST have is_promo=true and is_transaction=false even if numbers appear.
            3. "category_key" MUST be an exact key from the ALLOWED CATEGORIES list below. Prefer a User custom category if it clearly matches the merchant/context. Use "other" ONLY if there are truly zero clues.
            4. "clean_merchant" should be a short clean merchant/payee/person name (2-40 chars, no card/balance/date clutter), or null if none exists.
            5. "amount" should be the transaction amount (not balance), or null if unavailable.
            6. "confidence" is 0.0 to 1.0 reflecting certainty in both transaction status and category.

            ALLOWED CATEGORIES:
            $categoryBlock$merchantHintBlock$promoHintBlock
        """.trimIndent()

        val userPrompt = buildString {
            appendLine("Channel: $sourceChannel")
            appendLine("Sender/App: ${senderLabel.ifBlank { "Unknown" }}")
            if (!notificationPackage.isNullOrBlank()) {
                appendLine("Package: $notificationPackage")
            }
            appendLine(
                "Regex Baseline: amount=${regexBaseline.amount}, isIncome=${regexBaseline.isIncome}, " +
                    "actionType=${regexBaseline.actionType.name}, merchant=${regexBaseline.merchant}"
            )
            appendLine("Message: $redactedText")
        }.trim()

        return systemPrompt to userPrompt
    }

    internal fun parseAndValidateJson(
        rawContent: String,
        allowedKeys: Set<String>,
        regexBaseline: ParsedSms
    ): AiSmsClassification? {
        val cleaned = AiSanitizer.sanitizeThinking(rawContent)
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val jsonSlice = cleaned.substring(start, end + 1)

        val parsed = try {
            json.decodeFromString<AiSmsClassification>(jsonSlice)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decode AI classification JSON", e)
            return null
        }

        val normalizedCategory = resolveValidCategoryKey(parsed.categoryKey, allowedKeys)
        val normalizedDirection = when (parsed.direction.trim().lowercase()) {
            "income" -> "income"
            "transfer" -> "transfer"
            else -> "expense"
        }
        val normalizedAction = when (parsed.actionType.trim().uppercase()) {
            "PURCHASE" -> SmsActionType.PURCHASE.name
            "WITHDRAWAL" -> SmsActionType.WITHDRAWAL.name
            "DEPOSIT" -> SmsActionType.DEPOSIT.name
            "TRANSFER_OUT" -> SmsActionType.TRANSFER_OUT.name
            else -> regexBaseline.actionType.name
        }
        val cleanMerch = parsed.cleanMerchant
            ?.trim()
            ?.replace("|", " ")
            ?.replace(Regex("""\s+"""), " ")
            ?.take(60)
            ?.takeIf { it.length >= 2 && !it.equals("null", ignoreCase = true) }

        val validAmount = parsed.amount?.takeIf { it.isFinite() && it > 0.0 }
        val clampedConfidence = parsed.confidence.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 0.0

        return AiSmsClassification(
            isTransaction = parsed.isTransaction && !parsed.isPromo,
            isPromo = parsed.isPromo,
            direction = normalizedDirection,
            actionType = normalizedAction,
            categoryKey = normalizedCategory,
            cleanMerchant = cleanMerch,
            amount = validAmount,
            confidence = clampedConfidence
        )
    }

    internal fun resolveValidCategoryKey(rawKey: String, allowedKeys: Set<String>): String {
        val candidate = rawKey.trim()
        if (candidate.isEmpty()) return "other"
        allowedKeys.firstOrNull { it.equals(candidate, ignoreCase = true) }?.let { return it }

        val stripped = candidate
            .removePrefix("cat_")
            .removePrefix("CAT_")
            .trim()
        allowedKeys.firstOrNull {
            it.equals(stripped, ignoreCase = true) ||
                it.removePrefix("cat_").equals(stripped, ignoreCase = true)
        }?.let { return it }

        return "other"
    }

    suspend fun classify(
        context: Context,
        rawBody: String,
        senderLabel: String,
        sourceChannel: String,
        notificationPackage: String?,
        regexBaseline: ParsedSms,
        customCategories: List<CustomCategoryRecord>,
        merchantHints: List<MerchantCategoryEntry>,
        promoHints: List<PromoPatternEntry>
    ): AiSmsClassificationOutcome = withContext(Dispatchers.IO) {
        val redacted = SmsPiiRedactor.redactForAi(rawBody)
        if (redacted.isBlank()) {
            return@withContext AiSmsClassificationOutcome.NonRetryableFailure("Empty message after redaction")
        }

        val allowedMap = buildAllowedCategoryMap(customCategories)
        val (systemPrompt, userPrompt) = buildClassificationPrompt(
            redactedText = redacted,
            senderLabel = senderLabel,
            sourceChannel = sourceChannel,
            notificationPackage = notificationPackage,
            regexBaseline = regexBaseline,
            allowedCategories = allowedMap,
            merchantHints = merchantHints,
            promoHints = promoHints
        )

        val requestPayload = GroqRequest(
            model = AiChatRepository.DEEPSEEK_CHAT_MODEL,
            messages = listOf(
                ChatMessageRequest(role = "system", content = systemPrompt),
                ChatMessageRequest(role = "user", content = userPrompt)
            ),
            temperature = 0.0,
            maxTokens = 180,
            topP = 1.0,
            stream = false,
            responseFormat = ResponseFormat(type = "json_object")
        )
        val requestJson = json.encodeToString(requestPayload)

        var forceRefresh = false
        for (attempt in 0..1) {
            val tokenRes = AiChatRepository.fetchActiveClerkJwtDetailed(context, forceRefresh = forceRefresh)
            val jwt = when (tokenRes) {
                is ClerkJwtResolution.Token -> tokenRes.jwt
                is ClerkJwtResolution.SessionHydratingTimeout ->
                    return@withContext AiSmsClassificationOutcome.RetryableFailure("Clerk session hydrating")
                is ClerkJwtResolution.FetchFailed ->
                    return@withContext if (tokenRes.isNetworkError) {
                        AiSmsClassificationOutcome.RetryableFailure(tokenRes.message)
                    } else {
                        AiSmsClassificationOutcome.RetryableFailure(tokenRes.message)
                    }
                is ClerkJwtResolution.SignedOut ->
                    return@withContext AiSmsClassificationOutcome.NonRetryableFailure("User signed out")
            }

            try {
                val request = Request.Builder()
                    .url(AiChatRepository.DEFAULT_GATEWAY_URL)
                    .addHeader("Authorization", "Bearer $jwt")
                    .addHeader("Content-Type", "application/json")
                    .addHeader("User-Agent", "PiggyLedger-Android/${BuildConfig.VERSION_NAME}")
                    .post(requestJson.toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    val code = response.code
                    val respBody = response.body?.string().orEmpty()
                    if (code == 401 && attempt == 0) {
                        forceRefresh = true
                        return@use
                    }
                    if (!response.isSuccessful) {
                        return@withContext if (code == 429 || code >= 500) {
                            AiSmsClassificationOutcome.RetryableFailure("HTTP $code from AI gateway")
                        } else {
                            AiSmsClassificationOutcome.NonRetryableFailure("HTTP $code from AI gateway")
                        }
                    }

                    val content = extractContentFromGatewayBody(respBody)
                        ?: return@withContext AiSmsClassificationOutcome.NonRetryableFailure("Empty AI gateway response")

                    val parsed = parseAndValidateJson(content, allowedMap.keys, regexBaseline)
                        ?: return@withContext AiSmsClassificationOutcome.NonRetryableFailure("Unparseable AI JSON output")

                    return@withContext AiSmsClassificationOutcome.Success(parsed)
                }
            } catch (e: IOException) {
                return@withContext AiSmsClassificationOutcome.RetryableFailure(e.message ?: "Network IO error")
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error calling AI SMS classifier", e)
                return@withContext AiSmsClassificationOutcome.NonRetryableFailure(e.message ?: "Unexpected error")
            }
        }

        AiSmsClassificationOutcome.RetryableFailure("Auth refresh failed")
    }

    private fun extractContentFromGatewayBody(rawBody: String): String? {
        if (rawBody.isBlank()) return null
        return try {
            val groqResp = json.decodeFromString<GroqResponse>(rawBody)
            groqResp.choices.firstOrNull()?.message?.content?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            rawBody.takeIf { it.trimStart().startsWith("{") }
        }
    }
}
