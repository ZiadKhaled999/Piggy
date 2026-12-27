package com.oryno.piggy_ledger.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.oryno.piggy_ledger.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

@RunWith(RobolectricTestRunner::class)
class UserFriendlyErrorMapperTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun dnsHostnameFailure_mapsToFriendlyNoInternetWithoutLeakingHost() {
        val raw = """Unable to resolve host "clerk.piggyapp.top": No address associated with hostname"""
        val msg = UserFriendlyErrorMapper.sanitizeOrFallback(
            context = context,
            throwable = UnknownHostException(raw),
            rawMessage = raw
        )
        assertEquals(context.getString(R.string.error_no_internet), msg)
        assertFalse(msg.contains("clerk.piggyapp.top"))
        assertFalse(msg.contains("hostname", ignoreCase = true))
    }

    @Test
    fun rawStringDnsFailure_withoutThrowable_mapsToNoInternet() {
        val raw = """Unable to resolve host "clerk.piggyapp.top": No address associated with hostname"""
        val kind = UserFriendlyErrorMapper.classify(throwable = null, rawMessage = raw)
        assertEquals(UserFriendlyErrorMapper.ErrorKind.NO_INTERNET, kind)
        assertTrue(UserFriendlyErrorMapper.looksTechnical(raw))
    }

    @Test
    fun timeoutSslAndConnectionReset_classifyProperly() {
        assertEquals(
            UserFriendlyErrorMapper.ErrorKind.TIMEOUT,
            UserFriendlyErrorMapper.classify(throwable = SocketTimeoutException("Read timed out"))
        )
        assertEquals(
            UserFriendlyErrorMapper.ErrorKind.SSL,
            UserFriendlyErrorMapper.classify(throwable = SSLHandshakeException("Trust anchor not found"))
        )
        assertEquals(
            UserFriendlyErrorMapper.ErrorKind.CONNECTION_RESET,
            UserFriendlyErrorMapper.classify(throwable = IOException("Connection reset by peer"))
        )
        assertEquals(
            UserFriendlyErrorMapper.ErrorKind.SERVER_BUSY,
            UserFriendlyErrorMapper.classify(rawMessage = "HTTP 503 Service Unavailable")
        )
        assertEquals(
            UserFriendlyErrorMapper.ErrorKind.RATE_LIMITED,
            UserFriendlyErrorMapper.classify(rawMessage = "429 Too Many Requests")
        )
    }

    @Test
    fun storageAndCorruptFile_classifyProperly() {
        assertEquals(
            UserFriendlyErrorMapper.ErrorKind.STORAGE_ACCESS,
            UserFriendlyErrorMapper.classify(rawMessage = "Unable to open output stream")
        )
        assertEquals(
            UserFriendlyErrorMapper.ErrorKind.CORRUPT_FILE,
            UserFriendlyErrorMapper.classify(rawMessage = "JsonDecodingException: Unexpected token")
        )
    }

    @Test
    fun cleanHumanMessage_isPreserved() {
        val msg = UserFriendlyErrorMapper.sanitizeOrFallback(
            context = context,
            rawMessage = "Insufficient balance in selected account."
        )
        assertEquals("Insufficient balance in selected account.", msg)
        assertFalse(UserFriendlyErrorMapper.looksTechnical("Insufficient balance in selected account."))
    }

    @Test
    fun technicalExceptionMessage_fallsBackToFriendlyString() {
        val msg = UserFriendlyErrorMapper.sanitizeOrFallback(
            context = context,
            throwable = IllegalStateException("NullPointerException at clerk.piggyapp.top/api"),
            rawMessage = "NullPointerException at clerk.piggyapp.top/api"
        )
        assertEquals(context.getString(R.string.error_generic_friendly), msg)
    }
}
