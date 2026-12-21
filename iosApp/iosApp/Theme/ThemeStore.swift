import Observation
import Shared
import SwiftUI

/// The theme in effect (shared `ThemePalettes`, S23). `Color.backgroundDark`, `.neonCyan` and the other
/// tokens read it, so with Observation every view body that uses a token redraws when the theme
/// changes. The names keep their dark-theme origin; they mean "background", "primary accent" and so on.
@Observable
final class ThemeStore {
    static let shared = ThemeStore()

    private(set) var theme: AppTheme = .dark
    private(set) var colors = ThemeColors(theme: .dark)
    /// The launcher icon in effect; the logo inside the app matches it.
    private(set) var icon: AppIconStyle = .classic
    var logo: String { icon == .classic ? "Logo" : "Logo-\(icon.id)" }

    func apply(_ icon: AppIconStyle) {
        if icon != self.icon { self.icon = icon }
    }

    func apply(_ theme: AppTheme) {
        guard theme != self.theme else { return }
        self.theme = theme
        colors = ThemeColors(theme: theme)
    }

    /// Nil for System (follow the device), otherwise the theme's own scheme.
    var colorScheme: ColorScheme? {
        theme == .system ? nil : (ThemePalettes.shared.of(theme: theme, systemIsDark: true).isDark ? .dark : .light)
    }
}

struct ThemeColors {
    let background, surface, surfaceVariant, border: Color
    let primary, onPrimary, accent, onAccent, gold, danger, success: Color
    let textPrimary, textSecondary, textMuted: Color

    init(theme: AppTheme) {
        let dark = ThemePalettes.shared.of(theme: theme, systemIsDark: true)
        let light = ThemePalettes.shared.of(theme: theme, systemIsDark: false)
        /// System switches with the device's appearance; the others resolve to one palette.
        func token(_ key: KeyPath<ThemePalette, Int64>, contrastBoost: Bool = false) -> Color {
            Color(uiColor: UIColor { traits in
                let palette = traits.userInterfaceStyle == .light ? light : dark
                let base = UIColor(argb: palette[keyPath: key])
                // Increase Contrast moves secondary text 40 % of the way to primary text.
                guard contrastBoost, traits.accessibilityContrast == .high else { return base }
                return base.mixed(with: UIColor(argb: palette.textPrimary), amount: 0.4)
            })
        }
        background = token(\.background)
        surface = token(\.surface)
        surfaceVariant = token(\.surfaceVariant)
        border = token(\.border)
        primary = token(\.primary)
        onPrimary = token(\.onPrimary)
        accent = token(\.accent)
        onAccent = Color(uiColor: UIColor { traits in
            let palette = traits.userInterfaceStyle == .light ? light : dark
            return UIColor(argb: palette.accent).luminance > 0.4 ? UIColor(argb: 0xFF0A0A0F) : .white
        })
        gold = token(\.gold)
        danger = token(\.danger)
        success = token(\.success)
        textPrimary = token(\.textPrimary)
        textSecondary = token(\.textSecondary, contrastBoost: true)
        textMuted = token(\.textMuted, contrastBoost: true)
    }
}

extension UIColor {
    convenience init(argb: Int64) {
        self.init(
            red: CGFloat((argb >> 16) & 0xFF) / 255, green: CGFloat((argb >> 8) & 0xFF) / 255,
            blue: CGFloat(argb & 0xFF) / 255, alpha: 1
        )
    }

    fileprivate var luminance: CGFloat {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0, a: CGFloat = 0
        getRed(&r, green: &g, blue: &b, alpha: &a)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fileprivate func mixed(with other: UIColor, amount: CGFloat) -> UIColor {
        var r1: CGFloat = 0, g1: CGFloat = 0, b1: CGFloat = 0, a1: CGFloat = 0
        var r2: CGFloat = 0, g2: CGFloat = 0, b2: CGFloat = 0, a2: CGFloat = 0
        getRed(&r1, green: &g1, blue: &b1, alpha: &a1)
        other.getRed(&r2, green: &g2, blue: &b2, alpha: &a2)
        return UIColor(red: r1 + (r2 - r1) * amount, green: g1 + (g2 - g1) * amount, blue: b1 + (b2 - b1) * amount, alpha: 1)
    }
}

extension Color {
    /// A puzzle colour as the board shows it in the current theme: white ink turns into the text colour
    /// on Light (shared `ThemePalettes.boardInk`), so mono puzzles stay readable; near-black turns grey on dark themes.
    init(boardInkHex hex: String) {
        let digits = hex.trimmingCharacters(in: CharacterSet(charactersIn: "# "))
        guard digits.count == 6, let value = Int64(digits, radix: 16) else { self = .gray; return }
        let argb = value | 0xFF000000
        let theme = ThemeStore.shared.theme
        self.init(uiColor: UIColor { traits in
            let palette = ThemePalettes.shared.of(theme: theme, systemIsDark: traits.userInterfaceStyle != .light)
            return UIColor(argb: ThemePalettes.shared.boardInk(argb: argb, palette: palette, surface: palette.surface))
        })
    }

    /// The same rule for colours that arrive as ARGB (post previews, avatars, share cards).
    init(boardInkArgb argb: Int64) {
        let theme = ThemeStore.shared.theme
        self.init(uiColor: UIColor { traits in
            let palette = ThemePalettes.shared.of(theme: theme, systemIsDark: traits.userInterfaceStyle != .light)
            return UIColor(argb: ThemePalettes.shared.boardInk(argb: argb, palette: palette, surface: palette.surface))
        })
    }
}

/// Launcher icons: iOS alternate icon names in the asset catalog (`icons/generate_icons.swift`).
enum AppIconSwitcher {
    static func iconName(_ icon: AppIconStyle) -> String? {
        switch icon {
        case .classic: nil
        case .clueGrid: "AppIcon-ClueGrid"
        case .paper: "AppIcon-Paper"
        case .prototype: "AppIcon-Prototype"
        case .synthwave: "AppIcon-Synthwave"
        case .goldNeon: "AppIcon-GoldNeon"
        }
    }

    static func previewImage(_ icon: AppIconStyle) -> String { "IconPreview-\(icon.id)" }

    /// iOS shows its own "You have changed the icon" alert; nothing happens when it's already set.
    @MainActor
    static func apply(_ icon: AppIconStyle) {
        let name = iconName(icon)
        guard UIApplication.shared.supportsAlternateIcons, UIApplication.shared.alternateIconName != name else { return }
        UIApplication.shared.setAlternateIconName(name) { error in
            if let error { print("App icon change failed: \(error.localizedDescription)") }
        }
    }
}
