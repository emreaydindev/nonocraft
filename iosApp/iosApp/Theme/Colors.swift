import SwiftUI

extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }

    // Theme tokens (S23): read from `ThemeStore`, so they follow Settings › App Theme.
    static var backgroundDark: Color { ThemeStore.shared.colors.background }
    static var surfaceDark: Color { ThemeStore.shared.colors.surface }
    static var surfaceVariantDark: Color { ThemeStore.shared.colors.surfaceVariant }
    static var borderDark: Color { ThemeStore.shared.colors.border }

    static var neonCyan: Color { ThemeStore.shared.colors.primary }
    static var purpleAccent: Color { ThemeStore.shared.colors.accent }
    static var gameGold: Color { ThemeStore.shared.colors.gold }
    static var dangerRed: Color { ThemeStore.shared.colors.danger }
    static var brightGreen: Color { ThemeStore.shared.colors.success }

    static var textPrimary: Color { ThemeStore.shared.colors.textPrimary }
    // Secondary and muted text meet 4.5:1 on every surface in every theme (shared AppearanceTest) and
    // get brighter still with Increase Contrast.
    static var textSecondary: Color { ThemeStore.shared.colors.textSecondary }
    static var textMuted: Color { ThemeStore.shared.colors.textMuted }

    /// Text and spinner colour on top of a neon button.
    static var onNeon: Color { ThemeStore.shared.colors.onPrimary }
    /// Text and icons on a `purpleAccent` fill (Retro Wave's accent is a light cyan).
    static var onAccent: Color { ThemeStore.shared.colors.onAccent }
}

extension Color {
    /// A colour that switches to `increasedContrast` when Increase Contrast is on.
    init(hex: UInt32, increasedContrast: UInt32) {
        func uiColor(_ value: UInt32) -> UIColor {
            UIColor(
                red: CGFloat((value >> 16) & 0xFF) / 255, green: CGFloat((value >> 8) & 0xFF) / 255,
                blue: CGFloat(value & 0xFF) / 255, alpha: 1
            )
        }
        self.init(uiColor: UIColor { traits in
            uiColor(traits.accessibilityContrast == .high ? increasedContrast : hex)
        })
    }
}

extension Color {
    /// ARGB value as used by the shared module, e.g. 0xFFE24B4A.
    init(argb: Int64) {
        self.init(hex: UInt32(truncatingIfNeeded: argb) & 0xFFFFFF)
    }
}

extension Color {
    /// Parses "#RRGGBB"; falls back to grey like the Android `String.toColor()`.
    init(hexString: String) {
        let digits = hexString.trimmingCharacters(in: CharacterSet(charactersIn: "# "))
        if digits.count == 6, let value = UInt32(digits, radix: 16) {
            self.init(hex: value)
        } else {
            self = .gray
        }
    }
}

extension Color {
    /// True when the colour's relative luminance is low enough to disappear on the dark surfaces.
    var isDark: Bool {
        var red: CGFloat = 0, green: CGFloat = 0, blue: CGFloat = 0, alpha: CGFloat = 0
        guard UIColor(self).getRed(&red, green: &green, blue: &blue, alpha: &alpha) else { return false }
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue < 0.2
    }
}
