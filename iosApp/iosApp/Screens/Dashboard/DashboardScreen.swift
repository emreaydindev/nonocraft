import Shared
import SwiftUI

struct DashboardScreen: View {
    let onNavigateToAuthGateway: () -> Void
    let appViewModel: AppViewModel
    /// A guest bought Pro: offer once to link an account (D§12). Waits until the paywall is closed.
    @State private var showsLinkPrompt = false

    @State private var currentTab: DashboardTab = .playground
    /// Each tab keeps its own navigation history, like every system app with a tab bar.
    @State private var paths: [DashboardTab: [AppRoute]] = [:]
    @State private var paywall: Paywall?
    /// The post waiting for a mode, and the tab whose stack will show its game.
    @State private var modeChoice: ModeChoice?
    /// A shared puzzle link that could not be opened (private, deleted, blocked, unknown or offline).
    @State private var sharedLinkError: ErrorCode?

    private struct ModeChoice: Identifiable {
        let tab: DashboardTab
        let gameId: String
        let colourCount: Int
        var id: String { gameId }
    }

    /// The Pro page and what opened it.
    private struct Paywall: Identifiable {
        let source: PaywallSource
        let id = UUID()
    }

    var body: some View {
        TabView(selection: $currentTab) {
            Tab(DashboardTab.playground.label, systemImage: DashboardTab.playground.systemImage, value: .playground) {
                stack(.playground) { push in
                    PlaygroundScreen(
                        onNavigateToGame: { push(.game(id: $0)) },
                        onNavigateToPremium: { push(.premium(.home)) },
                        onNavigateToSettings: { push(.settings) },
                        onNavigateToTutorial: { push(.tutorial) },
                        onNavigateToCampaignMap: { push(.campaignMap) },
                        onNavigateToDailyCalendar: { push(.dailyCalendar) },
                        onNavigateToLeaderboard: { push(.leaderboard) }
                    )
                }
            }
            Tab(DashboardTab.feed.label, systemImage: DashboardTab.feed.systemImage, value: .feed) {
                stack(.feed) { push in
                    FeedScreen(
                        onNavigateToGame: { push(.game(id: $0)) },
                        onNavigateToProfile: { push(.profile(userId: $0)) },
                        onNavigateToCrafting: { push(.crafting()) },
                        onNavigateToSignIn: onNavigateToAuthGateway
                    )
                }
            }
            Tab(DashboardTab.library.label, systemImage: DashboardTab.library.systemImage, value: .library) {
                stack(.library) { push in
                    LibraryScreen(
                        onNavigateToCrafting: { push(.crafting()) },
                        onNavigateToPremium: { push(.premium(.library)) },
                        onNavigateToCategory: { push($0 == "dailies" ? .dailyCalendar : .libraryDetail(id: $0)) },
                        onNavigateToPlaylist: { push(.libraryDetail(id: $0)) },
                        onNavigateToGame: { push(.game(id: $0)) },
                        onNavigateToProfile: { push(.profile(userId: $0)) },
                        onNavigateToDraft: { push(.crafting(draftId: $0)) },
                        onNavigateToSignIn: onNavigateToAuthGateway
                    )
                }
            }
            Tab(DashboardTab.account.label, systemImage: DashboardTab.account.systemImage, value: .account) {
                stack(.account) { push in
                    AccountScreen(
                        onNavigateToPremium: { push(.premium(.account)) },
                        onNavigateToSettings: { push(.settings) },
                        onNavigateToCrafting: { push(.crafting()) },
                        onNavigateToAuthGateway: onNavigateToAuthGateway,
                        onNavigateToProfile: { push(.profile(userId: $0)) },
                        onNavigateToFollowList: { push(.followList(userId: $0, kind: $1.name)) }
                    )
                }
            }
        }
        // Bottom bar on iPhone, sidebar-adaptable on iPad and big screens (DECISIONS §15).
        .tabViewStyle(.sidebarAdaptable)
        .tint(.purpleAccent)
        // The paywall is modal, not part of any tab's history.
        .sheet(item: $paywall) { paywall in
            PremiumScreen(source: paywall.source)
                .presentationDragIndicator(.visible)
        }
        .sheet(item: $modeChoice) { choice in
            GameModeSheet(colourCount: choice.colourCount) { mode in
                modeChoice = nil
                paths[choice.tab, default: []].append(.game(id: choice.gameId, mode: mode.apiName))
            }
        }
        .alert(
            L10n.string("link_account_title"),
            isPresented: Binding(
                get: { Shop.isOpen && showsLinkPrompt && paywall == nil && modeChoice == nil },
                set: { if !$0 { appViewModel.dismissLinkAccountPrompt() } }
            )
        ) {
            Button(L10n.string("link_account_button")) {
                appViewModel.dismissLinkAccountPrompt()
                onNavigateToAuthGateway()
            }
            Button(L10n.string("common_not_now"), role: .cancel) { appViewModel.dismissLinkAccountPrompt() }
        } message: {
            Text(L10n.string("link_account_message"))
        }
        .task {
            for await pending in appViewModel.linkAccountPrompt {
                showsLinkPrompt = pending.boolValue
            }
        }
        // Share links (D§13): load the waiting puzzle, then the mode sheet like a post's Play.
        .task {
            for await shared in appViewModel.sharedPuzzle {
                if let ready = shared.ready {
                    appViewModel.clearSharedPuzzle()
                    let colours = Int(EconomyRules.shared.colourCount(grid: ready.grid))
                    modeChoice = ModeChoice(tab: currentTab, gameId: ready.id, colourCount: colours)
                } else if shared.error != nil {
                    sharedLinkError = shared.error
                } else if shared.pendingId != nil && !shared.isLoading {
                    appViewModel.resolveSharedPuzzle()
                }
            }
        }
        .alert(
            L10n.string("shared_puzzle_title"),
            isPresented: Binding(
                get: { sharedLinkError != nil },
                set: { if !$0 { sharedLinkError = nil; appViewModel.clearSharedPuzzle() } }
            )
        ) {
            Button(L10n.string("common_ok"), role: .cancel) {}
        } message: {
            if let code = sharedLinkError {
                Text(code == .puzzleNotFound || code == .notFound ? L10n.string("shared_puzzle_not_found") : code.message())
            }
        }
    }

    private func path(for tab: DashboardTab) -> Binding<[AppRoute]> {
        Binding(get: { paths[tab] ?? [] }, set: { paths[tab] = $0 })
    }

    private func stack<Root: View>(
        _ tab: DashboardTab,
        @ViewBuilder root: (_ push: @escaping (AppRoute) -> Void) -> Root
    ) -> some View {
        let push: (AppRoute) -> Void = { route in
            if case .premium(let source) = route {
                if Shop.isOpen { paywall = Paywall(source: source) }
            } else {
                paths[tab, default: []].append(route)
            }
        }
        let launcher = GameLauncher(
            onChoose: { gameId, colourCount in modeChoice = ModeChoice(tab: tab, gameId: gameId, colourCount: colourCount) },
            onStart: { gameId, mode in push(.game(id: gameId, mode: mode.apiName)) },
            onResume: { gameId, mode in push(.game(id: gameId, mode: mode.apiName, resume: true)) }
        )
        return NavigationStack(path: path(for: tab)) {
            root(push)
                .background(Color.backgroundDark.ignoresSafeArea())
                .navigationDestination(for: AppRoute.self) {
                    // Pushed pages cover the whole screen, as on Android: the tab bar only shows on tab roots.
                    destination($0, in: tab, push: push)
                        .toolbar(.hidden, for: .tabBar)
                }
        }
        .environment(\.gameLauncher, launcher)
        .environment(\.openPremium) { push(.premium(.download)) }
    }

    @ViewBuilder
    private func destination(_ route: AppRoute, in tab: DashboardTab, push: @escaping (AppRoute) -> Void) -> some View {
        let back = { _ = paths[tab]?.popLast() }
        switch route {
        case .settings:
            SettingsScreen(onLogoutSuccess: onNavigateToAuthGateway)
        case .settingsSub(.theme): ThemeScreen(onNavigateToPremium: { push(.premium(.theme)) })
        case .settingsSub(.appIcon): AppIconScreen(onNavigateToPremium: { push(.premium(.appIcon)) })
        case .settingsSub(.editProfile): EditProfileScreen()
        case .settingsSub(.changePassword): ChangePasswordScreen()
        case .settingsSub(.notifications): NotificationSettingsScreen()
        case .settingsSub(.blockedUsers): BlockedUsersScreen()
        case .game(let id, let mode, let resume):
            GameScreen(
                gameId: id,
                mode: mode,
                resume: resume,
                onNavigateBack: back,
                onPlayRandom: {
                    // Replaces the blocked game, like Android.
                    _ = paths[tab]?.popLast()
                    push(.game(id: "random-10"))
                },
                onPlayNext: { nextId, nextMode in
                    // Next level after a campaign win replaces this game, same mode.
                    _ = paths[tab]?.popLast()
                    push(.game(id: nextId, mode: nextMode))
                }
            )
            // A game replaced at the same depth must get a fresh view model, not keep the old one.
            .id("\(id)|\(mode)")
        case .tutorial:
            TutorialScreen(onFinished: { _ in back() })
        case .premium:
            // Presented as a sheet by `push`; kept for an exhaustive switch.
            EmptyView()
        case .libraryDetail(let id):
            LibraryDetailScreen(
                categoryId: id,
                onNavigateToGame: { push(.game(id: $0)) },
                onNavigateToProfile: { push(.profile(userId: $0)) },
                onNavigateToDraft: { push(.crafting(draftId: $0)) }
            )
        case .profile(let userId):
            ProfileScreen(
                userId: userId,
                onNavigateToProfile: { if $0 != userId { push(.profile(userId: $0)) } },
                onNavigateToFollowList: { push(.followList(userId: $0, kind: $1.name)) },
                onNavigateToCrafting: { push(.crafting()) },
                onNavigateToSignIn: onNavigateToAuthGateway
            )
            .id(userId)
        case .followList(let userId, let kind):
            FollowListScreen(
                userId: userId,
                kind: kind,
                onNavigateToProfile: { push(.profile(userId: $0)) },
                onNavigateToSignIn: onNavigateToAuthGateway
            )
        case .crafting(let draftId):
            CraftingScreen(draftId: draftId, onNavigateToPremium: { push(.premium(.editor)) }, onNavigateToSignIn: onNavigateToAuthGateway)
        case .campaignMap:
            CampaignMapScreen(onNavigateToGame: { push(.game(id: $0)) })
        case .dailyCalendar:
            DailyCalendarScreen(onNavigateToGame: { push(.game(id: $0)) }, onNavigateToPremium: { push(.premium(.daily)) })
        case .leaderboard:
            LeaderboardScreen(onNavigateToProfile: { push(.profile(userId: $0)) }, onNavigateToSignIn: onNavigateToAuthGateway)
        }
    }
}
