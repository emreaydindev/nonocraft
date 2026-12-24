package com.neilb.nonocraft.di

import com.neilb.nonocraft.data.session.ReloadSignal
import com.neilb.nonocraft.data.repository.OfflineRepositoryImpl
import com.neilb.nonocraft.data.repository.AiRepositoryImpl
import com.neilb.nonocraft.domain.repository.AiRepository
import com.neilb.nonocraft.domain.repository.OfflineRepository

import com.neilb.nonocraft.common.AppScope
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.SessionCache
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.repository.AdsRepositoryImpl
import com.neilb.nonocraft.data.repository.AuthRepositoryImpl
import com.neilb.nonocraft.data.repository.MonetizationRepositoryImpl
import com.neilb.nonocraft.domain.repository.AdsRepository
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import com.neilb.nonocraft.data.repository.DailyRepositoryImpl
import com.neilb.nonocraft.data.repository.CampaignRepositoryImpl
import com.neilb.nonocraft.data.local.CraftDraftStore
import com.neilb.nonocraft.data.local.GameDraftStore
import com.neilb.nonocraft.data.local.PreferencesStore
import com.neilb.nonocraft.data.repository.AnalyticsRepositoryImpl
import com.neilb.nonocraft.domain.repository.AnalyticsRepository
import com.neilb.nonocraft.data.local.PushStateStore
import com.neilb.nonocraft.data.local.SharedLinkStore
import com.neilb.nonocraft.data.repository.NotificationRepositoryImpl
import com.neilb.nonocraft.domain.repository.NotificationRepository
import com.neilb.nonocraft.domain.repository.PreferencesRepository
import com.neilb.nonocraft.data.repository.EconomyRepositoryImpl
import com.neilb.nonocraft.data.repository.FeedRepositoryImpl
import com.neilb.nonocraft.data.repository.PlaylistRepositoryImpl
import com.neilb.nonocraft.data.repository.LibraryRepositoryImpl
import com.neilb.nonocraft.data.repository.ProfileRepositoryImpl
import com.neilb.nonocraft.data.repository.PremiumRepositoryImpl
import com.neilb.nonocraft.data.repository.PuzzleRepositoryImpl
import com.neilb.nonocraft.data.repository.RankingRepositoryImpl
import com.neilb.nonocraft.data.repository.ConfigRepositoryImpl
import com.neilb.nonocraft.domain.repository.ConfigRepository
import com.neilb.nonocraft.data.repository.SocialRepositoryImpl
import com.neilb.nonocraft.data.repository.UserRepositoryImpl
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.repository.AuthRepository
import com.neilb.nonocraft.domain.repository.DailyRepository
import com.neilb.nonocraft.domain.repository.CampaignRepository
import com.neilb.nonocraft.domain.repository.CraftDraftRepository
import com.neilb.nonocraft.domain.repository.GameDraftRepository
import com.neilb.nonocraft.domain.repository.EconomyRepository
import com.neilb.nonocraft.domain.repository.FeedRepository
import com.neilb.nonocraft.domain.repository.PlaylistRepository
import com.neilb.nonocraft.domain.repository.LibraryRepository
import com.neilb.nonocraft.domain.repository.ProfileRepository
import com.neilb.nonocraft.domain.repository.PremiumRepository
import com.neilb.nonocraft.domain.repository.PuzzleRepository
import com.neilb.nonocraft.domain.repository.RankingRepository
import com.neilb.nonocraft.domain.repository.SocialRepository
import com.neilb.nonocraft.domain.repository.UserRepository
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val repositoryModule = module {
    single<TimeProvider> { TimeProvider.System }
    single { AppScope() }
    singleOf(::TokenManager)
    singleOf(::SessionCache)
    singleOf(::SessionManager)
    singleOf(::ReloadSignal)

    singleOf(::AuthRepositoryImpl) { bind<AuthRepository>() }
    singleOf(::UserRepositoryImpl) { bind<UserRepository>() }
    singleOf(::PuzzleRepositoryImpl) { bind<PuzzleRepository>() }
    singleOf(::SocialRepositoryImpl) { bind<SocialRepository>() }
    singleOf(::PlaylistRepositoryImpl) { bind<PlaylistRepository>() }
    singleOf(::LibraryRepositoryImpl) { bind<LibraryRepository>() }
    singleOf(::ProfileRepositoryImpl) { bind<ProfileRepository>() }
    singleOf(::FeedRepositoryImpl) { bind<FeedRepository>() }
    singleOf(::DailyRepositoryImpl) { bind<DailyRepository>() }
    singleOf(::CampaignRepositoryImpl) { bind<CampaignRepository>() }
    singleOf(::GameDraftStore) { bind<GameDraftRepository>() }
    singleOf(::CraftDraftStore) { bind<CraftDraftRepository>() }
    singleOf(::PreferencesStore) { bind<PreferencesRepository>() }
    singleOf(::PushStateStore)
    single { SharedLinkStore() }
    singleOf(::NotificationRepositoryImpl) { bind<NotificationRepository>() }
    singleOf(::RankingRepositoryImpl) { bind<RankingRepository>() }
    singleOf(::ConfigRepositoryImpl) { bind<ConfigRepository>() }
    singleOf(::PremiumRepositoryImpl) { bind<PremiumRepository>() }
    singleOf(::EconomyRepositoryImpl) { bind<EconomyRepository>() }
    singleOf(::OfflineRepositoryImpl) { bind<OfflineRepository>() }
    singleOf(::AiRepositoryImpl) { bind<AiRepository>() }
    // StoreBilling and AdService come from the platform (see monetizationModule).
    single<MonetizationRepository> { MonetizationRepositoryImpl(get(), get(), get(), get()) }
    singleOf(::AdsRepositoryImpl) { bind<AdsRepository>() }
    singleOf(::AnalyticsRepositoryImpl) { bind<AnalyticsRepository>() }
}
