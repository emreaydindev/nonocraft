package com.neilb.nonocraft.common

/**
 * What went wrong, as a stable code the native UI turns into localized text.
 * Shared code never carries user-facing error text (DECISIONS.md §14).
 */
enum class ErrorCode {
    // Generic, derived from the transport or the HTTP status.
    NETWORK,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    VALIDATION,
    PAYLOAD_TOO_LARGE,
    RATE_LIMITED,
    SERVER,
    UNKNOWN,

    // Specific, sent by the backend in the error body's `code` or raised by the app itself.
    SESSION_EXPIRED,
    INVALID_CREDENTIALS,
    /** An admin banned the account (sign-in and refresh are refused). */
    USER_BANNED,
    EMAIL_TAKEN,
    USERNAME_TAKEN,
    /** Reserved name (admin, support, nonocraft…); the backend also refuses the `guest_` prefix. */
    USERNAME_RESERVED,
    /** Username, bio, puzzle title/description or comment hit the server's TR/EN profanity filter. */
    INAPPROPRIATE_CONTENT,
    WRONG_PASSWORD,
    INVALID_CODE,
    EMAIL_NOT_VERIFIED,
    INSUFFICIENT_CRYSTALS,
    DAILY_LIMIT_REACHED,
    PUZZLE_NOT_FOUND,
    /** Publishing a board line logic can't solve to one answer (DECISIONS.md §4). */
    PUZZLE_NOT_UNIQUE,
    /** Publishing a puzzle with a row or column that has no filled cell. */
    PUZZLE_EMPTY_LINE,
    GOOGLE_SIGN_IN_FAILED,
    /** A Pro-only feature, e.g. a past daily (DECISIONS.md §7). */
    PREMIUM_REQUIRED,
    /** A daily for a date that hasn't started anywhere yet. */
    DAILY_NOT_RELEASED,
    /** A campaign level after the player's current one (DECISIONS.md §8), raised by the app. */
    LEVEL_LOCKED,
    /** Following or commenting across a block, either side (DECISIONS.md §12). */
    USER_BLOCKED,

    // Economy and play sessions (DECISIONS.md §1, §2); same names as the backend.
    NO_CRYSTALS,
    NO_HINTS,
    HINTS_NOT_ALLOWED,
    NO_HINT_AVAILABLE,
    REVIVE_NOT_ALLOWED,
    AD_REQUIRED,
    MODE_NOT_AVAILABLE,
    SESSION_NOT_FOUND,
    SESSION_CLOSED,
    INVALID_RESULT,

    // AI (DECISIONS.md §5); same names as the backend.
    /** The model or the photo conversion produced nothing usable (not counted against the quota). */
    AI_FAILED,
    /** The AI kill switch is on: AI entry points hide. */
    AI_DISABLED,
    /** The global daily AI budget is used up for everyone; back after 00:00 UTC. */
    AI_CAPACITY_REACHED,
    /** The store sold Pro but our server hasn't heard yet: AI limits are still the free ones. Raised by the app. */
    PRO_PENDING,

    /** The server is closed for maintenance; the app shows the maintenance screen. */
    MAINTENANCE,
    /** Community features are switched off by remote config. Raised by the app. */
    SOCIAL_OFF,

    // Offline play (DECISIONS.md §6), raised by the app.
    /** The plan's manual download limit is reached (free 10, Pro 200). */
    DOWNLOAD_LIMIT,
    /** Hints need the server; a downloaded puzzle played offline has none. */
    HINTS_OFFLINE,

    // Store and ads (DECISIONS.md §3, §11), raised by the app.
    /** No rewarded ad loaded yet, or no fill. */
    AD_NOT_READY,
    /** Closed before the reward. */
    AD_NOT_COMPLETED,
    /** Watched, but the server never confirmed it (SSV didn't arrive in time). */
    AD_NOT_VERIFIED,
    /** The 10 rewarded ads of the day are used. */
    AD_DAILY_CAP,
    /** Purchases are turned off on this device. */
    PURCHASE_NOT_ALLOWED,
    /** The store or RevenueCat couldn't be reached or isn't set up. */
    STORE_UNAVAILABLE,
    PRODUCT_UNAVAILABLE,
    PURCHASE_FAILED;

    companion object {
        /**
         * The app code for a backend `code`: an alias from [BACKEND_ALIASES], else the code with
         * the same name, else null (the caller falls back to the HTTP status).
         */
        fun fromBackendCode(code: String?): ErrorCode? {
            if (code == null) return null
            BACKEND_ALIASES[code]?.let { return it }
            return entries.firstOrNull { it.name == code }
        }

        /**
         * Backend codes (nonocraft_backend `ERROR_CODES`) whose name differs from the app's code.
         * Map by code, not status: several validation errors are still sent as 403.
         */
        internal val BACKEND_ALIASES: Map<String, ErrorCode> = mapOf(
            "VALIDATION_FAILED" to VALIDATION,
            "INVALID_JSON" to VALIDATION,
            "INTERNAL" to SERVER,
            "INVALID_TOKEN" to SESSION_EXPIRED,
            "CODE_EXPIRED" to INVALID_CODE,
            "SOCIAL_LOGIN_FAILED" to GOOGLE_SIGN_IN_FAILED,
            "USER_NOT_FOUND" to NOT_FOUND,
            "PLAYLIST_NOT_FOUND" to NOT_FOUND,
            "COMMENT_NOT_FOUND" to NOT_FOUND,
            "DAILY_NOT_FOUND" to NOT_FOUND,
            "ALREADY_SOLVED" to CONFLICT,
            "ALREADY_IN_PLAYLIST" to CONFLICT,
            "ALREADY_REPORTED" to CONFLICT,
            "ALREADY_PREMIUM" to CONFLICT,
            "CANNOT_BLOCK_SELF" to FORBIDDEN,
            "AI_UNAVAILABLE" to SERVER,
            "AI_TIMEOUT" to SERVER,
        )

        fun fromHttpStatus(status: Int): ErrorCode = when (status) {
            400, 422 -> VALIDATION
            401 -> UNAUTHORIZED
            403 -> FORBIDDEN
            404 -> NOT_FOUND
            409 -> CONFLICT
            413 -> PAYLOAD_TOO_LARGE
            429 -> RATE_LIMITED
            in 500..599 -> SERVER
            else -> UNKNOWN
        }
    }
}

/**
 * An error with its [code]. [detail] is the raw server or exception text, kept for logs and
 * debugging only; it is never shown to the user.
 */
data class AppError(
    val code: ErrorCode,
    val httpStatus: Int? = null,
    val detail: String? = null,
)
