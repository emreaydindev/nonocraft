package com.neilb.nonocraft.domain.use_case.analytics

import com.neilb.nonocraft.domain.repository.AnalyticsRepository
import kotlinx.coroutines.flow.StateFlow

/** The player's say over usage statistics: the question after the intro and the switch in Settings. */
class AnalyticsChoice(private val analytics: AnalyticsRepository) {
    val isEnabled: StateFlow<Boolean> get() = analytics.isEnabled
    val needsAnswer: StateFlow<Boolean> get() = analytics.needsAnswer
    operator fun invoke(isAllowed: Boolean) = analytics.setAllowed(isAllowed)
}
