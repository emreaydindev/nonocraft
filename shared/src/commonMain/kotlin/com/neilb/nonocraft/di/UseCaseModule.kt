package com.neilb.nonocraft.di

import com.neilb.nonocraft.domain.use_case.daily.GetDailyMonth
import com.neilb.nonocraft.domain.use_case.daily.GetFirstDailyDate
import com.neilb.nonocraft.domain.use_case.campaign.LoadSolvedArt
import com.neilb.nonocraft.domain.use_case.campaign.ObserveSolvedArt
import com.neilb.nonocraft.domain.use_case.ai.GetAiQuota
import com.neilb.nonocraft.domain.use_case.ai.GenerateAiPuzzle
import com.neilb.nonocraft.domain.use_case.ai.PhotoToPuzzle
import com.neilb.nonocraft.domain.use_case.ai.ColorizeDrawing
import com.neilb.nonocraft.domain.use_case.ai.SuggestDrawingFix
import com.neilb.nonocraft.domain.use_case.offline.*

import com.neilb.nonocraft.domain.use_case.auth.ForgotPassword
import com.neilb.nonocraft.domain.use_case.auth.GoogleLogin
import com.neilb.nonocraft.domain.use_case.auth.AppleLogin
import com.neilb.nonocraft.domain.use_case.auth.SendVerificationCode
import com.neilb.nonocraft.domain.use_case.auth.VerifyEmailCode
import com.neilb.nonocraft.domain.use_case.auth.Login
import com.neilb.nonocraft.domain.use_case.auth.Register
import com.neilb.nonocraft.domain.use_case.auth.ResetPassword
import com.neilb.nonocraft.domain.use_case.auth.VerifyEmail
import com.neilb.nonocraft.domain.use_case.economy.AbandonPlaySession
import com.neilb.nonocraft.domain.use_case.economy.CompletePlaySession
import com.neilb.nonocraft.domain.use_case.economy.FailPlaySession
import com.neilb.nonocraft.domain.use_case.economy.GetWallet
import com.neilb.nonocraft.domain.use_case.economy.ObserveWallet
import com.neilb.nonocraft.domain.use_case.economy.RevivePlaySession
import com.neilb.nonocraft.domain.use_case.economy.StartPlaySession
import com.neilb.nonocraft.domain.use_case.economy.GetPlaySession
import com.neilb.nonocraft.domain.use_case.economy.UseSessionHint
import com.neilb.nonocraft.domain.use_case.analytics.AnalyticsChoice
import com.neilb.nonocraft.domain.use_case.analytics.TrackEvent
import com.neilb.nonocraft.domain.use_case.monetization.AfterWinDismissed
import com.neilb.nonocraft.domain.use_case.notification.CompletePushPrompt
import com.neilb.nonocraft.domain.use_case.notification.ObservePushPrompt
import com.neilb.nonocraft.domain.use_case.notification.SyncPushToken
import com.neilb.nonocraft.domain.use_case.notification.UnregisterPushToken
import com.neilb.nonocraft.domain.use_case.monetization.GetStoreProducts
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.domain.use_case.monetization.PurchaseProduct
import com.neilb.nonocraft.domain.use_case.monetization.RestorePurchases
import com.neilb.nonocraft.domain.use_case.monetization.StartAds
import com.neilb.nonocraft.domain.use_case.monetization.WatchRewardedAd
import com.neilb.nonocraft.domain.use_case.puzzle.GetPuzzle
import com.neilb.nonocraft.domain.use_case.feed.GetFeed
import com.neilb.nonocraft.domain.use_case.puzzle.GetPuzzles
import com.neilb.nonocraft.domain.use_case.puzzle.ToggleLike
import com.neilb.nonocraft.domain.use_case.user.SetFollowing
import com.neilb.nonocraft.domain.use_case.social.DeleteComment
import com.neilb.nonocraft.domain.use_case.social.GetComments
import com.neilb.nonocraft.domain.use_case.social.PostComment
import com.neilb.nonocraft.domain.use_case.social.ReportContent
import com.neilb.nonocraft.domain.use_case.social.SetBlocked
import com.neilb.nonocraft.domain.use_case.social.GetBlockedUsers
import com.neilb.nonocraft.domain.use_case.playlist.CreatePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.DeletePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylistPuzzles
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylists
import com.neilb.nonocraft.domain.use_case.playlist.RenamePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.SetPuzzleInPlaylist
import com.neilb.nonocraft.domain.use_case.library.GetLibraryCounts
import com.neilb.nonocraft.domain.use_case.library.GetLibraryPage
import com.neilb.nonocraft.domain.use_case.profile.GetAvatar
import com.neilb.nonocraft.domain.use_case.notification.GetNotificationPreferences
import com.neilb.nonocraft.domain.use_case.notification.UpdateNotificationPreferences
import com.neilb.nonocraft.domain.use_case.settings.ObservePreferences
import com.neilb.nonocraft.domain.use_case.settings.UpdatePreferences
import com.neilb.nonocraft.domain.use_case.settings.ObserveAppearance
import com.neilb.nonocraft.domain.use_case.settings.SelectAppearance
import com.neilb.nonocraft.domain.use_case.profile.GetFollowList
import com.neilb.nonocraft.domain.use_case.ranking.GetLeaderboard
import com.neilb.nonocraft.domain.use_case.config.DismissUpdatePrompt
import com.neilb.nonocraft.domain.use_case.config.GetAppGate
import com.neilb.nonocraft.domain.use_case.config.ObserveRemoteConfig
import com.neilb.nonocraft.domain.use_case.config.RefreshRemoteConfig
import com.neilb.nonocraft.domain.use_case.profile.GetUserProfile
import com.neilb.nonocraft.domain.use_case.profile.GetUserPuzzles
import com.neilb.nonocraft.domain.use_case.social.ToggleCommentLike
import com.neilb.nonocraft.domain.use_case.puzzle.PublishPuzzle
import com.neilb.nonocraft.domain.use_case.user.ChangePassword
import com.neilb.nonocraft.domain.use_case.user.DeleteAccount
import com.neilb.nonocraft.domain.use_case.user.ExportMyData
import com.neilb.nonocraft.domain.use_case.puzzle.DeletePuzzle
import com.neilb.nonocraft.domain.use_case.user.SetAvatar
import com.neilb.nonocraft.domain.use_case.user.SetAvatarDrawing
import com.neilb.nonocraft.domain.use_case.user.GetMyProfile
import com.neilb.nonocraft.domain.use_case.user.UpdateProfile
import com.neilb.nonocraft.domain.use_case.daily.GetDailyDays
import com.neilb.nonocraft.domain.use_case.daily.GetDailyPuzzle
import com.neilb.nonocraft.domain.use_case.campaign.GetCampaignProgress
import com.neilb.nonocraft.domain.use_case.campaign.ObserveCampaignProgress
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module

val useCaseModule = module {
    factoryOf(::Login)
    factoryOf(::Register)
    factoryOf(::GoogleLogin)
    factoryOf(::AppleLogin)
    factoryOf(::SendVerificationCode)
    factoryOf(::VerifyEmailCode)
    factoryOf(::ForgotPassword)
    factoryOf(::ResetPassword)
    factoryOf(::VerifyEmail)

    factoryOf(::GetPuzzle)
    factoryOf(::GetPuzzles)
    factoryOf(::GetFeed)
    factoryOf(::ToggleLike)
    factoryOf(::SetFollowing)
    factoryOf(::GetComments)
    factoryOf(::PostComment)
    factoryOf(::DeleteComment)
    factoryOf(::ToggleCommentLike)
    factoryOf(::ReportContent)
    factoryOf(::SetBlocked)
    factoryOf(::GetBlockedUsers)
    factoryOf(::GetPlaylists)
    factoryOf(::GetPlaylist)
    factoryOf(::GetPlaylistPuzzles)
    factoryOf(::CreatePlaylist)
    factoryOf(::RenamePlaylist)
    factoryOf(::DeletePlaylist)
    factoryOf(::SetPuzzleInPlaylist)
    factoryOf(::GetLibraryCounts)
    factoryOf(::GetLibraryPage)
    factoryOf(::GetUserProfile)
    factoryOf(::GetNotificationPreferences)
    factoryOf(::UpdateNotificationPreferences)
    factoryOf(::ObservePreferences)
    factoryOf(::UpdatePreferences)
    factoryOf(::ObserveAppearance)
    factoryOf(::SelectAppearance)
    factoryOf(::GetUserPuzzles)
    factoryOf(::GetFollowList)
    factoryOf(::GetLeaderboard)
    factoryOf(::RefreshRemoteConfig)
    factoryOf(::ObserveRemoteConfig)
    factoryOf(::DismissUpdatePrompt)
    factoryOf(::GetAppGate)
    factoryOf(::GetAvatar)
    factoryOf(::PublishPuzzle)
    factoryOf(::GetDailyPuzzle)
    factoryOf(::GetDailyDays)
    factoryOf(::GetDailyMonth)
    factoryOf(::GetFirstDailyDate)
    factoryOf(::GetCampaignProgress)
    factoryOf(::ObserveCampaignProgress)
    factoryOf(::ObserveSolvedArt)
    factoryOf(::LoadSolvedArt)

    factoryOf(::GetWallet)
    factoryOf(::ObserveWallet)
    factoryOf(::StartPlaySession)
    factoryOf(::GetPlaySession)
    factoryOf(::CompletePlaySession)
    factoryOf(::FailPlaySession)
    factoryOf(::AbandonPlaySession)
    factoryOf(::RevivePlaySession)
    factoryOf(::GetStoreProducts)
    factoryOf(::PurchaseProduct)
    factoryOf(::RestorePurchases)
    factoryOf(::ObserveEntitlement)
    factoryOf(::AfterWinDismissed)
    factoryOf(::SyncPushToken)
    factoryOf(::UnregisterPushToken)
    factoryOf(::ObservePushPrompt)
    factoryOf(::CompletePushPrompt)
    factoryOf(::StartAds)
    factory { TrackEvent(get()) }
    factoryOf(::AnalyticsChoice)
    factory { WatchRewardedAd(get(), get(), get(), track = get()) }
    factoryOf(::UseSessionHint)

    factoryOf(::GetMyProfile)
    factoryOf(::UpdateProfile)
    factoryOf(::ChangePassword)
    factory { DeleteAccount(get(), get()) }
    factoryOf(::SetAvatar)
    factoryOf(::SetAvatarDrawing)
    factoryOf(::DeletePuzzle)
    factoryOf(::ExportMyData)

    // AI (D§5)
    factoryOf(::GetAiQuota)
    factoryOf(::GenerateAiPuzzle)
    factoryOf(::PhotoToPuzzle)
    factoryOf(::ColorizeDrawing)
    factoryOf(::SuggestDrawingFix)

    // Offline play (D§6)
    factoryOf(::OfflineAllowance)
    factoryOf(::ObserveDownloads)
    factoryOf(::DownloadPuzzle)
    factoryOf(::DownloadDailies)
    factoryOf(::RecordOfflineWin)
    factoryOf(::RemoveDownload)
    factoryOf(::GetDownloadedPuzzle)
    factoryOf(::QueueOfflineResult)
    factoryOf(::SyncOfflineResults)
    factoryOf(::RefreshAutoDownloads)
    factoryOf(::KeepOfflineInSync)
}
