package com.neilb.nonocraft.data.remote

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.remote.service.UserApiService
import com.neilb.nonocraft.data.repository.UserRepositoryImpl
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.plugins.ServerResponseException
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class TokenRefreshTest {

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
    private val user = """{"id":"u1","email":"a@b.c","username":"neil","bio":null,"isPremium":false,
        "emailVerified":true,"stars":5,"streakCount":0}"""

    private fun tokenManager(access: String?, refresh: String?) = TokenManager(MapSettings()).apply {
        accessToken = access
        refreshToken = refresh
    }

    @Test
    fun expiredAccessTokenIsRefreshedAndRequestRepeated() = runTest {
        val tokens = tokenManager(access = "expired", refresh = "refresh-1")
        val paths = mutableListOf<String>()
        val engine = MockEngine { request ->
            paths += request.url.encodedPath
            val bearer = request.headers[HttpHeaders.Authorization]
            when {
                request.url.encodedPath.endsWith("auth/refresh") -> respond(
                    """{"success":true,"data":{"accessToken":"fresh","refreshToken":"refresh-2","user":null}}""",
                    HttpStatusCode.OK, jsonHeaders,
                )
                bearer == "Bearer fresh" -> respond("""{"success":true,"data":$user}""", HttpStatusCode.OK, jsonHeaders)
                else -> respond("""{"success":false,"error":"Unauthorized"}""", HttpStatusCode.Unauthorized, jsonHeaders)
            }
        }
        val repository = UserRepositoryImpl(UserApiService(createHttpClient(engine, createJson(), tokens)))

        val result = repository.getMyProfile()

        assertIs<Resource.Success<*>>(result)
        assertEquals("neil", result.data?.username)
        assertEquals("fresh", tokens.accessToken)
        assertEquals("refresh-2", tokens.refreshToken)
        assertEquals(listOf("/users/me", "/auth/refresh", "/users/me"), paths)
    }

    @Test
    fun requestsCarryTheAppLanguage() = runTest {
        var language: String? = null
        val engine = MockEngine { request ->
            language = request.headers[HttpHeaders.AcceptLanguage]
            respond("{\"success\":true,\"data\":$user}", HttpStatusCode.OK, jsonHeaders)
        }
        UserRepositoryImpl(UserApiService(createHttpClient(engine, createJson(), tokenManager("a", "r")))).getMyProfile()
        assertEquals(com.neilb.nonocraft.common.appLanguageTag(), language)
    }

    @Test
    fun failedRefreshSurfacesTheOriginalError() = runTest {
        val tokens = tokenManager(access = "expired", refresh = "revoked")
        val engine = MockEngine {
            respond("""{"success":false,"error":"Oturum süresi dolmuş"}""", HttpStatusCode.Unauthorized, jsonHeaders)
        }
        val repository = UserRepositoryImpl(UserApiService(createHttpClient(engine, createJson(), tokens)))

        val result = repository.getMyProfile()

        assertIs<Resource.Error<*>>(result)
        assertEquals(ErrorCode.UNAUTHORIZED, result.error.code)
        assertEquals(401, result.error.httpStatus)
        assertEquals("Oturum süresi dolmuş", result.error.detail)
    }

    @Test
    fun refusedRefreshReportsTheSessionAsRejected() = runTest {
        val tokens = tokenManager(access = "expired", refresh = "revoked")
        var rejections = 0
        tokens.sessionRejected.onEach { rejections++ }.launchIn(backgroundScope)
        runCurrent()
        val engine = MockEngine {
            respond("""{"success":false,"error":"Unauthorized"}""", HttpStatusCode.Unauthorized, jsonHeaders)
        }
        val repository = UserRepositoryImpl(UserApiService(createHttpClient(engine, createJson(), tokens)))

        repository.getMyProfile()
        runCurrent()

        assertEquals(1, rejections)
    }

    @Test
    fun aRateLimitedRefreshKeepsTheSession() = runTest {
        val tokens = tokenManager(access = "expired", refresh = "refresh-1")
        var rejections = 0
        tokens.sessionRejected.onEach { rejections++ }.launchIn(backgroundScope)
        runCurrent()
        val engine = MockEngine { request ->
            val status = if (request.url.encodedPath.endsWith("auth/refresh")) HttpStatusCode.TooManyRequests else HttpStatusCode.Unauthorized
            respond("""{"success":false,"error":"no"}""", status, jsonHeaders)
        }
        UserRepositoryImpl(UserApiService(createHttpClient(engine, createJson(), tokens))).getMyProfile()
        runCurrent()

        assertEquals(0, rejections)
        assertEquals("refresh-1", tokens.refreshToken)
    }

    @Test
    fun refreshThatFailsOnTheNetworkKeepsTheSession() = runTest {
        val tokens = tokenManager(access = "expired", refresh = "refresh-1")
        var rejections = 0
        tokens.sessionRejected.onEach { rejections++ }.launchIn(backgroundScope)
        runCurrent()
        val engine = MockEngine { request ->
            if (request.url.encodedPath.endsWith("auth/refresh")) throw IOException("offline")
            respond("""{"success":false,"error":"Unauthorized"}""", HttpStatusCode.Unauthorized, jsonHeaders)
        }
        val repository = UserRepositoryImpl(UserApiService(createHttpClient(engine, createJson(), tokens)))

        repository.getMyProfile()
        runCurrent()

        assertEquals(0, rejections)
        assertEquals("expired", tokens.accessToken)
        assertEquals("refresh-1", tokens.refreshToken)
    }

    @Test
    fun readsAreRetriedOnGatewayErrorsAndDroppedConnections() = runTest {
        var calls = 0
        val engine = MockEngine {
            calls++
            when (calls) {
                1 -> throw IOException("connection reset")
                2 -> respond("""{"success":false}""", HttpStatusCode.ServiceUnavailable, jsonHeaders)
                else -> respond("""{"success":true,"data":$user}""", HttpStatusCode.OK, jsonHeaders)
            }
        }
        val repository = UserRepositoryImpl(UserApiService(createHttpClient(engine, createJson(), tokenManager("t", "r"))))

        val result = repository.getMyProfile()

        assertIs<Resource.Success<*>>(result)
        assertEquals(3, calls)
    }

    @Test
    fun writesAndServerBugsAreNotRetried() = runTest {
        var calls = 0
        val engine = MockEngine {
            calls++
            respond("""{"success":false}""", HttpStatusCode.ServiceUnavailable, jsonHeaders)
        }
        val client = createHttpClient(engine, createJson(), tokenManager("t", "r"))

        assertFailsWith<ServerResponseException> { client.post("puzzles") }
        assertEquals(1, calls)

        calls = 0
        val bug = MockEngine {
            calls++
            respond("""{"success":false}""", HttpStatusCode.InternalServerError, jsonHeaders)
        }
        assertFailsWith<ServerResponseException> { createHttpClient(bug, createJson(), tokenManager("t", "r")).get("users/me") }
        assertEquals(1, calls)
    }
}
