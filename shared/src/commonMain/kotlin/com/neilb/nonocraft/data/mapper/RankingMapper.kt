package com.neilb.nonocraft.data.mapper

import com.neilb.nonocraft.data.remote.dto.RankingEntryDto
import com.neilb.nonocraft.domain.model.LeaderboardEntry

fun RankingEntryDto.toLeaderboardEntry() = LeaderboardEntry(
    id = id,
    username = username,
    avatarPuzzleId = avatarPuzzleId,
    isPremium = isPremium,
    stars = stars,
    rank = rank,
    weeklyBadge = weeklyBadge?.takeIf { it in 1..3 },
    isSelf = isSelf,
)
