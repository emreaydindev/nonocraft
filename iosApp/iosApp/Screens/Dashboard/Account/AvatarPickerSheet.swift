import Shared
import SwiftUI

/// The profile picture: one of the player's own puzzles or one they solved, or a new drawing.
struct AvatarPickerSheet: View {
    let onClose: () -> Void
    let onDraw: () -> Void

    @StateObject private var model = ObservedViewModel({ $0.avatarPickerViewModel() }, state: \.uiState)
    private var state: AvatarPickerUiState { model.state }

    var body: some View {
        NavigationStack {
            content
                .navigationTitle(L10n.string("avatar_picker_title"))
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button(L10n.string("common_close"), systemImage: "xmark", action: onClose)
                    }
                    ToolbarItem(placement: .bottomBar) {
                        Button(action: onDraw) {
                            Label(L10n.string("avatar_picker_draw"), systemImage: "paintbrush.pointed.fill").labelStyle(.titleAndIcon)
                        }
                    }
                }
        }
        .tint(.neonCyan)
        .onChange(of: state.isDone) { _, done in if done { onClose() } }
        .noticeToast(state.saveFailed ? L10n.string("action_failed") : nil) { model.viewModel.dismissFailure() }
    }

    @ViewBuilder private var content: some View {
        if state.showsLoading {
            ProgressView().frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if let error = state.error {
            ErrorState(code: error, isCompact: true, onRetry: { model.viewModel.load() })
        } else if state.puzzles.isEmpty {
            EmptyState(icon: "person.crop.square", title: L10n.string("avatar_picker_empty"), message: L10n.string("avatar_picker_empty_body"))
        } else {
            ScrollView {
                Text(L10n.string("avatar_picker_body"))
                    .font(.subheadline)
                    .foregroundStyle(Color.textMuted)
                    .frame(maxWidth: .infinity, alignment: .leading)
                LazyVGrid(columns: [GridItem(.adaptive(minimum: 88), spacing: 12)], spacing: 12) {
                    ForEach(state.puzzles, id: \.id) { picture($0) }
                }
            }
            .contentMargins(18, for: .scrollContent)
        }
    }

    private func picture(_ post: PostItem) -> some View {
        let isCurrent = post.id == state.currentPuzzleId
        return Button { model.viewModel.pick(puzzleId: post.id) } label: {
            PostPatternThumbnail(pattern: post.pattern.map { $0.map(\.intValue) }, inks: post.inkColors, accent: Color(boardInkArgb: post.accentColor), empty: post.emptyColor)
                .aspectRatio(1, contentMode: .fit)
                .overlay(
                    RoundedRectangle(cornerRadius: 10)
                        .strokeBorder(isCurrent ? Color.neonCyan : Color.borderDark, lineWidth: isCurrent ? 3 : 1)
                )
                .overlay { if post.id == state.savingId { ProgressView() } }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(post.title.isEmpty ? L10n.string("crafting_untitled") : post.title)
        .accessibilityAddTraits(isCurrent ? .isSelected : [])
    }
}
