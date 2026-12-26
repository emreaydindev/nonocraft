import Shared
import SwiftUI

struct AccountScreen: View {
    let onNavigateToPremium: () -> Void
    let onNavigateToSettings: () -> Void
    let onNavigateToCrafting: () -> Void
    let onNavigateToAuthGateway: () -> Void
    var onNavigateToProfile: (String) -> Void = { _ in }
    var onNavigateToFollowList: (String, FollowListKind) -> Void = { _, _ in }

    @State private var picksAvatar = false
    @StateObject private var model = ObservedViewModel({ $0.accountViewModel() }, state: \.uiState)

    var body: some View {
        ScrollView {
            VStack(spacing: 20) {
                DashboardCard(cornerRadius: 24) {
                    ProfileHeader(
                        uiState: model.state,
                        onEditAvatar: { if model.state.isGuest { onNavigateToAuthGateway() } else { picksAvatar = true } },
                        onNavigateToAuthGateway: onNavigateToAuthGateway,
                        onFollowList: { kind in if let id = model.state.userId { onNavigateToFollowList(id, kind) } }
                    )
                }
                if let myId = model.state.userId {
                    Button { onNavigateToProfile(myId) } label: {
                        HStack(spacing: 12) {
                            Image(systemName: "person.crop.circle").foregroundStyle(Color.neonCyan)
                            Text(L10n.string("account_view_public_profile")).foregroundStyle(Color.textPrimary)
                            Spacer(minLength: 8)
                            Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundStyle(Color.textSecondary)
                        }
                        .font(.body.weight(.medium))
                        .padding(16)
                        .contentShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                    }
                    .buttonStyle(.plain)
                    .appGlass(.regular.interactive(), in: RoundedRectangle(cornerRadius: 20, style: .continuous))
                }
                if Shop.isOpen { PremiumBanner(isPro: model.state.isPro, action: onNavigateToPremium) }
            }
            .padding(.horizontal, 18)
            .padding(.top, 8)
            .padding(.bottom, 24)
            .frame(maxWidth: 640)
            .frame(maxWidth: .infinity)
        }
        .refreshable { try? await model.viewModel.reloadAll() }
        .background { ScreenBackground { EmptyView() } }
        // Follows and likes elsewhere change the numbers: fetch fresh ones each time the tab shows.
        .onAppear { model.viewModel.refresh() }
        .navigationTitle(L10n.string("account_title"))
        .sheet(isPresented: $picksAvatar) {
            AvatarPickerSheet(onClose: { picksAvatar = false }, onDraw: {
                picksAvatar = false
                onNavigateToCrafting()
            })
            .presentationDetents([.medium, .large])
        }
        // Large title on the same row as the toolbar button instead of a row below it.
        .toolbarTitleDisplayMode(.inlineLarge)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button(L10n.string("common_settings"), systemImage: "gearshape", action: onNavigateToSettings)
            }
        }
    }
}

/// Gold glass call to action for Pro (DECISIONS §3).
private struct PremiumBanner: View {
    /// Pro users see their status and reach Manage subscription on the paywall.
    let isPro: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: "crown.fill")
                    .font(.title2)
                    .foregroundStyle(Color.gameGold)
                    .frame(width: 44, height: 44)
                    .background(Color.gameGold.opacity(0.18), in: Circle())
                VStack(alignment: .leading, spacing: 2) {
                    Text(L10n.string(isPro ? "premium_active_title" : "account_go_premium"))
                        .font(.app(17, .bold))
                        .foregroundStyle(Color.gameGold)
                    Text(L10n.string(isPro ? "premium_manage" : "account_pro_subtitle"))
                        .font(.subheadline)
                        .foregroundStyle(Color.textPrimary.opacity(0.75))
                }
                Spacer(minLength: 8)
                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(Color.textSecondary)
            }
            .padding(16)
            .contentShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
        }
        .buttonStyle(.plain)
        .appGlass(.regular.tint(.gameGold.opacity(0.12)).interactive(), in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}

private struct ProfileHeader: View {
    let uiState: AccountUiState
    let onEditAvatar: () -> Void
    let onNavigateToAuthGateway: () -> Void
    let onFollowList: (FollowListKind) -> Void

    /// The username is shown as "@name"; the avatar's fallback letter is its second character.
    private var avatarName: String {
        if uiState.isGuest { return "?" }
        let name = String(uiState.username.dropFirst())
        return name.isEmpty ? "N" : name
    }

    var body: some View {
        VStack(spacing: 0) {
            Button(action: onEditAvatar) {
                PuzzleAvatar(avatar: uiState.avatar, name: avatarName, size: 80, accent: uiState.isPro ? .gameGold : .neonCyan)
                    .overlay(alignment: .bottomTrailing) {
                        if !uiState.isGuest {
                            Image(systemName: "pencil")
                                .font(.system(size: 13, weight: .bold))
                                .foregroundStyle(Color.onNeon)
                                .frame(width: 26, height: 26)
                                .background(Color.neonCyan, in: Circle())
                        }
                    }
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.string("account_edit_avatar"))

            if uiState.isGuest {
                Text(L10n.string("account_guest_user"))
                    .font(.app(20, .bold))
                    .foregroundColor(.textPrimary)
                    .padding(.top, 12)
                Text(L10n.string("account_guest_hint"))
                    .font(.subheadline)
                    .foregroundColor(.textMuted)
                    .padding(.top, 4)
                PrimaryAuthButton(text: L10n.string("account_sign_in_or_up"), action: onNavigateToAuthGateway)
                    .padding(.top, 16)
            } else {
                Text(uiState.username)
                    .font(.app(20, .bold))
                    .foregroundColor(.textPrimary)
                    .padding(.top, 12)
                if let badge = uiState.weeklyBadge?.intValue {
                    WeeklyBadge(place: badge).padding(.top, 6)
                }
                Text(uiState.bio ?? L10n.string("common_bio_placeholder"))
                    .font(.subheadline)
                    .foregroundColor(.textMuted)
                    .multilineTextAlignment(.center)
                    .padding(.top, 4)
                if let stats = uiState.stats {
                    ProfileStatsRow(stats: [
                        ProfileStat(value: Int(stats.puzzles), label: L10n.string("profile_stat_puzzles")),
                        ProfileStat(value: Int(stats.likes), label: L10n.string("profile_stat_likes")),
                        ProfileStat(value: Int(stats.followers), label: L10n.string("profile_stat_followers")) { onFollowList(.followers) },
                        ProfileStat(value: Int(stats.following), label: L10n.string("profile_stat_following")) { onFollowList(.following) },
                    ])
                    .padding(.top, 20)
                }
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 24)
        .padding(.vertical, 28)
    }
}
