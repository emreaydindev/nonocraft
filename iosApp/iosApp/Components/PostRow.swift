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
                        FramedPicture(art: post.art, cornerRadius: 10)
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
