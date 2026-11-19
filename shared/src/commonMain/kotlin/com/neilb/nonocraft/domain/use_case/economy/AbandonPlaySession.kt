package com.neilb.nonocraft.domain.use_case.economy

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.EconomyRepository

/** Leaving a puzzle unfinished; quitting costs nothing. */
class AbandonPlaySession(private val repository: EconomyRepository) {
    suspend operator fun invoke(sessionId: String): Resource<Unit> = repository.abandon(sessionId)
}
