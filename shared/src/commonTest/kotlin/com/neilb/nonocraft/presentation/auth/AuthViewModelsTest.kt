package com.neilb.nonocraft.presentation.auth

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AuthResult
import com.neilb.nonocraft.domain.model.GuestOutcome
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.repository.AuthRepository
import com.neilb.nonocraft.domain.use_case.auth.AppleLogin
import com.neilb.nonocraft.domain.use_case.auth.ForgotPassword
import com.neilb.nonocraft.domain.use_case.auth.GoogleLogin
import com.neilb.nonocraft.domain.use_case.auth.Login
import com.neilb.nonocraft.domain.use_case.auth.Register
import com.neilb.nonocraft.domain.use_case.auth.ResetPassword
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.data.FixedProMonetization
import com.neilb.nonocraft.presentation.library.awaitUntil
import com.neilb.nonocraft.presentation.library.testSession
import com.neilb.nonocraft.presentation.playlist.NoGuestAuth
import com.neilb.nonocraft.presentation.screens.auth.AuthViewModel
import com.neilb.nonocraft.presentation.screens.auth.forgot_password.ForgotPasswordViewModel
import com.neilb.nonocraft.presentation.screens.auth.forgot_password.ResetPasswordViewModel
import com.neilb.nonocraft.presentation.screens.auth.login.LoginViewModel
import com.neilb.nonocraft.presentation.screens.auth.login.hasGuestProgress
import com.neilb.nonocraft.presentation.screens.auth.register.RegisterViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Every call answers [error], or succeeds when it is null; records what was sent. */
private class ScriptedAuth(var error: ErrorCode? = null, val outcome: GuestOutcome? = null) : AuthRepository by NoGuestAuth {
    val calls = mutableListOf<String>()
    private fun <T> answer(call: String, value: T): Resource<T> {
        calls += call
        return error?.let { Resource.Error(it) } ?: Resource.Success(value)
    }
    private val signedIn = AuthResult("a", "r", null, outcome)
    override suspend fun login(email: String, password: String) = answer("login $email", signedIn)
    override suspend fun register(email: String, username: String, password: String) = answer("register $email $username", signedIn)
    override suspend fun googleLogin(idToken: String) = answer("google $idToken", signedIn)
    override suspend fun appleLogin(identityToken: String, fullName: String?) = answer("apple $identityToken $fullName", signedIn)
    override suspend fun forgotPassword(email: String) = answer("forgot $email", Unit)
    override suspend fun resetPassword(email: String, code: String, password: String) = answer("reset $email $code", Unit)
}

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun loginReportsTheErrorThenSucceeds() = runTest(dispatcher) {
        val auth = ScriptedAuth(ErrorCode.INVALID_CREDENTIALS)
        val vm = LoginViewModel(Login(auth), testSession(loggedIn = true), ObserveEntitlement(FixedProMonetization()))
        vm.login("a@x", "wrong")
        testScheduler.runCurrent()
        advanceUntilIdle()
        assertEquals(ErrorCode.INVALID_CREDENTIALS, vm.state.value.error)
        assertFalse(vm.state.value.isLoading)
        assertEquals(1, auth.calls.size)

        auth.error = null
        vm.login("a@x", "right"); awaitUntil { vm.state.value.isSuccess }
        assertTrue(vm.state.value.isSuccess)
        assertFalse(vm.state.value.mergedGuest)
        assertNull(vm.state.value.error)
    }

    @Test
    fun bannedAccountsGetTheirOwnError() = runTest(dispatcher) {
        val vm = LoginViewModel(Login(ScriptedAuth(ErrorCode.USER_BANNED)), testSession(loggedIn = true), ObserveEntitlement(FixedProMonetization()))
        vm.login("a@x", "p"); advanceUntilIdle()
        assertEquals(ErrorCode.USER_BANNED, vm.state.value.error)
    }

    @Test
    fun onlyAGuestWithSomethingToLoseIsAskedToMerge() {
        assertFalse(null.hasGuestProgress())
        assertFalse(user(anonymous = true, solved = 0).hasGuestProgress())
        assertTrue(user(anonymous = true, solved = 1).hasGuestProgress())
        assertTrue(user(anonymous = true, solved = 0).hasGuestProgress(isPro = true))
        assertFalse(user(anonymous = false, solved = 5).hasGuestProgress())
    }

    @Test
    fun registerReportsATakenNameThenSucceeds() = runTest(dispatcher) {
        val auth = ScriptedAuth(ErrorCode.USERNAME_TAKEN)
        val vm = RegisterViewModel(Register(auth), testSession(loggedIn = true))
        vm.register("a@x", "ada", "p"); advanceUntilIdle()
        assertEquals(ErrorCode.USERNAME_TAKEN, vm.state.value.error)
        assertFalse(vm.state.value.isSuccess)
        auth.error = null
        vm.register("a@x", "ada2", "p"); awaitUntil { vm.state.value.isSuccess }
        assertTrue(vm.state.value.isSuccess)
        assertEquals(listOf("register a@x ada", "register a@x ada2"), auth.calls)
    }

    @Test
    fun socialSignInsSucceedOnceAndFailuresShow() = runTest(dispatcher) {
        val auth = ScriptedAuth()
        val vm = AuthViewModel(GoogleLogin(auth), AppleLogin(auth), testSession(loggedIn = true))
        vm.googleLogin("g"); awaitUntil { vm.state.value.isSuccess }
        assertTrue(vm.state.value.isSuccess)
        vm.onSuccessHandled()
        assertFalse(vm.state.value.isSuccess)

        auth.error = ErrorCode.SERVER
        vm.appleLogin("i", "Ada"); advanceUntilIdle()
        assertEquals(ErrorCode.SERVER, vm.state.value.error)
        assertFalse(vm.state.value.isLoading)
        assertEquals(listOf("google g", "apple i Ada"), auth.calls)

        vm.showError()
        assertEquals(ErrorCode.GOOGLE_SIGN_IN_FAILED, vm.state.value.error)
    }

    @Test
    fun forgotAndResetPassword() = runTest(dispatcher) {
        val auth = ScriptedAuth(ErrorCode.RATE_LIMITED)
        val forgot = ForgotPasswordViewModel(ForgotPassword(auth))
        forgot.sendResetCode("a@x"); advanceUntilIdle()
        assertEquals(ErrorCode.RATE_LIMITED, forgot.state.value.error)
        auth.error = null
        forgot.sendResetCode("a@x"); advanceUntilIdle()
        assertTrue(forgot.state.value.isSent)
        forgot.clearError()
        assertFalse(forgot.state.value.isSent)

        val reset = ResetPasswordViewModel(ResetPassword(auth), ForgotPassword(auth))
        auth.error = ErrorCode.INVALID_CODE
        reset.resetPassword("a@x", "123456", "new"); advanceUntilIdle()
        assertEquals(ErrorCode.INVALID_CODE, reset.state.value.error)
        auth.error = null
        reset.resetPassword("a@x", "654321", "new"); advanceUntilIdle()
        assertTrue(reset.state.value.isSuccess)
        assertEquals("reset a@x 654321", auth.calls.last())
        assertNull(reset.state.value.error)
    }

    private fun user(anonymous: Boolean, solved: Int) = User(
        id = "u", email = "", username = "u", bio = null, avatarPuzzleId = null, isPremium = false, emailVerified = false,
        isAnonymous = anonymous, stars = 0, streakCount = 0, solvedPuzzles = solved, solvedDailies = 0,
        followersCount = 0, followingCount = 0, postsCount = 0,
    )
}
