package com.oryno.piggy_ledger.ui

import android.content.Context
import androidx.annotation.StringRes
import com.oryno.piggy_ledger.R
import java.io.EOFException
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException

/**
 * Classifies exceptions and raw backend/SDK error strings into concise,
 * human-friendly, localized messages without leaking hostnames, exception class
 * names, stack traces, or internal URLs.
 */
object UserFriendlyErrorMapper {

    enum class ErrorKind {
        NO_INTERNET,
        TIMEOUT,
        CONNECTION_RESET,
        SSL,
        SERVER_BUSY,
        UNAUTHORIZED,
        RATE_LIMITED,
        STORAGE_ACCESS,
        CORRUPT_FILE,
        UNKNOWN
    }

    fun classify(throwable: Throwable? = null, rawMessage: String? = null): ErrorKind {
        // Walk the causal chain so wrapped IO/SSL/DNS exceptions are still caught.
        val chain = generateSequence(throwable) { it.cause }.take(8).toList()
        for (t in chain) {
            when (t) {
                is UnknownHostException,
                is NoRouteToHostException -> return ErrorKind.NO_INTERNET
                is SocketTimeoutException -> return ErrorKind.TIMEOUT
                is SSLException -> return ErrorKind.SSL
                is ConnectException -> return ErrorKind.NO_INTERNET
                is SocketException,
                is EOFException -> return ErrorKind.CONNECTION_RESET
                is FileNotFoundException,
                is SecurityException -> return ErrorKind.STORAGE_ACCESS
            }
        }

        val combined = buildString {
            if (!rawMessage.isNullOrBlank()) append(rawMessage).append(' ')
            chain.forEach { t ->
                val msg = t.message
                if (!msg.isNullOrBlank()) append(msg).append(' ')
                append(t::class.java.simpleName).append(' ')
            }
        }.lowercase(Locale.ROOT)

        if (combined.isBlank()) return ErrorKind.UNKNOWN

        return when {
            isNoInternetText(combined) -> ErrorKind.NO_INTERNET
            isTimeoutText(combined) -> ErrorKind.TIMEOUT
            isSslText(combined) -> ErrorKind.SSL
            isConnectionResetText(combined) -> ErrorKind.CONNECTION_RESET
            isRateLimitText(combined) -> ErrorKind.RATE_LIMITED
            isUnauthorizedText(combined) -> ErrorKind.UNAUTHORIZED
            isServerBusyText(combined) -> ErrorKind.SERVER_BUSY
            isStorageText(combined) -> ErrorKind.STORAGE_ACCESS
            isCorruptFileText(combined) -> ErrorKind.CORRUPT_FILE
            else -> {
                if (chain.any { it is IOException }) ErrorKind.CONNECTION_RESET else ErrorKind.UNKNOWN
            }
        }
    }

    @StringRes
    fun stringResFor(kind: ErrorKind, @StringRes fallbackRes: Int = R.string.error_generic_friendly): Int {
        return when (kind) {
            ErrorKind.NO_INTERNET -> R.string.error_no_internet
            ErrorKind.TIMEOUT -> R.string.error_timeout
            ErrorKind.CONNECTION_RESET -> R.string.error_connection_reset
            ErrorKind.SSL -> R.string.error_ssl
            ErrorKind.SERVER_BUSY -> R.string.error_server_busy
            ErrorKind.UNAUTHORIZED -> R.string.error_unauthorized
            ErrorKind.RATE_LIMITED -> R.string.error_rate_limited
            ErrorKind.STORAGE_ACCESS -> R.string.error_storage_access
            ErrorKind.CORRUPT_FILE -> R.string.error_corrupt_file
            ErrorKind.UNKNOWN -> fallbackRes
        }
    }

    fun toMessage(
        context: Context,
        throwable: Throwable? = null,
        rawMessage: String? = null,
        @StringRes fallbackRes: Int = R.string.error_generic_friendly
    ): String {
        val kind = classify(throwable = throwable, rawMessage = rawMessage)
        return context.getString(stringResFor(kind, fallbackRes))
    }

    /**
     * Returns true when [message] appears to be technical/developer jargon
     * (hostnames, exception names, HTTP/socket dumps, JSON blobs, URLs) that
     * should never be shown verbatim to an end user.
     */
    fun looksTechnical(message: String?): Boolean {
        if (message.isNullOrBlank()) return true
        val lower = message.lowercase(Locale.ROOT)
        if (classify(rawMessage = message) != ErrorKind.UNKNOWN) return true
        val markers = listOf(
            "exception", "throwable", "error:", "failed to connect",
            "hostname", "socket", "http ", "https://", "http://",
            "clerk.", "piggyapp.", "nullpointer", "illegalstate",
            "illegalargument", "serialization", "json", "unexpected token",
            "stacktrace", "cause:", "ioerror", "econn", "enotfound",
            "unable to resolve", "no address", "errno", "okhttp", "ktor",
            "retrofit", "sqlite", "room", "out of memory", "oom", "{"
        )
        return markers.any { lower.contains(it) } ||
            Regex("""\b\d{3}\s+(internal|bad|service|gateway|forbidden|not found|unauthorized)\b""").containsMatchIn(lower)
    }

    /**
     * Preserves a clean human-readable message if [rawMessage] is safe to show
     * (e.g., a domain validation message like "Insufficient balance"); otherwise
     * maps it to a localized friendly string.
     */
    fun sanitizeOrFallback(
        context: Context,
        throwable: Throwable? = null,
        rawMessage: String? = null,
        @StringRes fallbackRes: Int = R.string.error_generic_friendly
    ): String {
        val kind = classify(throwable = throwable, rawMessage = rawMessage)
        if (kind != ErrorKind.UNKNOWN) {
            return context.getString(stringResFor(kind, fallbackRes))
        }
        val candidate = rawMessage?.trim().orEmpty()
        if (candidate.isNotEmpty() && !looksTechnical(candidate) && candidate.length <= 160) {
            return candidate
        }
        return context.getString(fallbackRes)
    }

    /**
     * Context-free variant for ViewModels that may run without an Android Context
     * (e.g., pure JVM unit tests or non-Android ViewModel constructors).
     */
    fun sanitizeMessageOrDefault(
        throwable: Throwable? = null,
        rawMessage: String? = null,
        defaultMessage: String = "Something went wrong. Please try again."
    ): String {
        return when (classify(throwable = throwable, rawMessage = rawMessage)) {
            ErrorKind.NO_INTERNET -> "No internet connection. Please check your Wi-Fi or mobile data and try again."
            ErrorKind.TIMEOUT -> "The request took too long. Please check your connection and try again."
            ErrorKind.CONNECTION_RESET -> "Your connection was interrupted. Please try again."
            ErrorKind.SSL -> "Could not establish a secure connection. Please check your network or date & time settings."
            ErrorKind.SERVER_BUSY -> "Our service is temporarily unavailable. Please try again in a moment."
            ErrorKind.UNAUTHORIZED -> "Your session expired. Please sign in again to continue."
            ErrorKind.RATE_LIMITED -> "Too many requests right now. Please wait a moment and try again."
            ErrorKind.STORAGE_ACCESS -> "Could not access that file. Please check storage space or choose another location."
            ErrorKind.CORRUPT_FILE -> "We couldn't read that file. Make sure it's a valid, undamaged backup."
            ErrorKind.UNKNOWN -> {
                val candidate = rawMessage?.trim().orEmpty()
                if (candidate.isNotEmpty() && !looksTechnical(candidate) && candidate.length <= 160) {
                    candidate
                } else {
                    defaultMessage
                }
            }
        }
    }

    private fun isNoInternetText(text: String): Boolean = listOf(
        "unable to resolve host",
        "no address associated with hostname",
        "no address associated",
        "unknownhostexception",
        "failed to connect",
        "connection refused",
        "network is unreachable",
        "enetunreach",
        "econnrefused",
        "no route to host",
        "offline",
        "no internet",
        "internet connection",
        "network error",
        "network unavailable",
        "error performing request",
        "dns",
        "err_name_not_resolved",
        "err_internet_disconnected"
    ).any { text.contains(it) }

    private fun isTimeoutText(text: String): Boolean = listOf(
        "timeout",
        "timed out",
        "sockettimeoutexception",
        "deadline exceeded",
        "etimedout",
        "504",
        "408"
    ).any { text.contains(it) }

    private fun isSslText(text: String): Boolean = listOf(
        "ssl",
        "tls",
        "certificate",
        "trust anchor",
        "certpath",
        "handshake"
    ).any { text.contains(it) }

    private fun isConnectionResetText(text: String): Boolean = listOf(
        "connection reset",
        "connection closed",
        "connection aborted",
        "broken pipe",
        "econnreset",
        "epipe",
        "software caused connection abort",
        "unexpected end of stream",
        "eofexception",
        "socket closed"
    ).any { text.contains(it) }

    private fun isRateLimitText(text: String): Boolean = listOf(
        "too many requests",
        "too_many",
        "rate limit",
        "rate_limit",
        "429"
    ).any { text.contains(it) }

    private fun isUnauthorizedText(text: String): Boolean = listOf(
        "401",
        "unauthorized",
        "session expired",
        "token expired",
        "invalid token"
    ).any { text.contains(it) }

    private fun isServerBusyText(text: String): Boolean = listOf(
        "500",
        "502",
        "503",
        "internal server error",
        "bad gateway",
        "service unavailable",
        "server error"
    ).any { text.contains(it) }

    private fun isStorageText(text: String): Boolean = listOf(
        "unable to open output stream",
        "unable to open selected file",
        "no space left",
        "enospc",
        "permission denied",
        "eacces",
        "filenotfound",
        "no such file",
        "read-only file system"
    ).any { text.contains(it) }

    private fun isCorruptFileText(text: String): Boolean = listOf(
        "serialization",
        "malformed",
        "invalid json",
        "jsondecoding",
        "unexpected token",
        "expected begin_",
        "corrupt",
        "cannot parse",
        "parse error",
        "numberformat"
    ).any { text.contains(it) }
}
