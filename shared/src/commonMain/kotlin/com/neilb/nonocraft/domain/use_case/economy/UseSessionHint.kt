package com.neilb.nonocraft.domain.use_case.economy

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.HintResult
import com.neilb.nonocraft.domain.repository.EconomyRepository

/** Spends a hint (Pro: unlimited) for the server's next logical deduction on [board]. */
class UseSessionHint(private val repository: EconomyRepository) {
    suspend operator fun invoke(sessionId: String, board: List<List<Int>>): Resource<HintResult> =
        repository.hint(sessionId, board)
}
