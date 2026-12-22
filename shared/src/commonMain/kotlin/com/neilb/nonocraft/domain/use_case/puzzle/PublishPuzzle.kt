package com.neilb.nonocraft.domain.use_case.puzzle

import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.remote.dto.CreatePuzzleGrid
import com.neilb.nonocraft.data.remote.dto.CreatePuzzleRequest
import com.neilb.nonocraft.domain.model.CraftDraft
import com.neilb.nonocraft.domain.repository.PuzzleRepository

/**
 * Publishes a crafting draft as a community puzzle (`POST /puzzles`, D§4). The server refuses a
 * board without a unique line-logic solution (`PUZZLE_NOT_UNIQUE`) and a size above the plan
 * (`PREMIUM_REQUIRED`); returns the new puzzle's id.
 */
class PublishPuzzle(private val repository: PuzzleRepository) {
    suspend operator fun invoke(draft: CraftDraft): Resource<String> {
        val title = draft.title.trim()
        if (title.isEmpty() || draft.filledCount == 0) return Resource.Error(AppError(ErrorCode.VALIDATION))
        return repository.createPuzzle(
            CreatePuzzleRequest(
                title = title,
                description = draft.description.trim().ifEmpty { null },
                size = draft.size,
                type = "community",
                grid = CreatePuzzleGrid(palette = draft.palette, cells = draft.cells),
                difficulty = difficultyFor(draft.size),
                origin = draft.origin?.apiValue,
                aiColored = draft.isAiColored,
            ),
        )
    }

    /** Until creators pick one: small boards easy, mid medium, big hard. */
    internal fun difficultyFor(size: Int): String = when {
        size <= 10 -> "easy"
        size <= 20 -> "medium"
        else -> "hard"
    }
}
