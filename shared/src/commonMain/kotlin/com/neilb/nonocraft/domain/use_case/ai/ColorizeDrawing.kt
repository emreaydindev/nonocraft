package com.neilb.nonocraft.domain.use_case.ai

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.AiBoard
import com.neilb.nonocraft.domain.repository.AiRepository

/** Pro: colours a drawing's filled cells, keeping its shape (D§5: 10/day). [title] says what it shows, so the colours fit. */
class ColorizeDrawing(private val ai: AiRepository) {
    suspend operator fun invoke(cells: List<List<Int>>, colors: Int, title: String? = null): Resource<AiBoard> =
        ai.colorize(cells.map { row -> row.map { if (it > 0) 1 else 0 } }, colors, title?.trim()?.take(TITLE_MAX)?.ifEmpty { null })

    private companion object {
        const val TITLE_MAX = 60
    }
}
