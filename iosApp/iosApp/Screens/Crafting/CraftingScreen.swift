import Shared
import SwiftUI

/// The crafting editor (D§4): same features as Android, native SwiftUI with a glass tool bar.
/// Drafts stay on the device until the board is published.
struct CraftingScreen: View {
    var draftId: String? = nil
    let onNavigateToPremium: () -> Void
    var onNavigateToSignIn: () -> Void = {}

    @StateObject private var model = ObservedViewModel({ $0.craftingViewModel() }, state: \.uiState)
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        CraftingContent(state: model.state, onEvent: { model.viewModel.onEvent(event: $0) }, onSignIn: onNavigateToSignIn)
            .onAppear { model.viewModel.onEvent(event: CraftingUiEventOpen(draftId: draftId)) }
            // Leaving or backgrounding the screen keeps the work.
            .onDisappear { model.viewModel.onEvent(event: CraftingUiEventLeave.shared) }
            .onChange(of: scenePhase) { _, phase in
                if phase != .active { model.viewModel.onEvent(event: CraftingUiEventLeave.shared) }
            }
            .onChange(of: model.state.showPaywall) { _, show in
                guard show else { return }
                model.viewModel.onEvent(event: CraftingUiEventPaywallShown.shared)
                onNavigateToPremium()
            }
    }
}

private struct CraftingContent: View {
    let state: CraftingUiState
    let onEvent: (CraftingUiEvent) -> Void
    let onSignIn: () -> Void

    @State private var showDrafts = false
    @Environment(\.horizontalSizeClass) private var sizeClass

    var body: some View {
        GeometryReader { geo in
            let wide = sizeClass == .regular && geo.size.width > geo.size.height * 0.9
            Group {
                if wide {
                    HStack(alignment: .top, spacing: 20) {
                        VStack(spacing: 10) {
                            MessageLine(state: state, onEvent: onEvent)
                            EditorBoard(state: state, onEvent: onEvent)
                                .aspectRatio(1, contentMode: .fit)
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                        }
                        ScrollView { controls.padding(.bottom, 24) }
                            .frame(width: 380)
                    }
                    .padding(20)
                } else {
                    ScrollViewReader { page in
                        ScrollView {
                            VStack(spacing: 14) {
                                MessageLine(state: state, onEvent: onEvent).id("top")
                                EditorBoard(state: state, onEvent: onEvent)
                                    .aspectRatio(1, contentMode: .fit)
                                    .frame(maxWidth: 560)
                                controls.frame(maxWidth: 560)
                            }
                            .padding(.horizontal, 16)
                            .padding(.vertical, 8)
                            .frame(maxWidth: .infinity)
                        }
                        // Drawing on the board must not scroll the page.
                        .scrollBounceBehavior(.basedOnSize)
                        // The AI buttons are at the bottom, its progress and answer at the board.
                        .onChange(of: state.ai.isRunning || state.ai.error != nil) { _, shows in
                            if shows { withAnimation { page.scrollTo("top", anchor: .top) } }
                        }
                    }
                }
            }
        }
        .background { ScreenBackground { EmptyView() } }
        .navigationTitle(L10n.string("crafting_title"))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button(L10n.string("crafting_drafts"), systemImage: "folder") { showDrafts = true }
                Button(L10n.string("crafting_save"), systemImage: "square.and.arrow.down") { onEvent(CraftingUiEventSave.shared) }
                    .disabled(!state.canSave)
            }
            ToolbarItem(placement: .topBarTrailing) {
                Button { onEvent(CraftingUiEventOpenPublish.shared) } label: {
                    Text(L10n.string("crafting_publish")).font(.app(15, .bold))
                }
                    .neonProminent(isEnabled: state.canPublish)
                    .accessibilityHint(state.canPublish ? "" : L10n.string("crafting_publish_unavailable"))
            }
            ToolbarItem(placement: .principal) {
                VStack(spacing: 0) {
                    Text(L10n.string("crafting_title")).font(.app(16, .bold)).foregroundStyle(Color.textPrimary)
                        .lineLimit(1).minimumScaleFactor(0.7)
                    if let status = saveStatus {
                        Text(status).font(.caption2).foregroundStyle(Color.textMuted)
                    }
                }
                .accessibilityElement(children: .combine)
                .accessibilityAddTraits(.isHeader)
            }
        }
        .sheet(isPresented: Binding(
            get: { state.ai.isPromptOpen },
            set: { if !$0 { onEvent(CraftingUiEventDismissAiPrompt.shared) } }
        )) {
            AiPromptSheet(state: state, onEvent: onEvent)
                .presentationDetents([.medium, .large])
        }
        .sheet(isPresented: $showDrafts) {
            DraftsSheet(
                state: state,
                onOpen: { onEvent(CraftingUiEventOpenDraft(draftId: $0)); showDrafts = false },
                onNew: { onEvent(CraftingUiEventNewBoard.shared); showDrafts = false },
                onDelete: { onEvent(CraftingUiEventDeleteDraft(id: $0)) }
            )
            .presentationDetents([.medium, .large])
        }
        .sheet(isPresented: Binding(
            get: { state.publish != nil },
            set: { if !$0 { onEvent(CraftingUiEventDismissPublish.shared) } }
        )) {
            if let sheet = state.publish {
                PublishSheetView(state: state, sheet: sheet, onEvent: onEvent, onSignIn: {
                    onEvent(CraftingUiEventDismissPublish.shared)
                    onSignIn()
                })
                .presentationDetents([.medium, .large])
                .interactiveDismissDisabled(sheet.isPublishing)
                .sheet(isPresented: Binding(
                    get: { sheet.needsEmailVerification },
                    set: { if !$0 { onEvent(CraftingUiEventDismissEmailVerification.shared) } }
                )) {
                    EmailVerificationSheet(
                        onVerified: { onEvent(CraftingUiEventEmailVerified.shared) },
                        onCancel: { onEvent(CraftingUiEventDismissEmailVerification.shared) }
                    )
                }
            }
        }
    }

    private var saveStatus: String? {
        if state.isDirty { return L10n.string("crafting_unsaved") }
        if state.lastSavedAt != nil { return L10n.string("crafting_saved") }
        return nil
    }

    private var controls: some View {
        VStack(spacing: 12) {
            ToolBar(state: state, onEvent: onEvent)
            OptionsCard(state: state, onEvent: onEvent)
            // The title comes first: Colorize uses it.
            DetailsCard(state: state, onEvent: onEvent)
            AiToolsCard(state: state, onEvent: onEvent)
        }
    }
}

/// The line above the board. Its height never changes, so the board stays where it is while drawing.
private struct MessageLine: View {
    let state: CraftingUiState
    let onEvent: (CraftingUiEvent) -> Void
    @ScaledMetric private var twoLines: CGFloat = 40

    var body: some View {
        Group {
            if !state.ai.isRunning, state.ai.error != nil || state.ai.notice != nil {
                AiStatusView(state: state, onEvent: onEvent)
            } else {
                CheckLine(state: state, onEvent: onEvent)
            }
        }
        .lineLimit(2)
        .minimumScaleFactor(0.7)
        .frame(maxWidth: 560, alignment: .leading)
        .frame(height: max(48, twoLines))
    }
}

private struct CheckLine: View {
    let state: CraftingUiState
    let onEvent: (CraftingUiEvent) -> Void
    private var check: EditorCheck? { state.check }

    var body: some View {
        HStack(spacing: 10) {
            status.frame(maxWidth: .infinity, alignment: .leading)
            fixButton.lineLimit(1).fixedSize()
            guessButton
        }
    }

    private var status: some View {
        HStack(spacing: 6) {
            if let icon { Image(systemName: icon) }
            Text(text).font(.app(14, .semibold))
        }
        .foregroundStyle(color)
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private var fixButton: some View {
        if state.canAskAiHint {
            Button(L10n.string("crafting_ai_hint"), systemImage: "wand.and.stars") { onEvent(CraftingUiEventAskAiHint.shared) }
                .font(.app(13, .bold))
                .tint(.neonCyan)
                .disabled(state.ai.isRunning)
        }
    }

    @ViewBuilder private var guessButton: some View {
        if state.canShowGuessCells {
            Button(
                L10n.string(state.showsGuessCells ? "crafting_guess_hide" : "crafting_guess_show"),
                systemImage: state.showsGuessCells ? "eye.slash" : "eye"
            ) { onEvent(CraftingUiEventToggleGuessCells.shared) }
                .labelStyle(.iconOnly)
                .font(.app(17, .bold))
                .frame(minWidth: 44, minHeight: 44)
                .tint(.gameGold)
                .disabled(state.ai.isRunning)
        }
    }

    private var icon: String? {
        switch check?.status {
        case .solvable: return "checkmark.circle.fill"
        case .ambiguous, .emptyLines: return "exclamationmark.triangle.fill"
        default: return nil
        }
    }

    private var color: Color {
        switch check?.status {
        case .solvable: return .brightGreen
        case .ambiguous, .emptyLines: return .gameGold
        default: return .textMuted
        }
    }

    private var text: String {
        guard let check else { return L10n.string("crafting_check_running") }
        switch check.status {
        case .empty: return L10n.string("crafting_check_empty")
        case .solvable: return L10n.string("crafting_check_ok")
        case .emptyLines: return L10n.format("crafting_check_empty_lines", Int(check.emptyLineCount))
        case .ambiguous: return L10n.string("crafting_check_ambiguous")
        }
    }
}

/// The drawing surface: a light "paper" board (palette 0) so black and dark colours stay visible.
private struct EditorBoard: View {
    let state: CraftingUiState
    let onEvent: (CraftingUiEvent) -> Void

    @State private var lastCell: (Int, Int)?
    private let patternSetting = ColorPatternsReader()
    @Environment(\.accessibilityVoiceOverEnabled) private var voiceOverOn
    @Environment(\.accessibilitySwitchControlEnabled) private var switchControlOn

    var body: some View {
        let size = Int(state.size)
        let cells = state.cells.map { $0.map(\.intValue) }
        let palette = state.paletteArgb.map { Color(argb: $0.int64Value) }
        let unresolved = Set(state.guessCells.map { Int(truncating: $0) })
        let emptyRows = Set(state.markedEmptyRows.map { Int(truncating: $0) })
        let emptyCols = Set(state.markedEmptyCols.map { Int(truncating: $0) })
        let changed: Set<Int> = Set(state.ai.changedCells.map { Int(truncating: $0) })
        // Shapes only tell colours apart, so a one-colour drawing needs none.
        let patterns = patternSetting.isEnabled && state.isColored
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height)
            let cell = side / CGFloat(size)
            Canvas { ctx, _ in
                let gap: CGFloat = size > 20 ? 0.5 : 1
                for r in 0..<size {
                    for c in 0..<size {
                        let v = cells[r][c]
                        let colour = v > 0 ? (v < palette.count ? palette[v] : .black) : (palette.first ?? .white)
                        let rect = CGRect(x: CGFloat(c) * cell + gap, y: CGFloat(r) * cell + gap, width: cell - 2 * gap, height: cell - 2 * gap)
                        ctx.fill(Path(rect), with: .color(colour))
                        if v == 0, emptyRows.contains(r) || emptyCols.contains(c) {
                            ctx.fill(Path(rect), with: .color(Color(hex: 0xFFC83D).opacity(0.45)))
                        }
                        if patterns, v > 0 {
                            PaletteGlyph.draw(v, in: rect.insetBy(dx: cell * 0.28, dy: cell * 0.28), color: PaletteGlyph.contrast(on: colour), context: &ctx)
                        }
                        if changed.contains(r * size + c) {
                            ctx.stroke(Path(rect.insetBy(dx: max(1, cell * 0.06), dy: max(1, cell * 0.06))), with: .color(aiChangedMark), lineWidth: max(2, cell * 0.12))
                        }
                        if unresolved.contains(r * size + c) {
                            let centre = CGPoint(x: rect.midX, y: rect.midY)
                            ctx.fill(Path(ellipseIn: CGRect(x: centre.x - cell * 0.22, y: centre.y - cell * 0.22, width: cell * 0.44, height: cell * 0.44)), with: .color(.white))
                            ctx.fill(Path(ellipseIn: CGRect(x: centre.x - cell * 0.16, y: centre.y - cell * 0.16, width: cell * 0.32, height: cell * 0.32)), with: .color(Color(hex: 0xFF5A1F)))
                        }
                    }
                }
                // Thicker lines every 5 cells, like the game board.
                var major = Path()
                for i in stride(from: 5, to: size, by: 5) {
                    let p = CGFloat(i) * cell
                    major.move(to: CGPoint(x: p, y: 0)); major.addLine(to: CGPoint(x: p, y: side))
                    major.move(to: CGPoint(x: 0, y: p)); major.addLine(to: CGPoint(x: side, y: p))
                }
                ctx.stroke(major, with: .color(Color(hex: 0x008C7A)), lineWidth: 1.5)
            }
            .frame(width: side, height: side)
            .background(Color(hex: 0xB8B8C0))
            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 8, style: .continuous).stroke(Color.borderDark, lineWidth: 1))
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        let r = min(max(Int(value.location.y / cell), 0), size - 1)
                        let c = min(max(Int(value.location.x / cell), 0), size - 1)
                        if let last = lastCell {
                            if last != (r, c) {
                                lastCell = (r, c)
                                onEvent(CraftingUiEventStrokeMove(row: Int32(r), col: Int32(c)))
                            }
                        } else {
                            lastCell = (r, c)
                            onEvent(CraftingUiEventStrokeStart(row: Int32(r), col: Int32(c)))
                        }
                    }
                    .onEnded { _ in
                        lastCell = nil
                        onEvent(CraftingUiEventStrokeEnd.shared)
                    }
            )
            .accessibilityHidden(true)
            .overlay {
                if state.ai.isRunning {
                    AiBoardProgress(ai: state.ai, onEvent: onEvent)
                } else if voiceOverOn || switchControlOn {
                    cellNodes(cells: cells, cell: cell, changed: changed, unresolved: unresolved)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .accessibilityElement(children: .contain)
            .accessibilityLabel(L10n.format("crafting_board_a11y", size, size, Int(state.filledCount))
                + (changed.isEmpty ? "" : ". " + L10n.format("crafting_ai_changed_a11y", changed.count)))
        }
    }

    /// Invisible VoiceOver elements, one per cell ("Row 3, column 2" with its colour); activating one uses the
    /// current tool like a touch. They take no touches, so drawing is unchanged (as on the game board).
    private func cellNodes(cells: [[Int]], cell: CGFloat, changed: Set<Int>, unresolved: Set<Int>) -> some View {
        let size = cells.count
        let paletteHex = Array(state.palette.dropFirst())
        return ZStack(alignment: .topLeading) {
            ForEach(0..<(size * size), id: \.self) { index in
                let row = index / size, col = index % size
                Rectangle().fill(.clear)
                    .accessibilityElement()
                    .accessibilityLabel(BoardSpeech.cellPosition(row: row, col: col))
                    .accessibilityValue(BoardSpeech.cellState(cells[row][col], paletteHex: paletteHex)
                        + (changed.contains(index) ? ", " + L10n.string("crafting_cell_changed") : "")
                        + (unresolved.contains(index) ? ", " + L10n.string("crafting_cell_unresolved") : ""))
                    .accessibilityAddTraits(.isButton)
                    .accessibilityAction {
                        onEvent(CraftingUiEventStrokeStart(row: Int32(row), col: Int32(col)))
                        onEvent(CraftingUiEventStrokeEnd.shared)
                    }
                    .frame(width: cell, height: cell)
                    .position(x: (CGFloat(col) + 0.5) * cell, y: (CGFloat(row) + 0.5) * cell)
            }
        }
        .allowsHitTesting(false)
    }
}

/// Tools, mirror, undo/redo, clear and the colour palette on one glass card.
private struct ToolBar: View {
    let state: CraftingUiState
    let onEvent: (CraftingUiEvent) -> Void
    private let patternSetting = ColorPatternsReader()
    /// The name of the button under a long press, shown for a moment.
    @State private var hint: String?
    @State private var isConfirmingClear = false
    @State private var isPickingColor = false

    var body: some View {
        VStack(spacing: 12) {
            HStack(spacing: 0) {
                tool(.pen, "pencil", "crafting_tool_pen")
                Spacer(minLength: 0)
                tool(.eraser, "eraser", "crafting_tool_eraser")
                Spacer(minLength: 0)
                tool(.fill, "drop.fill", "crafting_tool_fill")
                Spacer(minLength: 0)
                tool(.row, "arrow.left.and.right.square.fill", "crafting_tool_row")
                Spacer(minLength: 0)
                tool(.column, "arrow.up.and.down.square.fill", "crafting_tool_column")
                Spacer(minLength: 0)
                mirrorButton
            }
            HStack(spacing: 4) {
                iconButton("arrow.uturn.backward", "crafting_undo", enabled: state.canUndo) { onEvent(CraftingUiEventUndo.shared) }
                iconButton("arrow.uturn.forward", "crafting_redo", enabled: state.canRedo) { onEvent(CraftingUiEventRedo.shared) }
                Spacer(minLength: 4)
                iconButton("trash", "crafting_clear", enabled: state.filledCount > 0, tint: .dangerRed) { isConfirmingClear = true }
                    .confirmationDialog(L10n.string("crafting_clear_title"), isPresented: $isConfirmingClear, titleVisibility: .visible) {
                        Button(L10n.string("crafting_clear_confirm"), role: .destructive) { onEvent(CraftingUiEventClear.shared) }
                        Button(L10n.string("common_cancel"), role: .cancel) {}
                    } message: {
                        Text(L10n.string("crafting_clear_message"))
                    }
            }
            if state.isColored {
                // The + stays in view beside the scrolling colours.
                HStack(spacing: 6) {
                    if state.canAddColor {
                        Button { isPickingColor = true } label: {
                            Image(systemName: "plus")
                                .font(.system(size: 16, weight: .bold))
                                .foregroundStyle(Color.neonCyan)
                                .frame(width: 36, height: 36)
                                .background(Color.surfaceVariantDark, in: Circle())
                                .overlay(Circle().stroke(Color.neonCyan, lineWidth: 1))
                                .frame(minWidth: 44, minHeight: 44)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(L10n.string("crafting_add_color"))
                    }
                    ScrollViewReader { proxy in
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 10) {
                                ForEach(1..<state.paletteArgb.count, id: \.self) { index in
                                    let selected = index == Int(state.selectedColor) && state.tool != .eraser
                                    Button { onEvent(CraftingUiEventSelectColor(index: Int32(index))) } label: {
                                        Circle()
                                            .fill(Color(argb: state.paletteArgb[index].int64Value))
                                            .frame(width: 36, height: 36)
                                            .overlay {
                                                if patternSetting.isEnabled {
                                                    Canvas { ctx, canvas in
                                                        PaletteGlyph.draw(index, in: CGRect(origin: .zero, size: canvas), color: PaletteGlyph.contrast(on: Color(argb: state.paletteArgb[index].int64Value)), context: &ctx)
                                                    }
                                                    .frame(width: 16, height: 16)
                                                }
                                            }
                                            .overlay(Circle().stroke(selected ? Color.neonCyan : Color.borderDark, lineWidth: selected ? 3 : 1))
                                            .frame(minWidth: 44, minHeight: 44)
                                    }
                                    .buttonStyle(.plain)
                                    .accessibilityLabel(BoardSpeech.colorLabel(index, paletteHex: Array(state.palette.dropFirst())))
                                    .accessibilityAddTraits(selected ? .isSelected : [])
                                }
                            }
                        }
                        // A colour just added sits at the end: show it.
                        .onChange(of: state.paletteArgb.count) { old, new in
                            if new > old { withAnimation { proxy.scrollTo(new - 1, anchor: .trailing) } }
                        }
                    }
                }
                .sheet(isPresented: $isPickingColor) {
                    ColorPickerSheet(initial: state.paletteArgb[selectedIndex].int64Value) { hex in
                        isPickingColor = false
                        onEvent(CraftingUiEventAddColor(hex: hex))
                    }
                }
                if state.canRemoveColor, state.tool != .eraser {
                    Button { onEvent(CraftingUiEventRemoveSelectedColor.shared) } label: {
                        HStack(spacing: 8) {
                            Circle().fill(Color(argb: state.paletteArgb[selectedIndex].int64Value)).frame(width: 14, height: 14)
                            Text(L10n.string("crafting_remove_color")).font(.app(13, .semibold)).foregroundStyle(Color.textSecondary)
                        }
                        .frame(maxWidth: .infinity, minHeight: 36, alignment: .leading)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .padding(12)
        .appGlass(in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .overlay(alignment: .top) {
            if let hint {
                Text(hint)
                    .font(.app(14, .semibold))
                    .foregroundStyle(Color.textPrimary)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 8)
                    .background(Color.surfaceVariantDark, in: Capsule())
                    .overlay(Capsule().strokeBorder(Color.neonCyan.opacity(0.6), lineWidth: 1))
                    .offset(y: -44)
                    .transition(.opacity.combined(with: .scale(scale: 0.9)))
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
            }
        }
        .animation(.easeOut(duration: 0.15), value: hint)
        .task(id: hint) {
            guard hint != nil, (try? await Task.sleep(for: .seconds(1.6))) != nil else { return }
            hint = nil
        }
    }

    private var selectedIndex: Int { min(max(Int(state.selectedColor), 1), state.paletteArgb.count - 1) }

    /// Tap runs [action]; a long press names the button instead.
    private func hintButton(_ key: String, isEnabled: Bool = true, action: @escaping () -> Void, @ViewBuilder label: () -> some View) -> some View {
        label()
            .contentShape(Rectangle())
            .onTapGesture { if isEnabled { action() } }
            .onLongPressGesture(minimumDuration: 0.35) { hint = L10n.string(key) }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(L10n.string(key))
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { if isEnabled { action() } }
            .disabled(!isEnabled && UIAccessibility.isVoiceOverRunning)
    }

    private func tool(_ tool: EditorTool, _ symbol: String, _ key: String) -> some View {
        let selected = state.tool == tool
        return hintButton(key) { onEvent(CraftingUiEventSelectTool(tool: tool)) } label: {
            Image(systemName: symbol)
                .font(.system(size: 18, weight: .semibold))
                .frame(width: 44, height: 44)
                .foregroundStyle(selected ? Color.neonCyan : Color.textPrimary)
                .background(selected ? Color.neonCyan.opacity(0.18) : .clear, in: Circle())
        }
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private var mirrorButton: some View {
        let mirror = state.mirror
        let on = mirror != .off
        let next: MirrorMode = switch mirror {
        case .off: .horizontal
        case .horizontal: .vertical
        case .vertical: .both
        case .both: .off
        }
        let key = switch mirror {
        case .off: "crafting_mirror_off"
        case .horizontal: "crafting_mirror_horizontal"
        case .vertical: "crafting_mirror_vertical"
        case .both: "crafting_mirror_both"
        }
        let symbol = switch mirror {
        case .vertical: "arrow.up.and.down.righttriangle.up.righttriangle.down"
        case .both: "square.grid.2x2"
        default: "arrow.left.and.right.righttriangle.left.righttriangle.right"
        }
        return hintButton(key) { onEvent(CraftingUiEventSetMirror(mirror: next)) } label: {
            Image(systemName: symbol)
                .font(.system(size: 17, weight: .semibold))
                .frame(width: 44, height: 44)
                .foregroundStyle(on ? Color.neonCyan : Color.textPrimary)
                .background(on ? Color.neonCyan.opacity(0.18) : .clear, in: Circle())
        }
        // Four states behind one button: every change says which one is on now.
        .onChange(of: mirror) { hint = L10n.string(key) }
    }

    private func iconButton(_ symbol: String, _ key: String, enabled: Bool, tint: Color = .textPrimary, action: @escaping () -> Void) -> some View {
        hintButton(key, isEnabled: enabled, action: action) {
            Image(systemName: symbol)
                .font(.system(size: 17, weight: .semibold))
                .frame(width: 44, height: 44)
        }
        .foregroundStyle(enabled ? tint : Color.textMuted.opacity(0.5))
    }
}

private struct OptionsCard: View {
    let state: CraftingUiState
    let onEvent: (CraftingUiEvent) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Picker("", selection: Binding(
                get: { state.isColored },
                set: { onEvent(CraftingUiEventSetColored(colored: $0)) }
            )) {
                Text(L10n.string("crafting_mode_mono")).tag(false)
                Text(L10n.string("crafting_mode_color")).tag(true)
            }
            .pickerStyle(.segmented)

            Text(L10n.string("crafting_size")).font(.footnote).foregroundStyle(Color.textSecondary)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(state.sizeOptions.map(\.intValue).filter { Shop.isOpen || !state.isLocked(size: Int32($0)) }, id: \.self) { n in
                        let selected = n == Int(state.size)
                        let locked = state.isLocked(size: Int32(n))
                        Button { onEvent(CraftingUiEventSetSize(size: Int32(n))) } label: {
                            HStack(spacing: 4) {
                                if locked { Image(systemName: "lock.fill").font(.caption).foregroundStyle(Color.gameGold) }
                                Text("\(n)×\(n)").font(.app(14, .semibold))
                            }
                            .foregroundStyle(selected ? Color.onNeon : (locked ? Color.textMuted : Color.textPrimary))
                            .padding(.horizontal, 12)
                            .frame(minHeight: 44)
                            .background(selected ? Color.neonCyan : Color.surfaceVariantDark, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(locked ? L10n.format("crafting_pro_size", n, n) : "\(n)×\(n)")
                        .accessibilityAddTraits(selected ? .isSelected : [])
                    }
                }
            }
        }
        .padding(12)
        .background(Color.surfaceDark, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

private struct DetailsCard: View {
    let state: CraftingUiState
    let onEvent: (CraftingUiEvent) -> Void

    var body: some View {
        VStack(spacing: 10) {
            SyncedTextField(placeholder: L10n.string("crafting_title_hint"), value: state.title) {
                onEvent(CraftingUiEventSetTitle(title: $0))
            }
            .fieldBox()
            SyncedTextField(placeholder: L10n.string("crafting_description_hint"), value: state.description_, axis: .vertical) {
                onEvent(CraftingUiEventSetDescription(description: $0))
            }
            .lineLimit(2...4)
            .fieldBox()
        }
        .padding(12)
        .background(Color.surfaceDark, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

private struct DraftsSheet: View {
    let state: CraftingUiState
    let onOpen: (String) -> Void
    let onNew: () -> Void
    let onDelete: (String) -> Void
    @State private var deleting: CraftDraftItem?

    private func detail(_ d: CraftDraftItem) -> String {
        let saved = Date(timeIntervalSince1970: Double(d.updatedAt) / 1000)
        return "\(d.size)×\(d.size) · " + saved.formatted(.dateTime.day().month(.abbreviated).hour().minute().locale(L10n.locale))
    }

    var body: some View {
        NavigationStack {
            Group {
                if state.drafts.isEmpty {
                    Text(L10n.string("crafting_drafts_empty"))
                        .foregroundStyle(Color.textSecondary)
                        .multilineTextAlignment(.center)
                        .padding(32)
                } else {
                    List {
                        ForEach(state.drafts, id: \.id) { d in
                            Button { onOpen(d.id) } label: {
                                HStack(spacing: 12) {
                                    DraftPreview(draft: d).frame(width: 48, height: 48)
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(d.title.isEmpty ? L10n.string("crafting_untitled") : d.title)
                                            .font(.app(15, .semibold)).foregroundStyle(Color.textPrimary).lineLimit(1)
                                        Text(detail(d))
                                            .font(.caption).foregroundStyle(Color.textMuted)
                                    }
                                    Spacer()
                                    if d.id == state.draftId { Image(systemName: "checkmark").foregroundStyle(Color.neonCyan) }
                                    Button { deleting = d } label: {
                                        Image(systemName: "trash").foregroundStyle(Color.dangerRed).frame(width: 44, height: 44)
                                    }
                                    .buttonStyle(.borderless)
                                    .accessibilityLabel(L10n.string("crafting_delete"))
                                }
                            }
                            .swipeActions {
                                Button(L10n.string("crafting_delete"), systemImage: "trash") { deleting = d }.tint(.dangerRed)
                            }
                        }
                    }
                }
            }
            .alert(L10n.string("crafting_delete_title"), isPresented: Binding(get: { deleting != nil }, set: { if !$0 { deleting = nil } }), presenting: deleting) { d in
                Button(L10n.string("crafting_delete"), role: .destructive) { onDelete(d.id) }
                Button(L10n.string("common_cancel"), role: .cancel) {}
            } message: { _ in
                Text(L10n.string("crafting_delete_message"))
            }
            .navigationTitle(L10n.string("crafting_drafts"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(L10n.string("crafting_new"), systemImage: "plus", action: onNew)
                }
            }
        }
    }
}

private struct DraftPreview: View {
    let draft: CraftDraftItem

    var body: some View {
        let size = Int(draft.size)
        let cells = draft.cells.map { $0.map(\.intValue) }
        let palette = draft.paletteArgb.map { Color(argb: $0.int64Value) }
        Canvas { ctx, canvasSize in
            let cell = canvasSize.width / CGFloat(size)
            ctx.fill(Path(CGRect(origin: .zero, size: canvasSize)), with: .color(palette.first ?? .white))
            for r in 0..<size {
                for c in 0..<size where cells[r][c] > 0 {
                    let v = cells[r][c]
                    ctx.fill(Path(CGRect(x: CGFloat(c) * cell, y: CGFloat(r) * cell, width: cell, height: cell)), with: .color(v < palette.count ? palette[v] : .black))
                }
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 6, style: .continuous))
        .accessibilityHidden(true)
    }
}

/// Title and description, then `POST /puzzles`; shows the sign-in prompt for guests and the result.
private struct PublishSheetView: View {
    let state: CraftingUiState
    let sheet: PublishSheet
    let onEvent: (CraftingUiEvent) -> Void
    let onSignIn: () -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    if sheet.publishedId != nil {
                        HStack(alignment: .firstTextBaseline, spacing: 8) {
                            Image(systemName: "checkmark.circle.fill").foregroundStyle(Color.brightGreen)
                            Text(L10n.string("crafting_published"))
                                .foregroundStyle(Color.textPrimary)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .accessibilityElement(children: .combine)
                        primary(L10n.string("crafting_publish_done")) { onEvent(CraftingUiEventDismissPublish.shared) }
                    } else if !state.isSignedIn {
                        Text(L10n.string("crafting_publish_sign_in")).foregroundStyle(Color.textSecondary)
                        primary(L10n.string("crafting_publish_sign_in_button"), action: onSignIn)
                    } else {
                        HStack(spacing: 12) {
                            BoardThumb(state: state).frame(width: 72, height: 72)
                            VStack(alignment: .leading, spacing: 6) {
                                Text(L10n.string("crafting_publish_hint")).font(.footnote).foregroundStyle(Color.textSecondary)
                                if let made = state.madeWith { MadeWithLabel(made: made) }
                            }
                        }
                        VStack(alignment: .leading, spacing: 4) {
                            SyncedTextField(placeholder: L10n.string("crafting_title_hint"), value: state.title) {
                                onEvent(CraftingUiEventSetTitle(title: $0))
                            }
                            .fieldBox()
                            if !state.hasTitle {
                                Text(L10n.string("crafting_publish_needs_title")).font(.caption).foregroundStyle(Color.textMuted)
                            }
                        }
                        SyncedTextField(placeholder: L10n.string("crafting_description_hint"), value: state.description_, axis: .vertical) {
                            onEvent(CraftingUiEventSetDescription(description: $0))
                        }
                        .lineLimit(2...4)
                        .fieldBox()
                        if let error = sheet.error {
                            Text(error.message()).foregroundStyle(.red).accessibilityAddTraits(.updatesFrequently)
                        }
                        Button { onEvent(CraftingUiEventPublish.shared) } label: {
                            Group {
                                if sheet.isPublishing { ProgressView().tint(Color.neonCyan) }
                                else { Text(L10n.string("crafting_publish")).font(.app(16, .bold)) }
                            }
                            .frame(maxWidth: .infinity, minHeight: 32)
                        }
                        .neonProminent(isEnabled: state.hasTitle && !sheet.isPublishing)
                    }
                }
                .padding(20)
            }
            .navigationTitle(L10n.string("crafting_publish_title"))
            .navigationBarTitleDisplayMode(.inline)
        }
    }

    private func primary(_ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title).font(.app(16, .bold)).frame(maxWidth: .infinity, minHeight: 32)
        }
        .neonProminent()
    }
}

extension View {
    /// The cyan main button; switched off, its label stays readable instead of dark on dark.
    func neonProminent(isEnabled: Bool = true) -> some View {
        buttonStyle(.borderedProminent)
            .tint(.neonCyan)
            .foregroundStyle(isEnabled ? Color.onNeon : Color.textSecondary)
            .disabled(!isEnabled)
    }
}

private struct BoardThumb: View {
    let state: CraftingUiState

    var body: some View {
        let size = Int(state.size)
        let cells = state.cells.map { $0.map(\.intValue) }
        let palette = state.paletteArgb.map { Color(argb: $0.int64Value) }
        Canvas { ctx, canvasSize in
            let cell = canvasSize.width / CGFloat(size)
            ctx.fill(Path(CGRect(origin: .zero, size: canvasSize)), with: .color(.white))
            for r in 0..<size {
                for c in 0..<size where cells[r][c] > 0 {
                    let v = cells[r][c]
                    ctx.fill(Path(CGRect(x: CGFloat(c) * cell, y: CGFloat(r) * cell, width: cell, height: cell)), with: .color(v < palette.count ? palette[v] : .black))
                }
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
        .accessibilityHidden(true)
    }
}

/// A text field over shared state: typing goes to a local buffer and is sent on every change, and
/// the shared value only replaces the buffer while the field isn't focused. A plain Binding to the
/// ViewModel state drops keystrokes when updates arrive after the next key.
struct SyncedTextField: View {
    let placeholder: String
    let value: String
    var axis: Axis = .horizontal
    var autoFocus = false
    let onChange: (String) -> Void

    @State private var text = ""
    @FocusState private var focused: Bool

    var body: some View {
        TextField(placeholder, text: $text, axis: axis)
            .focused($focused)
            .onAppear {
                text = value
                if autoFocus { focused = true }
            }
            .onChange(of: text) { _, new in if new != value { onChange(new) } }
            .onChange(of: value) { _, new in if !focused && new != text { text = new } }
    }
}

extension View {
    /// The app's text field look; the system's rounded border is a hairline that all but vanishes on a card.
    func fieldBox() -> some View {
        padding(.horizontal, 14)
            .padding(.vertical, 12)
            .background(Color.surfaceVariantDark, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(Color.borderDark, lineWidth: 1.5))
    }
}
