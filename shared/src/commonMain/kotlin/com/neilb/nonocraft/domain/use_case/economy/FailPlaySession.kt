package com.neilb.nonocraft.domain.use_case.economy

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.FailResult
import com.neilb.nonocraft.domain.repository.EconomyRepository

/** Reports a lost puzzle (hearts gone, no revive): costs a free player one crystal. */
class FailPlaySession(private val repository: EconomyRepository) {
    suspend operator fun invoke(sessionId: String, timeSeconds: Long, mistakes: Int): Resource<FailResult> =
        repository.fail(sessionId, timeSeconds, mistakes)
}
