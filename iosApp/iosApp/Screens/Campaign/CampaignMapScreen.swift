import Shared
import SwiftUI

/// The campaign chapter map (D§8): 10 chapters of 15 levels, each solved level with its best rating.
/// Same features as Android, native SwiftUI: system navigation bar, chapter chips, a winding level path.
struct CampaignMapScreen: View {
    let onNavigateToGame: (String) -> Void

    @StateObject private var model = ObservedViewModel({ $0.campaignMapViewModel() }, state: \.uiState)
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        CampaignMapContent(state: model.state, onEvent: { model.viewModel.onEvent(event: $0) }, onNavigateToGame: onNavigateToGame, onReload: { [viewModel = model.viewModel] in try? await viewModel.reloadAll() })
            // Back from a level: the progress may have moved on.
            .onAppear { model.viewModel.onEvent(event: CampaignMapUiEventRefresh.shared) }
            .onChange(of: scenePhase) { _, phase in
                if phase == .active { model.viewModel.onEvent(event: CampaignMapUiEventRefresh.shared) }
            }
    }
}

private struct CampaignMapContent: View {
    let state: CampaignMapUiState
    let onEvent: (CampaignMapUiEvent) -> Void
    let onNavigateToGame: (String) -> Void
    let onReload: () async -> Void
    @State private var isLockedMessageShown = false

    var body: some View {
        Group {
            if state.isLoading {
                ProgressView().tint(.neonCyan)
            } else if let error = state.error, state.progress == nil {
                CenteredScrollView { ErrorState(code: error, onRetry: { onEvent(CampaignMapUiEventRefresh.shared) }) }
            } else if let chapter = state.chapter {
                ScrollViewReader { proxy in
                    ScrollView {
                        VStack(spacing: 12) {
                            ChapterChips(state: state, onEvent: onEvent)
                            ChapterHeader(state: state, chapter: chapter, onEvent: onEvent)
                                .padding(.horizontal, 18)
                                .frame(maxWidth: 640)
                            OfflineSaveButton(
                                state: state.offline, text: L10n.string("offline_save_levels"),
                                doneText: L10n.format("offline_saved_levels", Int(state.offline.saved))
                            ) { onEvent(CampaignMapUiEventSaveOffline.shared) }
                            LevelPath(nodes: state.nodes, accent: chapter.accent, artOf: { state.artOf(node: $0) }) { node in
                                if node.state == .locked {
                                    isLockedMessageShown = true
                                } else {
                                    onNavigateToGame(CampaignProgress.companion.puzzleIdOf(level: node.level))
                                }
                            }
                                .frame(maxWidth: 480)
                            if state.isGuest {
                                Text(L10n.string("campaign_guest_note"))
                                    .font(.footnote)
                                    .foregroundStyle(Color.textMuted)
                                    .multilineTextAlignment(.center)
                                    .padding(.horizontal, 24)
                            }
                        }
                        .padding(.bottom, 24)
                        .frame(maxWidth: .infinity)
                    }
                    .refreshable { await onReload() }
                    .onAppear { scrollToCurrent(proxy) }
                    .onChange(of: chapter.number) { _, _ in scrollToCurrent(proxy) }
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { ScreenBackground { EmptyView() } }
        .alert(
            L10n.format("campaign_locked_message", state.progress?.currentLevel?.intValue ?? 1), isPresented: $isLockedMessageShown
        ) {
            Button(L10n.string("common_ok"), role: .cancel) {}
        }
        .noticeToast(state.offline.error?.message()) { onEvent(CampaignMapUiEventOfflineErrorShown.shared) }
        .navigationTitle(L10n.string("campaign_title"))
        .toolbarTitleDisplayMode(.inline)
        .toolbar {
            if state.progress != nil {
                ToolbarItem(placement: .topBarTrailing) {
                    StarCount(stars: Int(state.totalStars), max: Int(state.maxStars))
                }
            }
        }
    }

    /// Keeps a solved level or two above the current one in view.
    private func scrollToCurrent(_ proxy: ScrollViewProxy) {
        guard let index = state.nodes.firstIndex(where: { $0.state == .current }), index > 2 else { return }
        withAnimation { proxy.scrollTo(state.nodes[index - 2].level, anchor: .top) }
    }
}

private struct StarCount: View {
    let stars: Int
    let max: Int

    var body: some View {
        HStack(spacing: 4) {
            Image(systemName: "star.fill").foregroundStyle(Color.gameGold)
            Text("\(stars)/\(max)").font(.app(14, .bold)).foregroundStyle(Color.textPrimary)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(L10n.format("campaign_stars_a11y", stars, max))
    }
}

extension CampaignChapter {
    /// The chapter's own colour in the current theme.
    var accent: Color {
        let theme = theme
        let appTheme = ThemeStore.shared.theme
        return Color(uiColor: UIColor { traits in
            let isDark = ThemePalettes.shared.of(theme: appTheme, systemIsDark: traits.userInterfaceStyle != .light).isDark
            return UIColor(argb: theme.accent(isDark: isDark))
        })
    }

    var themeTitle: String { theme.title(language: L10n.languageCode) }
}

/// One chip per chapter; locked chapters can be looked at but not played.
private struct ChapterChips: View {
    let state: CampaignMapUiState
    let onEvent: (CampaignMapUiEvent) -> Void

    var body: some View {
        // A hundred chapters: the row follows the one on screen.
        ScrollViewReader { proxy in
        ScrollView(.horizontal, showsIndicators: false) {
            LazyHStack(spacing: 8) {
                ForEach(state.chapters, id: \.number) { chapter in
                    let selected = chapter.number == state.chapter?.number
                    Button {
                        onEvent(CampaignMapUiEventSelectChapter(number: chapter.number))
                    } label: {
                        HStack(spacing: 4) {
                            if chapter.isUnlocked {
                                Text(chapter.theme.icon).font(.system(size: 13))
                            } else {
                                Image(systemName: "lock.fill").font(.system(size: 12, weight: .bold))
                            }
                            Text("\(chapter.number)").font(.app(15, .bold))
                        }
                        .foregroundStyle(selected ? Color.backgroundDark : (chapter.isUnlocked ? Color.textPrimary : Color.textMuted))
                        .padding(.horizontal, 14)
                        .frame(minWidth: 44, minHeight: 44)
                        .background(selected ? chapter.accent : Color.surfaceDark, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(selected ? chapter.accent : Color.borderDark, lineWidth: 1))
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(chapterLabel(chapter))
                    .accessibilityAddTraits(selected ? .isSelected : [])
                    .id(chapter.number)
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 4)
        }
        .fixedSize(horizontal: false, vertical: true)
        .onAppear { proxy.scrollTo(state.chapter?.number ?? 1, anchor: .center) }
        .onChange(of: state.chapter?.number) { _, number in
            withAnimation { proxy.scrollTo(number ?? 1, anchor: .center) }
        }
        }
    }

    private func chapterLabel(_ chapter: CampaignChapter) -> String {
        let name = L10n.format("campaign_chapter", Int(chapter.number)) + ", " + chapter.themeTitle
        return chapter.isUnlocked ? name : name + ", " + L10n.string("common_locked")
    }
}

private struct ChapterHeader: View {
    let state: CampaignMapUiState
    let chapter: CampaignChapter
    let onEvent: (CampaignMapUiEvent) -> Void

    private var bonusText: String {
        if !chapter.isUnlocked { return L10n.format("campaign_chapter_locked", Int(chapter.number) - 1) }
        if chapter.isBonusClaimed { return L10n.string("campaign_bonus_claimed") }
        return L10n.format("campaign_bonus", Int(chapter.bonusHints))
    }

    var body: some View {
        DashboardCard(borderColor: chapter.accent.opacity(0.45), cornerRadius: 22) {
            VStack(spacing: 10) {
                HStack {
                    Button { onEvent(CampaignMapUiEventPreviousChapter.shared) } label: {
                        Image(systemName: "chevron.left").frame(width: 44, height: 44)
                    }
                    .disabled(!state.canGoBack)
                    .accessibilityLabel(L10n.string("campaign_previous_chapter"))
                    VStack(spacing: 4) {
                        Text(chapter.theme.icon)
                            .font(.system(size: 28))
                            .frame(height: 34)
                            .accessibilityHidden(true)
                        VStack(spacing: 0) {
                            Text(L10n.format("campaign_chapter", Int(chapter.number)))
                                .font(.app(12, .medium))
                                .foregroundStyle(Color.textSecondary)
                            Text(chapter.themeTitle)
                                .font(.app(24, .bold))
                                .foregroundStyle(chapter.accent)
                                .multilineTextAlignment(.center)
                        }
                        .accessibilityElement(children: .combine)
                        .accessibilityAddTraits(.isHeader)
                        HStack(spacing: 10) {
                            Text(L10n.format("campaign_chapter_progress", Int(chapter.completedCount), Int(chapter.levelCount)))
                                .font(.footnote)
                                .foregroundStyle(Color.textSecondary)
                            StarCount(stars: Int(chapter.stars), max: Int(chapter.maxStars))
                        }
                    }
                    .frame(maxWidth: .infinity)
                    Button { onEvent(CampaignMapUiEventNextChapter.shared) } label: {
                        Image(systemName: "chevron.right").frame(width: 44, height: 44)
                    }
                    .disabled(!state.canGoForward)
                    .accessibilityLabel(L10n.string("campaign_next_chapter"))
                }
                .tint(.textPrimary)
                Label {
                    Text(bonusText).font(.footnote).foregroundStyle(Color.textSecondary)
                } icon: {
                    Image(systemName: chapter.isUnlocked ? "lightbulb.fill" : "lock.fill")
                        .foregroundStyle(chapter.isUnlocked && !chapter.isBonusClaimed ? Color.gameGold : Color.textMuted)
                }
                .multilineTextAlignment(.center)
            }
            .padding(.horizontal, 6)
            .padding(.vertical, 12)
            .background {
                LinearGradient(colors: [chapter.accent.opacity(0.18), .clear], startPoint: .top, endPoint: .bottom)
                    .clipShape(RoundedRectangle(cornerRadius: 22))
            }
        }
    }
}

/// The chapter's levels as a winding neon path, first level at the top.
private struct LevelPath: View {
    let nodes: [LevelNode]
    let accent: Color
    let artOf: (LevelNode) -> Avatar?
    let onTap: (LevelNode) -> Void

    private let rowHeight: CGFloat = 104
    private let nodeSize: CGFloat = 64

    var body: some View {
        GeometryReader { proxy in
            let width = proxy.size.width
            ZStack(alignment: .topLeading) {
                ForEach(0..<max(nodes.count - 1, 0), id: \.self) { i in
                    let lit = nodes[i + 1].state != .locked
                    Path { path in
                        path.move(to: center(i, width))
                        path.addLine(to: center(i + 1, width))
                    }
                    .stroke(lit ? accent.opacity(0.55) : Color.borderDark,
                            style: StrokeStyle(lineWidth: 4, lineCap: .round, dash: lit ? [] : [6, 5]))
                }
                ForEach(Array(nodes.enumerated()), id: \.element.level) { i, node in
                    LevelNodeView(node: node, art: artOf(node), accent: accent, size: nodeSize) { onTap(node) }
                        .position(x: center(i, width).x, y: center(i, width).y + 10)
                        .id(node.level)
                }
            }
        }
        .frame(height: rowHeight * CGFloat(nodes.count) + 24)
    }

    private func center(_ i: Int, _ width: CGFloat) -> CGPoint {
        CGPoint(x: width * (0.5 + 0.27 * sin(Double(i) * .pi / 3.5)), y: rowHeight * CGFloat(i) + rowHeight / 2 + 12)
    }
}

private struct LevelNodeView: View {
    let node: LevelNode
    let art: Avatar?
    let accent: Color
    let size: CGFloat
    let onPlay: () -> Void

    private var label: String {
        let level = Int(node.level)
        switch node.state {
        case .solved: return L10n.format("campaign_level_solved_a11y", level, node.bestRating?.intValue ?? 1)
        case .current: return L10n.format("campaign_level_current_a11y", level)
        case .locked: return L10n.format("campaign_level_locked_a11y", level)
        }
    }

    var body: some View {
        Button(action: onPlay) {
            VStack(spacing: 4) {
                ZStack {
                    if let art {
                        solvedPicture(art)
                    } else {
                        Circle().fill(fill)
                        Circle().stroke(border, lineWidth: 2)
                        if node.state == .locked {
                            Image(systemName: "lock.fill").font(.system(size: 20)).foregroundStyle(Color.textMuted)
                        } else {
                            Text("\(node.level)").font(.app(20, .bold)).foregroundStyle(node.state == .current ? Color.backgroundDark : accent)
                        }
                    }
                }
                .frame(width: size, height: size)
                .padding(node.state == .current ? 4 : 0)
                .overlay {
                    if node.state == .current { Circle().stroke(accent.opacity(0.25), lineWidth: 6) }
                }
                .shadow(color: node.state == .current ? accent.opacity(0.5) : .clear, radius: 10)
                HStack(spacing: 1) {
                    ForEach(0..<3, id: \.self) { i in
                        Image(systemName: "star.fill")
                            .font(.system(size: 11))
                            .foregroundStyle(i < (node.bestRating?.intValue ?? 0) ? Color.gameGold : Color.textMuted.opacity(0.35))
                    }
                }
                .opacity(node.state == .solved ? 1 : 0)
            }
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(label)
        .accessibilityAddTraits(.isButton)
    }

    /// A solved level: its picture in a small frame, with the level's number on the corner.
    private func solvedPicture(_ art: Avatar) -> some View {
        let frame = RoundedRectangle(cornerRadius: 14, style: .continuous)
        return PixelArt(art: art)
            .padding(8)
            .background(Color.surfaceDark, in: frame)
            .overlay(frame.stroke(border, lineWidth: 2))
            .overlay(alignment: .topLeading) {
                Text("\(node.level)")
                    .font(.app(11, .bold))
                    .foregroundStyle(Color.backgroundDark)
                    .padding(.horizontal, 6)
                    .padding(.vertical, 1)
                    .background(accent, in: Capsule())
                    .offset(x: -6, y: -6)
            }
    }

    private var fill: Color {
        switch node.state {
        case .current: accent
        case .solved: .surfaceDark
        case .locked: .surfaceVariantDark
        }
    }

    private var border: Color {
        switch node.state {
        case .current: accent
        case .solved: accent.opacity(0.7)
        case .locked: .borderDark
        }
    }
}
