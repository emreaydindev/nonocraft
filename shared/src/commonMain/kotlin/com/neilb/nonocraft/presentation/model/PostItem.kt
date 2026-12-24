package com.neilb.nonocraft.presentation.model

import com.neilb.nonocraft.domain.model.PuzzleOrigin
import com.neilb.nonocraft.domain.model.ThemePalette
import com.neilb.nonocraft.domain.model.ThemePalettes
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
    /** The Turkish name of an official picture. */
    val titleTr: String? = null,
    /** The player's best result, 1–3 stars (Library › Solved). */
    val bestRating: Int? = null,
    /** A drawing kept on this device, not a published puzzle. */
    val isDraft: Boolean = false,
    /** A campaign level or daily (Library › Downloaded, Solved): a puzzle to solve, not someone's art. */
    val isOfficial: Boolean = false,
    /** `yyyy-MM-dd` of a daily, when known. */
    val dailyDate: String? = null,
    /** How it was drawn; null when unknown (no label then). */
    val origin: PuzzleOrigin? = null,
    /** AI chose the colours. */
    val isAiColored: Boolean = false,
    /** ARGB of the empty cells; null for a plain board. */
    val background: Long? = null,
) {
    /** The drawing's colours in [theme], colour 1 first; never empty. */
    fun shownInks(theme: ThemePalette): List<Long> = palette.ifEmpty { listOf(accentColor) }.let { inks ->
        // On its own background the drawing keeps its colours in every theme.
        if (background != null) inks else ThemePalettes.pictureInks(inks, theme)
    }

    /** The colour of a [pattern] cell out of [shownInks]; an empty one has the [background]'s, if any. */
    fun inkOf(cell: Int, inks: List<Long>): Long? = if (cell <= 0) background else inks.getOrElse(cell - 1) { inks.first() }
}

/**
 * Community posts are pixel art first: the drawing always shows (D§10). Only levels and dailies keep
 * their picture hidden until the player solved them.
 */
fun PostItem.showsPicture(): Boolean =
    pattern.any { row -> row.any { it > 0 } } &&
        (!isOfficial || isSolved || bestRating != null)

/** What a hidden puzzle shows instead: a pattern in its colours that says nothing about the picture. */
fun PostItem.cover(rows: Int, cols: Int): List<List<Long?>> =
    coverPattern(id, palette.ifEmpty { listOf(accentColor) }, rows, cols)

/** The label under a drawing: how it was made. */
enum class MadeWith { HAND, HAND_AI_COLORS, PHOTO, PHOTO_AI_COLORS, AI }

/** Players' drawings only: our own levels and dailies make no claim (D§8). */
fun PostItem.madeWith(): MadeWith? = if (isOfficial) null else madeWith(origin, isAiColored)

/** Null when unknown; nothing is claimed then. */
internal fun madeWith(origin: PuzzleOrigin?, isAiColored: Boolean): MadeWith? = when (origin) {
    PuzzleOrigin.HAND -> if (isAiColored) MadeWith.HAND_AI_COLORS else MadeWith.HAND
    PuzzleOrigin.PHOTO -> if (isAiColored) MadeWith.PHOTO_AI_COLORS else MadeWith.PHOTO
    PuzzleOrigin.AI -> MadeWith.AI
    null -> null
}

/** The player's own puzzle on the server (it can be deleted, not reported). */
fun PostItem.isOwn(myUserId: String?): Boolean = !isDraft && myUserId != null && authorId == myUserId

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
