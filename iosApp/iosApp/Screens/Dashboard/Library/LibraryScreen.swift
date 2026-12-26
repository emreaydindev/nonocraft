import Shared
import SwiftUI

struct LibraryScreen: View {
    let onNavigateToCrafting: () -> Void
    let onNavigateToPremium: () -> Void
    let onNavigateToCategory: (String) -> Void
    let onNavigateToPlaylist: (String) -> Void

    let onNavigateToGame: (String) -> Void
    let onNavigateToProfile: (String) -> Void
    /// Opens a local crafting draft in the editor.
    let onNavigateToDraft: (String) -> Void
    var onNavigateToSignIn: () -> Void = {}

    @StateObject private var model = ObservedViewModel({ $0.libraryViewModel() }, state: \.uiState)
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var showCreatePlaylist = false
    @State private var newPlaylistName = ""
    @State private var createFailed = false
    /// Section or playlist shown in the content pane of the two-pane layout.
    @State private var selectedId = "liked"
    /// Mirrors the size class so the event loop below reads the current layout.
    @State private var isTwoPane = false

    private var uiState: LibraryUiState { model.state }
    /// Two columns on phones, more on wider single-column windows.
    private let columns = [GridItem(.adaptive(minimum: 150, maximum: 260), spacing: 16)]

    private struct Section: Identifiable {
        let id: String
        let count: Int
        let title: String
        let subtitle: String
        let icon: String
        let tint: Color
        let action: () -> Void
    }

    /// Downloads are part of Pro (D§6), so their card goes while the shop is closed.
    private var sections: [Section] { allSections.filter { $0.id != "downloaded" || Shop.showsPro } }

    private var allSections: [Section] {
        [
            Section(
                id: "liked", count: Int(uiState.likedArtsCount), title: L10n.string("library_liked"), subtitle: L10n.format("library_pixelart_count", uiState.likedArtsCount),
                icon: "heart.fill", tint: .dangerRed
            ) { send(LibraryActionOnCategoryClick(categoryId: "liked")) },
            Section(
                id: "downloaded", count: Int(uiState.downloadedLevelsCount), title: L10n.string("library_downloaded"), subtitle: L10n.format("library_level_count", uiState.downloadedLevelsCount),
                icon: "arrow.down.to.line", tint: .gameGold
            ) {
                send(LibraryActionOnCategoryClick(categoryId: "downloaded"))
            },
            Section(
                id: "shared", count: Int(uiState.sharedArtsCount), title: L10n.string("library_shared"), subtitle: L10n.format("library_design_count", uiState.sharedArtsCount),
                icon: "paintpalette.fill", tint: .neonCyan
            ) { send(LibraryActionOnCategoryClick(categoryId: "shared")) },
            Section(
                id: "drafts", count: Int(uiState.draftArtsCount), title: L10n.string("library_drafts"), subtitle: L10n.format("library_saved_count", uiState.draftArtsCount),
                icon: "pencil", tint: .textMuted
            ) {
                send(LibraryActionOnCategoryClick(categoryId: "drafts"))
            },
            Section(
                id: "completed", count: Int(uiState.completedLevelsCount), title: L10n.string("library_completed"), subtitle: L10n.format("library_level_count", uiState.completedLevelsCount),
                icon: "checkmark.circle.fill", tint: .brightGreen
            ) { send(LibraryActionOnCategoryClick(categoryId: "completed")) },
            Section(
                id: "dailies", count: Int(uiState.completedDailiesCount), title: L10n.string("library_dailies"), subtitle: L10n.format("library_solution_count", uiState.completedDailiesCount),
                icon: "calendar", tint: .purpleAccent
            ) { send(LibraryActionOnCategoryClick(categoryId: "dailies")) },
        ]
    }

    var body: some View {
        Group {
            if horizontalSizeClass == .regular {
                twoPane
            } else {
                singleColumn
            }
        }
        .background { ScreenBackground { EmptyView() } }
        .navigationTitle(L10n.string("library_title"))
        // Large title on the same row as the toolbar button instead of a row below it.
        .toolbarTitleDisplayMode(.inlineLarge)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                CreateButton(action: onNavigateToCrafting)
            }
        }
        // Counts again when the tab comes back (a like, solve or publish elsewhere changes them).
        .onAppear { model.viewModel.refresh() }
        .onChange(of: horizontalSizeClass, initial: true) { _, sizeClass in
            isTwoPane = sizeClass == .regular
        }
        .task {
            for await event in model.viewModel.uiEvent {
                switch onEnum(of: event) {
                case .navigateToCategory(let event):
                    if isTwoPane { selectedId = event.categoryId } else { onNavigateToCategory(event.categoryId) }
                case .navigateToPlaylist(let event):
                    if isTwoPane { selectedId = event.playlistId } else { onNavigateToPlaylist(event.playlistId) }
                case .showCreatePlaylistDialog:
                    newPlaylistName = ""
                    showCreatePlaylist = true
                case .createPlaylistFailed:
                    createFailed = true
                }
            }
        }
        .alert(L10n.string("playlist_new"), isPresented: $showCreatePlaylist) {
            TextField(L10n.string("playlist_name"), text: $newPlaylistName)
            Button(L10n.string("common_cancel"), role: .cancel) {}
            Button(L10n.string("common_create")) {
                let name = newPlaylistName.trimmingCharacters(in: .whitespaces)
                if !name.isEmpty { send(LibraryActionOnCreatePlaylistSubmit(name: String(name.prefix(Int(Playlist.companion.MAX_NAME_LENGTH))))) }
            }
        }
        .noticeToast(createFailed ? L10n.string("action_failed") : nil) { createFailed = false }
    }

    /// Phones and narrow windows: section cards and playlists in grids; each opens its own page. At
    /// accessibility text sizes the square cards can't hold their text, so the list rows are used instead.
    private var singleColumn: some View {
        ScrollView {
            if dynamicTypeSize.isAccessibilitySize {
                rowList
            } else {
                cardGrids
            }
        }
        .refreshable { try? await model.viewModel.reloadAll() }
    }

    private var cardGrids: some View {
        VStack(alignment: .leading, spacing: 16) {
            LazyVGrid(columns: columns, spacing: 16) {
                ForEach(sections) { section in
                    LibraryGridCard(
                        title: section.title, count: section.count, subtitle: section.subtitle, icon: section.icon,
                        tint: section.tint, action: section.action
                    )
                }
            }

            playlistsHeader
                .padding(.top, 24)

            if uiState.playlists.isEmpty { noPlaylists }

            LazyVGrid(columns: columns, spacing: 16) {
                ForEach(uiState.playlists, id: \.id) { playlist in
                    PlaylistGridCard(playlist: playlist) {
                        send(LibraryActionOnPlaylistClick(playlistId: playlist.id))
                    }
                }
            }
        }
        .padding(.horizontal, 18)
        .padding(.top, 8)
        .padding(.bottom, 24)
    }

    /// iPad, the iPhone Duo inner screen and wide windows: sections and playlists on the left, the picked
    /// one's posts on the right.
    private var twoPane: some View {
        HStack(spacing: 0) {
            ScrollView { rowList }
            .refreshable { try? await model.viewModel.reloadAll() }
            .frame(width: 340)

            Rectangle()
                .fill(Color.borderDark)
                .frame(width: 1)
                .ignoresSafeArea(edges: .bottom)

            Group {
                if selectedId == "dailies" {
                    DailyCalendarContent(showsTitle: true, onNavigateToGame: onNavigateToGame, onNavigateToPremium: onNavigateToPremium)
                } else {
                    LibraryDetailContent(
                        categoryId: selectedId,
                        showsTitleHeader: true,
                        onNavigateToGame: onNavigateToGame,
                        onNavigateToProfile: onNavigateToProfile,
                        onNavigateToDraft: onNavigateToDraft,
                        // A deleted playlist leaves the pane: back to the first section.
                        onPlaylistGone: { selectedId = "liked" }
                    )
                    // A fresh view model per section.
                    .id(selectedId)
                }
            }
            .frame(maxWidth: .infinity)
        }
    }

    /// Sections and playlists as rows: the list pane on big screens, the whole page at accessibility sizes.
    private var rowList: some View {
        VStack(alignment: .leading, spacing: 8) {
            ForEach(sections) { section in
                LibrarySectionRow(
                    title: section.title, subtitle: section.subtitle, isSelected: isTwoPane && selectedId == section.id,
                    action: section.action
                ) {
                    LibrarySectionIcon(systemName: section.icon, tint: section.tint, shape: Circle())
                }
            }

            playlistsHeader
                .padding(.top, 16)

            if uiState.playlists.isEmpty { noPlaylists }

            ForEach(uiState.playlists, id: \.id) { playlist in
                let tint = Color(argb: playlist.coverColor)
                LibrarySectionRow(
                    title: playlist.name, subtitle: L10n.format("playlist_puzzle_count", playlist.postCount),
                    isSelected: isTwoPane && selectedId == playlist.id
                ) {
                    send(LibraryActionOnPlaylistClick(playlistId: playlist.id))
                } icon: {
                    LibrarySectionIcon(systemName: "square.stack.fill", tint: tint, shape: RoundedRectangle(cornerRadius: 12))
                }
            }
        }
        .padding(.horizontal, 18)
        .padding(.top, 8)
        .padding(.bottom, 24)
    }

    private var playlistsHeader: some View {
        HStack {
            Text(L10n.string("library_playlists"))
                .font(.app(22, .bold))
                .foregroundStyle(Color.textPrimary)
                .accessibilityAddTraits(.isHeader)
            Spacer()
            // The empty state has its own button.
            if uiState.isSignedIn && !uiState.playlists.isEmpty {
                Button(L10n.string("playlist_new"), systemImage: "plus") { send(LibraryActionOnCreatePlaylist.shared) }
                    .labelStyle(.iconOnly)
                    .font(.title3.weight(.semibold))
                    .buttonStyle(.appGlass)
            }
        }
    }

    /// No playlists yet: what they are for, and the way to the first one (signing in, for guests).
    private var noPlaylists: some View {
        DashboardCard(cornerRadius: 24) {
            EmptyState(
                icon: "square.stack.fill",
                title: L10n.string("library_playlists_empty"),
                message: L10n.string(uiState.isSignedIn ? "library_playlists_empty_body" : "library_playlists_guest_body"),
                tint: .purpleAccent,
                action: L10n.string(uiState.isSignedIn ? "playlist_new" : "account_sign_in_or_up")
            ) {
                if uiState.isSignedIn { send(LibraryActionOnCreatePlaylist.shared) } else { onNavigateToSignIn() }
            }
        }
    }

    private func send(_ action: LibraryAction) {
        model.viewModel.handleAction(action: action)
    }
}

/// A section tile: its colour washes in from the corner, the count is the big thing to read.
private struct LibraryGridCard: View {
    let title: String
    let count: Int
    let subtitle: String
    let icon: String
    let tint: Color
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 0) {
                HStack {
                    Image(systemName: icon)
                        .font(.system(size: 24, weight: .semibold))
                        .foregroundStyle(tint)
                        .accessibilityHidden(true)
                    Spacer()
                    Text(count, format: .number.locale(L10n.locale))
                        .font(.app(28, .bold))
                        .foregroundStyle(count > 0 ? Color.textPrimary : Color.textMuted)
                }
                Spacer(minLength: 8)
                Text(title)
                    .font(.app(16, .bold))
                    .foregroundStyle(Color.textPrimary)
                    .multilineTextAlignment(.leading)
            }
            .padding(16)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
            .aspectRatio(1.35, contentMode: .fit)
            .background(LinearGradient(colors: [tint.opacity(0.22), tint.opacity(0.03)], startPoint: .topLeading, endPoint: .bottomTrailing))
            .background(Color.surfaceDark)
            .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).strokeBorder(tint.opacity(0.35), lineWidth: 1))
            .contentShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
        }
        .buttonStyle(.plain)
        .accessibilityLabel("\(title), \(subtitle)")
    }
}

/// A playlist with its own pixel cover, always the same one for the same list.
private struct PlaylistGridCard: View {
    let playlist: Playlist
    let action: () -> Void

    var body: some View {
        let tint = Color(argb: playlist.coverColor)
        Button(action: action) {
            DashboardCard(cornerRadius: 24) {
                VStack(alignment: .leading, spacing: 0) {
                    Group {
                        if playlist.covers.isEmpty {
                            CoverArt(cells: playlist.coverCells(rows: 5, cols: 8), opacity: 0.85, empty: tint.opacity(0.08))
                        } else {
                            PuzzleDeck(covers: playlist.covers, tint: tint)
                        }
                    }
                        .padding(10)
                        .aspectRatio(1.6, contentMode: .fit)
                        .background(tint.opacity(0.10))
                    VStack(alignment: .leading, spacing: 2) {
                        Text(playlist.name)
                            .font(.app(15, .bold))
                            .foregroundStyle(Color.textPrimary)
                            .lineLimit(1)
                        Text(L10n.format("playlist_puzzle_count", playlist.postCount))
                            .font(.subheadline)
                            .foregroundStyle(Color.textMuted)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
            }
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
    }
}

private struct LibrarySectionIcon<S: Shape>: View {
    let systemName: String
    let tint: Color
    let shape: S

    @ScaledMetric(relativeTo: .body) private var size: CGFloat = 44

    var body: some View {
        // Grows with the text, but not so much that it squeezes the title at accessibility sizes.
        let side = min(size, 56)
        Image(systemName: systemName)
            .font(.system(size: side * 0.42, weight: .semibold))
            .foregroundColor(tint)
            .frame(width: side, height: side)
            .background(tint.opacity(0.15))
            .clipShape(shape)
            // Decoration; some symbols carry their own label or trait (checkmark reads as "Selected").
            .accessibilityHidden(true)
    }
}

/// A section or playlist in the list pane of the two-pane Library.
private struct LibrarySectionRow<Icon: View>: View {
    let title: String
    let subtitle: String
    let isSelected: Bool
    var isPremium = false
    let action: () -> Void
    @ViewBuilder var icon: Icon

    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                // The icon moves above the text at accessibility sizes so long words (Paylaşılanlar) keep one line.
                AdaptiveStack(spacing: 12) {
                icon
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.app(15, .bold))
                        .foregroundColor(.textPrimary)
                        .multilineTextAlignment(.leading)
                    Text(subtitle)
                        .font(.footnote)
                        .foregroundColor(.textMuted)
                    if isPremium && dynamicTypeSize.isAccessibilitySize {
                        ProBadge()
                            .padding(.top, 4)
                    }
                }
                }
                Spacer(minLength: 0)
                if isPremium && !dynamicTypeSize.isAccessibilitySize {
                    ProBadge()
                }
            }
            .padding(10)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(isSelected ? Color.surfaceVariantDark : Color.surfaceDark)
            .clipShape(RoundedRectangle(cornerRadius: 16))
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(isSelected ? Color.neonCyan : Color.borderDark, lineWidth: isSelected ? 1.5 : 1)
            )
            .contentShape(RoundedRectangle(cornerRadius: 16))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
