import Shared
import SwiftUI

/// The add-to-playlist picker for one puzzle: a check on the playlists that hold it, a tap adds or
/// removes it, and a new list can be made with the puzzle already in. Each presentation gets its own
/// `AddToPlaylistViewModel`.
struct AddToPlaylistSheet: View {
    let onClose: () -> Void
    @StateObject private var model: ObservedViewModel<AddToPlaylistViewModel, AddToPlaylistUiState>
    @State private var isCreating = false
    @State private var newName = ""

    init(puzzleId: String, onClose: @escaping () -> Void) {
        self.onClose = onClose
        _model = StateObject(wrappedValue: ObservedViewModel({ $0.addToPlaylistViewModel(puzzleId: puzzleId) }, state: \.uiState))
    }

    private var state: AddToPlaylistUiState { model.state }
    private var viewModel: AddToPlaylistViewModel { model.viewModel }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    if state.isLoading {
                        HStack { Spacer(); ProgressView(); Spacer() }
                    } else if let error = state.error {
                        Text(error.message()).foregroundStyle(Color.textMuted)
                    } else if state.playlists.isEmpty {
                        Text(L10n.string("playlist_none_yet")).foregroundStyle(Color.textMuted)
                    }
                    ForEach(state.playlists, id: \.id) { playlist in
                        Button { viewModel.toggle(playlistId: playlist.id) } label: {
                            HStack {
                                Label { Text(playlist.name) } icon: { Image(systemName: "square.stack.fill").foregroundStyle(Color(argb: playlist.coverColor)) }
                                Spacer()
                                Text(L10n.format("playlist_puzzle_count", Int(playlist.postCount)))
                                    .foregroundStyle(Color.textMuted)
                                Image(systemName: playlist.containsPuzzle ? "checkmark.circle.fill" : "circle")
                                    .foregroundStyle(playlist.containsPuzzle ? Color.neonCyan : Color.textMuted)
                                    .accessibilityHidden(true)
                            }
                        }
                        .foregroundStyle(Color.textPrimary)
                        .disabled(state.pendingIds.contains(playlist.id))
                        .accessibilityAddTraits(playlist.containsPuzzle ? .isSelected : [])
                        .accessibilityValue(playlist.containsPuzzle ? L10n.string("playlist_in_list") : "")
                    }
                }
                Section {
                    Button(L10n.string("playlist_create_new"), systemImage: "plus") {
                        newName = ""
                        isCreating = true
                    }
                    .foregroundStyle(Color.neonCyan)
                    .disabled(state.isCreating)
                }
            }
            .scrollContentBackground(.hidden)
            .navigationTitle(L10n.string("playlist_add_to_list"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.string("common_close"), systemImage: "xmark", action: onClose)
                }
            }
            .alert(L10n.string("playlist_new"), isPresented: $isCreating) {
                TextField(L10n.string("playlist_name"), text: $newName)
                Button(L10n.string("common_cancel"), role: .cancel) {}
                Button(L10n.string("common_add")) {
                    let name = newName.trimmingCharacters(in: .whitespaces)
                    if !name.isEmpty { viewModel.create(name: String(name.prefix(Int(Playlist.companion.MAX_NAME_LENGTH)))) }
                }
            }
        }
        .tint(.neonCyan)
        .noticeToast(failureText) { viewModel.dismissActionFailed() }
    }

    private var failureText: String? {
        if state.actionFailed { return L10n.string("action_failed") }
        return state.createError?.message()
    }
}
