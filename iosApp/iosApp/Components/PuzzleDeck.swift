import Shared
import SwiftUI

/// The last puzzles of a playlist as a fanned deck of cards, the newest on top.
struct PuzzleDeck: View {
    let covers: [PlaylistCover]
    let tint: Color

    var body: some View {
        GeometryReader { space in
            let side = space.size.height * 0.76
            let shape = RoundedRectangle(cornerRadius: 10, style: .continuous)
            ZStack {
                ForEach(covers.indices, id: \.self) { index in
                    ZStack {
                        if let art = covers[index].art {
                            FramedPicture(art: art, cornerRadius: 10)
                        } else {
                            Image(systemName: "puzzlepiece.fill").font(.system(size: side * 0.34)).foregroundStyle(tint)
                        }
                    }
                    .frame(width: side, height: side)
                    .background(Color.surfaceVariantDark, in: shape)
                    .clipShape(shape)
                    .overlay(shape.strokeBorder(tint.opacity(0.6), lineWidth: 1.5))
                    .shadow(color: .black.opacity(0.25), radius: 3, y: 2)
                    .rotationEffect(.degrees(9 * turn(index)))
                    .offset(x: side * 0.34 * turn(index), y: side * 0.04 * CGFloat(index))
                    // The newest card is first in the list and lies on top.
                    .zIndex(Double(-index))
                }
            }
            .frame(width: space.size.width, height: space.size.height)
        }
        .accessibilityHidden(true)
    }

    /// The top card stays straight; the next goes right, the last left.
    private func turn(_ index: Int) -> CGFloat { index == 0 ? 0 : index == 1 ? 1 : -1 }
}
