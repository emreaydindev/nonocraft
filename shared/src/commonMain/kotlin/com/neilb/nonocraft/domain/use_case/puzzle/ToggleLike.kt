package com.neilb.nonocraft.domain.use_case.puzzle

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.LikeResult
import com.neilb.nonocraft.domain.repository.PuzzleRepository

/** Likes or unlikes a puzzle (the server toggles); returns the server's state and count. */
class ToggleLike(private val repository: PuzzleRepository) {
    suspend operator fun invoke(puzzleId: String): Resource<LikeResult> = repository.likePuzzle(puzzleId)
}
