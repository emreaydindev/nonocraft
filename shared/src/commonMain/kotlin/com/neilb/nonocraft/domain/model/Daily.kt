package com.neilb.nonocraft.domain.model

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
