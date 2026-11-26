package com.neilb.nonocraft.domain.use_case.economy

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.PlaySession
import com.neilb.nonocraft.domain.repository.EconomyRepository

/** Loads an earlier play session, so a resumed draft keeps its session (time, revives, hints). */
class GetPlaySession(private val repository: EconomyRepository) {
    suspend operator fun invoke(sessionId: String): Resource<PlaySession> = repository.getSession(sessionId)
}
