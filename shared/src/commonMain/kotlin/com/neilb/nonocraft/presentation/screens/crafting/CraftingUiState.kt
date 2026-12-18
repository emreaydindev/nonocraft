package com.neilb.nonocraft.presentation.screens.crafting

import com.neilb.nonocraft.common.Constants
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.engine.EditorCheck
import com.neilb.nonocraft.domain.engine.EditorTool
import com.neilb.nonocraft.domain.engine.MirrorMode
import com.neilb.nonocraft.domain.engine.PuzzleEditor

/** One saved draft in the editor's drafts list. */
data class CraftDraftItem(
    val id: String,
    val title: String,
    val size: Int,
    val isColored: Boolean,
    val filledCount: Int,
    val updatedAt: Long,
    /** Small preview: the board as palette indexes, with [paletteArgb] for colours. */
    val cells: List<List<Int>>,
    val paletteArgb: List<Long>,
)

/** The publish sheet (D§4): title and description, then `POST /puzzles`. */
data class PublishSheet(
    val isPublishing: Boolean = false,
    val error: ErrorCode? = null,
    /** Set once the server accepted it; the local draft is gone by then. */
    val publishedId: String? = null,
    /** The server answered `EMAIL_NOT_VERIFIED` (D§12): show the code sheet, then publish again. */
    val needsEmailVerification: Boolean = false,
)

/** The crafting editor (D§4): square board, mono or colour, free 5–15, Pro 5–30. */
data class CraftingUiState(
    /** Null until the board is saved once. */
    val draftId: String? = null,
    val title: String = "",
    val description: String = "",
    val size: Int = DEFAULT_SIZE,
    val palette: List<String> = PuzzleEditor.MONO_PALETTE,
    /** ARGB of [palette], same indexes. */
    val paletteArgb: List<Long> = emptyList(),
    val cells: List<List<Int>> = PuzzleEditor.empty(DEFAULT_SIZE),
    val tool: EditorTool = EditorTool.Pen,
    val mirror: MirrorMode = MirrorMode.Off,
    /** 1-based palette index the pen paints with. */
    val selectedColor: Int = 1,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    /** Null while the check runs after an edit. */
    val check: EditorCheck? = EditorCheck(EditorCheck.Status.Empty),
    val isPro: Boolean = false,
    /** Changes since the last save. */
    val isDirty: Boolean = false,
    val lastSavedAt: Long? = null,
    val drafts: List<CraftDraftItem> = emptyList(),
    /** One-shot: the player picked a Pro-only size; show the paywall, then send [CraftingUiEvent.PaywallShown]. */
    val showPaywall: Boolean = false,
    /** Signed-out players and guests can draw and save drafts, but publishing needs an account. */
    val isSignedIn: Boolean = false,
    /** Non-null while the publish sheet is open. */
    val publish: PublishSheet? = null,
) {
    /** Publishing needs a board line logic solves to one answer (the server checks it again). */
    val canPublish: Boolean get() = check?.isSolvable == true && filledCount > 0
    val hasTitle: Boolean get() = title.isNotBlank()
    val isColored: Boolean get() = palette.size > 2
    val maxSize: Int get() = if (isPro) Constants.Economy.BOARD_MAX_PRO else Constants.Economy.BOARD_MAX_FREE
    /** Every size the picker offers; sizes above [maxSize] show a Pro lock. */
    val sizeOptions: List<Int> get() = (Constants.Economy.BOARD_MIN..Constants.Economy.BOARD_MAX_PRO step 5).toList()
    val filledCount: Int get() = cells.sumOf { row -> row.count { it > 0 } }
    val canSave: Boolean get() = isDirty && filledCount > 0
    fun isLocked(size: Int): Boolean = size > maxSize

    companion object {
        const val DEFAULT_SIZE = 10
    }
}

sealed interface CraftingUiEvent {
    /**
     * The screen appears with a saved draft, or a new board when [draftId] is null. Only the first
     * call per ViewModel counts, so coming back from the paywall keeps the board.
     */
    data class Open(val draftId: String?) : CraftingUiEvent
    /** Switches to a saved draft (drafts list); the current board is saved first. */
    data class OpenDraft(val draftId: String) : CraftingUiEvent
    /** Starts a new empty board; the current board is saved first. */
    data object NewBoard : CraftingUiEvent
    data class SetSize(val size: Int) : CraftingUiEvent
    data class SetColored(val colored: Boolean) : CraftingUiEvent
    data class SelectTool(val tool: EditorTool) : CraftingUiEvent
    data class SelectColor(val index: Int) : CraftingUiEvent
    data class SetMirror(val mirror: MirrorMode) : CraftingUiEvent
    /** A touch lands on a cell: Pen toggles (paints, or erases a cell already in the colour), Eraser clears, Fill floods. */
    data class StrokeStart(val row: Int, val col: Int) : CraftingUiEvent
    /** The finger moves onto another cell; continues the stroke with the value its first cell picked. */
    data class StrokeMove(val row: Int, val col: Int) : CraftingUiEvent
    /** Ends the stroke; one stroke is one undo step. */
    data object StrokeEnd : CraftingUiEvent
    data object Undo : CraftingUiEvent
    data object Redo : CraftingUiEvent
    data object Clear : CraftingUiEvent
    data class SetTitle(val title: String) : CraftingUiEvent
    data class SetDescription(val description: String) : CraftingUiEvent
    data object Save : CraftingUiEvent
    data class DeleteDraft(val id: String) : CraftingUiEvent
    /** The screen goes to the background or is left: saves a non-empty board with changes. */
    data object Leave : CraftingUiEvent
    data object PaywallShown : CraftingUiEvent
    /** Opens the publish sheet (only when [CraftingUiState.canPublish]). */
    data object OpenPublish : CraftingUiEvent
    data object DismissPublish : CraftingUiEvent
    /** The code sheet verified the e-mail: publishes again. */
    data object EmailVerified : CraftingUiEvent
    /** The code sheet was closed without verifying. */
    data object DismissEmailVerification : CraftingUiEvent
    /** Sends the board; the sheet shows progress, then the error or the published state. */
    data object Publish : CraftingUiEvent
}
