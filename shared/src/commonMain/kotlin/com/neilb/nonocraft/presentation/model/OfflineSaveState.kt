package com.neilb.nonocraft.presentation.model

import com.neilb.nonocraft.common.ErrorCode

/** The "save for offline play" button on the campaign map and the daily calendar (D§6). */
data class OfflineSaveState(
    /** Puzzles of this page already on the device. */
    val saved: Int = 0,
    /** Puzzles the button would still fetch. */
    val missing: Int = 0,
    val isSaving: Boolean = false,
    /** Downloads are Pro: for a free player the button opens the paywall. */
    val isLocked: Boolean = true,
    /** The last try failed; shown once. */
    val error: ErrorCode? = null,
) {
    val isVisible: Boolean get() = saved > 0 || missing > 0
    /** Everything is here: the button only says so. */
    val isDone: Boolean get() = !isLocked && missing == 0 && saved > 0
}
