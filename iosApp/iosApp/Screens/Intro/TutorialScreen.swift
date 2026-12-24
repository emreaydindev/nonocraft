import Shared
import SwiftUI

/// Five-step interactive tutorial: drag to fill, mark the gap, columns, coloured groups, then hearts, hints and crystals.
struct TutorialScreen: View {
    let onFinished: (_ isSkipped: Bool) -> Void

    private enum Tool { case fill, cross, purple, gold }
    fileprivate enum CellState { case empty, cyan, purple, gold, cross }

    @State private var page = 0
    @State private var selectedTool: Tool = .fill
    @State private var grid1: [CellState] = Array(repeating: .empty, count: 4)
    @State private var grid2: [CellState] = [.cyan, .empty, .cyan, .cyan, .cyan]
    /// 3×3 plus sign; the middle row is done, the column clue asks for the squares above and below.
    @State private var gridColumns: [CellState] = [.empty, .empty, .empty, .cyan, .cyan, .cyan, .empty, .empty, .empty]
    @State private var grid3: [CellState] = Array(repeating: .empty, count: 5)

    private static let steps = ["1", "2", "columns", "3", "4"]
    /// The colour step: this many purple squares, then gold ones.
    private static let purpleCount = 3
    private static let lastPage = steps.count - 1
    private let successGreen = Color.neonCyan
    private let wrongToolHaptic = UINotificationFeedbackGenerator()
    @Environment(\.appPreferences) private var preferences

    var body: some View {
        ScreenBackground {
            // A fixed page; scrolls at accessibility text sizes.
            LargeTextScrollView {
                VStack(spacing: 0) {
                    header
                    stepText
                        // Full height for long text at large sizes; the page scrolls instead of truncating it.
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(minHeight: 130, alignment: .top)

                    stepContent
                        .frame(maxWidth: .infinity, minHeight: 120, maxHeight: .infinity)

                    if page == Self.lastPage {
                        Button(action: { onFinished(false) }) {
                            Text(L10n.string("common_start"))
                                .font(.app(15, .semibold))
                                .foregroundColor(.onNeon)
                                .frame(maxWidth: .infinity)
                                .frame(minHeight: 52)
                                .background(successGreen)
                                .clipShape(RoundedRectangle(cornerRadius: 16))
                        }
                        .buttonStyle(.plain)
                        .padding(24)
                    } else {
                        toolRow
                            .padding(.bottom, 50)
                    }
                }
            }
            .readableWidth()
        }
        .toolbar(.hidden, for: .navigationBar)
    }

    private var header: some View {
        HStack {
            HStack(spacing: 6) {
                ForEach(Self.steps.indices, id: \.self) { index in
                    Circle()
                        .fill(index == page ? Color.neonCyan : Color.surfaceVariantDark)
                        .frame(width: index == page ? 8 : 6, height: index == page ? 8 : 6)
                }
            }
            .accessibilityHidden(true)
            Spacer()
            Button(action: { onFinished(true) }) {
                Text(L10n.string("common_skip"))
                    .font(.app(12))
                    .foregroundColor(.textSecondary)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 7)
                    .background(Color.surfaceDark)
                    .clipShape(Capsule())
                    .overlay(Capsule().stroke(Color.borderDark, lineWidth: 1))
                    .frame(minHeight: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .opacity(page == Self.lastPage ? 0 : 1)
            .disabled(page == Self.lastPage)
            .accessibilityHidden(page == Self.lastPage)
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 14)
    }

    private var stepText: some View {
        VStack(spacing: 0) {
            Text(L10n.format("tutorial_step", page + 1, Self.steps.count))
                .font(.app(11))
                .kerning(1.5)
                .foregroundColor(.neonCyan.opacity(0.7))
            Text(L10n.string("tutorial_\(Self.steps[page])_title"))
                .font(.app(20, .bold))
                .foregroundColor(.textPrimary)
                .padding(.top, 2)
            Text(L10n.string("tutorial_\(Self.steps[page])_body"))
                .font(.app(15))
                .lineSpacing(3)
                .foregroundColor(.textSecondary)
                .multilineTextAlignment(.center)
                .padding(.top, 6)
        }
        .padding(.horizontal, 24)
        .id(page)
        .transition(.opacity)
    }

    @ViewBuilder
    private var stepContent: some View {
        switch page {
        case 0:
            HStack(spacing: 0) {
                Text("4").font(.app(24, .bold)).foregroundColor(.textPrimary)
                    .accessibilityLabel(L10n.format("tutorial_row_clue", "4"))
                SlideRow(cells: grid1, handCell: grid1.firstIndex(of: .empty), onSlideOver: fillStep1)
            }
        case 1:
            HStack(spacing: 0) {
                HStack(spacing: 10) {
                    Text("1")
                    Text("3")
                }
                .font(.app(18, .bold))
                .foregroundColor(.textPrimary)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(L10n.format("tutorial_row_clue", "1, 3"))
                TapBoard(columns: grid2.count, rows: 1, onTap: crossStep2) {
                    HStack(spacing: 4) {
                        ForEach(grid2.indices, id: \.self) { index in
                            TutorialCell(state: grid2[index])
                                .spoken(index: index, state: grid2[index]) { crossStep2(index) }
                        }
                    }
                    .overlay(alignment: .topLeading) {
                        if grid2[1] == .empty, selectedTool == .cross { PointingHand().offset(x: 72, y: 20) }
                    }
                }
            }
        case 2:
            columnsBoard
        case 3:
            HStack(spacing: 0) {
                HStack(spacing: 10) {
                    Text("3").foregroundColor(.purpleAccent)
                    Text("2").foregroundColor(.gameGold)
                }
                .font(.app(18, .bold))
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(L10n.format(
                    "tutorial_row_clue",
                    L10n.format("board_clue_part", 3, L10n.string("color_purple")) + ", "
                        + L10n.format("board_clue_part", 2, L10n.string("color_gold"))
                ))
                SlideRow(
                    cells: grid3, handCell: needsGold || needsPurple ? nil : grid3.firstIndex(of: .empty),
                    onWrong: wrongToolError, onSlideOver: fillStep3
                )
            }
        default:
            goodToKnow
        }
    }

    private var columnsBoard: some View {
        let clues = ["1", "3", "1"]
        // The clues sit in the board's own margin, so the squares start where the touches are counted from.
        return TapBoard(columns: 3, rows: 3, onTap: fillColumn) {
            VStack(spacing: 4) {
                ForEach(clues.indices, id: \.self) { row in
                    HStack(spacing: 4) {
                        ForEach(clues.indices, id: \.self) { col in
                            let index = row * 3 + col
                            TutorialCell(state: gridColumns[index])
                                .spoken(index: index, state: gridColumns[index]) { fillColumn(index) }
                        }
                    }
                    .overlay(alignment: .leading) {
                        Text(clues[row])
                            .foregroundColor(.textMuted)
                            .offset(x: -24)
                            .accessibilityLabel(L10n.format("tutorial_row_clue", clues[row]))
                    }
                }
            }
            .overlay(alignment: .top) {
                HStack(spacing: 4) {
                    ForEach(clues.indices, id: \.self) { col in
                        Text(clues[col])
                            .foregroundColor(col == 1 ? .neonCyan : .textMuted)
                            .frame(width: 50)
                            .accessibilityLabel(L10n.format("tutorial_column_clue", clues[col]))
                    }
                }
                .offset(y: -28)
            }
            .overlay(alignment: .topLeading) {
                if let target = [1, 7].first(where: { gridColumns[$0] == .empty }) {
                    PointingHand().offset(x: CGFloat(target % 3) * 54 + 20, y: CGFloat(target / 3) * 54 + 22)
                }
            }
        }
        .font(.app(18, .bold))
    }

    private var goodToKnow: some View {
        VStack(alignment: .leading, spacing: 20) {
            fact("heart.fill", .dangerRed, "hearts")
            fact("lightbulb.fill", .gameGold, "hints")
            fact("diamond.fill", .neonCyan, "crystals")
        }
        .padding(.horizontal, 28)
    }

    private func fact(_ icon: String, _ tint: Color, _ key: String) -> some View {
        HStack(spacing: 16) {
            Image(systemName: icon)
                .font(.system(size: 22, weight: .semibold))
                .foregroundStyle(tint)
                .frame(width: 52, height: 52)
                .background(tint.opacity(0.14), in: Circle())
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(L10n.string("tutorial_\(key)_title")).font(.app(16, .bold)).foregroundStyle(Color.textPrimary)
                Text(L10n.string("tutorial_\(key)_body")).font(.app(14)).foregroundStyle(Color.textSecondary)
            }
            .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
        .accessibilityElement(children: .combine)
    }

    private var toolRow: some View {
        HStack(spacing: 16) {
            // Only the steps with a choice show tools; the others just fill.
            if page == 1 {
                toolButton(.cross, tint: .textPrimary, label: L10n.string("game_cross_tool"), showsHand: selectedTool != .cross) {
                    Text("✕").font(.system(size: 24, weight: .bold)).foregroundColor(.dangerRed)
                }
                toolButton(.fill, tint: .neonCyan, label: L10n.string("game_fill")) { swatch(.neonCyan) }
            } else if page == 3 {
                toolButton(.purple, tint: .purpleAccent, label: L10n.string("tutorial_tool_purple"), showsHand: needsPurple) { swatch(.purpleAccent) }
                toolButton(.gold, tint: .gameGold, label: L10n.string("tutorial_tool_gold"), showsHand: needsGold) { swatch(.gameGold) }
            }
        }
        .frame(minHeight: 54)
    }

    /// The purple squares are done and gold isn't picked yet: the hand points at the gold button.
    private var needsGold: Bool { isPurpleDone && !isGoldDone && selectedTool != .gold }
    private var needsPurple: Bool { isGoldDone && !isPurpleDone && selectedTool != .purple }
    private var isPurpleDone: Bool { !grid3.prefix(Self.purpleCount).contains(.empty) }
    private var isGoldDone: Bool { !grid3.dropFirst(Self.purpleCount).contains(.empty) }

    private func swatch(_ color: Color) -> some View {
        RoundedRectangle(cornerRadius: 4).fill(color).frame(width: 24, height: 24)
    }

    private func toolButton<Content: View>(
        _ tool: Tool, tint: Color, label: String, showsHand: Bool = false, @ViewBuilder content: () -> Content
    ) -> some View {
        let isSelected = selectedTool == tool
        return Button {
            selectedTool = tool
        } label: {
            content()
                .frame(width: 54, height: 54)
                .background(isSelected && tool != .cross ? tint.opacity(0.2) : .clear)
                .clipShape(Circle())
                .overlay(Circle().stroke(isSelected ? tint : Color.borderDark, lineWidth: 2))
        }
        .buttonStyle(.plain)
        .overlay(alignment: .bottomTrailing) { if showsHand { PointingHand().offset(x: 12, y: 16) } }
        .accessibilityLabel(label)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }

    // MARK: - Step logic (same rules as Android)

    private func fillStep1(_ index: Int) -> Bool {
        guard grid1[index] == .empty else { return true }
        grid1[index] = .cyan
        if !grid1.contains(.empty) { advance(to: 1, after: 0.6) }
        return true
    }

    private func crossStep2(_ index: Int) {
        guard grid2[index] == .empty else { return }
        guard selectedTool == .cross else { return wrongToolError() }
        grid2[index] = .cross
        advance(to: 2, after: 0.8)
    }

    private func fillColumn(_ index: Int) {
        guard gridColumns[index] == .empty else { return }
        guard index == 1 || index == 7 else { return wrongToolError() }
        gridColumns[index] = .cyan
        if gridColumns[1] == .cyan && gridColumns[7] == .cyan { advance(to: 3, after: 0.6) }
    }

    /// False for a square the colour in hand can't fill.
    private func fillStep3(_ index: Int) -> Bool {
        guard grid3[index] == .empty else { return true }
        guard selectedTool == (index < Self.purpleCount ? .purple : .gold) else { return false }
        grid3[index] = index < Self.purpleCount ? .purple : .gold
        if !grid3.contains(.empty) { advance(to: 4, after: 0.6) }
        return true
    }

    /// Settings › Vibration switches this off too.
    private func wrongToolError() {
        if preferences.vibration { wrongToolHaptic.notificationOccurred(.error) }
    }

    private func advance(to nextPage: Int, after delay: Double) {
        Task {
            try? await Task.sleep(for: .seconds(delay))
            withAnimation(.easeInOut(duration: 0.3)) {
                page = nextPage
                // The gap step asks for the cross itself; the others start with the right tool in hand.
                if nextPage == 2 { selectedTool = .fill } else if nextPage == 3 { selectedTool = .purple }
            }
        }
    }
}

extension TutorialScreen.CellState {
    var spokenName: String {
        switch self {
        case .empty: L10n.string("board_empty")
        case .cyan: L10n.string("board_filled")
        case .purple: L10n.string("color_purple")
        case .gold: L10n.string("color_gold")
        case .cross: L10n.string("board_crossed")
        }
    }
}

private struct TutorialCell: View {
    let state: TutorialScreen.CellState

    private var fill: Color {
        switch state {
        case .empty, .cross: .surfaceDark
        case .cyan: .neonCyan
        case .purple: .purpleAccent
        case .gold: .gameGold
        }
    }

    var body: some View {
        RoundedRectangle(cornerRadius: 8)
            .fill(fill)
            .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.borderDark, lineWidth: 1))
            .frame(width: 50, height: 50)
            .overlay {
                if state == .cross {
                    Text("✕").font(.system(size: 20, weight: .bold)).foregroundColor(.dangerRed)
                }
            }
    }
}

/// Drawn, not an emoji: white with a dark edge so it reads on every colour and theme.
struct PointingHand: View {
    var body: some View {
        Image(systemName: "hand.point.up.left.fill")
            .font(.system(size: 30))
            .foregroundStyle(.white)
            .shadow(color: .black.opacity(0.9), radius: 1)
            .shadow(color: .black.opacity(0.5), radius: 4, y: 2)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }
}

private extension View {
    /// VoiceOver reads a practice square as "Square 2, empty"; a double tap does what the lesson's gesture does.
    func spoken(index: Int, state: TutorialScreen.CellState, action: @escaping () -> Void) -> some View {
        accessibilityElement()
            .accessibilityLabel(L10n.format("tutorial_square", index + 1))
            .accessibilityValue(state.spokenName)
            .accessibilityAddTraits(state == .empty ? .isButton : [])
            .accessibilityAction(.default, action)
    }
}

/// A square and the gap after it, and how far outside the squares a stroke may start or stray.
private let cellPitch: CGFloat = 54
private let reach: CGFloat = 28

/// Tells a tap from a slide, once per touch: `onTap` when the finger lifts where it went down, `onSlide` for
/// every stretch it moves.
private struct StrokeGesture: ViewModifier {
    let onTap: (CGPoint) -> Void
    let onSlide: (_ from: CGPoint, _ to: CGPoint, _ isNew: Bool) -> Void
    @State private var last: CGPoint?

    func body(content: Content) -> some View {
        content
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        guard last != nil || hypot(value.translation.width, value.translation.height) > 8 else { return }
                        onSlide(last ?? value.startLocation, value.location, last == nil)
                        last = value.location
                    }
                    .onEnded { value in
                        if last == nil { onTap(value.startLocation) }
                        last = nil
                    }
            )
    }
}

private struct GestureHint: View {
    let key: String

    var body: some View {
        Text(L10n.string(key)).font(.app(13)).foregroundStyle(Color.neonCyan).fixedSize().accessibilityHidden(true)
    }
}

/// Squares that only a sliding finger fills: each one the finger passes over, in any direction and at any
/// speed. A tap says to slide instead (VoiceOver fills square by square). `onSlideOver` answers false for a
/// square the tool in hand can't fill; `onWrong` then plays once per stroke.
private struct SlideRow: View {
    let cells: [TutorialScreen.CellState]
    /// Where the hand shows the stroke; nil for no hand.
    let handCell: Int?
    var onWrong: () -> Void = {}
    let onSlideOver: (Int) -> Bool

    @State private var handTravel: CGFloat = 0
    @State private var isHintShown = false
    @State private var isWrong = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        HStack(spacing: 4) {
            ForEach(cells.indices, id: \.self) { index in
                TutorialCell(state: cells[index])
                    .spoken(index: index, state: cells[index]) { _ = onSlideOver(index) }
            }
        }
        .overlay(alignment: .topLeading) {
            if let handCell {
                PointingHand().offset(x: (CGFloat(handCell) + handTravel) * cellPitch + 8, y: 18)
            }
        }
        .padding(reach)
        .modifier(StrokeGesture(onTap: { _ in isHintShown = true }, onSlide: slide))
        .overlay(alignment: .bottom) { if isHintShown { GestureHint(key: "tutorial_slide_hint") } }
        .task {
            // Reduce Motion: the hand rests at the start of the stroke instead of sweeping over and over.
            guard !reduceMotion else { return }
            while !Task.isCancelled {
                withAnimation(.easeOut(duration: 0.9)) { handTravel = 1 }
                try? await Task.sleep(for: .milliseconds(1300))
                handTravel = 0
                try? await Task.sleep(for: .milliseconds(50))
            }
        }
    }

    private func slide(from: CGPoint, to: CGPoint, isNew: Bool) {
        isHintShown = false
        if isNew { isWrong = false }
        let first = max(Int(floor((min(from.x, to.x) - reach) / cellPitch)), 0)
        let last = min(Int(floor((max(from.x, to.x) - reach) / cellPitch)), cells.count - 1)
        guard first <= last else { return }
        var isRight = true
        for index in first...last where !onSlideOver(index) { isRight = false }
        if !isRight, !isWrong {
            isWrong = true
            onWrong()
        }
    }
}

/// A board of squares that takes taps only; a slide says to tap instead.
private struct TapBoard<Content: View>: View {
    let columns: Int
    let rows: Int
    let onTap: (Int) -> Void
    @ViewBuilder let content: Content

    @State private var isHintShown = false

    var body: some View {
        content
            .padding(reach)
            .modifier(StrokeGesture(onTap: tap, onSlide: { _, _, _ in isHintShown = true }))
            .overlay(alignment: .bottom) { if isHintShown { GestureHint(key: "tutorial_tap_hint") } }
    }

    private func tap(at point: CGPoint) {
        isHintShown = false
        let col = Int(floor((point.x - reach) / cellPitch)), row = Int(floor((point.y - reach) / cellPitch))
        guard (0..<columns).contains(col), (0..<rows).contains(row) else { return }
        onTap(row * columns + col)
    }
}
