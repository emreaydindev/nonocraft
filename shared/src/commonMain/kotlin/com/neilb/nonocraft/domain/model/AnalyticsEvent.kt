package com.neilb.nonocraft.domain.model

/**
 * Everything the app reports, and nothing else (DECISIONS §18). No account id, name, puzzle id, title or typed
 * text may ever go in here. A new event or parameter also needs a line in the privacy policy if it is
 * a new kind of data.
 */
sealed class AnalyticsEvent(val name: String, params: Map<String, Any?> = emptyMap()) {
    /** Only `String` and `Long`; a value that doesn't apply is left out. */
    val params: Map<String, Any> = buildMap {
        params.forEach { (key, value) ->
            when (value) {
                null -> Unit
                is Int -> put(key, value.toLong())
                is Boolean -> put(key, if (value) 1L else 0L)
                else -> put(key, value)
            }
        }
    }

    // Do they get through the start?
    data object IntroFinished : AnalyticsEvent("intro_finished")
    data object TutorialFinished : AnalyticsEvent("tutorial_finished")
    data object TutorialSkipped : AnalyticsEvent("tutorial_skipped")
    data class FirstWin(val game: AnalyticsGame) : AnalyticsEvent("first_win", game.params)

    // Where do they get stuck?
    data class PuzzleStarted(val game: AnalyticsGame, val isResumed: Boolean) :
        AnalyticsEvent("puzzle_started", game.params + ("resumed" to isResumed))

    data class PuzzleWon(val game: AnalyticsGame, val seconds: Long, val mistakes: Int, val hints: Int) :
        AnalyticsEvent("puzzle_won", game.params + mapOf("seconds" to seconds, "mistakes" to mistakes, "hints" to hints))

    data class PuzzleFailed(val game: AnalyticsGame, val seconds: Long, val progressPercent: Int) :
        AnalyticsEvent("puzzle_failed", game.params + mapOf("seconds" to seconds, "progress" to progressPercent))

    /** Left before the end; the board may be continued later. */
    data class PuzzleLeft(val game: AnalyticsGame, val seconds: Long, val progressPercent: Int) :
        AnalyticsEvent("puzzle_left", game.params + mapOf("seconds" to seconds, "progress" to progressPercent))

    // Do crystals or ads annoy them?
    data object OutOfCrystals : AnalyticsEvent("out_of_crystals")
    data object OutOfHints : AnalyticsEvent("out_of_hints")
    data class AdShown(val kind: String) : AnalyticsEvent("ad_shown", mapOf("kind" to kind))

    /** Closed before the reward, or a revive for an ad turned down. */
    data class AdRefused(val kind: String) : AnalyticsEvent("ad_refused", mapOf("kind" to kind))

    // Does Pro sell?
    data class ProOpened(val from: PaywallSource) : AnalyticsEvent("pro_opened", mapOf("from" to from.id))
    data class Bought(val item: ProductKind) : AnalyticsEvent("bought", mapOf("item" to item.name.lowercase()))

    // Do they come back?
    data object DailySolved : AnalyticsEvent("daily_solved")
    data object ReminderAllowed : AnalyticsEvent("reminder_allowed")
    data object ReminderOpened : AnalyticsEvent("reminder_opened")

    // Do they create?
    data object DrawingStarted : AnalyticsEvent("drawing_started")
    data class DrawingPublished(val origin: PuzzleOrigin, val size: Int) :
        AnalyticsEvent("drawing_published", mapOf("origin" to origin.apiValue, "size" to size))
    data class AiUsed(val feature: AiFeature) : AnalyticsEvent("ai_used", mapOf("feature" to feature.key))

    companion object {
        /** [AdShown] kind of the full-screen ad between puzzles; the others are [AdRewardKind.apiName]. */
        const val AD_BETWEEN = "between"
    }
}

/** What kind of puzzle it was, never which one: only the hand-made levels carry their number. */
data class AnalyticsGame(val type: String, val size: Int, val mode: GameMode, val level: Int? = null) {
    val params: Map<String, Any?> get() = mapOf("type" to type, "size" to size, "mode" to mode.apiName, "level" to level)

    companion object {
        const val LEVEL = "level"
        const val DAILY = "daily"
        const val RANDOM = "random"
        const val COMMUNITY = "community"
    }
}

/** The place that opened the Pro page. */
enum class PaywallSource(val id: String) {
    HOME("home"), LIBRARY("library"), ACCOUNT("account"), GAME("game"), EDITOR("editor"), DAILY("daily"),
    THEME("theme"), APP_ICON("app_icon"), DOWNLOAD("download");

    companion object {
        fun fromId(id: String?): PaywallSource = entries.firstOrNull { it.id == id } ?: HOME
    }
}
