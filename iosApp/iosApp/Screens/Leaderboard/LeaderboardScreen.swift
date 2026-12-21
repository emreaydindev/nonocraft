import Shared
import SwiftUI

/// Leaderboards (D§9): Weekly, Monthly, All-time and Following, with your own row pinned at the bottom.
struct LeaderboardScreen: View {
    let onNavigateToProfile: (String) -> Void
    var onNavigateToSignIn: () -> Void = {}

    @StateObject private var model = ObservedViewModel({ $0.leaderboardViewModel() }, state: \.uiState)
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var uiState: LeaderboardUiState { model.state }
    private var viewModel: LeaderboardViewModel { model.viewModel }
    private static let tabs: [LeaderboardTab] = [.weekly, .monthly, .allTime, .following]

    var body: some View {
        content
            .background { ScreenBackground { EmptyView() } }
            .safeAreaInset(edge: .top, spacing: 0) { header }
            .safeAreaInset(edge: .bottom, spacing: 0) { pinnedRow }
            .navigationTitle(L10n.string("leaderboard_title"))
            .navigationBarTitleDisplayMode(.inline)
    }

    // MARK: Header

    private var tabBinding: Binding<LeaderboardTab> {
        Binding(get: { uiState.tab }, set: { viewModel.selectTab(tab: $0) })
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 8) {
            // Four segments fit in both languages; at accessibility sizes a menu keeps the labels whole.
            if dynamicTypeSize.isAccessibilitySize {
                Picker(L10n.string("leaderboard_title"), selection: tabBinding) {
                    ForEach(Self.tabs, id: \.self) { Text($0.label) }
                }
                .pickerStyle(.menu)
                .tint(.neonCyan)
            } else {
                Picker(L10n.string("leaderboard_title"), selection: tabBinding) {
                    ForEach(Self.tabs, id: \.self) { Text($0.label) }
                }
                .pickerStyle(.segmented)
            }
            if !uiState.isLoading, let days = uiState.resetDays?.intValue {
                let hours = uiState.resetHours?.intValue ?? 0
                Label(
                    days == 0 && hours == 0 ? L10n.string("leaderboard_resets_soon") : L10n.format("leaderboard_resets_in", days, hours),
                    systemImage: "clock"
                )
                .font(.caption)
                .foregroundStyle(Color.textMuted)
                .accessibilityLabel(days == 0 && hours == 0 ? L10n.string("leaderboard_resets_soon") : L10n.format("leaderboard_resets_in_a11y", days, hours))
            }
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 8)
        .readableWidth(640)
        .frame(maxWidth: .infinity)
        .background(.bar)
    }

    // MARK: List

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
        } else {
            ScrollView {
                LazyVStack(spacing: 8) {
                    if showsEmptyNote { emptyNote }
                    ForEach(uiState.entries, id: \.id) { entry in
                        LeaderboardRow(entry: entry, avatar: uiState.avatarOf(entry: entry)) { onNavigateToProfile(entry.id) }
                    }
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
            .id(uiState.tab)
        }
    }

    private var isFollowingTab: Bool { uiState.tab == .following }

    /// Empty board, or a Following board with only you on it.
    private var showsEmptyNote: Bool {
        uiState.entries.isEmpty || (isFollowingTab && uiState.entries.allSatisfy { $0.isSelf })
    }

    private var emptyNote: some View {
        VStack(spacing: 12) {
            Text(L10n.string(isFollowingTab ? (uiState.isGuest ? "leaderboard_guest_following" : "leaderboard_empty_following") : "leaderboard_empty"))
                .font(.subheadline)
                .foregroundStyle(Color.textMuted)
                .multilineTextAlignment(.center)
            if isFollowingTab && uiState.isGuest {
                Button(L10n.string("link_account_button"), action: onNavigateToSignIn)
                    .buttonStyle(.appGlassProminent)
                    .tint(.neonCyan)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(24)
    }

    @ViewBuilder
    private var pinnedRow: some View {
        if !uiState.isLoading, uiState.error == nil, uiState.showPinnedMe, let me = uiState.me {
            LeaderboardRow(entry: me, avatar: uiState.avatarOf(entry: me), pinned: true) { onNavigateToProfile(me.id) }
                .padding(.horizontal, 18)
                .padding(.vertical, 10)
                .readableWidth(640)
                .frame(maxWidth: .infinity)
                .background(.bar)
        }
    }

    private func refresh() async {
        viewModel.refresh()
        while model.state.isRefreshing {
            try? await Task.sleep(for: .milliseconds(100))
        }
    }
}

extension LeaderboardTab {
    var label: String {
        switch self {
        case .weekly: L10n.string("leaderboard_tab_weekly")
        case .monthly: L10n.string("leaderboard_tab_monthly")
        case .allTime: L10n.string("leaderboard_tab_all_time")
        default: L10n.string("leaderboard_tab_following")
        }
    }
}

/// Gold, silver and bronze for places 1–3.
func medalColor(_ place: Int?) -> Color? {
    switch place {
    case 1: .gameGold
    case 2: Color(hex: 0xC9D1D9)
    case 3: Color(hex: 0xD08A4E)
    default: nil
    }
}

/// One leaderboard row: rank (medal for the top 3), avatar, name, badge and stars. The whole row opens the profile.
private struct LeaderboardRow: View {
    let entry: LeaderboardEntry
    let avatar: Avatar?
    var pinned = false
    let onOpen: () -> Void

    @ScaledMetric(relativeTo: .body) private var avatarSize: CGFloat = 40
    @ScaledMetric(relativeTo: .body) private var rankSize: CGFloat = 34

    private var rank: Int? { entry.rank?.intValue }

    var body: some View {
        let medal = medalColor(rank)
        Button(action: onOpen) {
            DashboardCard(
                borderColor: entry.isSelf ? Color.neonCyan.opacity(pinned ? 0.9 : 0.6) : (medal?.opacity(0.5) ?? .borderDark),
                cornerRadius: 16
            ) {
                HStack(spacing: 12) {
                    Text(rank.map { "\($0)" } ?? "–")
                        .font(.app(15, .bold))
                        .minimumScaleFactor(0.6)
                        .lineLimit(1)
                        .foregroundStyle(medal ?? .textPrimary)
                        .frame(width: rankSize, height: rankSize)
                        .background(medal?.opacity(0.18) ?? .surfaceDark, in: RoundedRectangle(cornerRadius: 10))
                    PuzzleAvatar(avatar: avatar, name: entry.username, size: avatarSize, accent: entry.isPremium ? .gameGold : .neonCyan)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(DisplayText.handle(entry.username))
                            .font(.app(15, .bold))
                            .foregroundStyle(entry.isPremium ? Color.gameGold : .textPrimary)
                            .lineLimit(1)
                        HStack(spacing: 6) {
                            if entry.isSelf {
                                Text(L10n.string("profile_you")).font(.caption).foregroundStyle(Color.neonCyan)
                            }
                            if let badge = entry.weeklyBadge?.intValue { WeeklyBadge(place: badge) }
                        }
                    }
                    Spacer(minLength: 0)
                    Label("\(entry.stars)", systemImage: "star.fill")
                        .font(.app(15, .bold))
                        .foregroundStyle(Color.textPrimary)
                        .labelStyle(StarLabelStyle())
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .contentShape(Rectangle())
            }
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilityText)
        .accessibilityAddTraits(.isButton)
    }

    private var accessibilityText: String {
        [
            rank.map { L10n.format("leaderboard_rank_a11y", $0) } ?? L10n.string("leaderboard_unranked"),
            DisplayText.handle(entry.username),
            entry.isSelf ? L10n.string("profile_you") : nil,
            L10n.format("playground_stars_a11y", Int(entry.stars)),
            entry.weeklyBadge.map { L10n.format("weekly_badge_a11y", $0.intValue) },
        ].compactMap { $0 }.joined(separator: ", ")
    }
}

private struct StarLabelStyle: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 4) {
            configuration.icon.foregroundStyle(Color.gameGold).imageScale(.small)
            configuration.title
        }
    }
}

/// Last week's top-3 badge (D§9), worn for this week on rows and profile headers.
struct WeeklyBadge: View {
    let place: Int

    var body: some View {
        if let color = medalColor(place) {
            Label(L10n.format("weekly_badge_label", place), systemImage: "trophy.fill")
                .font(.caption2.weight(.bold))
                .foregroundStyle(color)
                .lineLimit(1)
                .padding(.horizontal, 6)
                .padding(.vertical, 2)
                .background(color.opacity(0.16), in: Capsule())
                .overlay(Capsule().stroke(color.opacity(0.6), lineWidth: 1))
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(L10n.format("weekly_badge_a11y", place))
        }
    }
}
