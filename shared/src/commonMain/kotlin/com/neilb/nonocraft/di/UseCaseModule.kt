package com.neilb.nonocraft.di

import com.neilb.nonocraft.domain.use_case.auth.ForgotPassword
import com.neilb.nonocraft.domain.use_case.auth.GoogleLogin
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
import com.neilb.nonocraft.domain.use_case.monetization.AfterWinDismissed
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
import com.neilb.nonocraft.domain.use_case.puzzle.PublishPuzzle
import com.neilb.nonocraft.domain.use_case.user.ChangePassword
import com.neilb.nonocraft.domain.use_case.user.DeleteAccount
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
    factoryOf(::ForgotPassword)
    factoryOf(::ResetPassword)
    factoryOf(::VerifyEmail)

    factoryOf(::GetPuzzle)
    factoryOf(::GetPuzzles)
    factoryOf(::GetFeed)
    factoryOf(::ToggleLike)
    factoryOf(::SetFollowing)
    factoryOf(::PublishPuzzle)
    factoryOf(::GetDailyPuzzle)
    factoryOf(::GetDailyDays)
    factoryOf(::GetCampaignProgress)
    factoryOf(::ObserveCampaignProgress)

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
    factoryOf(::StartAds)
    factory { WatchRewardedAd(get(), get(), get()) }
    factoryOf(::UseSessionHint)

    factoryOf(::GetMyProfile)
    factoryOf(::UpdateProfile)
    factoryOf(::ChangePassword)
    factoryOf(::DeleteAccount)
}
