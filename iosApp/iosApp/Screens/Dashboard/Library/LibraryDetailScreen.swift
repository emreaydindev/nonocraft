import Shared
import SwiftUI

/// A library section or playlist as its own page (phones, narrow windows).
struct LibraryDetailScreen: View {
    let categoryId: String
    let onNavigateToGame: (String) -> Void
    let onNavigateToProfile: (String) -> Void
    let onNavigateToDraft: (String) -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        LibraryDetailContent(
            categoryId: categoryId,
            showsTitleHeader: false,
            onNavigateToGame: onNavigateToGame,
            onNavigateToProfile: onNavigateToProfile,
            onNavigateToDraft: onNavigateToDraft,
            onPlaylistGone: { dismiss() }
        )
        .background { ScreenBackground { EmptyView() } }
    }
}

/// Posts of one library section or playlist. Used as a page, and as the content pane of the Library's
/// two-pane layout, where it shows its title as a heading instead of in the navigation bar.
struct LibraryDetailContent: View {
    let categoryId: String
    let showsTitleHeader: Bool
    let onNavigateToGame: (String) -> Void
    @Environment(\.gameLauncher) private var gameLauncher
    let onNavigateToProfile: (String) -> Void
    /// Library › Drafts: a post opens the editor instead of the game.
    let onNavigateToDraft: (String) -> Void
    /// The playlist was deleted (here or elsewhere).
    let onPlaylistGone: () -> Void

    @StateObject private var model: ObservedViewModel<LibraryDetailViewModel, LibraryDetailUiState>
    @State private var renameText = ""
    @State private var hasAppeared = false
    @State private var isRenaming = false
    @State private var isConfirmingDelete = false

    init(
        categoryId: String,
        showsTitleHeader: Bool,
        onNavigateToGame: @escaping (String) -> Void,
        onNavigateToProfile: @escaping (String) -> Void,
        onNavigateToDraft: @escaping (String) -> Void,
        onPlaylistGone: @escaping () -> Void
    ) {
        self.categoryId = categoryId
        self.showsTitleHeader = showsTitleHeader
        self.onNavigateToGame = onNavigateToGame
        self.onNavigateToProfile = onNavigateToProfile
        self.onNavigateToDraft = onNavigateToDraft
        self.onPlaylistGone = onPlaylistGone
        _model = StateObject(wrappedValue: ObservedViewModel(
            { $0.libraryDetailViewModel(categoryId: categoryId) }, state: \.uiState
        ))
    }

    private var uiState: LibraryDetailUiState { model.state }
    private var viewModel: LibraryDetailViewModel { model.viewModel }

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 20) {
                if showsTitleHeader {
                    HStack {
                        Text(uiState.category.title(playlistName: uiState.playlistName))
                            .font(.app(22, .bold))
                            .foregroundStyle(Color.textPrimary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .accessibilityAddTraits(.isHeader)
                        if showsPlaylistMenu { playlistMenu.buttonStyle(.appGlass) }
                    }
                }
                if uiState.isDownloads && !uiState.posts.isEmpty {
                    downloadsSummary
                }
                ForEach(uiState.posts, id: \.id) { post in
                    PostCard(post: post, showFollowButton: false, showSocialActions: !uiState.isDrafts, myUserId: uiState.myUserId) { action in
                        switch action {
                        case .play:
                            if uiState.isDrafts { onNavigateToDraft(post.id) } else { gameLauncher.choose(post.id, pattern: post.pattern) }
                        case .profile: if let authorId = post.authorId { onNavigateToProfile(authorId) }
                        case .like: viewModel.handlePostAction(action: PostActionLikeClick(postId: post.id))
                        case .comment: viewModel.openComments(postId: post.id)
                        case .more: viewModel.openMenu(postId: post.id)
                        case .follow: viewModel.handlePostAction(action: PostActionFollowClick(postId: post.id))
                        }
                    }
                    .onAppear { if post.id == uiState.posts.last?.id { viewModel.loadMore() } }
                }
                if uiState.isLoadingMore { ProgressView().tint(.neonCyan) }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 16)
            .frame(maxWidth: 640)
            .frame(maxWidth: .infinity)
        }
        .overlay {
            if uiState.isLoading {
                ProgressView().tint(.neonCyan)
            } else if let error = uiState.error, uiState.posts.isEmpty {
                if error == .unauthorized {
                    EmptyState(icon: "person.crop.circle", title: L10n.string("library_empty_guest"))
                } else {
                    ContentUnavailableView(error.message(), systemImage: "wifi.exclamationmark")
                }
            } else if uiState.posts.isEmpty {
                emptyState
            }
        }
        .modifier(InlineNavigationTitle(title: uiState.category.title(playlistName: uiState.playlistName), isEnabled: !showsTitleHeader))
        .toolbar {
            if !showsTitleHeader && showsPlaylistMenu {
                ToolbarItem(placement: .topBarTrailing) { playlistMenu }
            }
        }
        .refreshable {
            viewModel.refresh()
            while model.state.isRefreshing { try? await Task.sleep(for: .milliseconds(100)) }
        }
        // Back from a game or another screen: solved, liked and published puzzles show up.
        .onAppear {
            if hasAppeared { viewModel.onReturn() }
            hasAppeared = true
        }
        .postSheets(sheets)
        .onChange(of: uiState.isPlaylistGone) { _, gone in if gone { onPlaylistGone() } }
        .noticeToast(uiState.playlistActionFailed ? L10n.string("action_failed") : nil) { viewModel.dismissPlaylistActionFailed() }
        .noticeToast(uiState.notice?.message) { viewModel.dismissNotice() }
        .alert(L10n.string("playlist_rename"), isPresented: $isRenaming) {
            TextField(L10n.string("playlist_name"), text: $renameText)
            Button(L10n.string("common_cancel"), role: .cancel) {}
            Button(L10n.string("common_save")) {
                let name = renameText.trimmingCharacters(in: .whitespaces)
                if !name.isEmpty { viewModel.renamePlaylist(name: String(name.prefix(Int(Playlist.companion.MAX_NAME_LENGTH)))) }
            }
        }
        .alert(L10n.format("playlist_delete_title", uiState.playlistName ?? ""), isPresented: $isConfirmingDelete) {
            Button(L10n.string("common_delete"), role: .destructive) { viewModel.deletePlaylist() }
            Button(L10n.string("common_cancel"), role: .cancel) {}
        } message: {
            Text(L10n.string("playlist_delete_body"))
        }
    }

    /// Why the list is empty and how to fill it.
    @ViewBuilder private var emptyState: some View {
        switch uiState.category {
        case .liked:
            EmptyState(icon: "heart.fill", title: L10n.string("library_empty_liked"), message: L10n.string("library_empty_liked_body"), tint: .dangerRed)
        case .downloaded:
            EmptyState(icon: "arrow.down.to.line", title: L10n.string("library_empty_downloaded"), message: L10n.string("library_downloads_empty"), tint: .gameGold)
        case .shared:
            EmptyState(icon: "paintpalette.fill", title: L10n.string("library_empty_shared"), message: L10n.string("library_empty_shared_body"))
        case .drafts:
            EmptyState(icon: "pencil", title: L10n.string("library_empty_drafts"), message: L10n.string("library_empty_drafts_body"), tint: .textSecondary)
        case .completed:
            EmptyState(icon: "checkmark.circle.fill", title: L10n.string("library_empty_solved"), message: L10n.string("library_empty_solved_body"), tint: .brightGreen)
        case .dailies:
            EmptyState(icon: "calendar", title: L10n.string("library_empty_dailies"), tint: .purpleAccent)
        case .playlist:
            EmptyState(icon: "square.stack.fill", title: L10n.string("library_empty_playlist"), message: L10n.string("library_empty_playlist_body"))
        }
    }

    /// Downloaded: manual downloads against the plan's limit, Pro's auto levels, results waiting to sync (D§6).
    private var downloadsSummary: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(L10n.format("library_downloads_summary", uiState.manualDownloads, uiState.downloadLimit))
            if uiState.autoDownloads > 0 { Text(L10n.format("library_downloads_auto", uiState.autoDownloads)) }
            if uiState.pendingResults > 0 { Text(L10n.format("library_downloads_pending", uiState.pendingResults)) }
        }
        .font(.app(14))
        .foregroundStyle(Color.textSecondary)
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }

    private var showsPlaylistMenu: Bool { uiState.isPlaylist && uiState.playlistName != nil }

    /// Rename and delete for one of your playlists.
    private var playlistMenu: some View {
        Menu {
            Button(L10n.string("playlist_rename"), systemImage: "pencil") {
                renameText = uiState.playlistName ?? ""
                isRenaming = true
            }
            Button(L10n.string("playlist_delete"), systemImage: "trash", role: .destructive) { isConfirmingDelete = true }
                .tint(.dangerRed)
        } label: {
            Label(L10n.string("playlist_options"), systemImage: "ellipsis")
                .labelStyle(.iconOnly)
        }
    }

    private var sheets: PostSheetsModel {
        let menuPost = uiState.posts.first { $0.id == uiState.activeMenuPostId }
        return PostSheetsModel(
            commentsPuzzleId: uiState.activeCommentPostId,
            menuPostAuthor: menuPost?.author,
            playlistPuzzleId: uiState.activePlaylistPostId,
            closeComments: { viewModel.closeComments() },
            closeMenu: { viewModel.closeMenu() },
            closePlaylistPicker: { viewModel.closePlaylistDialog() },
            onPlay: {
                viewModel.closeMenu()
                if let menuPost { gameLauncher.choose(menuPost.id, pattern: menuPost.pattern) }
            },
            onAddToPlaylist: { viewModel.openPlaylistDialog() },
            onGoToProfile: {
                viewModel.closeMenu()
                if let authorId = menuPost?.authorId { onNavigateToProfile(authorId) }
            },
            onDownload: { if let menuPost { viewModel.downloadPuzzle(postId: menuPost.id) } },
            onReport: menuPost.flatMap { post in post.isOwn(myUserId: uiState.myUserId) ? nil : { viewModel.reportPost(postId: post.id, reason: $0) } },
            deletableTitle: menuPost.flatMap { $0.isOwn(myUserId: uiState.myUserId) ? $0.title : nil },
            onDelete: { if let menuPost { viewModel.deletePost(postId: menuPost.id) } },
            onRemoveFromPlaylist: uiState.isPlaylist ? { if let menuPost { viewModel.removeFromPlaylist(postId: menuPost.id) } } : nil,
            isDownloaded: uiState.isDownloads,
            onUseAsAvatar: menuPost.flatMap { post in post.canBeAvatar(myUserId: uiState.myUserId) ? { viewModel.useAsAvatar(postId: post.id) } : nil },
            onOpenProfile: onNavigateToProfile
        )
    }
}

/// Sets the inline navigation title only when the content is a page of its own; as a pane it must not
/// replace the title of the screen that hosts it.
private struct InlineNavigationTitle: ViewModifier {
    let title: String
    let isEnabled: Bool

    func body(content: Content) -> some View {
        if isEnabled {
            content
                .navigationTitle(title)
                .navigationBarTitleDisplayMode(.inline)
        } else {
            content
        }
    }
}
