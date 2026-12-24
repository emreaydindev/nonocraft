package com.neilb.nonocraft.di

import com.neilb.nonocraft.common.AppEnvironment
import com.neilb.nonocraft.common.Constants
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import com.neilb.nonocraft.domain.platform.AdService
import com.neilb.nonocraft.domain.platform.AnalyticsSender
import com.neilb.nonocraft.domain.platform.NoAdService
import com.neilb.nonocraft.domain.platform.NoAnalyticsSender
import com.neilb.nonocraft.domain.platform.NoPushMessaging
import com.neilb.nonocraft.domain.platform.PushMessaging
import com.neilb.nonocraft.domain.platform.StoreBilling
import com.neilb.nonocraft.domain.platform.UnavailableStoreBilling

/** Platform bindings: HTTP engine and the key-value store behind TokenManager. */
expect val platformModule: Module

val sharedModules: List<Module>
    get() = listOf(platformModule, networkModule, repositoryModule, useCaseModule, viewModelModule)

/**
 * [billing] and [ads] are the native RevenueCat and Google Mobile Ads implementations; without
 * them nothing can be bought and no ad shows (tests, previews). [push] is the platform's push
 * service (FCM on Android); without it nothing registers for notifications. [analytics] is Firebase
 * Analytics; without it no usage statistics are sent.
 */
fun initKoin(
    environment: AppEnvironment = AppEnvironment.STAGING,
    billing: StoreBilling = UnavailableStoreBilling,
    ads: AdService = NoAdService,
    push: PushMessaging = NoPushMessaging,
    analytics: AnalyticsSender = NoAnalyticsSender,
    appDeclaration: KoinAppDeclaration = {},
): KoinApplication {
    Constants.environment = environment
    return startKoin {
        appDeclaration()
        modules(sharedModules + monetizationModule(billing, ads, push, analytics))
    }
}

fun monetizationModule(
    billing: StoreBilling,
    ads: AdService,
    push: PushMessaging = NoPushMessaging,
    analytics: AnalyticsSender = NoAnalyticsSender,
): Module = module {
    single<StoreBilling> { billing }
    single<AdService> { ads }
    single<PushMessaging> { push }
    single<AnalyticsSender> { analytics }
}
