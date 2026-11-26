package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.domain.model.CraftDraft
import kotlinx.coroutines.flow.StateFlow

/** Crafting drafts on this device, newest first. Private until published (S7). */
interface CraftDraftRepository {
    val drafts: StateFlow<List<CraftDraft>>
    fun get(id: String): CraftDraft?
    /** Inserts or replaces the draft with the same id. */
    fun save(draft: CraftDraft)
    fun delete(id: String)
}
