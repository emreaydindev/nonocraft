import Shared
import SwiftUI

struct ThemeScreen: View {
    let onNavigateToPremium: () -> Void

    @StateObject private var model = ObservedViewModel({ $0.settingsViewModel() }, state: \.appearance)
    @Environment(\.colorScheme) private var colorScheme
    @State private var asksForIcon = false

    var body: some View {
        SettingsForm(title: L10n.string("settings_theme")) {
            SettingsSection(L10n.string("theme_standard")) {
                ForEach(AppTheme.allCases.filter { !$0.isPro }, id: \.self) { row($0) }
            }
            SettingsSection(L10n.string("theme_exclusive")) {
                ForEach(AppTheme.allCases.filter(\.isPro), id: \.self) { row($0) }
            }
        }
        // Gold goes with gold: asked before either switches.
        .alert(L10n.string("gold_match_title"), isPresented: $asksForIcon) {
            Button(L10n.string("gold_match_both")) { _ = model.viewModel.selectTheme(theme: .gold); _ = model.viewModel.selectAppIcon(icon: .goldNeon) }
            Button(L10n.string("gold_match_only_theme"), role: .cancel) { _ = model.viewModel.selectTheme(theme: .gold) }
        } message: {
            Text(L10n.string("gold_match_icon"))
        }
    }

    private func row(_ theme: AppTheme) -> some View {
        let appearance = model.state
        let isSelected = theme == appearance.theme
        let isLocked = appearance.isLocked(theme: theme)
        return Button {
            // A locked Pro theme opens the paywall instead (D§3).
            if appearance.matchingIcon(theme: theme) != nil {
                asksForIcon = true
            } else if !model.viewModel.selectTheme(theme: theme) {
                onNavigateToPremium()
            }
        } label: {
            HStack {
                SettingsLabel(title: theme.title, systemImage: theme.systemImage, tint: theme.isPro ? .gameGold : .neonCyan)
                if theme.isPro { ProBadge() }
                Spacer()
                ThemeSwatch(palette: ThemePalettes.shared.of(theme: theme, systemIsDark: colorScheme == .dark))
                if isLocked {
                    Image(systemName: "lock.fill")
                        .foregroundStyle(Color.textMuted)
                        .accessibilityLabel(L10n.string("common_locked"))
                } else if isSelected {
                    Image(systemName: "checkmark")
                        .fontWeight(.semibold)
                        .foregroundStyle(Color.neonCyan)
                }
            }
        }
        .foregroundStyle(Color.textPrimary)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

/// Background, surface and the two accents of a theme, so the row shows what it switches to.
private struct ThemeSwatch: View {
    let palette: ThemePalette

    var body: some View {
        HStack(spacing: 3) {
            ForEach([palette.surface, palette.primary, palette.accent], id: \.self) { argb in
                Circle().fill(Color(argb: argb)).frame(width: 10, height: 10)
            }
        }
        .padding(.horizontal, 6)
        .padding(.vertical, 5)
        .background(Color(argb: palette.background), in: RoundedRectangle(cornerRadius: 8))
        .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.borderDark))
        .accessibilityHidden(true)
    }
}
