package com.neilb.nonocraft.di

import com.neilb.nonocraft.data.local.DeviceSecretStore
import com.neilb.nonocraft.data.local.TokenManager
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
    single { DeviceSecretStore(KeychainSettings(service = DeviceSecretStore.STORE_NAME)) }
}
