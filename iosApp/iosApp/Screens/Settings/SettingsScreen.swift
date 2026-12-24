import Shared
import SwiftUI

struct SettingsScreen: View {
    let onLogoutSuccess: () -> Void

    /// The on-device switches, saved in shared settings as they change.
    @StateObject private var model = ObservedViewModel({ $0.settingsViewModel() }, state: \.preferences)
    @StateObject private var appearance = ObservedViewModel({ $0.settingsViewModel() }, state: \.appearance)
    @Environment(\.openURL) private var openURL
    private let colorPatterns = ColorPatternsReader()

    @StateObject private var export = ObservedViewModel({ $0.settingsViewModel() }, state: \.isExporting)
    @State private var sharing: ShareItems?
    @StateObject private var guest = ObservedViewModel({ $0.settingsViewModel() }, state: \.isGuest)
    @StateObject private var usage = ObservedViewModel({ $0.settingsViewModel() }, state: \.sharesUsageData)
    @State private var showLogoutDialog = false
    @State private var copiedAddress = false
    @State private var showDeleteDialog = false
    @State private var errorMessage: String?

    var body: some View {
        SettingsForm(title: L10n.string("common_settings"), titleDisplayMode: .large) {
            SettingsSection(L10n.string("settings_group_appearance")) {
                NavigationLink(value: AppRoute.settingsSub(.theme)) {
                    LabeledContent {
                        Text(appearance.state.theme.title)
                    } label: {
                        SettingsLabel(title: L10n.string("settings_theme"), systemImage: "paintpalette.fill", tint: .purpleAccent)
                    }
                }
                NavigationLink(value: AppRoute.settingsSub(.appIcon)) {
                    LabeledContent {
                        Text(appearance.state.icon.title)
                    } label: {
                        SettingsLabel(title: L10n.string("settings_icon"), systemImage: "app.badge.fill", tint: .gameGold)
                    }
                }
                Toggle(isOn: toggle(\.neonEffects, model.viewModel.setNeonEffects)) {
                    SettingsLabel(title: L10n.string("settings_neon"), systemImage: "sparkles")
                }
                Picker(selection: language) {
                    Text(L10n.string("settings_language_system")).tag("")
                    ForEach(L10n.languages, id: \.code) { Text(verbatim: $0.name).tag($0.code) }
                } label: {
                    SettingsLabel(title: L10n.string("settings_language"), systemImage: "globe")
                }
                .pickerStyle(.menu)
                .tint(.textMuted)
            }
            SettingsSection(L10n.string("settings_group_game")) {
                Toggle(isOn: toggle(\.vibration, model.viewModel.setVibration)) {
                    SettingsLabel(title: L10n.string("settings_vibration"), systemImage: "iphone.radiowaves.left.and.right")
                }
                Toggle(isOn: toggle(\.soundEffects, model.viewModel.setSoundEffects)) {
                    SettingsLabel(title: L10n.string("settings_sound"), systemImage: "speaker.wave.2.fill")
                }
                // Off by default (D§17), and only heard while solving.
                Toggle(isOn: toggle(\.music, model.viewModel.setMusic)) {
                    SettingsLabel(title: L10n.string("settings_music"), systemImage: "music.note", detail: L10n.string("settings_music_detail"))
                }
                Toggle(isOn: toggle(\.wrongMoveWarning, model.viewModel.setWrongMoveWarning)) {
                    SettingsLabel(title: L10n.string("settings_wrong_move_alert"), systemImage: "exclamationmark.triangle.fill", tint: .dangerRed)
                }
                // Follows Differentiate Without Colour until the player picks; saved on the device.
                Toggle(isOn: colorPatterns.binding) {
                    SettingsLabel(title: L10n.string("settings_colorblind"), systemImage: "square.on.circle")
                }
            }
            SettingsSection(L10n.string("settings_group_account")) {
                if guest.state.boolValue {
                    Button(action: onLogoutSuccess) {
                        SettingsLabel(title: L10n.string("account_sign_in_or_up"), systemImage: "person.crop.circle.fill")
                    }
                    .foregroundStyle(Color.textPrimary)
                } else {
                    NavigationLink(value: AppRoute.settingsSub(.editProfile)) {
                        SettingsLabel(title: L10n.string("settings_edit_account"), systemImage: "person.crop.circle.fill")
                    }
                    NavigationLink(value: AppRoute.settingsSub(.changePassword)) {
                        SettingsLabel(title: L10n.string("settings_change_password"), systemImage: "lock.fill")
                    }
                }
                NavigationLink(value: AppRoute.settingsSub(.notifications)) {
                    SettingsLabel(title: L10n.string("settings_notifications"), systemImage: "bell.badge.fill", tint: .dangerRed)
                }
                NavigationLink(value: AppRoute.settingsSub(.blockedUsers)) {
                    SettingsLabel(title: L10n.string("settings_blocked_users"), systemImage: "nosign")
                }
                Button { export.viewModel.exportData() } label: {
                    HStack {
                        SettingsLabel(title: L10n.string("settings_export_data"), systemImage: "square.and.arrow.down")
                        Spacer()
                        if export.state.boolValue { ProgressView().accessibilityLabel(L10n.string("settings_export_preparing")) }
                    }
                }
                .foregroundStyle(Color.textPrimary)
                .disabled(export.state.boolValue)
            }
            SettingsSection(L10n.string("settings_group_support")) {
                externalLink(L10n.string("settings_contact"), systemImage: "envelope.fill", url: "mailto:\(Constants.shared.SUPPORT_EMAIL)")
                externalLink(L10n.string("common_privacy_policy"), systemImage: "checkmark.shield.fill", url: Constants.shared.PRIVACY_POLICY_URL)
                externalLink(L10n.string("common_terms"), systemImage: "doc.text.fill", url: Constants.shared.TERMS_OF_SERVICE_URL)
                Toggle(isOn: Binding(get: { usage.state.boolValue }, set: { usage.viewModel.setSharesUsageData(enabled: $0) })) {
                    SettingsLabel(title: L10n.string("settings_usage_data"), systemImage: "chart.bar.fill", tint: .textSecondary)
                    Text(L10n.string("settings_usage_data_detail"))
                }
                // UMP privacy options, only where a consent form applies (D§11).
                if model.viewModel.isAdPrivacyOptionsRequired {
                    Button {
                        model.viewModel.showAdPrivacyOptions()
                    } label: {
                        SettingsLabel(title: L10n.string("settings_ad_privacy"), systemImage: "hand.raised.fill", tint: .textSecondary)
                    }
                    .foregroundStyle(Color.textPrimary)
                }
            }
            if !guest.state.boolValue {
                SettingsSection {
                    Button { showLogoutDialog = true } label: {
                        SettingsLabel(title: L10n.string("settings_log_out"), systemImage: "rectangle.portrait.and.arrow.right", tint: .textSecondary)
                    }
                    .foregroundStyle(Color.textPrimary)
                }
            }
            // On its own, away from Log out.
            SettingsSection(title: nil) {
                Button(role: .destructive) {
                    showDeleteDialog = true
                } label: {
                    Label {
                        Text(L10n.string("settings_delete_account"))
                    } icon: {
                        Image(systemName: "trash").foregroundStyle(Color.dangerRed)
                    }
                }
            } footer: {
                Text(appVersion)
                    .font(.footnote)
                    .foregroundStyle(Color.textMuted)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 16)
            }
            .foregroundStyle(Color.dangerRed)
        }
        .task {
            for await event in model.viewModel.uiEvent {
                switch onEnum(of: event) {
                case .navigateToAuth: onLogoutSuccess()
                case .showError(let error): errorMessage = error.code.message(.deleteAccount)
                case .shareExport, .exportFailed: break
                }
            }
        }
        .task {
            for await event in export.viewModel.uiEvent {
                switch onEnum(of: event) {
                case .shareExport(let file):
                    if let url = DataExport.file(named: file.fileName, json: file.json) {
                        sharing = ShareItems(items: [url])
                    } else {
                        errorMessage = L10n.string("share_failed")
                    }
                case .exportFailed(let error): errorMessage = error.code.message()
                case .navigateToAuth, .showError: break
                }
            }
        }
        .sheet(item: $sharing) { share in
            ActivityView(items: share.items)
                .presentationDetents([.medium, .large])
                .ignoresSafeArea()
        }
        .alert(L10n.string("settings_log_out_title"), isPresented: $showLogoutDialog) {
            Button(L10n.string("common_cancel"), role: .cancel) {}
            Button(L10n.string("settings_log_out"), role: .destructive) { model.viewModel.logout() }
        } message: {
            Text(L10n.string("settings_log_out_body"))
        }
        .noticeToast(copiedAddress ? L10n.format("settings_contact_copied", Constants.shared.SUPPORT_EMAIL) : nil) { copiedAddress = false }
        .alert(L10n.string("delete_title"), isPresented: $showDeleteDialog) {
            Button(L10n.string("common_cancel"), role: .cancel) {}
            Button(L10n.string("delete_confirm"), role: .destructive) { model.viewModel.deleteAccount() }
        } message: {
            Text(L10n.string("delete_body"))
        }
        .alert(L10n.string("common_error"), isPresented: .init(get: { errorMessage != nil }, set: { if !$0 { errorMessage = nil } })) {
            Button(L10n.string("common_ok"), role: .cancel) {}
        } message: {
            Text(errorMessage ?? "")
        }
    }

    private var appVersion: String {
        let info = Bundle.main.infoDictionary
        return L10n.format(
            "settings_version", info?["CFBundleShortVersionString"] as? String ?? "", info?["CFBundleVersion"] as? String ?? ""
        )
    }

    /// Empty follows the iPhone.
    private var language: Binding<String> {
        Binding(get: { L10n.chosen ?? "" }, set: { L10n.setLanguage($0.isEmpty ? nil : $0) })
    }

    private func toggle(_ value: KeyPath<AppPreferences, Bool>, _ set: @escaping (Bool) -> Void) -> Binding<Bool> {
        Binding(get: { model.state[keyPath: value] }, set: { set($0) })
    }

    private func externalLink(_ title: String, systemImage: String, url: String) -> some View {
        Button {
            guard let link = URL(string: url) else { return }
            openURL(link) { opened in
                // No mail app: hand over the address instead of doing nothing.
                if !opened && link.scheme == "mailto" {
                    UIPasteboard.general.string = Constants.shared.SUPPORT_EMAIL
                    copiedAddress = true
                }
            }
        } label: {
            HStack {
                SettingsLabel(title: title, systemImage: systemImage, tint: .textSecondary)
                Spacer()
                Image(systemName: "arrow.up.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }
        }
        .foregroundStyle(Color.textPrimary)
    }
}
