package com.neilb.nonocraft.presentation.model

import com.neilb.nonocraft.common.ShareLinks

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
    /** ARGB of each colour index; index 0 is the background and is not drawn. */
    val colors: List<Long>,
) {
    val width: Int get() = cells.firstOrNull()?.size ?: 0
    val height: Int get() = cells.size

    /** ARGB for a cell value; black when the palette has no entry (mono puzzles). */
    fun colorAt(value: Int): Long = colors.getOrNull(value)?.takeIf { value > 0 } ?: 0xFF000000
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
        colors = palette,
    )
}
