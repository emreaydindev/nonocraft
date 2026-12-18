package com.neilb.nonocraft.presentation.screens.crafting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.engine.EditorTool
import com.neilb.nonocraft.domain.engine.PuzzleEditor
import com.neilb.nonocraft.domain.model.CraftDraft
import com.neilb.nonocraft.domain.repository.CraftDraftRepository
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.domain.use_case.puzzle.PublishPuzzle
import com.neilb.nonocraft.presentation.mapper.hexToArgb
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * The crafting editor: draw a square board (mono or colour), undo/redo, mirror, fill, a live
 * line-logic check, local drafts, and publishing a solvable board as a community puzzle.
 */
class CraftingViewModel(
    private val drafts: CraftDraftRepository,
    private val observeEntitlement: ObserveEntitlement,
    private val time: TimeProvider,
    private val publishPuzzle: PublishPuzzle,
    private val tokenManager: TokenManager,
) : ViewModel() {

    /** The check runs off the main thread; tests replace it with their dispatcher. */
    internal var checkDispatcher: CoroutineDispatcher = Dispatchers.Default

    private data class Snapshot(val size: Int, val palette: List<String>, val cells: List<List<Int>>)

    private val undo = ArrayDeque<Snapshot>()
    private val redo = ArrayDeque<Snapshot>()
    private var strokeBase: Snapshot? = null
    private var strokeValue = 0
    private var checkJob: Job? = null
    private var entered = false

    private val _uiState = MutableStateFlow(CraftingUiState(paletteArgb = argb(PuzzleEditor.MONO_PALETTE), isSignedIn = signedIn()))
    val uiState: StateFlow<CraftingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeEntitlement.isPro.collect { isPro -> _uiState.update { it.copy(isPro = isPro) } }
        }
        viewModelScope.launch {
            drafts.drafts.collect { list -> _uiState.update { it.copy(drafts = list.map(::item)) } }
        }
    }

    fun onEvent(event: CraftingUiEvent) {
        when (event) {
            is CraftingUiEvent.Open -> if (!entered) { entered = true; open(event.draftId) }
            is CraftingUiEvent.OpenDraft -> open(event.draftId)
            CraftingUiEvent.NewBoard -> open(null)
            is CraftingUiEvent.SetSize -> setSize(event.size)
            is CraftingUiEvent.SetColored -> setColored(event.colored)
            is CraftingUiEvent.SelectTool -> _uiState.update { it.copy(tool = event.tool) }
            is CraftingUiEvent.SelectColor -> _uiState.update {
                if (event.index in 1 until it.palette.size) it.copy(selectedColor = event.index, tool = if (it.tool == EditorTool.Eraser) EditorTool.Pen else it.tool) else it
            }
            is CraftingUiEvent.SetMirror -> _uiState.update { it.copy(mirror = event.mirror) }
            is CraftingUiEvent.StrokeStart -> strokeStart(event.row, event.col)
            is CraftingUiEvent.StrokeMove -> strokeMove(event.row, event.col)
            CraftingUiEvent.StrokeEnd -> strokeEnd()
            CraftingUiEvent.Undo -> step(from = undo, to = redo)
            CraftingUiEvent.Redo -> step(from = redo, to = undo)
            CraftingUiEvent.Clear -> edit { s -> s.copy(cells = PuzzleEditor.empty(s.size)) }
            // Text fields echo their value back (focus, keyboard); only a real change marks the board dirty.
            is CraftingUiEvent.SetTitle -> _uiState.update {
                val title = event.title.take(TITLE_MAX)
                if (title == it.title) it else it.copy(title = title, isDirty = true)
            }
            is CraftingUiEvent.SetDescription -> _uiState.update {
                val description = event.description.take(DESCRIPTION_MAX)
                if (description == it.description) it else it.copy(description = description, isDirty = true)
            }
            CraftingUiEvent.Save -> save()
            is CraftingUiEvent.DeleteDraft -> delete(event.id)
            CraftingUiEvent.Leave -> if (_uiState.value.canSave) save()
            CraftingUiEvent.PaywallShown -> _uiState.update { it.copy(showPaywall = false) }
            CraftingUiEvent.OpenPublish -> _uiState.update {
                if (it.canPublish && it.publish == null) it.copy(publish = PublishSheet(), isSignedIn = signedIn()) else it
            }
            CraftingUiEvent.DismissPublish -> dismissPublish()
            CraftingUiEvent.Publish -> publish()
            CraftingUiEvent.EmailVerified -> {
                _uiState.update { s -> s.publish?.let { s.copy(publish = PublishSheet()) } ?: s }
                publish()
            }
            CraftingUiEvent.DismissEmailVerification -> _uiState.update { s ->
                s.publish?.let { s.copy(publish = it.copy(needsEmailVerification = false)) } ?: s
            }
        }
    }

    private fun signedIn(): Boolean = tokenManager.isRegistered

    private fun publish() {
        val s = _uiState.value
        val sheet = s.publish ?: return
        if (sheet.isPublishing || sheet.publishedId != null || !s.canPublish || !s.hasTitle || !s.isSignedIn) return
        strokeEnd()
        val draft = currentDraft(s)
        _uiState.update { it.copy(publish = PublishSheet(isPublishing = true)) }
        viewModelScope.launch {
            when (val result = publishPuzzle(draft)) {
                is Resource.Success -> {
                    // The board lives on the server now; the local draft would only duplicate it.
                    s.draftId?.let(drafts::delete)
                    _uiState.update { it.copy(draftId = null, isDirty = false, publish = PublishSheet(publishedId = result.data)) }
                }
                is Resource.Error -> _uiState.update {
                    val code = result.error.code
                    it.copy(
                        publish = if (code == ErrorCode.EMAIL_NOT_VERIFIED) PublishSheet(needsEmailVerification = true)
                        else PublishSheet(error = code),
                    )
                }
                is Resource.Loading -> Unit
            }
        }
    }

    /** Closing after a publish starts a fresh board; otherwise the sheet just closes. */
    private fun dismissPublish() {
        val sheet = _uiState.value.publish ?: return
        if (sheet.isPublishing) return
        if (sheet.publishedId != null) {
            _uiState.update { it.copy(publish = null) }
            open(null)
        } else {
            _uiState.update { it.copy(publish = null) }
        }
    }

    private fun open(draftId: String?) {
        if (draftId != null && draftId == _uiState.value.draftId) return
        val current = _uiState.value
        if (current.canSave) save()
        val draft = draftId?.let(drafts::get)
        undo.clear(); redo.clear(); strokeBase = null
        _uiState.update {
            CraftingUiState(
                draftId = draft?.id,
                title = draft?.title.orEmpty(),
                description = draft?.description.orEmpty(),
                size = draft?.size ?: CraftingUiState.DEFAULT_SIZE,
                palette = draft?.palette ?: PuzzleEditor.MONO_PALETTE,
                paletteArgb = argb(draft?.palette ?: PuzzleEditor.MONO_PALETTE),
                cells = draft?.cells ?: PuzzleEditor.empty(CraftingUiState.DEFAULT_SIZE),
                isPro = it.isPro,
                isSignedIn = it.isSignedIn,
                lastSavedAt = draft?.updatedAt,
                drafts = it.drafts,
                check = null,
            )
        }
        scheduleCheck(immediate = true)
    }

    private fun setSize(size: Int) {
        val state = _uiState.value
        if (size == state.size || size !in state.sizeOptions.first()..state.sizeOptions.last()) return
        if (state.isLocked(size)) {
            _uiState.update { it.copy(showPaywall = true) }
            return
        }
        edit { s -> s.copy(size = size, cells = PuzzleEditor.resize(s.cells, size)) }
    }

    private fun setColored(colored: Boolean) {
        if (colored == _uiState.value.isColored) return
        edit { s ->
            if (colored) s.copy(palette = PuzzleEditor.COLOR_PALETTE)
            else s.copy(palette = PuzzleEditor.MONO_PALETTE, cells = PuzzleEditor.toMono(s.cells))
        }
        _uiState.update { it.copy(selectedColor = it.selectedColor.coerceIn(1, it.palette.size - 1)) }
    }

    private fun strokeStart(r: Int, c: Int) {
        val state = _uiState.value
        if (r !in 0 until state.size || c !in 0 until state.size) return
        strokeBase = snapshot()
        when (state.tool) {
            EditorTool.Fill -> {
                apply(PuzzleEditor.fill(state.cells, r, c, state.selectedColor, state.mirror))
                strokeValue = -1 // a fill doesn't continue on move
            }
            EditorTool.Eraser -> { strokeValue = 0; strokeMove(r, c) }
            EditorTool.Pen -> {
                strokeValue = if (state.cells[r][c] == state.selectedColor) 0 else state.selectedColor
                strokeMove(r, c)
            }
        }
    }

    private fun strokeMove(r: Int, c: Int) {
        if (strokeBase == null || strokeValue < 0) return
        val state = _uiState.value
        apply(PuzzleEditor.paint(state.cells, r, c, strokeValue, state.mirror))
    }

    private fun strokeEnd() {
        val base = strokeBase ?: return
        strokeBase = null
        if (base != snapshot()) push(base)
    }

    /** One undoable change outside a stroke. */
    private fun edit(change: (Snapshot) -> Snapshot) {
        strokeEnd()
        val before = snapshot()
        val after = change(before)
        if (after == before) return
        push(before)
        restore(after)
    }

    private fun push(before: Snapshot) {
        undo.addLast(before)
        if (undo.size > HISTORY_MAX) undo.removeFirst()
        redo.clear()
        _uiState.update { it.copy(canUndo = true, canRedo = false) }
    }

    private fun step(from: ArrayDeque<Snapshot>, to: ArrayDeque<Snapshot>) {
        strokeEnd()
        val target = from.removeLastOrNull() ?: return
        to.addLast(snapshot())
        restore(target)
        _uiState.update { it.copy(canUndo = undo.isNotEmpty(), canRedo = redo.isNotEmpty()) }
    }

    private fun apply(cells: List<List<Int>>) {
        if (cells == _uiState.value.cells) return
        _uiState.update { it.copy(cells = cells, isDirty = true, check = null) }
        scheduleCheck()
    }

    private fun restore(s: Snapshot) {
        _uiState.update {
            it.copy(
                size = s.size,
                palette = s.palette,
                paletteArgb = argb(s.palette),
                cells = s.cells,
                selectedColor = it.selectedColor.coerceIn(1, s.palette.size - 1),
                isDirty = true,
                check = null,
            )
        }
        scheduleCheck()
    }

    private fun snapshot(): Snapshot = _uiState.value.let { Snapshot(it.size, it.palette, it.cells) }

    /** Debounced so a drag over a 30×30 colour board checks once it settles. */
    private fun scheduleCheck(immediate: Boolean = false) {
        checkJob?.cancel()
        val cells = _uiState.value.cells
        checkJob = viewModelScope.launch {
            if (!immediate) delay(CHECK_DEBOUNCE_MS)
            val result = withContext(checkDispatcher) { PuzzleEditor.check(cells) }
            _uiState.update { if (it.cells == cells) it.copy(check = result) else it }
        }
    }

    private fun save() {
        strokeEnd()
        val s = _uiState.value
        if (s.filledCount == 0) return
        val now = time.nowMillis()
        val draft = currentDraft(s, now)
        drafts.save(draft)
        _uiState.update { it.copy(draftId = draft.id, isDirty = false, lastSavedAt = now) }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun currentDraft(s: CraftingUiState, now: Long = time.nowMillis()) = CraftDraft(
        id = s.draftId ?: Uuid.random().toString(),
        title = s.title.trim(),
        description = s.description.trim(),
        size = s.size,
        palette = s.palette,
        cells = s.cells,
        updatedAt = now,
    )

    private fun delete(id: String) {
        drafts.delete(id)
        if (id == _uiState.value.draftId) _uiState.update { it.copy(draftId = null, isDirty = true, lastSavedAt = null) }
    }

    private fun item(d: CraftDraft) = CraftDraftItem(
        id = d.id, title = d.title, size = d.size, isColored = d.isColored, filledCount = d.filledCount,
        updatedAt = d.updatedAt, cells = d.cells, paletteArgb = argb(d.palette),
    )

    private fun argb(palette: List<String>): List<Long> = palette.map { it.hexToArgb() ?: 0xFF000000 }

    internal companion object {
        const val TITLE_MAX = 60
        const val DESCRIPTION_MAX = 280
        const val HISTORY_MAX = 100
        const val CHECK_DEBOUNCE_MS = 200L

    }
}
