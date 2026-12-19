package com.neilb.nonocraft.presentation.screens.gameplay.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.neilb.nonocraft.domain.model.Clue
import com.neilb.nonocraft.domain.model.Puzzle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Big-board gestures: one finger paints (also when zoomed), a pinch never paints and zooms, and the reset
 * button shows once the view moved. Expects English and TalkBack off (TalkBack opens boards fitted).
 */
@RunWith(AndroidJUnit4::class)
class GameGridAreaZoomTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val taps = mutableListOf<Pair<Int, Int>>()

    private fun setBoard(size: Int = 30) {
        val puzzle = Puzzle(
            id = "p", title = "Big", description = null, userId = "u", username = null, size = size,
            paletteHex = listOf("#00F0FF"), grid = List(size) { List(size) { 1 } }, type = null, difficulty = null,
            isPublic = true, likeCount = 0, commentCount = 0, playCount = 0, isLiked = false,
            isCompleted = false, createdAt = null, dailyDate = null
        )
        composeRule.setContent {
            Box(Modifier.size(360.dp, 520.dp).testTag("board")) {
                GameGridArea(
                    puzzle = puzzle,
                    userGrid = List(size) { List(size) { 0 } },
                    rowClues = List(size) { listOf(Clue(1, 1), Clue(2, 1), Clue(3, 1)) },
                    colClues = List(size) { listOf(Clue(1, 1), Clue(2, 1), Clue(3, 1)) },
                    cursorRow = 0,
                    cursorCol = 0,
                    onCellClick = { r, c -> taps += r to c },
                    isCursorVisible = false,
                )
            }
        }
    }

    @Test
    fun oneFingerTapAndDragPaintWhileZoomed() {
        setBoard()
        composeRule.onNodeWithContentDescription("Board overview", useUnmergedTree = true).assertExists()
        // A tap in the grid (right of and below the pinned clue strips) paints one cell.
        composeRule.onNodeWithTag("board").performTouchInput { click(Offset(width * 0.6f, height * 0.5f)) }
        composeRule.waitForIdle()
        assertEquals(1, taps.size)

        taps.clear()
        composeRule.onNodeWithTag("board").performTouchInput {
            down(Offset(width * 0.5f, height * 0.5f))
            repeat(10) { moveBy(Offset(width * 0.03f, 0f), delayMillis = 30) }
            up()
        }
        composeRule.waitForIdle()
        assertTrue("a drag paints several cells, got $taps", taps.size >= 3)
        assertEquals("all in the row it started on", 1, taps.map { it.first }.distinct().size)
        assertEquals("each cell once", taps.size, taps.distinct().size)
    }

    @Test
    fun pinchZoomsWithoutPainting() {
        setBoard()
        composeRule.onNodeWithContentDescription("Reset zoom").assertDoesNotExist()
        composeRule.onNodeWithTag("board").performTouchInput {
            // The second finger lands a moment after the first, as in a real pinch.
            down(0, Offset(width * 0.55f, height * 0.5f))
            advanceEventTime(40)
            down(1, Offset(width * 0.65f, height * 0.55f))
            repeat(8) {
                moveBy(0, Offset(-width * 0.02f, -height * 0.01f), delayMillis = 20)
                moveBy(1, Offset(width * 0.02f, height * 0.01f), delayMillis = 0)
            }
            up(1)
            up(0)
        }
        composeRule.waitForIdle()
        assertEquals("a pinch paints nothing", emptyList<Pair<Int, Int>>(), taps)
        composeRule.onNodeWithContentDescription("Reset zoom").assertIsDisplayed()
    }

    @Test
    fun smallBoardHasNoZoomControls() {
        setBoard(size = 10)
        composeRule.onNodeWithContentDescription("Board overview", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("board").performTouchInput { click(Offset(width * 0.7f, height * 0.6f)) }
        composeRule.waitForIdle()
        assertEquals(1, taps.size)
    }
}
