package com.neilb.nonocraft.data.mapper

import com.neilb.nonocraft.data.remote.dto.LevelProgressDto
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.CompletedLevel

fun LevelProgressDto.toCampaignProgress() = CampaignProgress(
    totalLevels = totalLevels,
    currentLevel = currentLevel,
    currentSize = currentSize,
    completed = completed.map { CompletedLevel(it.level, (it.bestRating ?: 1).coerceIn(1, 3)) },
)
