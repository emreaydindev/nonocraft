package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable


@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
    /** A guest signing in: its refresh token, so the server can merge it even after the access token expired (D§12). */
    val guestRefreshToken: String? = null,
)

@Serializable
data class RegisterRequest(
    val email: String,
    val username: String,
    val password: String,
    /** A guest signing up: the server upgrades that same account in place (D§12). */
    val guestRefreshToken: String? = null,
)

/** `POST /auth/anonymous`: the silent guest account of this install (D§12). */
@Serializable
data class AnonymousLoginRequest(
    val deviceSecret: String,
)

@Serializable
data class LoginResponse(
    val accessToken: String,
    val refreshToken: String,
    val user: UserDto?,
    /** What happened to the caller's guest account: `upgraded`, `merged` or null. */
    val guest: String? = null,
)

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    val username: String,
    val bio: String?,
    val avatarPuzzleId: String? = null,
    val isPremium: Boolean,
    val emailVerified: Boolean,
    val isAnonymous: Boolean = false,
    val stars: Int,
    val streakCount: Int,
    val solvedPuzzles: Int = 0,
    val solvedDailies: Int = 0,
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val postsCount: Int = 0,
    val likesCount: Int = 0
)

@Serializable
data class RefreshTokenRequest(
    val refreshToken: String
)

@Serializable
data class ForgotPasswordRequest(
    val email: String
)

@Serializable
data class ResetPasswordRequest(
    val token: String,
    val password: String
)

@Serializable
data class VerifyEmailRequest(
    val token: String
)

@Serializable
data class GoogleLoginRequest(
    val idToken: String,
    val deviceInfo: String? = null,
    val guestRefreshToken: String? = null,
)
