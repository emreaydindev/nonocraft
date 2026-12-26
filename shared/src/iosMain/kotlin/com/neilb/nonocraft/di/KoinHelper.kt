package com.neilb.nonocraft.di

import com.neilb.nonocraft.presentation.screens.daily.DailyCalendarViewModel
import com.neilb.nonocraft.presentation.screens.avatar.AvatarPickerViewModel
import com.neilb.nonocraft.common.AppEnvironment
import com.neilb.nonocraft.presentation.screens.campaign.CampaignMapViewModel
import com.neilb.nonocraft.presentation.screens.crafting.CraftingViewModel
import com.neilb.nonocraft.presentation.screens.comments.CommentsViewModel
import com.neilb.nonocraft.presentation.screens.playlist.AddToPlaylistViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import com.neilb.nonocraft.presentation.navigation.AppViewModel
import com.neilb.nonocraft.presentation.screens.auth.AuthViewModel
import com.neilb.nonocraft.presentation.screens.auth.verify.EmailVerificationViewModel
import com.neilb.nonocraft.presentation.screens.auth.forgot_password.ForgotPasswordViewModel
import com.neilb.nonocraft.presentation.screens.auth.forgot_password.ResetPasswordViewModel
import com.neilb.nonocraft.presentation.screens.auth.login.LoginViewModel
import com.neilb.nonocraft.presentation.screens.auth.register.RegisterViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.account.AccountViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.library.LibraryViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.library.detail.LibraryDetailViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.playground.PlaygroundViewModel
import com.neilb.nonocraft.presentation.screens.settings.SettingsViewModel
import com.neilb.nonocraft.presentation.screens.settings.subscreens.blocked.BlockedUsersViewModel
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.use_case.profile.GetAvatar
import com.neilb.nonocraft.presentation.screens.settings.subscreens.notifications.NotificationSettingsViewModel
import com.neilb.nonocraft.presentation.screens.settings.subscreens.account.ChangePasswordViewModel
import com.neilb.nonocraft.presentation.screens.settings.subscreens.account.EditProfileViewModel
import com.neilb.nonocraft.presentation.screens.gameplay.GameViewModel
import com.neilb.nonocraft.presentation.screens.intro.SplashViewModel
import com.neilb.nonocraft.presentation.screens.premium.PremiumViewModel
import com.neilb.nonocraft.presentation.screens.profile.ProfileViewModel
import com.neilb.nonocraft.presentation.screens.profile.follow.FollowListViewModel
import com.neilb.nonocraft.presentation.screens.leaderboard.LeaderboardViewModel
import com.neilb.nonocraft.domain.platform.AdService
import com.neilb.nonocraft.domain.platform.AnalyticsSender
import com.neilb.nonocraft.domain.platform.PushMessaging
import com.neilb.nonocraft.domain.platform.StoreBilling
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import org.koin.core.parameter.parametersOf
import org.koin.mp.KoinPlatform
import kotlin.reflect.KClass

/**
 * Starts Koin for the iOS app; call once from `NonocraftApp.init` with the Swift RevenueCat,
 * Google Mobile Ads and Firebase implementations.
 */
/** [environment] is Info.plist `NonocraftEnvironment` ("staging" / "production"). */
fun doInitKoin(billing: StoreBilling, ads: AdService, push: PushMessaging, analytics: AnalyticsSender, environment: String?) {
    initKoin(environment = AppEnvironment.from(environment), billing = billing, ads = ads, push = push, analytics = analytics)
}

/** Whether this account has Pro (store or server); the shop itself may be closed on iPhone (D§3). */
fun hasPro(): Boolean = KoinPlatform.getKoin().get<MonetizationRepository>().isPro.value

/** The avatar drawn from [puzzleId] (cached), for rows whose ViewModel doesn't load avatars; null when it fails. */
suspend fun loadAvatar(puzzleId: String): Avatar? = KoinPlatform.getKoin().get<GetAvatar>()(puzzleId).data

/**
 * Owns the ViewModels of one SwiftUI screen. Swift keeps it alive for as long as the screen exists
 * and calls [clear] when the screen goes away, which cancels each ViewModel's viewModelScope.
 */
class ViewModelOwner {
    private val store = ViewModelStore()

    private val provider = ViewModelProvider.create(
        store = store,
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
                KoinPlatform.getKoin().get(modelClass)
        },
    )

    fun appViewModel(): AppViewModel = provider[AppViewModel::class]
    fun splashViewModel(): SplashViewModel = provider[SplashViewModel::class]
    fun authViewModel(): AuthViewModel = provider[AuthViewModel::class]
    fun emailVerificationViewModel(): EmailVerificationViewModel = provider[EmailVerificationViewModel::class]
    fun loginViewModel(): LoginViewModel = provider[LoginViewModel::class]
    fun registerViewModel(): RegisterViewModel = provider[RegisterViewModel::class]
    fun forgotPasswordViewModel(): ForgotPasswordViewModel = provider[ForgotPasswordViewModel::class]
    fun resetPasswordViewModel(): ResetPasswordViewModel = provider[ResetPasswordViewModel::class]
    fun premiumViewModel(): PremiumViewModel = provider[PremiumViewModel::class]
    fun playgroundViewModel(): PlaygroundViewModel = provider[PlaygroundViewModel::class]
    fun dailyCalendarViewModel(): DailyCalendarViewModel = provider[DailyCalendarViewModel::class]
    fun campaignMapViewModel(): CampaignMapViewModel = provider[CampaignMapViewModel::class]
    /** Its SavedStateHandle starts empty on iOS (no process restoration; the draft is in Library › Drafts). */
    fun craftingViewModel(): CraftingViewModel = providerWithArguments(emptyMap())[CraftingViewModel::class]
    fun libraryViewModel(): LibraryViewModel = provider[LibraryViewModel::class]
    fun accountViewModel(): AccountViewModel = provider[AccountViewModel::class]
    /** One per picker sheet. */
    fun avatarPickerViewModel(): AvatarPickerViewModel = provider[AvatarPickerViewModel::class]
    fun settingsViewModel(): SettingsViewModel = provider[SettingsViewModel::class]
    fun editProfileViewModel(): EditProfileViewModel = provider[EditProfileViewModel::class]
    fun changePasswordViewModel(): ChangePasswordViewModel = provider[ChangePasswordViewModel::class]
    fun notificationSettingsViewModel(): NotificationSettingsViewModel = provider[NotificationSettingsViewModel::class]

    fun blockedUsersViewModel(): BlockedUsersViewModel = provider[BlockedUsersViewModel::class]

    fun feedViewModel(): FeedViewModel = provider[FeedViewModel::class]
    fun leaderboardViewModel(): LeaderboardViewModel = provider[LeaderboardViewModel::class]

    // These read their argument from a SavedStateHandle, like the Android navigation routes.
    /** [mode]: `classic`, `hardcore` or `colored` (GameMode.apiName). [resume]: continue the device's draft. */
    fun gameViewModel(gameId: String, mode: String = "classic", resume: Boolean = false): GameViewModel =
        providerWithArguments(mapOf("gameId" to gameId, "mode" to mode, GameViewModel.RESUME_KEY to resume.toString()))[GameViewModel::class]

    /** One per comments sheet: each sheet has its own owner. */
    fun commentsViewModel(puzzleId: String): CommentsViewModel =
        providerWithArguments(mapOf(CommentsViewModel.PUZZLE_ID_KEY to puzzleId))[CommentsViewModel::class]

    /** One per add-to-playlist sheet, like the comments sheet. */
    fun addToPlaylistViewModel(puzzleId: String): AddToPlaylistViewModel =
        providerWithArguments(mapOf(AddToPlaylistViewModel.PUZZLE_ID_KEY to puzzleId))[AddToPlaylistViewModel::class]

    /** Each profile screen has its own owner, so stacked profiles each get one. */
    fun profileViewModel(userId: String): ProfileViewModel =
        providerWithArguments(mapOf(ProfileViewModel.USER_ID_KEY to userId))[ProfileViewModel::class]

    /** [kind]: `followers` or `following`. */
    fun followListViewModel(userId: String, kind: String): FollowListViewModel =
        providerWithArguments(mapOf(FollowListViewModel.USER_ID_KEY to userId, FollowListViewModel.KIND_KEY to kind))[FollowListViewModel::class]

    fun libraryDetailViewModel(categoryId: String): LibraryDetailViewModel =
        providerWithArguments(mapOf("categoryId" to categoryId))[LibraryDetailViewModel::class]

    private fun providerWithArguments(arguments: Map<String, String>) = ViewModelProvider.create(
        store = store,
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
                KoinPlatform.getKoin().get(modelClass) {
                    parametersOf(SavedStateHandle(arguments))
                }
        },
    )

    fun clear() = store.clear()
}
