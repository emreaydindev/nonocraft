package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.domain.model.GameDraft
import kotlinx.coroutines.flow.StateFlow

interface GameDraftRepository {
    /** The unfinished game on this device, or null. */
    val draft: StateFlow<GameDraft?>
    fun save(draft: GameDraft)
    /** Forgets the draft; with [gameId], only when it is that game's. */
    fun clear(gameId: String? = null)
}
