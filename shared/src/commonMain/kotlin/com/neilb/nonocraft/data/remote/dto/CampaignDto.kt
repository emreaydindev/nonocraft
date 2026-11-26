package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET /puzzles/levels/progress`. */
@Serializable
data class LevelProgressDto(
    val completed: List<CompletedLevelDto> = emptyList(),
    val totalLevels: Int = 0,
    val completedCount: Int? = null,
    /** The lowest unsolved level; null once every level is solved. */
    val currentLevel: Int? = null,
    val currentPuzzleId: String? = null,
    val currentSize: Int? = null,
)

@Serializable
data class CompletedLevelDto(
    val level: Int,
    val puzzleId: String? = null,
    val bestRating: Int? = null,
    val timeSeconds: Long? = null,
)
