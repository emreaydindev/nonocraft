import Shared
import SwiftUI

/// The neon cube in the theme's colour (shared `ThemePalettes.logoMatrix`); on a light theme the Prototype cube, since the
/// neon one is made to glow on dark. It never follows the launcher
/// icon. Hidden from VoiceOver: the name is read next to it.
struct AppLogo: View {
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let palette = ThemePalettes.shared.of(theme: ThemeStore.shared.theme, systemIsDark: colorScheme == .dark)
        let matrix = !palette.isDark ? nil : ThemePalettes.shared.logoMatrix(palette: palette)?.map { Float(truncating: $0) }
        Canvas { context, size in
            if let matrix { context.addFilter(.colorMatrix(Self.colorMatrix(matrix))) }
            context.draw(Image(palette.isDark ? "Logo" : "LogoLight"), in: CGRect(origin: .zero, size: size))
        }
        .aspectRatio(1, contentMode: .fit)
        .accessibilityHidden(true)
    }

    private static func colorMatrix(_ m: [Float]) -> ColorMatrix {
        var out = ColorMatrix()
        (out.r1, out.r2, out.r3) = (m[0], m[1], m[2])
        (out.g1, out.g2, out.g3) = (m[3], m[4], m[5])
        (out.b1, out.b2, out.b3) = (m[6], m[7], m[8])
        return out
    }
}
