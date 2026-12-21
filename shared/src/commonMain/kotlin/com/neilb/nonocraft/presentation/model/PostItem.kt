package com.neilb.nonocraft.presentation.model

import kotlin.time.Clock
import kotlin.time.Duration

data class PostItem(
    val id: String,
    val title: String,
    /** Username; null when unknown (the UI shows a localized "Anonymous"). */
    val author: String?,
    /** When it was posted; the UI formats it as relative time. */
    val createdAtEpochMillis: Long?,
    val likes: Int,
    val comments: Int,
    val isLiked: Boolean,
    val isFollowed: Boolean = false,
    /** Creator's user id; null for demo data. Follows go to this id. */
    val authorId: String? = null,
    /** The caller has solved it. */
    val isSolved: Boolean = false,
    val difficulty: Difficulty?,
    /** Board side length; the UI formats it (e.g. "5×5"). */
    val size: Int,
    /** ARGB, e.g. 0xFFE24B4A. */
    val accentColor: Long,
    val pattern: List<List<Int>>,
    /** ARGB of the ink colours: index i of [pattern] (1-based) is `palette[i - 1]`; empty when unknown. */
    val palette: List<Long> = emptyList(),
    val authorAvatarPuzzleId: String? = null,
    /** "Editor's pick": an admin pinned it. */
    val isPinned: Boolean = false,
    /** The player's best result, 1–3 stars (Library › Solved). */
    val bestRating: Int? = null,
) {
    /** ARGB of a [pattern] cell; null for an empty one. */
    fun inkOf(cell: Int): Long? = if (cell <= 0) null else palette.getOrNull(cell - 1) ?: accentColor
}

/** "Use as avatar" is offered on puzzles the player solved or made (others would give the picture away). */
fun PostItem.canBeAvatar(myUserId: String?): Boolean = myUserId != null && (isSolved || authorId == myUserId)

enum class Difficulty {
    EASY, MEDIUM, HARD;

    companion object {
        /** The backend's `easy` / `medium` / `hard`; null for anything else. */
        fun fromApi(value: String?): Difficulty? =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }
}

/** Epoch millis [ago] before now, for demo data. */
internal fun epochMillisAgo(ago: Duration): Long =
    (Clock.System.now() - ago).toEpochMilliseconds()
