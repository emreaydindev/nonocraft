import Shared

extension AppTheme {
    var title: String {
        switch self {
        case .system: L10n.string("theme_system")
        case .dark: L10n.string("theme_dark")
        case .light: L10n.string("theme_light")
        case .amoled: L10n.string("theme_amoled")
        case .cyberpunk: L10n.string("theme_cyberpunk")
        case .retroWave: L10n.string("theme_retro")
        }
    }

    var systemImage: String {
        switch self {
        case .system: "circle.lefthalf.filled"
        case .dark: "moon.fill"
        case .light: "sun.max.fill"
        case .amoled: "circle.fill"
        case .cyberpunk: "bolt.fill"
        case .retroWave: "sun.horizon.fill"
        }
    }
}

extension AppIconStyle {
    var title: String {
        switch self {
        case .classic: L10n.string("icon_classic")
        case .night: L10n.string("icon_dark")
        case .neonCube: L10n.string("icon_neon")
        case .eightBit: L10n.string("icon_pixel")
        case .synthwave: L10n.string("icon_synth")
        case .goldCrown: L10n.string("icon_gold")
        }
    }
}
