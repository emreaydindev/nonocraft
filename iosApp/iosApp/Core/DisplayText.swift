import Foundation
import Shared

/// Where an error is shown, so the same code can read differently per screen.
enum ErrorContext {
    case general, login, register, forgotPassword, resetPassword, changePassword, editProfile, deleteAccount, feed, game
}

extension ErrorCode {
    /// Text for a shared error code on the screen it appears on.
    func message(_ context: ErrorContext = .general) -> String {
        switch (self, context) {
        case (.network, _): return L10n.string("error_network")
        case (.unauthorized, .login), (.invalidCredentials, _): return L10n.string("error_invalid_credentials")
        case (.conflict, .register): return L10n.string("error_email_or_username_taken")
        case (.unauthorized, .changePassword), (.wrongPassword, _): return L10n.string("error_wrong_password")
        case (.notFound, .resetPassword), (.validation, .resetPassword), (.invalidCode, _): return L10n.string("error_invalid_code")
        case (.conflict, .editProfile), (.usernameTaken, _): return L10n.string("error_username_taken")
        case (.notFound, .game), (.puzzleNotFound, _): return L10n.string("error_puzzle_not_found")
        case (.puzzleNotUnique, _): return L10n.string("error_puzzle_not_unique")
        case (.puzzleEmptyLine, _): return L10n.string("error_puzzle_empty_line")
        case (.premiumRequired, _): return L10n.string(Shop.isOpen ? "error_premium_required" : "error_daily_too_old")
        case (.dailyNotReleased, _): return L10n.string("error_daily_not_released")
        case (.levelLocked, _): return L10n.string("error_level_locked")
        case (.downloadLimit, _): return L10n.string("error_download_limit")
        case (.hintsOffline, _): return L10n.string("error_hints_offline")
        case (.userBlocked, _): return L10n.string("error_user_blocked")
        case (.userBanned, _): return L10n.string("error_user_banned")
        case (.usernameReserved, _): return L10n.string("error_username_reserved")
        case (.inappropriateContent, _): return L10n.string("error_inappropriate_content")
        case (.emailTaken, _): return L10n.string("error_email_taken")
        case (.sessionExpired, _), (.unauthorized, _): return L10n.string("error_session_expired")
        case (.emailNotVerified, _): return L10n.string("error_email_not_verified")
        case (.insufficientCrystals, _): return L10n.string("error_insufficient_crystals")
        case (.dailyLimitReached, _): return L10n.string("error_daily_limit")
        case (.aiFailed, _): return L10n.string("error_ai_failed")
        case (.aiDisabled, _): return L10n.string("error_ai_disabled")
        case (.aiCapacityReached, _): return L10n.string("error_ai_capacity")
        case (.googleSignInFailed, _): return L10n.string("error_google_sign_in")
        case (.rateLimited, _): return L10n.string("error_rate_limited")
        case (.proPending, _) where !Shop.isOpen: return L10n.string("error_unexpected")
        case (.proPending, _): return L10n.string("error_pro_pending")
        case (.maintenance, _): return L10n.string("error_maintenance")
        case (.socialOff, _): return L10n.string("error_social_off")
        case (.server, _): return L10n.string("error_server")
        case (.adNotReady, _): return L10n.string("error_ad_not_ready")
        case (.adNotCompleted, _): return L10n.string("error_ad_not_completed")
        case (.adNotVerified, _), (.adRequired, _): return L10n.string("error_ad_not_verified")
        case (.adDailyCap, _): return L10n.string("error_ad_daily_cap")
        case (.purchaseNotAllowed, _): return L10n.string("error_purchase_not_allowed")
        case (.storeUnavailable, _): return L10n.string("error_store_unavailable")
        case (.productUnavailable, _): return L10n.string("error_product_unavailable")
        case (.purchaseFailed, _): return L10n.string("error_purchase_failed")
        case (_, .login): return L10n.string("error_login_failed_generic")
        case (_, .register): return L10n.string("error_register_failed_generic")
        case (_, .changePassword): return L10n.string("error_change_password_generic")
        case (_, .editProfile): return L10n.string("error_edit_profile_generic")
        case (_, .deleteAccount): return L10n.string("error_delete_account_generic")
        default: return L10n.string("error_unexpected")
        }
    }
}

extension FeedTab {
    var label: String {
        switch self {
        case .featured: L10n.string("feed_tab_featured")
        case .latest: L10n.string("feed_tab_latest")
        case .following: L10n.string("feed_tab_following")
        case .mostLiked: L10n.string("feed_tab_most_liked")
        }
    }
}

extension TimeRange {
    var label: String {
        switch self {
        case .today: L10n.string("time_range_today")
        case .week: L10n.string("time_range_week")
        case .month: L10n.string("time_range_month")
        case .allTime: L10n.string("time_range_all")
        }
    }
}

extension LibraryCategory {
    func title(playlistName: String? = nil) -> String {
        switch self {
        case .liked: L10n.string("library_liked")
        case .downloaded: L10n.string("library_downloaded")
        case .shared: L10n.string("library_shared")
        case .drafts: L10n.string("library_drafts")
        case .completed: L10n.string("library_completed")
        case .playlist: playlistName ?? L10n.string("library_playlist")
        }
    }
}

extension Difficulty {
    var label: String {
        switch self {
        case .easy: L10n.string("difficulty_easy")
        case .medium: L10n.string("difficulty_medium")
        case .hard: L10n.string("difficulty_hard")
        }
    }
}

enum DisplayText {
    /// "5×5"; the multiplication sign reads the same in both languages.
    static func boardSize(_ size: Int32) -> String { "\(size)×\(size)" }

    static func author(_ author: String?) -> String {
        guard let author else { return L10n.string("common_anonymous") }
        return isGuest(author) ? L10n.string("common_guest") : author
    }

    /// Silent guests have a server name (`guest_<hex>`) that means nothing to people.
    private static func isGuest(_ name: String) -> Bool { GuestNameKt.isGuestName(username: name) }

    /// "@name", or the localized "Anonymous" when unknown.
    static func handle(_ author: String?) -> String {
        guard let author, !isGuest(author) else { return DisplayText.author(author) }
        return "@\(author)"
    }

    /// "5 hr. ago" in the app's current locale; empty when unknown.
    static func relativeTime(_ epochMillis: KotlinLong?, now: Date = .now) -> String {
        guard let epochMillis else { return "" }
        let date = Date(timeIntervalSince1970: TimeInterval(epochMillis.int64Value) / 1000)
        // Also a server clock slightly ahead of the phone's.
        guard now.timeIntervalSince(date) >= 60 else { return L10n.string("time_just_now") }
        let formatter = RelativeDateTimeFormatter()
        formatter.locale = L10n.locale
        formatter.unitsStyle = .abbreviated
        return formatter.localizedString(for: date, relativeTo: now)
    }
}

extension FeedNotice {
    /// A post-menu result (report, block, download) as a toast.
    var message: String {
        switch self {
        case .reported: L10n.string("report_done")
        case .blocked: L10n.string("block_done")
        case .failed: L10n.string("action_failed")
        case .avatarSet: L10n.string("avatar_set_done")
        case .deleted: L10n.string("post_deleted_done")
        case .downloaded: L10n.string("download_done")
        case .downloadPro: L10n.string(Shop.isOpen ? "error_premium_required" : "download_failed")
        case .downloadLimit: L10n.string("error_download_limit")
        case .downloadFailed: L10n.string("download_failed")
        }
    }
}

extension OfficialTitle {
    /// "Level 5" or "Daily · 22 Dec"; the picture's name follows once the player solved it.
    var text: String { name.map { L10n.format("title_with_name", unnamedText, $0.label(language: L10n.languageCode)) } ?? unnamedText }

    /// The same without the name, for titles while playing and for links.
    var unnamedText: String {
        if let level = level?.intValue { return L10n.format("puzzle_level_title", level) }
        if let day { return L10n.format("game_title_daily", DayText.short(day)) }
        return L10n.string("game_title_daily_plain")
    }
}

extension PostItem {
    /// Levels and dailies don't say what they show until they are solved (D§8).
    var displayTitle: String { officialTitle?.text ?? title }
}
