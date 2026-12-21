package com.neilb.nonocraft.domain.use_case.puzzle

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.repository.PuzzleRepository

/** Deletes one of the player's own published puzzles for everyone. */
class DeletePuzzle(private val repository: PuzzleRepository) {
    suspend operator fun invoke(puzzleId: String): Resource<Unit> = repository.deletePuzzle(puzzleId)
}
