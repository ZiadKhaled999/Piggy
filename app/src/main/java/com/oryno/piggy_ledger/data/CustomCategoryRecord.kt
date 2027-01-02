package com.oryno.piggy_ledger.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CustomCategoryRecord(
    val key: String,
    val name: String,
    val iconName: String = "Star"
)

object CustomCategoryStorage {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun decode(raw: String?): List<CustomCategoryRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString<List<CustomCategoryRecord>>(raw)
                .filter { it.key.isNotBlank() && it.name.isNotBlank() }
                .distinctBy { it.key.lowercase() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encode(items: List<CustomCategoryRecord>): String {
        val cleaned = items
            .filter { it.key.isNotBlank() && it.name.isNotBlank() }
            .distinctBy { it.key.lowercase() }
        return json.encodeToString(cleaned)
    }

    fun normalizeCustomKey(name: String): String {
        val slug = name.trim()
            .lowercase()
            .replace(Regex("""\s+"""), "_")
            .replace(Regex("""[^\p{L}\p{N}_]"""), "")
            .trim('_')
        val safeSlug = slug.ifBlank { "category_${System.currentTimeMillis()}" }
        return if (safeSlug.startsWith("custom_")) safeSlug else "custom_$safeSlug"
    }
}
