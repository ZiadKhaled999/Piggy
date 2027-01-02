package com.oryno.piggy_ledger.service

import android.content.Context
import android.util.Log
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

@Serializable
data class PromoPatternEntry(
    val fingerprint: String,
    val senderOrPackage: String,
    val redactedTemplate: String,
    val keywords: List<String> = emptyList(),
    val aiPredictedPromo: Boolean = false,
    val aiConfidence: Double = 0.0,
    val discardCount: Int = 0,
    val acceptedCount: Int = 0,
    val status: String = STATUS_LEARNING,
    val lastReportedMilestone: String = "",
    val lastSeenAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_LEARNING = "learning"
        const val STATUS_CONFIRMED_PROMO = "confirmed_promo"
        const val STATUS_REVERTED_REAL = "reverted_real"
    }
}

@Serializable
data class MerchantCategoryEntry(
    val normalizedMerchant: String,
    val aliasesSeen: List<String> = emptyList(),
    val categoryKey: String,
    val direction: String = "expense",
    val actionType: String = "PURCHASE",
    val source: String = SOURCE_AI_HIGH_CONFIDENCE,
    val hitCount: Int = 1,
    val lastReportedSignature: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val SOURCE_USER_OVERRIDE = "user_override"
        const val SOURCE_AI_HIGH_CONFIDENCE = "ai_high_confidence"
    }
}

@Serializable
data class ParserMemoryData(
    val version: Int = 1,
    val promoPatterns: List<PromoPatternEntry> = emptyList(),
    val merchantRules: List<MerchantCategoryEntry> = emptyList(),
    val userEditedTxIds: List<String> = emptyList(),
    val aiEnrichedRowIds: List<String> = emptyList()
)

class ParserMemoryManager internal constructor(
    private val storageFile: File,
    private val eventSink: (String, Map<String, Any?>) -> Unit = { name, props ->
        PiggyAnalytics.trackEvent(name, props)
    }
) {
    companion object {
        const val MEMORY_FILE_NAME = "parser_memory.json"
        const val PROMO_CONFIRM_DISCARD_THRESHOLD = 3
        private const val MAX_PROMO_ENTRIES = 250
        private const val MAX_MERCHANT_ENTRIES = 400
        private const val MAX_TRACKED_ROW_IDS = 500
        private const val TAG = "ParserMemoryManager"

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = false
        }

        private val mutex = Mutex()

        @Volatile
        private var appInstance: ParserMemoryManager? = null

        fun getInstance(context: Context): ParserMemoryManager {
            return appInstance ?: synchronized(this) {
                appInstance ?: ParserMemoryManager(
                    File(context.applicationContext.filesDir, MEMORY_FILE_NAME)
                ).also { appInstance = it }
            }
        }

        private val genericMerchantPlaceholders = setOf(
            "card / bank transaction",
            "incoming transfer",
            "atm cash withdrawal",
            "unknown",
            "other",
            "transaction",
            "payment",
            "transfer"
        )

        private val stopWords = setOf(
            "the", "and", "for", "with", "your", "you", "from", "this", "that", "card",
            "account", "amount", "balance", "available", "date", "time", "egp", "usd",
            "eur", "gbp", "sar", "aed", "num", "card", "acct", "phone", "url", "ref",
            "من", "في", "على", "الى", "إلى", "عن", "مع", "تم", "مبلغ", "رصيد", "الرصيد",
            "حساب", "حسابك", "بطاقة", "بطاقتك", "جنيه", "جم", "ريال", "درهم", "يوم"
        )

        internal fun scrubSensitiveTemplate(rawBody: String): String {
            var s = SmsParser.convertArabicDigitsAndSymbols(rawBody).trim()
            if (s.isEmpty()) return ""
            // URLs
            s = s.replace(Regex("""https?://\S+|www\.\S+""", RegexOption.IGNORE_CASE), "<URL>")
            // Masked card / account references like ****1234 or card 1234
            s = s.replace(Regex("""(?i)(?:card|acct|account|ending\s*(?:in|with)?|بطاق[ةتك]*|حسابك?)\s*(?:no\.?|رقم|#|:)?\s*[*xX.\-]*\d{4,}"""), "<CARD>")
            s = s.replace(Regex("""[*xX]{2,}\d{4}"""), "<CARD>")
            // Phone numbers (Egyptian / international)
            s = s.replace(Regex("""(?:\+?\d{1,3}[\s-]?)?\b01\d{9}\b|\+\d{8,15}"""), "<PHONE>")
            // Dates
            s = s.replace(Regex("""\b\d{1,4}[/-]\d{1,2}(?:[/-]\d{1,4})?\b"""), "<DATE>")
            // Reference IDs
            s = s.replace(Regex("""(?i)\b(?:ref(?:erence)?|rrn|txn|id)\s*[:#]?\s*[A-Za-z0-9\-_]{5,}"""), "<REF>")
            // Long account/IBAN numbers (6+ digits)
            s = s.replace(Regex("""\b\d{6,}\b"""), "<ACCT>")
            // Standalone remaining numbers/amounts
            s = s.replace(Regex("""\b\d+(?:[,،.]\d+)?\b"""), "<NUM>")
            // Collapse whitespace
            s = s.replace(Regex("""\s+"""), " ").trim()
            return s.take(240)
        }

        internal fun extractKeywords(redactedTemplate: String): List<String> {
            return redactedTemplate
                .lowercase()
                .replace(Regex("""<[a-z]+>"""), " ")
                .split(Regex("""[^\p{L}\p{N}]+"""))
                .map { it.trim() }
                .filter { it.length >= 3 && it !in stopWords }
                .distinct()
                .take(12)
        }

        internal fun buildFingerprint(senderOrPackage: String, redactedTemplate: String): String {
            val cleanSender = senderOrPackage.trim().lowercase().replace(Regex("""\s+"""), "")
            val payload = "$cleanSender|${redactedTemplate.lowercase()}"
            val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
            return digest.take(8).joinToString("") { "%02x".format(it) }
        }

        internal fun normalizeMerchantKey(rawMerchant: String): String {
            val withoutPrefix = if (rawMerchant.contains("|")) {
                rawMerchant.substringAfter("|")
            } else {
                rawMerchant
            }
            val cleaned = SmsParser.convertArabicDigitsAndSymbols(withoutPrefix)
                .lowercase()
                .replace(Regex("""^(?:pos|atm|purchase at|paid at|transfer to|from|شراء من|طرف تاجر|لدى)\s+"""), "")
                .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (cleaned.length < 2) return ""
            if (cleaned in genericMerchantPlaceholders) return ""
            if (cleaned.all { it.isDigit() }) return ""
            return cleaned.take(64)
        }

        private fun jaccardSimilarity(a: List<String>, b: List<String>): Double {
            if (a.isEmpty() || b.isEmpty()) return 0.0
            val setA = a.toSet()
            val setB = b.toSet()
            val intersection = setA.intersect(setB).size
            if (intersection < 3) return 0.0
            val union = setA.union(setB).size
            return if (union == 0) 0.0 else intersection.toDouble() / union.toDouble()
        }
    }

    private fun readUnsafe(): ParserMemoryData {
        if (!storageFile.exists()) return ParserMemoryData()
        return try {
            val text = storageFile.readText(Charsets.UTF_8)
            if (text.isBlank()) ParserMemoryData()
            else json.decodeFromString<ParserMemoryData>(text)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read parser_memory.json, resetting cleanly", e)
            ParserMemoryData()
        }
    }

    private fun writeUnsafe(data: ParserMemoryData) {
        try {
            storageFile.parentFile?.mkdirs()
            val temp = File(storageFile.parentFile, "${storageFile.name}.tmp")
            temp.writeText(json.encodeToString(data), Charsets.UTF_8)
            if (!temp.renameTo(storageFile)) {
                storageFile.writeText(json.encodeToString(data), Charsets.UTF_8)
                temp.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist parser_memory.json", e)
        }
    }

    suspend fun isConfirmedPromo(senderOrPackage: String, rawBody: String): Boolean = mutex.withLock {
        val data = readUnsafe()
        if (data.promoPatterns.isEmpty()) return@withLock false
        val template = scrubSensitiveTemplate(rawBody)
        if (template.isBlank()) return@withLock false
        val fp = buildFingerprint(senderOrPackage, template)
        val incomingKeywords = extractKeywords(template)
        val normalizedSender = senderOrPackage.trim().lowercase()

        data.promoPatterns.any { entry ->
            entry.status == PromoPatternEntry.STATUS_CONFIRMED_PROMO && (
                entry.fingerprint == fp || (
                    entry.senderOrPackage.trim().lowercase() == normalizedSender &&
                        jaccardSimilarity(entry.keywords, incomingKeywords) >= 0.72
                )
            )
        }
    }

    suspend fun recordAiPromoSignal(
        senderOrPackage: String,
        rawBody: String,
        aiPredictedPromo: Boolean,
        aiConfidence: Double
    ) = mutex.withLock {
        val template = scrubSensitiveTemplate(rawBody)
        if (template.isBlank()) return@withLock
        val fp = buildFingerprint(senderOrPackage, template)
        val keywords = extractKeywords(template)
        val now = System.currentTimeMillis()

        val data = readUnsafe()
        val list = data.promoPatterns.toMutableList()
        val idx = list.indexOfFirst { it.fingerprint == fp }
        if (idx >= 0) {
            val existing = list[idx]
            list[idx] = existing.copy(
                aiPredictedPromo = existing.aiPredictedPromo || aiPredictedPromo,
                aiConfidence = maxOf(existing.aiConfidence, aiConfidence),
                lastSeenAt = now
            )
        } else {
            list.add(
                0,
                PromoPatternEntry(
                    fingerprint = fp,
                    senderOrPackage = senderOrPackage.trim().take(80),
                    redactedTemplate = template,
                    keywords = keywords,
                    aiPredictedPromo = aiPredictedPromo,
                    aiConfidence = aiConfidence,
                    lastSeenAt = now
                )
            )
        }
        writeUnsafe(data.copy(promoPatterns = list.take(MAX_PROMO_ENTRIES)))
    }

    suspend fun recordPendingDiscard(
        senderOrPackage: String,
        rawBody: String,
        sourceChannel: String,
        isDuplicateDiscard: Boolean,
        aiSuspectedPromo: Boolean = false,
        aiConfidence: Double = 0.0
    ): PromoPatternEntry? {
        if (isDuplicateDiscard) return null
        val template = scrubSensitiveTemplate(rawBody)
        if (template.isBlank()) return null
        val fp = buildFingerprint(senderOrPackage, template)
        val keywords = extractKeywords(template)
        val now = System.currentTimeMillis()

        var milestoneToReport: PromoPatternEntry? = null

        mutex.withLock {
            val data = readUnsafe()
            val list = data.promoPatterns.toMutableList()
            val idx = list.indexOfFirst { it.fingerprint == fp }
            val current = if (idx >= 0) list[idx] else PromoPatternEntry(
                fingerprint = fp,
                senderOrPackage = senderOrPackage.trim().take(80),
                redactedTemplate = template,
                keywords = keywords,
                aiPredictedPromo = aiSuspectedPromo,
                aiConfidence = aiConfidence
            )

            val newDiscards = current.discardCount + 1
            val shouldPromote = newDiscards >= PROMO_CONFIRM_DISCARD_THRESHOLD && current.acceptedCount == 0
            val newStatus = when {
                shouldPromote -> PromoPatternEntry.STATUS_CONFIRMED_PROMO
                current.status == PromoPatternEntry.STATUS_REVERTED_REAL && newDiscards >= PROMO_CONFIRM_DISCARD_THRESHOLD + 2 ->
                    PromoPatternEntry.STATUS_CONFIRMED_PROMO
                else -> current.status
            }

            val updated = current.copy(
                aiPredictedPromo = current.aiPredictedPromo || aiSuspectedPromo,
                aiConfidence = maxOf(current.aiConfidence, aiConfidence),
                discardCount = newDiscards,
                status = newStatus,
                lastSeenAt = now,
                lastReportedMilestone = if (
                    newStatus == PromoPatternEntry.STATUS_CONFIRMED_PROMO &&
                    current.lastReportedMilestone != PromoPatternEntry.STATUS_CONFIRMED_PROMO
                ) {
                    milestoneToReport = current.copy(
                        discardCount = newDiscards,
                        status = newStatus,
                        lastSeenAt = now
                    )
                    PromoPatternEntry.STATUS_CONFIRMED_PROMO
                } else {
                    current.lastReportedMilestone
                }
            )

            if (idx >= 0) {
                list[idx] = updated
            } else {
                list.add(0, updated)
            }
            writeUnsafe(data.copy(promoPatterns = list.take(MAX_PROMO_ENTRIES)))
        }

        milestoneToReport?.let { entry ->
            emitPromoSignal(entry, sourceChannel)
        }
        return milestoneToReport
    }

    suspend fun recordPendingAccepted(
        senderOrPackage: String,
        rawBody: String,
        sourceChannel: String
    ) {
        val template = scrubSensitiveTemplate(rawBody)
        if (template.isBlank()) return
        val fp = buildFingerprint(senderOrPackage, template)
        val now = System.currentTimeMillis()
        var revertedEntryToReport: PromoPatternEntry? = null

        mutex.withLock {
            val data = readUnsafe()
            val list = data.promoPatterns.toMutableList()
            val idx = list.indexOfFirst { it.fingerprint == fp }
            if (idx < 0) return@withLock

            val existing = list[idx]
            val newAccepted = existing.acceptedCount + 1
            val wasConfirmedOrSuspected = existing.status == PromoPatternEntry.STATUS_CONFIRMED_PROMO ||
                existing.aiPredictedPromo
            val newStatus = if (wasConfirmedOrSuspected) {
                PromoPatternEntry.STATUS_REVERTED_REAL
            } else {
                existing.status
            }
            val shouldEmit = wasConfirmedOrSuspected &&
                existing.lastReportedMilestone != PromoPatternEntry.STATUS_REVERTED_REAL

            val updated = existing.copy(
                acceptedCount = newAccepted,
                status = newStatus,
                lastReportedMilestone = if (shouldEmit) PromoPatternEntry.STATUS_REVERTED_REAL else existing.lastReportedMilestone,
                lastSeenAt = now
            )
            list[idx] = updated
            writeUnsafe(data.copy(promoPatterns = list))

            if (shouldEmit) {
                revertedEntryToReport = updated
            }
        }

        revertedEntryToReport?.let { entry ->
            emitPromoSignal(entry, sourceChannel)
        }
    }

    suspend fun lookupMerchantRule(rawMerchant: String): MerchantCategoryEntry? = mutex.withLock {
        val key = normalizeMerchantKey(rawMerchant)
        if (key.isEmpty()) return@withLock null
        val data = readUnsafe()
        data.merchantRules.firstOrNull { entry ->
            entry.normalizedMerchant == key ||
                entry.aliasesSeen.any { alias -> normalizeMerchantKey(alias) == key }
        }
    }

    suspend fun recordMerchantRule(
        rawMerchant: String,
        categoryKey: String,
        direction: String,
        actionType: String,
        source: String,
        previousCategoryKey: String? = null
    ) {
        val normKey = normalizeMerchantKey(rawMerchant)
        if (normKey.isEmpty()) return
        val cleanCat = categoryKey.trim()
        if (cleanCat.isBlank()) return
        val now = System.currentTimeMillis()
        var eventPropsToEmit: Map<String, Any?>? = null

        mutex.withLock {
            val data = readUnsafe()
            val list = data.merchantRules.toMutableList()
            val idx = list.indexOfFirst { it.normalizedMerchant == normKey }
            val existing = if (idx >= 0) list[idx] else null

            // User override always wins over automatic AI classification
            if (existing != null &&
                existing.source == MerchantCategoryEntry.SOURCE_USER_OVERRIDE &&
                source == MerchantCategoryEntry.SOURCE_AI_HIGH_CONFIDENCE
            ) {
                val updatedHit = existing.copy(hitCount = existing.hitCount + 1, updatedAt = now)
                list[idx] = updatedHit
                writeUnsafe(data.copy(merchantRules = list))
                return@withLock
            }

            val cleanAlias = rawMerchant.substringAfter("|").trim().take(60)
            val aliases = ((existing?.aliasesSeen ?: emptyList()) + cleanAlias)
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
                .takeLast(5)

            val signature = "$cleanCat|$source|$direction"
            val shouldReport = existing == null || existing.lastReportedSignature != signature
            val prevCatForReport = previousCategoryKey ?: existing?.categoryKey
            val newHitCount = (existing?.hitCount ?: 0) + 1

            val updated = MerchantCategoryEntry(
                normalizedMerchant = normKey,
                aliasesSeen = aliases,
                categoryKey = cleanCat,
                direction = direction,
                actionType = actionType,
                source = source,
                hitCount = newHitCount,
                lastReportedSignature = if (shouldReport) signature else existing?.lastReportedSignature.orEmpty(),
                updatedAt = now
            )

            if (idx >= 0) {
                list[idx] = updated
            } else {
                list.add(0, updated)
            }
            writeUnsafe(data.copy(merchantRules = list.take(MAX_MERCHANT_ENTRIES)))

            if (shouldReport) {
                eventPropsToEmit = buildMap {
                    put("rule_type", "merchant_category")
                    put("rule_source", source)
                    put("merchant_normalized", normKey)
                    put("category_key", cleanCat)
                    if (!prevCatForReport.isNullOrBlank() && prevCatForReport != cleanCat) {
                        put("previous_category_key", prevCatForReport)
                    }
                    put("direction", direction)
                    put("action_type", actionType)
                    put("hit_count", newHitCount)
                }
            }
        }

        eventPropsToEmit?.let { props ->
            eventSink("parser_learning_signal", props)
        }
    }

    suspend fun markTransactionUserEdited(txId: String) = mutex.withLock {
        if (txId.isBlank()) return@withLock
        val data = readUnsafe()
        val updated = (listOf(txId) + data.userEditedTxIds)
            .distinct()
            .take(MAX_TRACKED_ROW_IDS)
        writeUnsafe(data.copy(userEditedTxIds = updated))
    }

    suspend fun isTransactionUserEdited(txId: String): Boolean = mutex.withLock {
        if (txId.isBlank()) return@withLock false
        readUnsafe().userEditedTxIds.contains(txId)
    }

    suspend fun markRowAiEnriched(rowId: String) = mutex.withLock {
        if (rowId.isBlank()) return@withLock
        val data = readUnsafe()
        val updated = (listOf(rowId) + data.aiEnrichedRowIds)
            .distinct()
            .take(MAX_TRACKED_ROW_IDS)
        writeUnsafe(data.copy(aiEnrichedRowIds = updated))
    }

    suspend fun isRowAiEnriched(rowId: String): Boolean = mutex.withLock {
        if (rowId.isBlank()) return@withLock false
        readUnsafe().aiEnrichedRowIds.contains(rowId)
    }

    suspend fun getPromptHints(maxMerchants: Int = 10, maxPromos: Int = 5): Pair<List<MerchantCategoryEntry>, List<PromoPatternEntry>> = mutex.withLock {
        val data = readUnsafe()
        val topMerchants = data.merchantRules
            .sortedByDescending { (if (it.source == MerchantCategoryEntry.SOURCE_USER_OVERRIDE) 1_000_000L else 0L) + it.updatedAt }
            .take(maxMerchants)
        val topPromos = data.promoPatterns
            .filter { it.status == PromoPatternEntry.STATUS_CONFIRMED_PROMO }
            .sortedByDescending { it.lastSeenAt }
            .take(maxPromos)
        topMerchants to topPromos
    }

    internal suspend fun readSnapshotForTesting(): ParserMemoryData = mutex.withLock {
        readUnsafe()
    }

    private fun emitPromoSignal(entry: PromoPatternEntry, sourceChannel: String) {
        eventSink(
            "parser_learning_signal",
            mapOf(
                "rule_type" to "promo_pattern",
                "rule_status" to entry.status,
                "source_channel" to sourceChannel,
                "sender_or_package" to entry.senderOrPackage,
                "pattern_fingerprint" to entry.fingerprint,
                "redacted_template" to entry.redactedTemplate,
                "pattern_keywords" to entry.keywords.joinToString(","),
                "ai_predicted_promo" to entry.aiPredictedPromo,
                "ai_confidence" to entry.aiConfidence,
                "discard_count" to entry.discardCount,
                "accepted_count" to entry.acceptedCount
            )
        )
    }
}
