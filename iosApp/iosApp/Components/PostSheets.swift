import Shared
import SwiftUI

/// What the feed-style screens (feed, profile, library detail) share: the three sheets opened from a post card.
struct PostSheetsModel {
    /// Puzzle whose comments sheet is open; the sheet loads them through its own `CommentsViewModel`.
    var commentsPuzzleId: String?
    /// Author of the post whose menu is open, or nil when the menu is closed.
    var menuPostAuthor: String?
    /// Puzzle whose add-to-playlist picker is open; the sheet has its own `AddToPlaylistViewModel`.
    var playlistPuzzleId: String?

    var closeComments: () -> Void
    var closeMenu: () -> Void
    var closePlaylistPicker: () -> Void
    var onPlay: () -> Void
    var onAddToPlaylist: () -> Void
    var onGoToProfile: () -> Void
    var onDownload: () -> Void
    /// Report the post whose menu is open; nil only closes the menu.
    var onReport: ((ReportReason) -> Void)? = nil
    /// Block the post's creator; nil hides the row (own posts, demo posts).
    var onBlock: (() -> Void)? = nil
    /// Guests who try to comment, like, report or block get a sign-in alert; nil leaves only "Not now".
    var onSignIn: (() -> Void)? = nil
    /// Inside one of your playlists: take the post out of it.
    var onRemoveFromPlaylist: (() -> Void)? = nil
    /// Library › Downloaded: the download row removes the download (D§6).
    var isDownloaded: Bool = false
    /// Only solved puzzles and the player's own; nil hides the row.
    var onUseAsAvatar: (() -> Void)? = nil
    /// A comment's author was tapped (the comments sheet closes first).
    var onOpenProfile: ((String) -> Void)? = nil
}

extension View {
    /// Comments, post menu and playlist picker as native sheets with detents. No custom sheet
    /// background, so they get the system Liquid Glass sheet on iOS 26.
    func postSheets(_ model: PostSheetsModel) -> some View {
        self
            .sheet(isPresented: .init(get: { model.commentsPuzzleId != nil }, set: { if !$0 { model.closeComments() } })) {
                if let puzzleId = model.commentsPuzzleId {
                    CommentsSheet(puzzleId: puzzleId, onClose: model.closeComments, onSignIn: model.onSignIn, onProfile: { userId in
                        model.closeComments()
                        model.onOpenProfile?(userId)
                    })
                        .presentationDetents([.medium, .large])
                        .presentationDragIndicator(.visible)
                }
            }
            .sheet(isPresented: .init(get: { model.menuPostAuthor != nil }, set: { if !$0 { model.closeMenu() } })) {
                PostMenuSheetContent(author: model.menuPostAuthor ?? "", model: model)
                    .presentationDetents([.medium])
                    .presentationDragIndicator(.visible)
            }
            .sheet(isPresented: .init(get: { model.playlistPuzzleId != nil }, set: { if !$0 { model.closePlaylistPicker() } })) {
                if let puzzleId = model.playlistPuzzleId {
                    AddToPlaylistSheet(puzzleId: puzzleId, onClose: model.closePlaylistPicker)
                        .presentationDetents([.medium, .large])
                }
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
                if let remove = model.onRemoveFromPlaylist {
                    row(L10n.string("post_menu_remove_from_playlist"), systemImage: "text.badge.minus", action: remove)
                }
                if model.isDownloaded {
                    row(L10n.string("post_menu_remove_download"), systemImage: "trash", action: model.onDownload)
                } else {
                    row(L10n.string("post_menu_download"), systemImage: "arrow.down.to.line", action: model.onDownload)
                }
                if let useAsAvatar = model.onUseAsAvatar {
                    row(L10n.string("post_menu_use_as_avatar"), systemImage: "person.crop.circle", action: useAsAvatar)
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
