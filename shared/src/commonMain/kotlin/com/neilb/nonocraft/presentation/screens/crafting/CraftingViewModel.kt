package com.neilb.nonocraft.presentation.screens.crafting

import com.neilb.nonocraft.data.session.ReloadSignal
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.nonocraft.presentation.screens.gameplay.BoardCell
import com.neilb.nonocraft.presentation.screens.gameplay.BoardViewport
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.domain.engine.EditorTool
import com.neilb.nonocraft.domain.engine.PuzzleEditor
import com.neilb.nonocraft.domain.model.CraftDraft
import com.neilb.nonocraft.domain.model.PuzzleOrigin
import com.neilb.nonocraft.domain.repository.CraftDraftRepository
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.domain.use_case.config.ObserveRemoteConfig
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.neilb.nonocraft.domain.use_case.puzzle.PublishPuzzle
import com.neilb.nonocraft.domain.model.AiBoard
import com.neilb.nonocraft.domain.model.AnalyticsEvent
import com.neilb.nonocraft.domain.use_case.analytics.TrackEvent
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.domain.model.AdRewardStatus
import com.neilb.nonocraft.domain.model.AiFeature
import com.neilb.nonocraft.domain.model.AiGenerateProgress
import com.neilb.nonocraft.domain.use_case.ai.ColorizeDrawing
import com.neilb.nonocraft.domain.use_case.ai.GenerateAiPuzzle
import com.neilb.nonocraft.domain.model.AiQuota
import com.neilb.nonocraft.domain.use_case.ai.GetAiQuota
import com.neilb.nonocraft.domain.use_case.ai.PhotoToPuzzle
import com.neilb.nonocraft.domain.use_case.ai.SuggestDrawingFix
import com.neilb.nonocraft.domain.use_case.monetization.WatchRewardedAd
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
    private val getAiQuota: GetAiQuota,
    private val generateAiPuzzle: GenerateAiPuzzle,
    private val photoToPuzzle: PhotoToPuzzle,
    private val colorizeDrawing: ColorizeDrawing,
    private val suggestDrawingFix: SuggestDrawingFix,
    private val observeRemoteConfig: ObserveRemoteConfig,
    private val watchRewardedAd: WatchRewardedAd,
    /**
     * Remembers the draft on the editor ([OPEN_DRAFT_KEY]). The board is saved whenever the app
     * leaves the foreground; after process death (often while the camera or photo picker is open)
     * Android restores this handle and the editor reopens that draft instead of an empty board.
     */
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    reload: ReloadSignal = ReloadSignal(),
    private val track: TrackEvent = TrackEvent(),
) : ViewModel() {

    /** The check runs off the main thread; tests replace it with their dispatcher. */
    internal var checkDispatcher: CoroutineDispatcher = Dispatchers.Default

    /** Undo brings back how the drawing was made together with the drawing. */
    private data class Snapshot(
        val size: Int,
        val palette: List<String>,
        val cells: List<List<Int>>,
        val origin: PuzzleOrigin?,
        val isAiColored: Boolean,
    )

    private val undo = ArrayDeque<Snapshot>()
    private val redo = ArrayDeque<Snapshot>()
    private var strokeCell: BoardCell? = null
    private var strokeBase: Snapshot? = null
    private var strokeValue = 0
    private var checkJob: Job? = null
    private var entered = false
    private var aiJob: Job? = null

    private val _uiState = MutableStateFlow(CraftingUiState(paletteArgb = argb(PuzzleEditor.MONO_PALETTE), isSignedIn = signedIn()))
    val uiState: StateFlow<CraftingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { reload.events.collect { if (entered) refreshAi() } }
        viewModelScope.launch {
            observeEntitlement.isPro.collect { isPro ->
                val changed = isPro != _uiState.value.isPro
                _uiState.update { it.copy(isPro = isPro) }
                // A purchase raises the AI limits.
                if (changed && entered) refreshAi()
            }
        }
        viewModelScope.launch {
            // Kill switch from `/config` (checked at launch and on every return to the foreground).
            observeRemoteConfig().map { !it.aiEnabled }.distinctUntilChanged().collect { off ->
                updateAi { it.copy(isDisabledByConfig = off, isPromptOpen = if (off) false else it.isPromptOpen) }
                if (!off && entered) refreshAi()
            }
        }
        viewModelScope.launch {
            drafts.drafts.collect { list -> _uiState.update { it.copy(drafts = list.map(::item)) } }
        }
    }

    fun onEvent(event: CraftingUiEvent) {
        when (event) {
            is CraftingUiEvent.Open -> if (!entered) {
                entered = true
                open(event.draftId ?: savedStateHandle.get<String>(OPEN_DRAFT_KEY))
                refreshAi()
            }
            is CraftingUiEvent.OpenDraft -> open(event.draftId)
            CraftingUiEvent.NewBoard -> open(null)
            is CraftingUiEvent.SetSize -> setSize(event.size)
            is CraftingUiEvent.SetColored -> setColored(event.colored)
            is CraftingUiEvent.SelectTool -> _uiState.update { it.copy(tool = event.tool) }
            is CraftingUiEvent.SelectColor -> _uiState.update {
                if (event.index in 1 until it.palette.size) it.copy(selectedColor = event.index, tool = if (it.tool == EditorTool.Eraser) EditorTool.Pen else it.tool) else it
            }
            is CraftingUiEvent.AddColor -> addColor(event.hex)
            CraftingUiEvent.RemoveSelectedColor -> removeSelectedColor()
            is CraftingUiEvent.SetMirror -> _uiState.update { it.copy(mirror = event.mirror) }
            is CraftingUiEvent.StrokeStart -> strokeStart(event.row, event.col)
            is CraftingUiEvent.StrokeMove -> strokeTo(event.row, event.col)
            CraftingUiEvent.StrokeEnd -> strokeEnd()
            CraftingUiEvent.Undo -> step(from = undo, to = redo)
            CraftingUiEvent.Redo -> step(from = redo, to = undo)
            CraftingUiEvent.Clear -> edit { s -> s.copy(cells = PuzzleEditor.empty(s.size), origin = PuzzleOrigin.HAND, isAiColored = false) }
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
            CraftingUiEvent.OpenPublish -> openPublish()
            CraftingUiEvent.DismissPublish -> dismissPublish()
            CraftingUiEvent.Publish -> publish()
            CraftingUiEvent.EmailVerified -> {
                _uiState.update { s -> s.publish?.let { s.copy(publish = PublishSheet()) } ?: s }
                publish()
            }
            CraftingUiEvent.DismissEmailVerification -> _uiState.update { s ->
                s.publish?.let { s.copy(publish = it.copy(needsEmailVerification = false)) } ?: s
            }
            CraftingUiEvent.RefreshAi -> refreshAi()
            CraftingUiEvent.OpenAiPrompt -> if (_uiState.value.ai.canWatchAdToDraw || gate(AiFeature.Generate, event)) updateAi { it.copy(isPromptOpen = true, error = null) }
            CraftingUiEvent.DismissAiPrompt -> if (!_uiState.value.ai.isRunning) updateAi { it.copy(isPromptOpen = false, error = null) }
            is CraftingUiEvent.SetAiPrompt -> updateAi { it.copy(prompt = event.prompt.take(GenerateAiPuzzle.PROMPT_MAX)) }
            CraftingUiEvent.GenerateFromPrompt -> generate()
            CraftingUiEvent.StartPhoto -> if (gate(AiFeature.Photo, event)) updateAi { it.copy(pickPhoto = true, error = null) }
            CraftingUiEvent.PhotoPickerShown -> updateAi { it.copy(pickPhoto = false) }
            is CraftingUiEvent.PhotoReady -> photo(event.pixelsBase64, event.side)
            CraftingUiEvent.Colorize -> colorize()
            CraftingUiEvent.ToggleGuessCells -> _uiState.update { it.copy(showsGuessCells = !it.showsGuessCells) }
            CraftingUiEvent.AskAiHint -> hint()
            CraftingUiEvent.CancelAi -> {
                aiJob?.cancel()
                updateAi { it.copy(running = null, step = null) }
            }
            CraftingUiEvent.AiNoticeShown -> updateAi { it.copy(notice = null) }
            CraftingUiEvent.AiErrorShown -> updateAi { it.copy(error = null) }
        }
    }

    // ---- AI (D§5) ----

    /** The first change on a new board was reported; continuing a saved draft isn't a new drawing. */
    private var isStartReported = false

    private fun updateAi(change: (CraftingAiState) -> CraftingAiState) = _uiState.update { it.copy(ai = change(it.ai)) }

    private fun refreshAi() {
        quotaJob?.cancel()
        quotaJob = viewModelScope.launch {
            // The store says Pro at once, our server only when its message arrives: ask until they agree.
            // A check that didn't get through is repeated too, or the old number would stay on screen.
            for (wait in QUOTA_RETRIES_MS) {
                when (val r = fetchQuota()) {
                    is Resource.Error -> if (r.error.code !in QUOTA_RETRY_ERRORS) return@launch
                    else -> if (r.data?.isPro == true || !_uiState.value.isPro) return@launch
                }
                delay(wait)
            }
        }
    }

    private var quotaJob: Job? = null

    /** True when the server knows this player as Pro. */
    private suspend fun loadQuota(): Boolean = (fetchQuota() as? Resource.Success)?.data?.isPro == true

    private suspend fun fetchQuota(): Resource<AiQuota> {
        val result = getAiQuota()
        val quota = (result as? Resource.Success)?.data
        if (quota != null) updateAi { it.copy(quota = quota, isAdReady = watchRewardedAd.isAvailable) }
        return result
    }

    /**
     * True when [feature] may run now. Out of it (or not in the plan): free players see the paywall,
     * since Pro raises every AI limit; Pro players get the daily-limit message. Pro on the phone but not on
     * the server yet: asks the server once more and then runs [event] again.
     */
    private fun gate(feature: AiFeature, event: CraftingUiEvent): Boolean {
        val s = _uiState.value
        if (!s.ai.isAvailable || s.ai.isRunning || s.ai.isWatchingAd) return false
        if (s.ai.remaining(feature) > 0) return true
        if (!s.isPro) _uiState.update { it.copy(showPaywall = true) }
        else if (s.ai.quota?.isPro == false) viewModelScope.launch {
            if (loadQuota() && _uiState.value.ai.remaining(feature) > 0) onEvent(event)
            else updateAi { it.copy(error = ErrorCode.PRO_PENDING) }
        }
        else updateAi { it.copy(error = ErrorCode.DAILY_LIMIT_REACHED) }
        return false
    }

    private fun startAi(feature: AiFeature, step: AiStep, block: suspend () -> Unit) {
        strokeEnd()
        aiJob?.cancel()
        updateAi { it.copy(running = feature, step = step, attempt = 0, maxAttempts = null, error = null, notice = null) }
        aiJob = viewModelScope.launch {
            try {
                block()
            } finally {
                updateAi { it.copy(running = null, step = null) }
            }
        }
    }

    /** A refused or failed request: paywall for plan limits on a free account, else the message. */
    private fun aiFailed(code: ErrorCode) {
        val upsell = !_uiState.value.isPro && (code == ErrorCode.PREMIUM_REQUIRED || code == ErrorCode.DAILY_LIMIT_REACHED)
        if (upsell) _uiState.update { it.copy(showPaywall = true) } else updateAi { it.copy(error = code) }
        if (code == ErrorCode.AI_DISABLED) updateAi { it.copy(quota = it.quota?.copy(enabled = false), isPromptOpen = false) }
        refreshAi()
    }

    private fun aiColors(): Int = if (_uiState.value.isColored) AI_COLORS else 2

    private fun generate() {
        val s = _uiState.value
        if (!s.ai.canGenerate) return
        if (s.ai.canWatchAdToDraw) return watchAdToDraw()
        if (!gate(AiFeature.Generate, CraftingUiEvent.GenerateFromPrompt)) return
        val size = s.size
        // The sheet closes at once: the board shows the progress, and the rest of the page stays usable.
        updateAi { it.copy(isPromptOpen = false) }
        val startedOn = drawingNumber
        startAi(AiFeature.Generate, AiStep.Sending) {
            generateAiPuzzle(s.ai.prompt, size, aiColors()).collect { p ->
                when (p) {
                    is AiGenerateProgress.Attempt -> updateAi { it.copy(step = AiStep.Generating, attempt = p.attempt, maxAttempts = p.maxAttempts) }
                    is AiGenerateProgress.Retry -> updateAi { it.copy(step = AiStep.Retrying, attempt = p.attempt) }
                    AiGenerateProgress.Validating -> updateAi { it.copy(step = AiStep.Checking) }
                    is AiGenerateProgress.Done -> {
                        track(AnalyticsEvent.AiUsed(AiFeature.Generate))
                        loadBoard(p.board, title = p.board.title.takeUnless { p.board.isFallback }, newOrigin = PuzzleOrigin.AI, startedOn = startedOn)
                        updateAi { it.copy(notice = if (p.board.isFallback) AiNotice.TemplateUsed else AiNotice.Applied) }
                        refreshAi()
                    }
                    is AiGenerateProgress.Failed -> aiFailed(p.error.code)
                }
            }
        }
    }

    /** An ad for one more drawing (D§11), then the drawing itself, so the prompt isn't sent twice by hand. */
    private fun watchAdToDraw() {
        updateAi { it.copy(isWatchingAd = true, error = null) }
        viewModelScope.launch {
            val ad = watchRewardedAd(AdRewardKind.DRAWING)
            loadQuota()
            updateAi { it.copy(isWatchingAd = false) }
            when {
                ad is Resource.Error -> updateAi { it.copy(error = ad.error.code) }
                _uiState.value.ai.remaining(AiFeature.Generate) > 0 -> generate()
                (ad as? Resource.Success)?.data?.status == AdRewardStatus.AT_CAP -> updateAi { it.copy(error = ErrorCode.DAILY_LIMIT_REACHED) }
                // The drawing is there, only the new number couldn't load.
                else -> updateAi { it.copy(error = ErrorCode.NETWORK) }
            }
        }
    }

    private fun photo(pixelsBase64: String, side: Int) {
        if (!gate(AiFeature.Photo, CraftingUiEvent.PhotoReady(pixelsBase64, side))) return
        val size = _uiState.value.size
        val startedOn = drawingNumber
        startAi(AiFeature.Photo, AiStep.Checking) {
            when (val r = photoToPuzzle(pixelsBase64, side, size, PHOTO_COLORS)) {
                is Resource.Success -> {
                    track(AnalyticsEvent.AiUsed(AiFeature.Photo))
                    loadBoard(r.data!!, title = null, newOrigin = PuzzleOrigin.PHOTO, startedOn = startedOn)
                    updateAi { it.copy(notice = AiNotice.Applied) }
                    refreshAi()
                }
                is Resource.Error -> aiFailed(r.error.code)
                is Resource.Loading -> Unit
            }
        }
    }

    private fun colorize() {
        val s = _uiState.value
        if (!s.canColorize || !gate(AiFeature.Colorize, CraftingUiEvent.Colorize)) return
        val startedOn = drawingNumber
        startAi(AiFeature.Colorize, AiStep.Generating) {
            when (val r = colorizeDrawing(s.cells, COLORIZE_COLORS, s.title.ifBlank { s.ai.prompt })) {
                is Resource.Success -> {
                    track(AnalyticsEvent.AiUsed(AiFeature.Colorize))
                    // New colours for a drawing that is no longer open have nowhere to go.
                    if (startedOn == drawingNumber) {
                        loadBoard(r.data!!, title = null, startedOn = startedOn)
                        updateAi { it.copy(notice = AiNotice.Applied) }
                    }
                    refreshAi()
                }
                is Resource.Error -> aiFailed(r.error.code)
                is Resource.Loading -> Unit
            }
        }
    }

    private fun hint() {
        val s = _uiState.value
        if (!s.canAskAiHint || !gate(AiFeature.Hint, CraftingUiEvent.AskAiHint)) return
        val cells = s.cells
        startAi(AiFeature.Hint, AiStep.Checking) {
            when (val r = suggestDrawingFix(cells)) {
                is Resource.Success -> {
                    track(AnalyticsEvent.AiUsed(AiFeature.Hint))
                    val hint = r.data!!
                    if (hint.alreadySolvable || hint.changes.isEmpty()) {
                        updateAi { it.copy(notice = AiNotice.AlreadySolvable) }
                    } else if (_uiState.value.cells == cells) {
                        val size = _uiState.value.size
                        val fixed = cells.map { it.toMutableList() }
                        hint.changes.forEach { ch -> if (ch.row in 0 until size && ch.col in 0 until size) fixed[ch.row][ch.col] = ch.to }
                        edit { snap -> snap.copy(cells = fixed) }
                        updateAi { ai -> ai.copy(notice = AiNotice.Applied, changedCells = hint.changes.map { it.row * size + it.col }.toSet()) }
                    }
                    refreshAi()
                }
                is Resource.Error -> aiFailed(r.error.code)
                is Resource.Loading -> Unit
            }
        }
    }

    /**
     * Puts an AI board on the editor as one undoable step; a generated title fills an empty title.
     * [newOrigin] is set for a new picture; null means the same drawing in AI colours.
     */
    /**
     * Shows [board]. When another drawing was opened since [startedOn], that one is saved and the new
     * picture opens as its own.
     */
    private fun loadBoard(board: AiBoard, title: String?, newOrigin: PuzzleOrigin? = null, startedOn: Int) {
        if (startedOn != drawingNumber) open(null)
        val isNewPicture = newOrigin != null
        val size = board.cells.size
        if (size == 0 || board.cells.any { it.size != size }) {
            updateAi { it.copy(error = ErrorCode.AI_FAILED) }
            return
        }
        if (isNewPicture && _uiState.value.draftId != null && _uiState.value.canSave) save()
        edit { Snapshot(size, board.palette, board.cells, origin = newOrigin ?: it.origin, isAiColored = !isNewPicture) }
        if (isNewPicture) leaveSavedDraft()
        _uiState.update {
            it.copy(
                title = if (it.title.isBlank() && !title.isNullOrBlank()) title.take(TITLE_MAX) else it.title,
                ai = it.ai.copy(changedCells = emptySet()),
            )
        }
    }

    /** A new picture over a saved draft becomes its own draft; the saved one stays as it was. */
    private fun leaveSavedDraft() {
        if (_uiState.value.draftId == null) return
        savedStateHandle[OPEN_DRAFT_KEY] = null
        _uiState.update { it.copy(draftId = null, title = "", description = "", lastSavedAt = null) }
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
                    track(AnalyticsEvent.DrawingPublished(draft.origin ?: PuzzleOrigin.HAND, draft.size))
                    // The board lives on the server now; the local draft would only duplicate it.
                    s.draftId?.let(drafts::delete)
                    savedStateHandle[OPEN_DRAFT_KEY] = null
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

    /** Counts the drawings opened, so an AI answer finds out that its drawing is no longer on the board. */
    private var drawingNumber = 0

    private fun open(draftId: String?) {
        if (draftId != null && draftId == _uiState.value.draftId) return
        drawingNumber++
        val current = _uiState.value
        if (current.canSave) save()
        val draft = draftId?.let(drafts::get)
        savedStateHandle[OPEN_DRAFT_KEY] = draft?.id
        isStartReported = draft != null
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
                origin = if (draft == null) PuzzleOrigin.HAND else draft.origin,
                isAiColored = draft?.isAiColored ?: false,
                drafts = it.drafts,
                check = null,
                // A running request keeps its progress and Cancel button; what it draws becomes its own draft.
                ai = it.ai.copy(prompt = "", isPromptOpen = false, pickPhoto = false, error = null, notice = null, changedCells = emptySet()),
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
            else s.copy(palette = PuzzleEditor.MONO_PALETTE, cells = PuzzleEditor.toMono(s.cells), isAiColored = false)
        }
        _uiState.update { it.copy(selectedColor = it.selectedColor.coerceIn(1, it.palette.size - 1)) }
    }

    private fun addColor(hex: String) {
        val state = _uiState.value
        val color = PuzzleEditor.normalizedColor(hex) ?: return
        val existing = state.palette.indexOf(color)
        if (existing < 1) {
            if (!state.canAddColor) return
            edit { s -> s.copy(palette = s.palette + color) }
        }
        onEvent(CraftingUiEvent.SelectColor(if (existing > 0) existing else _uiState.value.palette.lastIndex))
    }

    private fun removeSelectedColor() {
        val state = _uiState.value
        if (!state.canRemoveColor) return
        edit { s ->
            val (cells, palette) = PuzzleEditor.removeColor(s.cells, s.palette, state.selectedColor)
            s.copy(cells = cells, palette = palette)
        }
    }

    private fun strokeStart(r: Int, c: Int) {
        val state = _uiState.value
        if (r !in 0 until state.size || c !in 0 until state.size) return
        strokeBase = snapshot()
        strokeCell = BoardCell(r, c)
        if (state.ai.changedCells.isNotEmpty()) _uiState.update { it.copy(ai = it.ai.copy(changedCells = emptySet())) }
        when (state.tool) {
            EditorTool.Fill -> {
                apply(PuzzleEditor.fill(state.cells, r, c, state.selectedColor, state.mirror))
                strokeValue = -1 // a fill doesn't continue on move
            }
            EditorTool.Row, EditorTool.Column -> {
                val line = if (state.tool == EditorTool.Row) state.cells[r] else state.cells.map { it[c] }
                strokeValue = if (line.all { it == state.selectedColor }) 0 else state.selectedColor
                strokeMove(r, c)
            }
            EditorTool.Eraser -> { strokeValue = 0; strokeMove(r, c) }
            EditorTool.Pen -> {
                strokeValue = if (state.cells[r][c] == state.selectedColor) 0 else state.selectedColor
                strokeMove(r, c)
            }
        }
    }

    /** A fast finger skips cells between two touch samples; the ones on its way are drawn too. */
    private fun strokeTo(r: Int, c: Int) {
        val to = BoardCell(r, c)
        for (cell in BoardViewport.cellsAlong(strokeCell, to)) strokeMove(cell.row, cell.col)
        strokeCell = to
    }

    private fun strokeMove(r: Int, c: Int) {
        if (strokeBase == null || strokeValue < 0) return
        val state = _uiState.value
        apply(
            when (state.tool) {
                EditorTool.Row, EditorTool.Column ->
                    PuzzleEditor.paintLine(state.cells, r, c, isRow = state.tool == EditorTool.Row, strokeValue, state.mirror)
                else -> PuzzleEditor.paint(state.cells, r, c, strokeValue, state.mirror)
            },
        )
    }

    private fun strokeEnd() {
        val base = strokeBase ?: return
        strokeBase = null
        if (base == snapshot()) return
        push(base)
        // Rubbed out completely: whatever comes next is drawn by hand.
        if (_uiState.value.filledCount == 0) _uiState.update { it.copy(origin = PuzzleOrigin.HAND, isAiColored = false) }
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
        // Changing the size or the colours of an empty board isn't drawing yet.
        if (!isStartReported && _uiState.value.filledCount > 0) {
            isStartReported = true
            track(AnalyticsEvent.DrawingStarted)
        }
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
        _uiState.update { it.copy(cells = cells, isDirty = true) }
        scheduleCheck()
    }

    private fun restore(s: Snapshot) {
        _uiState.update {
            it.copy(
                ai = it.ai.copy(changedCells = emptySet()),
                size = s.size,
                palette = s.palette,
                paletteArgb = argb(s.palette),
                cells = s.cells,
                origin = s.origin,
                isAiColored = s.isAiColored,
                selectedColor = it.selectedColor.coerceIn(1, s.palette.size - 1),
                isDirty = true,
                check = it.check.takeIf { _ -> s.size == it.size }, // its cells belong to the old size
            )
        }
        scheduleCheck()
    }

    private fun snapshot(): Snapshot = _uiState.value.let { Snapshot(it.size, it.palette, it.cells, it.origin, it.isAiColored) }

    private fun openPublish() {
        if (_uiState.value.isChecking) {
            // Tapped right after a change: the board as it is now decides.
            scheduleCheck(immediate = true)
            viewModelScope.launch {
                checkJob?.join()
                if (!_uiState.value.isChecking) openPublish()
            }
            return
        }
        _uiState.update {
            if (it.canPublish && it.publish == null) it.copy(publish = PublishSheet(), isSignedIn = signedIn()) else it
        }
    }

    /** Waits for a pause in the drawing, so the message doesn't change with every cell. */
    private fun scheduleCheck(immediate: Boolean = false) {
        checkJob?.cancel()
        val cells = _uiState.value.cells
        _uiState.update { it.copy(isChecking = true) }
        checkJob = viewModelScope.launch {
            if (!immediate && cells.any { row -> row.any { it > 0 } }) delay(CHECK_DEBOUNCE_MS)
            val result = withContext(checkDispatcher) { PuzzleEditor.check(cells) }
            _uiState.update { if (it.cells == cells) it.copy(check = result, isChecking = false) else it }
        }
    }

    private fun save() {
        strokeEnd()
        val s = _uiState.value
        if (s.filledCount == 0) return
        val now = time.nowMillis()
        val draft = currentDraft(s, now)
        drafts.save(draft)
        savedStateHandle[OPEN_DRAFT_KEY] = draft.id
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
        origin = s.origin,
        isAiColored = s.isAiColored,
    )

    private fun delete(id: String) {
        drafts.delete(id)
        if (id == savedStateHandle.get<String>(OPEN_DRAFT_KEY)) savedStateHandle[OPEN_DRAFT_KEY] = null
        if (id == _uiState.value.draftId) _uiState.update { it.copy(draftId = null, isDirty = true, lastSavedAt = null) }
    }

    private fun item(d: CraftDraft) = CraftDraftItem(
        id = d.id, title = d.title, size = d.size, isColored = d.isColored, filledCount = d.filledCount,
        updatedAt = d.updatedAt, cells = d.cells, paletteArgb = argb(d.palette),
    )

    private fun argb(palette: List<String>): List<Long> = palette.map { it.hexToArgb() ?: 0xFF000000 }

    internal companion object {
        const val OPEN_DRAFT_KEY = "openDraftId"
        const val TITLE_MAX = 60
        const val DESCRIPTION_MAX = 280
        const val HISTORY_MAX = 100
        const val CHECK_DEBOUNCE_MS = 1_000L
        /** Palette size (background + 4 colours) for AI boards in colour mode. */
        const val AI_COLORS = 5
        /** A photo becomes its five main colours on the colour behind the subject. */
        const val PHOTO_COLORS = 6
        /** Colorize gives every part of the drawing its own colour (6 is the most the server takes). */
        const val COLORIZE_COLORS = 6
        val QUOTA_RETRY_ERRORS = setOf(ErrorCode.NETWORK, ErrorCode.RATE_LIMITED, ErrorCode.SERVER)
        val QUOTA_RETRIES_MS = listOf(1_500L, 3_000L, 5_000L, 10_000L, 20_000L, 30_000L)

    }
}
