package com.oryno.piggy_ledger.ai

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AiChatDeepSeekGatewayTest {

    private lateinit var db: PiggyLedgerDatabase
    private lateinit var dao: PiggyLedgerDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            PiggyLedgerDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = db.piggyLedgerDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun streamAgentRound_sendsClerkJwt_usesDeepSeekChat_andStreamsSse() = runBlocking {
        var capturedAuth: String? = null
        var capturedModel: String? = null
        var capturedUrl: String? = null
        val ssePayload = """
            data: {"choices":[{"delta":{"content":"Hello "}}]}

            data: {"choices":[{"delta":{"content":"from DeepSeek!"}}]}

            data: [DONE]

        """.trimIndent()

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                capturedUrl = req.url.toString()
                capturedAuth = req.header("Authorization")
                val buf = Buffer()
                req.body?.writeTo(buf)
                val reqJson = Json.parseToJsonElement(buf.readUtf8()) as JsonObject
                capturedModel = (reqJson["model"] as JsonPrimitive).content

                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", "text/event-stream")
                    .body(ssePayload.toResponseBody("text/event-stream".toMediaType()))
                    .build()
            })
            .build()

        val repo = AiChatRepository(
            dao = dao,
            context = null,
            gatewayUrl = AiChatRepository.DEFAULT_GATEWAY_URL,
            client = client,
            clerkTokenFetcher = { "jwt_clerk_initial_token" }
        )

        val streamedUpdates = mutableListOf<String>()
        val result = repo.streamAgentRound(
            messages = listOf(ChatMessageRequest(role = "user", content = "How much did I spend?")),
            onThinkingStarted = {},
            onSpokenTextUpdated = { streamedUpdates.add(it) }
        )

        assertTrue(result.isSuccess)
        assertEquals(AiChatRepository.DEFAULT_GATEWAY_URL, capturedUrl)
        assertEquals("Bearer jwt_clerk_initial_token", capturedAuth)
        assertEquals("deepseek-chat", capturedModel)
        assertEquals("Hello from DeepSeek!", result.getOrNull()?.spokenText)
        assertTrue(streamedUpdates.isNotEmpty())
    }

    @Test
    fun streamAgentRound_refreshesClerkJwtOnceOn401_andSucceeds() = runBlocking {
        val seenAuthHeaders = mutableListOf<String?>()
        val refreshFlags = mutableListOf<Boolean>()
        var attempt = 0

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                attempt++
                val req = chain.request()
                seenAuthHeaders.add(req.header("Authorization"))
                if (attempt == 1) {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(401)
                        .message("Unauthorized")
                        .body("""{"error":"token expired"}""".toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    val jsonBody = """{"choices":[{"message":{"role":"assistant","content":"Refreshed OK"}}]}"""
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "application/json")
                        .body(jsonBody.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            })
            .build()

        val repo = AiChatRepository(
            dao = dao,
            context = null,
            gatewayUrl = AiChatRepository.DEFAULT_GATEWAY_URL,
            client = client,
            clerkTokenFetcher = { forceRefresh ->
                refreshFlags.add(forceRefresh)
                if (forceRefresh) "jwt_clerk_fresh_token" else "jwt_clerk_stale_token"
            }
        )

        val result = repo.streamAgentRound(
            messages = listOf(ChatMessageRequest(role = "user", content = "Check balance")),
            onThinkingStarted = {},
            onSpokenTextUpdated = {}
        )

        assertTrue(result.isSuccess)
        assertEquals("Refreshed OK", result.getOrNull()?.spokenText)
        assertEquals(listOf(false, true), refreshFlags)
        assertEquals(
            listOf("Bearer jwt_clerk_stale_token", "Bearer jwt_clerk_fresh_token"),
            seenAuthHeaders
        )
    }

    @Test
    fun streamAgentRound_failsFastWithoutCallingGateway_whenClerkSessionMissing() = runBlocking {
        var networkCalled = false
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                networkCalled = true
                chain.proceed(chain.request())
            })
            .build()

        val repo = AiChatRepository(
            dao = dao,
            context = null,
            gatewayUrl = AiChatRepository.DEFAULT_GATEWAY_URL,
            client = client,
            clerkTokenFetcher = { null }
        )

        val result = repo.streamAgentRound(
            messages = listOf(ChatMessageRequest(role = "user", content = "Hello")),
            onThinkingStarted = {},
            onSpokenTextUpdated = {}
        )

        assertTrue(result.isFailure)
        assertFalse(networkCalled)
        assertTrue(result.exceptionOrNull()?.message?.contains("sign in", ignoreCase = true) == true)
    }

    @Test
    fun streamAiResponse_usesDeepSeekChatAndClerkJwt() = runBlocking {
        var capturedAuth: String? = null
        var capturedModel: String? = null

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                capturedAuth = req.header("Authorization")
                val buf = Buffer()
                req.body?.writeTo(buf)
                val reqJson = Json.parseToJsonElement(buf.readUtf8()) as JsonObject
                capturedModel = (reqJson["model"] as JsonPrimitive).content

                val ssePayload = """
                    data: {"choices":[{"delta":{"content":"DeepSeek reply"}}]}

                    data: [DONE]

                """.trimIndent()
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", "text/event-stream")
                    .body(ssePayload.toResponseBody("text/event-stream".toMediaType()))
                    .build()
            })
            .build()

        val repo = AiChatRepository(
            dao = dao,
            context = null,
            gatewayUrl = AiChatRepository.DEFAULT_GATEWAY_URL,
            client = client,
            clerkTokenFetcher = { "jwt_clerk_stream_ai" }
        )

        val result = repo.getAiResponse(listOf(ChatMessageRequest(role = "user", content = "Analyze budget")))

        assertTrue(result.isSuccess)
        assertEquals("Bearer jwt_clerk_stream_ai", capturedAuth)
        assertEquals("deepseek-chat", capturedModel)
        assertEquals("DeepSeek reply", result.getOrNull()?.archetypeRationale)
    }
}
