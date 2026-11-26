package com.neilb.nonocraft.data.local

import com.neilb.nonocraft.domain.model.GameDraft
import com.neilb.nonocraft.domain.repository.GameDraftRepository
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/** Keeps the one unfinished game as JSON in the app's settings store. */
class GameDraftStore(private val settings: Settings) : GameDraftRepository {
    private val _draft = MutableStateFlow(read())
    override val draft: StateFlow<GameDraft?> = _draft.asStateFlow()

    override fun save(draft: GameDraft) {
        settings.putString(KEY, json.encodeToString(GameDraft.serializer(), draft))
        _draft.value = draft
    }

    override fun clear(gameId: String?) {
        if (gameId != null && _draft.value?.gameId != gameId) return
        settings.remove(KEY)
        _draft.value = null
    }

    private fun read(): GameDraft? = settings.getStringOrNull(KEY)?.let {
        runCatching { json.decodeFromString(GameDraft.serializer(), it) }.getOrNull()
    }

    private companion object {
        const val KEY = "game_draft"
        val json = Json { ignoreUnknownKeys = true }
    }
}
