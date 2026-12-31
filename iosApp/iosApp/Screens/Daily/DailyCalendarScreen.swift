import Shared
import SwiftUI

/// Daily Journey: a month calendar with the picture of every solved day (D§7).
struct DailyCalendarScreen: View {
    let onNavigateToGame: (String) -> Void
    let onNavigateToPremium: () -> Void

    var body: some View {
        DailyCalendarContent(showsTitle: false, onNavigateToGame: onNavigateToGame, onNavigateToPremium: onNavigateToPremium)
            .background { ScreenBackground { EmptyView() } }
            .navigationTitle(L10n.string("library_dailies"))
            .toolbarTitleDisplayMode(.inline)
    }
}

/// The calendar itself; also the content pane of a wide Collection, which has no title of its own.
struct DailyCalendarContent: View {
    let showsTitle: Bool
    let onNavigateToGame: (String) -> Void
    let onNavigateToPremium: () -> Void

    @StateObject private var model = ObservedViewModel({ $0.dailyCalendarViewModel() }, state: \.uiState)
    @Environment(\.scenePhase) private var scenePhase
    @State private var openDay: OpenDay?

    private struct OpenDay: Identifiable { let id: String }

    var body: some View {
        let state = model.state
        ScrollView {
            VStack(spacing: 14) {
                if showsTitle {
                    Text(L10n.string("library_dailies"))
                        .font(.app(22, .bold))
                        .foregroundStyle(Color.textPrimary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .accessibilityAddTraits(.isHeader)
                }
                yearChips(state)
                DashboardCard(borderColor: .borderDark, cornerRadius: 22) {
                    VStack(spacing: 6) {
                        header(state)
                        if let error = state.error {
                            ErrorState(code: error, isCompact: true, onRetry: { send(DailyCalendarUiEventRefresh.shared) })
                        } else {
                            MonthGrid(state: state, onTap: tap)
                        }
                    }
                    .padding(.horizontal, 8)
                    .padding(.vertical, 12)
                    .contentShape(Rectangle())
                    // A swipe left or right turns the page, like the arrows.
                    .simultaneousGesture(DragGesture(minimumDistance: 30).onEnded { drag in
                        guard abs(drag.translation.width) > abs(drag.translation.height) * 1.5 else { return }
                        if drag.translation.width > 48 { send(DailyCalendarUiEventPreviousMonth.shared) }
                        if drag.translation.width < -48 { send(DailyCalendarUiEventNextMonth.shared) }
                    })
                }
                OfflineSaveButton(
                    state: state.offline, text: L10n.string("offline_save_dailies"),
                    doneText: L10n.format("offline_saved_dailies", Int(state.offline.saved))
                ) { send(DailyCalendarUiEventSaveOffline.shared) }
                if !state.isPro {
                    Text(L10n.string(Shop.isOpen ? "calendar_pro_note" : "calendar_free_note"))
                        .font(.footnote)
                        .foregroundStyle(Color.textMuted)
                        .multilineTextAlignment(.center)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
            .frame(maxWidth: 548)
            .frame(maxWidth: .infinity)
        }
        .refreshable { try? await model.viewModel.reloadAll() }
        .noticeToast(state.offlineError?.message()) { send(DailyCalendarUiEventOfflineErrorShown.shared) }
        // Back from a game: a day may be solved now.
        .onAppear { send(DailyCalendarUiEventRefresh.shared) }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { send(DailyCalendarUiEventRefresh.shared) }
        }
        .sheet(item: $openDay) { day in
            SolvedDaySheet(state: state, date: day.id) {
                openDay = nil
                onNavigateToGame(state.gameIdOf(date: day.id))
            }
        }
    }

    private func send(_ event: DailyCalendarUiEvent) { model.viewModel.onEvent(event: event) }

    private func tap(_ date: String) {
        switch model.state.actionOf(date: date) {
        case .play: onNavigateToGame(model.state.gameIdOf(date: date))
        case .showPicture: openDay = OpenDay(id: date)
        case .goPro: onNavigateToPremium()
        case .none: break
        }
    }

    private func yearChips(_ state: DailyCalendarUiState) -> some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(state.years.map { Int(truncating: $0) }, id: \.self) { year in
                    let selected = year == Int(state.year)
                    let shape = RoundedRectangle(cornerRadius: 12, style: .continuous)
                    Button { send(DailyCalendarUiEventSelectYear(year: Int32(year))) } label: {
                        Text(verbatim: "\(year)")
                            .font(.app(15, .bold))
                            .foregroundStyle(selected ? Color.onNeon : Color.textPrimary)
                            .padding(.horizontal, 18)
                            .frame(minHeight: 44)
                            .background(selected ? Color.neonCyan : Color.surfaceDark, in: shape)
                            .overlay(shape.stroke(selected ? Color.neonCyan : Color.borderDark, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(selected ? .isSelected : [])
                }
            }
            .padding(1)
        }
    }

    private func header(_ state: DailyCalendarUiState) -> some View {
        HStack {
            Button { send(DailyCalendarUiEventPreviousMonth.shared) } label: {
                Image(systemName: "chevron.left").frame(width: 44, height: 44)
            }
            .disabled(!state.canGoBack)
            .accessibilityLabel(L10n.string("calendar_previous_month"))
            VStack(spacing: 2) {
                Text(CalendarDays.date(LocalDates.shared.of(year: state.year, month: state.month, day: 1)).formatted(.dateTime.month(.wide).year().locale(L10n.locale)))
                    .font(.app(20, .bold))
                    .foregroundStyle(Color.textPrimary)
                Text(state.isLoading ? " " : L10n.format("calendar_solved", Int(state.solvedCount), Int(state.dayCount)))
                    .font(.footnote)
                    .foregroundStyle(Color.textSecondary)
            }
            .frame(maxWidth: .infinity)
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isHeader)
            Button { send(DailyCalendarUiEventNextMonth.shared) } label: {
                Image(systemName: "chevron.right").frame(width: 44, height: 44)
            }
            .disabled(!state.canGoForward)
            .accessibilityLabel(L10n.string("calendar_next_month"))
        }
        .tint(.textPrimary)
    }
}

private enum CalendarDays {
    static func date(_ day: String) -> Date { formatter.date(from: day) ?? Date() }

    private static let formatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return formatter
    }()
}

private extension Calendar {
    func shortWeekdayNames(in locale: Locale) -> [String] {
        var calendar = self
        calendar.locale = locale
        return calendar.shortStandaloneWeekdaySymbols
    }
}

private struct MonthGrid: View {
    let state: DailyCalendarUiState
    let onTap: (String) -> Void

    var body: some View {
        // The week starts where the phone starts it; the names are in the app's language.
        let calendar = Calendar.current
        // Foundation: 1 = Sunday; shared code: 1 = Monday.
        let weeks = state.weeks(firstDayOfWeek: Int32((calendar.firstWeekday + 5) % 7 + 1)).map { $0.map { $0 as? String } }
        let names = calendar.shortWeekdayNames(in: L10n.locale)
        VStack(spacing: 4) {
            HStack(spacing: 4) {
                ForEach(0..<7, id: \.self) { index in
                    Text(names[(calendar.firstWeekday - 1 + index) % 7])
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(Color.textMuted)
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                        .frame(maxWidth: .infinity)
                }
            }
            .accessibilityHidden(true)
            ForEach(weeks.indices, id: \.self) { row in
                HStack(spacing: 4) {
                    ForEach(0..<7, id: \.self) { column in
                        if let date = weeks[row][column] {
                            DayCell(state: state, date: date) { onTap(date) }
                        } else {
                            Color.clear.aspectRatio(1, contentMode: .fit)
                        }
                    }
                }
            }
        }
    }
}

/// Solved: the picture with the day's number on the corner. Today: filled. Missed: dimmed. To come: number only.
private struct DayCell: View {
    let state: DailyCalendarUiState
    let date: String
    let action: () -> Void

    private var isToday: Bool { state.isToday(date: date) }
    private var tapAction: DailyDayAction { state.actionOf(date: date) }
    /// Nothing to open: no puzzle, or an old day while the shop is closed.
    private var isInert: Bool { tapAction == .none || (tapAction == .goPro && !Shop.isOpen) }
    private var number: String { String(Int(date.suffix(2)) ?? 0) }

    private var label: String {
        let full = CalendarDays.date(date).formatted(.dateTime.weekday(.wide).day().month(.wide).locale(L10n.locale))
        if state.statusOf(date: date) == .solved { return L10n.format("playground_day_solved_a11y", full) }
        if isToday { return L10n.string("playground_today_puzzle_a11y") }
        switch tapAction {
        case .goPro where !Shop.isOpen: return L10n.format("playground_day_closed_a11y", full)
        case .goPro: return L10n.format("playground_day_pro_a11y", L10n.format("playground_day_missed_a11y", full))
        case .play: return L10n.format("playground_day_missed_a11y", full)
        default: return L10n.format("calendar_no_daily_a11y", full)
        }
    }

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: 10, style: .continuous)
        Button(action: action) {
            Color.clear
                .aspectRatio(1, contentMode: .fit)
                .overlay {
                    if let art = state.artOf(date: date) {
                        FramedPicture(art: art, cornerRadius: 10)
                            .overlay(alignment: .topLeading) {
                                Text(number)
                                    .font(.system(size: 9, weight: .bold))
                                    .foregroundStyle(Color.onNeon)
                                    .padding(.horizontal, 4)
                                    .background(Color.neonCyan, in: UnevenRoundedRectangle(bottomTrailingRadius: 6))
                            }
                            .clipShape(shape)
                            .overlay(shape.strokeBorder(Color.neonCyan.opacity(isToday ? 1 : 0.6), lineWidth: 1.5))
                    } else {
                        Text(number)
                            .font(.app(15, .bold))
                            .foregroundStyle(isToday ? Color.onNeon : Color.textMuted.opacity(isInert ? 0.5 : 1))
                            .minimumScaleFactor(0.5)
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                            .background(isToday ? Color.neonCyan : isInert ? Color.clear : Color.surfaceVariantDark, in: shape)
                    }
                }
                .overlay(alignment: .bottomTrailing) {
                    if state.isSaved(date: date) {
                        Image(systemName: "arrow.down.circle.fill")
                            .font(.system(size: 9))
                            .foregroundStyle(isToday ? Color.onNeon : Color.neonCyan)
                            .padding(3)
                    }
                }
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(isInert)
        .accessibilityLabel(state.isSaved(date: date) ? label + ", " + L10n.string("offline_saved_a11y") : label)
    }
}

/// A solved day's picture, larger, with its name.
private struct SolvedDaySheet: View {
    let state: DailyCalendarUiState
    let date: String
    let onPlayAgain: () -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(spacing: 18) {
            Text(state.titleOf(date: date).text)
                .font(.app(19, .bold))
                .foregroundStyle(Color.textPrimary)
                .multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)
            if let art = state.artOf(date: date) {
                FramedPicture(art: art, cornerRadius: 16).frame(width: 220, height: 220)
            }
            HStack(spacing: 28) {
                if state.canPlay(date: date) {
                    Button(L10n.string("win_play_again"), action: onPlayAgain).tint(.textSecondary)
                }
                Button(L10n.string("common_close")) { dismiss() }.fontWeight(.semibold).tint(.neonCyan)
            }
            .frame(minHeight: 44)
        }
        .padding(24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .presentationDetents([.height(400), .large])
        .presentationBackground(Color.surfaceDark)
    }
}
