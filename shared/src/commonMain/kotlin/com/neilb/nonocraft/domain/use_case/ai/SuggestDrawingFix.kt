package com.neilb.nonocraft.domain.use_case.ai

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AiHint
import com.neilb.nonocraft.domain.repository.AiRepository

/** AI hint for a drawing that fails the solvability check: the cells to change (D§5: free 1/day, Pro 10/day). */
class SuggestDrawingFix(private val ai: AiRepository) {
    suspend operator fun invoke(cells: List<List<Int>>): Resource<AiHint> = ai.hint(cells)
}
