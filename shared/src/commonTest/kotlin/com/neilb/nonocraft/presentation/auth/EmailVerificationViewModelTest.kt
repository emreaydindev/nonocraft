package com.neilb.nonocraft.presentation.auth

import com.neilb.nonocraft.data.FakeOfflineRepository

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.GameDraftStore
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.remote.createHttpClient
import com.neilb.nonocraft.data.remote.createJson
import com.neilb.nonocraft.data.remote.service.CampaignApiService
import com.neilb.nonocraft.data.remote.service.EconomyApiService
import com.neilb.nonocraft.data.remote.service.UserApiService
import com.neilb.nonocraft.data.repository.CampaignRepositoryImpl
import com.neilb.nonocraft.data.repository.EconomyRepositoryImpl
import com.neilb.nonocraft.data.repository.UserRepositoryImpl
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.AuthResult
import com.neilb.nonocraft.domain.model.VerificationCode
import com.neilb.nonocraft.domain.repository.AuthRepository
import com.neilb.nonocraft.domain.use_case.auth.SendVerificationCode
import com.neilb.nonocraft.domain.use_case.auth.VerifyEmailCode
import com.neilb.nonocraft.domain.use_case.user.GetMyProfile
import com.neilb.nonocraft.presentation.playlist.FakePlaylistRepository
import com.neilb.nonocraft.presentation.playlist.NoGuestAuth
import com.neilb.nonocraft.presentation.screens.auth.verify.EmailVerificationViewModel
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ME_JSON =
    """{"success":true,"data":{"id":"me","username":"me","email":"me@x.dev","isPremium":false,"emailVerified":false,"stars":0,"streakCount":0}}"""

/** The server side of the code sheet: one live code, wrong ones refused. */
private class FakeCodes(private val delegate: AuthRepository = NoGuestAuth) : AuthRepository by delegate {
    var code = "123456"
    var verified = false
    var sends = 0
    var sendError: ErrorCode? = null
    val tried = mutableListOf<String>()

    override suspend fun sendVerificationCode(): Resource<VerificationCode> {
        sendError?.let { sendError = null; return Resource.Error(AppError(it, 429)) }
        if (verified) return Resource.Success(VerificationCode(true, "me@x.dev", 0, 0))
        sends++
        return Resource.Success(VerificationCode(false, "me@x.dev", 900, 60))
    }

    override suspend fun verifyEmailCode(code: String): Resource<Boolean> {
        tried += code
        if (code != this.code) return Resource.Error(AppError(ErrorCode.INVALID_CODE, 400))
        verified = true
        return Resource.Success(true)
    }

    override suspend fun signInAsGuest(): Resource<AuthResult> = delegate.signInAsGuest()
}

@OptIn(ExperimentalCoroutinesApi::class)
class EmailVerificationViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private val codes = FakeCodes()
    private lateinit var session: SessionManager

    private suspend fun TestScope.vm(): EmailVerificationViewModel {
        val tokens = TokenManager(MapSettings()).apply { accessToken = "t" }
        val client = createHttpClient(MockEngine {
            respond(ME_JSON, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }, createJson(), tokens)
        session = SessionManager(
            tokens, GetMyProfile(UserRepositoryImpl(UserApiService(client))),
            EconomyRepositoryImpl(EconomyApiService(client), TimeProvider { 0L }),
            CampaignRepositoryImpl(CampaignApiService(client)),
            GameDraftStore(MapSettings()), FakePlaylistRepository(), NoGuestAuth, FakeOfflineRepository(),
        )
        session.refreshSession()
        return EmailVerificationViewModel(SendVerificationCode(codes), VerifyEmailCode(codes), session)
    }

    @Test
    fun sendsOnceTheSixthDigitChecksAndTheProfileIsVerified() = runTest(dispatcher) {
        val vm = vm()
        assertEquals("me@x.dev", vm.state.value.email)
        vm.start(); runCurrent()
        vm.start(); runCurrent()
        assertEquals(1, codes.sends, "a reopened sheet keeps its code")
        assertTrue(vm.state.value.codeSent)
        assertEquals(60, vm.state.value.resendInSeconds)

        vm.onCodeChange("12 34a5")
        assertEquals("12345", vm.state.value.code, "digits only")
        assertTrue(codes.tried.isEmpty(), "nothing checked before six digits")
        vm.onCodeChange("123456"); runCurrent()
        assertTrue(vm.state.value.isVerified)
        assertEquals(true, session.userProfile.value?.emailVerified)
        assertEquals(listOf("123456"), codes.tried)
    }

    @Test
    fun aWrongCodeClearsTheFieldAndResendWaitsForTheCountdown() = runTest(dispatcher) {
        val vm = vm()
        vm.start(); runCurrent()
        vm.onCodeChange("000000"); runCurrent()
        assertEquals(ErrorCode.INVALID_CODE, vm.state.value.error)
        assertEquals("", vm.state.value.code)
        assertFalse(vm.state.value.isVerified)

        vm.resend(); runCurrent()
        assertEquals(1, codes.sends, "too early")
        advanceTimeBy(60_001); runCurrent()
        assertEquals(0, vm.state.value.resendInSeconds)
        assertTrue(vm.state.value.canResend)
        vm.resend(); runCurrent()
        assertEquals(2, codes.sends)
        vm.onCodeChange("123456"); runCurrent()
        assertTrue(vm.state.value.isVerified)
        assertNull(vm.state.value.error)
    }

    @Test
    fun alreadyVerifiedClosesAtOnceAndARateLimitStillShowsTheField() = runTest(dispatcher) {
        codes.verified = true
        val done = vm()
        done.start(); runCurrent()
        assertTrue(done.state.value.isVerified)
        assertEquals(0, codes.sends)

        codes.verified = false
        codes.sendError = ErrorCode.RATE_LIMITED
        val limited = vm()
        limited.start(); runCurrent()
        assertTrue(limited.state.value.codeSent, "the code from a moment ago still works")
        assertEquals(ErrorCode.RATE_LIMITED, limited.state.value.error)
        assertTrue(limited.state.value.resendInSeconds > 0)
        advanceUntilIdle()
    }
}
