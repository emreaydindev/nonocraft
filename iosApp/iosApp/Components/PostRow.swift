import Shared
import SwiftUI

/// Compact post row for the list pane of a two-pane layout: pattern thumbnail, title, author and likes.
/// The full `PostCard` is shown next to it as the preview.
struct PostRow: View {
    let post: PostItem
    let isSelected: Bool
    let action: () -> Void

    private var accent: Color { Color(boardInkArgb: post.accentColor) }

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Group {
                    if post.showsPicture() {
                        PostPatternThumbnail(pattern: post.pattern.map { $0.map(\.intValue) }, inks: post.inkColors, accent: accent, empty: post.emptyColor)
                    } else {
                        CoverArt(cells: post.coverCells(rows: 6, cols: 6), opacity: 0.55)
                            .padding(6)
                            .background(Color.backgroundDark, in: RoundedRectangle(cornerRadius: 10))
                    }
                }
                .frame(width: 56, height: 56)
                VStack(alignment: .leading, spacing: 2) {
                    Text(post.displayTitle)
                        .font(.app(15, .bold))
                        .foregroundStyle(Color.textPrimary)
                        .lineLimit(2)
                    Text(DisplayText.handle(post.author))
                        .font(.footnote)
                        .foregroundStyle(Color.textSecondary)
                        .lineLimit(1)
                    Label("\(post.likes)", systemImage: post.isLiked ? "heart.fill" : "heart")
                        .font(.caption)
                        .foregroundStyle(Color.textMuted)
                }
                Spacer(minLength: 0)
            }
            .padding(12)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(isSelected ? Color.surfaceVariantDark : Color.surfaceDark)
            .clipShape(RoundedRectangle(cornerRadius: 16))
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(isSelected ? Color.neonCyan : Color.borderDark, lineWidth: isSelected ? 1.5 : 1)
            )
            .contentShape(RoundedRectangle(cornerRadius: 16))
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isSelected ? [.isButton, .isSelected] : .isButton)
    }
}

extension PostItem {
    /// The pattern's colours as the current theme shows them, colour 1 first.
    var inkColors: [Color] {
        // On its own background the drawing keeps its colours in every theme.
        background == nil ? .pictureInks(palette) : palette.map { Color(argb: $0.int64Value) }
    }

    /// The colour of the empty cells.
    var emptyColor: Color { background.map { Color(argb: $0.int64Value) } ?? .surfaceVariantDark }
}

/// The post's pixel pattern drawn small, for thumbnails.
struct PostPatternThumbnail: View {
    let pattern: [[Int]]
    /// Colour 1 first; [accent] fills in when a colour is unknown.
    let inks: [Color]
    let accent: Color
    var empty: Color = .surfaceVariantDark

    var body: some View {
        Canvas { context, size in
            let rows = pattern.count
            let cols = pattern.map(\.count).max() ?? 0
            guard rows > 0, cols > 0 else { return }
            let cell = min(size.width / CGFloat(cols), size.height / CGFloat(rows))
            let origin = CGPoint(x: (size.width - cell * CGFloat(cols)) / 2, y: (size.height - cell * CGFloat(rows)) / 2)
            for (row, values) in pattern.enumerated() {
                for (col, value) in values.enumerated() {
                    let rect = CGRect(
                        x: origin.x + CGFloat(col) * cell, y: origin.y + CGFloat(row) * cell, width: cell, height: cell
                    ).insetBy(dx: cell * 0.06, dy: cell * 0.06)
                    context.fill(Path(rect), with: .color(value > 0 ? inks[safe: value - 1] ?? accent : empty))
                }
            }
        }
        .padding(6)
        .background(Color.backgroundDark)
        .clipShape(RoundedRectangle(cornerRadius: 10))
        .accessibilityHidden(true)
    }
}
