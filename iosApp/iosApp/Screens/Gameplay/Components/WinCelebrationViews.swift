import Shared
import SwiftUI

/// The solved picture, appearing cell by cell in a diagonal wave (shared `WinCelebration` timing).
/// Decorative: the overlay's title and rating carry the meaning for VoiceOver.
struct WinPictureReveal: View {
    let art: Avatar
    let palette: [Color]
    let animate: Bool
    var side: CGFloat = 144

    @State private var start = Date()
    @State private var isDone = false

    private var grid: [[Int]] { art.cells.map { $0.map(\.intValue) } }
    private var paper: Color { art.background.map { Color(argb: $0.int64Value) } ?? .surfaceVariantDark }
    private var duration: Double { Double(WinCelebration.shared.REVEAL_MILLIS) / 1000 }

    var body: some View {
        Group {
            if isDone || !animate { FramedPicture(art: art) } else { reveal }
        }
        .frame(width: side, height: side)
        .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(Color.neonCyan.opacity(0.6), lineWidth: 1))
        .accessibilityHidden(true)
        .task {
            start = Date()
            try? await Task.sleep(for: .seconds(duration))
            isDone = true
        }
    }

    private var reveal: some View {
        let grid = grid
        return TimelineView(.animation) { timeline in
            let progress = min(1, timeline.date.timeIntervalSince(start) / duration)
            Canvas { context, size in
                let n = max(grid.count, 1)
                let cell = min(size.width, size.height) / CGFloat(n)
                for (row, line) in grid.enumerated() {
                    for (col, value) in line.enumerated() where value > 0 {
                        let p = CGFloat(WinCelebration.shared.cellProgress(row: Int32(row), col: Int32(col), size: Int32(n), progress: Float(progress)))
                        guard p > 0 else { continue }
                        // Ease out: cells pop to full size quickly, then settle.
                        let eased = 1 - (1 - p) * (1 - p)
                        let drawn = cell * (0.4 + 0.6 * eased)
                        let inset = (cell - drawn) / 2
                        let rect = CGRect(x: CGFloat(col) * cell + inset, y: CGFloat(row) * cell + inset, width: drawn, height: drawn)
                        let color = palette[safe: value - 1] ?? .neonCyan
                        context.fill(Path(roundedRect: rect, cornerRadius: drawn * 0.15 * (1 - eased)), with: .color(color.opacity(eased)))
                    }
                }
            }
        }
        .padding(side * FramedPicture.margin)
        .background(paper, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}

/// 1–3 stars that light up one at a time after the reveal, each with the star sound and a light tap.
/// When the server's rating replaces the local one, the lit count follows it. Read as one element.
struct CelebrationStars: View {
    let rating: Int
    let animate: Bool
    var size: CGFloat = 36

    @Environment(\.appPreferences) private var preferences
    @State private var lit = 0
    @State private var start = Date()

    var body: some View {
        HStack(spacing: 8) {
            ForEach(0..<3, id: \.self) { index in
                let isLit = index < lit
                Image(systemName: isLit ? "star.fill" : "star")
                    .font(.system(size: size, weight: .semibold))
                    .foregroundStyle(isLit ? Color.gameGold : Color.gameGold.opacity(0.35))
                    .scaleEffect(isLit || !animate ? 1 : 0.7)
                    .animation(.spring(response: 0.35, dampingFraction: 0.45), value: isLit)
            }
        }
        .accessibilityElement()
        .accessibilityLabel(L10n.format("rating_a11y", rating))
        .task(id: rating) {
            guard animate else { lit = rating; return }
            if lit > rating { lit = rating }
            let tick = UISelectionFeedbackGenerator()
            while lit < rating {
                let due = start.addingTimeInterval(Double(WinCelebration.shared.starDelayMillis(index: Int32(lit))) / 1000)
                let wait = due.timeIntervalSinceNow
                if wait > 0 { try? await Task.sleep(for: .seconds(wait)) }
                if Task.isCancelled { return }
                lit += 1
                AppAudio.shared.play(.star)
                if preferences.vibration { tick.selectionChanged() }
            }
        }
    }
}

/// Neon confetti falling once over the win overlay. Nothing at all with Reduce Motion on.
struct ConfettiLayer: View {
    let animate: Bool

    @State private var start = Date()
    @State private var isDone = false
    private let pieces = WinCelebration.shared.confetti(seed: 22, count: 70)

    private var duration: Double { Double(WinCelebration.shared.CONFETTI_MILLIS) / 1000 }

    var body: some View {
        if animate && !isDone {
            TimelineView(.animation) { timeline in
                let t = Float(timeline.date.timeIntervalSince(start) / duration)
                Canvas { context, size in
                    for piece in pieces {
                        guard let frame = piece.frame(t: t) else { continue }
                        let w = 8 * CGFloat(piece.size)
                        let h = w * 1.7
                        var copy = context
                        copy.translateBy(x: CGFloat(frame.x) * size.width, y: CGFloat(frame.y) * size.height)
                        copy.rotate(by: .degrees(Double(frame.rotationDegrees)))
                        copy.fill(
                            Path(CGRect(x: -w / 2, y: -h / 2, width: w, height: h)),
                            with: .color(Color(argb: piece.colorArgb).opacity(Double(frame.alpha)))
                        )
                    }
                }
            }
            .ignoresSafeArea()
            .allowsHitTesting(false)
            .accessibilityHidden(true)
            .onAppear { start = Date() }
            .task {
                try? await Task.sleep(for: .seconds(duration))
                isDone = true
            }
        }
    }
}
