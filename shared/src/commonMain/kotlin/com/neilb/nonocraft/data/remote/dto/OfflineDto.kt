package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET /puzzles/levels/offline` (Pro): the next campaign levels, whole. */
/** `GET /puzzles/levels/solved`: pictures for the chapter map. */
@Serializable
data class SolvedLevelsDto(val levels: List<PuzzleDto> = emptyList())

@Serializable
data class OfflineLevelsDto(
    val levels: List<PuzzleDto> = emptyList(),
    val count: Int = 0,
    val max: Int = 0,
)

@Serializable
data class OfflineResultDto(
    val clientSessionId: String,
    val puzzleId: String,
    val mode: String,
    val outcome: String,
    val timeSeconds: Long,
    val mistakes: Int,
    val localDate: String,
    val playedAt: Long,
)

@Serializable
data class OfflineSyncRequest(val results: List<OfflineResultDto>)

/** One answer per sent result, in the same order. [status]: applied, duplicate or rejected. */
@Serializable
data class OfflineSyncItemDto(
    val clientSessionId: String? = null,
    val status: String,
    val code: String? = null,
    val rating: Int? = null,
    val starsEarned: Int? = null,
    /** A win: the player's ranking stars afterwards. */
    val totalStars: Int? = null,
)

@Serializable
data class OfflineSyncDto(
    val results: List<OfflineSyncItemDto> = emptyList(),
    val wallet: WalletDto? = null,
)
