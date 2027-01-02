package com.oryno.piggy_ledger.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.oryno.piggy_ledger.data.NotificationParserPrefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BankNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val seenKeys = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 200
    }
    private val recentContentTimestamps = object : LinkedHashMap<String, Long>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?) = size > 200
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return

        val n = sbn.notification ?: return
        val flags = n.flags

        if (flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (flags and Notification.FLAG_ONGOING_EVENT != 0) return
        if (flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return

        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty().trim()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty().trim()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotEmpty() } }
            .orEmpty()
        val ticker = n.tickerText?.toString().orEmpty().trim()

        val fullText = buildNotificationText(
            title = title,
            text = text,
            bigText = bigText,
            subText = subText,
            textLines = textLines,
            ticker = ticker
        )
        if (fullText.isBlank()) return
        if (isOneTimeCode(fullText)) return

        val pkg = sbn.packageName
        val postTime = sbn.postTime
        val key = sbn.key

        scope.launch {
            try {
                val prefs = NotificationParserPrefs(applicationContext)
                if (!prefs.enabled.first()) return@launch

                val watched = prefs.watchedPackages.first()
                if (pkg !in watched) return@launch

                val contentHash = fullText.hashCode().toString()
                val derivedId = "$key|$contentHash|$postTime"
                val rapidKey = "$pkg|$contentHash"
                val now = System.currentTimeMillis()

                synchronized(seenKeys) {
                    if (seenKeys.containsKey(derivedId)) return@launch
                    val lastSeenAt = recentContentTimestamps[rapidKey]
                    if (lastSeenAt != null && (now - lastSeenAt) < RAPID_REPOST_COOLDOWN_MS) {
                        return@launch
                    }
                    seenKeys[derivedId] = contentHash
                    recentContentTimestamps[rapidKey] = now
                }

                val appLabel = resolveAppLabel(pkg)

                TransactionIngestor.ingest(
                    context = applicationContext,
                    senderLabel = appLabel,
                    rawBody = fullText,
                    source = TransactionIngestor.SOURCE_NOTIFICATION,
                    sourceKey = derivedId,
                    notificationPackage = pkg
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("BankNotifListener", "Failed to process notification from $pkg", e)
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    private fun resolveAppLabel(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            packageManager.getApplicationLabel(ai).toString().takeIf { it.isNotBlank() } ?: pkg
        } catch (_: Throwable) {
            try {
                @Suppress("DEPRECATION")
                val ai = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(ai).toString().takeIf { it.isNotBlank() } ?: pkg
            } catch (_: Throwable) {
                pkg
            }
        }
    }

    companion object {
        private const val RAPID_REPOST_COOLDOWN_MS = 120_000L
        private val bareNumberRegex = Regex("""(?<![EGP$€£₹₦₺]\s{0,2})\b\d{4,8}\b""")

        fun requestRebind(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    requestRebind(
                        ComponentName(context.applicationContext, BankNotificationListenerService::class.java)
                    )
                } catch (t: Throwable) {
                    Log.d("BankNotifListener", "requestRebind skipped: ${t.message}")
                }
            }
        }

        internal fun buildNotificationText(
            title: String,
            text: String,
            bigText: String,
            subText: String = "",
            textLines: List<String> = emptyList(),
            ticker: String = ""
        ): String {
            val primaryBody = when {
                bigText.isNotBlank() && text.isNotBlank() && bigText.contains(text, ignoreCase = true) -> bigText
                bigText.isNotBlank() && text.isNotBlank() && text.contains(bigText, ignoreCase = true) -> text
                bigText.isNotBlank() && text.isBlank() -> bigText
                text.isNotBlank() && bigText.isBlank() -> text
                bigText.isNotBlank() && text.isNotBlank() -> "$text | $bigText"
                textLines.isNotEmpty() -> textLines.joinToString(" | ")
                ticker.isNotBlank() -> ticker
                else -> ""
            }

            val parts = mutableListOf<String>()
            if (title.isNotBlank() && !primaryBody.contains(title, ignoreCase = true)) {
                parts.add(title)
            }
            if (primaryBody.isNotBlank()) {
                parts.add(primaryBody)
            }
            for (line in textLines) {
                if (line.isNotBlank() && parts.none { it.contains(line, ignoreCase = true) }) {
                    parts.add(line)
                }
            }
            if (subText.isNotBlank() &&
                parts.none { it.contains(subText, ignoreCase = true) }
            ) {
                parts.add(subText)
            }
            return parts.joinToString(" | ").trim()
        }

        internal fun isOneTimeCode(text: String): Boolean {
            val normalized = SmsParser.convertArabicDigitsAndSymbols(text)
            val lower = normalized.lowercase()
            val explicitCodePhrase = listOf(
                "otp", "one time", "one-time", "verification", "verify", "passcode",
                "pin code", "security code", "auth code", "authentication code",
                "login code", "access code", "secret code", "confirmation code", "cvv",
                "رمز", "كود", "تحقق", "التحقق", "كلمة المرور", "رقم سري"
            ).any { lower.contains(it) } ||
                Regex("""\bcode\s*(?:is|:)\s*\d{4,8}\b""", RegexOption.IGNORE_CASE).containsMatchIn(normalized)

            if (!explicitCodePhrase) return false

            return bareNumberRegex.find(normalized) != null
        }
    }
}
