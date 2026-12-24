import Shared
import SwiftUI

/// Starts puzzles from posts: the dashboard shows the mode sheet (Classic / Hardcore, plus Colored for
/// puzzles with ≥ 2 colours, D§2) and then pushes the game in that mode. Same as Android's `GameLauncher`.
struct GameLauncher {
    var onChoose: (_ gameId: String, _ colourCount: Int) -> Void = { _, _ in }
    var onStart: (_ gameId: String, _ mode: GameMode) -> Void = { _, _ in }
    var onResume: (_ gameId: String, _ mode: GameMode) -> Void = { _, _ in }

    func choose(_ gameId: String, pattern: [[KotlinInt]]?) {
        onChoose(gameId, pattern.map { Int(EconomyRules.shared.colourCount(grid: $0)) } ?? 1)
    }

    /// Opens the game directly in `mode` (the random sheet already asked for it).
    func start(_ gameId: String, mode: GameMode) { onStart(gameId, mode) }

    /// Continues the device's draft of `gameId` in the mode it was played in (resume card).
    func resume(_ gameId: String, mode: GameMode) { onResume(gameId, mode) }
}

extension EnvironmentValues {
    @Entry var gameLauncher = GameLauncher()
    /// Opens the paywall from anywhere in a tab (a download without Pro).
    @Entry var openPremium: () -> Void = {}
}
