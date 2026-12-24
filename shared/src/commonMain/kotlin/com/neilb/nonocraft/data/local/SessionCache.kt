package com.neilb.nonocraft.data.local

import com.neilb.nonocraft.domain.model.LibraryCounts
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.model.Wallet
import com.russhwolf.settings.Settings
import com.russhwolf.settings.set
import kotlinx.serialization.json.Json

/** The last profile, wallet, campaign progress, playlists and library counts the server sent, shown when the app starts offline. Cleared on sign-out. */
class SessionCache(private val settings: Settings) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Kept without the e-mail: nothing offline needs it, and this store isn't encrypted. */
    var user: User?
        get() = read(KEY_USER)
        set(value) = write(KEY_USER, value?.copy(email = ""))

    var wallet: Wallet?
        get() = read(KEY_WALLET)
        set(value) = write(KEY_WALLET, value)

    var playlists: List<Playlist>?
        get() = read(KEY_PLAYLISTS)
        set(value) = write(KEY_PLAYLISTS, value)

    var libraryCounts: LibraryCounts?
        get() = read(KEY_LIBRARY)
        set(value) = write(KEY_LIBRARY, value)

    var campaign: CampaignProgress?
        get() = read(KEY_CAMPAIGN)
        set(value) = write(KEY_CAMPAIGN, value)

    fun clear() {
        settings.remove(KEY_CAMPAIGN)
        settings.remove(KEY_PLAYLISTS)
        settings.remove(KEY_LIBRARY)
        settings.remove(KEY_USER)
        settings.remove(KEY_WALLET)
    }

    private inline fun <reified T> read(key: String): T? =
        settings.getStringOrNull(key)?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

    private inline fun <reified T> write(key: String, value: T?) {
        if (value == null) settings.remove(key) else settings[key] = json.encodeToString(value)
    }

    private companion object {
        const val KEY_USER = "cached_user"
        const val KEY_PLAYLISTS = "cached_playlists"
        const val KEY_LIBRARY = "cached_library_counts"
        const val KEY_CAMPAIGN = "cached_campaign"
        const val KEY_WALLET = "cached_wallet"
    }
}
