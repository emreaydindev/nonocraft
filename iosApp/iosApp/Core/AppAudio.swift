import AVFoundation
import Shared

/// Sound effects and the ambient loop (D§17). The session is `.ambient`: it follows the silent switch and
/// mixes with the player's own music. The loop plays only during a puzzle, while the Music setting is on and the
/// app is active, and doesn't start while another app is already playing audio.
@MainActor
final class AppAudio {
    static let shared = AppAudio()

    /// Two players per effect, so a quick second fill doesn't cut the first one off.
    private var effects: [String: [AVAudioPlayer]] = [:]
    private var music: AVAudioPlayer?
    private var effectsOn = true
    private var musicOn = false
    private var isActive = false
    /// The games on screen. While one level follows another there are two for a moment.
    private var puzzles: Set<UUID> = []
    private var isConfigured = false

    private init() {}

    func play(_ effect: SoundEffect) {
        guard effectsOn else { return }
        configure()
        guard let players = effects[effect.fileName], !players.isEmpty else { return }
        let player = players.first { !$0.isPlaying } ?? players[0]
        player.currentTime = 0
        player.play()
    }

    /// From the Settings switches ("Sound effects", "Music").
    func apply(soundEffects: Bool, music: Bool) {
        effectsOn = soundEffects
        musicOn = music
        updateMusic()
    }

    /// The scene phase: the loop pauses whenever the app isn't active.
    func setActive(_ active: Bool) {
        isActive = active
        updateMusic()
    }

    /// The loop belongs to solving: menus, Explore and Settings are quiet (D§17).
    func setInPuzzle(_ inPuzzle: Bool, owner: UUID) {
        if inPuzzle { puzzles.insert(owner) } else { puzzles.remove(owner) }
        updateMusic()
    }

    private func configure() {
        guard !isConfigured else { return }
        isConfigured = true
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.ambient, mode: .default)
        try? session.setActive(true)
        for effect in SoundEffect.allCases {
            guard let url = Bundle.main.url(forResource: effect.fileName, withExtension: "caf") else { continue }
            effects[effect.fileName] = (0..<2).compactMap { _ in
                let player = try? AVAudioPlayer(contentsOf: url)
                player?.volume = 0.8
                player?.prepareToPlay()
                return player
            }
        }
        // A call or Siri pauses the loop; it comes back when the interruption ends.
        NotificationCenter.default.addObserver(
            forName: AVAudioSession.interruptionNotification, object: session, queue: .main
        ) { note in
            let ended = (note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt)
                .flatMap(AVAudioSession.InterruptionType.init(rawValue:)) == .ended
            MainActor.assumeIsolated {
                if ended { AppAudio.shared.updateMusic() } else { AppAudio.shared.music?.pause() }
            }
        }
    }

    private func updateMusic() {
        guard musicOn, isActive, !puzzles.isEmpty else {
            music?.pause()
            if !musicOn { music = nil }
            return
        }
        configure()
        if music == nil {
            // Leave the player's own music alone; the loop starts the next time the app becomes active.
            guard !AVAudioSession.sharedInstance().isOtherAudioPlaying,
                  let url = Bundle.main.url(forResource: SoundEffectKt.AMBIENT_MUSIC_FILE, withExtension: "m4a"),
                  let player = try? AVAudioPlayer(contentsOf: url) else { return }
            player.numberOfLoops = -1
            player.volume = 0.45
            player.prepareToPlay()
            music = player
        }
        if music?.isPlaying == false { music?.play() }
    }
}
