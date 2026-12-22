import Shared
import SwiftUI

/// The player's on-device settings (shared `PreferencesStore`), set at the root from `AppViewModel.preferences`.
extension EnvironmentValues {
    @Entry var appPreferences = AppPreferences(
        neonEffects: true, vibration: true, soundEffects: true, music: false, wrongMoveWarning: true,
        theme: .dark, appIcon: .classic, zoomHintSeen: false
    )
    /// No connection (shared `AppViewModel.isOffline`), set at the root.
    @Entry var isOffline = false
}
