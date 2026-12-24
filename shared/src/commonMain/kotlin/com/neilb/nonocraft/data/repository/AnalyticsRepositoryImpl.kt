package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.AppScope
import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.platform.AnalyticsSender
import com.neilb.nonocraft.domain.repository.AnalyticsRepository
import com.neilb.nonocraft.domain.repository.ConfigRepository
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile

class AnalyticsRepositoryImpl(
    private val sender: AnalyticsSender,
    private val settings: Settings,
    private val config: ConfigRepository,
    appScope: AppScope,
) : AnalyticsRepository {
    /** The player's own choice; null until they made one. */
    @Volatile
    private var allowed: Boolean? = settings.getBooleanOrNull(KEY_ALLOWED)

    /** The question comes after the intro, so "intro finished" waits for the answer (in memory only). */
    private var introWaits = false

    private val _isEnabled = MutableStateFlow(false)
    override val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val _needsAnswer = MutableStateFlow(false)
    override val needsAnswer: StateFlow<Boolean> = _needsAnswer.asStateFlow()

    init {
        apply()
        appScope.scope.launch { config.config.collect { apply() } }
    }

    /** Until the server said whether this country wants consent, nothing is sent and nothing is asked. */
    private fun apply() {
        do {
            val choice = allowed
            val consentRequired = config.config.value.analyticsConsentRequired
            val enabled = choice ?: (consentRequired == false)
            _needsAnswer.value = choice == null && consentRequired == true
            // Every launch tells the SDK again: it remembers its own switch, which could be from an older choice.
            sender.setEnabled(enabled)
            _isEnabled.value = enabled
            // A config answer and the player's choice can arrive together: the choice has the last word.
        } while (choice != allowed)
    }

    override fun setAllowed(isAllowed: Boolean) {
        allowed = isAllowed
        settings.putBoolean(KEY_ALLOWED, isAllowed)
        apply()
        if (!isAllowed) sender.reset()
        if (isAllowed && introWaits) track(AnalyticsEvent.IntroFinished)
        introWaits = false
    }

    override fun track(event: AnalyticsEvent) {
        val isFirstWin = event is AnalyticsEvent.PuzzleWon && !settings.getBoolean(KEY_HAS_WON, false)
        if (isFirstWin) settings.putBoolean(KEY_HAS_WON, true)
        if (!_isEnabled.value) {
            if (event == AnalyticsEvent.IntroFinished && allowed == null) introWaits = true
            return
        }
        sender.send(event.name, event.params)
        if (isFirstWin) AnalyticsEvent.FirstWin((event as AnalyticsEvent.PuzzleWon).game).let { sender.send(it.name, it.params) }
    }

    override fun reset() = sender.reset()

    private companion object {
        const val KEY_ALLOWED = "analytics_allowed"
        const val KEY_HAS_WON = "analytics_has_won"
    }
}
