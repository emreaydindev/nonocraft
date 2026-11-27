import Shared
import SwiftUI

struct PlaylistRowData: Identifiable {
    let id: String
    let name: String
    let postCount: Int
}

/// What the feed-style screens (feed, profile, library detail) share: the three sheets opened from a post card.
struct PostSheetsModel {
    /// Puzzle whose comments sheet is open; the sheet loads them through its own `CommentsViewModel`.
    var commentsPuzzleId: String?
    var playlists: [PlaylistRowData]
    /// Author of the post whose menu is open, or nil when the menu is closed.
    var menuPostAuthor: String?
    var isPlaylistPickerOpen: Bool

    var closeComments: () -> Void
    var closeMenu: () -> Void
    var closePlaylistPicker: () -> Void
    var onPlay: () -> Void
    var onAddToPlaylist: () -> Void
    var onGoToProfile: () -> Void
    var onDownload: () -> Void
    var onSelectPlaylist: (String) -> Void
    var onCreatePlaylist: (String) -> Void
    /// Report the post whose menu is open; nil only closes the menu.
    var onReport: ((ReportReason) -> Void)? = nil
    /// Block the post's creator; nil hides the row (own posts, demo posts).
    var onBlock: (() -> Void)? = nil
    /// Guests who try to comment, like, report or block get a sign-in alert; nil leaves only "Not now".
    var onSignIn: (() -> Void)? = nil
}

extension View {
    /// Comments, post menu and playlist picker as native sheets with detents. No custom sheet
    /// background, so they get the system Liquid Glass sheet on iOS 26.
    func postSheets(_ model: PostSheetsModel) -> some View {
        self
            .sheet(isPresented: .init(get: { model.commentsPuzzleId != nil }, set: { if !$0 { model.closeComments() } })) {
                if let puzzleId = model.commentsPuzzleId {
                    CommentsSheet(puzzleId: puzzleId, onClose: model.closeComments, onSignIn: model.onSignIn)
                        .presentationDetents([.medium, .large])
                        .presentationDragIndicator(.visible)
                }
            }
            .sheet(isPresented: .init(get: { model.menuPostAuthor != nil }, set: { if !$0 { model.closeMenu() } })) {
                PostMenuSheetContent(author: model.menuPostAuthor ?? "", model: model)
                    .presentationDetents([.medium])
                    .presentationDragIndicator(.visible)
            }
            .sheet(isPresented: .init(get: { model.isPlaylistPickerOpen }, set: { if !$0 { model.closePlaylistPicker() } })) {
                PlaylistSelectionSheet(model: model)
                    .presentationDetents([.medium, .large])
            }
    }
}

private struct PostMenuSheetContent: View {
    let author: String
    let model: PostSheetsModel
    @State private var isReporting = false
    @State private var isBlocking = false

    var body: some View {
        List {
            Section {
                row(L10n.string("post_menu_play_now"), systemImage: "play.fill", action: model.onPlay)
                row(L10n.string("post_menu_save"), systemImage: "bookmark", action: model.closeMenu)
                row(L10n.string("post_menu_add_to_playlist"), systemImage: "text.badge.plus", action: model.onAddToPlaylist)
                Button(action: model.onDownload) {
                    HStack {
                        Label(L10n.string("post_menu_download"), systemImage: "arrow.down.to.line")
                        Spacer()
                        ProBadge()
                    }
                }
                row(L10n.format("post_menu_go_to_profile", author), systemImage: "person.fill", action: model.onGoToProfile)
            }
            Section {
                Button(role: .destructive) {
                    if model.onReport != nil { isReporting = true } else { model.closeMenu() }
                } label: {
                    Label(L10n.string("common_report"), systemImage: "exclamationmark.bubble.fill")
                }
                .foregroundStyle(Color.dangerRed)
                if model.onBlock != nil {
                    Button(role: .destructive) { isBlocking = true } label: {
                        Label(L10n.format("block_user", author), systemImage: "nosign")
                    }
                    .foregroundStyle(Color.dangerRed)
                }
            }
        }
        .reportReasonDialog(isPresented: $isReporting) { model.onReport?($0) }
        .blockConfirmation(isPresented: $isBlocking, username: author) { model.onBlock?() }
        .foregroundStyle(Color.textPrimary)
        .scrollContentBackground(.hidden)
        .scrollBounceBehavior(.basedOnSize)
    }

    private func row(_ title: String, systemImage: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Label(title, systemImage: systemImage)
        }
    }
}

private struct PlaylistSelectionSheet: View {
    let model: PostSheetsModel
    @State private var isCreating = false
    @State private var newName = ""

    var body: some View {
        NavigationStack {
            List {
                Section {
                    ForEach(model.playlists) { playlist in
                        Button { model.onSelectPlaylist(playlist.id) } label: {
                            LabeledContent {
                                Text(L10n.format("playlist_puzzle_count", playlist.postCount))
                            } label: {
                                Label(playlist.name, systemImage: "music.note.list")
                            }
                        }
                        .foregroundStyle(Color.textPrimary)
                    }
                }
                Section {
                    Button(L10n.string("playlist_create_new"), systemImage: "plus") {
                        newName = ""
                        isCreating = true
                    }
                    .foregroundStyle(Color.purpleAccent)
                }
            }
            .scrollContentBackground(.hidden)
            .navigationTitle(L10n.string("playlist_add_to_list"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.string("common_close"), systemImage: "xmark", action: model.closePlaylistPicker)
                }
            }
            .alert(L10n.string("playlist_new"), isPresented: $isCreating) {
                TextField(L10n.string("playlist_name"), text: $newName)
                Button(L10n.string("common_cancel"), role: .cancel) {}
                Button(L10n.string("common_add")) {
                    let name = newName.trimmingCharacters(in: .whitespaces)
                    if !name.isEmpty { model.onCreatePlaylist(name) }
                }
            }
        }
        .tint(.purpleAccent)
    }
}
