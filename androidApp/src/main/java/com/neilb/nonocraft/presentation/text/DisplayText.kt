package com.neilb.nonocraft.presentation.text

import com.neilb.nonocraft.presentation.model.isGuestName
import java.util.Locale
import androidx.compose.ui.platform.LocalConfiguration
import android.content.Context
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import com.neilb.nonocraft.R
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedNotice
import com.neilb.nonocraft.presentation.model.Difficulty
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedTab
import com.neilb.nonocraft.presentation.screens.dashboard.feed.TimeRange
import com.neilb.nonocraft.presentation.screens.dashboard.library.detail.LibraryCategory

/** Where an error is shown, so the same code can read differently per screen. */
enum class ErrorContext {
    GENERAL, LOGIN, REGISTER, FORGOT_PASSWORD, RESET_PASSWORD, CHANGE_PASSWORD, EDIT_PROFILE, DELETE_ACCOUNT, FEED, GAME
}

/** A post-menu result (report, block, download) as a toast. */
@StringRes
fun FeedNotice.messageRes(): Int = when (this) {
    FeedNotice.REPORTED -> R.string.report_done
    FeedNotice.BLOCKED -> R.string.block_done
    FeedNotice.FAILED -> R.string.action_failed
    FeedNotice.AVATAR_SET -> R.string.avatar_set_done
    FeedNotice.DELETED -> R.string.post_deleted_done
    FeedNotice.DOWNLOADED -> R.string.download_done
    FeedNotice.DOWNLOAD_LIMIT -> R.string.error_download_limit
    FeedNotice.DOWNLOAD_FAILED -> R.string.download_failed
}

/** Turns a shared [ErrorCode] into text for the screen it appears on. */
fun ErrorCode.toMessage(context: Context, where: ErrorContext = ErrorContext.GENERAL): String =
    context.getString(messageRes(where))

@StringRes
private fun ErrorCode.messageRes(where: ErrorContext): Int = when {
    this == ErrorCode.NETWORK -> R.string.error_network
    where == ErrorContext.LOGIN && (this == ErrorCode.UNAUTHORIZED || this == ErrorCode.INVALID_CREDENTIALS) ->
        R.string.error_invalid_credentials
    where == ErrorContext.REGISTER && this == ErrorCode.CONFLICT -> R.string.error_email_or_username_taken
    where == ErrorContext.CHANGE_PASSWORD && (this == ErrorCode.UNAUTHORIZED || this == ErrorCode.WRONG_PASSWORD) ->
        R.string.error_wrong_password
    where == ErrorContext.RESET_PASSWORD && (this == ErrorCode.NOT_FOUND || this == ErrorCode.VALIDATION) ->
        R.string.error_invalid_code
    where == ErrorContext.EDIT_PROFILE && this == ErrorCode.CONFLICT -> R.string.error_username_taken
    where == ErrorContext.GAME && this == ErrorCode.NOT_FOUND -> R.string.error_puzzle_not_found
    this == ErrorCode.USER_BANNED -> R.string.error_user_banned
    this == ErrorCode.INVALID_CREDENTIALS -> R.string.error_invalid_credentials
    this == ErrorCode.EMAIL_TAKEN -> R.string.error_email_taken
    this == ErrorCode.USERNAME_TAKEN -> R.string.error_username_taken
    this == ErrorCode.USERNAME_RESERVED -> R.string.error_username_reserved
    this == ErrorCode.INAPPROPRIATE_CONTENT -> R.string.error_inappropriate_content
    this == ErrorCode.WRONG_PASSWORD -> R.string.error_wrong_password
    this == ErrorCode.INVALID_CODE -> R.string.error_invalid_code
    this == ErrorCode.SESSION_EXPIRED || this == ErrorCode.UNAUTHORIZED -> R.string.error_session_expired
    this == ErrorCode.EMAIL_NOT_VERIFIED -> R.string.error_email_not_verified
    this == ErrorCode.INSUFFICIENT_CRYSTALS -> R.string.error_insufficient_crystals
    this == ErrorCode.DAILY_LIMIT_REACHED -> R.string.error_daily_limit
    this == ErrorCode.PUZZLE_NOT_FOUND -> R.string.error_puzzle_not_found
    this == ErrorCode.PUZZLE_NOT_UNIQUE -> R.string.error_puzzle_not_unique
    this == ErrorCode.PUZZLE_EMPTY_LINE -> R.string.error_puzzle_empty_line
    this == ErrorCode.PREMIUM_REQUIRED -> R.string.error_premium_required
    this == ErrorCode.DAILY_NOT_RELEASED -> R.string.error_daily_not_released
    this == ErrorCode.LEVEL_LOCKED -> R.string.error_level_locked
    this == ErrorCode.DOWNLOAD_LIMIT -> R.string.error_download_limit
    this == ErrorCode.HINTS_OFFLINE -> R.string.error_hints_offline
    this == ErrorCode.USER_BLOCKED -> R.string.error_user_blocked
    this == ErrorCode.GOOGLE_SIGN_IN_FAILED -> R.string.error_google_sign_in
    this == ErrorCode.RATE_LIMITED -> R.string.error_rate_limited
    this == ErrorCode.AI_FAILED -> R.string.error_ai_failed
    this == ErrorCode.AI_DISABLED -> R.string.error_ai_disabled
    this == ErrorCode.AI_CAPACITY_REACHED -> R.string.error_ai_capacity
    this == ErrorCode.SERVER -> R.string.error_server
    this == ErrorCode.AD_NOT_READY -> R.string.error_ad_not_ready
    this == ErrorCode.AD_NOT_COMPLETED -> R.string.error_ad_not_completed
    this == ErrorCode.AD_NOT_VERIFIED -> R.string.error_ad_not_verified
    this == ErrorCode.AD_DAILY_CAP -> R.string.error_ad_daily_cap
    this == ErrorCode.PURCHASE_NOT_ALLOWED -> R.string.error_purchase_not_allowed
    this == ErrorCode.STORE_UNAVAILABLE -> R.string.error_store_unavailable
    this == ErrorCode.PRODUCT_UNAVAILABLE -> R.string.error_product_unavailable
    this == ErrorCode.PURCHASE_FAILED -> R.string.error_purchase_failed
    else -> when (where) {
        ErrorContext.LOGIN -> R.string.error_login_failed_generic
        ErrorContext.REGISTER -> R.string.error_register_failed_generic
        ErrorContext.CHANGE_PASSWORD -> R.string.error_change_password_generic
        ErrorContext.EDIT_PROFILE -> R.string.error_edit_profile_generic
        ErrorContext.DELETE_ACCOUNT -> R.string.error_delete_account_generic
        else -> R.string.error_unexpected
    }
}

@Composable
fun ErrorCode.message(where: ErrorContext = ErrorContext.GENERAL): String = toMessage(LocalContext.current, where)

@Composable
fun FeedTab.label(): String = when (this) {
    FeedTab.FEATURED -> stringResource(R.string.feed_tab_featured)
    FeedTab.LATEST -> stringResource(R.string.feed_tab_latest)
    FeedTab.FOLLOWING -> stringResource(R.string.feed_tab_following)
    FeedTab.MOST_LIKED -> stringResource(R.string.feed_tab_most_liked)
}

@Composable
fun TimeRange.label(): String = when (this) {
    TimeRange.TODAY -> stringResource(R.string.time_range_today)
    TimeRange.WEEK -> stringResource(R.string.time_range_week)
    TimeRange.MONTH -> stringResource(R.string.time_range_month)
    TimeRange.ALL_TIME -> stringResource(R.string.time_range_all)
}

@Composable
fun LibraryCategory.title(playlistName: String? = null): String = when (this) {
    LibraryCategory.LIKED -> stringResource(R.string.library_liked)
    LibraryCategory.DOWNLOADED -> stringResource(R.string.library_downloaded)
    LibraryCategory.SHARED -> stringResource(R.string.library_shared)
    LibraryCategory.DRAFTS -> stringResource(R.string.library_drafts)
    LibraryCategory.COMPLETED -> stringResource(R.string.library_completed)
    LibraryCategory.DAILIES -> stringResource(R.string.library_dailies)
    LibraryCategory.PLAYLIST -> playlistName ?: stringResource(R.string.library_playlist)
}

@Composable
fun Difficulty.label(): String = when (this) {
    Difficulty.EASY -> stringResource(R.string.difficulty_easy)
    Difficulty.MEDIUM -> stringResource(R.string.difficulty_medium)
    Difficulty.HARD -> stringResource(R.string.difficulty_hard)
}

/** "5×5"; the multiplication sign reads the same in both languages. */
fun boardSizeText(size: Int): String = "$size×$size"

/** The app language's locale, for case changes on display text (Turkish dotted İ: "ÖZELLEŞTİRME"). */
@Composable
fun appLocale(): Locale = LocalConfiguration.current.locales[0]

/** Display text in capitals by the app language's rules. Not for identifiers such as usernames. */
@Composable
fun String.uppercaseForDisplay(): String = uppercase(appLocale())

@Composable
fun authorName(author: String?): String = when {
    author == null -> stringResource(R.string.common_anonymous)
    isGuestName(author) -> stringResource(R.string.common_guest)
    else -> author
}

/** "@name"; a silent guest reads "Guest", an unknown author "Anonymous". */
@Composable
fun authorHandle(author: String?): String = if (author == null || isGuestName(author)) authorName(author) else "@$author"

/** "5 hr. ago" in the app's current locale (DateUtils follows the per-app language); empty when unknown. */
@Composable
fun relativeTime(epochMillis: Long?, now: Long = System.currentTimeMillis()): String = when {
    epochMillis == null -> ""
    // Also a server clock slightly ahead of the phone's.
    now - epochMillis < DateUtils.MINUTE_IN_MILLIS -> stringResource(R.string.time_just_now)
    else -> DateUtils.getRelativeTimeSpanString(epochMillis, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
}

private val levelTitle = Regex("Level ([0-9]+)")

/** Campaign levels come from the server as "Level 5": the app writes them in its own language. */
@Composable
fun puzzleTitle(title: String): String {
    val level = levelTitle.matchEntire(title)?.groupValues?.get(1)?.toIntOrNull() ?: return title
    return stringResource(R.string.puzzle_level_title, level)
}
