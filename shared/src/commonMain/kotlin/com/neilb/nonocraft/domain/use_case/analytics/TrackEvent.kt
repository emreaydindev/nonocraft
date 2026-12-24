package com.neilb.nonocraft.domain.use_case.analytics

import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.repository.AnalyticsRepository

/** Reports one event if the player's choice allows it; without a repository (tests) it does nothing. */
class TrackEvent(private val analytics: AnalyticsRepository? = null) {
    operator fun invoke(event: AnalyticsEvent) {
        analytics?.track(event)
    }
}
