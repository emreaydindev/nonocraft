package com.neilb.nonocraft.domain.use_case.economy

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.PlaySession
import com.neilb.nonocraft.domain.repository.EconomyRepository

/** Starts a server play session; `ErrorCode.NO_CRYSTALS` when a free player has none left. */
class StartPlaySession(private val repository: EconomyRepository) {
    suspend operator fun invoke(puzzleId: String, mode: GameMode): Resource<PlaySession> =
        repository.startSession(puzzleId, mode)
}
