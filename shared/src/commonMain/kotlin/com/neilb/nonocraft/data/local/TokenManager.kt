package com.neilb.nonocraft.data.local

import com.russhwolf.settings.Settings
import com.russhwolf.settings.set

class TokenManager(
    private val settings: Settings
) {

    var accessToken: String?
        get() = settings.getStringOrNull(KEY_ACCESS)
        set(value) = putOrRemove(KEY_ACCESS, value)

    var refreshToken: String?
        get() = settings.getStringOrNull(KEY_REFRESH)
        set(value) = putOrRemove(KEY_REFRESH, value)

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

    fun clear() {
        settings.remove(KEY_ACCESS)
        settings.remove(KEY_REFRESH)
        settings.remove(KEY_GUEST)
        settings.remove(KEY_ANONYMOUS)
    }

    private fun putOrRemove(key: String, value: String?) {
        if (value == null) settings.remove(key) else settings[key] = value
    }

    companion object {
        /** Name of the backing store; Android keeps using the existing SharedPreferences file. */
        const val STORE_NAME = "nonocraft_auth"

        private const val KEY_ACCESS = "access_token"
        private const val KEY_REFRESH = "refresh_token"
        private const val KEY_GUEST = "is_guest"
        private const val KEY_ANONYMOUS = "is_anonymous"
        private const val KEY_LINK_PROMPT = "pending_link_account_prompt"
        private const val KEY_ONBOARDING = "has_completed_onboarding"
        private const val KEY_TUTORIAL = "has_seen_tutorial"
    }
}
