package com.neilb.nonocraft.domain.model

import kotlinx.serialization.Serializable

/**
 * A puzzle kept on the device for offline play (DECISIONS.md §6, Pro). [isAuto]: today's daily or one of
 * the next campaign levels; those are replaced on every refresh and don't count toward the limit.
 */
data class DownloadedPuzzle(
    val puzzle: Puzzle,
    val isAuto: Boolean,
    val downloadedAtMillis: Long,
)

enum class OfflineOutcome(val apiName: String) { WON("won"), FAILED("failed") }

/**
 * A game finished without a connection, waiting to sync: played on a download, or started online.
 * [clientSessionId] is or becomes the server's play session id, so sending it twice changes nothing.
 */
@Serializable
data class OfflineResult(
    val clientSessionId: String,
    val puzzleId: String,
    val mode: String,
    val outcome: String,
    val timeSeconds: Long,
    val mistakes: Int,
    val localDate: String,
    val playedAtMillis: Long,
)

/** What one sync did: results the server applied, refused (dropped, never resent) and still waiting. */
data class OfflineSyncSummary(
    val applied: Int,
    val rejected: Int,
    val pending: Int,
    val starsEarned: Int,
    /** Ranking stars after the last applied win; null when nothing changed them. */
    val totalStars: Int? = null,
    /** Puzzles whose win was applied. */
    val solvedPuzzleIds: Set<String> = emptySet(),
)
