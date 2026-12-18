package com.neilb.nonocraft.data.mapper

import com.neilb.nonocraft.data.remote.dto.PublicProfileDto
import com.neilb.nonocraft.data.remote.dto.UserSummaryDto
import com.neilb.nonocraft.domain.model.PublicProfile
import com.neilb.nonocraft.domain.model.UserSummary

fun PublicProfileDto.toPublicProfile() = PublicProfile(
    id = id,
    username = username,
    bio = bio?.takeIf { it.isNotBlank() },
    avatarPuzzleId = avatarPuzzleId,
    isPremium = isPremium,
    stars = stars,
    streakCount = streakCount,
    solvedPuzzles = solvedPuzzles,
    solvedDailies = solvedDailies,
    followersCount = followersCount,
    followingCount = followingCount,
    postsCount = postsCount,
    likesCount = likesCount,
    isFollowing = isFollowing,
    isBlocked = isBlocked,
    isSelf = isSelf,
    weeklyBadge = weeklyBadge?.takeIf { it in 1..3 },
)

fun UserSummaryDto.toUserSummary() = UserSummary(
    id = id,
    username = username,
    bio = bio?.takeIf { it.isNotBlank() },
    avatarPuzzleId = avatarPuzzleId,
    isPremium = isPremium,
    isFollowing = isFollowing,
    isSelf = isSelf,
)
