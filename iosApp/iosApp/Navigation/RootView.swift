import Shared
import SwiftUI

struct RootView: View {
    private enum Phase {
        case splash, onboarding, auth, tutorial, dashboard
    }

    @StateObject private var store = ViewModelStore()
    /// Settings apply app-wide at once (neon backgrounds, vibration, the game's flash).
    @StateObject private var preferences = ObservedViewModel({ $0.appViewModel() }, state: \.preferences)
    /// Theme and launcher icon in effect (a Pro choice falls back to the default without Pro, S23).
    @StateObject private var appearance = ObservedViewModel({ $0.appViewModel() }, state: \.appearance)
    @State private var phase: Phase = .splash
    @State private var authPath: [AuthRoute] = []
    /// Apple and Google sign-in on the gateway, login and sign-up screens (`SocialSignInButtons`).
    @StateObject private var auth = AuthModel({ $0.authViewModel() }, state: \.state)
    @State private var showPasswordUpdated = false
    @State private var isOffline = false
    @State private var sessionExpired = false
    /// The law here wants a yes before usage statistics (D§18): asked once, after the intro.
    @State private var asksAboutAnalytics = false
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        Group {
            switch phase {
            case .splash:
                SplashScreen(onFinished: route)
            case .onboarding:
                OnboardingScreen {
                    appViewModel.completeOnboarding()
                    phase = .auth
                }
            case .auth:
                authStack
            case .tutorial:
                TutorialScreen { isSkipped in
                    appViewModel.completeTutorial(isSkipped: isSkipped)
                    phase = .dashboard
                }
            case .dashboard:
                DashboardScreen(onNavigateToAuthGateway: {
                    authPath = []
                    phase = .auth
                }, appViewModel: appViewModel)
            }
        }
        .animation(.easeInOut(duration: 0.25), value: phase)
        // Force update, maintenance and "update available" from /config, over every screen.
        .overlay { AppGateOverlay() }
        // Share links (universal link or nonocraft://p/{id}) wait in shared state until the dashboard shows.
        .onOpenURL { url in _ = appViewModel.openLink(url: url.absoluteString) }
        .environment(\.appPreferences, preferences.state)
        .environment(\.locale, L10n.locale)
        .preferredColorScheme(ThemeStore.shared.colorScheme)
        .onAppear { applyAppearance() }
        .onChange(of: appearance.state.theme) { applyAppearance() }
        .onChange(of: appearance.state.icon) { applyAppearance() }
        // Sound effects and the ambient loop (D§17); the loop only plays while the app is active.
        .onAppear { applyAudio() }
        .onChange(of: preferences.state.soundEffects) { applyAudio() }
        .onChange(of: preferences.state.music) { applyAudio() }
        .onChange(of: scenePhase) { AppAudio.shared.setActive(scenePhase == .active) }
        // UMP consent on first launch (it shows only where it's required), then the ad SDK starts.
        .task { appViewModel.onAppStarted() }
        .alert(L10n.string("auth_password_updated"), isPresented: $showPasswordUpdated) {
            Button(L10n.string("common_ok"), role: .cancel) {}
        }
        // Push (D§7): the permission question after the first solved daily, the device's token, and reminder taps.
        .task {
            guard let push = AppServices.push else { return }
            push.onTokenChanged = { appViewModel.syncPush() }
            push.onOpened = { link in openNotification(link) }
            for await isDue in appViewModel.pushPrompt where isDue.boolValue {
                await push.requestPermission()
                appViewModel.onPushPromptHandled()
            }
        }
        // Notifications may have been allowed in the iPhone's Settings meanwhile.
        .onChange(of: scenePhase, initial: true) {
            guard scenePhase == .active, let push = AppServices.push else { return }
            Task {
                await push.refresh()
                appViewModel.syncPush()
            }
        }
        // No connection: a slim strip over the dashboard (the game, a full-screen cover, has its own badge).
        .safeAreaInset(edge: .top, spacing: 0) {
            if isOffline && phase == .dashboard { OfflineBanner() }
        }
        .animation(.easeInOut(duration: 0.2), value: isOffline)
        .environment(\.isOffline, isOffline)
        .task {
            for await offline in appViewModel.isOffline { isOffline = offline.boolValue }
        }
        // A session the server refused (refresh token rejected): say so, then sign-in. Guests never see this.
        .task {
            for await expired in appViewModel.sessionExpired { sessionExpired = expired.boolValue }
        }
        .task {
            for await asks in appViewModel.analyticsQuestion { asksAboutAnalytics = asks.boolValue }
        }
        .sheet(isPresented: Binding(get: { asksAboutAnalytics && (phase == .auth || phase == .dashboard) }, set: { _ in })) {
            AnalyticsQuestionSheet { appViewModel.answerAnalyticsQuestion(isAllowed: $0) }
        }
        .alert(L10n.string("session_expired_title"), isPresented: $sessionExpired) {
            Button(L10n.string("common_ok"), role: .cancel) {
                appViewModel.onSessionExpiredHandled()
                authPath = []
                phase = .auth
            }
        } message: {
            Text(L10n.string("error_session_expired"))
        }
    }

    /// The daily reminder opens the app where today's puzzle is; a share link opens its puzzle.
    private func openNotification(_ link: String?) {
        if link == "nonocraft://daily" {
            appViewModel.onReminderOpened()
        } else if let link {
            _ = appViewModel.openLink(url: link)
        }
    }

    private func applyAppearance() {
        ThemeStore.shared.apply(appearance.state.theme)
        // The windows too: open sheets, covers and glass keep the old light or dark look otherwise.
        let style: UIUserInterfaceStyle = switch ThemeStore.shared.colorScheme {
        case .light: .light
        case .dark: .dark
        default: .unspecified
        }
        for case let scene as UIWindowScene in UIApplication.shared.connectedScenes {
            scene.windows.forEach { $0.overrideUserInterfaceStyle = style }
        }
        AppIconSwitcher.apply(appearance.state.icon)
    }

    private func applyAudio() {
        AppAudio.shared.apply(soundEffects: preferences.state.soundEffects, music: preferences.state.music)
        AppAudio.shared.setActive(scenePhase == .active)
    }

    private var authStack: some View {
        NavigationStack(path: $authPath) {
            AuthGatewayScreen(
                onNavigateToLogin: { authPath = [.login] },
                onNavigateToRegister: { authPath = [.register] },
                onContinueAsGuest: {
                    appViewModel.enterGuestMode()
                    enterDashboard()
                }
            )
            .navigationDestination(for: AuthRoute.self) { route in
                authDestination(route)
                    // The gateway has no title, so iOS 18 would label the back button "Back". Chevron only,
                    // like the iOS 26 glass back button.
                    .toolbarRole(.editor)
            }
        }
        // Same accent as the dashboard (back buttons, links); otherwise iOS 18 falls back to system blue.
        .tint(.purpleAccent)
        .environmentObject(auth)
        .onChange(of: auth.state.isSuccess) { _, success in
            guard success else { return }
            auth.viewModel.onSuccessHandled()
            enterDashboard()
        }
    }

    @ViewBuilder
    private func authDestination(_ route: AuthRoute) -> some View {
        switch route {
        case .login:
            LoginScreen(
                onNavigateToRegister: { authPath = [.register] },
                onNavigateToForgotPassword: { authPath.append(.forgotPassword) },
                onLoginSuccess: enterDashboard
            )
        case .forgotPassword:
            ForgotPasswordScreen(
                onNavigateBack: { _ = authPath.popLast() },
                onCodeSentSuccess: { authPath.append(.resetPassword(email: $0)) }
            )
        case .resetPassword(let email):
            ResetPasswordScreen(
                email: email,
                onResetSuccess: {
                    authPath = [.login]
                    showPasswordUpdated = true
                }
            )
        case .register:
            RegisterScreen(
                onNavigateToLogin: { authPath = [.login] },
                onRegisterSuccess: enterDashboard
            )
        }
    }

    private var appViewModel: AppViewModel { store.owner.appViewModel() }

    private func route(_ destination: SplashDestination) {
        switch onEnum(of: destination) {
        case .onboarding: phase = .onboarding
        case .tutorial: phase = .tutorial
        case .dashboard: phase = .dashboard
        case .authGateway, .loading: phase = .auth
        }
    }

    /// After signing in or continuing as a guest: first-time users see the tutorial.
    private func enterDashboard() {
        authPath = []
        phase = appViewModel.hasSeenTutorial ? .dashboard : .tutorial
    }
}

/// Shown under the status bar while there is no connection; read out once when it appears.
private struct OfflineBanner: View {
    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: "icloud.slash")
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(Color.textMuted)
                .accessibilityHidden(true)
            Text(L10n.string("offline_banner"))
                .font(.app(13))
                .foregroundStyle(Color.textPrimary)
        }
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .background(Color.surfaceDark)
        .transition(.move(edge: .top).combined(with: .opacity))
        .accessibilityElement(children: .combine)
        .onAppear {
            AccessibilityNotification.Announcement(L10n.string("offline_banner")).post()
        }
    }
}
