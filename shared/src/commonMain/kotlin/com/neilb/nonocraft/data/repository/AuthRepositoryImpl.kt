package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.mapData
import com.neilb.nonocraft.data.local.DeviceSecretStore
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.mapper.toAuthResult
import com.neilb.nonocraft.data.remote.ApiResponse
import com.neilb.nonocraft.data.remote.dto.*
import com.neilb.nonocraft.data.remote.safeApiCall
import com.neilb.nonocraft.data.remote.service.AuthApiService
import com.neilb.nonocraft.domain.model.AuthResult
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.model.VerificationCode
import com.neilb.nonocraft.domain.repository.AuthRepository

class AuthRepositoryImpl(
    private val api: AuthApiService,
    private val tokenManager: TokenManager,
    private val deviceSecret: DeviceSecretStore,
) : AuthRepository {

    /**
     * The guest's refresh token while a guest signs in or up (D§12): the server upgrades or merges
     * that guest. Its bearer token goes along on every request anyway; this covers an expired one.
     */
    private fun guestRefreshToken(): String? = tokenManager.refreshToken.takeIf { tokenManager.isLoggedIn && tokenManager.isAnonymous }

    override suspend fun signInAsGuest(): Resource<AuthResult> =
        signIn { api.anonymous(AnonymousLoginRequest(deviceSecret.secret())) }

    override suspend fun login(email: String, password: String): Resource<AuthResult> =
        signIn { api.login(LoginRequest(email, password, guestRefreshToken())) }

    override suspend fun register(email: String, username: String, password: String): Resource<AuthResult> =
        signIn { api.register(RegisterRequest(email, username, password, guestRefreshToken())) }

    override suspend fun googleLogin(idToken: String): Resource<AuthResult> =
        signIn { api.googleLogin(GoogleLoginRequest(idToken, guestRefreshToken = guestRefreshToken())) }

    override suspend fun appleLogin(identityToken: String, fullName: String?): Resource<AuthResult> =
        signIn { api.appleLogin(AppleLoginRequest(identityToken, fullName?.takeIf { it.isNotBlank() }, guestRefreshToken = guestRefreshToken())) }

    override suspend fun sendVerificationCode(): Resource<VerificationCode> =
        safeApiCall { api.sendVerificationCode() }
            .mapData { VerificationCode(it.emailVerified, it.email, it.expiresInSeconds, it.resendAfterSeconds) }

    override suspend fun verifyEmailCode(code: String): Resource<Boolean> =
        safeApiCall { api.verifyEmailCode(VerifyEmailCodeRequest(code)) }.mapData { it.emailVerified }

    private suspend fun signIn(call: suspend () -> ApiResponse<LoginResponse>): Resource<AuthResult> =
        when (val result = safeApiCall { call() }) {
            is Resource.Success -> {
                val data = result.data!!
                tokenManager.accessToken = data.accessToken
                tokenManager.refreshToken = data.refreshToken
                tokenManager.isAnonymous = data.user?.isAnonymous ?: false
                if (!tokenManager.isAnonymous) tokenManager.clearGuestMode()
                Resource.Success(data.toAuthResult())
            }
            is Resource.Error -> Resource.Error(result.error)
            is Resource.Loading -> Resource.Loading()
        }

    override suspend fun refreshToken(): Resource<AuthResult> {
        val rt = tokenManager.refreshToken ?: return Resource.Error(ErrorCode.SESSION_EXPIRED)
        val result = safeApiCall { api.refreshToken(RefreshTokenRequest(rt)) }
        return when (result) {
            is Resource.Success -> {
                tokenManager.accessToken = result.data!!.accessToken
                tokenManager.refreshToken = result.data.refreshToken
                Resource.Success(result.data.toAuthResult())
            }
            is Resource.Error -> {
                tokenManager.clear()
                Resource.Error(result.error)
            }
            is Resource.Loading -> Resource.Loading()
        }
    }

    override suspend fun logout() {
        tokenManager.refreshToken?.let {
            try { api.logout(RefreshTokenRequest(it)) } catch (_: Exception) {}
        }
        tokenManager.clear()
    }

    override suspend fun forgotPassword(email: String): Resource<Unit> =
        safeApiCall { api.forgotPassword(ForgotPasswordRequest(email)) }

    override suspend fun resetPassword(email: String, code: String, password: String): Resource<Unit> =
        safeApiCall { api.resetPassword(ResetPasswordRequest(email, code, password)) }

    override suspend fun verifyEmail(token: String): Resource<Unit> =
        safeApiCall { api.verifyEmail(VerifyEmailRequest(token)) }

    override fun getSavedUser(): User? = null

    override fun isLoggedIn(): Boolean = tokenManager.isLoggedIn

    override fun isGuest(): Boolean = tokenManager.isGuest

    override fun setGuestMode() = tokenManager.setGuestMode()

    override fun clearSession() = tokenManager.clear()
}
