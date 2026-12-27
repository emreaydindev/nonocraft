package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AuthResult
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.model.VerificationCode

interface AuthRepository {
    /** Signs into (or creates) this install's silent guest account (D§12). */
    suspend fun signInAsGuest(): Resource<AuthResult>
    suspend fun login(email: String, password: String): Resource<AuthResult>
    suspend fun register(email: String, username: String, password: String): Resource<AuthResult>
    suspend fun refreshToken(): Resource<AuthResult>
    suspend fun logout()
    suspend fun forgotPassword(email: String): Resource<Unit>
    suspend fun resetPassword(email: String, code: String, password: String): Resource<Unit>
    suspend fun verifyEmail(token: String): Resource<Unit>
    suspend fun googleLogin(idToken: String): Resource<AuthResult>
    suspend fun appleLogin(identityToken: String, fullName: String?): Resource<AuthResult>
    /** Mails a 6-digit code to the signed-in user (D§12). */
    suspend fun sendVerificationCode(): Resource<VerificationCode>
    /** True once the signed-in user's e-mail is verified. */
    suspend fun verifyEmailCode(code: String): Resource<Boolean>
    fun getSavedUser(): User?
    fun isLoggedIn(): Boolean
    fun isGuest(): Boolean
    fun setGuestMode()
    fun clearSession()
}
