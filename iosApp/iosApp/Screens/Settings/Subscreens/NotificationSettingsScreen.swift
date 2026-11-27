import Shared
import SwiftUI

/// The account's push switches, saved on the server (`/notifications/preferences`).
struct NotificationSettingsScreen: View {
    @StateObject private var model = ObservedViewModel({ $0.notificationSettingsViewModel() }, state: \.state)

    private var state: NotificationSettingsUiState { model.state }
    private var viewModel: NotificationSettingsViewModel { model.viewModel }
    /// Shown until the server answered; a failed load leaves them greyed out.
    private var prefs: NotificationPreferences {
        state.preferences ?? NotificationPreferences(dailyReminder: true, newFollowers: true, likesAndComments: true, announcements: false)
    }

    var body: some View {
        SettingsForm(title: L10n.string("settings_notifications")) {
            SettingsSection(title: nil) {
                Group {
                    Toggle(isOn: binding(\.dailyReminder, viewModel.setDailyReminder)) {
                        SettingsLabel(title: L10n.string("notif_daily"), systemImage: "calendar")
                    }
                    Toggle(isOn: binding(\.newFollowers, viewModel.setNewFollowers)) {
                        SettingsLabel(title: L10n.string("notif_followers"), systemImage: "person.badge.plus", tint: .purpleAccent)
                    }
                    Toggle(isOn: binding(\.likesAndComments, viewModel.setLikesAndComments)) {
                        SettingsLabel(title: L10n.string("notif_likes_comments"), systemImage: "heart.fill", tint: .dangerRed)
                    }
                    Toggle(isOn: binding(\.announcements, viewModel.setAnnouncements)) {
                        SettingsLabel(title: L10n.string("notif_announcements"), systemImage: "megaphone.fill", tint: .gameGold)
                    }
                }
                .disabled(!state.canEdit)
            } footer: {
                if state.needsSignIn {
                    Text(L10n.string("notif_sign_in"))
                } else if state.preferences == nil, state.error != nil {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(L10n.string("notif_load_failed"))
                        Button(L10n.string("common_retry_short")) { viewModel.load() }
                    }
                } else if state.isLoading {
                    ProgressView()
                }
            }
        }
        // A failed change: the switch already went back; say why.
        .alert(
            L10n.string("common_error"),
            isPresented: .init(get: { state.preferences != nil && state.error != nil }, set: { if !$0 { viewModel.dismissError() } })
        ) {
            Button(L10n.string("common_ok"), role: .cancel) {}
        } message: {
            Text(state.error?.message(.general) ?? "")
        }
    }

    private func binding(_ value: KeyPath<NotificationPreferences, Bool>, _ set: @escaping (Bool) -> Void) -> Binding<Bool> {
        Binding(get: { prefs[keyPath: value] }, set: { set($0) })
    }
}
