import Shared
import SwiftUI

/// A player's avatar: their chosen puzzle drawn as pixels inside a circle, or the first letter of `name`
/// while it loads or when they have none. Hidden from VoiceOver (the name is read next to it).
struct PuzzleAvatar: View {
    let avatar: Avatar?
    let name: String
    let size: CGFloat
    var accent: Color = .neonCyan

    var body: some View {
        ZStack {
            Circle().fill(avatar?.background.map { Color(argb: $0.int64Value) } ?? Color.surfaceVariantDark)
            if let avatar, !avatar.cells.isEmpty {
                PixelArt(art: avatar)
                    // A full picture fills the circle; a lone subject is inset so its corners stay inside.
                    .padding(avatar.coversCircle ? 0 : size * 0.15)
            } else {
                Text(name.prefix(1).uppercased(with: .current))
                    .font(.app(size * 0.4, .bold))
                    .foregroundColor(accent)
            }
        }
        .frame(width: size, height: size)
        .clipShape(Circle())
        .overlay(Circle().stroke(accent.opacity(0.5), lineWidth: max(1, size / 40)))
        .accessibilityHidden(true)
    }
}

/// A solved picture drawn as pixels, centred in the space it gets.
struct PixelArt: View {
    let art: Avatar
    /// Colour of the empty cells; see-through without one.
    var empty: Int64?
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        if let image = art.image(inks: art.shownInks(colorScheme), empty: empty) {
            Image(decorative: image, scale: 1).resizable().interpolation(.none).antialiased(false).aspectRatio(contentMode: .fit)
        }
    }
}

/// A finished picture as a card: smooth, with a margin in its background's colour; one that fills its board gets soft corners.
struct FramedPicture: View {
    let art: Avatar
    var cornerRadius: CGFloat = 12
    @Environment(\.colorScheme) private var colorScheme

    /// Margin around the picture, as a share of its side.
    static let margin: CGFloat = 0.1

    var body: some View {
        let frame = art.frameColor(inks: art.shownInks(colorScheme)).map { Color(argb: $0.int64Value) } ?? Color.surfaceVariantDark
        return GeometryReader { space in
            let side = min(space.size.width, space.size.height) * (1 - 2 * Self.margin)
            // Holes in a picture that fills its board keep the plain colour, not the frame's. They are part of the image:
            // a layer under it would show as a thin line along the soft corners.
            PixelArt(art: art, empty: Avatar.palette(colorScheme).surfaceVariant)
                .frame(width: side, height: side)
                // A lone subject keeps its shape: only a full picture has corners to soften.
                .clipShape(RoundedRectangle(cornerRadius: art.background == nil && art.coversCircle ? side * 0.05 : 0))
                .frame(width: space.size.width, height: space.size.height)
        }
        .background(frame)
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
        .accessibilityHidden(true)
    }
}

private extension Avatar {
    /// The colours in the current theme; on its own background the picture keeps them in every theme.
    func shownInks(_ scheme: ColorScheme) -> [KotlinLong] {
        guard background == nil else { return colors }
        return ThemePalettes.shared.pictureInks(argbs: colors, palette: Self.palette(scheme))
    }

    static func palette(_ scheme: ColorScheme) -> ThemePalette {
        ThemePalettes.shared.of(theme: ThemeStore.shared.theme, systemIsDark: scheme != .light)
    }

    /// One pixel per cell: scaled up without smoothing, so there is never a line between cells.
    func image(inks: [KotlinLong], empty: Int64? = nil) -> CGImage? {
        let height = cells.count
        let width = cells.map(\.count).max() ?? 0
        guard width > 0, let first = inks.first else { return nil }
        var pixels = [UInt8](repeating: 0, count: width * height * 4)
        for (r, row) in cells.enumerated() {
            for (c, cell) in row.enumerated() {
                let value = cell.intValue
                guard let argb = value > 0 ? (inks[safe: value - 1] ?? first).int64Value : background?.int64Value ?? empty else { continue }
                let color = argb, at = (r * width + c) * 4
                pixels[at] = UInt8(truncatingIfNeeded: color >> 16)
                pixels[at + 1] = UInt8(truncatingIfNeeded: color >> 8)
                pixels[at + 2] = UInt8(truncatingIfNeeded: color)
                pixels[at + 3] = 255
            }
        }
        guard let data = CGDataProvider(data: Data(pixels) as CFData), let space = CGColorSpace(name: CGColorSpace.sRGB) else { return nil }
        return CGImage(
            width: width, height: height, bitsPerComponent: 8, bitsPerPixel: 32, bytesPerRow: width * 4, space: space,
            bitmapInfo: CGBitmapInfo(rawValue: CGImageAlphaInfo.premultipliedLast.rawValue),
            provider: data, decode: nil, shouldInterpolate: false, intent: .defaultIntent
        )
    }
}
