package com.neilb.nonocraft.domain.model

import kotlinx.serialization.Serializable

/**
 * A puzzle kept on the device for offline play (DECISIONS.md §6). [isAuto]: one of the next campaign
 * levels a Pro player gets on Wi-Fi; those are replaced on every refresh and don't count toward the
 * manual limit.
 */
data class DownloadedPuzzle(
    val puzzle: Puzzle,
    val isAuto: Boolean,
    val downloadedAtMillis: Long,
)

enum class OfflineOutcome(val apiName: String) { WON("won"), FAILED("failed") }

/**
 * A game played on a downloaded puzzle without a connection, waiting to sync. [clientSessionId]
 * becomes the server's play session id, so sending it twice changes nothing.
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
)
