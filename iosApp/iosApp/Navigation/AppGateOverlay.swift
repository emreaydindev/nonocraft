import Shared
import SwiftUI

/// Remote config gate (`/config`): force update and maintenance cover the whole app; "update
/// available" is a dismissible alert. Checks at launch and whenever the app becomes active again.
/// Owns its `AppViewModel` so the checks and the state it shows come from the same instance.
struct AppGateOverlay: View {
    @StateObject private var model = ObservedViewModel({ $0.appViewModel() }, state: \.gateState)
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.openURL) private var openURL

    var body: some View {
        content
            .onAppear { model.viewModel.checkRemoteConfig(force: false) }
            .onChange(of: scenePhase) { _, phase in
                if phase == .active { model.viewModel.checkRemoteConfig(force: false) }
            }
    }

    @ViewBuilder
    private var content: some View {
        switch onEnum(of: model.state.gate) {
        case .open:
            Color.clear.allowsHitTesting(false)
        case .updateAvailable(let gate):
            Color.clear
                .allowsHitTesting(false)
                .alert(L10n.string("app_gate_update_available_title"), isPresented: .constant(true)) {
                    Button(L10n.string("app_gate_update")) {
                        openStore(gate.storeUrl)
                        model.viewModel.dismissUpdate()
                    }
                    Button(L10n.string("app_gate_later"), role: .cancel) { model.viewModel.dismissUpdate() }
                } message: {
                    Text(L10n.format("app_gate_update_available_body", gate.latestVersion))
                }
        case .updateRequired(let gate):
            BlockingGateView(
                systemImage: "arrow.down.app",
                title: L10n.string("app_gate_update_required_title"),
                message: L10n.format("app_gate_update_required_body", gate.minVersion),
                action: L10n.string("app_gate_update"),
                isBusy: false
            ) { openStore(gate.storeUrl) }
        case .maintenance(let gate):
            BlockingGateView(
                systemImage: "wrench.and.screwdriver",
                title: L10n.string("app_gate_maintenance_title"),
                message: gate.message.isEmpty ? L10n.string("app_gate_maintenance_body") : gate.message,
                action: L10n.string("common_retry_short"),
                isBusy: model.state.isChecking
            ) { model.viewModel.checkRemoteConfig(force: true) }
        }
    }

    /// The store page from `/config`, else an App Store search (no App Store id until the record exists).
    private func openStore(_ storeUrl: String?) {
        let fallback = "itms-apps://search.itunes.apple.com/WebObjects/MZSearch.woa/wa/search?media=software&term=Nonocraft"
        if let url = URL(string: storeUrl ?? fallback) { openURL(url) }
    }
}

private struct BlockingGateView: View {
    let systemImage: String
    let title: String
    let message: String
    let action: String
    let isBusy: Bool
    let onAction: () -> Void

    var body: some View {
        ZStack {
            Color.backgroundDark.ignoresSafeArea()
            ScrollView {
                VStack(spacing: 16) {
                    Image(systemName: systemImage)
                        .font(.system(size: 56, weight: .semibold))
                        .foregroundStyle(Color.neonCyan)
                        .accessibilityHidden(true)
                    Text(title)
                        .font(.title2.bold())
                        .foregroundStyle(Color.textPrimary)
                        .multilineTextAlignment(.center)
                        .accessibilityAddTraits(.isHeader)
                    Text(message)
                        .font(.body)
                        .foregroundStyle(Color.textMuted)
                        .multilineTextAlignment(.center)
                    Button(action: onAction) {
                        ZStack {
                            Text(action).font(.headline).opacity(isBusy ? 0 : 1)
                            if isBusy { ProgressView().tint(Color.backgroundDark) }
                        }
                        .frame(maxWidth: .infinity, minHeight: 50)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(Color.neonCyan)
                    .foregroundStyle(Color.backgroundDark)
                    .disabled(isBusy)
                    .padding(.top, 16)
                }
                .frame(maxWidth: 420)
                .padding(32)
                .frame(maxWidth: .infinity)
            }
            .scrollBounceBehavior(.basedOnSize)
            .defaultScrollAnchor(.center)
        }
        .transition(.opacity)
    }
}
