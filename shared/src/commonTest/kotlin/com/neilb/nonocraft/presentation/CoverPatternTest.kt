package com.neilb.nonocraft.presentation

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
    fun thePictureShowsOnlyWhenSolvedOrOwn() {
        assertFalse(post.showsPicture(null))
        assertFalse(post.showsPicture("me"))
        assertTrue(post.showsPicture("maker"))
        assertTrue(post.copy(isSolved = true).showsPicture(null))
        assertTrue(post.copy(bestRating = 2).showsPicture("me"))
        assertTrue(post.copy(isDraft = true).showsPicture(null))
        // A solved daily has no picture to show.
        assertFalse(post.copy(isSolved = true, pattern = List(5) { List(5) { 0 } }).showsPicture("me"))
    }
}
