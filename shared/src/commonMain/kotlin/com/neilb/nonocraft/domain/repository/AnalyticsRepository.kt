package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.domain.model.AnalyticsEvent
import kotlinx.coroutines.flow.StateFlow

/** Usage statistics and the player's say over them (DECISIONS §18). */
interface AnalyticsRepository {
    /** Events go out now: the player agreed, or didn't refuse where asking first isn't required. */
    val isEnabled: StateFlow<Boolean>

    /** The law here wants an answer first and there is none yet: ask. */
    val needsAnswer: StateFlow<Boolean>

    /** The answer to the question, or the switch in Settings. Turning it off also forgets the analytics id. */
    fun setAllowed(isAllowed: Boolean)

    /**
     * Dropped while [isEnabled] is false. Only "intro finished" waits in memory for the answer, because the
     * question comes right after it.
     */
    fun track(event: AnalyticsEvent)

    /** The account was deleted: a new random analytics id from here on. The player's choice stays. */
    fun reset()
}
