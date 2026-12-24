package com.neilb.nonocraft.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** A solved campaign level and its best rating (1–3 stars, D§1). */
@Serializable
data class CompletedLevel(val level: Int, val bestRating: Int)

/**
 * A chapter of the campaign (D§8): 15 levels; it opens once the previous chapter is finished (any
 * rating), and finishing it grants a one-time bonus hint.
 */
@Serializable
data class CampaignChapter(
    val number: Int,
    val firstLevel: Int,
    val lastLevel: Int,
    val completedCount: Int,
    /** Sum of the best ratings in this chapter, out of [maxStars]. */
    val stars: Int,
    val maxStars: Int,
    val isUnlocked: Boolean,
    val isCompleted: Boolean,
    val bonusHints: Int,
    val isBonusClaimed: Boolean,
) {
    val theme: ChapterTheme get() = ChapterTheme.of(number)
    val levels: IntRange get() = firstLevel..lastLevel
    val levelCount: Int get() = lastLevel - firstLevel + 1
}

/** How a level node on the chapter map looks. */
enum class LevelNodeState { SOLVED, CURRENT, LOCKED }

data class LevelNode(val level: Int, val state: LevelNodeState, val bestRating: Int?)

/**
 * The player's campaign (D§8). [currentLevel] is the lowest level not solved yet, null once all
 * are solved. A level is open when it is solved or not after the current one; later ones are locked.
 */
@Serializable
data class CampaignProgress(
    val totalLevels: Int,
    val currentLevel: Int?,
    val currentSize: Int?,
    val completed: List<CompletedLevel>,
    /** From the server; derived from [totalLevels] and [completed] when it sent none (guests). */
    val chapters: List<CampaignChapter> = deriveChapters(totalLevels, completed, emptySet()),
) {
    @Transient
    private val ratings: Map<Int, Int> = completed.associate { it.level to it.bestRating }

    val isFinished: Boolean get() = totalLevels > 0 && currentLevel == null

    /** The chapter holding the current level; the last chapter once every level is solved. */
    val currentChapter: Int? get() = currentLevel?.let(::chapterOf) ?: chapters.lastOrNull()?.number

    fun bestRating(level: Int): Int? = ratings[level]

    fun isUnlocked(level: Int): Boolean =
        level in 1..totalLevels && (level in ratings || currentLevel == null || level <= currentLevel)

    /** The level after [level] when it exists and is open, else null. */
    fun nextLevelAfter(level: Int): Int? = (level + 1).takeIf { isUnlocked(it) }

    /** This progress with [level] solved, by the server's rules. */
    fun withWin(level: Int, rating: Int): CampaignProgress {
        val best = maxOf(rating, ratings[level] ?: 0)
        val solved = (completed.filterNot { it.level == level } + CompletedLevel(level, best)).sortedBy { it.level }
        val numbers = solved.map { it.level }.toSet()
        return CampaignProgress(
            totalLevels = totalLevels,
            currentLevel = (1..totalLevels).firstOrNull { it !in numbers },
            currentSize = currentSize,
            completed = solved,
            chapters = deriveChapters(totalLevels, solved, chapters.filter { it.isBonusClaimed }.map { it.number }.toSet()),
        )
    }

    fun chapter(number: Int): CampaignChapter? = chapters.firstOrNull { it.number == number }

    fun nodes(chapter: CampaignChapter): List<LevelNode> = chapter.levels.map { level ->
        val rating = ratings[level]
        val state = when {
            rating != null -> LevelNodeState.SOLVED
            level == currentLevel -> LevelNodeState.CURRENT
            else -> LevelNodeState.LOCKED
        }
        LevelNode(level, state, rating)
    }

    companion object {
        const val CHAPTER_SIZE = 15

        /** Before any server answer and for guests (no server account yet). */
        const val DEFAULT_TOTAL_LEVELS = 1_500

        fun chapterOf(level: Int): Int = (level - 1) / CHAPTER_SIZE + 1

        /** Campaign levels are stored as "level-001", "level-002", ... */
        fun puzzleIdOf(level: Int): String = "level-" + level.toString().padStart(3, '0')

        private val LEVEL_ID = Regex("level-(\\d+)")

        fun levelOf(puzzleId: String): Int? = LEVEL_ID.matchEntire(puzzleId)?.groupValues?.get(1)?.toIntOrNull()

        /** A guest starts at level 1 with nothing solved. */
        fun fresh(totalLevels: Int = DEFAULT_TOTAL_LEVELS) =
            CampaignProgress(totalLevels = totalLevels, currentLevel = 1.takeIf { totalLevels > 0 }, currentSize = null, completed = emptyList())

        /** The same rule the server applies (`campaign.ts`), for when it sent no chapters. */
        fun deriveChapters(totalLevels: Int, completed: List<CompletedLevel>, bonusClaimed: Set<Int>): List<CampaignChapter> {
            if (totalLevels <= 0) return emptyList()
            val ratings = completed.associate { it.level to it.bestRating }
            var previousDone = true
            return (1..chapterOf(totalLevels)).map { n ->
                val first = (n - 1) * CHAPTER_SIZE + 1
                val last = minOf(n * CHAPTER_SIZE, totalLevels)
                val solved = (first..last).filter { it in ratings }
                val done = solved.size == last - first + 1
                CampaignChapter(
                    number = n,
                    firstLevel = first,
                    lastLevel = last,
                    completedCount = solved.size,
                    stars = solved.sumOf { ratings.getValue(it) },
                    maxStars = (last - first + 1) * 3,
                    isUnlocked = previousDone,
                    isCompleted = done,
                    bonusHints = 1,
                    isBonusClaimed = n in bonusClaimed,
                ).also { previousDone = done }
            }
        }
    }
}

/** What a campaign win changed (from the completion response). */
data class CampaignWin(
    val chapter: Int,
    val isChapterCompleted: Boolean,
    /** Hints granted now for finishing the chapter; 0 when it wasn't finished or was already rewarded. */
    val chapterBonusHints: Int,
    val isNextChapterUnlocked: Boolean,
)
