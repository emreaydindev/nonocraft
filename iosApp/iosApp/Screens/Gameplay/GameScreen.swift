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
                content(puzzle)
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
                GameEndOverlay(
                    title: L10n.string("game_congrats"), subtitle: L10n.string("game_congrats_subtitle"),
                    buttonText: L10n.string(state.nextLevelId != nil ? "game_next_level" : "common_continue"), isVictory: true,
                    action: {
                        // May show an interstitial (D§11) as the game closes; ATT is asked after the first win.
                        viewModel.onWinDismissed()
                        TrackingPrompt.requestAfterWin()
                        if let next = state.nextLevelId { onPlayNext(next, state.mode.apiName) } else { onNavigateBack() }
                    },
                    // A campaign win offers the next level first and home second.
                    secondaryText: state.nextLevelId != nil ? L10n.string("common_back") : nil,
                    secondaryAction: {
                        viewModel.onWinDismissed()
                        TrackingPrompt.requestAfterWin()
                        onNavigateBack()
                    }
                ) {
                    VStack(spacing: 12) {
                        if let puzzle = state.puzzle {
                            WinPictureReveal(
                                grid: puzzle.grid.map { $0.map(\.intValue) }, palette: palette, animate: !reduceMotion
                            )
                            .padding(.bottom, 8)
                        }
                        CelebrationStars(rating: Int(result.rating), animate: !reduceMotion)
                        if let note = winNote(result) {
                            Text(note)
                                .font(.app(16, .bold))
                                .foregroundStyle(Color.gameGold)
                                .multilineTextAlignment(.center)
                        }
                        if let chapter = chapterNote(result) {
                            Text(chapter)
                                .font(.app(15, .bold))
                                .foregroundStyle(Color.neonCyan)
                                .multilineTextAlignment(.center)
                        }
                    }
                }
            } else if state.isGameOver {
                GameEndOverlay(
                    title: L10n.string("game_over"),
                    subtitle: L10n.string(state.mode == .hardcore ? "game_over_hardcore" : "game_over_subtitle"),
                    buttonText: L10n.string("game_try_again"), isVictory: false, action: { viewModel.retry() },
                    secondaryText: L10n.string("common_back"), secondaryAction: onNavigateBack
                ) {
                    if state.crystalsLost > 0 {
                        Text(L10n.string("game_over_crystal_lost"))
                            .font(.subheadline)
                            .foregroundStyle(Color.neonCyan)
                    }
                }
            }
        }
        .sheet(isPresented: Binding(get: { state.phase == .outOfHearts }, set: { _ in })) {
            ReviveSheet(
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
        .navigationTitle(state.puzzle?.title ?? "")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if let puzzle = state.puzzle, !isFinished {
                ToolbarItem(placement: .principal) {
                    GameTitle(
                        title: puzzle.title,
                        timeLimitSeconds: puzzle.timeLimitSeconds?.int64Value,
                        timeElapsed: state.timeElapsed
                    )
                }
                ToolbarItem(placement: .topBarTrailing) {
                    HeartsIndicator(
                        current: Int(state.currentLives),
                        total: Int(state.heartsTotal),
                        isHardcore: state.mode == .hardcore,
                        isOffline: state.isOffline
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

    private var isFinished: Bool { state.isVictory || state.isGameOver }

    private func updateScreenActive() {
        viewModel.setScreenActive(isActive: isOnScreen && scenePhase == .active)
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
                    cellActions: cellActions,
                    showColorPatterns: colorPatterns.isEnabled,
                    neonGlow: preferences.neonEffects,
                    flashCell: flashCell,
                    flashOpacity: flashOpacity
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

private struct GameEndOverlay<Extra: View>: View {
    let title: String
    let subtitle: String
    let buttonText: String
    let isVictory: Bool
    let action: () -> Void
    var secondaryText: String?
    var secondaryAction: () -> Void = {}
    @ViewBuilder var extra: () -> Extra

    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            Color.black.opacity(0.85).ignoresSafeArea()
            if isVictory { ConfettiLayer(animate: !reduceMotion) }
            // Scrolls when the picture, stars and notes don't fit (large text, the iPhone Duo outer screen).
            CenteredScrollView {
            VStack(spacing: 0) {
                Text(title)
                    .font(.app(36, .bold))
                    .kerning(4)
                    .foregroundColor(isVictory ? .neonCyan : .dangerRed)
                    .multilineTextAlignment(.center)
                    .accessibilityAddTraits(.isHeader)
                Text(subtitle)
                    .font(.app(16))
                    .foregroundColor(.textSecondary)
                    .multilineTextAlignment(.center)
                    .padding(.top, 12)
                extra()
                    .padding(.top, 24)
                Button(action: action) {
                    Text(buttonText)
                        .font(.app(16, .bold))
                        .foregroundColor(isVictory ? .backgroundDark : .textPrimary)
                        .padding(.horizontal, 24)
                        .padding(.vertical, 12)
                        .frame(minWidth: 200, minHeight: 56)
                        .background(isVictory ? Color.neonCyan : Color.surfaceDark)
                        .clipShape(RoundedRectangle(cornerRadius: 16))
                }
                .buttonStyle(.plain)
                .padding(.top, 32)
                if let secondaryText {
                    Button(action: secondaryAction) {
                        Text(secondaryText)
                            .font(.body)
                            .foregroundStyle(Color.textSecondary)
                            .frame(minWidth: 120, minHeight: 44)
                    }
                    .buttonStyle(.plain)
                    .padding(.top, 8)
                }
            }
            .padding(24)
            }
        }
        // VoiceOver stays inside the overlay; the board behind it is finished.
        .accessibilityElement(children: .contain)
        .accessibilityAddTraits(.isModal)
        .transition(.opacity)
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
