package com.neilb.nonocraft.domain.model

/** A solved campaign level and its best rating (1–3 stars, D§1). */
data class CompletedLevel(val level: Int, val bestRating: Int)

/**
 * The player's campaign (D§8). [currentLevel] is the lowest level not solved yet, null once all
 * are solved. A level is open when it is solved or not after the current one; later ones are locked.
 */
data class CampaignProgress(
    val totalLevels: Int,
    val currentLevel: Int?,
    val currentSize: Int?,
    val completed: List<CompletedLevel>,
) {
    private val ratings: Map<Int, Int> = completed.associate { it.level to it.bestRating }

    val isFinished: Boolean get() = totalLevels > 0 && currentLevel == null

    fun bestRating(level: Int): Int? = ratings[level]

    fun isUnlocked(level: Int): Boolean =
        level in 1..totalLevels && (level in ratings || currentLevel == null || level <= currentLevel)

    /** The level after [level] when it exists and is open, else null. */
    fun nextLevelAfter(level: Int): Int? = (level + 1).takeIf { isUnlocked(it) }

    companion object {
        /** Campaign levels are stored as "level-001", "level-002", ... */
        fun puzzleIdOf(level: Int): String = "level-" + level.toString().padStart(3, '0')

        private val LEVEL_ID = Regex("level-(\\d+)")

        fun levelOf(puzzleId: String): Int? = LEVEL_ID.matchEntire(puzzleId)?.groupValues?.get(1)?.toIntOrNull()
    }
}
