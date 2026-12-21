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
        case .gold: L10n.string("theme_gold")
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
        case .gold: "crown.fill"
        }
    }
}

extension AppIconStyle {
    var title: String {
        switch self {
        case .classic: L10n.string("icon_classic")
        case .clueGrid: L10n.string("icon_clue_grid")
        case .paper: L10n.string("icon_paper")
        case .prototype: L10n.string("icon_prototype")
        case .synthwave: L10n.string("icon_synth")
        case .goldNeon: L10n.string("icon_gold_neon")
        }
    }
}
