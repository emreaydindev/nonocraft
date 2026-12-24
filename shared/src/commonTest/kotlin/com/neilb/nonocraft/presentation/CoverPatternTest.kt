package com.neilb.nonocraft.presentation

import com.neilb.nonocraft.domain.model.PictureName
import com.neilb.nonocraft.presentation.model.OfficialTitle
import com.neilb.nonocraft.presentation.model.officialTitle
import com.neilb.nonocraft.presentation.model.toShareContent
import com.neilb.nonocraft.domain.model.PuzzleOrigin
import com.neilb.nonocraft.presentation.model.MadeWith
import com.neilb.nonocraft.presentation.model.madeWith
import com.neilb.nonocraft.presentation.model.PostItem
import com.neilb.nonocraft.presentation.model.cover
import com.neilb.nonocraft.presentation.model.coverPattern
import com.neilb.nonocraft.presentation.model.showsPicture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoverPatternTest {
    private val post = PostItem(
        id = "p", title = "Cat", author = "a", createdAtEpochMillis = null, likes = 0, comments = 0, isLiked = false,
        authorId = "maker", difficulty = null, size = 5, accentColor = 1L, pattern = List(5) { List(5) { 1 } }, palette = listOf(7L, 8L),
    )

    @Test
    fun coversAreStableAndMirrored() {
        val a = coverPattern("seed", listOf(1L, 2L), 6, 12)
        assertEquals(a, coverPattern("seed", listOf(1L, 2L), 6, 12))
        assertEquals(6, a.size)
        a.forEach { assertEquals(it, it.reversed()) }
        assertTrue(a.flatten().any { it != null })
        assertTrue(post.cover(6, 12).flatten().filterNotNull().all { it in listOf(7L, 8L) })
    }

    @Test
    fun communityArtAlwaysShowsAndOnlyLevelsHideTheirPicture() {
        assertTrue(post.showsPicture())
        val level = post.copy(isOfficial = true)
        assertFalse(level.showsPicture())
        assertTrue(level.copy(isSolved = true).showsPicture())
        assertTrue(level.copy(bestRating = 2).showsPicture())
        // A solved daily has no picture to show.
        assertFalse(post.copy(isSolved = true, pattern = List(5) { List(5) { 0 } }).showsPicture())
    }

    @Test
    fun theLabelSaysHowADrawingWasMadeOrNothing() {
        assertEquals(null, post.madeWith())
        assertEquals(MadeWith.HAND, post.copy(origin = PuzzleOrigin.HAND).madeWith())
        assertEquals(MadeWith.HAND_AI_COLORS, post.copy(origin = PuzzleOrigin.HAND, isAiColored = true).madeWith())
        assertEquals(MadeWith.PHOTO, post.copy(origin = PuzzleOrigin.PHOTO).madeWith())
        assertEquals(MadeWith.AI, post.copy(origin = PuzzleOrigin.AI, isAiColored = true).madeWith())
        // Levels and dailies say nothing.
        assertEquals(null, post.copy(origin = PuzzleOrigin.HAND, isOfficial = true).madeWith())
    }

    @Test
    fun levelsAndDailiesKeepTheirNameUntilSolvedAndPostsNeverHideIt() {
        assertEquals(null, post.officialTitle)
        val level = post.copy(id = "level-005", title = "Tree", isOfficial = true)
        assertEquals(OfficialTitle(5, null, null), level.officialTitle)
        assertEquals(OfficialTitle(5, null, PictureName("Tree")), level.copy(isSolved = true).officialTitle)
        val daily = post.copy(title = "Daily 2026-12-22", isOfficial = true, isSolved = true, dailyDate = "2026-12-22")
        assertEquals(OfficialTitle(null, "2026-12-22", null), daily.officialTitle, "an unnamed board has nothing to reveal")
        assertFalse(level.toShareContent().sharesImage)
        assertTrue(post.toShareContent().sharesImage)
    }
}
