import Shared
import SwiftUI

/// Who follows a player, or whom they follow, with a follow button per row.
struct FollowListScreen: View {
    let onNavigateToProfile: (String) -> Void
    var onNavigateToSignIn: () -> Void = {}

    @StateObject private var model: ObservedViewModel<FollowListViewModel, FollowListUiState>

    /// `kind`: `followers` or `following`.
    init(userId: String, kind: String, onNavigateToProfile: @escaping (String) -> Void, onNavigateToSignIn: @escaping () -> Void = {}) {
        self.onNavigateToProfile = onNavigateToProfile
        self.onNavigateToSignIn = onNavigateToSignIn
        _model = StateObject(wrappedValue: ObservedViewModel({ $0.followListViewModel(userId: userId, kind: kind) }, state: \.uiState))
    }

    private var uiState: FollowListUiState { model.state }
    private var viewModel: FollowListViewModel { model.viewModel }
    private var isFollowers: Bool { uiState.kind == .followers }

    @ScaledMetric(relativeTo: .body) private var avatarSize: CGFloat = 44
    @State private var hasAppeared = false

    var body: some View {
        content
            .background { ScreenBackground { EmptyView() } }
            .navigationTitle(L10n.string(isFollowers ? "follow_list_followers_title" : "follow_list_following_title"))
            .navigationBarTitleDisplayMode(.inline)
            // Back from a profile: a follow, unfollow or block there shows here.
            .onAppear {
                if hasAppeared { viewModel.onReturn() }
                hasAppeared = true
            }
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
        } else if let error = uiState.error {
            ContentUnavailableView {
                Label(error.message(.general), systemImage: "wifi.exclamationmark").foregroundStyle(Color.dangerRed)
            } actions: {
                Button(L10n.string("common_retry_short")) { viewModel.retry() }.tint(.neonCyan)
            }
        } else if uiState.users.isEmpty {
            EmptyState(
                icon: "person.2.fill",
                title: L10n.string(isFollowers ? "follow_list_empty_followers" : "follow_list_empty_following"),
                message: L10n.string(isFollowers ? "follow_list_empty_followers_body" : "follow_list_empty_following_body")
            )
            .frame(maxHeight: .infinity)
        } else {
            ScrollView {
                LazyVStack(spacing: 10) {
                    ForEach(uiState.users, id: \.id) { user in row(user) }
                    if uiState.isLoadingMore {
                        ProgressView().tint(.neonCyan).padding(16)
                    } else if uiState.canLoadMore {
                        Color.clear.frame(height: 1).onAppear { viewModel.loadMore() }
                    }
                }
                .padding(.horizontal, 18)
                .padding(.vertical, 8)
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

    private func row(_ user: UserSummary) -> some View {
        DashboardCard(cornerRadius: 16) {
            HStack(spacing: 12) {
                Button { onNavigateToProfile(user.id) } label: {
                    HStack(spacing: 12) {
                        PuzzleAvatar(avatar: uiState.avatarOf(user: user), name: user.username, size: avatarSize, accent: user.isPremium ? .gameGold : .neonCyan)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(DisplayText.handle(user.username))
                                .font(.app(15, .bold))
                                .foregroundColor(user.isPremium ? .gameGold : .textPrimary)
                                .lineLimit(1)
                            if let bio = user.bio {
                                Text(bio).font(.caption).foregroundColor(.textMuted).lineLimit(2)
                            }
                        }
                        Spacer(minLength: 0)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityElement(children: .combine)

                if uiState.showsFollow(user: user) {
                    Button(L10n.string(user.isFollowing ? "post_following" : "post_follow")) { viewModel.toggleFollow(targetId: user.id) }
                        .font(.footnote.weight(.bold))
                        .buttonStyle(user.isFollowing ? AppGlassButtonStyle.appGlass : .appGlassProminent)
                        .tint(.neonCyan)
                        .disabled(uiState.pendingFollows.contains(user.id))
                } else {
                    Text(L10n.string("profile_you")).font(.caption).foregroundColor(.textMuted)
                }
            }
            .padding(12)
        }
    }

    private var signInPrompt: Binding<Bool> {
        Binding(get: { uiState.showSignInPrompt }, set: { if !$0 { viewModel.dismissSignInPrompt() } })
    }
}
