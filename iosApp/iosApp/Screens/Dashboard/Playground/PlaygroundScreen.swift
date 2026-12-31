import Shared
import SwiftUI

struct PlaygroundScreen: View {
    let onNavigateToGame: (String) -> Void
    let onNavigateToPremium: () -> Void
    let onNavigateToSettings: () -> Void
    let onNavigateToTutorial: () -> Void
    let onNavigateToCampaignMap: () -> Void
    let onNavigateToDailyCalendar: () -> Void
    var onNavigateToLeaderboard: () -> Void = {}

    @StateObject private var model = ObservedViewModel({ $0.playgroundViewModel() }, state: \.uiState)
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        PlaygroundContent(
            state: model.state,
            onNavigateToGame: onNavigateToGame,
            onNavigateToPremium: onNavigateToPremium,
            onNavigateToSettings: onNavigateToSettings,
            onNavigateToTutorial: onNavigateToTutorial,
            onNavigateToCampaignMap: onNavigateToCampaignMap,
            onNavigateToDailyCalendar: onNavigateToDailyCalendar,
            onNavigateToLeaderboard: onNavigateToLeaderboard,
            onReload: { [viewModel = model.viewModel] in try? await viewModel.reloadAll() }
        )
        // Back from a game (or the app): the daily strip and the wallet may have changed.
        .onAppear { model.viewModel.onEvent(event: PlaygroundUiEventRefresh.shared) }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { model.viewModel.onEvent(event: PlaygroundUiEventRefresh.shared) }
        }
    }
}

/// Same content as the Android home (wallet, daily, campaign level + draft, random generator),
/// in the same structure, with native controls.
private struct PlaygroundContent: View {
    let state: PlaygroundUiState
    let onNavigateToGame: (String) -> Void
    let onNavigateToPremium: () -> Void
    let onNavigateToSettings: () -> Void
    let onNavigateToTutorial: () -> Void
    let onNavigateToCampaignMap: () -> Void
    let onNavigateToDailyCalendar: () -> Void
    var onNavigateToLeaderboard: () -> Void = {}
    var onReload: () async -> Void = {}

    /// Scroll view height between the navigation bar and the tab bar.
    @State private var visibleHeight: CGFloat = 0
    @State private var isRandomSheetPresented = false
    @Environment(\.gameLauncher) private var gameLauncher

    private func resumeDraft() {
        if let id = state.draftGameId { gameLauncher.resume(id, mode: GameMode.companion.fromApi(value: state.draftMode)) }
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                WalletStrip(
                    stars: Int(state.stars),
                    hasWallet: state.hasWallet,
                    crystals: Int(state.crystals),
                    crystalCap: Int(state.crystalCap),
                    unlimitedCrystals: state.unlimitedCrystals,
                    hints: state.unlimitedHints ? nil : Int(state.hints),
                    refillSecondsLeft: state.crystalRefillSecondsLeft?.int64Value,
                    onOpenLeaderboard: onNavigateToLeaderboard
                )
                DailyCard(
                    date: state.today,
                    isSolved: state.isDailySolved,
                    isLoading: state.isDailyLoading,
                    statusOf: { state.dailyStatusOf(date: $0) },
                    canPlay: { state.canPlayDaily(date: $0) },
                    streakCount: Int(state.streakCount),
                    streakFreezes: Int(state.streakFreezes),
                    streakFreezeCap: Int(state.streakFreezeCap),
                    onOpenCalendar: onNavigateToDailyCalendar,
                    onPlayToday: { onNavigateToGame("daily-today") },
                    // Past days are the Pro archive (D§7): everyone else gets the paywall, or the calendar while the shop is closed.
                    onPlayPast: { date in
                        if state.canPlayDaily(date: date) {
                            onNavigateToGame("daily-\(date)")
                        } else if Shop.isOpen {
                            onNavigateToPremium()
                        } else {
                            onNavigateToDailyCalendar()
                        }
                    }
                )
                // On a tall screen the level card and the random row sit at the bottom.
                Spacer(minLength: 0)
                LevelProgressCard(
                    currentLevel: state.currentLevelNumber.map { Int(truncating: $0) },
                    isCampaignFinished: state.isCampaignFinished,
                    isDraftOfCurrentLevel: state.isDraftOfCurrentLevel,
                    hasDraft: state.hasDraft,
                    draftSize: DisplayText.boardSize(state.draftSize),
                    draftProgress: Int(state.draftProgress),
                    // The draft continues in its own mode, from the resume row or the level card's "Continue".
                    onContinue: {
                        if state.isDraftOfCurrentLevel { resumeDraft() } else if let id = state.currentLevelId { onNavigateToGame(id) }
                    },
                    onResumeDraft: resumeDraft,
                    onOpenMap: onNavigateToCampaignMap
                )
                RandomPuzzleRow(action: { isRandomSheetPresented = true })
            }
            .padding(.horizontal, 18)
            .padding(.top, 4)
            .padding(.bottom, 16)
            .frame(maxWidth: 640)
            .frame(maxWidth: .infinity, minHeight: visibleHeight)
        }
        .refreshable { await onReload() }
        .onScrollGeometryChange(for: CGFloat.self) { geometry in
            geometry.containerSize.height
        } action: { _, height in
            visibleHeight = height
        }
        .background { ScreenBackground { EmptyView() } }
        .sheet(isPresented: $isRandomSheetPresented) {
            RandomPuzzleSheet(isPro: state.isPro) { size, mode in
                isRandomSheetPresented = false
                gameLauncher.start("random-\(size)", mode: mode)
            }
        }
        // The title still names the page for VoiceOver and the back-button menu; the wordmark replaces it on screen.
        .navigationTitle(L10n.string("tab_playground"))
        .toolbarTitleDisplayMode(.inline)
        .toolbar(removing: .title)
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                HStack(spacing: 8) {
                    AppLogo().frame(width: 32, height: 32)
                    BrandName(size: 24)
                }
                .fixedSize()
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("Nonocraft")
                .accessibilityAddTraits(.isHeader)
            }
            .appGlassBackgroundHidden()
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button(L10n.string("playground_how_to_play"), systemImage: "questionmark.circle", action: onNavigateToTutorial)
                Button(L10n.string("common_settings"), systemImage: "gearshape", action: onNavigateToSettings)
            }
        }
    }
}

// MARK: - Wallet

/// Ranking stars and the crystal fail pool (D§7) on one slim row; the timer ticks in the view model.
private struct WalletStrip: View {
    let stars: Int
    /// Guests and signed-out players have no wallet (they only play offline): no crystal counter.
    let hasWallet: Bool
    let crystals: Int
    let crystalCap: Int
    let unlimitedCrystals: Bool
    /// Nil with Pro: hints are unlimited there and need no counter.
    let hints: Int?
    let refillSecondsLeft: Int64?
    let onOpenLeaderboard: () -> Void

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        DashboardCard(cornerRadius: 18) {
            AdaptiveStack(spacing: 14) {
                // Stars open the leaderboard (D§9); the trophy marks the chip as a button.
                Button(action: onOpenLeaderboard) {
                    HStack(spacing: 6) {
                        Image(systemName: "star.fill")
                            .foregroundStyle(Color.gameGold)
                        Text("\(stars)")
                            .font(.app(17, .bold))
                            .foregroundStyle(Color.textPrimary)
                            .contentTransition(.numericText())
                        Image(systemName: "trophy.fill")
                            .imageScale(.small)
                            .foregroundStyle(Color.gameGold.opacity(0.8))
                    }
                    .frame(minHeight: 44)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(L10n.format("playground_stars_a11y", stars) + ", " + L10n.string("leaderboard_title"))
                .accessibilityAddTraits(.isButton)

                if hasWallet {
                    if !dynamicTypeSize.isAccessibilitySize {
                        Rectangle()
                            .fill(Color.borderDark)
                            .frame(width: 1, height: 22)
                    }

                    HStack(spacing: 8) {
                        Image(systemName: "diamond.fill")
                            .foregroundStyle(Color.neonCyan)
                        Text(unlimitedCrystals ? "∞" : "\(crystals)/\(crystalCap)")
                            .font(.app(17, .bold))
                            .foregroundStyle(Color.textPrimary)
                            .contentTransition(.numericText())
                            .fixedSize()
                        // The dots give way first when the row is full.
                        if !dynamicTypeSize.isAccessibilitySize && !unlimitedCrystals {
                            ViewThatFits(in: .horizontal) { crystalDots; Color.clear.frame(width: 0, height: 0) }
                        }
                    }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(unlimitedCrystals ? L10n.string("crystals_unlimited_a11y") : L10n.format("playground_crystals_a11y", crystals, crystalCap))
                }

                if hasWallet, let hints {
                    HStack(spacing: 6) {
                        Image(systemName: "lightbulb.fill").foregroundStyle(Color.purpleAccent)
                        Text("\(hints)")
                            .font(.app(17, .bold))
                            .foregroundStyle(Color.textPrimary)
                            .contentTransition(.numericText())
                    }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(L10n.format("playground_hints_a11y", hints))
                }

                Spacer(minLength: 0)

                if hasWallet, !unlimitedCrystals, crystals < crystalCap, let refillSecondsLeft {
                    Label(Countdown.clock(refillSecondsLeft), systemImage: "timer")
                        .labelStyle(.titleAndIcon)
                        .font(.footnote.weight(.semibold).monospacedDigit())
                        .foregroundStyle(crystals == 0 ? Color.dangerRed : Color.textSecondary)
                        .fixedSize()
                        .accessibilityLabel(L10n.format("crystals_next_in", Countdown.speech(refillSecondsLeft)))
                }
            }
            .font(.subheadline.weight(.bold))
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
        }
    }

    private var crystalDots: some View {
        HStack(spacing: 3) {
            ForEach(0..<crystalCap, id: \.self) { index in
                Capsule()
                    .fill(index < crystals ? Color.neonCyan : Color.surfaceVariantDark)
                    .frame(width: 10, height: 5)
            }
        }
    }
}

// MARK: - Daily

private struct DailyCard: View {
    /// Today's local date, `yyyy-MM-dd`; the shared state moves it on at midnight.
    let date: String
    let isSolved: Bool
    let isLoading: Bool
    let statusOf: (String) -> DailyDayStatus
    let canPlay: (String) -> Bool
    let streakCount: Int
    let streakFreezes: Int
    let streakFreezeCap: Int
    let onOpenCalendar: () -> Void
    let onPlayToday: () -> Void
    let onPlayPast: (String) -> Void

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @ScaledMetric(relativeTo: .subheadline) private var dayCircle: CGFloat = 36

    private struct Day: Identifiable {
        let id: String  // yyyy-MM-dd, the daily puzzle key
        let weekday: String
        let number: String
        /// "Monday, 17 November" in the app language, for VoiceOver.
        let fullDate: String
        let isToday: Bool
    }

    private var today: Date { Self.keyFormatter.date(from: date) ?? Date() }

    /// This week as a calendar row: the six days before today, then today.
    private var week: [Day] {
        (0...6).reversed().compactMap { daysAgo in
            Calendar.current.date(byAdding: .day, value: -daysAgo, to: today).map {
                Day(
                    id: Self.keyFormatter.string(from: $0),
                    weekday: daysAgo == 0 ? L10n.string("playground_today") : $0.formatted(.dateTime.weekday(.abbreviated).locale(L10n.locale)),
                    number: $0.formatted(.dateTime.day().locale(L10n.locale)),
                    fullDate: $0.formatted(.dateTime.weekday(.wide).day().month(.wide).locale(L10n.locale)),
                    isToday: daysAgo == 0
                )
            }
        }
    }

    /// The daily puzzle key; fixed format, independent of the app language.
    private static let keyFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter
    }()

    var body: some View {
        DashboardCard(borderColor: isSolved ? .borderDark : .neonCyan.opacity(0.35), cornerRadius: 22) {
            VStack(alignment: .leading, spacing: 16) {
                AdaptiveStack(spacing: 14) {
                    Image(systemName: "calendar")
                        .font(.system(size: 20, weight: .semibold))
                        .foregroundStyle(isSolved ? Color.textMuted : Color.neonCyan)
                        .frame(width: 46, height: 46)
                        .background(
                            isSolved ? Color.surfaceVariantDark : Color.neonCyan.opacity(0.13),
                            in: RoundedRectangle(cornerRadius: 12, style: .continuous)
                        )
                        .accessibilityHidden(true)

                    VStack(alignment: .leading, spacing: 2) {
                        Text(L10n.string("playground_daily_title"))
                            .font(.app(11, .medium))
                            .kerning(1)
                            .foregroundStyle(isSolved ? Color.textMuted : Color.neonCyan)
                        HStack(spacing: 6) {
                            Text(today.formatted(.dateTime.day().month(.wide).locale(L10n.locale)))
                                .font(.app(22, .bold))
                                .foregroundStyle(Color.textPrimary)
                            Image(systemName: "chevron.right")
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundStyle(Color.textSecondary)
                                .accessibilityHidden(true)
                        }
                    }
                    .accessibilityElement(children: .combine)
                    .accessibilityAddTraits([.isHeader, .isButton])
                    .accessibilityHint(L10n.string("calendar_open"))
                    .accessibilityAction { onOpenCalendar() }

                    Spacer(minLength: 0)

                    if isSolved {
                        Label(L10n.string("playground_solved"), systemImage: "checkmark.seal.fill")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(Color.neonCyan)
                    } else if !isLoading {
                        CompactPlayButton(title: L10n.string("common_play"), action: onPlayToday)
                    }
                }

                if streakCount > 0 || streakFreezes > 0 { streakRow }

                weekRow
            }
            .padding(18)
            // The whole card opens the calendar; Play and the days keep their own taps.
            .contentShape(Rectangle())
            .onTapGesture(perform: onOpenCalendar)
        }
    }

    /// Streak and the freezes that cover a missed day automatically (D§7).
    private var streakRow: some View {
        HStack(spacing: 14) {
            HStack(spacing: 4) {
                Image(systemName: "flame.fill").foregroundStyle(Color.gameGold)
                Text(L10n.format("playground_streak", streakCount)).foregroundStyle(Color.textPrimary)
            }
            .font(.footnote.weight(.semibold))
            if streakFreezeCap > 0 {
                HStack(spacing: 4) {
                    Image(systemName: "snowflake").foregroundStyle(Color.neonCyan)
                    Text(L10n.format("playground_freezes", streakFreezes, streakFreezeCap)).foregroundStyle(Color.textSecondary)
                }
                .font(.footnote)
            }
        }
        .accessibilityElement(children: .combine)
    }

    /// Seven equal columns; at accessibility sizes the days keep their size and the row scrolls sideways.
    @ViewBuilder
    private var weekRow: some View {
        if dynamicTypeSize.isAccessibilitySize {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) { days }
            }
            .scrollClipDisabled()
            .defaultScrollAnchor(.trailing)
        } else {
            HStack(spacing: 0) { days }
        }
    }

    private func accessibilityLabel(_ day: Day, solved: Bool, missed: Bool) -> String {
        if day.isToday {
            let today = L10n.string("playground_today_puzzle_a11y")
            return solved ? L10n.format("playground_day_solved_a11y", today) : today
        }
        let base = solved ? L10n.format("playground_day_solved_a11y", day.fullDate)
            : missed ? L10n.format("playground_day_missed_a11y", day.fullDate)
            : L10n.format("playground_day_puzzle_a11y", day.fullDate)
        return solved || canPlay(day.id) ? base : L10n.format(Shop.isOpen ? "playground_day_pro_a11y" : "playground_day_closed_a11y", Shop.isOpen ? base : day.fullDate)
    }

    private var days: some View {
        ForEach(week) { day in
            let status = statusOf(day.id)
            let solved = status == .solved
            let missed = status == .missed
            Button {
                day.isToday ? onPlayToday() : onPlayPast(day.id)
            } label: {
                VStack(spacing: 6) {
                    Text(day.weekday)
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(day.isToday ? Color.neonCyan : Color.textMuted)
                        .lineLimit(1)
                        .fixedSize()
                    // Today: filled cyan. Solved: cyan ring. Missed: just dimmed.
                    Text(day.number)
                        .font(.app(15, .bold))
                        .foregroundStyle(day.isToday ? Color.onNeon : solved ? Color.neonCyan : missed ? Color.textMuted : Color.textPrimary)
                        .frame(width: dayCircle, height: dayCircle)
                        .background(
                            day.isToday ? Color.neonCyan : solved ? Color.neonCyan.opacity(0.16) : Color.surfaceVariantDark,
                            in: Circle()
                        )
                        .overlay {
                            if !day.isToday && solved { Circle().strokeBorder(Color.neonCyan, lineWidth: 1.5) }
                        }
                }
                .frame(maxWidth: .infinity)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(accessibilityLabel(day, solved: solved, missed: missed))
        }
    }
}

// MARK: - Campaign

private struct LevelProgressCard: View {
    /// Nil while it loads or when offline.
    let currentLevel: Int?
    let isCampaignFinished: Bool
    let isDraftOfCurrentLevel: Bool
    let hasDraft: Bool
    let draftSize: String
    let draftProgress: Int
    let onContinue: () -> Void
    let onResumeDraft: () -> Void
    let onOpenMap: () -> Void

    private var levelLabel: String {
        if isCampaignFinished { return L10n.string("playground_campaign_done") }
        if let currentLevel { return L10n.format("playground_current_level_a11y", currentLevel) }
        return L10n.string("playground_current_level")
    }

    var body: some View {
        DashboardCard(borderColor: .neonCyan.opacity(0.22), cornerRadius: 22) {
            VStack(alignment: .leading, spacing: 0) {
                AdaptiveStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(L10n.string("playground_current_level"))
                            .font(.app(11))
                            .kerning(1)
                            .foregroundStyle(Color.textMuted)
                        Text(currentLevel.map { "\($0)" } ?? "–")
                            .font(.app(36, .bold))
                            .foregroundStyle(Color.neonCyan)
                    }
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(levelLabel)
                    Spacer(minLength: 0)
                    if isCampaignFinished {
                        Text(L10n.string("playground_campaign_done"))
                            .font(.app(14, .bold))
                            .foregroundStyle(Color.textSecondary)
                    } else if currentLevel != nil {
                        CompactPlayButton(title: L10n.string(isDraftOfCurrentLevel ? "common_continue" : "common_start"), action: onContinue)
                    }
                }

                // The chapter map (D§8): every level with its best rating.
                Button(action: onOpenMap) {
                    Label(L10n.string("campaign_open_map"), systemImage: "map.fill")
                        .font(.app(14, .bold))
                        .foregroundStyle(Color.neonCyan)
                        .frame(minHeight: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .padding(.top, 10)

                if hasDraft {
                    Rectangle().fill(Color.borderDark).frame(height: 1)
                        .padding(.vertical, 14)
                    // The unfinished game on this device (S4 restores its board).
                    Button(action: onResumeDraft) {
                        Label {
                            Text(L10n.format("playground_draft", draftSize, draftProgress))
                                .font(.subheadline)
                                .foregroundStyle(Color.textSecondary)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        } icon: {
                            Image(systemName: "pencil")
                                .font(.system(size: 15, weight: .bold))
                                .foregroundStyle(Color.purpleAccent)
                        }
                        .frame(minHeight: 44)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(18)
        }
    }
}

// MARK: - Random

private struct RandomPuzzleRow: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: "shuffle")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(Color.purpleAccent)
                    .frame(width: 44, height: 44)
                    .background(Color.purpleAccent.opacity(0.12), in: RoundedRectangle(cornerRadius: 12, style: .continuous))

                VStack(alignment: .leading, spacing: 2) {
                    Text(L10n.string("playground_random_title"))
                        .font(.app(15, .semibold))
                        .foregroundStyle(Color.textPrimary)
                    Text(L10n.string("playground_random_subtitle"))
                        .font(.footnote)
                        .foregroundStyle(Color.textMuted)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(Color.textMuted)
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 14)
            .background(Color.surfaceDark, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).stroke(Color.borderDark, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }
}

/// Primary action inside a card: prominent glass tinted neon cyan.
private struct CompactPlayButton: View {
    let title: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.app(15, .bold))
                .foregroundStyle(Color.onNeon)
                .padding(.horizontal, 4)
        }
        .buttonStyle(.appGlassProminent)
        .tint(.neonCyan)
    }
}

