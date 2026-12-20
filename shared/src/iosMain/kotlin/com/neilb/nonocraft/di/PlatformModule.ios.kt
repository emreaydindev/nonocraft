package com.neilb.nonocraft.di

import com.neilb.nonocraft.data.local.DeviceSecretStore
import com.neilb.nonocraft.data.local.SecureStorage
import com.neilb.nonocraft.data.local.SettingsSecureStorage
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.local.OfflineStore
import com.neilb.nonocraft.data.platform.IosNetworkMonitor
import com.neilb.nonocraft.data.platform.IosAppInfo
import com.neilb.nonocraft.domain.platform.AppInfo
import com.neilb.nonocraft.domain.platform.NetworkMonitor
import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSUserDefaults

@OptIn(ExperimentalSettingsImplementation::class)
actual val platformModule: Module = module {
    single<HttpClientEngine> { Darwin.create() }
    single<Settings> { NSUserDefaultsSettings(NSUserDefaults(suiteName = TokenManager.STORE_NAME)) }
    // Session tokens in the Keychain; TokenManager wipes them on the first launch after a reinstall.
    single<SecureStorage> { SettingsSecureStorage(KeychainSettings(service = SESSION_KEYCHAIN_SERVICE)) }
    single { OfflineStore(NSUserDefaultsSettings(NSUserDefaults(suiteName = OfflineStore.STORE_NAME))) }
    single<NetworkMonitor> { IosNetworkMonitor() }
    single<AppInfo> { IosAppInfo() }
    single { DeviceSecretStore(KeychainSettings(service = DeviceSecretStore.STORE_NAME)) }
}

private const val SESSION_KEYCHAIN_SERVICE = "nonocraft_session"
