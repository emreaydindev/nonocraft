package com.neilb.nonocraft.data

import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.repository.AnalyticsRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** Keeps every event a ViewModel reports. */
class RecordingAnalytics : AnalyticsRepository {
    val events = mutableListOf<AnalyticsEvent>()
    override val isEnabled = MutableStateFlow(true)
    override val needsAnswer = MutableStateFlow(false)
    override fun setAllowed(isAllowed: Boolean) { isEnabled.value = isAllowed }
    override fun track(event: AnalyticsEvent) { events += event }
    override fun reset() = Unit
}
