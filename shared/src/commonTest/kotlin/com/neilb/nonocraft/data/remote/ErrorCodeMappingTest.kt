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
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ErrorCodeMappingTest {

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    private fun repository(engine: MockEngine): UserRepositoryImpl {
        val tokens = TokenManager(MapSettings()).apply { accessToken = "token" }
        return UserRepositoryImpl(UserApiService(createHttpClient(engine, createJson(), tokens)))
    }

    @Test
    fun backendCodeWinsOverStatus() = runTest {
        val engine = MockEngine {
            respond("""{"success":false,"error":"taken","code":"USERNAME_TAKEN"}""", HttpStatusCode.Conflict, jsonHeaders)
        }
        val result = repository(engine).updateProfile("x", null)
        assertIs<Resource.Error<*>>(result)
        assertEquals(ErrorCode.USERNAME_TAKEN, result.error.code)
        assertEquals(409, result.error.httpStatus)
    }

    @Test
    fun unknownBackendCodeFallsBackToStatus() = runTest {
        val engine = MockEngine {
            respond("""{"success":false,"error":"Bu kullanıcı adı zaten alınmış","code":"SOMETHING_NEW"}""", HttpStatusCode.Conflict, jsonHeaders)
        }
        val result = repository(engine).updateProfile("x", null)
        assertIs<Resource.Error<*>>(result)
        assertEquals(ErrorCode.CONFLICT, result.error.code)
        assertEquals("Bu kullanıcı adı zaten alınmış", result.error.detail)
    }

    @Test
    fun nonJsonServerErrorMapsToServer() = runTest {
        val engine = MockEngine { respond("<html>oops</html>", HttpStatusCode.BadGateway) }
        val result = repository(engine).getMyProfile()
        assertIs<Resource.Error<*>>(result)
        assertEquals(ErrorCode.SERVER, result.error.code)
    }

    @Test
    fun ioFailureMapsToNetwork() = runTest {
        val engine = MockEngine { throw IOException("offline") }
        val result = repository(engine).getMyProfile()
        assertIs<Resource.Error<*>>(result)
        assertEquals(ErrorCode.NETWORK, result.error.code)
    }

    @Test
    fun validationFailedSentAs403MapsToValidation() = runTest {
        val engine = MockEngine {
            respond("""{"success":false,"error":"name too short","code":"VALIDATION_FAILED"}""", HttpStatusCode.Forbidden, jsonHeaders)
        }
        val result = repository(engine).updateProfile("x", null)
        assertIs<Resource.Error<*>>(result)
        assertEquals(ErrorCode.VALIDATION, result.error.code)
        assertEquals(403, result.error.httpStatus)
    }

    @Test
    fun internalMapsToServer() = runTest {
        val engine = MockEngine {
            respond("""{"success":false,"error":"boom","code":"INTERNAL"}""", HttpStatusCode.InternalServerError, jsonHeaders)
        }
        val result = repository(engine).getMyProfile()
        assertIs<Resource.Error<*>>(result)
        assertEquals(ErrorCode.SERVER, result.error.code)
    }

    @Test
    fun backendAliases() {
        val expected = mapOf(
            "VALIDATION_FAILED" to ErrorCode.VALIDATION,
            "INVALID_JSON" to ErrorCode.VALIDATION,
            "INTERNAL" to ErrorCode.SERVER,
            "INVALID_TOKEN" to ErrorCode.SESSION_EXPIRED,
            "CODE_EXPIRED" to ErrorCode.INVALID_CODE,
            "SOCIAL_LOGIN_FAILED" to ErrorCode.GOOGLE_SIGN_IN_FAILED,
            "USER_NOT_FOUND" to ErrorCode.NOT_FOUND,
            "PLAYLIST_NOT_FOUND" to ErrorCode.NOT_FOUND,
            "COMMENT_NOT_FOUND" to ErrorCode.NOT_FOUND,
            "DAILY_NOT_FOUND" to ErrorCode.NOT_FOUND,
            "ALREADY_SOLVED" to ErrorCode.CONFLICT,
            "ALREADY_IN_PLAYLIST" to ErrorCode.CONFLICT,
            "ALREADY_REPORTED" to ErrorCode.CONFLICT,
            "ALREADY_PREMIUM" to ErrorCode.CONFLICT,
            "CANNOT_BLOCK_SELF" to ErrorCode.FORBIDDEN,
            "AI_UNAVAILABLE" to ErrorCode.SERVER,
            "AI_TIMEOUT" to ErrorCode.SERVER,
        )
        expected.forEach { (backend, app) -> assertEquals(app, ErrorCode.fromBackendCode(backend), backend) }
        assertEquals(expected, ErrorCode.BACKEND_ALIASES)
    }

    @Test
    fun sameNameCodesStillMatch() {
        listOf(
            "UNAUTHORIZED", "FORBIDDEN", "NOT_FOUND", "RATE_LIMITED", "PAYLOAD_TOO_LARGE", "SESSION_EXPIRED",
            "INVALID_CREDENTIALS", "EMAIL_TAKEN", "USERNAME_TAKEN", "USERNAME_RESERVED", "INAPPROPRIATE_CONTENT", "WRONG_PASSWORD", "INVALID_CODE",
            "EMAIL_NOT_VERIFIED", "INSUFFICIENT_CRYSTALS", "DAILY_LIMIT_REACHED", "PUZZLE_NOT_FOUND",
            "AI_FAILED", "AI_DISABLED", "AI_CAPACITY_REACHED",
        ).forEach { assertEquals(it, ErrorCode.fromBackendCode(it)?.name) }
        assertEquals(null, ErrorCode.fromBackendCode("SOMETHING_NEW"))
        assertEquals(null, ErrorCode.fromBackendCode(null))
    }

    @Test
    fun statusFallbacks() {
        assertEquals(ErrorCode.VALIDATION, ErrorCode.fromHttpStatus(400))
        assertEquals(ErrorCode.UNAUTHORIZED, ErrorCode.fromHttpStatus(401))
        assertEquals(ErrorCode.FORBIDDEN, ErrorCode.fromHttpStatus(403))
        assertEquals(ErrorCode.NOT_FOUND, ErrorCode.fromHttpStatus(404))
        assertEquals(ErrorCode.RATE_LIMITED, ErrorCode.fromHttpStatus(429))
        assertEquals(ErrorCode.SERVER, ErrorCode.fromHttpStatus(503))
        assertEquals(ErrorCode.UNKNOWN, ErrorCode.fromHttpStatus(418))
    }
}
