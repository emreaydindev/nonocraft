package com.neilb.nonocraft.data.mapper

import com.neilb.nonocraft.data.remote.dto.*
import com.neilb.nonocraft.domain.model.*
import com.neilb.nonocraft.presentation.mapper.toEpochMillisOrNull

fun PuzzleDto.toPuzzle(): Puzzle {
    return Puzzle(
        id = id,
        title = title,
        description = description,
        userId = userId,
        username = username,
        size = size,
        paletteHex = paletteHex,
        grid = grid,
        type = type,
        difficulty = difficulty,
        isPublic = isPublic ?: true,
        likeCount = likeCount ?: 0,
        commentCount = commentCount ?: 0,
        playCount = playCount ?: 0,
        isLiked = isLiked ?: false,
        isCompleted = isCompleted ?: false,
        isFollowing = isFollowing ?: false,
        createdAt = createdAt,
        dailyDate = dailyDate,
        timeLimitSeconds = timeLimitSeconds,
        maxLives = maxLives ?: 3,
        creatorAvatarPuzzleId = creatorAvatarPuzzleId,
        isPinned = isPinned ?: false,
        bestRating = bestRating,
    )
}

fun CompleteResponse.toCompletionResult(): CompletionResult {
    return CompletionResult(
        starsAwarded = starsAwarded,
        totalStars = totalStars
    )
}

fun LikeResponse.toLikeResult(): LikeResult {
    return LikeResult(
        isLiked = liked ?: false,
        likeCount = likeCount ?: 0
    )
}


fun DailyDayDto.toDailyDay(): DailyDay = DailyDay(
    date = date,
    puzzleId = id,
    title = title,
    size = size,
    difficulty = difficulty,
    isCompleted = isCompleted,
    isToday = isToday,
)

fun CommentDto.toComment(): Comment = Comment(
    id = id,
    puzzleId = puzzleId,
    userId = userId,
    username = username?.takeIf { it.isNotBlank() },
    text = text,
    likeCount = likeCount ?: 0,
    isLiked = isLiked ?: false,
    isOwn = isOwn ?: false,
    authorIsPro = isPremium ?: false,
    createdAtEpochMillis = createdAt?.toEpochMillisOrNull(),
    avatarPuzzleId = avatarPuzzleId,
)

fun BlockedUserDto.toBlockedUser(): BlockedUser = BlockedUser(id = id, username = username, avatarPuzzleId = avatarPuzzleId)
