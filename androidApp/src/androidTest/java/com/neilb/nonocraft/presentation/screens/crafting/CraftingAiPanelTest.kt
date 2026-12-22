package com.neilb.nonocraft.presentation.screens.crafting

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.neilb.nonocraft.domain.model.AiFeature
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CraftingAiPanelTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** Every letter changes the state behind the sheet; the sheet must not slide in again for it. */
    @Test
    fun theSheetStaysPutWhileTyping() {
        var state by mutableStateOf(CraftingUiState(ai = CraftingAiState(isPromptOpen = true)))
        composeRule.setContent {
            AiPromptSheet(state) { if (it is CraftingUiEvent.SetAiPrompt) state = state.copy(ai = state.ai.copy(prompt = it.prompt)) }
        }
        val field = composeRule.onNode(hasSetTextAction())
        field.performClick()
        Thread.sleep(1500) // the keyboard slides in
        composeRule.waitForIdle()
        fun top() = field.fetchSemanticsNode().positionOnScreen.y
        val start = top()

        composeRule.mainClock.autoAdvance = false
        for (letter in "a cat") {
            field.performTextInput(letter.toString())
            repeat(12) {
                composeRule.mainClock.advanceTimeByFrame()
                assertEquals(start, top(), 1f)
            }
        }
        assertEquals("a cat", state.ai.prompt)
    }

    @Test
    fun theBoardShowsProgressAndCancelWhileAiWorks() {
        val events = mutableListOf<CraftingUiEvent>()
        composeRule.setContent {
            Column { AiBoardProgress(CraftingAiState(running = AiFeature.Generate, step = AiStep.Generating), { events += it }, Modifier.size(300.dp)) }
        }
        composeRule.onNodeWithText("Drawing your picture…").assertExists()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(listOf<CraftingUiEvent>(CraftingUiEvent.CancelAi), events)
    }
}
