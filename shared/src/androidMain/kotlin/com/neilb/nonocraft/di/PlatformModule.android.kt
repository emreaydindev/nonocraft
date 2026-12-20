package com.neilb.nonocraft.di

import android.content.Context
import com.neilb.nonocraft.data.local.DeviceSecretStore
import com.neilb.nonocraft.data.local.KeystoreSecureStorage
import com.neilb.nonocraft.data.local.SecureStorage
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.local.OfflineStore
import com.neilb.nonocraft.data.platform.AndroidNetworkMonitor
import com.neilb.nonocraft.data.platform.AndroidAppInfo
import com.neilb.nonocraft.domain.platform.AppInfo
import com.neilb.nonocraft.domain.platform.NetworkMonitor
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single<HttpClientEngine> { OkHttp.create() }
    single<Settings> {
        SharedPreferencesSettings(
            androidContext().getSharedPreferences(TokenManager.STORE_NAME, Context.MODE_PRIVATE)
        )
    }
    // Session tokens: Keystore-encrypted, never backed up (res/xml/data_extraction_rules.xml).
    single<SecureStorage> {
        KeystoreSecureStorage(androidContext().getSharedPreferences(KeystoreSecureStorage.STORE_NAME, Context.MODE_PRIVATE))
    }
    single {
        OfflineStore(SharedPreferencesSettings(androidContext().getSharedPreferences(OfflineStore.STORE_NAME, Context.MODE_PRIVATE)))
    }
    single<NetworkMonitor> { AndroidNetworkMonitor(androidContext()) }
    single<AppInfo> { AndroidAppInfo(androidContext()) }
    single {
        DeviceSecretStore(
            SharedPreferencesSettings(androidContext().getSharedPreferences(DeviceSecretStore.STORE_NAME, Context.MODE_PRIVATE))
        )
    }
}
