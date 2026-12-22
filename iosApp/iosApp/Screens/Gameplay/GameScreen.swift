import Shared
import SwiftUI

struct GameScreen: View {
    let gameId: String
    let onNavigateBack: () -> Void
    let onPlayRandom: () -> Void
    /// After a campaign win: opens the next level (game id, mode api name) in place of this game.
    let onPlayNext: (String, String) -> Void

    @StateObject private var model: ObservedViewModel<GameViewModel, GameUiState>
    /// A short message for a refused action (e.g. a hint in Hardcore); cleared after a few seconds.
    @State private var toast: String?
    /// Navigation picked inside an economy sheet. It runs once the sheet is gone, because SwiftUI drops a
    /// push made while the sheet is still on screen.
    @State private var sheetExit: SheetExit?

    private enum SheetExit { case playRandom }

    private struct LivesWatch: Equatable {
        let lives: Int
        let isLoading: Bool
    }
    /// The paywall opens over an economy sheet, so closing it returns to that sheet (Android pushes it on top).
    @State private var isPaywallShown = false
    /// The out-of-hints sheet stays open while its ad or a hint pack runs (their errors show inside it).
    @State private var isHintsSheetShown = false

    /// Errors from a rewarded ad, shown inside the sheet that started it rather than as a toast.
    private static let adErrors: Set<ErrorCode> = [.adNotReady, .adNotCompleted, .adNotVerified, .adDailyCap, .unauthorized, .network, .adRequired]

    private var adErrorText: String? {
        guard let code = state.actionError, Self.adErrors.contains(code) else { return nil }
        return code.message(.game)
    }

    init(
        gameId: String,
        mode: String = "classic",
        resume: Bool = false,
        onNavigateBack: @escaping () -> Void,
        onPlayRandom: @escaping () -> Void = {},
        onPlayNext: @escaping (String, String) -> Void = { _, _ in }
    ) {
        self.gameId = gameId
        self.onNavigateBack = onNavigateBack
        self.onPlayRandom = onPlayRandom
        self.onPlayNext = onPlayNext
        _model = StateObject(wrappedValue: ObservedViewModel({ $0.gameViewModel(gameId: gameId, mode: mode, resume: resume) }, state: \.state))
    }

    private var state: GameUiState { model.state }
    private var viewModel: GameViewModel { model.viewModel }

    private var paletteHex: [String] { state.puzzle?.paletteHex ?? [] }

    private var palette: [Color] { paletteHex.map { Color(boardInkHex: $0) } }

    private var userGrid: [[Int]] { state.userGrid.map { $0.map(\.intValue) } }

    @FocusState private var isKeyboardFocused: Bool
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    /// The game is the visible page (not covered by a pushed page or popped).
    @State private var isOnScreen = false
    @Environment(\.appPreferences) private var preferences
    /// Wrong-move warning: the cell that flashes red and how much of the flash is left.
    @State private var flashCell: (row: Int, col: Int)?
    @State private var flashOpacity: Double = 0
    /// The cell a hint opened, ringed for a moment.
    @State private var hintCell: (row: Int, col: Int)?
    @State private var hintOpacity: Double = 0
    @State private var isSharing = false
    @State private var isGuessing = false
    @State private var guessText = ""
    private let colorPatterns = ColorPatternsReader()

    var body: some View {
        // Read here, not only inside the Binding below, so picking an action re-renders and closes the sheet.
        let showsNoCrystals = state.phase == .noCrystals && sheetExit == nil
        ScreenBackground {
            if state.isLoading {
                ProgressView().tint(.neonCyan)
            } else if state.phase == .error {
                VStack(spacing: 16) {
                    Text((state.error ?? .unknown).message(.game))
                        .font(.subheadline)
                        .foregroundColor(.dangerRed)
                        .multilineTextAlignment(.center)
                    // A past daily (D§7): the paywall, then Retry once Pro is active.
                    if state.error == .premiumRequired {
                        Button { isPaywallShown = true } label: { Text(L10n.string("game_get_pro")).bold() }
                            .buttonStyle(.appGlassProminent)
                    }
                    Button { viewModel.retry() } label: { Text(L10n.string("game_retry")).bold() }
                        .buttonStyle(.appGlassProminent)
                    GhostAuthButton(text: L10n.string("common_go_back"), action: onNavigateBack)
                        .frame(width: 180)
                }
                .padding(24)
                .sheet(isPresented: $isPaywallShown) { PremiumScreen() }
            } else if let puzzle = state.puzzle, state.phase != .noCrystals {
                VStack(spacing: 0) {
                    if state.canGuess { guessButton }
                    content(puzzle)
                }
            }
        }
        .overlay(alignment: .top) {
            if let toast {
                Text(toast)
                    .font(.subheadline)
                    .foregroundStyle(Color.textPrimary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .appGlass()
                    .padding(.top, 8)
                    .padding(.horizontal, 24)
                    .accessibilityHidden(true)
                    .transition(.move(edge: .top).combined(with: .opacity))
            }
        }
        .overlay {
            if state.isVictory, let result = state.result {
                winCard(result)
            } else if state.isGameOver {
                gameOverCard
            } else if state.phase == .outOfHearts {
                GameDialogCard(accent: .dangerRed) {
                    ReviveCard(
                        needsAd: state.reviveNeedsAd,
                        isBusy: state.isReviveBusy,
                        showsCrystalCost: !state.isPro && !state.isOffline,
                        adsAvailable: state.adsAvailable,
                        isAdRunning: state.adInProgress == .revive,
                        errorText: adErrorText,
                        onRevive: {
                            viewModel.dismissActionError()
                            viewModel.revive()
                        },
                        onGiveUp: { viewModel.declineRevive() }
                    )
                }
            }
        }
        .animation(reduceMotion ? nil : .spring(response: 0.4, dampingFraction: 0.8), value: state.phase)
        .modifier(ShareChoiceModifier(isPresented: $isSharing) { shareContent! })
        .sheet(
            isPresented: Binding(get: { showsNoCrystals }, set: { _ in }),
            onDismiss: {
                switch sheetExit {
                case .playRandom: onPlayRandom()
                // Swiping the sheet away leaves the blocked game.
                case nil: if state.phase == .noCrystals { onNavigateBack() }
                }
                sheetExit = nil
            }
        ) {
            NoCrystalsSheet(
                secondsLeft: state.crystalRefillSecondsLeft?.int64Value,
                adsAvailable: state.adsAvailable,
                isAdRunning: state.adInProgress == .crystal,
                errorText: adErrorText,
                onWatchAd: {
                    viewModel.dismissActionError()
                    viewModel.watchAdForCrystal()
                },
                onGoPro: { isPaywallShown = true },
                onPlayRandom: { sheetExit = .playRandom }
            )
            .sheet(isPresented: $isPaywallShown) { PremiumScreen() }
        }
        .sheet(isPresented: $isHintsSheetShown, onDismiss: { viewModel.dismissActionError() }) {
            OutOfHintsContainer(
                state: state,
                errorText: adErrorText,
                onWatchAd: {
                    viewModel.dismissActionError()
                    viewModel.watchAdForHint()
                },
                onPurchased: {
                    isHintsSheetShown = false
                },
                onGoPro: { isPaywallShown = true },
                announce: announce
            )
            .sheet(isPresented: $isPaywallShown) { PremiumScreen() }
        }
        .onChange(of: state.actionError) { _, code in
            if code == .noHints { isHintsSheetShown = true }
            // Ad errors show inside the sheet that started the ad, and are read out there.
            if let code, Self.adErrors.contains(code), state.adInProgress == nil,
               isHintsSheetShown || state.phase == .outOfHearts || state.phase == .noCrystals {
                announce(code.message(.game))
                return
            }
            guard let code, code != .noHints, state.phase == .playing else { return }
            let text = code == .hintsNotAllowed ? L10n.string("hints_not_allowed") : code.message(.game)
            announce(text)
            withAnimation { toast = text }
            Task {
                try? await Task.sleep(for: .seconds(3))
                withAnimation { toast = nil }
                viewModel.dismissActionError()
            }
        }
        // VoiceOver hears a lost heart, the win and game over as they happen.
        // A restored draft arrives (from loading) with its hearts already lost: nothing to announce.
        .onChange(of: LivesWatch(lives: Int(state.currentLives), isLoading: state.isLoading)) { old, new in
            if !old.isLoading && new.lives < old.lives && new.lives > 0 && state.mode != .hardcore {
                announce(L10n.format("game_wrong_move", new.lives))
            }
        }
        .onChange(of: state.isVictory) { _, isVictory in
            if isVictory { announce(L10n.string("game_victory_announcement")) }
        }
        .onChange(of: state.isGameOver) { _, isGameOver in
            if isGameOver { announce(L10n.string("game_over_announcement")) }
        }
        .navigationTitle(screenTitle)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if let puzzle = state.puzzle, !isFinished {
                ToolbarItem(placement: .principal) {
                    GameTitle(
                        title: screenTitle,
                        timeLimitSeconds: puzzle.timeLimitSeconds?.int64Value,
                        timeElapsed: state.timeElapsed
                    )
                }
                ToolbarItem(placement: .topBarTrailing) {
                    HeartsIndicator(
                        current: Int(state.currentLives),
                        total: Int(state.heartsShown),
                        isHardcore: state.mode == .hardcore,
                        isOffline: state.showsOfflineBadge
                    )
                }
            }
        }
        // The end-of-game overlay owns the screen; its button leaves the game.
        .toolbar(isFinished ? .hidden : .automatic, for: .navigationBar)
        .navigationBarBackButtonHidden(isFinished)
        // The timer only counts while the game is on screen with the app active; leaving saves the draft.
        .onAppear { isOnScreen = true; updateScreenActive() }
        .onDisappear { isOnScreen = false; updateScreenActive() }
        .onChange(of: scenePhase) { updateScreenActive() }
        // The clock waits while the player types a guess, and the board stays put behind the keyboard.
        .ignoresSafeArea(.keyboard)
        .onChange(of: isGuessing) { updateScreenActive() }
        .alert(L10n.string("guess_title"), isPresented: $isGuessing) {
            TextField(L10n.string("guess_hint"), text: $guessText)
            Button(L10n.string("guess_save")) { viewModel.setGuess(text: guessText) }
            Button(L10n.string("common_cancel"), role: .cancel) {}
        } message: {
            Text(L10n.string("guess_body"))
        }
        .task {
            let heavy = UIImpactFeedbackGenerator(style: .heavy)
            let tick = UISelectionFeedbackGenerator()
            let success = UINotificationFeedbackGenerator()
            for await event in viewModel.event {
                switch onEnum(of: event) {
                // A mistake: a heavy buzz; a fill, cross or cursor step: a tick; the win: success.
                case .triggerErrorHaptic: heavy.impactOccurred()
                case .triggerTickHaptic: tick.selectionChanged()
                case .triggerSuccessHaptic: success.notificationOccurred(.success)
                case .playSound(let sound): AppAudio.shared.play(sound.effect)
                // Sent only while the wrong-move warning is on.
                case .mistakeFlash(let flash):
                    flashCell = (Int(flash.row), Int(flash.col))
                    flashOpacity = 0.75
                    // Next turn of the run loop, so the full flash renders before it fades.
                    DispatchQueue.main.async { withAnimation(.easeOut(duration: 0.5)) { flashOpacity = 0 } }
                // The win overlay runs the celebration.
                case .playVictoryAnimation: break
                case .revived:
                    let lives = Int(viewModel.state.value.currentLives)
                    announce(L10n.format("revive_announce", lives))
                case .hintRevealed(let hint):
                    hintCell = (Int(hint.row), Int(hint.col))
                    hintOpacity = 1
                    DispatchQueue.main.async { withAnimation(.easeIn(duration: 0.7).delay(1.1)) { hintOpacity = 0 } }
                    announce(L10n.format(hint.value > 0 ? "hint_announce_fill" : "hint_announce_cross", Int(hint.row) + 1, Int(hint.col) + 1))
                case .rated(let rated):
                    announce(L10n.format("rating_a11y", Int(rated.rating)))
                case .adRewarded(let reward):
                    let key = reward.atCap ? "ad_reward_at_cap" : (reward.kind == .hint ? "ad_reward_hint" : "ad_reward_crystal")
                    announce(L10n.string(key))
                    if reward.kind == .hint { isHintsSheetShown = false }
                // ATT is asked from the win overlay's Continue (TrackingPrompt), which this event can outlive.
                case .firstWinDismissed:
                    break
                }
            }
        }
    }

    private var isFinished: Bool { state.isVictory || state.isGameOver || state.phase == .outOfHearts }

    /// What the title bar shows: the level's number or the daily's day, never what the picture is.
    private var screenTitle: String {
        guard let puzzle = state.puzzle else { return "" }
        if state.isRandom { return L10n.string("game_title_random") }
        return puzzle.unnamedTitle()?.unnamedText ?? puzzle.title
    }

    /// The win dialog's reveal: whether the guess was right and what the picture is; a community post's own title.
    private func revealText(_ puzzle: Puzzle) -> String? {
        guard let answer = state.answer else {
            return puzzle.unnamedTitle() == nil && !puzzle.title.isEmpty ? puzzle.title : nil
        }
        let what = PictureNames.shared.phrase(name: answer, language: L10n.languageCode)
        return switch state.guessResult {
        case .right: L10n.format("win_guess_right", what)
        case .wrong: L10n.format("win_guess_wrong", what)
        case .none: L10n.format("win_reveal", what)
        }
    }

    /// Levels and dailies: what the player thinks the picture is, tapped to say or change it.
    private var guessButton: some View {
        Button {
            guessText = state.guess
            isGuessing = true
        } label: {
            Label {
                Text(state.guess.isEmpty ? L10n.string("guess_ask") : L10n.format("guess_yours", state.guess)).lineLimit(1)
            } icon: {
                Image(systemName: "eye.fill").foregroundStyle(Color.neonCyan)
            }
            .font(.subheadline.weight(.medium))
            .foregroundStyle(Color.textPrimary)
            .padding(.horizontal, 14)
            .frame(minHeight: 32)
            .background(Color.surfaceDark, in: Capsule())
            .overlay(Capsule().stroke(Color.borderDark, lineWidth: 1))
            .frame(minHeight: 44)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .padding(.horizontal, 20)
    }

    private var shareContent: ShareContent? { state.puzzle.flatMap { $0.toShareContent() } }

    private func leaveWin(_ then: () -> Void) {
        // May show an interstitial (D§11) as the game closes; ATT is asked after the first win.
        viewModel.onWinDismissed()
        TrackingPrompt.requestAfterWin()
        then()
    }

    private func winCard(_ result: GameResult) -> some View {
        GameDialogCard(accent: .neonCyan, showsConfetti: true) {
            Text(L10n.string("game_congrats"))
                .font(.app(28, .bold))
                .kerning(2)
                .foregroundStyle(Color.neonCyan)
                .multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)
            if let puzzle = state.puzzle {
                WinPictureReveal(grid: puzzle.grid.map { $0.map(\.intValue) }, palette: palette, animate: !reduceMotion, side: 176)
                    .padding(.top, 18)
                if let reveal = revealText(puzzle) {
                    Text(reveal)
                        .font(.app(20, .bold))
                        .foregroundStyle(Color.textPrimary)
                        .multilineTextAlignment(.center)
                        .padding(.top, 12)
                }
            }
            CelebrationStars(rating: Int(result.rating), animate: !reduceMotion)
                .padding(.top, 14)
            HStack(spacing: 18) {
                let seconds = state.timeElapsed
                Label(String(format: "%02lld:%02lld", seconds / 60, seconds % 60), systemImage: "clock")
                    .monospacedDigit()
                    .accessibilityLabel(L10n.format("win_time_a11y", Countdown.speech(seconds)))
                Label(
                    state.mistakes == 0 ? L10n.string("win_no_mistakes") : L10n.format("win_mistakes", Int(state.mistakes)),
                    systemImage: state.mistakes == 0 ? "checkmark" : "xmark"
                )
            }
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(Color.textSecondary)
            .padding(.top, 14)
            if let note = winNote(result) {
                Text(note)
                    .font(.app(15, .bold))
                    .foregroundStyle(Color.gameGold)
                    .multilineTextAlignment(.center)
                    .padding(.top, 12)
            }
            if let chapter = chapterNote(result) {
                Text(chapter)
                    .font(.app(15, .bold))
                    .foregroundStyle(Color.neonCyan)
                    .multilineTextAlignment(.center)
                    .padding(.top, 8)
            }
            VStack(spacing: 10) {
                GameDialogButton(title: L10n.string(state.nextLevelId != nil ? "game_next_level" : "common_continue"), tint: .neonCyan) {
                    leaveWin { if let next = state.nextLevelId { onPlayNext(next, state.mode.apiName) } else { onNavigateBack() } }
                }
                HStack(spacing: 10) {
                    GameDialogButton(title: L10n.string(state.isRandom ? "win_new_random" : "win_play_again"), icon: "arrow.counterclockwise") {
                        TrackingPrompt.requestAfterWin()
                        viewModel.playAgain()
                    }
                    if shareContent != nil {
                        GameDialogButton(title: L10n.string("win_share"), icon: "square.and.arrow.up") { isSharing = true }
                    }
                }
                // A campaign win offers the next level first and home last.
                if state.nextLevelId != nil {
                    dialogBack { leaveWin(onNavigateBack) }
                }
            }
            .padding(.top, 22)
        }
    }

    private var gameOverCard: some View {
        GameDialogCard(accent: .dangerRed) {
            Image(systemName: "heart.slash.fill")
                .font(.system(size: 40, weight: .semibold))
                .foregroundStyle(Color.dangerRed)
                .accessibilityHidden(true)
            Text(L10n.string("game_over"))
                .font(.app(28, .bold))
                .kerning(2)
                .foregroundStyle(Color.dangerRed)
                .padding(.top, 12)
                .accessibilityAddTraits(.isHeader)
            Text(L10n.string(state.mode == .hardcore ? "game_over_hardcore" : "game_over_subtitle"))
                .font(.app(16))
                .foregroundStyle(Color.textSecondary)
                .multilineTextAlignment(.center)
                .padding(.top, 8)
            if state.crystalsLost > 0 {
                Label {
                    Text(state.crystalsLeft.map { L10n.format("game_over_crystals_left", $0.intValue) } ?? L10n.string("game_over_crystal_lost"))
                } icon: {
                    Image(systemName: "diamond.fill")
                }
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(Color.neonCyan)
                .padding(.top, 14)
            }
            VStack(spacing: 10) {
                GameDialogButton(title: L10n.string("game_try_again"), icon: "arrow.counterclockwise", tint: .neonCyan) { viewModel.retry() }
                dialogBack(onNavigateBack)
            }
            .padding(.top, 22)
        }
    }

    private func dialogBack(_ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(L10n.string("common_back")).font(.app(16)).foregroundStyle(Color.textSecondary).frame(maxWidth: .infinity, minHeight: 44)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private func updateScreenActive() {
        viewModel.setScreenActive(isActive: isOnScreen && scenePhase == .active && !isGuessing)
        AppAudio.shared.setInPuzzle(isOnScreen)
    }

    private func winNote(_ result: GameResult) -> String? {
        if state.isQueued { return L10n.string("win_queued") }
        if state.isOffline { return L10n.string("win_offline") }
        guard result.isConfirmed, result.starsEarned > 0 else { return nil }
        let stars = L10n.format("win_ranking_stars", Int(result.starsEarned))
        return result.isNewBest ? stars + "  ·  " + L10n.string("win_new_best") : stars
    }

    /// Finishing a chapter (D§8): the next one opens, and the first time it gives a bonus hint.
    private func chapterNote(_ result: GameResult) -> String? {
        guard let chapter = result.completedChapter?.intValue else { return nil }
        let done = L10n.format("game_chapter_complete", chapter)
        let bonus = Int(result.chapterBonusHints)
        return bonus > 0 ? done + "  ·  " + L10n.format("game_chapter_bonus", bonus) : done
    }

    /// Board above the controls on phones and in portrait; board and controls side by side when the window
    /// is clearly wider than tall (iPad landscape, wide multitasking windows). Decided from the space the
    /// screen actually gets, not the device, and `AnyLayout` keeps the board's identity when it switches,
    /// so a resize mid-game only rescales it.
    private func content(_ puzzle: Puzzle) -> some View {
        GeometryReader { proxy in
            let isSideBySide = proxy.size.width >= 700 && proxy.size.width > proxy.size.height * 1.15
            let layout = isSideBySide ? AnyLayout(HStackLayout(spacing: 0)) : AnyLayout(VStackLayout(spacing: 0))
            layout {
                GameGridArea(
                    size: Int(puzzle.size),
                    palette: palette,
                    paletteHex: paletteHex,
                    userGrid: userGrid,
                    rowClues: state.rowClues.map { $0.map(GridClue.init) },
                    colClues: state.colClues.map { $0.map(GridClue.init) },
                    cursor: state.isCursorVisible ? (Int(state.cursorRow), Int(state.cursorCol)) : nil,
                    onCellTouched: { row, col in viewModel.onCellClicked(row: Int32(row), col: Int32(col)) },
                    onStrokeStart: { viewModel.onStrokeStart() },
                    onStrokeEnd: { viewModel.onStrokeEnd() },
                    rowsDone: state.rowsDone.map(\.boolValue),
                    colsDone: state.colsDone.map(\.boolValue),
                    showsZoomHint: state.showsZoomHint,
                    onZoomHintDone: { viewModel.dismissZoomHint() },
                    cellActions: cellActions,
                    showColorPatterns: colorPatterns.isEnabled,
                    neonGlow: preferences.neonEffects,
                    flashCell: flashCell,
                    flashOpacity: flashOpacity,
                    hintCell: hintCell,
                    hintOpacity: hintOpacity
                )
                // Less margin on small screens (iPhone Duo outer screen) so the clues get the room.
                .padding(min(proxy.size.width, proxy.size.height) < 420 ? 8 : 16)
                .frame(maxWidth: .infinity, maxHeight: .infinity)

                controlBar
                    .frame(width: isSideBySide ? min(420, proxy.size.width * 0.38) : nil)
                    .frame(maxHeight: isSideBySide ? .infinity : nil)
            }
        }
        // Hardware keyboard play (iPad), as on Android: arrows or WASD move, space or return places,
        // X picks the cross, digits pick a colour, H uses a hint, delete clears a cross.
        .focusable()
        .focusEffectDisabled()
        .focused($isKeyboardFocused)
        .onAppear { isKeyboardFocused = true }
        .onKeyPress(phases: [.down, .up], action: handleKey)
    }

    private func handleKey(_ press: KeyPress) -> KeyPress.Result {
        let isDown = press.phase == .down
        let move: (Int, Int)? = switch press.key {
        case .upArrow, "w": (-1, 0)
        case .downArrow, "s": (1, 0)
        case .leftArrow, "a": (0, -1)
        case .rightArrow, "d": (0, 1)
        default: nil
        }
        if let move {
            if isDown {
                viewModel.setAnalogFocus(isFocused: true)
                viewModel.moveCursor(dRow: Int32(move.0), dCol: Int32(move.1))
            } else {
                viewModel.setAnalogFocus(isFocused: false)
            }
            return .handled
        }
        switch press.key {
        case .space, .return:
            if isDown {
                viewModel.setAnalogFocus(isFocused: true)
                viewModel.setPlacePressed(isPressed: true)
            } else {
                viewModel.setPlacePressed(isPressed: false)
                viewModel.setAnalogFocus(isFocused: false)
            }
            return .handled
        case "x":
            if isDown { viewModel.toggleCrossMode(isCross: true) }
            return .handled
        case .delete, .deleteForward:
            if isDown { cellActions.clear(Int(state.cursorRow), Int(state.cursorCol)) }
            return .handled
        case "h":
            if isDown { viewModel.useHint() }
            return .handled
        default:
            if let digit = Int(press.characters), (1...paletteHex.count).contains(digit) {
                if isDown { viewModel.selectColor(colorIndex: Int32(digit)) }
                return .handled
            }
            return .ignored
        }
    }

    /// Single-cell moves for VoiceOver and the keyboard, made from the view model's own moves (pick a tool,
    /// touch the cell); the player's tool is put back afterwards.
    private var cellActions: BoardCellActions {
        let viewModel = viewModel
        func value(_ row: Int, _ col: Int) -> Int? {
            let grid = viewModel.state.value.userGrid
            guard grid.indices.contains(row), grid[row].indices.contains(col) else { return nil }
            return grid[row][col].intValue
        }
        func withCrossTool(_ move: () -> Void) {
            let wasCrossMode = viewModel.state.value.isCrossMode
            viewModel.toggleCrossMode(isCross: true)
            move()
            if !wasCrossMode { viewModel.toggleCrossMode(isCross: false) }
        }
        return BoardCellActions(
            fill: { row, col, colorIndex in
                let before = viewModel.state.value
                viewModel.selectColor(colorIndex: Int32(colorIndex))
                viewModel.onCellClicked(row: Int32(row), col: Int32(col))
                if before.isCrossMode {
                    viewModel.toggleCrossMode(isCross: true)
                } else if Int(before.selectedColorIndex) != colorIndex {
                    viewModel.selectColor(colorIndex: before.selectedColorIndex)
                }
            },
            cross: { row, col in
                if value(row, col) == 0 { withCrossTool { viewModel.onCellClicked(row: Int32(row), col: Int32(col)) } }
            },
            clear: { row, col in
                if value(row, col) == -1 { withCrossTool { viewModel.onCellClicked(row: Int32(row), col: Int32(col)) } }
            }
        )
    }

    private func cursorDescription(row: Int, col: Int) -> String {
        BoardSpeech.cellPosition(row: row, col: col) + ", "
            + BoardSpeech.cellState(userGrid[safe: row]?[safe: col] ?? 0, paletteHex: paletteHex)
    }

    /// Moves the cursor for VoiceOver and says where it landed (custom actions do not re-read the value).
    private func accessibilityMove(dRow: Int, dCol: Int) {
        let size = Int(state.puzzle?.size ?? 0)
        guard size > 0 else { return }
        let row = min(max(Int(state.cursorRow) + dRow, 0), size - 1)
        let col = min(max(Int(state.cursorCol) + dCol, 0), size - 1)
        viewModel.setAnalogFocus(isFocused: true)
        viewModel.moveCursor(dRow: Int32(dRow), dCol: Int32(dCol))
        viewModel.setAnalogFocus(isFocused: false)
        announce(cursorDescription(row: row, col: col))
    }

    /// Next or previous cell in reading order, wrapping to the next or previous row.
    private func accessibilityStep(forward: Bool) {
        let size = Int(state.puzzle?.size ?? 0)
        let col = Int(state.cursorCol)
        if forward {
            col < size - 1 ? accessibilityMove(dRow: 0, dCol: 1) : accessibilityMove(dRow: 1, dCol: -(size - 1))
        } else {
            col > 0 ? accessibilityMove(dRow: 0, dCol: -1) : accessibilityMove(dRow: -1, dCol: size - 1)
        }
    }

    private func announce(_ text: String) {
        AccessibilityNotification.Announcement(text).post()
    }

    private var controlBar: some View {
        GameControlBar(
            palette: palette,
            usedColors: state.usedColors.map(\.intValue),
            colorLabels: paletteHex.indices.map { index in
                paletteHex.count > 1 ? BoardSpeech.colorLabel(index + 1, paletteHex: paletteHex).capitalizedFirst : L10n.string("game_fill")
            },
            showColorPatterns: colorPatterns.isEnabled,
            selectedColorIndex: Int(state.selectedColorIndex),
            isCrossMode: state.isCrossMode,
            hintCount: !state.hintsAllowed ? nil : (state.unlimitedHints ? "∞" : "\(state.hintsRemaining)"),
            hintLabel: !state.hintsAllowed ? L10n.string("game_hints_off_a11y")
                : (state.unlimitedHints ? L10n.string("game_hint_unlimited_a11y") : L10n.format("game_hints_left_a11y", Int(state.hintsRemaining))),
            isHintEnabled: state.hintsAllowed && !state.isHintBusy,
            cursorDescription: cursorDescription(row: Int(state.cursorRow), col: Int(state.cursorCol)),
            onMove: { dRow, dCol in viewModel.moveCursor(dRow: Int32(dRow), dCol: Int32(dCol)) },
            onAccessibilityMove: { dRow, dCol in accessibilityMove(dRow: dRow, dCol: dCol) },
            onAccessibilityStep: { accessibilityStep(forward: $0) },
            onStickFocusChange: { viewModel.setAnalogFocus(isFocused: $0) },
            onPlacePressed: { viewModel.setPlacePressed(isPressed: $0) },
            onHint: { viewModel.useHint() },
            onColorSelected: { viewModel.selectColor(colorIndex: Int32($0)) },
            onCrossSelected: { viewModel.toggleCrossMode(isCross: true) }
        )
    }
}

extension GridClue {
    init(_ clue: Clue) {
        self.init(count: Int(clue.count), colorIndex: Int(clue.colorIndex))
    }
}

private extension String {
    var capitalizedFirst: String { prefix(1).uppercased(with: .current) + dropFirst() }
}

/// "2026-12-22" → "Dec 22" / "22 Ara" in the app's language.
enum DayText {
    static func short(_ isoDay: String) -> String {
        let parser = DateFormatter()
        parser.locale = Locale(identifier: "en_US_POSIX")
        parser.dateFormat = "yyyy-MM-dd"
        guard let date = parser.date(from: isoDay) else { return isoDay }
        let out = DateFormatter()
        out.locale = L10n.locale
        out.setLocalizedDateFormatFromTemplate("dMMM")
        return out.string(from: date)
    }
}

extension Array {
    subscript(safe index: Int) -> Element? {
        indices.contains(index) ? self[index] : nil
    }
}

/// Toolbar title: puzzle name in the display font with the clock underneath.
/// Counts down in red when the puzzle has a time limit, otherwise shows the time spent.
private struct GameTitle: View {
    let title: String
    let timeLimitSeconds: Int64?
    let timeElapsed: Int64

    private var seconds: Int64 {
        timeLimitSeconds.map { max(0, $0 - timeElapsed) } ?? timeElapsed
    }

    var body: some View {
        VStack(spacing: 0) {
            Text(title)
                .font(.app(17, .bold))
                .kerning(0.5)
                .foregroundStyle(Color.textPrimary)
                .lineLimit(1)
            Label(String(format: "%02d:%02d", seconds / 60, seconds % 60), systemImage: timeLimitSeconds == nil ? "clock" : "timer")
                .labelStyle(.titleAndIcon)
                .font(.caption.monospacedDigit().weight(.semibold))
                .foregroundStyle(timeLimitSeconds == nil ? Color.textSecondary : Color.dangerRed)
                .contentTransition(.numericText(countsDown: timeLimitSeconds != nil))
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(title)
        .accessibilityValue(L10n.format(
            timeLimitSeconds == nil ? "game_time_elapsed" : "game_time_remaining",
            L10n.format("game_minutes", Int(seconds / 60)) + " " + L10n.format("game_seconds", Int(seconds % 60))
        ))
        .accessibilityAddTraits(.isHeader)
    }
}

/// Win, Game Over and revive: a card over the half-dark board, which stays visible behind it. Scrolls when
/// its content doesn't fit (large text, the iPhone Duo outer screen).
struct GameDialogCard<Content: View>: View {
    let accent: Color
    var showsConfetti = false
    @ViewBuilder var content: () -> Content

    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            Color.black.opacity(0.6).ignoresSafeArea()
            CenteredScrollView {
                VStack(spacing: 0, content: content)
                    .padding(24)
                    .frame(maxWidth: 400)
                    .background(Color.surfaceDark, in: RoundedRectangle(cornerRadius: 28, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).strokeBorder(accent.opacity(0.45), lineWidth: 1.5))
                    .shadow(color: accent.opacity(0.25), radius: 24)
                    .padding(20)
            }
            if showsConfetti { ConfettiLayer(animate: !reduceMotion) }
        }
        .accessibilityElement(children: .contain)
        .accessibilityAddTraits(.isModal)
        .transition(.opacity)
    }
}

/// Buttons inside a `GameDialogCard`: one filled, the others quiet.
struct GameDialogButton: View {
    let title: String
    var icon: String?
    var tint: Color?
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if let icon { Image(systemName: icon).font(.system(size: 15, weight: .semibold)) }
                Text(title).font(.app(16, .bold)).multilineTextAlignment(.center)
            }
            .foregroundStyle(tint == nil ? Color.textPrimary : Color.onNeon)
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity, minHeight: 50)
            .background(tint ?? .surfaceVariantDark, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

/// The out-of-hints sheet with the hint packs: owns a PremiumViewModel only while the sheet is open, so the
/// store is asked for prices when the player actually runs out (the same as Android).
private struct OutOfHintsContainer: View {
    let state: GameUiState
    let errorText: String?
    let onWatchAd: () -> Void
    let onPurchased: () -> Void
    let onGoPro: () -> Void
    let announce: (String) -> Void

    @StateObject private var premium = ObservedViewModel({ $0.premiumViewModel() }, state: \.state)

    var body: some View {
        OutOfHintsSheet(
            adsAvailable: state.adsAvailable,
            isAdRunning: state.adInProgress == .hint,
            errorText: errorText,
            hintPacks: premium.state.hintPacks,
            isPurchasing: premium.state.isProcessing,
            onWatchAd: onWatchAd,
            onBuyPack: { premium.viewModel.purchase(productId: $0) },
            onGoPro: onGoPro
        )
        .task {
            for await event in premium.viewModel.uiEvent {
                switch onEnum(of: event) {
                case .purchaseSuccess(let success):
                    let hints = Int(success.kind?.hints ?? 0)
                    announce(hints > 0 ? L10n.format("hints_purchased", hints) : L10n.string("premium_welcome"))
                    onPurchased()
                case .purchasePending: announce(L10n.string("premium_pending"))
                case .purchaseCancelled: announce(L10n.string("premium_cancelled"))
                case .restoreFinished: break
                case .failed(let failed): announce(failed.code.message())
                }
            }
        }
    }
}
