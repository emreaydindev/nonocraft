package com.neilb.nonocraft.presentation.navigation

import kotlinx.serialization.Serializable

@Serializable sealed interface Route {
    @Serializable data object Splash : Route
    @Serializable data object Onboarding : Route

    @Serializable data object AuthRoot : Route
    @Serializable data object AuthGateway : Route
    @Serializable data object Login : Route
    @Serializable data object Register : Route
    @Serializable data object ForgotPassword : Route
    @Serializable data class ResetPassword(val email: String) : Route

    @Serializable data object DashboardRoot : Route
    @Serializable data object Playground : Route
    @Serializable data object Feed : Route
    @Serializable data object Library : Route
    @Serializable data object Account : Route

    @Serializable data object Tutorial : Route
    /**
     * [mode] is a `GameMode.apiName` (classic / hardcore / colored). [resume]: continue the device's
     * draft (`GameViewModel.RESUME_KEY`; the draft's mode wins and a random board comes back).
     */
    @Serializable data class Game(val gameId: String, val mode: String = "classic", val resume: Boolean = false) : Route
    /** [draftId]: open that local crafting draft; null starts a new board. */
    @Serializable data class Crafting(val draftId: String? = null) : Route
    @Serializable data object CampaignMap : Route
    @Serializable data object DailyCalendar : Route
    /** [from] is a `PaywallSource` id. */
    @Serializable data class Premium(val from: String) : Route

    @Serializable data object SettingsRoot : Route
    @Serializable data object SettingsMain : Route
    @Serializable data object SettingsTheme : Route
    @Serializable data object SettingsAppIcon : Route
    @Serializable data object SettingsEditProfile : Route
    @Serializable data object SettingsChangePassword : Route
    @Serializable data object SettingsNotifications : Route
    @Serializable data object SettingsBlockedUsers : Route

    @Serializable data class Profile(val userId: String) : Route
    /** [kind]: a FollowListKind name (`FOLLOWERS` / `FOLLOWING`). */
    @Serializable data class FollowList(val userId: String, val kind: String) : Route
    @Serializable data object Leaderboard : Route

    @Serializable data class LibraryDetail(val categoryId: String) : Route
}