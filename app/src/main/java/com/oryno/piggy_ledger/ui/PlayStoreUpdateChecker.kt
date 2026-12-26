package com.oryno.piggy_ledger.ui

import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

sealed class PlayUpdateCheckResult {
    abstract val installedVersionName: String

    data class UpdateAvailable(
        override val installedVersionName: String,
        val storeVersionName: String? = null,
        val availableVersionCode: Int? = null,
        val isInProgress: Boolean = false,
        val source: String
    ) : PlayUpdateCheckResult()

    data class UpToDate(
        override val installedVersionName: String,
        val storeVersionName: String? = null,
        val isAheadOfPlayStore: Boolean = false,
        val source: String
    ) : PlayUpdateCheckResult()

    data class UnableToCheck(
        override val installedVersionName: String,
        val reason: String
    ) : PlayUpdateCheckResult()
}

internal enum class PlayCoreStatus {
    UPDATE_AVAILABLE,
    IN_PROGRESS,
    UPDATE_NOT_AVAILABLE,
    UNKNOWN,
    UNAVAILABLE
}

internal data class PlayCoreSnapshot(
    val status: PlayCoreStatus,
    val availableVersionCode: Int? = null,
    val errorReason: String? = null
)

internal data class ParsedAppVersion(
    val core: List<Int>,
    val dateStamp: Int,
    val extra: List<Int>
)

object PlayStoreUpdateChecker {

    private const val PLAY_CORE_TIMEOUT_MS = 6_000L
    private const val WEB_CHECK_TIMEOUT_MS = 8_000L
    private const val PLAY_STORE_BASE_URL = "https://play.google.com/store/apps/details"

    private val sharedClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val ds5BlockRegex = Regex(
        """AF_initDataCallback\(\{[^}]*key:\s*'ds:5'[\s\S]*?data:([\s\S]*?)\}\);""",
        RegexOption.IGNORE_CASE
    )
    private val datedVersionInArrayRegex = Regex(
        """\[\[\[\s*"v?(\d+\.\d+\.\d+\.(?:20\d{6}|20\d{2}\.\d{2}\.\d{2}))"\s*\]\]\]"""
    )
    private val datedVersionInQuotedSlotRegex = Regex(
        """"v?(\d+\.\d+\.\d+\.(?:20\d{6}|20\d{2}\.\d{2}\.\d{2}))""""
    )
    private val tripleBracketVersionRegex = Regex(
        """\[\[\[\s*"v?(\d+\.\d+(?:\.\d+){0,4})"\s*\]\]\]"""
    )
    private val jsonLdSoftwareVersionRegex = Regex(
        """"softwareVersion"\s*:\s*"v?(\d+\.\d+(?:\.\d+){0,4})"""",
        RegexOption.IGNORE_CASE
    )
    private val itempropSoftwareVersionRegex = Regex(
        """itemprop="softwareVersion"[^>]*>\s*v?(\d+\.\d+(?:\.\d+){0,4})\s*<""",
        RegexOption.IGNORE_CASE
    )
    private val strictValidVersionRegex = Regex("""^\d+(?:\.\d+){1,5}$""")

    suspend fun check(
        context: Context,
        installedVersionName: String,
        installedVersionCode: Int
    ): PlayUpdateCheckResult = coroutineScope {
        val packageName = context.packageName

        val playCoreDeferred = async {
            queryPlayCore(context)
        }
        val webVersionDeferred = async(Dispatchers.IO) {
            fetchPlayStoreListingVersion(packageName)
        }

        val playCore = playCoreDeferred.await()
        val webFetch = webVersionDeferred.await()

        resolveUpdateResult(
            installedVersionName = installedVersionName,
            installedVersionCode = installedVersionCode,
            playCore = playCore,
            webStoreVersion = webFetch.first,
            webErrorReason = webFetch.second
        )
    }

    private suspend fun queryPlayCore(context: Context): PlayCoreSnapshot {
        return try {
            val result = withTimeoutOrNull(PLAY_CORE_TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    val manager = AppUpdateManagerFactory.create(context)
                    manager.appUpdateInfo
                        .addOnSuccessListener { info ->
                            if (!cont.isActive) return@addOnSuccessListener
                            val status = when (info.updateAvailability()) {
                                UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS ->
                                    PlayCoreStatus.IN_PROGRESS
                                UpdateAvailability.UPDATE_AVAILABLE ->
                                    PlayCoreStatus.UPDATE_AVAILABLE
                                UpdateAvailability.UPDATE_NOT_AVAILABLE ->
                                    PlayCoreStatus.UPDATE_NOT_AVAILABLE
                                else ->
                                    PlayCoreStatus.UNKNOWN
                            }
                            val code = info.availableVersionCode().takeIf { it > 0 }
                            cont.resume(PlayCoreSnapshot(status = status, availableVersionCode = code))
                        }
                        .addOnFailureListener { error ->
                            if (!cont.isActive) return@addOnFailureListener
                            cont.resume(
                                PlayCoreSnapshot(
                                    status = PlayCoreStatus.UNAVAILABLE,
                                    errorReason = error.javaClass.simpleName
                                )
                            )
                        }
                }
            }
            result ?: PlayCoreSnapshot(
                status = PlayCoreStatus.UNAVAILABLE,
                errorReason = "play_core_timeout"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PlayCoreSnapshot(
                status = PlayCoreStatus.UNAVAILABLE,
                errorReason = e.javaClass.simpleName
            )
        }
    }

    private suspend fun fetchPlayStoreListingVersion(
        packageName: String
    ): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            withTimeoutOrNull(WEB_CHECK_TIMEOUT_MS) {
                val url = "$PLAY_STORE_BASE_URL?id=$packageName&hl=en&gl=US"
                val request = Request.Builder()
                    .url(url)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                    )
                    .header("Cache-Control", "no-cache")
                    .build()

                sharedClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withTimeoutOrNull null to "http_${response.code}"
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) {
                        return@withTimeoutOrNull null to "empty_body"
                    }
                    val extracted = extractPlayStoreVersion(body)
                    if (extracted != null) {
                        extracted to null
                    } else {
                        null to "version_not_found"
                    }
                }
            } ?: (null to "web_timeout")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null to (e.javaClass.simpleName.ifBlank { "network_error" })
        }
    }

    /**
     * Pure decision combiner that treats Google Play Store (Play Core + public listing)
     * as the source of truth and never silently reports "up to date" on failures.
     */
    internal fun resolveUpdateResult(
        installedVersionName: String,
        installedVersionCode: Int,
        playCore: PlayCoreSnapshot,
        webStoreVersion: String?,
        webErrorReason: String? = null
    ): PlayUpdateCheckResult {
        val cleanWebVersion = webStoreVersion?.let(::normalizeVersionString)
        val versionCmp = cleanWebVersion?.let { compareAppVersions(it, installedVersionName) }

        return when (playCore.status) {
            PlayCoreStatus.IN_PROGRESS -> PlayUpdateCheckResult.UpdateAvailable(
                installedVersionName = installedVersionName,
                storeVersionName = cleanWebVersion,
                availableVersionCode = playCore.availableVersionCode,
                isInProgress = true,
                source = "play_core"
            )

            PlayCoreStatus.UPDATE_AVAILABLE -> {
                val coreCode = playCore.availableVersionCode
                val isNewerCode = coreCode == null || coreCode > installedVersionCode
                if (isNewerCode) {
                    PlayUpdateCheckResult.UpdateAvailable(
                        installedVersionName = installedVersionName,
                        storeVersionName = cleanWebVersion,
                        availableVersionCode = coreCode,
                        source = "play_core"
                    )
                } else if (versionCmp != null && versionCmp > 0) {
                    PlayUpdateCheckResult.UpdateAvailable(
                        installedVersionName = installedVersionName,
                        storeVersionName = cleanWebVersion,
                        availableVersionCode = coreCode,
                        source = "play_web"
                    )
                } else {
                    PlayUpdateCheckResult.UpToDate(
                        installedVersionName = installedVersionName,
                        storeVersionName = cleanWebVersion,
                        isAheadOfPlayStore = (versionCmp ?: 0) < 0,
                        source = "play_core"
                    )
                }
            }

            PlayCoreStatus.UPDATE_NOT_AVAILABLE -> {
                // If Play Store's live web listing already shows a strictly newer version,
                // prefer surfacing the update instead of masking stale Play Core cache.
                if (versionCmp != null && versionCmp > 0) {
                    PlayUpdateCheckResult.UpdateAvailable(
                        installedVersionName = installedVersionName,
                        storeVersionName = cleanWebVersion,
                        source = "play_web_newer_than_cache"
                    )
                } else {
                    PlayUpdateCheckResult.UpToDate(
                        installedVersionName = installedVersionName,
                        storeVersionName = cleanWebVersion,
                        isAheadOfPlayStore = (versionCmp ?: 0) < 0,
                        source = if (cleanWebVersion != null) "play_core+web" else "play_core"
                    )
                }
            }

            PlayCoreStatus.UNKNOWN,
            PlayCoreStatus.UNAVAILABLE -> {
                if (cleanWebVersion != null && versionCmp != null) {
                    if (versionCmp > 0) {
                        PlayUpdateCheckResult.UpdateAvailable(
                            installedVersionName = installedVersionName,
                            storeVersionName = cleanWebVersion,
                            source = "play_web"
                        )
                    } else {
                        PlayUpdateCheckResult.UpToDate(
                            installedVersionName = installedVersionName,
                            storeVersionName = cleanWebVersion,
                            isAheadOfPlayStore = versionCmp < 0,
                            source = "play_web"
                        )
                    }
                } else {
                    PlayUpdateCheckResult.UnableToCheck(
                        installedVersionName = installedVersionName,
                        reason = webErrorReason ?: playCore.errorReason ?: "play_store_unreachable"
                    )
                }
            }
        }
    }

    /**
     * Extracts the published app version string from a Google Play Store listing page.
     * Prioritizes Google Play's `ds:5` app-details payload and dated version formats
     * instead of picking arbitrary numeric arrays anywhere on the HTML page.
     */
    internal fun extractPlayStoreVersion(html: String): String? {
        if (html.isBlank()) return null

        val ds5Blocks = ds5BlockRegex.findAll(html).map { it.groupValues[1] }.toList()

        // 1. Exact dated version stamp inside Google Play's ds:5 payload
        for (block in ds5Blocks) {
            datedVersionInArrayRegex.find(block)?.groupValues?.getOrNull(1)
                ?.let(::normalizeVersionString)
                ?.let { return it }
        }
        for (block in ds5Blocks) {
            datedVersionInQuotedSlotRegex.find(block)?.groupValues?.getOrNull(1)
                ?.let(::normalizeVersionString)
                ?.let { return it }
        }

        // 2. Triple-bracket version inside ds:5 (Play Store's standard current-version field)
        for (block in ds5Blocks) {
            tripleBracketVersionRegex.findAll(block).forEach { match ->
                val candidate = normalizeVersionString(match.groupValues[1])
                if (candidate != null && !looksLikeUnlikelyVersion(candidate, block, match.range.first)) {
                    return candidate
                }
            }
        }

        // 3. Structured metadata fallbacks (JSON-LD / microdata)
        jsonLdSoftwareVersionRegex.find(html)?.groupValues?.getOrNull(1)
            ?.let(::normalizeVersionString)
            ?.let { return it }

        itempropSoftwareVersionRegex.find(html)?.groupValues?.getOrNull(1)
            ?.let(::normalizeVersionString)
            ?.let { return it }

        // 4. Dated release stamp matching Piggy's MAJOR.MINOR.PATCH.YYYYMMDD / YYYY.MM.DD format
        // inside a strict Play Store array slot.
        datedVersionInArrayRegex.find(html)?.groupValues?.getOrNull(1)
            ?.let(::normalizeVersionString)
            ?.let { return it }

        return null
    }

    private fun looksLikeUnlikelyVersion(candidate: String, contextText: String, matchStart: Int): Boolean {
        if (candidate.startsWith("0.0")) return true
        val lookBehind = contextText.substring((matchStart - 40).coerceAtLeast(0), matchStart).lowercase()
        // Avoid Android OS requirement strings such as "Android 8.0" or "up"
        return lookBehind.contains("android") || lookBehind.contains("sdk")
    }

    internal fun normalizeVersionString(raw: String): String? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        if (!strictValidVersionRegex.matches(cleaned)) return null
        if (cleaned.startsWith("1970.")) return null
        return cleaned
    }

    /**
     * Parses both standard semver (`4.4.7`) and Piggy dated version stamps:
     * - `4.4.7.20261226`    -> core `[4, 4, 7]`, dateStamp `20261226`
     * - `4.4.7.2026.12.26`  -> core `[4, 4, 7]`, dateStamp `20261226`
     */
    internal fun parseAppVersion(version: String): ParsedAppVersion {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .substringBefore(' ')

        val nums = cleaned.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        if (nums.isEmpty()) return ParsedAppVersion(core = listOf(0, 0, 0), dateStamp = 0, extra = emptyList())

        // Pattern: MAJOR.MINOR.PATCH.YYYY.MM.DD
        if (nums.size >= 6 &&
            nums[3] in 2000..2099 &&
            nums[4] in 1..12 &&
            nums[5] in 1..31
        ) {
            val stamp = nums[3] * 10_000 + nums[4] * 100 + nums[5]
            return ParsedAppVersion(
                core = listOf(nums[0], nums[1], nums[2]),
                dateStamp = stamp,
                extra = nums.drop(6)
            )
        }

        // Pattern: MAJOR.MINOR.PATCH.YYYYMMDD
        if (nums.size >= 4 && nums[3] in 20_000_101..20_991_231) {
            return ParsedAppVersion(
                core = listOf(nums[0], nums[1], nums[2]),
                dateStamp = nums[3],
                extra = nums.drop(4)
            )
        }

        val core = listOf(
            nums.getOrElse(0) { 0 },
            nums.getOrElse(1) { 0 },
            nums.getOrElse(2) { 0 }
        )
        return ParsedAppVersion(
            core = core,
            dateStamp = 0,
            extra = if (nums.size > 3) nums.drop(3) else emptyList()
        )
    }

    /**
     * Returns > 0 if [remote] is strictly newer than [local], < 0 if older, 0 if equal.
     */
    internal fun compareAppVersions(remote: String, local: String): Int {
        val r = parseAppVersion(remote)
        val l = parseAppVersion(local)

        val coreCount = maxOf(r.core.size, l.core.size)
        for (i in 0 until coreCount) {
            val rv = r.core.getOrElse(i) { 0 }
            val lv = l.core.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }

        if (r.dateStamp != l.dateStamp) {
            return r.dateStamp.compareTo(l.dateStamp)
        }

        val extraCount = maxOf(r.extra.size, l.extra.size)
        for (i in 0 until extraCount) {
            val rv = r.extra.getOrElse(i) { 0 }
            val lv = l.extra.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }

        return 0
    }
}
