package com.neilb.nonocraft.data.mapper

import com.neilb.nonocraft.data.remote.dto.CampaignWinDto
import com.neilb.nonocraft.data.remote.dto.ChapterDto
import com.neilb.nonocraft.data.remote.dto.LevelProgressDto
import com.neilb.nonocraft.domain.model.CampaignChapter
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.CampaignWin
import com.neilb.nonocraft.domain.model.CompletedLevel

fun LevelProgressDto.toCampaignProgress(): CampaignProgress {
    val levels = completed.map { CompletedLevel(it.level, (it.bestRating ?: 1).coerceIn(1, 3)) }
    return CampaignProgress(
        totalLevels = totalLevels,
        currentLevel = currentLevel,
        currentSize = currentSize,
        completed = levels,
        chapters = if (chapters.isNotEmpty()) chapters.map { it.toDomain() }
        else CampaignProgress.deriveChapters(totalLevels, levels, emptySet()),
    )
}

fun ChapterDto.toDomain() = CampaignChapter(
    number = chapter,
    firstLevel = firstLevel,
    lastLevel = lastLevel,
    completedCount = completedCount,
    stars = stars,
    maxStars = maxStars,
    isUnlocked = unlocked,
    isCompleted = completed,
    bonusHints = bonusHints,
    isBonusClaimed = bonusClaimed,
)

fun CampaignWinDto.toDomain() = CampaignWin(
    chapter = chapter,
    isChapterCompleted = chapterCompleted,
    chapterBonusHints = chapterBonusHints,
    isNextChapterUnlocked = nextChapterUnlocked,
)
