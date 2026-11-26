package com.neilb.nonocraft.data.local

import com.neilb.nonocraft.domain.model.CraftDraft
import com.neilb.nonocraft.domain.repository.CraftDraftRepository
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Keeps crafting drafts as one JSON list in the app's settings store (30×30 × 50 drafts stays small). */
class CraftDraftStore(private val settings: Settings) : CraftDraftRepository {
    private val _drafts = MutableStateFlow(read())
    override val drafts: StateFlow<List<CraftDraft>> = _drafts.asStateFlow()

    override fun get(id: String): CraftDraft? = _drafts.value.firstOrNull { it.id == id }

    override fun save(draft: CraftDraft) {
        write((listOf(draft) + _drafts.value.filter { it.id != draft.id }).take(MAX_DRAFTS))
    }

    override fun delete(id: String) {
        write(_drafts.value.filter { it.id != id })
    }

    private fun write(list: List<CraftDraft>) {
        val sorted = list.sortedByDescending { it.updatedAt }
        settings.putString(KEY, json.encodeToString(serializer, sorted))
        _drafts.value = sorted
    }

    private fun read(): List<CraftDraft> = settings.getStringOrNull(KEY)?.let {
        runCatching { json.decodeFromString(serializer, it) }.getOrNull()
    }.orEmpty()

    private companion object {
        const val KEY = "craft_drafts"
        const val MAX_DRAFTS = 50
        val serializer = ListSerializer(CraftDraft.serializer())
        val json = Json { ignoreUnknownKeys = true }
    }
}
