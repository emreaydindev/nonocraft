import SwiftUI
import UIKit
import Shared

struct GridClue {
    let count: Int
    let colorIndex: Int
}

/// The nonogram board: clue strips on the top and left, the playing grid, and the stick cursor.
/// Touching or dragging over cells reports them through `onCellTouched`.
///
/// Boards from 11×11 zoom through the shared `BoardViewport`: they open at a tappable cell size, a pinch
/// zooms around the fingers, two fingers (or a trackpad scroll) pan, and the clue strips stay pinned to the
/// left and top edges while the grid scrolls under them. One finger always paints: its first cell waits a
/// moment, so a pinch that starts with one finger never marks a cell. Boards from 16×16 get a minimap while
/// zoomed in. The zoom is kept as zoom + centre cell, so a resize or a fold keeps the same part in view.
struct GameGridArea: View {
    let size: Int
    let palette: [Color]
    let paletteHex: [String]
    let userGrid: [[Int]]
    let rowClues: [[GridClue]]
    let colClues: [[GridClue]]
    let cursor: (row: Int, col: Int)?
    let onCellTouched: (Int, Int) -> Void
    /// A finger's stroke starts / ends; every cell in between is one move for the game's rules.
    var onStrokeStart: () -> Void = {}
    var onStrokeEnd: () -> Void = {}
    /// Finished rows and columns: their clues are dimmed.
    var rowsDone: [Bool] = []
    var colsDone: [Bool] = []
    /// First big board on this device: an animated pinch, until it is tapped away or used.
    var showsZoomHint = false
    var onZoomHintDone: () -> Void = {}
    var cellActions: BoardCellActions? = nil
    var showColorPatterns = false
    /// Settings › Neon effects: a soft glow around filled cells and the board.
    var neonGlow = false
    /// Wrong-move warning: this cell is painted red at `flashOpacity` (the caller animates it out).
    var flashCell: (row: Int, col: Int)? = nil
    var flashOpacity: Double = 0
    /// The cell a hint just opened, ringed in gold at `hintOpacity`.
    var hintCell: (row: Int, col: Int)? = nil
    var hintOpacity: Double = 0
    /// Builds the invisible per-cell elements; nil: only while VoiceOver or Switch Control runs (a 30×30 board has 900).
    var exposesCells: Bool? = nil

    @State private var zoom = BoardZoom.companion.DEFAULT
    @State private var lastTouched: (Int, Int)?
    /// A finger's first cell on a zoomable board, painted after `paintDelay` unless a pinch starts.
    @State private var pending: (Int, Int)?
    @State private var pendingTask: Task<Void, Never>?
    @State private var isTransforming = false
    @GestureState private var isDragging = false
    @Environment(\.accessibilityVoiceOverEnabled) private var voiceOverOn
    @Environment(\.accessibilitySwitchControlEnabled) private var switchControlOn

    /// Smallest cell a finger hits reliably (a zoomable board opens at least this big) and the zoom limit.
    private static let minTappableCell: Float = 22
    private static let maxZoomedCell: Float = 72
    private static let paintDelay: Duration = .milliseconds(90)
    private static let space = "board"

    private var isZoomable: Bool { BoardViewport.companion.isZoomable(size: Int32(size)) }

    private func viewport(_ available: CGSize, _ zoom: BoardZoom) -> BoardViewport {
        BoardViewport(
            size: Int32(size),
            maxRowClues: Int32(rowClues.map(\.count).max() ?? 1),
            maxColClues: Int32(colClues.map(\.count).max() ?? 1),
            width: Float(available.width),
            height: Float(available.height),
            requested: zoom,
            minCellPx: Self.minTappableCell,
            maxCellPx: Self.maxZoomedCell,
            // With VoiceOver the board opens fitted, so every cell has an element on screen.
            preferFit: voiceOverOn
        )
    }

    /// Heavier lines every few cells, as on Android.
    private var subGridSize: Int {
        switch size {
        case 6, 9: 3
        case 8, 12: 4
        default: 5
        }
    }

    private var hintKey: Int { hintCell.map { $0.row * 1000 + $0.col } ?? -1 }
    private var cursorKey: Int { cursor.map { $0.row * 1000 + $0.col } ?? -1 }

    var body: some View {
        GeometryReader { proxy in
            let available = proxy.size
            let v = viewport(available, zoom)
            ZStack(alignment: .bottomTrailing) {
                Canvas { context, _ in
                    draw(in: &context, v: v)
                }
                .overlay(alignment: .topLeading) { flashOverlay(v) }
                .contentShape(Rectangle())
                .gesture(paintGesture(available))
                .gesture(BoardPinch(isEnabled: isZoomable, space: Self.space, onBegan: beginTransform, onEnded: endTransform) { factor, focus in
                    zoom = viewport(available, zoom).zoomedBy(factor: Float(factor), focusX: Float(focus.x), focusY: Float(focus.y))
                })
                .gesture(BoardTwoFingerPan(isEnabled: isZoomable, onBegan: beginTransform, onEnded: endTransform) { delta in
                    zoom = viewport(available, zoom).pannedBy(dx: Float(delta.width), dy: Float(delta.height))
                })
                .accessibilityHidden(true)
                .overlay { if exposesCells ?? (voiceOverOn || switchControlOn) { accessibilityNodes(v) } }

                if v.isZoomable {
                    zoomControls(v, available: available)
                }
                if showsZoomHint, isZoomable, !voiceOverOn {
                    PinchHint(onDone: onZoomHintDone)
                }
            }
            .coordinateSpace(.named(Self.space))
            .clipped()
            // The keyboard / stick cursor never leaves the visible part of a zoomed board.
            .onChange(of: hintKey) { _, _ in
                if let hintCell { zoom = viewport(available, zoom).revealing(row: Int32(hintCell.row), col: Int32(hintCell.col)) }
            }
            .onChange(of: cursorKey) { _, _ in
                if let cursor { zoom = viewport(available, zoom).revealing(row: Int32(cursor.row), col: Int32(cursor.col)) }
            }
        }
        // A new board size starts at its default zoom.
        .onChange(of: size) { _, _ in zoom = BoardZoom.companion.DEFAULT }
        .onChange(of: isDragging) { _, dragging in
            if !dragging { endStroke() }
        }
    }

    // MARK: Gestures

    /// One finger paints: on press (after `paintDelay` on zoomable boards), then each cell once as it enters.
    private func paintGesture(_ available: CGSize) -> some Gesture {
        DragGesture(minimumDistance: 0, coordinateSpace: .named(Self.space))
            .updating($isDragging) { _, state, _ in state = true }
            .onChanged { value in
                guard !isTransforming else { return }
                let cell = viewport(available, zoom).cellAt(x: Float(value.location.x), y: Float(value.location.y)).map { (Int($0.row), Int($0.col)) }
                if value.translation == .zero, lastTouched == nil, pending == nil, pendingTask == nil {
                    // First touch of the stroke.
                    onStrokeStart()
                    guard isZoomable, let cell else { report(cell); return }
                    pending = cell
                    pendingTask = Task { @MainActor in
                        try? await Task.sleep(for: Self.paintDelay)
                        guard !Task.isCancelled, !isTransforming, let waiting = pending else { return }
                        pending = nil
                        report(waiting)
                    }
                    return
                }
                if let waiting = pending {
                    guard let cell, cell != waiting else { return }
                    pending = nil
                    pendingTask?.cancel()
                    report(waiting)
                }
                report(cell)
            }
            .onEnded { _ in
                if let waiting = pending, !isTransforming { report(waiting) }
                endStroke()
            }
    }

    private func report(_ cell: (Int, Int)?) {
        guard let cell else { return }
        // A drag reports each cell once as the finger enters it; a fast one can skip cells between two
        // samples, so the cells on its way are filled too.
        if let lastTouched, lastTouched == cell { return }
        let from = lastTouched.map { BoardCell(row: Int32($0.0), col: Int32($0.1)) }
        for step in BoardViewport.companion.cellsAlong(from: from, to: BoardCell(row: Int32(cell.0), col: Int32(cell.1))) {
            lastTouched = (Int(step.row), Int(step.col))
            onCellTouched(Int(step.row), Int(step.col))
        }
    }

    private func beginTransform() {
        isTransforming = true
        if showsZoomHint { onZoomHintDone() }
        pending = nil
        pendingTask?.cancel()
    }

    /// A pinch or pan that took over a stroke keeps painting off until that finger lifts; one that never
    /// started a stroke (both fingers landed together) frees the next stroke at once.
    private func endTransform() {
        if !isDragging { isTransforming = false }
    }

    private func endStroke() {
        onStrokeEnd()
        pending = nil
        pendingTask?.cancel()
        pendingTask = nil
        lastTouched = nil
        isTransforming = false
    }

    // MARK: Overlays

    /// The wrong-move flash, clipped to the visible grid.
    private func flashOverlay(_ v: BoardViewport) -> some View {
        ZStack(alignment: .topLeading) {
            mark(flashCell, opacity: flashOpacity, v) { Rectangle().fill(Color.dangerRed) }
            mark(hintCell, opacity: hintOpacity, v) {
                Rectangle()
                    .fill(Color.gameGold.opacity(0.35))
                    .overlay(Rectangle().strokeBorder(Color.gameGold, lineWidth: max(3, CGFloat(v.cell) * 0.12)))
            }
        }
    }

    @ViewBuilder
    private func mark(_ at: (row: Int, col: Int)?, opacity: Double, _ v: BoardViewport, @ViewBuilder shape: () -> some View) -> some View {
        if let at {
            let cell = CGFloat(v.cell)
            shape()
                .frame(width: cell, height: cell)
                .offset(x: CGFloat(v.originX - v.gridLeft) + CGFloat(at.col) * cell, y: CGFloat(v.originY - v.gridTop) + CGFloat(at.row) * cell)
                .opacity(opacity)
                .frame(width: CGFloat(v.gridVisibleWidth), height: CGFloat(v.gridVisibleHeight), alignment: .topLeading)
                .clipped()
                .offset(x: CGFloat(v.gridLeft), y: CGFloat(v.gridTop))
                .allowsHitTesting(false)
                .accessibilityHidden(true)
        }
    }

    private func zoomControls(_ v: BoardViewport, available: CGSize) -> some View {
        VStack(alignment: .trailing, spacing: 8) {
            if !v.isAtDefault {
                Button {
                    zoom = BoardZoom.companion.DEFAULT
                } label: {
                    Image(systemName: "arrow.down.right.and.arrow.up.left")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(Color.neonCyan)
                        .frame(width: 44, height: 44)
                        .background(Color.surfaceDark.opacity(0.85), in: Circle())
                }
                .accessibilityLabel(L10n.string("game_reset_zoom"))
            }
            if v.isPannable, size >= Int(BoardViewport.companion.MINIMAP_FROM_SIZE) {
                BoardMinimap(
                    userGrid: userGrid,
                    palette: palette,
                    visible: v.visibleFraction.map { CGFloat($0.floatValue) }
                ) { colFraction, rowFraction in
                    zoom = viewport(available, zoom).centeredOn(colFraction: Float(colFraction), rowFraction: Float(rowFraction))
                }
                .frame(width: min(max(min(available.width, available.height) * 0.26, 72), 120),
                       height: min(max(min(available.width, available.height) * 0.26, 72), 120))
            }
        }
        .padding(8)
    }

    /// Invisible VoiceOver elements over the drawn board: one per clue line ("Row 3: 1, 1, 1") and one per
    /// cell ("Row 3, column 2" with its state). Activating a cell uses the current tool like a touch; the
    /// actions fill with any palette colour, cross an empty cell or clear a cross. They take no touches, so
    /// drawing on the board is unchanged, and VoiceOver reads them top to bottom, each row's clue first.
    /// On a zoomed board only the lines and cells in view get elements.
    private func accessibilityNodes(_ v: BoardViewport) -> some View {
        let cell = CGFloat(v.cell)
        let originX = CGFloat(v.originX)
        let originY = CGFloat(v.originY)
        let rows = Int(v.firstVisibleRow)...Int(v.lastVisibleRow)
        let cols = Int(v.firstVisibleCol)...Int(v.lastVisibleCol)
        return ZStack(alignment: .topLeading) {
            ForEach(Array(colClues.enumerated()), id: \.offset) { col, clues in
                if cols.contains(col) {
                    node
                        .accessibilityLabel(BoardSpeech.clue(isRow: false, index: col, clues: clues, paletteHex: paletteHex))
                        .placed(CGRect(x: originX + CGFloat(col) * cell, y: CGFloat(v.colStripY), width: cell, height: CGFloat(v.colStripHeight)))
                }
            }
            ForEach(Array(userGrid.enumerated()), id: \.offset) { row, values in
                if rows.contains(row) {
                    node
                        .accessibilityLabel(BoardSpeech.clue(isRow: true, index: row, clues: rowClues[safe: row] ?? [], paletteHex: paletteHex))
                        .placed(CGRect(x: CGFloat(v.rowStripX), y: originY + CGFloat(row) * cell, width: CGFloat(v.rowStripWidth), height: cell))
                    ForEach(Array(values.enumerated()), id: \.offset) { col, value in
                        if cols.contains(col) {
                            cellNode(row: row, col: col, value: value, rect: CGRect(
                                x: originX + CGFloat(col) * cell, y: originY + CGFloat(row) * cell, width: cell, height: cell
                            ))
                        }
                    }
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityElement(children: .contain)
    }

    private var node: some View {
        Rectangle().fill(.clear).accessibilityElement()
    }

    private func cellNode(row: Int, col: Int, value: Int, rect: CGRect) -> some View {
        let isOpen = value <= 0
        let colorCount = max(paletteHex.count, 1)
        return node
        .accessibilityLabel(BoardSpeech.cellPosition(row: row, col: col))
        .accessibilityValue(BoardSpeech.cellState(value, paletteHex: paletteHex))
        // Filled cells are final; empty and crossed ones take moves.
        .accessibilityAddTraits(isOpen ? .isButton : [])
        .accessibilityAction {
            if isOpen { onCellTouched(row, col) }
        }
        // SwiftUI hands these to VoiceOver last-declared first, so they are declared in reverse to read
        // "Fill" (each colour in palette order), then "Place cross" or "Clear", as on Android.
        .accessibilityActions {
            if isOpen, let cellActions {
                if value == 0 {
                    Button(L10n.string("board_cross")) { cellActions.cross(row, col) }
                } else {
                    Button(L10n.string("board_clear")) { cellActions.clear(row, col) }
                }
                ForEach(Array((1...colorCount).reversed()), id: \.self) { colorIndex in
                    Button(colorCount > 1 ? L10n.format("board_fill_color", BoardSpeech.colorLabel(colorIndex, paletteHex: paletteHex)) : L10n.string("game_fill")) {
                        cellActions.fill(row, col, colorIndex)
                    }
                }
            }
        }
        .placed(rect)
    }

    private func draw(in context: inout GraphicsContext, v: BoardViewport) {
        let cell = CGFloat(v.cell)
        guard cell > 0 else { return }
        let origin = CGPoint(x: CGFloat(v.originX), y: CGFloat(v.originY))
        let board = CGFloat(size) * cell
        let gridRect = CGRect(x: CGFloat(v.gridLeft), y: CGFloat(v.gridTop), width: CGFloat(v.gridVisibleWidth), height: CGFloat(v.gridVisibleHeight))
        let rows = Int(v.firstVisibleRow)...Int(v.lastVisibleRow)
        let cols = Int(v.firstVisibleCol)...Int(v.lastVisibleCol)
        func cellRect(_ row: Int, _ col: Int) -> CGRect {
            CGRect(x: origin.x + CGFloat(col) * cell, y: origin.y + CGFloat(row) * cell, width: cell, height: cell)
        }

        var grid = context
        grid.clip(to: Path(gridRect))
        grid.fill(Path(gridRect), with: .color(.surfaceDark))
        if neonGlow {
            // Each filled cell's colour bleeds softly into its neighbours, kept inside the board.
            grid.drawLayer { bloom in
                bloom.addFilter(.blur(radius: cell * 0.25))
                for row in rows {
                    for col in cols {
                        guard let value = userGrid[safe: row]?[safe: col], value > 0 else { continue }
                        bloom.fill(Path(cellRect(row, col)), with: .color((palette[safe: value - 1] ?? .neonCyan).opacity(0.45)))
                    }
                }
            }
        }
        // Shapes only tell colours apart, so a one-colour puzzle needs none.
        let patterns = showColorPatterns && palette.count > 1

        // Filled and crossed cells; all crosses are one path, one draw call.
        var cross = Path()
        for row in rows {
            for col in cols {
                guard let value = userGrid[safe: row]?[safe: col] else { continue }
                let rect = cellRect(row, col)
                if value > 0 {
                    let fill = palette[safe: value - 1] ?? .neonCyan
                    grid.fill(Path(rect), with: .color(fill))
                    if patterns {
                        PaletteGlyph.draw(value, in: rect.insetBy(dx: cell * 0.3, dy: cell * 0.3), color: PaletteGlyph.contrast(on: fill), context: &grid)
                    }
                } else if value == -1 {
                    let inset = rect.insetBy(dx: cell * 0.25, dy: cell * 0.25)
                    cross.move(to: CGPoint(x: inset.minX, y: inset.minY))
                    cross.addLine(to: CGPoint(x: inset.maxX, y: inset.maxY))
                    cross.move(to: CGPoint(x: inset.maxX, y: inset.minY))
                    cross.addLine(to: CGPoint(x: inset.minX, y: inset.maxY))
                }
            }
        }
        if !cross.isEmpty { grid.stroke(cross, with: .color(.dangerRed), lineWidth: cell * 0.1) }

        // Grid lines
        for index in 0...size {
            let isThick = index % subGridSize == 0
            let offset = CGFloat(index) * cell
            var lines = Path()
            lines.move(to: CGPoint(x: origin.x + offset, y: origin.y))
            lines.addLine(to: CGPoint(x: origin.x + offset, y: origin.y + board))
            lines.move(to: CGPoint(x: origin.x, y: origin.y + offset))
            lines.addLine(to: CGPoint(x: origin.x + board, y: origin.y + offset))
            grid.stroke(
                lines,
                with: .color(isThick ? .textPrimary.opacity(0.5) : .borderDark),
                lineWidth: isThick ? 3 : 1
            )
        }

        // Stick cursor
        if let cursor {
            let rect = cellRect(cursor.row, cursor.col)
            grid.fill(Path(rect), with: .color(.neonCyan.opacity(0.2)))
            grid.stroke(Path(rect), with: .color(.neonCyan), lineWidth: 3)
        }

        // Clue strips, pinned to the edges when the grid scrolls. A slot is a cell along its line and may be
        // thinner across the strip on a zoomed board.
        // Opaque so clues stay high-contrast over the patterned background (same tone as before).
        let clueBackground = Color.surfaceDark
        let rowSlot = CGFloat(v.rowClueSlot)
        let colSlot = CGFloat(v.colClueSlot)
        let rowStrip = CGRect(x: CGFloat(v.rowStripX), y: gridRect.minY, width: CGFloat(v.rowStripWidth), height: gridRect.height)
        let colStrip = CGRect(x: gridRect.minX, y: CGFloat(v.colStripY), width: gridRect.width, height: CGFloat(v.colStripHeight))

        // With colour patterns on, each clue number moves up and its colour's shape sits under it.
        func drawClue(_ clue: GridClue, in rect: CGRect, isDone: Bool, context: inout GraphicsContext) {
            guard clue.count > 0 else { return }
            let side = min(rect.width, rect.height)
            let color = (palette[safe: clue.colorIndex - 1] ?? .neonCyan).opacity(isDone ? 0.35 : 1)
            let font = Font.appFixed(max(side * (patterns ? 0.42 : 0.5), 8), .bold)
            let text = Text("\(clue.count)").font(font).foregroundColor(color)
            if patterns {
                let top = rect.midY - side / 2
                context.draw(text, at: CGPoint(x: rect.midX, y: top + side * 0.32), anchor: .center)
                let glyph = side * 0.24
                PaletteGlyph.draw(
                    clue.colorIndex,
                    in: CGRect(x: rect.midX - glyph / 2, y: top + side * 0.66, width: glyph, height: glyph),
                    color: color, context: &context
                )
            } else {
                context.draw(text, at: CGPoint(x: rect.midX, y: rect.midY), anchor: .center)
            }
        }

        var rowStripContext = context
        rowStripContext.clip(to: Path(rowStrip))
        rowStripContext.fill(Path(rowStrip), with: .color(clueBackground))
        for row in rows {
            guard let clues = rowClues[safe: row] else { continue }
            for (index, clue) in clues.enumerated() {
                let slotsFromGrid = CGFloat(clues.count - index)
                drawClue(clue, in: CGRect(x: gridRect.minX - slotsFromGrid * rowSlot, y: origin.y + CGFloat(row) * cell, width: rowSlot, height: cell), isDone: rowsDone[safe: row] ?? false, context: &rowStripContext)
            }
        }

        var colStripContext = context
        colStripContext.clip(to: Path(colStrip))
        colStripContext.fill(Path(colStrip), with: .color(clueBackground))
        for col in cols {
            guard let clues = colClues[safe: col] else { continue }
            for (index, clue) in clues.enumerated() {
                let slotsFromGrid = CGFloat(clues.count - index)
                drawClue(clue, in: CGRect(x: origin.x + CGFloat(col) * cell, y: gridRect.minY - slotsFromGrid * colSlot, width: cell, height: colSlot), isDone: colsDone[safe: col] ?? false, context: &colStripContext)
            }
        }

        if neonGlow {
            // Halo around the visible grid. Drawn after the opaque clue strips, or it only shows on the two
            // open sides; kept off the cells and faint enough for the clues next to it.
            context.drawLayer { halo in
                halo.clip(to: Path(gridRect), options: .inverse)
                halo.addFilter(.blur(radius: 5))
                halo.stroke(Path(gridRect.insetBy(dx: -2, dy: -2)), with: .color(.neonCyan.opacity(0.3)), lineWidth: 4)
            }
        }

        // A cyan edge where the grid scrolls under a strip, so it's clear there is more board that way.
        if v.scrollX > 0 {
            context.fill(Path(CGRect(x: gridRect.minX - 1, y: gridRect.minY, width: 2, height: gridRect.height)), with: .color(.neonCyan.opacity(0.6)))
        }
        if v.scrollY > 0 {
            context.fill(Path(CGRect(x: gridRect.minX, y: gridRect.minY - 1, width: gridRect.width, height: 2)), with: .color(.neonCyan.opacity(0.6)))
        }
    }
}

/// Two fingers spreading over the board: shows that a big board zooms. A tap anywhere closes it.
private struct PinchHint: View {
    let onDone: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var isOpen = false

    var body: some View {
        ZStack {
            Color.black.opacity(0.55)
            VStack(spacing: 20) {
                ZStack {
                    RoundedRectangle(cornerRadius: 10)
                        .stroke(Color.neonCyan.opacity(0.7), style: StrokeStyle(lineWidth: 2, dash: [6, 5]))
                        .frame(width: isOpen ? 116 : 52, height: isOpen ? 116 : 52)
                    finger.offset(x: isOpen ? 56 : 22, y: isOpen ? -56 : -22)
                    finger.offset(x: isOpen ? -56 : -22, y: isOpen ? 56 : 22)
                }
                .frame(width: 170, height: 170)
                VStack(spacing: 6) {
                    Text(L10n.string("game_zoom_hint_title")).font(.app(20, .bold)).foregroundStyle(.white)
                    Text(L10n.string("game_zoom_hint_body")).font(.subheadline).foregroundStyle(.white.opacity(0.8))
                }
                .multilineTextAlignment(.center)
                Text(L10n.string("game_zoom_hint_ok"))
                    .font(.app(16, .bold))
                    .foregroundStyle(Color.onNeon)
                    .padding(.horizontal, 28)
                    .frame(minHeight: 44)
                    .background(Color.neonCyan, in: Capsule())
            }
            .padding(16)
        }
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .contentShape(Rectangle())
        .onTapGesture(perform: onDone)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
        .onAppear {
            guard !reduceMotion else { isOpen = true; return }
            withAnimation(.easeInOut(duration: 1.1).repeatForever(autoreverses: true)) { isOpen = true }
        }
    }

    private var finger: some View {
        Circle()
            .fill(.white.opacity(0.9))
            .overlay(Circle().stroke(Color.neonCyan, lineWidth: 3))
            .frame(width: 38, height: 38)
            .shadow(color: .neonCyan.opacity(0.6), radius: 8)
    }
}

/// The whole board in miniature with the visible part framed; a tap or drag moves the view there. Hidden from
/// VoiceOver (VoiceOver users get the board fitted, so it never shows for them).
private struct BoardMinimap: View {
    let userGrid: [[Int]]
    let palette: [Color]
    /// Left, top, width, height of the visible part as fractions of the board.
    let visible: [CGFloat]
    let onMove: (CGFloat, CGFloat) -> Void

    var body: some View {
        GeometryReader { proxy in
            Canvas { context, canvasSize in
                let n = max(userGrid.count, 1)
                let cell = min(canvasSize.width, canvasSize.height) / CGFloat(n)
                let side = cell * CGFloat(n)
                context.fill(Path(CGRect(x: 0, y: 0, width: side, height: side)), with: .color(.borderDark.opacity(0.6)))
                for (row, values) in userGrid.enumerated() {
                    for (col, value) in values.enumerated() where value > 0 {
                        let rect = CGRect(x: CGFloat(col) * cell, y: CGFloat(row) * cell, width: cell, height: cell)
                        context.fill(Path(rect), with: .color(palette[safe: value - 1] ?? .neonCyan))
                    }
                }
                if visible.count == 4 {
                    let frame = CGRect(x: visible[0] * side, y: visible[1] * side, width: visible[2] * side, height: visible[3] * side)
                    context.stroke(Path(frame), with: .color(.neonCyan), lineWidth: 2)
                }
            }
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        onMove(value.location.x / max(proxy.size.width, 1), value.location.y / max(proxy.size.height, 1))
                    }
            )
        }
        .padding(6)
        .background(Color.surfaceDark.opacity(0.9), in: RoundedRectangle(cornerRadius: 8))
        .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.borderDark, lineWidth: 1))
        .accessibilityHidden(true)
    }
}

/// Lets the board's UIKit recognizers run together with the SwiftUI paint drag and with each other.
private final class SimultaneousGestureDelegate: NSObject, UIGestureRecognizerDelegate {
    func gestureRecognizer(_ gestureRecognizer: UIGestureRecognizer, shouldRecognizeSimultaneouslyWith other: UIGestureRecognizer) -> Bool {
        true
    }
}

/// Pinch to zoom around the fingers' centre (also trackpad pinch on iPad). Reports the change since the last
/// call and the focus in the board's coordinate space.
private struct BoardPinch: UIGestureRecognizerRepresentable {
    let isEnabled: Bool
    let space: String
    let onBegan: () -> Void
    let onEnded: () -> Void
    let onChange: (CGFloat, CGPoint) -> Void

    func makeCoordinator(converter: CoordinateSpaceConverter) -> SimultaneousGestureDelegate { SimultaneousGestureDelegate() }

    func makeUIGestureRecognizer(context: Context) -> UIPinchGestureRecognizer {
        let recognizer = UIPinchGestureRecognizer()
        recognizer.delegate = context.coordinator
        return recognizer
    }

    func updateUIGestureRecognizer(_ recognizer: UIPinchGestureRecognizer, context: Context) {
        recognizer.isEnabled = isEnabled
    }

    func handleUIGestureRecognizerAction(_ recognizer: UIPinchGestureRecognizer, context: Context) {
        switch recognizer.state {
        case .began, .changed:
            if recognizer.state == .began { onBegan() }
            onChange(recognizer.scale, context.converter.location(in: .named(space)))
            recognizer.scale = 1
        case .ended, .cancelled, .failed:
            onEnded()
        default:
            break
        }
    }
}

/// Two-finger pan (and trackpad / mouse scroll on iPad). Reports the movement since the last call.
private struct BoardTwoFingerPan: UIGestureRecognizerRepresentable {
    let isEnabled: Bool
    let onBegan: () -> Void
    let onEnded: () -> Void
    let onChange: (CGSize) -> Void

    func makeCoordinator(converter: CoordinateSpaceConverter) -> SimultaneousGestureDelegate { SimultaneousGestureDelegate() }

    func makeUIGestureRecognizer(context: Context) -> UIPanGestureRecognizer {
        let recognizer = UIPanGestureRecognizer()
        recognizer.minimumNumberOfTouches = 2
        recognizer.allowedScrollTypesMask = .all
        recognizer.delegate = context.coordinator
        return recognizer
    }

    func updateUIGestureRecognizer(_ recognizer: UIPanGestureRecognizer, context: Context) {
        recognizer.isEnabled = isEnabled
    }

    func handleUIGestureRecognizerAction(_ recognizer: UIPanGestureRecognizer, context: Context) {
        switch recognizer.state {
        case .began, .changed:
            if recognizer.state == .began { onBegan() }
            let translation = recognizer.translation(in: recognizer.view)
            onChange(CGSize(width: translation.x, height: translation.y))
            recognizer.setTranslation(.zero, in: recognizer.view)
        case .ended, .cancelled, .failed:
            onEnded()
        default:
            break
        }
    }
}

private extension View {
    /// Sizes and places an accessibility node at a rectangle of the board (layout, so VoiceOver frames follow).
    func placed(_ rect: CGRect) -> some View {
        frame(width: max(rect.width, 1), height: max(rect.height, 1)).position(x: rect.midX, y: rect.midY)
    }
}
