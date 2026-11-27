package com.neilb.nonocraft.data.local

import com.russhwolf.settings.Settings
import com.russhwolf.settings.set
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * The install's guest secret for `POST /auth/anonymous` (D§12). Made once and never cleared on
 * sign-out, so the same device gets its guest back. iOS keeps it in the Keychain (it survives a
 * reinstall), Android in its own private preferences file.
 */
class DeviceSecretStore(private val settings: Settings) {

    @OptIn(ExperimentalUuidApi::class)
    fun secret(): String = settings.getStringOrNull(KEY) ?: (Uuid.random().toHexString() + Uuid.random().toHexString()).also {
        settings[KEY] = it
    }

    companion object {
        const val STORE_NAME = "nonocraft_device"
        private const val KEY = "guest_device_secret"
    }
}
