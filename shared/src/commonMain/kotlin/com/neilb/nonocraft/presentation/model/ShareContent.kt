package com.neilb.nonocraft.presentation.model

import com.neilb.nonocraft.common.ShareLinks
import com.neilb.nonocraft.domain.model.PictureNames
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.presentation.mapper.hexToArgb

/**
 * What the share sheet sends for a puzzle (D§13): the link and a branded image of the solved art.
 * The native layer draws the image and writes the message text.
 */
data class ShareContent(
    val puzzleId: String,
    val url: String,
    /** [url] without the scheme, for the card's footer. */
    val shortUrl: String,
    val title: String,
    /** Creator's username; null when unknown. */
    val author: String?,
    /** `cells[r][c]`: 0 empty, else a colour index. */
    val cells: List<List<Int>>,
    /** ARGB of each colour index; index 0 is the background (white: a plain board). */
    val colors: List<Long>,
    /** Levels and dailies. The card with the solved art may name the picture, the link's message must not. */
    val officialTitle: OfficialTitle? = null,
    /** Off while the player may not see the picture themselves. */
    val sharesImage: Boolean = true,
) {
    val width: Int get() = cells.firstOrNull()?.size ?: 0
    val height: Int get() = cells.size

    /** ARGB for a cell value; black when the palette has no entry (mono puzzles). */
    fun colorAt(value: Int): Long = colors.getOrNull(value)?.takeIf { value > 0 } ?: 0xFF000000

    /** The colour behind the drawing; null for a plain board. */
    val background: Long? get() = colors.firstOrNull()?.takeIf { it != 0xFFFFFFFF }
}

fun PostItem.toShareContent(): ShareContent {
    val url = ShareLinks.puzzleUrl(id)
    return ShareContent(
        puzzleId = id,
        url = url,
        shortUrl = url.removePrefix("https://"),
        title = title,
        author = author,
        cells = pattern,
        colors = cardColours(palette, background),
        officialTitle = officialTitle,
        sharesImage = showsPicture(),
    )
}

/** The win dialog's share; null for a random board, which has no page to link to. */
fun Puzzle.toShareContent(): ShareContent? {
    if (type == "random") return null
    val url = ShareLinks.puzzleUrl(id)
    val inks = paletteHex.map { 0xFF000000 or (it.removePrefix("#").toLongOrNull(16) ?: 0L) }
    return ShareContent(
        puzzleId = id,
        url = url,
        shortUrl = url.removePrefix("https://"),
        title = title,
        author = username,
        cells = grid,
        colors = cardColours(inks, backgroundHex?.hexToArgb()),
        officialTitle = unnamedTitle()?.copy(name = PictureNames.secretName(title, titleTr)),
    )
}

/** The card is light paper: a one-colour puzzle's white ink is printed black. */
private fun cardColours(inks: List<Long>, background: Long?): List<Long> =
    listOf(background ?: 0xFFFFFFFF) + if (inks.size == 1 && inks[0] == 0xFFFFFFFF) listOf(0xFF000000) else inks
