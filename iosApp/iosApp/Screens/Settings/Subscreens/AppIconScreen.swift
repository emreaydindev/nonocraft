import Shared
import SwiftUI

struct AppIconScreen: View {
    let onNavigateToPremium: () -> Void

    @StateObject private var model = ObservedViewModel({ $0.settingsViewModel() }, state: \.appearance)
    @State private var asksForTheme = false
    @State private var pending: AppIconStyle?

    var body: some View {
        SettingsForm(title: L10n.string("settings_icon")) {
            SettingsSection {
                ForEach(AppIconStyle.allCases.filter { !$0.isPro }, id: \.self) { row($0) }
            }
            if Shop.showsPro {
                SettingsSection(L10n.string("common_premium")) {
                    ForEach(AppIconStyle.allCases.filter(\.isPro), id: \.self) { row($0) }
                }
            }
        }
        // The theme in the same colours is offered before the icon switches.
        .alert(L10n.string(pending == .goldNeon ? "gold_match_title" : "light_match_title"), isPresented: $asksForTheme, presenting: pending) { icon in
            Button(L10n.string("gold_match_both")) {
                let theme = model.state.matchingTheme(icon: icon)
                _ = model.viewModel.selectAppIcon(icon: icon)
                if let theme { _ = model.viewModel.selectTheme(theme: theme) }
            }
            Button(L10n.string("gold_match_only_icon"), role: .cancel) { _ = model.viewModel.selectAppIcon(icon: icon) }
        } message: { icon in
            Text(L10n.string(icon == .goldNeon ? "gold_match_theme" : "light_match_theme"))
        }
    }

    private func row(_ icon: AppIconStyle) -> some View {
        let isLocked = model.state.isLocked(icon: icon)
        let isSelected = icon == model.state.icon
        return Button {
            // A locked Pro icon opens the paywall instead (D§3); iOS confirms the change with its own alert.
            if model.state.matchingTheme(icon: icon) != nil {
                pending = icon
                asksForTheme = true
            } else if !model.viewModel.selectAppIcon(icon: icon) {
                onNavigateToPremium()
            }
        } label: {
            HStack(spacing: 14) {
                Image(AppIconSwitcher.previewImage(icon))
                    .resizable()
                    .frame(width: 56, height: 56)
                    .clipShape(RoundedRectangle(cornerRadius: 13, style: .continuous))
                    .overlay {
                        if isLocked {
                            Image(systemName: "lock.fill")
                                .font(.title3)
                                .foregroundStyle(.white)
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                                .background(.black.opacity(0.45), in: RoundedRectangle(cornerRadius: 13, style: .continuous))
                                .accessibilityLabel(L10n.string("common_locked"))
                        }
                    }
                    .overlay(RoundedRectangle(cornerRadius: 13, style: .continuous).stroke(Color.borderDark))
                    .accessibilityHidden(!isLocked)
                Text(icon.title)
                    .foregroundStyle(isLocked ? Color.textSecondary : Color.textPrimary)
                if icon.isPro { ProBadge() }
                Spacer()
                if isSelected {
                    Image(systemName: "checkmark")
                        .fontWeight(.semibold)
                        .foregroundStyle(Color.neonCyan)
                }
            }
            .padding(.vertical, 4)
        }
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
