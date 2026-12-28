package com.neilb.nonocraft.data.remote

import com.neilb.nonocraft.common.Constants
import com.neilb.nonocraft.common.appLanguageTag
import com.neilb.nonocraft.data.local.TokenManager
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpSend
import io.ktor.http.HttpMethod
import kotlinx.io.IOException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.plugin
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodedPath
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.neilb.nonocraft.data.remote.dto.LoginResponse
import com.neilb.nonocraft.data.remote.dto.RefreshTokenRequest
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.call.body
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

private const val TIMEOUT_MILLIS = 30_000L
private const val MAX_RETRIES = 2
private const val RETRY_STEP_MILLIS = 600L

/** Gateway and overload answers worth trying again; a 500 is a bug and won't fix itself. */
private val RETRYABLE_STATUSES = setOf(502, 503, 504)

fun createJson(): Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    isLenient = true
}

fun createHttpClient(engine: HttpClientEngine, json: Json, tokenManager: TokenManager): HttpClient {
    val client = HttpClient(engine) {
        // Non-2xx responses throw ResponseException, which safeApiCall maps to Resource.Error.
        expectSuccess = true

        install(ContentNegotiation) { json(json) }

        // Reads (GET) are retried on a dropped connection or a 502/503/504: 0.6 s, then 1.2 s.
        // Writes never are (a repeated POST could spend or publish twice), nor timeouts (30 s each).
        // 429 isn't retried either: the native UI shows "slow down".
        install(HttpRequestRetry) {
            retryIf(MAX_RETRIES) { request, response ->
                request.method == HttpMethod.Get && response.status.value in RETRYABLE_STATUSES
            }
            retryOnExceptionIf(MAX_RETRIES) { request, cause ->
                request.method == HttpMethod.Get && cause is IOException && cause !is HttpRequestTimeoutException
            }
            delayMillis(respectRetryAfterHeader = false) { retry -> retry * RETRY_STEP_MILLIS }
        }

        install(HttpTimeout) {
            connectTimeoutMillis = TIMEOUT_MILLIS
            requestTimeoutMillis = TIMEOUT_MILLIS
            socketTimeoutMillis = TIMEOUT_MILLIS
        }

        defaultRequest {
            url(Constants.API_URL)
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Accept, ContentType.Application.Json.toString())
            header(HttpHeaders.AcceptLanguage, appLanguageTag())
            tokenManager.accessToken?.let { bearerAuth(it) }
        }
    }
    // Refresh calls go through a bare client so they never re-enter the 401 handling below.
    val refreshClient = HttpClient(engine) {
        install(ContentNegotiation) { json(json) }
        defaultRequest {
            url(Constants.API_URL)
            contentType(ContentType.Application.Json)
            header(HttpHeaders.AcceptLanguage, appLanguageTag())
        }
    }
    client.installTokenRefresh(tokenManager, refreshClient)
    return client
}

private const val REFRESH_PATH = "auth/refresh"

/** Only these end a session. A rate limit or a timeout on a busy network says nothing about it. */
private val SESSION_REFUSED = setOf(HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden)

/**
 * When a request comes back 401 and a refresh token is stored, exchanges it for a new token pair
 * and repeats the request once. Concurrent 401s share a single refresh. When the server refuses
 * the refresh (or there is no refresh token), [TokenManager.notifySessionRejected] fires; a
 * refresh that fails on the network leaves the session alone.
 */
private fun HttpClient.installTokenRefresh(tokenManager: TokenManager, refreshClient: HttpClient) {
    val refreshMutex = Mutex()

    plugin(HttpSend).intercept { request ->
        val call = execute(request)
        val isAuthEndpoint = request.url.encodedPath.contains("/auth/")
        if (call.response.status != HttpStatusCode.Unauthorized || isAuthEndpoint) return@intercept call

        val rejectedToken = request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")
        val refreshed = refreshMutex.withLock {
            // Another request may have refreshed while this one waited for the lock.
            val current = tokenManager.accessToken
            if (current != null && current != rejectedToken) return@withLock true
            if (current == null) return@withLock false
            val refreshToken = tokenManager.refreshToken ?: run {
                tokenManager.notifySessionRejected()
                return@withLock false
            }
            try {
                val response = refreshClient.post(REFRESH_PATH) { setBody(RefreshTokenRequest(refreshToken)) }
                if (!response.status.isSuccess()) {
                    if (response.status in SESSION_REFUSED) tokenManager.notifySessionRejected()
                    return@withLock false
                }
                val tokens = response.body<ApiResponse<LoginResponse>>().data ?: return@withLock false
                tokenManager.accessToken = tokens.accessToken
                tokenManager.refreshToken = tokens.refreshToken
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        }
        if (!refreshed) return@intercept call

        request.headers.remove(HttpHeaders.Authorization)
        tokenManager.accessToken?.let { request.bearerAuth(it) }
        execute(request)
    }
}

/** Decodes a payload-less response; the server's `data` (a message, null or missing) is ignored. */
internal suspend fun HttpResponse.unitBody(): ApiResponse<Unit> {
    val raw = body<ApiResponse<JsonElement>>()
    return ApiResponse(success = raw.success, data = Unit, error = raw.error, pagination = raw.pagination)
}
