package com.neilb.nonocraft.data.mapper

import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.data.remote.dto.*
import com.neilb.nonocraft.domain.model.*
import com.neilb.nonocraft.presentation.mapper.hexToArgb
import com.neilb.nonocraft.presentation.mapper.toEpochMillisOrNull

fun PuzzleDto.toPuzzle(): Puzzle {
    return Puzzle(
        id = id,
        title = title,
        titleTr = titleTr,
        description = description,
        userId = userId,
        username = username,
        size = size,
        paletteHex = inkColours(paletteHex, grid),
        backgroundHex = backgroundColour(paletteHex, grid),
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
        origin = PuzzleOrigin.fromApi(origin),
        isAiColored = aiColored ?: false,
    )
}

/** The solved picture as pixels (avatars, the chapter map); null for an empty board. */
fun Puzzle.toAvatar(): Avatar? = avatarOf(grid, paletteHex, backgroundHex)

/** A solved day's picture; null while it isn't solved. */
fun DailyDay.toAvatar(): Avatar? = grid?.let { avatarOf(it, paletteHex, backgroundHex) }

internal fun avatarOf(grid: List<List<Int>>, paletteHex: List<String>, backgroundHex: String?): Avatar? {
    if (grid.isEmpty()) return null
    return Avatar(cells = grid, colors = paletteHex.map { it.hexToArgb() ?: FALLBACK_COLOR }.ifEmpty { listOf(FALLBACK_COLOR) }, background = backgroundHex?.hexToArgb())
}

private const val FALLBACK_COLOR = 0xFF00FFCC

/**
 * The colours the player fills with, colour 1 first. The server's palette starts with the background
 * (`cells` are indexes into it), except in a few old puzzles that list only their colours; both are told
 * apart by the highest index used. Colours no cell uses are dropped. A lone black ink becomes white:
 * one-colour boards are drawn white on dark, and `ThemePalettes.boardInk` turns that dark on Light.
 */
internal fun inkColours(palette: List<String>, cells: List<List<Int>>): List<String> {
    val used = cells.maxOfOrNull { row -> row.maxOrNull() ?: 0 }?.coerceAtLeast(1) ?: 1
    val inks = (if (palette.size > used) palette.drop(1) else palette).take(used)
    val only = inks.singleOrNull()?.hexToArgb() ?: return inks
    return if (ThemePalettes.contrast(only, BLACK) < ThemePalettes.MIN_INK_CONTRAST) listOf("#FFFFFF") else inks
}

/** The palette's background when it is a real colour: white is every plain board's "nothing here". */
internal fun backgroundColour(palette: List<String>, cells: List<List<Int>>): String? {
    val used = cells.maxOfOrNull { row -> row.maxOrNull() ?: 0 } ?: 0
    return palette.firstOrNull()?.takeIf { palette.size > used && used > 0 && !it.equals("#FFFFFF", ignoreCase = true) && it.hexToArgb() != null }
}

private const val BLACK = 0xFF000000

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
    titleTr = titleTr,
    size = size,
    difficulty = difficulty,
    isCompleted = isCompleted,
    isToday = isToday,
    grid = grid.ifEmpty { null },
    paletteHex = if (grid.isEmpty()) emptyList() else inkColours(paletteHex, grid),
    backgroundHex = backgroundColour(paletteHex, grid),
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
