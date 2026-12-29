import Shared
import SwiftUI

/// A player's avatar: their chosen puzzle drawn as pixels inside a circle, or the first letter of `name`
/// while it loads or when they have none. Hidden from VoiceOver (the name is read next to it).
struct PuzzleAvatar: View {
    let avatar: Avatar?
    let name: String
    let size: CGFloat
    var accent: Color = .neonCyan

    var body: some View {
        ZStack {
            Circle().fill(avatar?.background.map { Color(argb: $0.int64Value) } ?? Color.surfaceVariantDark)
            if let avatar, !avatar.cells.isEmpty {
                PixelArt(art: avatar)
                    // A full picture fills the circle; a lone subject is inset so its corners stay inside.
                    .padding(avatar.coversCircle ? 0 : size * 0.15)
            } else {
                Text(name.prefix(1).uppercased(with: .current))
                    .font(.app(size * 0.4, .bold))
                    .foregroundColor(accent)
            }
        }
        .frame(width: size, height: size)
        .clipShape(Circle())
        .overlay(Circle().stroke(accent.opacity(0.5), lineWidth: max(1, size / 40)))
        .accessibilityHidden(true)
    }
}

/// A solved picture drawn as pixels, centred in the space it gets.
struct PixelArt: View {
    let art: Avatar

    var body: some View {
        let rows = art.cells.map { $0.map { Int(truncating: $0) } }
        let background = art.background.map { Color(argb: $0.int64Value) }
        let colors = background == nil ? [Color].pictureInks(art.colors) : art.colors.map { Color(argb: $0.int64Value) }
        return Canvas { context, canvas in
            let cols = max(rows.map(\.count).max() ?? 1, 1)
            let cell = min(canvas.width / CGFloat(cols), canvas.height / CGFloat(rows.count))
            let left = (canvas.width - cell * CGFloat(cols)) / 2
            let top = (canvas.height - cell * CGFloat(rows.count)) / 2
            if let background {
                context.fill(Path(CGRect(x: left, y: top, width: cell * CGFloat(cols), height: cell * CGFloat(rows.count))), with: .color(background))
            }
            for (r, row) in rows.enumerated() {
                for (c, value) in row.enumerated() where value > 0 {
                    let color = value - 1 < colors.count ? colors[value - 1] : (colors.first ?? .neonCyan)
                    // A hair wider so neighbouring cells don't show seams.
                    let rect = CGRect(x: left + CGFloat(c) * cell, y: top + CGFloat(r) * cell, width: cell + 0.5, height: cell + 0.5)
                    context.fill(Path(rect), with: .color(color))
                }
            }
        }
    }
}
