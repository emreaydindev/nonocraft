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
    val likesCount: Int = 0,
    val weeklyBadge: Int? = null,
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
    val email: String,
    /** The 6-digit code from the mail. */
    val token: String,
    val password: String
)

@Serializable
data class VerifyEmailRequest(
    val token: String
)

/** `POST /auth/verify-email` from the inline sheet (D§12): the 6-digit code mailed to the signed-in user. */
@Serializable
data class VerifyEmailCodeRequest(
    val code: String
)

@Serializable
data class VerifyEmailResponse(
    val emailVerified: Boolean = false
)

/** `POST /auth/verify-email/send`. */
@Serializable
data class VerificationCodeResponse(
    val emailVerified: Boolean = false,
    val email: String? = null,
    val expiresInSeconds: Int = 0,
    val resendAfterSeconds: Int = 0,
    /** Staging only, for `@example.com` addresses (contract tests); never set in production. */
    val debugCode: String? = null,
)

/** `POST /auth/apple`: Sign in with Apple on iOS. Apple sends the name only on the first sign-in. */
@Serializable
data class AppleLoginRequest(
    val identityToken: String,
    val fullName: String? = null,
    val deviceInfo: String? = null,
    val guestRefreshToken: String? = null,
)

@Serializable
data class GoogleLoginRequest(
    val idToken: String,
    val deviceInfo: String? = null,
    val guestRefreshToken: String? = null,
)
