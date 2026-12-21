package com.neilb.nonocraft.data.local

import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Push state on this device: whether the permission prompt is due (it comes after the first daily
 * solve, D§7) and which token was last registered for which account, so it is sent once.
 */
class PushStateStore(private val settings: Settings) {
    private val _promptDue = MutableStateFlow(settings.getStringOrNull(PROMPT) == DUE)
    val promptDue: StateFlow<Boolean> = _promptDue.asStateFlow()

    /** Asks for the permission next time the app is on screen; only once per install. */
    fun markPromptDue() {
        if (settings.getStringOrNull(PROMPT) != null) return
        settings.putString(PROMPT, DUE)
        _promptDue.value = true
    }

    fun completePrompt() {
        settings.putString(PROMPT, DONE)
        _promptDue.value = false
    }

    val registeredToken: String? get() = settings.getStringOrNull(TOKEN)
    val registeredFor: String? get() = settings.getStringOrNull(USER)

    /** UTC offset sent with the last registration; a DST switch or travel changes it and re-registers. */
    val registeredOffset: Int? get() = settings.getIntOrNull(OFFSET)

    fun saveRegistration(token: String, userId: String, utcOffsetMinutes: Int) {
        settings.putString(TOKEN, token)
        settings.putString(USER, userId)
        settings.putInt(OFFSET, utcOffsetMinutes)
    }

    fun clearRegistration() {
        settings.remove(TOKEN)
        settings.remove(USER)
        settings.remove(OFFSET)
    }

    private companion object {
        const val PROMPT = "push_prompt"
        const val DUE = "due"
        const val DONE = "done"
        const val TOKEN = "push_registered_token"
        const val USER = "push_registered_user"
        const val OFFSET = "push_registered_offset"
    }
}
