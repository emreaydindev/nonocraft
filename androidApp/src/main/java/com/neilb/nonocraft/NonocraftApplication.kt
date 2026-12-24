package com.neilb.nonocraft

import com.neilb.nonocraft.common.AppEnvironment
import android.app.Application
import com.neilb.nonocraft.analytics.FirebaseAnalyticsSender
import com.neilb.nonocraft.di.androidServicesModule
import com.neilb.nonocraft.di.androidViewModelModule
import com.neilb.nonocraft.di.initKoin
import com.neilb.nonocraft.monetization.CurrentActivity
import com.neilb.nonocraft.monetization.GoogleAdService
import com.neilb.nonocraft.monetization.RevenueCatStoreBilling
import com.neilb.nonocraft.push.AndroidPushMessaging
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

class NonocraftApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val currentActivity = CurrentActivity(this)
        AndroidPushMessaging.createChannels(this)
        initKoin(
            environment = AppEnvironment.from(BuildConfig.APP_ENV),
            billing = RevenueCatStoreBilling(this, BuildConfig.REVENUECAT_API_KEY, currentActivity, debugLogs = BuildConfig.DEBUG),
            ads = GoogleAdService(this, currentActivity, BuildConfig.ADMOB_REWARDED_UNIT, BuildConfig.ADMOB_INTERSTITIAL_UNIT, isDebugBuild = BuildConfig.DEBUG),
            push = AndroidPushMessaging(this),
            analytics = FirebaseAnalyticsSender(this),
        ) {
            androidContext(this@NonocraftApplication)
            modules(androidServicesModule, androidViewModelModule, module { single { currentActivity } })
        }
    }
}
