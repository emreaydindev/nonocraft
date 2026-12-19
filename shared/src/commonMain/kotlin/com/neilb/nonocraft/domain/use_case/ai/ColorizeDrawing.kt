package com.neilb.nonocraft.domain.use_case.ai

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AiBoard
import com.neilb.nonocraft.domain.repository.AiRepository

/** Pro: colours a drawing's filled cells, keeping its shape (D§5: 20/day). */
class ColorizeDrawing(private val ai: AiRepository) {
    suspend operator fun invoke(cells: List<List<Int>>, colors: Int): Resource<AiBoard> =
        ai.colorize(cells.map { row -> row.map { if (it > 0) 1 else 0 } }, colors)
}
