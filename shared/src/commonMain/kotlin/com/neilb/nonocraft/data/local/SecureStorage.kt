package com.neilb.nonocraft.data.local

import com.russhwolf.settings.Settings
import com.russhwolf.settings.set

/**
 * Small string store for secrets (session tokens). Android encrypts each value with an Android
 * Keystore key ([KeystoreSecureStorage]); iOS keeps them in the Keychain ([SettingsSecureStorage]
 * over `KeychainSettings`). Tests use [SettingsSecureStorage] over a map.
 */
interface SecureStorage {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
}

class SettingsSecureStorage(private val settings: Settings) : SecureStorage {
    override fun get(key: String): String? = settings.getStringOrNull(key)
    override fun put(key: String, value: String) { settings[key] = value }
    override fun remove(key: String) = settings.remove(key)
}
