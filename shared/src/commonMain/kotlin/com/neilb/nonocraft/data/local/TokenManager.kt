package com.neilb.nonocraft.data.local

import com.russhwolf.settings.Settings
import com.russhwolf.settings.set
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Session state. The access and refresh tokens live in [secure] (Keystore-encrypted on Android,
 * Keychain on iOS); the flags around them stay in the plain [settings] store.
 */
class TokenManager(
    private val settings: Settings,
    private val secure: SecureStorage = SettingsSecureStorage(settings),
) {

    init {
        moveTokensToSecureStorage()
    }

    var accessToken: String?
        get() = secure.get(SECURE_ACCESS)
        set(value) = putOrRemoveSecure(SECURE_ACCESS, value)

    var refreshToken: String?
        get() = secure.get(SECURE_REFRESH)
        set(value) = putOrRemoveSecure(SECURE_REFRESH, value)

    /** Has server tokens: a registered account or the silent guest account (D§12). */
    val isLoggedIn: Boolean get() = accessToken != null

    /** The tokens belong to a silent guest account. */
    var isAnonymous: Boolean
        get() = settings.getBoolean(KEY_ANONYMOUS, false)
        set(value) { settings[KEY_ANONYMOUS] = value }

    /** Signed into a real (non-guest) account: social actions, publishing and sign-out need this. */
    val isRegistered: Boolean get() = isLoggedIn && !isAnonymous

    /** A guest: the silent account, or no account at all while offline on first launch. */
    val isGuest: Boolean get() = !isRegistered

    /** The player tapped "Play as guest" (skips the sign-in gateway on later launches). */
    val hasChosenGuestMode: Boolean
        get() = settings.getBoolean(KEY_GUEST, false)

    var hasCompletedOnboarding: Boolean
        get() = settings.getBoolean(KEY_ONBOARDING, false)
        set(value) { settings[KEY_ONBOARDING] = value }

    /** A guest bought Pro: show the gentle "link your account" prompt once (D§12). */
    var pendingLinkAccountPrompt: Boolean
        get() = settings.getBoolean(KEY_LINK_PROMPT, false)
        set(value) { settings[KEY_LINK_PROMPT] = value }

    var hasSeenTutorial: Boolean
        get() = settings.getBoolean(KEY_TUTORIAL, false)
        set(value) { settings[KEY_TUTORIAL] = value }

    fun setGuestMode() {
        settings[KEY_GUEST] = true
    }

    fun clearGuestMode() {
        settings[KEY_GUEST] = false
    }

    private val _sessionRejected = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /**
     * The server refused the session for good: a 401 that no refresh could fix (the refresh token
     * was rejected, or there was none). Network failures never land here. `SessionManager` reacts.
     */
    val sessionRejected: SharedFlow<Unit> = _sessionRejected.asSharedFlow()

    fun notifySessionRejected() {
        _sessionRejected.tryEmit(Unit)
    }

    /** Sign-out and account deletion: the tokens and the guest flags go. */
    fun clear() {
        secure.remove(SECURE_ACCESS)
        secure.remove(SECURE_REFRESH)
        settings.remove(KEY_GUEST)
        settings.remove(KEY_ANONYMOUS)
    }

    private fun putOrRemoveSecure(key: String, value: String?) {
        if (value == null) secure.remove(key) else secure.put(key, value)
    }

    /**
     * Runs once per install. Tokens from builds before secure storage move out of the plain store.
     * With nothing to move, secure storage is wiped instead: on iOS the Keychain outlives an
     * uninstall, and a reinstall must not come back signed in to the old session.
     */
    private fun moveTokensToSecureStorage() {
        if (settings.getBoolean(KEY_SECURE_READY, false)) return
        val legacyAccess = settings.getStringOrNull(KEY_ACCESS)
        val legacyRefresh = settings.getStringOrNull(KEY_REFRESH)
        putOrRemoveSecure(SECURE_ACCESS, legacyAccess)
        putOrRemoveSecure(SECURE_REFRESH, legacyRefresh)
        settings.remove(KEY_ACCESS)
        settings.remove(KEY_REFRESH)
        settings[KEY_SECURE_READY] = true
    }

    companion object {
        /** Name of the backing store; Android keeps using the existing SharedPreferences file. */
        const val STORE_NAME = "nonocraft_auth"

        /** Legacy plain-text keys, read once by [moveTokensToSecureStorage]. */
        private const val KEY_ACCESS = "access_token"
        private const val KEY_REFRESH = "refresh_token"
        private const val KEY_SECURE_READY = "tokens_in_secure_storage"
        private const val SECURE_ACCESS = "session_access"
        private const val SECURE_REFRESH = "session_refresh"
        private const val KEY_GUEST = "is_guest"
        private const val KEY_ANONYMOUS = "is_anonymous"
        private const val KEY_LINK_PROMPT = "pending_link_account_prompt"
        private const val KEY_ONBOARDING = "has_completed_onboarding"
        private const val KEY_TUTORIAL = "has_seen_tutorial"
    }
}
