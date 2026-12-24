package com.neilb.nonocraft.di

import com.neilb.nonocraft.presentation.screens.daily.DailyCalendarViewModel
import com.neilb.nonocraft.presentation.navigation.AppViewModel
import com.neilb.nonocraft.presentation.screens.auth.AuthViewModel
import com.neilb.nonocraft.presentation.screens.auth.verify.EmailVerificationViewModel
import com.neilb.nonocraft.presentation.screens.campaign.CampaignMapViewModel
import com.neilb.nonocraft.presentation.screens.crafting.CraftingViewModel
import com.neilb.nonocraft.presentation.screens.comments.CommentsViewModel
import com.neilb.nonocraft.presentation.screens.playlist.AddToPlaylistViewModel
import com.neilb.nonocraft.presentation.screens.auth.forgot_password.ForgotPasswordViewModel
import com.neilb.nonocraft.presentation.screens.auth.forgot_password.ResetPasswordViewModel
import com.neilb.nonocraft.presentation.screens.auth.login.LoginViewModel
import com.neilb.nonocraft.presentation.screens.auth.register.RegisterViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.account.AccountViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.library.LibraryViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.playground.PlaygroundViewModel
import com.neilb.nonocraft.presentation.screens.gameplay.GameViewModel
import com.neilb.nonocraft.presentation.screens.intro.SplashViewModel
import com.neilb.nonocraft.presentation.screens.premium.PremiumViewModel
import com.neilb.nonocraft.presentation.screens.settings.SettingsViewModel
import com.neilb.nonocraft.presentation.screens.settings.subscreens.blocked.BlockedUsersViewModel
import com.neilb.nonocraft.presentation.screens.settings.subscreens.account.ChangePasswordViewModel
import com.neilb.nonocraft.presentation.screens.settings.subscreens.account.EditProfileViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.library.detail.LibraryDetailViewModel
import com.neilb.nonocraft.presentation.screens.profile.ProfileViewModel
import com.neilb.nonocraft.presentation.screens.settings.subscreens.notifications.NotificationSettingsViewModel
import com.neilb.nonocraft.presentation.screens.profile.follow.FollowListViewModel
import com.neilb.nonocraft.presentation.screens.leaderboard.LeaderboardViewModel
import com.neilb.nonocraft.presentation.screens.avatar.AvatarPickerViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val viewModelModule = module {
    viewModelOf(::FeedViewModel)
    viewModelOf(::LibraryDetailViewModel)
    viewModelOf(::ProfileViewModel)
    viewModelOf(::FollowListViewModel)
    viewModelOf(::LeaderboardViewModel)
    viewModelOf(::AccountViewModel)
    viewModelOf(::AvatarPickerViewModel)
    viewModelOf(::AppViewModel)
    viewModelOf(::AuthViewModel)
    viewModelOf(::EmailVerificationViewModel)
    viewModelOf(::CampaignMapViewModel)
    viewModelOf(::DailyCalendarViewModel)
    viewModelOf(::CommentsViewModel)
    viewModelOf(::AddToPlaylistViewModel)
    viewModelOf(::ChangePasswordViewModel)
    viewModelOf(::CraftingViewModel)
    viewModelOf(::EditProfileViewModel)
    viewModelOf(::NotificationSettingsViewModel)
    viewModelOf(::BlockedUsersViewModel)
    viewModelOf(::ForgotPasswordViewModel)
    // Over the 22 parameters viewModelOf takes.
    viewModel {
        GameViewModel(
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
            get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get(),
            get(), get(), get(), get(), get(), get(), get(),
        )
    }
    viewModelOf(::LibraryViewModel)
    viewModelOf(::LoginViewModel)
    viewModelOf(::PlaygroundViewModel)
    viewModelOf(::PremiumViewModel)
    viewModelOf(::RegisterViewModel)
    viewModelOf(::ResetPasswordViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::SplashViewModel)
}
