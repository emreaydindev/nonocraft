import Shared
import SwiftUI

struct FeedScreen: View {
    let onNavigateToGame: (String) -> Void
    @Environment(\.gameLauncher) private var gameLauncher
    let onNavigateToProfile: (String) -> Void
    let onNavigateToCrafting: () -> Void
    var onNavigateToSignIn: () -> Void = {}

    @StateObject private var model = ObservedViewModel({ $0.feedViewModel() }, state: \.uiState)

    private var uiState: FeedUiState { model.state }
    private var viewModel: FeedViewModel { model.viewModel }

    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    /// Post shown in the preview pane of the two-pane layout; the first post until one is picked.
    @State private var selectedPostId: String?

    var body: some View {
        Group {
            if horizontalSizeClass == .regular {
                twoPane
            } else {
                singleColumn
            }
        }
        .background { ScreenBackground { EmptyView() } }
        .navigationTitle(L10n.string("feed_title"))
        // Large title on the same row as the toolbar button instead of a row below it.
        .toolbarTitleDisplayMode(.inlineLarge)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                CreateButton(action: onNavigateToCrafting)
            }
        }
        .postSheets(sheets)
        .noticeToast(feedNoticeText) { viewModel.dismissNotice() }
        .alert(L10n.string("feed_sign_in_title"), isPresented: signInPrompt) {
            Button(L10n.string("crafting_publish_sign_in_button")) {
                viewModel.dismissSignInPrompt()
                onNavigateToSignIn()
            }
            Button(L10n.string("common_not_now"), role: .cancel) { viewModel.dismissSignInPrompt() }
        } message: {
            Text(L10n.string("feed_sign_in_message"))
        }
    }

    private var feedNoticeText: String? {
        switch uiState.notice {
        case let notice?: notice.message
        case nil: nil
        }
    }

    private var signInPrompt: Binding<Bool> {
        Binding(get: { uiState.showSignInPrompt }, set: { if !$0 { viewModel.dismissSignInPrompt() } })
    }

    /// Pull to refresh: waits until the shared refresh finishes so the system spinner stays up meanwhile.
    private func refresh() async {
        viewModel.refresh()
        while model.state.isRefreshing {
            try? await Task.sleep(for: .milliseconds(100))
        }
    }

    /// End of the list: spinner while the next page loads, and a trigger that asks for it when it scrolls into view.
    @ViewBuilder
    private var pagingFooter: some View {
        if uiState.isLoadingMore {
            ProgressView().tint(.neonCyan).padding(16)
        } else if uiState.canLoadMore && !uiState.posts.isEmpty {
            Color.clear
                .frame(height: 1)
                .onAppear { viewModel.loadMore() }
        }
    }

    /// Phones and narrow windows: filters on top, full post cards below.
    private var singleColumn: some View {
        ScrollView {
            LazyVStack(spacing: 20) {
                filterRow
                    .padding(.horizontal, -18)
                feedState {
                    // Posts with a native ad after every 8th for free players (D§11).
                    ForEach(uiState.entries, id: \.key) { entry in
                        switch onEnum(of: entry) {
                        case .post(let item): card(item.post)
                        case .nativeAd(let ad): NativeAdCard(slot: Int(ad.slot))
                        }
                    }
                    pagingFooter
                }
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 24)
            .readableWidth(640)
        }
        .refreshable { await refresh() }
    }

    /// iPad, the iPhone Duo inner screen and wide windows: post list on the left, the picked post's card on
    /// the right.
    private var twoPane: some View {
        HStack(spacing: 0) {
            ScrollView {
                LazyVStack(spacing: 10) {
                    filterRow
                        .padding(.horizontal, -18)
                        .padding(.bottom, 6)
                    feedState {
                        ForEach(uiState.entries, id: \.key) { entry in
                            switch onEnum(of: entry) {
                            case .post(let item):
                                PostRow(post: item.post, isSelected: item.post.id == selectedPost?.id) {
                                    selectedPostId = item.post.id
                                }
                            case .nativeAd(let ad):
                                NativeAdCard(slot: Int(ad.slot))
                            }
                        }
                        pagingFooter
                    }
                }
                .padding(.horizontal, 18)
                .padding(.bottom, 24)
            }
            .refreshable { await refresh() }
            .frame(width: 360)

            Rectangle()
                .fill(Color.borderDark)
                .frame(width: 1)
                .ignoresSafeArea(edges: .bottom)

            ScrollView {
                if let post = selectedPost {
                    card(post)
                        .padding(.horizontal, 24)
                        .padding(.vertical, 8)
                        .readableWidth(640)
                        .id(post.id)
                }
            }
            .frame(maxWidth: .infinity)
        }
    }

    private var selectedPost: PostItem? {
        uiState.posts.first { $0.id == selectedPostId } ?? uiState.posts.first
    }

    /// Loading, error and empty states; the posts otherwise.
    @ViewBuilder
    private func feedState<Posts: View>(@ViewBuilder posts: () -> Posts) -> some View {
        if uiState.isLoading {
            ProgressView().tint(.neonCyan).padding(32)
        } else if let error = uiState.error {
            ContentUnavailableView(error.message(.feed), systemImage: "wifi.exclamationmark")
                .foregroundStyle(Color.dangerRed)
        } else if uiState.posts.isEmpty {
            let isFollowing = uiState.selectedTab == .following
            if uiState.handDrawnOnly {
                EmptyState(icon: "paintbrush.pointed.fill", title: L10n.string("feed_empty_hand"), message: L10n.string("feed_empty_hand_body"))
            } else {
                EmptyState(
                    icon: isFollowing ? "person.2.fill" : "square.grid.3x3.fill",
                    title: L10n.string(isFollowing ? "feed_empty_following" : "feed_empty"),
                    message: L10n.string(isFollowing ? "feed_empty_following_body" : "feed_empty_body")
                )
            }
        } else {
            posts()
        }
    }

    private func card(_ post: PostItem) -> some View {
        PostCard(post: post, showFollowButton: uiState.showsFollow(post: post)) { action in
            handle(action, for: post)
        }
    }

    /// Feed tabs as glass chips. The selected Newest / Most liked chip opens a menu with the time range.
    private var filterRow: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 10) {
                handDrawnChip
                ForEach(FeedTab.allCases, id: \.self) { tab in
                    let isSelected = tab == uiState.selectedTab
                    let supportsTimeRange = tab == .latest || tab == .mostLiked
                    if isSelected && supportsTimeRange {
                        Menu {
                            Picker(L10n.string("time_range_title"), selection: timeRange) {
                                ForEach(TimeRange.allCases, id: \.self) { Text($0.label).tag($0) }
                            }
                        } label: {
                            // Menus ignore custom button styles, so the selected look is drawn here:
                            // same capsule and size as the prominent glass chip.
                            chipLabel(tab.label, showsMenuIndicator: true, isSelected: true)
                                .padding(.horizontal, 16)
                                .padding(.vertical, 6)
                                .background(Color.neonCyan, in: Capsule())
                                .contentShape(Capsule())
                        }
                        .accessibilityAddTraits(.isSelected)
                    } else {
                        Button { viewModel.selectTab(tab: tab) } label: {
                            chipLabel(tab.label, showsMenuIndicator: supportsTimeRange, isSelected: isSelected)
                        }
                        .buttonStyle(isSelected ? AppGlassButtonStyle.appGlassProminent : .appGlass)
                        .tint(.neonCyan)
                        .accessibilityAddTraits(isSelected ? .isSelected : [])
                    }
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 4)
        }
        .scrollClipDisabled()
        // Clip sideways only, so chips don't scroll under a side status bar (the Duo outer screen keeps
        // its clock at the trailing edge) while the glass shadows above and below stay visible.
        .mask(Rectangle().padding(.vertical, -24))
    }

    /// First in the row: real pixel art is what Explore is for (D§10). Combines with any tab.
    private var handDrawnChip: some View {
        let isOn = uiState.handDrawnOnly
        return Button { viewModel.toggleHandDrawn() } label: {
            Label(L10n.string("feed_filter_hand"), systemImage: isOn ? "checkmark" : "paintbrush.pointed.fill")
                .font(.subheadline.weight(isOn ? .bold : .medium))
                .foregroundStyle(isOn ? Color.onAccent : Color.textPrimary)
        }
        .buttonStyle(isOn ? AppGlassButtonStyle.appGlassProminent : .appGlass)
        .tint(.purpleAccent)
        .accessibilityAddTraits(isOn ? [.isToggle, .isSelected] : .isToggle)
    }

    private func chipLabel(_ title: String, showsMenuIndicator: Bool, isSelected: Bool) -> some View {
        HStack(spacing: 6) {
            Text(title)
            if showsMenuIndicator {
                Image(systemName: "chevron.down")
                    .font(.caption2.weight(.bold))
            }
        }
        .font(.subheadline.weight(isSelected ? .bold : .medium))
        .foregroundStyle(isSelected ? Color.onNeon : Color.textPrimary)
    }

    private var timeRange: Binding<TimeRange> {
        Binding(get: { uiState.selectedTimeRange }, set: { viewModel.selectTimeRange(range: $0) })
    }

    private func handle(_ action: PostCardAction, for post: PostItem) {
        switch action {
        case .play: gameLauncher.choose(post.id, pattern: post.pattern)
        case .profile: if let authorId = post.authorId { onNavigateToProfile(authorId) }
        case .like: viewModel.toggleLike(postId: post.id)
        case .comment: viewModel.openComments(postId: post.id)
        case .more: viewModel.openMenu(postId: post.id)
        case .follow: viewModel.toggleFollow(postId: post.id)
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
            onBlock: menuPost.flatMap { post in
                guard let authorId = post.authorId, authorId != uiState.myUserId, post.author != nil else { return nil }
                return { viewModel.blockAuthor(postId: post.id) }
            },
            onSignIn: {
                viewModel.closeComments()
                onNavigateToSignIn()
            },
            onUseAsAvatar: menuPost.flatMap { post in post.canBeAvatar(myUserId: uiState.myUserId) ? { viewModel.useAsAvatar(postId: post.id) } : nil },
            onOpenProfile: onNavigateToProfile
        )
    }
}
