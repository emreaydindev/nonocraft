import Foundation
import Shared

enum AuthRoute: Hashable {
    case login, register, forgotPassword, resetPassword(email: String)
}

enum SettingsRoute: Hashable {
    case theme, appIcon, editProfile, changePassword, notifications, blockedUsers
}

/// Screens pushed on top of the dashboard.
enum AppRoute: Hashable {
    case settings
    case settingsSub(SettingsRoute)
    case premium(PaywallSource)
    /// `draftId` opens that local crafting draft; nil starts a new board.
    case crafting(draftId: String? = nil)
    case campaignMap
    case dailyCalendar
    case tutorial
    /// `mode` is a `GameMode.apiName` (classic / hardcore / colored). `resume` continues the
    /// device's draft (its own mode; a random board comes back).
    case game(id: String, mode: String = "classic", resume: Bool = false)
    case libraryDetail(id: String)
    case profile(userId: String)
    /// `kind`: `followers` or `following` (a FollowListKind name).
    case followList(userId: String, kind: String)
    case leaderboard
}
