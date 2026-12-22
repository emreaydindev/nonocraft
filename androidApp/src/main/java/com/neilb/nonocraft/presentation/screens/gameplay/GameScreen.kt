package com.neilb.nonocraft.presentation.screens.gameplay

import com.neilb.nonocraft.domain.model.PictureNames
import com.neilb.nonocraft.presentation.model.GuessResult
import com.neilb.nonocraft.presentation.model.unnamedTitle
import com.neilb.nonocraft.presentation.text.appLanguage
import com.neilb.nonocraft.presentation.text.text
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.HeartBroken
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.ui.graphics.vector.ImageVector
import com.neilb.nonocraft.presentation.model.toShareContent
import com.neilb.nonocraft.presentation.share.ShareChoiceDialog
import com.neilb.nonocraft.presentation.screens.gameplay.components.countdownSpeech
import com.neilb.nonocraft.presentation.screens.gameplay.components.SecondaryButton
import com.neilb.nonocraft.presentation.screens.gameplay.components.PrimaryButton
import com.neilb.nonocraft.presentation.screens.gameplay.components.DialogTitle
import com.neilb.nonocraft.presentation.screens.gameplay.components.GameDialogCard
import androidx.compose.ui.platform.LocalConfiguration
import com.neilb.nonocraft.presentation.screens.gameplay.components.rememberBoardSpeech
import com.neilb.nonocraft.presentation.screens.gameplay.components.rememberColorPatternSetting
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.audio.LocalAppAudio
import com.neilb.nonocraft.presentation.accessibility.rememberReduceMotion
import com.neilb.nonocraft.presentation.screens.gameplay.components.CelebrationStars
import com.neilb.nonocraft.presentation.screens.gameplay.components.ConfettiLayer
import com.neilb.nonocraft.presentation.screens.gameplay.components.WinPictureReveal
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.presentation.screens.premium.PremiumUiEvent
import com.neilb.nonocraft.presentation.screens.premium.PremiumViewModel
import com.neilb.nonocraft.presentation.text.toMessage
import org.koin.androidx.compose.koinViewModel
import com.neilb.nonocraft.presentation.text.ErrorContext
import com.neilb.nonocraft.presentation.text.message
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import kotlinx.coroutines.delay
import com.neilb.nonocraft.presentation.screens.gameplay.components.BoardCellActions
import com.neilb.nonocraft.presentation.screens.gameplay.components.BoardSpeech
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import com.neilb.nonocraft.presentation.theme.LocalAppPreferences
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.presentation.screens.gameplay.components.AnalogStick
import com.neilb.nonocraft.presentation.screens.gameplay.components.GameActionButtons
import com.neilb.nonocraft.presentation.screens.gameplay.components.GameBoardLayout
import com.neilb.nonocraft.presentation.screens.gameplay.components.GameGridArea
import com.neilb.nonocraft.presentation.screens.gameplay.components.ToolPaletteBar
import com.neilb.nonocraft.presentation.screens.gameplay.components.HeartsRow
import com.neilb.nonocraft.presentation.screens.gameplay.components.NoCrystalsSheet
import com.neilb.nonocraft.presentation.screens.gameplay.components.OutOfHintsSheet
import com.neilb.nonocraft.presentation.screens.gameplay.components.ReviveCard
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.presentation.screens.gameplay.components.toColor
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.PurpleAccent
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import kotlin.math.max
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import com.neilb.nonocraft.presentation.adaptive.pxToDp
import com.neilb.nonocraft.presentation.adaptive.rememberTableTopPosture

/** Errors from a rewarded ad, shown inside the sheet that started it. */
private val AD_ERRORS = setOf(
    ErrorCode.AD_NOT_READY, ErrorCode.AD_NOT_COMPLETED, ErrorCode.AD_NOT_VERIFIED, ErrorCode.AD_DAILY_CAP,
    ErrorCode.UNAUTHORIZED, ErrorCode.NETWORK, ErrorCode.AD_REQUIRED,
)

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit = {},
    onPlayRandom: () -> Unit = {},
    onPlayNext: (gameId: String, mode: GameMode) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val resources = context.resources
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The timer only counts while the game is on top and the app in the foreground; leaving saves the draft.
    val music = LocalAppAudio.current
    // It also waits while the player types a guess.
    var isGuessing by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(viewModel, isGuessing) {
        viewModel.setScreenActive(!isGuessing)
        onPauseOrDispose { viewModel.setScreenActive(false) }
    }
    LifecycleResumeEffect(viewModel) {
        music?.setInPuzzle(true)
        onPauseOrDispose { music?.setInPuzzle(false) }
    }
    // The out-of-hints sheet stays open while its ad or a hint pack runs (their errors show inside it).
    var showHintsSheet by remember { mutableStateOf(false) }
    LaunchedEffect(state.actionError) { if (state.actionError == ErrorCode.NO_HINTS) showHintsSheet = true }
    val adErrorText = state.actionError?.takeIf { it in AD_ERRORS }?.toMessage(context)
    val haptic = LocalHapticFeedback.current
    val audio = LocalAppAudio.current
    val celebrate = !rememberReduceMotion()

    var announcement by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        viewModel.event.collect { event ->
            when (event) {
                // A mistake: a heavy buzz.
                is GameEvent.TriggerErrorHaptic -> haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                // A fill, a cross or a cursor step: a light tick.
                is GameEvent.TriggerTickHaptic -> haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                is GameEvent.TriggerSuccessHaptic -> haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                is GameEvent.PlaySound -> audio?.play(event.effect)
                // GameContent draws the flash; the win dialog runs the celebration.
                is GameEvent.MistakeFlash, is GameEvent.PlayVictoryAnimation -> Unit
                is GameEvent.Revived -> {
                    val lives = viewModel.state.value.currentLives
                    announcement = resources.getQuantityString(R.plurals.revive_announce, lives, lives)
                }
                is GameEvent.HintRevealed -> {
                    announcement = resources.getString(
                        if (event.value > 0) R.string.hint_announce_fill else R.string.hint_announce_cross,
                        event.row + 1, event.col + 1,
                    )
                }
                is GameEvent.AdRewarded -> {
                    // The hint is in hand: the out-of-hints sheet has done its job.
                    if (event.kind == AdRewardKind.HINT) showHintsSheet = false
                    announcement = resources.getString(
                        when {
                            event.atCap -> R.string.ad_reward_at_cap
                            event.kind == AdRewardKind.HINT -> R.string.ad_reward_hint
                            else -> R.string.ad_reward_crystal
                        }
                    )
                }
                // iOS asks for App Tracking Transparency here; Android has no such prompt.
                is GameEvent.FirstWinDismissed -> Unit
                is GameEvent.Rated -> {
                    announcement = resources.getQuantityString(R.plurals.rating_a11y, event.rating, event.rating)
                }
            }
        }
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    // TalkBack hears a lost heart, a revive, a hint and the rating as they happen.
    var previousLives by remember { mutableIntStateOf(-1) }
    LaunchedEffect(state.currentLives, state.isLoading) {
        // A restored draft arrives with its hearts already lost: nothing to announce.
        if (state.isLoading) {
            previousLives = -1
            return@LaunchedEffect
        }
        if (previousLives > state.currentLives && state.currentLives > 0 && state.mode != GameMode.HARDCORE) {
            announcement = resources.getQuantityString(R.plurals.game_wrong_move, state.currentLives, state.currentLives)
        }
        previousLives = state.currentLives
    }
    // Cleared after it is spoken so it does not linger as a stop at the top of the screen.
    LaunchedEffect(announcement) {
        if (announcement.isNotEmpty()) {
            delay(4000)
            announcement = ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .navigationBarsPadding()
            .onPreviewKeyEvent { handleGameKey(it, state, viewModel) }
    ) {
        GridBackground()

        // Keyboard focus sits on this hidden node so the screen keeps getting key events; on the root it
        // would make TalkBack read the clues, hearts and stick as one stop.
        Box(
            Modifier
                .size(1.dp)
                .clearAndSetSemantics { }
                .focusRequester(focusRequester)
                .focusable()
        )

        Box(
            Modifier
                .size(1.dp)
                .semantics {
                    liveRegion = LiveRegionMode.Assertive
                    if (announcement.isNotEmpty()) contentDescription = announcement
                }
        )

        if (state.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = NeonCyan
            )
        } else if (state.phase == GamePhase.ERROR) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = (state.error ?: ErrorCode.UNKNOWN).message(ErrorContext.GAME),
                    color = DangerRed,
                    fontFamily = AppFont,
                    textAlign = TextAlign.Center
                )
                if (state.error == ErrorCode.PREMIUM_REQUIRED) {
                    // A past daily (D§7): the paywall, then Retry once Pro is active.
                    Button(
                        onClick = onNavigateToPremium,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = BackgroundDark),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.game_get_pro), fontFamily = AppFont, fontWeight = FontWeight.Bold) }
                }
                Button(
                    onClick = { viewModel.retry() },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = BackgroundDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.game_retry), fontFamily = AppFont, fontWeight = FontWeight.Bold) }
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = TextPrimary)
                }
            }
        } else if (state.phase == GamePhase.NO_CRYSTALS) {
            IconButton(onClick = onNavigateBack, modifier = Modifier.safeContentPadding().padding(8.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = TextPrimary)
            }
            NoCrystalsSheet(
                secondsLeft = state.crystalRefillSecondsLeft,
                adsAvailable = state.adsAvailable,
                isAdRunning = state.adInProgress == AdRewardKind.CRYSTAL,
                errorText = adErrorText,
                onWatchAd = { viewModel.dismissActionError(); viewModel.watchAdForCrystal() },
                onGoPro = onNavigateToPremium,
                onPlayRandom = onPlayRandom,
                onDismiss = onNavigateBack
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeContentPadding()
            ) {
                GameTopBar(
                    title = gameTitle(state),
                    timeLimitSeconds = state.puzzle?.timeLimitSeconds,
                    timeElapsed = state.timeElapsed,
                    onBackClick = onNavigateBack
                )

                HeartsRow(
                    current = state.currentLives,
                    total = state.heartsShown,
                    isHardcore = state.mode == GameMode.HARDCORE,
                    isOffline = state.showsOfflineBadge
                )

                if (state.canGuess) {
                    GuessChip(state.guess, onClick = { isGuessing = true }, modifier = Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 20.dp))
                }

                GameContent(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }

        if (state.phase == GamePhase.OUT_OF_HEARTS) {
            ReviveCard(
                needsAd = state.reviveNeedsAd,
                isBusy = state.isReviveBusy,
                showsCrystalCost = !state.isPro && !state.isOffline,
                adsAvailable = state.adsAvailable,
                isAdRunning = state.adInProgress == AdRewardKind.REVIVE,
                errorText = adErrorText,
                onRevive = { viewModel.dismissActionError(); viewModel.revive() },
                onGiveUp = { viewModel.declineRevive() }
            )
        }

        if (showHintsSheet) {
            val premium: PremiumViewModel = koinViewModel()
            val premiumState by premium.state.collectAsStateWithLifecycle()
            LaunchedEffect(premium) {
                premium.uiEvent.collect { event ->
                    announcement = when (event) {
                        is PremiumUiEvent.PurchaseSuccess -> {
                            val n = event.kind?.hints ?: 0
                            showHintsSheet = false
                            viewModel.dismissActionError()
                            if (n > 0) resources.getQuantityString(R.plurals.hints_purchased, n, n) else resources.getString(R.string.premium_welcome)
                        }
                        PremiumUiEvent.PurchasePending -> resources.getString(R.string.premium_pending)
                        PremiumUiEvent.PurchaseCancelled -> resources.getString(R.string.premium_cancelled)
                        is PremiumUiEvent.RestoreFinished -> ""
                        is PremiumUiEvent.Failed -> event.code.toMessage(context)
                    }
                }
            }
            OutOfHintsSheet(
                adsAvailable = state.adsAvailable,
                isAdRunning = state.adInProgress == AdRewardKind.HINT,
                errorText = adErrorText,
                hintPacks = premiumState.hintPacks,
                isPurchasing = premiumState.isProcessing,
                onWatchAd = { viewModel.watchAdForHint() },
                onBuyPack = { premium.purchase(it) },
                onGoPro = {
                    showHintsSheet = false
                    viewModel.dismissActionError()
                    onNavigateToPremium()
                },
                onDismiss = {
                    showHintsSheet = false
                    viewModel.dismissActionError()
                }
            )
        } else if (state.actionError != null && state.actionError != ErrorCode.NO_HINTS && state.phase == GamePhase.PLAYING) {
            val code = state.actionError!!
            val text = if (code == ErrorCode.HINTS_NOT_ALLOWED) stringResource(R.string.hints_not_allowed) else code.message(ErrorContext.GAME)
            LaunchedEffect(code) {
                announcement = text
                delay(3000)
                viewModel.dismissActionError()
            }
            Text(
                text = text,
                color = TextPrimary,
                fontFamily = AppFont,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeContentPadding()
                    .padding(top = 72.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceDark)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clearAndSetSemantics { }
            )
        }

        if (isGuessing && state.canGuess) {
            GuessDialog(state.guess, onSave = { viewModel.setGuess(it); isGuessing = false }, onDismiss = { isGuessing = false })
        }

        val result = state.result
        if (state.isVictory && result != null) {
            WinCard(
                state = state,
                result = result,
                celebrate = celebrate,
                onLeave = { next ->
                    // May show an interstitial (D§11) before leaving.
                    viewModel.onWinDismissed()
                    if (next != null) onPlayNext(next, state.mode) else onNavigateBack()
                },
                onPlayAgain = { viewModel.playAgain() },
            )
        }

        if (state.isGameOver) GameOverCard(state = state, onRetry = { viewModel.retry() }, onBack = onNavigateBack)
    }
}

@Composable
private fun WinCard(
    state: GameUiState,
    result: GameResult,
    celebrate: Boolean,
    onLeave: (nextLevelId: String?) -> Unit,
    onPlayAgain: () -> Unit,
) {
    val resources = LocalContext.current.resources
    var isSharing by remember { mutableStateOf(false) }
    val share = remember(state.puzzle) { state.puzzle?.toShareContent() }
    if (isSharing && share != null) ShareChoiceDialog(content = share, onDismiss = { isSharing = false })

    val title = stringResource(R.string.game_congrats)
    GameDialogCard(title = title, accent = NeonCyan, foreground = { ConfettiLayer(animate = celebrate) }) {
        DialogTitle(title, NeonCyan)
        state.puzzle?.let { puzzle ->
            WinPictureReveal(grid = puzzle.grid, paletteHex = puzzle.paletteHex, animate = celebrate, side = 176.dp)
            revealText(state)?.let { reveal ->
                Text(reveal, color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, textAlign = TextAlign.Center)
            }
        }
        CelebrationStars(rating = result.rating, animate = celebrate)
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            val spokenTime = stringResource(R.string.win_time_a11y, countdownSpeech(resources, state.timeElapsed))
            WinStat(Icons.Rounded.Schedule, formatTime(state.timeElapsed), spokenTime)
            val mistakes = if (state.mistakes == 0) stringResource(R.string.win_no_mistakes)
            else pluralStringResource(R.plurals.win_mistakes, state.mistakes, state.mistakes)
            WinStat(if (state.mistakes == 0) Icons.Rounded.Check else Icons.Rounded.Close, mistakes, mistakes)
        }
        val note = when {
            state.isQueued -> stringResource(R.string.win_queued)
            state.isOffline -> stringResource(R.string.win_offline)
            result.isConfirmed && result.starsEarned > 0 ->
                pluralStringResource(R.plurals.win_ranking_stars, result.starsEarned, result.starsEarned) +
                    if (result.isNewBest) "  ·  " + stringResource(R.string.win_new_best) else ""
            else -> null
        }
        if (note != null) {
            Text(note, color = GameGold, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center)
        }
        // Finishing a chapter (D§8): the next one opens, and the first time it gives a bonus hint.
        result.completedChapter?.let { chapter ->
            val bonus = if (result.chapterBonusHints > 0) {
                "  ·  " + pluralStringResource(R.plurals.game_chapter_bonus, result.chapterBonusHints, result.chapterBonusHints)
            } else ""
            Text(
                stringResource(R.string.game_chapter_complete, chapter) + bonus,
                color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Spacer(Modifier.height(4.dp))
        val next = state.nextLevelId
        PrimaryButton(stringResource(if (next != null) R.string.game_next_level else R.string.common_continue), NeonCyan) { onLeave(next) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(
                stringResource(if (state.isRandom) R.string.win_new_random else R.string.win_play_again),
                modifier = Modifier.weight(1f), icon = Icons.Rounded.Replay, onClick = onPlayAgain,
            )
            if (share != null) {
                SecondaryButton(stringResource(R.string.win_share), modifier = Modifier.weight(1f), icon = Icons.Rounded.Share) { isSharing = true }
            }
        }
        // A campaign win offers the next level first and home last.
        if (next != null) DialogBackButton { onLeave(null) }
    }
}

@Composable
private fun WinStat(icon: ImageVector, text: String, spoken: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
    ) {
        Icon(icon, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
        Text(text, color = TextSecondary, fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 15.sp)
    }
}

@Composable
private fun GameOverCard(state: GameUiState, onRetry: () -> Unit, onBack: () -> Unit) {
    val title = stringResource(R.string.game_over)
    val subtitle = stringResource(if (state.mode == GameMode.HARDCORE) R.string.game_over_hardcore else R.string.game_over_subtitle)
    GameDialogCard(title = "$title. $subtitle", accent = DangerRed) {
        Icon(Icons.Rounded.HeartBroken, contentDescription = null, tint = DangerRed, modifier = Modifier.size(44.dp))
        DialogTitle(title, DangerRed)
        Text(subtitle, color = TextSecondary, fontFamily = AppFont, fontSize = 16.sp, textAlign = TextAlign.Center)
        if (state.crystalsLost > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Diamond, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                val left = state.crystalsLeft
                Text(
                    if (left != null) pluralStringResource(R.plurals.game_over_crystals_left, left, left) else stringResource(R.string.game_over_crystal_lost),
                    color = NeonCyan, fontFamily = AppFont, fontSize = 15.sp, textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        PrimaryButton(stringResource(R.string.game_try_again), NeonCyan, onClick = onRetry)
        DialogBackButton(onBack)
    }
}

@Composable
private fun DialogBackButton(onClick: () -> Unit) {
    androidx.compose.material3.TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.common_back), color = TextSecondary, fontFamily = AppFont, fontSize = 16.sp)
    }
}

/** What the title bar shows: the level's number or the daily's day, never what the picture is. */
@Composable
private fun gameTitle(state: GameUiState): String {
    val puzzle = state.puzzle ?: return stringResource(R.string.common_loading_ellipsis)
    if (state.isRandom) return stringResource(R.string.game_title_random)
    return puzzle.unnamedTitle()?.text() ?: puzzle.title
}

/** Levels and dailies: what the player thinks the picture is, tapped to say or change it. */
@Composable
private fun GuessChip(guess: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .border(1.dp, BorderDark, CircleShape)
            .background(SurfaceDark)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
        Text(
            if (guess.isBlank()) stringResource(R.string.guess_ask) else stringResource(R.string.guess_yours, guess),
            color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Medium, fontSize = 14.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GuessDialog(guess: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(guess) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text(stringResource(R.string.guess_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.guess_body), color = TextSecondary, fontFamily = AppFont, fontSize = 14.sp)
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(GameViewModel.GUESS_MAX) },
                    placeholder = { Text(stringResource(R.string.guess_hint), color = TextSecondary, fontFamily = AppFont) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave(text) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, cursorColor = NeonCyan,
                        focusedBorderColor = NeonCyan, unfocusedBorderColor = BorderDark,
                    ),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }) {
                Text(stringResource(R.string.guess_save), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel), color = TextSecondary, fontFamily = AppFont) }
        },
    )
}

/** The win dialog's reveal: whether the guess was right and what the picture is; a community post's own title. */
@Composable
private fun revealText(state: GameUiState): String? {
    val answer = state.answer ?: return state.puzzle?.takeIf { it.unnamedTitle() == null }?.title?.takeIf { it.isNotEmpty() }
    val what = PictureNames.phrase(answer, appLanguage())
    return when (state.guessResult) {
        GuessResult.RIGHT -> stringResource(R.string.win_guess_right, what)
        GuessResult.WRONG -> stringResource(R.string.win_guess_wrong, what)
        GuessResult.NONE -> stringResource(R.string.win_reveal, what)
    }
}

/**
 * Board and controls in [GameBoardLayout]. The board is movable content, so switching arrangement on a
 * resize, fold or unfold only rescales it.
 */
@Composable
private fun GameContent(
    state: GameUiState,
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    val cellActions = remember(viewModel) { ViewModelCellActions(viewModel) }
    val colorPatterns = rememberColorPatternSetting()
    // Wrong-move warning: the cell flashes red and fades (the shared model only sends it while the setting is on).
    var flashCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val flashAlpha = remember { Animatable(0f) }
    LaunchedEffect(viewModel) {
        viewModel.event.filterIsInstance<GameEvent.MistakeFlash>().collectLatest { flash ->
            flashCell = flash.row to flash.col
            flashAlpha.snapTo(0.75f)
            delay(200)
            flashAlpha.animateTo(0f, tween(durationMillis = 300))
        }
    }
    // A hint's cell is ringed in gold for a moment, then fades.
    var hintCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val hintAlpha = remember { Animatable(0f) }
    LaunchedEffect(viewModel) {
        viewModel.event.filterIsInstance<GameEvent.HintRevealed>().collectLatest { hint ->
            hintCell = hint.row to hint.col
            hintAlpha.snapTo(1f)
            // A real wait: with animations turned off a tween's delay takes no time and nobody would see it.
            delay(1100)
            hintAlpha.animateTo(0f, tween(durationMillis = 700))
        }
    }
    val board = remember(viewModel) {
        movableContentOf { boardState: GameUiState, boardModifier: Modifier ->
            Box(modifier = boardModifier, contentAlignment = Alignment.Center) {
                val puzzle = boardState.puzzle
                if (puzzle != null) {
                    GameGridArea(
                        puzzle = puzzle,
                        userGrid = boardState.userGrid,
                        rowClues = boardState.rowClues,
                        colClues = boardState.colClues,
                        cursorRow = boardState.cursorRow,
                        cursorCol = boardState.cursorCol,
                        isCursorVisible = boardState.isCursorVisible,
                        onCellClick = { row, col -> viewModel.onCellClicked(row, col) },
                        onStrokeStart = { viewModel.onStrokeStart() },
                        onStrokeEnd = { viewModel.onStrokeEnd() },
                        rowsDone = boardState.rowsDone,
                        colsDone = boardState.colsDone,
                        showsZoomHint = boardState.showsZoomHint,
                        onZoomHintDone = { viewModel.dismissZoomHint() },
                        hintCell = hintCell,
                        hintAlpha = { hintAlpha.value },
                        cellActions = cellActions,
                        showColorPatterns = colorPatterns.isEnabled,
                        neonGlow = LocalAppPreferences.current.neonEffects,
                        flashCell = flashCell,
                        flashAlpha = { flashAlpha.value },
                    )
                }
            }
        }
    }

    GameBoardLayout(
        modifier = modifier,
        board = { boardModifier -> board(state, boardModifier) },
        controls = { isSideBySide -> GameControlsPanel(state = state, viewModel = viewModel, isSideBySide = isSideBySide, showColorPatterns = colorPatterns.isEnabled) }
    )
}

/** Stick, hint and place buttons, then the colour / cross palette. Stacked when beside the board. */
@Composable
private fun GameControlsPanel(
    state: GameUiState,
    viewModel: GameViewModel,
    isSideBySide: Boolean,
    showColorPatterns: Boolean
) {
    val activeColor = state.puzzle?.paletteHex?.getOrNull(state.selectedColorIndex - 1)?.toColor() ?: NeonCyan
    val boardSpeech = rememberBoardSpeech()
    val locale = LocalConfiguration.current.locales[0]
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = if (isSideBySide) Arrangement.SpaceEvenly else Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val palette = state.puzzle?.paletteHex.orEmpty()
            AnalogStick(
                onMove = { dRow, dCol -> viewModel.moveCursor(dRow, dCol) },
                onFocusChange = { isFocused -> viewModel.setAnalogFocus(isFocused) },
                cursorDescription = boardSpeech.cellPosition(state.cursorRow, state.cursorCol) + ", " +
                    boardSpeech.cellState(state.userGrid.getOrNull(state.cursorRow)?.getOrNull(state.cursorCol) ?: 0, palette)
            )

            GameActionButtons(
                onPlacePressed = { isPressed -> viewModel.setPlacePressed(isPressed) },
                onHintAction = { viewModel.useHint() },
                hintCount = when {
                    !state.hintsAllowed -> null
                    state.unlimitedHints -> "∞"
                    else -> state.hintsRemaining.toString()
                },
                hintLabel = when {
                    !state.hintsAllowed -> stringResource(R.string.game_hints_off_a11y)
                    state.unlimitedHints -> stringResource(R.string.game_hint_unlimited_a11y)
                    else -> pluralStringResource(R.plurals.game_hints_left_a11y, state.hintsRemaining, state.hintsRemaining)
                },
                isHintEnabled = state.hintsAllowed && !state.isHintBusy,
                selectedColor = activeColor,
                isCrossMode = state.isCrossMode
            )
        }

        val palette = state.puzzle?.paletteHex.orEmpty()
        ToolPaletteBar(
            paletteColors = palette.map { it.toColor() },
            usedColors = state.usedColors,
            showColorPatterns = showColorPatterns,
            colorLabels = palette.indices.map { index ->
                if (palette.size > 1) boardSpeech.colorLabel(index + 1, palette).replaceFirstChar { it.titlecase(locale) } else stringResource(R.string.game_fill)
            },
            selectedColorIndex = state.selectedColorIndex,
            isCrossMode = state.isCrossMode,
            onColorSelected = { viewModel.selectColor(it) },
            onCrossSelected = { viewModel.toggleCrossMode(true) }
        )
    }
}

/**
 * Hardware keyboard (tablets, Chromebooks, keyboard covers): arrows or WASD move the cursor, Space or
 * Enter places (held, it keeps placing while moving, like the place button), X picks the cross,
 * 1–9 pick a palette colour and H uses a hint.
 */
private fun handleGameKey(event: KeyEvent, state: GameUiState, viewModel: GameViewModel): Boolean {
    val isDown = event.type == KeyEventType.KeyDown
    val isUp = event.type == KeyEventType.KeyUp
    val move = when (event.key) {
        Key.DirectionUp, Key.W -> -1 to 0
        Key.DirectionDown, Key.S -> 1 to 0
        Key.DirectionLeft, Key.A -> 0 to -1
        Key.DirectionRight, Key.D -> 0 to 1
        else -> null
    }
    if (move != null) {
        if (isDown) {
            viewModel.setAnalogFocus(true)
            viewModel.moveCursor(move.first, move.second)
        } else if (isUp) {
            viewModel.setAnalogFocus(false)
        }
        return true
    }
    return when (event.key) {
        Key.Spacebar, Key.Enter, Key.NumPadEnter -> {
            if (isDown && event.nativeKeyEvent.repeatCount == 0) {
                viewModel.setAnalogFocus(true)
                viewModel.setPlacePressed(true)
            } else if (isUp) {
                viewModel.setPlacePressed(false)
                viewModel.setAnalogFocus(false)
            }
            true
        }
        Key.X -> { if (isDown) viewModel.toggleCrossMode(true); true }
        Key.Backspace, Key.Delete -> {
            if (isDown) ViewModelCellActions(viewModel).clear(state.cursorRow, state.cursorCol)
            true
        }
        Key.H -> { if (isDown && event.nativeKeyEvent.repeatCount == 0) viewModel.useHint(); true }
        else -> {
            val digit = event.nativeKeyEvent.unicodeChar.toChar().digitToIntOrNull()
            val paletteSize = state.puzzle?.paletteHex?.size ?: 0
            if (digit != null && digit in 1..paletteSize) {
                if (isDown) viewModel.selectColor(digit)
                true
            } else {
                false
            }
        }
    }
}

private fun formatTime(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format("%02d:%02d", mins, secs)
}

@Composable
private fun GameTopBar(
    title: String,
    timeLimitSeconds: Long?,
    timeElapsed: Long,
    onBackClick: () -> Unit
) {
    val resources = LocalContext.current.resources
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBackClick) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                tint = TextPrimary
            )
        }

        Text(
            text = title,
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AppFont,
            letterSpacing = 1.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )

        // Grows with the font scale so the timer is never clipped; 48 dp keeps the title centred.
        Box(
            modifier = Modifier.widthIn(min = 48.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (timeLimitSeconds != null) {
                val remaining = max(0L, timeLimitSeconds - timeElapsed)
                Text(
                    text = formatTime(remaining),
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = resources.getString(
                            R.string.game_time_remaining,
                            resources.getQuantityString(R.plurals.game_minutes, (remaining / 60).toInt(), (remaining / 60).toInt()) + " " +
                                resources.getQuantityString(R.plurals.game_seconds, (remaining % 60).toInt(), (remaining % 60).toInt()),
                        )
                    },
                    color = DangerRed,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont
                )
            }
        }
    }
}

/**
 * Single-cell moves for TalkBack and the keyboard, made from the view model's own moves (pick a tool, touch
 * the cell); the player's tool is put back afterwards. Crossing a crossed cell clears it.
 */
private class ViewModelCellActions(private val viewModel: GameViewModel) : BoardCellActions {
    override fun fill(row: Int, col: Int, colorIndex: Int) {
        val before = viewModel.state.value
        viewModel.selectColor(colorIndex)
        viewModel.onCellClicked(row, col)
        if (before.isCrossMode) viewModel.toggleCrossMode(true)
        else if (before.selectedColorIndex != colorIndex) viewModel.selectColor(before.selectedColorIndex)
    }

    override fun cross(row: Int, col: Int) {
        if (cellValue(row, col) == 0) withCrossTool { viewModel.onCellClicked(row, col) }
    }

    override fun clear(row: Int, col: Int) {
        if (cellValue(row, col) == -1) withCrossTool { viewModel.onCellClicked(row, col) }
    }

    private fun cellValue(row: Int, col: Int): Int? = viewModel.state.value.userGrid.getOrNull(row)?.getOrNull(col)

    private inline fun withCrossTool(move: () -> Unit) {
        val wasCrossMode = viewModel.state.value.isCrossMode
        viewModel.toggleCrossMode(true)
        move()
        if (!wasCrossMode) viewModel.toggleCrossMode(false)
    }
}
