package com.neilb.nonocraft.presentation.screens.crafting

import com.neilb.nonocraft.domain.model.PuzzleOrigin
import com.neilb.nonocraft.presentation.model.MadeWith
import com.neilb.nonocraft.presentation.model.madeWith
import com.neilb.nonocraft.common.Constants
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.engine.EditorCheck
import com.neilb.nonocraft.domain.engine.EditorTool
import com.neilb.nonocraft.domain.engine.MirrorMode
import com.neilb.nonocraft.domain.engine.PuzzleEditor
import com.neilb.nonocraft.domain.model.AiFeature
import com.neilb.nonocraft.domain.model.AiQuota
import com.neilb.nonocraft.domain.use_case.ai.GenerateAiPuzzle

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

/** What an AI request is doing (D§5). */
enum class AiStep { Sending, Generating, Retrying, Checking }

/** One-shot outcomes the screen shows once, then sends [CraftingUiEvent.AiNoticeShown]. */
enum class AiNotice {
    /** The model failed and a built-in template filled the board (no quota used). */
    TemplateUsed,
    /** The AI hint found nothing to change. */
    AlreadySolvable,
    /** The board now holds the AI result (undo brings the old one back). */
    Applied,
}

/** The editor's AI tools: prompt, photo, colorize (Pro), hint for an unsolvable drawing. */
data class CraftingAiState(
    /** Null until loaded, or when it can't be (offline, signed out): AI entry points stay hidden. */
    val quota: AiQuota? = null,
    /** The prompt sheet is open. */
    val isPromptOpen: Boolean = false,
    val prompt: String = "",
    /** Non-null while a request runs. */
    val running: AiFeature? = null,
    val step: AiStep? = null,
    val attempt: Int = 0,
    val maxAttempts: Int? = null,
    val error: ErrorCode? = null,
    val notice: AiNotice? = null,
    /** Cells the last AI hint changed (`r * size + c`), highlighted until the next edit. */
    val changedCells: Set<Int> = emptySet(),
    /** One-shot: open the photo picker, then send [CraftingUiEvent.PhotoPickerShown]. */
    val pickPhoto: Boolean = false,
    /** `/config` turned AI off (kill switch, D§5); hides every AI entry point before the quota says so. */
    val isDisabledByConfig: Boolean = false,
    /** A rewarded ad can be shown on this phone now (free player, consent given). */
    val isAdReady: Boolean = false,
    /** From tapping "Watch an ad and draw" until the server confirmed the ad. */
    val isWatchingAd: Boolean = false,
) {
    /** False when the server's kill switch is on or the quota couldn't load. */
    val isAvailable: Boolean get() = !isDisabledByConfig && quota?.enabled == true
    val isRunning: Boolean get() = running != null
    fun remaining(feature: AiFeature): Int = quota?.get(feature)?.remaining ?: 0
    /** Out of drawings, and an ad gives one more: Generate shows the ad first. */
    val canWatchAdToDraw: Boolean get() = isAdReady && remaining(AiFeature.Generate) == 0 && (quota?.adDrawingsLeft ?: 0) > 0
    /** Generate can be tapped: there is something to draw and nothing is running. */
    val canGenerate: Boolean get() = !isRunning && !isWatchingAd && prompt.trim().length >= GenerateAiPuzzle.PROMPT_MIN
    fun limit(feature: AiFeature): Int = quota?.get(feature)?.limit ?: 0
    /** Shown with a Pro badge: the plan doesn't include it (colorize for free players). */
    fun isProOnly(feature: AiFeature): Boolean = quota?.get(feature)?.isProOnly == true
}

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
    /** After an edit the last result stays until the new one is in, so nothing blinks while drawing. Null on a board just opened. */
    val check: EditorCheck? = EditorCheck(EditorCheck.Status.Empty),
    /** [check] is still the one from before the last edit. */
    val isChecking: Boolean = false,
    /** The player asked to see the cells that need guessing; off at first, a board full of dots looks scary. */
    val showsGuessCells: Boolean = false,
    val isPro: Boolean = false,
    /** Changes since the last save. */
    val isDirty: Boolean = false,
    val lastSavedAt: Long? = null,
    /** How the drawing on the board was made; published with it. Null in drafts from before this was tracked. */
    val origin: PuzzleOrigin? = PuzzleOrigin.HAND,
    /** AI chose the colours. */
    val isAiColored: Boolean = false,
    val drafts: List<CraftDraftItem> = emptyList(),
    /** One-shot: the player picked a Pro-only size; show the paywall, then send [CraftingUiEvent.PaywallShown]. */
    val showPaywall: Boolean = false,
    /** Signed-out players and guests can draw and save drafts, but publishing needs an account. */
    val isSignedIn: Boolean = false,
    /** Non-null while the publish sheet is open. */
    val publish: PublishSheet? = null,
    val ai: CraftingAiState = CraftingAiState(),
) {
    val canShowGuessCells: Boolean get() = check?.status == EditorCheck.Status.Ambiguous
    /** Cells (`row * size + col`) to mark on the board. */
    val guessCells: Set<Int> get() = if (showsGuessCells && canShowGuessCells) check?.unresolved.orEmpty().toSet() else emptySet()
    /** Offer the AI hint: the drawing has ink but line logic can't finish it. */
    val canAskAiHint: Boolean get() = ai.isAvailable && check?.status == EditorCheck.Status.Ambiguous
    val canColorize: Boolean get() = ai.isAvailable && filledCount > 0
    /** Publishing needs a board line logic solves to one answer (the server checks it again). */
    val canPublish: Boolean get() = check?.isSolvable == true && filledCount > 0
    /** Empty rows and columns to point at on the board: only the last few, not on a drawing just started. */
    val markedEmptyRows: Set<Int> get() = check?.emptyRows?.takeIf { check.emptyLineCount <= MAX_MARKED_LINES }.orEmpty()
        .filterTo(mutableSetOf()) { r -> cells[r].all { it == 0 } }
    val markedEmptyCols: Set<Int> get() = check?.emptyCols?.takeIf { check.emptyLineCount <= MAX_MARKED_LINES }.orEmpty()
        .filterTo(mutableSetOf()) { c -> cells.all { it[c] == 0 } }
    val hasTitle: Boolean get() = title.isNotBlank()
    val isColored: Boolean get() = palette.size > 2
    val canAddColor: Boolean get() = isColored && palette.size <= PuzzleEditor.MAX_COLORS
    /** Two colours always stay (one would be a mono drawing). */
    val canRemoveColor: Boolean get() = palette.size > 3
    /** Pro badge on an AI tool. Not for Pro players: right after a purchase the quota can still be the free one. */
    fun isProOnly(feature: AiFeature): Boolean = !isPro && ai.isProOnly(feature)
    /** Pro is bought but the server's quota is still the free one: show no number yet. */
    val isQuotaPending: Boolean get() = isPro && ai.quota?.isPro == false
    val maxSize: Int get() = if (isPro) Constants.Economy.BOARD_MAX_PRO else Constants.Economy.BOARD_MAX_FREE
    /** Every size the picker offers; sizes above [maxSize] show a Pro lock. */
    val sizeOptions: List<Int> get() = (Constants.Economy.BOARD_MIN..Constants.Economy.BOARD_MAX_PRO step 5).toList()
    val filledCount: Int get() = cells.sumOf { row -> row.count { it > 0 } }
    /** The label the post will carry. */
    val madeWith: MadeWith? get() = madeWith(origin, isAiColored)
    val canSave: Boolean get() = isDirty && filledCount > 0
    fun isLocked(size: Int): Boolean = size > maxSize

    companion object {
        const val DEFAULT_SIZE = 10
        private const val MAX_MARKED_LINES = 4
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
    /** A colour of the player's own (`#RRGGBB`), selected at once. */
    data class AddColor(val hex: String) : CraftingUiEvent
    /** Takes the selected colour out of the palette and off the board (undo brings it back). */
    data object RemoveSelectedColor : CraftingUiEvent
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

    // AI (D§5)
    /** Loads today's AI quotas (on open, and after coming back from the paywall). */
    data object RefreshAi : CraftingUiEvent
    data object OpenAiPrompt : CraftingUiEvent
    data object DismissAiPrompt : CraftingUiEvent
    data class SetAiPrompt(val prompt: String) : CraftingUiEvent
    /** Generates a board of the current size and mode from the prompt; after an ad when [CraftingAiState.canWatchAdToDraw]. */
    data object GenerateFromPrompt : CraftingUiEvent
    /** Asks before the photo picker opens; a free player out of photos gets the paywall instead. */
    data object StartPhoto : CraftingUiEvent
    data object PhotoPickerShown : CraftingUiEvent
    /**
     * The platform picked, cropped and downsampled a photo: [pixelsBase64] is RGB, 3 bytes per
     * pixel, [side] × [side] (see `PhotoToPuzzle.sampleSide`).
     */
    data class PhotoReady(val pixelsBase64: String, val side: Int) : CraftingUiEvent
    data object Colorize : CraftingUiEvent
    /** Shows or hides the cells that need guessing. */
    data object ToggleGuessCells : CraftingUiEvent
    data object AskAiHint : CraftingUiEvent
    data object CancelAi : CraftingUiEvent
    data object AiNoticeShown : CraftingUiEvent
    data object AiErrorShown : CraftingUiEvent
}
