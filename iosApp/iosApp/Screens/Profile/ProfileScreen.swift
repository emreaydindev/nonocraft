import Shared
import SwiftUI

/// A player's public profile: header with stats and follow state, their published puzzles.
struct ProfileScreen: View {
    let userId: String
    let onNavigateToProfile: (String) -> Void
    let onNavigateToFollowList: (String, FollowListKind) -> Void
    let onNavigateToCrafting: () -> Void
    var onNavigateToSignIn: () -> Void = {}
    @Environment(\.gameLauncher) private var gameLauncher

    @StateObject private var model: ObservedViewModel<ProfileViewModel, ProfileUiState>
    @State private var isConfirmingBlock = false

    init(userId: String, onNavigateToProfile: @escaping (String) -> Void, onNavigateToFollowList: @escaping (String, FollowListKind) -> Void, onNavigateToCrafting: @escaping () -> Void, onNavigateToSignIn: @escaping () -> Void = {}) {
        self.userId = userId
        self.onNavigateToProfile = onNavigateToProfile
        self.onNavigateToFollowList = onNavigateToFollowList
        self.onNavigateToCrafting = onNavigateToCrafting
        self.onNavigateToSignIn = onNavigateToSignIn
        _model = StateObject(wrappedValue: ObservedViewModel({ $0.profileViewModel(userId: userId) }, state: \.uiState))
    }

    private var uiState: ProfileUiState { model.state }
    private var viewModel: ProfileViewModel { model.viewModel }

    var body: some View {
        content
            .background { ScreenBackground { EmptyView() } }
            .navigationTitle(uiState.profile.map { DisplayText.handle($0.username) } ?? L10n.string("profile_title"))
            .navigationBarTitleDisplayMode(.inline)
            .postSheets(sheets)
            .blockConfirmation(isPresented: $isConfirmingBlock, username: uiState.profile?.username ?? "") { viewModel.blockUser() }
            .noticeToast(noticeText) { viewModel.dismissNotice() }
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

    @ViewBuilder
    private var content: some View {
        if uiState.isLoading {
            ProgressView().tint(.neonCyan).frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if uiState.profile == nil {
            CenteredScrollView { ErrorState(code: uiState.error ?? .unknown, onRetry: { viewModel.retry() }) }
        } else {
            ScrollView {
                LazyVStack(spacing: 20) {
                    header
                    if uiState.isBlocked {
                        note(L10n.string("profile_blocked"))
                    } else if uiState.posts.isEmpty, uiState.isOwnProfile {
                        EmptyState(
                            icon: "paintbrush.pointed.fill", title: L10n.string("profile_create_title"), message: L10n.string("profile_create_body"),
                            action: L10n.string("profile_create_action"), onAction: onNavigateToCrafting
                        )
                    } else if uiState.posts.isEmpty {
                        note(L10n.string("profile_empty_puzzles"))
                    }
                    ForEach(uiState.posts, id: \.id) { post in
                        PostCard(post: post, showFollowButton: false) { action in
                            switch action {
                            case .play: gameLauncher.choose(post.id, pattern: post.pattern)
                            case .like: viewModel.toggleLike(postId: post.id)
                            case .comment: viewModel.openComments(postId: post.id)
                            case .more: viewModel.openMenu(postId: post.id)
                            case .follow: viewModel.toggleFollow()
                            case .profile: break // already here
                            }
                        }
                    }
                    if uiState.isLoadingMore {
                        ProgressView().tint(.neonCyan).padding(16)
                    } else if uiState.canLoadMore {
                        Color.clear.frame(height: 1).onAppear { viewModel.loadMore() }
                    }
                }
                .padding(.horizontal, 18)
                .padding(.vertical, 16)
                .readableWidth(640)
            }
            .refreshable { await refresh() }
        }
    }

    private func refresh() async {
        viewModel.refresh()
        while model.state.isRefreshing {
            try? await Task.sleep(for: .milliseconds(100))
        }
    }

    @ViewBuilder
    private var header: some View {
        if let profile = uiState.profile {
            let accent: Color = profile.isPremium ? .gameGold : .neonCyan
            DashboardCard(cornerRadius: 24) {
                VStack(spacing: 0) {
                    // Pro players get the gold highlight.
                    PuzzleAvatar(avatar: uiState.visibleAvatar, name: profile.username, size: 80, accent: accent)
                    Text(DisplayText.handle(profile.username))
                        .font(.app(20, .bold))
                        .foregroundColor(profile.isPremium ? .gameGold : .textPrimary)
                        .multilineTextAlignment(.center)
                        .padding(.top, 12)
                    if let badge = profile.weeklyBadge?.intValue {
                        WeeklyBadge(place: badge).padding(.top, 6)
                    }
                    if !uiState.isBlocked && (profile.bio != nil || uiState.isOwnProfile) {
                        Text(profile.bio ?? L10n.string("common_bio_placeholder"))
                            .font(.subheadline)
                            .foregroundColor(.textMuted)
                            .multilineTextAlignment(.center)
                            .padding(.top, 4)
                    }
                    ProfileStatsRow(stats: [
                        ProfileStat(value: Int(profile.postsCount), label: L10n.string("profile_stat_puzzles")),
                        ProfileStat(value: Int(profile.likesCount), label: L10n.string("profile_stat_likes")),
                        ProfileStat(value: Int(profile.followersCount), label: L10n.string("profile_stat_followers")) {
                            onNavigateToFollowList(uiState.userId, .followers)
                        },
                        ProfileStat(value: Int(profile.followingCount), label: L10n.string("profile_stat_following")) {
                            onNavigateToFollowList(uiState.userId, .following)
                        },
                    ])
                    .padding(.top, 20)
                    if uiState.isBlocked {
                        Button(L10n.string("profile_unblock")) { viewModel.unblock() }
                            .buttonStyle(.appGlass)
                            .padding(.top, 20)
                    } else if uiState.showsFollowButton {
                        followButton(isFollowing: profile.isFollowing)
                            .padding(.top, 20)
                    }
                }
                .frame(maxWidth: .infinity)
                .padding(.horizontal, 24)
                .padding(.vertical, 28)
            }
        }
    }

    private func followButton(isFollowing: Bool) -> some View {
        Button { viewModel.toggleFollow() } label: {
            Text(L10n.string(isFollowing ? "post_following" : "post_follow")).frame(minWidth: 120)
        }
        .font(.subheadline.weight(.bold))
        .buttonStyle(isFollowing ? AppGlassButtonStyle.appGlass : .appGlassProminent)
        .tint(.neonCyan)
        .disabled(uiState.isFollowPending)
    }

    private func note(_ text: String) -> some View {
        Text(text)
            .font(.subheadline)
            .foregroundColor(.textMuted)
            .multilineTextAlignment(.center)
            .padding(24)
    }

    private var noticeText: String? {
        switch uiState.notice {
        case let notice?: notice.message
        case nil: nil
        }
    }

    private var signInPrompt: Binding<Bool> {
        Binding(get: { uiState.showSignInPrompt }, set: { if !$0 { viewModel.dismissSignInPrompt() } })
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
            onGoToProfile: { viewModel.closeMenu() },
            onDownload: { if let menuPost { viewModel.downloadPuzzle(postId: menuPost.id) } },
            onReport: menuPost.flatMap { post in post.isOwn(myUserId: uiState.myUserId) ? nil : { viewModel.reportPost(postId: post.id, reason: $0) } },
            deletableTitle: menuPost.flatMap { $0.isOwn(myUserId: uiState.myUserId) ? $0.title : nil },
            onDelete: { if let menuPost { viewModel.deletePost(postId: menuPost.id) } },
            onBlock: uiState.isOwnProfile ? nil : { viewModel.blockUser() },
            onSignIn: {
                viewModel.closeComments()
                onNavigateToSignIn()
            },
            onUseAsAvatar: menuPost.flatMap { post in post.canBeAvatar(myUserId: uiState.myUserId) ? { viewModel.useAsAvatar(postId: post.id) } : nil },
            onOpenProfile: onNavigateToProfile
        )
    }
}
