package com.neilb.nonocraft.presentation.playlist

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AuthResult
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.model.VerificationCode
import com.neilb.nonocraft.domain.repository.AuthRepository

/** An AuthRepository for SessionManager in tests that never reach the auth API: every call fails. */
object NoGuestAuth : AuthRepository {
    override suspend fun signInAsGuest(): Resource<AuthResult> = Resource.Error(ErrorCode.NETWORK)
    override suspend fun login(email: String, password: String): Resource<AuthResult> = Resource.Error(ErrorCode.NETWORK)
    override suspend fun register(email: String, username: String, password: String): Resource<AuthResult> = Resource.Error(ErrorCode.NETWORK)
    override suspend fun refreshToken(): Resource<AuthResult> = Resource.Error(ErrorCode.NETWORK)
    override suspend fun logout() = Unit
    override suspend fun forgotPassword(email: String): Resource<Unit> = Resource.Error(ErrorCode.NETWORK)
    override suspend fun resetPassword(email: String, code: String, password: String): Resource<Unit> = Resource.Error(ErrorCode.NETWORK)
    override suspend fun verifyEmail(token: String): Resource<Unit> = Resource.Error(ErrorCode.NETWORK)
    override suspend fun googleLogin(idToken: String): Resource<AuthResult> = Resource.Error(ErrorCode.NETWORK)
    override suspend fun appleLogin(identityToken: String, fullName: String?): Resource<AuthResult> = Resource.Error(ErrorCode.NETWORK)
    override suspend fun sendVerificationCode(): Resource<VerificationCode> = Resource.Error(ErrorCode.NETWORK)
    override suspend fun verifyEmailCode(code: String): Resource<Boolean> = Resource.Error(ErrorCode.NETWORK)
    override fun getSavedUser(): User? = null
    override fun isLoggedIn(): Boolean = false
    override fun isGuest(): Boolean = true
    override fun setGuestMode() = Unit
    override fun clearSession() = Unit
}
