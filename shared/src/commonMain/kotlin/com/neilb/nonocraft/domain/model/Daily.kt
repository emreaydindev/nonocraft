package com.neilb.nonocraft.domain.model

import com.neilb.nonocraft.common.LocalDates

/** One day's daily puzzle and the player's result (DECISIONS.md §7). */
data class DailyDay(
    /** `yyyy-MM-dd`, the player's local date. */
    val date: String,
    val puzzleId: String,
    val title: String,
    val size: Int,
    val difficulty: String?,
    val isCompleted: Boolean,
    val isToday: Boolean,
    /** The picture, only for a solved day. */
    val grid: List<List<Int>>? = null,
    val paletteHex: List<String> = emptyList(),
    /** The Turkish name of the picture. */
    val titleTr: String? = null,
    /** The colour behind the picture; null for a plain board. */
    val backgroundHex: String? = null,
)

/** How a day looks in the home strip. */
enum class DailyDayStatus {
    /** Solved (today or a past day). */
    SOLVED,
    /** A past day with a daily that wasn't solved. */
    MISSED,
    /** Today, not solved yet. */
    OPEN,
    /** No daily known for that day (not loaded, offline, or none was made). */
    UNKNOWN;

    companion object {
        fun of(day: DailyDay?): DailyDayStatus = when {
            day == null -> UNKNOWN
            day.isCompleted -> SOLVED
            day.isToday -> OPEN
            else -> MISSED
        }
    }
}

/** Who may open which daily (D§7). The server applies the same rule. */
object DailyAccess {
    /** How many days before today a free player may still play; older days are the Pro archive. */
    const val FREE_PAST_DAYS = 5

    /** Dates are `yyyy-MM-dd`. A day still to come opens for nobody. */
    fun canPlay(date: String, today: String, isPro: Boolean): Boolean =
        date <= today && (isPro || date >= LocalDates.plusDays(today, -FREE_PAST_DAYS))
}
