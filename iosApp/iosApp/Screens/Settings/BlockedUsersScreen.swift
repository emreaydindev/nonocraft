import Shared
import SwiftUI

/// Settings › Blocked users (DECISIONS.md §12): everyone the player blocked, with Unblock.
struct BlockedUsersScreen: View {
    @StateObject private var model = ObservedViewModel({ $0.blockedUsersViewModel() }, state: \.uiState)
    @ScaledMetric(relativeTo: .body) private var avatarSize: CGFloat = 44

    var body: some View {
        content
            .background { ScreenBackground { EmptyView() } }
            .navigationTitle(L10n.string("settings_blocked_users"))
            .navigationBarTitleDisplayMode(.inline)
            .noticeToast(model.state.actionFailed ? L10n.string("action_failed") : nil) { model.viewModel.dismissActionFailed() }
    }

    @ViewBuilder
    private var content: some View {
        let state = model.state
        if state.isLoading {
            ProgressView().tint(.neonCyan).frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if let error = state.error {
            ContentUnavailableView {
                Label(error.message(), systemImage: "wifi.exclamationmark")
            } actions: {
                Button(L10n.string("common_retry_short")) { model.viewModel.load() }.tint(.neonCyan)
            }
        } else if state.users.isEmpty {
            ContentUnavailableView(L10n.string("blocked_users_empty"), systemImage: "nosign")
        } else {
            ScrollView {
                LazyVStack(spacing: 10) {
                    ForEach(state.users, id: \.id) { user in row(user) }
                    if state.canLoadMore {
                        ProgressView().tint(.neonCyan).onAppear { model.viewModel.loadMore() }
                    }
                }
                .padding(.horizontal, 18)
                .padding(.vertical, 8)
                .readableWidth(640)
            }
        }
    }

    private func row(_ user: BlockedUser) -> some View {
        DashboardCard(cornerRadius: 16) {
            HStack(spacing: 12) {
                UserAvatar(puzzleId: user.avatarPuzzleId, name: DisplayText.author(user.username), size: avatarSize)
                Text(DisplayText.handle(user.username))
                    .font(.app(15, .bold))
                    .foregroundColor(.textPrimary)
                Spacer(minLength: 0)
                Button(L10n.string("profile_unblock")) { model.viewModel.unblock(userId: user.id) }
                    .font(.footnote.weight(.bold))
                    .buttonStyle(.appGlass)
                    .tint(.neonCyan)
                    .disabled(model.state.pending.contains(user.id))
            }
            .padding(12)
        }
    }
}
