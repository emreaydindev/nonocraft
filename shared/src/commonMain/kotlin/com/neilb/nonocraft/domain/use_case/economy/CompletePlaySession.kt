package com.neilb.nonocraft.domain.use_case.economy

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.SessionResult
import com.neilb.nonocraft.domain.repository.EconomyRepository

/** Reports a win; the server rates it (1–3 stars) and adds ranking stars. */
class CompletePlaySession(private val repository: EconomyRepository) {
    suspend operator fun invoke(sessionId: String, timeSeconds: Long, mistakes: Int): Resource<SessionResult> =
        repository.complete(sessionId, timeSeconds, mistakes)
}
