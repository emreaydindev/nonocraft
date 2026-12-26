import Shared
import SwiftUI

// Economy UI (DECISIONS.md §1, §2, §7): hearts, rating, and the sheets the game shows. Native sheets with
// detents; the system draws their glass, so nothing inside them uses `GlassSurface` (no glass on glass).

enum Countdown {
    /// `mm:ss`, e.g. the next crystal's timer.
    static func clock(_ seconds: Int64) -> String {
        let s = max(0, seconds)
        return String(format: "%02lld:%02lld", s / 60, s % 60)
    }

    /// Spoken form ("12 minutes 5 seconds"), the same words as TalkBack on Android.
    static func speech(_ seconds: Int64) -> String {
        let s = max(0, seconds)
        let minutes = Int(s / 60)
        let secs = Int(s % 60)
        let parts = (minutes > 0 ? [L10n.format("game_minutes", minutes)] : []) + [L10n.format("game_seconds", secs)]
        return parts.joined(separator: " ")
    }
}

/// Hearts for this puzzle (3 / 5 Pro, +1 after a revive); Hardcore shows a badge instead of hearts.
struct HeartsIndicator: View {
    let current: Int
    let total: Int
    let isHardcore: Bool
    let isOffline: Bool

    var body: some View {
        HStack(spacing: 6) {
            if isHardcore {
                EconomyBadge(text: L10n.string("game_hardcore_badge"), color: .dangerRed)
            } else {
                HStack(spacing: 2) {
                    ForEach(0..<max(total, 0), id: \.self) { index in
                        let hasLife = index < current
                        Image(systemName: hasLife ? "heart.fill" : "heart")
                            .font(.system(size: total > 3 ? 13 : 15, weight: .semibold))
                            .foregroundStyle(hasLife ? Color.dangerRed : Color.dangerRed.opacity(0.35))
                            .symbolEffect(.bounce, value: hasLife)
                    }
                }
                .accessibilityElement()
                .accessibilityLabel(L10n.format("game_hearts_a11y", current, total))
            }
            if isOffline {
                EconomyBadge(text: L10n.string("game_offline_badge"), color: .textSecondary)
            }
        }
        .padding(.horizontal, 4)
        .frame(minHeight: 44)
        .contentShape(Rectangle())
    }
}

private struct EconomyBadge: View {
    let text: String
    let color: Color

    var body: some View {
        Text(text)
            .font(.caption2.weight(.bold))
            .kerning(1.5)
            .foregroundStyle(color)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .overlay(Capsule().stroke(color.opacity(0.6), lineWidth: 1))
    }
}

/// 1–3 stars, read as one element ("2 of 3 stars").
struct StarRating: View {
    let rating: Int
    var size: CGFloat = 36

    var body: some View {
        HStack(spacing: 8) {
            ForEach(0..<3, id: \.self) { index in
                Image(systemName: index < rating ? "star.fill" : "star")
                    .font(.system(size: size, weight: .semibold))
                    .foregroundStyle(index < rating ? Color.gameGold : Color.gameGold.opacity(0.35))
            }
        }
        .accessibilityElement()
        .accessibilityLabel(L10n.format("rating_a11y", rating))
    }
}

/// Title, body and actions of an economy sheet, scrolling at large text sizes.
private struct EconomySheetContent<Actions: View>: View {
    let title: String
    let message: String
    @ViewBuilder let actions: () -> Actions
    @State private var contentHeight: CGFloat = 0

    /// Without the shop's buttons the content is short, so the sheet is only as tall as it is.
    private var detents: Set<PresentationDetent> {
        Shop.isOpen || contentHeight == 0 ? [.medium, .large] : [.height(contentHeight), .large]
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                Text(title)
                    .font(.app(22, .bold))
                    .foregroundStyle(Color.textPrimary)
                    .accessibilityAddTraits(.isHeader)
                Text(message)
                    .font(.subheadline)
                    .foregroundStyle(Color.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
                actions()
            }
            .padding(24)
            .frame(maxWidth: 560, alignment: .leading)
            .frame(maxWidth: .infinity)
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { contentHeight = $0 }
        }
        .scrollBounceBehavior(.basedOnSize)
        .presentationDetents(detents)
        .presentationDragIndicator(.visible)
    }
}

private struct SheetNote: View {
    let text: String

    var body: some View {
        Text(text)
            .font(.footnote)
            .foregroundStyle(Color.textMuted)
            .frame(maxWidth: .infinity)
            .multilineTextAlignment(.center)
    }
}

/// Prominent sheet button. A disabled one (an ad button while no ad is ready) falls back to the bordered
/// look so its label stays readable instead of black on a dimmed fill.
private struct SheetButtonStyle: ViewModifier {
    let tint: Color
    @Environment(\.isEnabled) private var isEnabled

    func body(content: Content) -> some View {
        if isEnabled {
            content
                .buttonStyle(.borderedProminent)
                .tint(tint)
                .foregroundStyle(Color.onNeon)
        } else {
            content
                .buttonStyle(.bordered)
                .tint(.textSecondary)
        }
    }
}

private extension View {
    func sheetButton(_ tint: Color) -> some View {
        self
            .frame(maxWidth: .infinity, minHeight: 34)
            .controlSize(.large)
            .modifier(SheetButtonStyle(tint: tint))
    }

    func sheetSecondaryButton() -> some View {
        self
            .frame(maxWidth: .infinity, minHeight: 34)
            .buttonStyle(.bordered)
            .controlSize(.large)
            .tint(.textPrimary)
    }
}

/// Picked before a feed, library or profile puzzle starts. A coloured puzzle offers Colored, a one-colour one Classic (D§2).
struct GameModeSheet: View {
    let colourCount: Int
    let onPlay: (GameMode) -> Void

    @State private var picked: GameMode?
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var modes: [GameMode] { EconomyRules.shared.modesFor(colourCount: Int32(colourCount)) }
    private var selected: GameMode { picked ?? modes[0] }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text(L10n.string("mode_title"))
                    .font(.app(22, .bold))
                    .foregroundStyle(Color.textPrimary)
                    .accessibilityAddTraits(.isHeader)
                ForEach(modes, id: \.self) { mode in
                    modeRow(mode)
                }
                Button { onPlay(selected) } label: { Text(L10n.string("mode_play")).bold() }
                    .sheetButton(.neonCyan)
                    .padding(.top, 4)
                    .accessibilityIdentifier("mode_play")
            }
            .padding(24)
            .frame(maxWidth: 560, alignment: .leading)
            .frame(maxWidth: .infinity)
        }
        .scrollBounceBehavior(.basedOnSize)
        // At accessibility text sizes the modes and Play don't fit half a screen: open full height.
        .presentationDetents(dynamicTypeSize.isAccessibilitySize ? [.large] : [.medium, .large])
        .presentationDragIndicator(.visible)
    }

    private func modeRow(_ mode: GameMode) -> some View {
        let (name, detail, color): (String, String, Color) = switch mode {
        case .classic: ("mode_classic", "mode_classic_desc", .neonCyan)
        case .hardcore: ("mode_hardcore", "mode_hardcore_desc", .dangerRed)
        case .colored: ("mode_colored", "mode_colored_desc", .purpleAccent)
        }
        let isSelected = mode == selected
        return Button { picked = mode } label: {
            VStack(alignment: .leading, spacing: 2) {
                Text(L10n.string(name))
                    .font(.headline)
                    .foregroundStyle(isSelected ? color : Color.textPrimary)
                Text(L10n.string(detail))
                    .font(.subheadline)
                    .foregroundStyle(Color.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(isSelected ? color.opacity(0.12) : Color.surfaceVariantDark, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(isSelected ? color : Color.borderDark, lineWidth: isSelected ? 2 : 1))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? [.isSelected] : [])
    }
}

/// Under an ad button: "confirming your reward" while the ad runs, the ad's error after it, or that no
/// ad is ready. VoiceOver hears the first two through the screen's announcements.
private struct AdStatusNote: View {
    let adsAvailable: Bool
    let isAdRunning: Bool
    let errorText: String?

    var body: some View {
        if let errorText, !isAdRunning {
            Text(errorText)
                .font(.footnote)
                .foregroundStyle(Color.textPrimary)
                .frame(maxWidth: .infinity)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
        } else if isAdRunning {
            SheetNote(text: L10n.string("ad_verifying"))
        } else if !adsAvailable {
            SheetNote(text: L10n.string("error_ad_not_ready"))
        }
    }
}

/// A prominent button that shows a spinner while its work runs.
private struct BusyLabel: View {
    let title: String
    let isBusy: Bool

    var body: some View {
        if isBusy { ProgressView() } else { Text(title).bold() }
    }
}

/// Hearts reached 0, inside a `GameDialogCard`. Free players revive with a rewarded ad; Pro revives free
/// once. Giving up costs a free player 1 crystal online.
struct ReviveCard: View {
    let needsAd: Bool
    let isBusy: Bool
    let showsCrystalCost: Bool
    let adsAvailable: Bool
    let isAdRunning: Bool
    let errorText: String?
    let onRevive: () -> Void
    let onGiveUp: () -> Void

    var body: some View {
        VStack(spacing: 10) {
            Image(systemName: "bolt.heart.fill")
                .font(.system(size: 40, weight: .semibold))
                .foregroundStyle(Color.dangerRed)
                .accessibilityHidden(true)
            Text(L10n.string("revive_title"))
                .font(.app(26, .bold))
                .foregroundStyle(Color.textPrimary)
                .accessibilityAddTraits(.isHeader)
            Text(L10n.string("revive_body"))
                .font(.app(16))
                .foregroundStyle(Color.textSecondary)
                .multilineTextAlignment(.center)
                .padding(.bottom, 10)
            Group {
                if isBusy {
                    ProgressView().frame(maxWidth: .infinity, minHeight: 50)
                } else {
                    GameDialogButton(
                        title: L10n.string(needsAd ? "revive_watch_ad" : "revive_pro_free"),
                        icon: needsAd ? "play.rectangle.fill" : "heart.fill", tint: needsAd ? .neonCyan : .gameGold, action: onRevive
                    )
                    .disabled(needsAd && !adsAvailable)
                    .opacity(needsAd && !adsAvailable ? 0.45 : 1)
                }
            }
            if needsAd { AdStatusNote(adsAvailable: adsAvailable, isAdRunning: isAdRunning, errorText: errorText) }
            GameDialogButton(title: L10n.string("revive_give_up"), action: onGiveUp)
                .disabled(isBusy)
            if showsCrystalCost { SheetNote(text: L10n.string("revive_give_up_cost")) }
        }
    }
}

/// A free player at 0 crystals tried to start an online puzzle. A rewarded ad adds a crystal and the
/// game then starts by itself.
struct NoCrystalsSheet: View {
    let secondsLeft: Int64?
    let adsAvailable: Bool
    let isAdRunning: Bool
    let errorText: String?
    let onWatchAd: () -> Void
    let onGoPro: () -> Void
    let onPlayRandom: () -> Void

    var body: some View {
        EconomySheetContent(title: L10n.string("crystals_empty_title"), message: L10n.string("crystals_empty_body")) {
            if let secondsLeft {
                Label {
                    Text(L10n.format("crystals_next_in", Countdown.clock(secondsLeft)))
                        .font(.app(20, .bold))
                        .monospacedDigit()
                } icon: {
                    Image(systemName: "diamond.fill").foregroundStyle(Color.neonCyan)
                }
                .foregroundStyle(Color.textPrimary)
                .frame(maxWidth: .infinity)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(L10n.format("crystals_next_in", Countdown.speech(secondsLeft)))
            }
            Button(action: onWatchAd) { BusyLabel(title: L10n.string("crystals_watch_ad"), isBusy: isAdRunning) }
                .sheetButton(.neonCyan)
                .disabled(!adsAvailable || isAdRunning)
            AdStatusNote(adsAvailable: adsAvailable, isAdRunning: isAdRunning, errorText: errorText)
            if Shop.isOpen {
                Button(action: onGoPro) { Text(L10n.string("crystals_go_pro")).bold() }
                    .sheetButton(.gameGold)
            }
            Button(action: onPlayRandom) { Text(L10n.string("crystals_play_random")).bold() }
                .sheetSecondaryButton()
        }
    }
}

/// No hints left (free player, online game): a rewarded ad for 1 hint, hint packs from the store, Pro.
struct OutOfHintsSheet: View {
    let adsAvailable: Bool
    let isAdRunning: Bool
    let errorText: String?
    let hintPacks: [Shared.StoreProduct]
    let isPurchasing: Bool
    let onWatchAd: () -> Void
    let onBuyPack: (String) -> Void
    let onGoPro: () -> Void

    var body: some View {
        EconomySheetContent(title: L10n.string("hints_empty_title"), message: L10n.string("hints_empty_body")) {
            Button(action: onWatchAd) { BusyLabel(title: L10n.string("hints_watch_ad"), isBusy: isAdRunning) }
                .sheetButton(.neonCyan)
                .disabled(!adsAvailable || isAdRunning)
            AdStatusNote(adsAvailable: adsAvailable, isAdRunning: isAdRunning, errorText: errorText)
            if Shop.isOpen, !hintPacks.isEmpty {
                Text(L10n.string("hints_packs"))
                    .font(.headline)
                    .foregroundStyle(Color.textPrimary)
                    .accessibilityAddTraits(.isHeader)
                    .padding(.top, 4)
                ForEach(hintPacks, id: \.id) { pack in
                    let count = Int(pack.kind?.hints ?? 0)
                    Button { onBuyPack(pack.id) } label: {
                        Text(L10n.format("hints_pack_button", L10n.format("hints_pack_name", count), pack.priceText)).bold()
                    }
                    .sheetSecondaryButton()
                    .disabled(isPurchasing)
                }
            }
            if Shop.isOpen {
                Button(action: onGoPro) { Text(L10n.string("hints_go_pro")).bold() }
                    .sheetButton(.gameGold)
            }
        }
    }
}

/// Random generator options: Classic / Hardcore (its boards have one colour, so no Colored) and sizes
/// up to 15×15, 30×30 for Pro (D§2, D§4).
struct RandomPuzzleSheet: View {
    let isPro: Bool
    let onStart: (_ size: Int, _ mode: GameMode) -> Void

    @State private var mode: GameMode = .classic
    @State private var size = 10

    private var sizes: [Int] { [5, 6, 8, 10, 12, 15] + (isPro ? [20, 25, 30] : []) }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker(L10n.string("random_game_mode"), selection: $mode) {
                        Text(L10n.string("mode_classic")).tag(GameMode.classic)
                        Text(L10n.string("mode_hardcore")).tag(GameMode.hardcore)
                    }
                    .pickerStyle(.inline)
                    .labelsHidden()
                } header: {
                    Text(L10n.string("random_game_mode"))
                } footer: {
                    Text(L10n.string(mode == .hardcore ? "mode_hardcore_desc" : "mode_classic_desc"))
                }
                Section {
                    Picker(L10n.string("random_grid_size"), selection: $size) {
                        ForEach(sizes, id: \.self) { Text("\($0)×\($0)").tag($0) }
                    }
                }
            }
            .navigationTitle(L10n.string("random_title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.string("mode_play")) { onStart(size, mode) }
                        .bold()
                }
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
    }
}
