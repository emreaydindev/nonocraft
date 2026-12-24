package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.AppScope
import com.neilb.nonocraft.data.FakeConfigRepository
import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.model.AnalyticsGame
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.PaywallSource
import com.neilb.nonocraft.domain.model.RemoteConfig
import com.neilb.nonocraft.domain.platform.AnalyticsSender
import com.neilb.nonocraft.domain.repository.ConfigRepository
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecordingSender : AnalyticsSender {
    var isOn = false
    var resets = 0
    val sent = mutableListOf<Pair<String, Map<String, Any>>>()
    override fun setEnabled(isEnabled: Boolean) { isOn = isEnabled }
    override fun reset() { resets++ }
    override fun send(name: String, params: Map<String, Any>) { sent += name to params }
}

private fun configWhere(consentRequired: Boolean?) =
    FakeConfigRepository(RemoteConfig.DEFAULT.copy(analyticsConsentRequired = consentRequired))

class AnalyticsRepositoryTest {
    private val sender = RecordingSender()
    private val settings = MapSettings()
    private val game = AnalyticsGame(AnalyticsGame.LEVEL, 10, GameMode.CLASSIC, level = 12)
    private val names get() = sender.sent.map { it.first }

    private fun TestScope.repository(config: ConfigRepository) =
        AnalyticsRepositoryImpl(sender, settings, config, AppScope(backgroundScope)).also { runCurrent() }

    @Test
    fun nothingIsSentOrAskedUntilTheServerNamedTheRule() = runTest {
        val config = configWhere(null)
        val analytics = repository(config)
        analytics.track(AnalyticsEvent.OutOfHints)
        assertFalse(sender.isOn)
        assertFalse(analytics.needsAnswer.value)
        config.config.value = config.config.value.copy(analyticsConsentRequired = false)
        runCurrent()
        analytics.track(AnalyticsEvent.OutOfCrystals)
        assertTrue(sender.isOn)
        assertEquals(listOf("out_of_crystals"), names)
    }

    @Test
    fun whereConsentIsNeededNothingGoesOutBeforeAYes() = runTest {
        val analytics = repository(configWhere(true))
        assertTrue(analytics.needsAnswer.value)
        analytics.track(AnalyticsEvent.IntroFinished)
        analytics.track(AnalyticsEvent.PuzzleStarted(game, isResumed = false))
        assertTrue(sender.sent.isEmpty())
        assertFalse(sender.isOn)

        analytics.setAllowed(true)
        // The question follows the intro, so only that one waited for the answer.
        assertEquals(listOf("intro_finished"), names)
        assertTrue(sender.isOn)
        assertFalse(analytics.needsAnswer.value)
    }

    @Test
    fun aNoIsRememberedAndNeverAskedAgain() = runTest {
        repository(configWhere(true)).run {
            track(AnalyticsEvent.IntroFinished)
            setAllowed(false)
        }
        assertEquals(1, sender.resets)
        // Next launch, now even in a country that doesn't ask.
        val later = repository(configWhere(false))
        later.track(AnalyticsEvent.DailySolved)
        assertFalse(later.needsAnswer.value)
        assertFalse(sender.isOn)
        assertTrue(sender.sent.isEmpty())
    }

    @Test
    fun theFirstWinIsReportedOnce() = runTest {
        val analytics = repository(configWhere(false))
        repeat(2) { analytics.track(AnalyticsEvent.PuzzleWon(game, seconds = 90, mistakes = 1, hints = 0)) }
        assertEquals(listOf("puzzle_won", "first_win", "puzzle_won"), names)
    }

    @Test
    fun namesAndValuesFitFirebase() {
        val events = listOf(
            AnalyticsEvent.PuzzleStarted(game.copy(level = null), isResumed = true), AnalyticsEvent.PuzzleWon(game, 90, 1, 0),
            AnalyticsEvent.PuzzleFailed(game, 5, 40), AnalyticsEvent.PuzzleLeft(game, 5, 40), AnalyticsEvent.ProOpened(PaywallSource.APP_ICON),
        )
        assertEquals(mapOf<String, Any>("type" to "level", "size" to 10L, "mode" to "classic", "resumed" to 1L), events[0].params)
        for (event in events) {
            assertTrue(Regex("[a-z][a-z_]{0,39}").matches(event.name), event.name)
            for ((key, value) in event.params) assertTrue(value is String || value is Long, "${event.name}.$key")
        }
    }
}
