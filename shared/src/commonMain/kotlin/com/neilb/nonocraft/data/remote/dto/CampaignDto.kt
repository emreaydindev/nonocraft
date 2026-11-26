package com.neilb.nonocraft.data.remote.dto

import kotlinx.serialization.Serializable

/** `GET /puzzles/levels/progress`. */
@Serializable
data class LevelProgressDto(
    val completed: List<CompletedLevelDto> = emptyList(),
    val totalLevels: Int = 0,
    val completedCount: Int? = null,
    /** The lowest unsolved level; null once every level is solved. */
    val currentLevel: Int? = null,
    val currentPuzzleId: String? = null,
    val currentSize: Int? = null,
    /** Chapters of 15 (D§8); empty from servers before S3. */
    val chapters: List<ChapterDto> = emptyList(),
    val chapterSize: Int? = null,
    val currentChapter: Int? = null,
)

@Serializable
data class ChapterDto(
    val chapter: Int,
    val firstLevel: Int,
    val lastLevel: Int,
    val levelCount: Int = 0,
    val completedCount: Int = 0,
    val stars: Int = 0,
    val maxStars: Int = 0,
    val unlocked: Boolean = false,
    val completed: Boolean = false,
    val bonusHints: Int = 1,
    val bonusClaimed: Boolean = false,
)

/** `campaign` in the completion of a level session. */
@Serializable
data class CampaignWinDto(
    val chapter: Int,
    val chapterCompleted: Boolean = false,
    val chapterBonusHints: Int = 0,
    val nextChapterUnlocked: Boolean = false,
)

@Serializable
data class CompletedLevelDto(
    val level: Int,
    val puzzleId: String? = null,
    val bestRating: Int? = null,
    val timeSeconds: Long? = null,
    val chapter: Int? = null,
)
