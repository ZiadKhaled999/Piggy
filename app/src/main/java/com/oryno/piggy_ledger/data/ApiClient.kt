package com.oryno.piggy_ledger.data

import android.util.Log
import com.oryno.piggy_ledger.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.ContentConvertException
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException

sealed class ApiSyncResult<out T> {
    data class Success<T>(val data: T) : ApiSyncResult<T>()
    data class HttpError(
        val code: Int,
        val message: String,
        val isTransient: Boolean
    ) : ApiSyncResult<Nothing>()
    data class ParseError(
        val message: String,
        val exception: Throwable? = null
    ) : ApiSyncResult<Nothing>()
    data class NetworkError(
        val message: String,
        val exception: Throwable? = null
    ) : ApiSyncResult<Nothing>()
}

object ApiClient {
    internal fun isTransientHttpStatus(statusCode: Int): Boolean =
        statusCode == 408 || statusCode == 429 || statusCode >= 500

    // FIX(sync): timeouts so a stalled radio can't hang syncAll() forever;
    // log level gated so release builds never dump JWT/PII bodies.
    val ktorClient = HttpClient(Android) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
                encodeDefaults = true
            })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 30_000
        }
        install(Logging) {
            level = if (BuildConfig.DEBUG) LogLevel.INFO else LogLevel.NONE
            logger = object : Logger {
                override fun log(message: String) {
                    Log.d("KtorHttp", message)
                }
            }
        }
    }

    private val apiUrl = BuildConfig.NEON_API_URL

    suspend fun pushDetailed(auth: String, request: PushRequest): ApiSyncResult<PushResponse> =
        executeSyncCall("push") {
            ktorClient.post("$apiUrl/sync/push") {
                header(HttpHeaders.Authorization, auth)
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        }

    suspend fun pullDetailed(auth: String, since: Long, limit: Int): ApiSyncResult<PullResponse> =
        executeSyncCall("pull") {
            ktorClient.get("$apiUrl/sync/pull?since=$since&limit=$limit") {
                header(HttpHeaders.Authorization, auth)
            }
        }

    suspend fun push(auth: String, request: PushRequest): PushResponse? =
        (pushDetailed(auth, request) as? ApiSyncResult.Success)?.data

    suspend fun pull(auth: String, since: Long, limit: Int): PullResponse? =
        (pullDetailed(auth, since, limit) as? ApiSyncResult.Success)?.data

    suspend fun registerFcmToken(
        auth: String,
        request: RegisterFcmTokenRequest
    ): ApiSyncResult<RegisterFcmTokenResponse> = executeSyncCall("register_fcm_token") {
        ktorClient.post("$apiUrl/api/notifications/register-token") {
            header(HttpHeaders.Authorization, auth)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }

    suspend fun unregisterFcmToken(
        auth: String,
        fcmToken: String
    ): ApiSyncResult<RegisterFcmTokenResponse> = executeSyncCall("unregister_fcm_token") {
        ktorClient.delete("$apiUrl/api/notifications/unregister-token") {
            header(HttpHeaders.Authorization, auth)
            url {
                parameters.append("fcm_token", fcmToken)
            }
        }
    }

    suspend fun fetchNotificationHistory(
        auth: String
    ): ApiSyncResult<NotificationHistoryResponse> = executeSyncCall("notification_history") {
        ktorClient.get("$apiUrl/api/notifications/history") {
            header(HttpHeaders.Authorization, auth)
        }
    }

    suspend fun claimReferral(
        auth: String,
        request: ClaimReferralRequest
    ): ApiSyncResult<ClaimReferralResponse> = executeSyncCall("claim_referral") {
        ktorClient.post("$apiUrl/api/referrals/claim") {
            header(HttpHeaders.Authorization, auth)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
    }

    suspend fun fetchInvitedUsers(
        auth: String
    ): ApiSyncResult<InvitedUsersResponse> = executeSyncCall("invited_users") {
        ktorClient.get("$apiUrl/api/referrals/invited") {
            header(HttpHeaders.Authorization, auth)
        }
    }

    private suspend inline fun <reified T> executeSyncCall(
        label: String,
        block: () -> HttpResponse
    ): ApiSyncResult<T> {
        return try {
            val response = block()
            val statusCode = response.status.value
            if (response.status.isSuccess()) {
                ApiSyncResult.Success(response.body<T>())
            } else {
                val errBody = try {
                    response.bodyAsText().take(300)
                } catch (_: Exception) {
                    response.status.description
                }
                val isTransient = isTransientHttpStatus(statusCode)
                if (BuildConfig.DEBUG) {
                    Log.w("ApiClient", "$label HTTP $statusCode: $errBody")
                }
                ApiSyncResult.HttpError(
                    code = statusCode,
                    message = "HTTP $statusCode: ${errBody.ifBlank { response.status.description }}",
                    isTransient = isTransient
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SerializationException) {
            if (BuildConfig.DEBUG) Log.e("ApiClient", "$label serialization failed", e)
            ApiSyncResult.ParseError(e.message ?: "Response parse error", e)
        } catch (e: ContentConvertException) {
            if (BuildConfig.DEBUG) Log.e("ApiClient", "$label content conversion failed", e)
            ApiSyncResult.ParseError(e.message ?: "Response parse error", e)
        } catch (e: IOException) {
            if (BuildConfig.DEBUG) Log.w("ApiClient", "$label IO failed: ${e.message}")
            ApiSyncResult.NetworkError(e.message ?: "Network error", e)
        } catch (e: Exception) {
            val isParse = generateSequence(e as Throwable?) { it.cause }.any {
                it is SerializationException || it is ContentConvertException
            }
            if (isParse) {
                if (BuildConfig.DEBUG) Log.e("ApiClient", "$label parse failure", e)
                ApiSyncResult.ParseError(e.message ?: "Response parse error", e)
            } else {
                if (BuildConfig.DEBUG) Log.e("ApiClient", "$label unexpected failure", e)
                ApiSyncResult.NetworkError(e.message ?: "Unexpected sync client error", e)
            }
        }
    }
}
