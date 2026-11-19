package com.neilb.nonocraft.domain.use_case.economy

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.PlaySession
import com.neilb.nonocraft.domain.repository.EconomyRepository

/** +1 heart once per puzzle: free for Pro, a verified rewarded ad otherwise (`ErrorCode.AD_REQUIRED`). */
class RevivePlaySession(private val repository: EconomyRepository) {
    suspend operator fun invoke(sessionId: String, adWatched: Boolean = false): Resource<PlaySession> =
        repository.revive(sessionId, adWatched)
}
