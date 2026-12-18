package com.neilb.nonocraft.presentation.navigation

import com.neilb.nonocraft.common.ErrorCode

/**
 * A puzzle opened from a share link (D§13). The link waits in [pendingId] until the player is in the
 * app (past splash, onboarding and sign-in); then it loads and lands in [ready] for the mode sheet,
 * or in [error] (`PUZZLE_NOT_FOUND` for private, deleted, blocked or unknown ids).
 */
data class SharedPuzzleState(
    val pendingId: String? = null,
    val isLoading: Boolean = false,
    val ready: SharedPuzzle? = null,
    val error: ErrorCode? = null,
)

data class SharedPuzzle(val id: String, val grid: List<List<Int>>)
