import Shared
import SwiftUI

/// Five-step interactive tutorial: drag to fill, mark the gap, columns, coloured groups, then hearts, hints and crystals.
struct TutorialScreen: View {
    let onNavigateToDashboard: () -> Void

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
                        Button(action: onNavigateToDashboard) {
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
            Button(action: onNavigateToDashboard) {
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
            HStack(spacing: 16) {
                Text("4").font(.app(24, .bold)).foregroundColor(.textPrimary)
                    .accessibilityLabel(L10n.format("tutorial_row_clue", "4"))
                DragFillRow(cells: grid1, handStartCell: 0, showsHand: grid1.contains(.empty), onReachNextCell: fillStep1)
            }
        case 1:
            HStack(spacing: 16) {
                VStack(alignment: .trailing, spacing: 0) {
                    Text("1")
                    Text("3")
                }
                .font(.app(18, .bold))
                .foregroundColor(.textPrimary)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(L10n.format("tutorial_row_clue", "1, 3"))
                HStack(spacing: 4) {
                    ForEach(grid2.indices, id: \.self) { index in
                        Button { crossStep2(index) } label: { TutorialCell(state: grid2[index]) }
                            .buttonStyle(.plain)
                            .accessibilityLabel(L10n.format("tutorial_square", index + 1))
                            .accessibilityValue(grid2[index].spokenName)
                    }
                }
            }
        case 2:
            columnsBoard
        case 3:
            let filled = grid3.filter { $0 != .empty }.count
            HStack(spacing: 16) {
                VStack(alignment: .trailing, spacing: 0) {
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
                DragFillRow(cells: grid3, handStartCell: filled, showsHand: filled < 5, onReachNextCell: fillStep3)
            }
        default:
            goodToKnow
        }
    }

    private var columnsBoard: some View {
        let clues = ["1", "3", "1"]
        return Grid(horizontalSpacing: 4, verticalSpacing: 4) {
            GridRow {
                Color.clear.frame(width: 24, height: 1)
                ForEach(clues.indices, id: \.self) { col in
                    Text(clues[col])
                        .foregroundColor(col == 1 ? .neonCyan : .textMuted)
                        .accessibilityLabel(L10n.format("tutorial_column_clue", clues[col]))
                }
            }
            ForEach(clues.indices, id: \.self) { row in
                GridRow {
                    Text(clues[row])
                        .foregroundColor(.textMuted)
                        .accessibilityLabel(L10n.format("tutorial_row_clue", clues[row]))
                    ForEach(clues.indices, id: \.self) { col in
                        let index = row * 3 + col
                        Button { fillColumn(index) } label: { TutorialCell(state: gridColumns[index]) }
                            .buttonStyle(.plain)
                            .accessibilityLabel(L10n.format("tutorial_square", index + 1))
                            .accessibilityValue(gridColumns[index].spokenName)
                    }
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
            // Only the tools this step uses.
            if page < 3 {
                toolButton(.cross, tint: .textPrimary, label: L10n.string("game_cross_tool")) {
                    Text("✕").font(.system(size: 24, weight: .bold)).foregroundColor(.dangerRed)
                }
            }
            if page < 3 {
                toolButton(.fill, tint: .neonCyan, label: L10n.string("game_fill")) { swatch(.neonCyan) }
            } else {
                toolButton(.purple, tint: .purpleAccent, label: L10n.string("tutorial_tool_purple")) { swatch(.purpleAccent) }
                toolButton(.gold, tint: .gameGold, label: L10n.string("tutorial_tool_gold")) { swatch(.gameGold) }
            }
        }
    }

    private func swatch(_ color: Color) -> some View {
        RoundedRectangle(cornerRadius: 4).fill(color).frame(width: 24, height: 24)
    }

    private func toolButton<Content: View>(
        _ tool: Tool, tint: Color, label: String, @ViewBuilder content: () -> Content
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
        .accessibilityLabel(label)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }

    // MARK: - Step logic (same rules as Android)

    private func fillStep1() {
        guard selectedTool == .fill else { return wrongToolError() }
        guard let next = grid1.firstIndex(of: .empty) else { return }
        grid1[next] = .cyan
        if !grid1.contains(.empty) { advance(to: 1, after: 0.6) }
    }

    private func crossStep2(_ index: Int) {
        guard selectedTool == .cross, index == 1 else { return wrongToolError() }
        grid2[1] = .cross
        advance(to: 2, after: 0.8)
    }

    private func fillColumn(_ index: Int) {
        guard gridColumns[index] == .empty else { return }
        guard selectedTool == .fill, index == 1 || index == 7 else { return wrongToolError() }
        gridColumns[index] = .cyan
        if gridColumns[1] == .cyan && gridColumns[7] == .cyan { advance(to: 3, after: 0.6) }
    }

    private func fillStep3() {
        guard let next = grid3.firstIndex(of: .empty) else { return }
        let required: Tool = next < 3 ? .purple : .gold
        guard selectedTool == required else { return wrongToolError() }
        grid3[next] = required == .purple ? .purple : .gold
        if !grid3.contains(.empty) { advance(to: 4, after: 0.6) }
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

/// A row of cells filled by dragging across it, with a pointing hand hinting at the next cell.
private struct DragFillRow: View {
    let cells: [TutorialScreen.CellState]
    let handStartCell: Int
    let showsHand: Bool
    let onReachNextCell: () -> Void

    private let cellPitch: CGFloat = 54
    @State private var handTravel: CGFloat = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        HStack(spacing: 4) {
            ForEach(cells.indices, id: \.self) { index in
                TutorialCell(state: cells[index])
            }
        }
        .contentShape(Rectangle())
        .gesture(
            DragGesture(minimumDistance: 0)
                .onChanged { value in
                    let index = min(max(Int(value.location.x / cellPitch), 0), cells.count - 1)
                    if index == cells.filter({ $0 != .empty }).count { onReachNextCell() }
                }
        )
        .overlay(alignment: .topLeading) {
            if showsHand {
                // Drawn, not an emoji: white with a dark edge so it reads on every colour and theme.
                Image(systemName: "hand.point.up.left.fill")
                    .font(.system(size: 30))
                    .foregroundStyle(.white)
                    .shadow(color: .black.opacity(0.9), radius: 1)
                    .shadow(color: .black.opacity(0.5), radius: 4, y: 2)
                    .offset(x: CGFloat(handStartCell) * cellPitch + handTravel + 8, y: 18)
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
            }
        }
        .task(id: handStartCell) {
            handTravel = 0
            // Reduce Motion: the hand rests at the start of the stroke instead of sweeping over and over.
            guard !reduceMotion else { return }
            while !Task.isCancelled {
                withAnimation(.easeOut(duration: 0.9)) { handTravel = cellPitch }
                try? await Task.sleep(for: .milliseconds(1300))
                handTravel = 0
                try? await Task.sleep(for: .milliseconds(50))
            }
        }
        // VoiceOver: one adjustable-free button; a double tap fills the next cell, like dragging onto it.
        .accessibilityElement()
        .accessibilityLabel(L10n.string("tutorial_drag_row"))
        .accessibilityValue(cells.map(\.spokenName).joined(separator: ", "))
        .accessibilityHint(L10n.string("tutorial_drag_row_hint"))
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { onReachNextCell() }
    }
}
