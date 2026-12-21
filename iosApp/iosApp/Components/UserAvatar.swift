import Shared
import SwiftUI

/// A `PuzzleAvatar` that loads its own puzzle (cached in shared), for post cards, comments and user rows.
struct UserAvatar: View {
    let puzzleId: String?
    let name: String
    let size: CGFloat
    var accent: Color = .neonCyan

    @State private var avatar: Avatar?

    var body: some View {
        PuzzleAvatar(avatar: avatar, name: name, size: size, accent: accent)
            .task(id: puzzleId) {
                guard let puzzleId else { avatar = nil; return }
                avatar = try? await loadAvatar(puzzleId: puzzleId)
            }
    }
}
