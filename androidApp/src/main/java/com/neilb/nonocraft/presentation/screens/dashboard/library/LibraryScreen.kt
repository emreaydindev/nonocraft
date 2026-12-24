package com.neilb.nonocraft.presentation.screens.dashboard.library

import com.neilb.nonocraft.presentation.components.PullToReload
import com.neilb.nonocraft.presentation.screens.daily.DailyCalendarScreen
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import java.text.NumberFormat
import com.neilb.nonocraft.presentation.components.CoverArt
import com.neilb.nonocraft.presentation.components.EmptyState
import com.neilb.nonocraft.presentation.model.cover
import com.neilb.nonocraft.presentation.theme.BrightGreen
import com.neilb.nonocraft.presentation.theme.PurpleAccent
import com.neilb.nonocraft.domain.model.Playlist
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.pluralStringResource
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koin.androidx.compose.koinViewModel
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.core.os.bundleOf
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.neilb.nonocraft.presentation.adaptive.ListPaneWidth
import com.neilb.nonocraft.presentation.adaptive.isWideWindow
import com.neilb.nonocraft.presentation.screens.dashboard.library.detail.LibraryDetailScreen
import com.neilb.nonocraft.presentation.screens.dashboard.library.detail.LibraryDetailViewModel
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.components.PlaylistSelectionDialog
import com.neilb.nonocraft.presentation.components.PuzzleDeck
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary

/** One Library section: a card in the phone grid, a row in the list pane of the two-pane layout. */
private data class LibrarySection(
    val id: String,
    val count: Int,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val isPremium: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel = koinViewModel(),
    onNavigateToCrafting: () -> Unit,
    onNavigateToPremium: () -> Unit,
    onNavigateToCategory: (categoryId: String) -> Unit,
    onNavigateToPlaylist: (playlistId: String) -> Unit,
    onNavigateToGame: (String) -> Unit,
    onNavigateToProfile: (String) -> Unit,
    /** Opens a local crafting draft in the editor. */
    onNavigateToDraft: (draftId: String) -> Unit,
    onNavigateToSignIn: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    // Counts again when the tab comes back (a like, solve or publish elsewhere changes them).
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Tablets, unfolded foldables and wide windows show the picked section next to the list instead of
    // opening its own page.
    val isTwoPane = isWideWindow()
    val isTwoPaneState by rememberUpdatedState(isTwoPane)
    var selectedId by rememberSaveable { mutableStateOf("liked") }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is LibraryUiEvent.NavigateToCategory ->
                    if (isTwoPaneState) selectedId = event.categoryId else onNavigateToCategory(event.categoryId)
                is LibraryUiEvent.NavigateToPlaylist ->
                    if (isTwoPaneState) selectedId = event.playlistId else onNavigateToPlaylist(event.playlistId)
                is LibraryUiEvent.ShowCreatePlaylistDialog -> showCreatePlaylistDialog = true
                is LibraryUiEvent.CreatePlaylistFailed -> Toast.makeText(context, R.string.action_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val sections = listOf(
        LibrarySection("liked", uiState.likedArtsCount, stringResource(R.string.library_liked), pluralStringResource(R.plurals.library_pixelart_count, uiState.likedArtsCount, uiState.likedArtsCount), Icons.Rounded.Favorite, DangerRed) {
            viewModel.handleAction(LibraryAction.OnCategoryClick("liked"))
        },
        LibrarySection(
            "downloaded", uiState.downloadedLevelsCount, stringResource(R.string.library_downloaded), pluralStringResource(R.plurals.library_level_count, uiState.downloadedLevelsCount, uiState.downloadedLevelsCount), Icons.Rounded.Download, GameGold,
        ) {
            viewModel.handleAction(LibraryAction.OnCategoryClick("downloaded"))
        },
        LibrarySection("shared", uiState.sharedArtsCount, stringResource(R.string.library_shared), pluralStringResource(R.plurals.library_design_count, uiState.sharedArtsCount, uiState.sharedArtsCount), Icons.Rounded.Palette, NeonCyan) {
            viewModel.handleAction(LibraryAction.OnCategoryClick("shared"))
        },
        LibrarySection("drafts", uiState.draftArtsCount, stringResource(R.string.library_drafts), pluralStringResource(R.plurals.library_saved_count, uiState.draftArtsCount, uiState.draftArtsCount), Icons.Rounded.Edit, TextMuted) {
            viewModel.handleAction(LibraryAction.OnCategoryClick("drafts"))
        },
        LibrarySection(
            "completed", uiState.completedLevelsCount, stringResource(R.string.library_completed), pluralStringResource(R.plurals.library_level_count, uiState.completedLevelsCount, uiState.completedLevelsCount), Icons.Rounded.CheckCircle, BrightGreen
        ) {
            viewModel.handleAction(LibraryAction.OnCategoryClick("completed"))
        },
        LibrarySection(
            "dailies", uiState.completedDailiesCount, stringResource(R.string.library_dailies), pluralStringResource(R.plurals.library_solution_count, uiState.completedDailiesCount, uiState.completedDailiesCount), Icons.Rounded.Today, PurpleAccent
        ) {
            viewModel.handleAction(LibraryAction.OnCategoryClick("dailies"))
        },
    )
    // Guests have no playlists (they need an account); the "New list" tile is hidden for them.
    val onCreatePlaylist: (() -> Unit)? = if (uiState.isSignedIn) ({ viewModel.handleAction(LibraryAction.OnCreatePlaylist) }) else null
    val onPlaylistClick = { id: String -> viewModel.handleAction(LibraryAction.OnPlaylistClick(id)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        GridBackground()

        if (isTwoPane) {
            Row(modifier = Modifier.fillMaxSize()) {
                PullToReload(viewModel::reloadAll, Modifier.width(ListPaneWidth).fillMaxHeight()) { LibraryRowList(
                    sections = sections,
                    playlists = uiState.playlists,
                    selectedId = selectedId,
                    onCreatePlaylist = onCreatePlaylist,
                    onSignIn = onNavigateToSignIn,
                    onPlaylistClick = onPlaylistClick,
                    modifier = Modifier.fillMaxSize()
                ) }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(BorderDark)
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // A fresh view model per section, fed the id the way the navigation route would.
                    if (selectedId == "dailies") DailyCalendarScreen(
                        onNavigateBack = null, onNavigateToGame = onNavigateToGame, onNavigateToPremium = onNavigateToPremium,
                    ) else key(selectedId) {
                        LibraryDetailScreen(
                            viewModel = libraryDetailViewModel(selectedId),
                            onNavigateBack = null,
                            // A deleted playlist leaves the pane: back to the first section.
                            onPlaylistGone = { selectedId = "liked" },
                            onNavigateToGame = onNavigateToGame,
                            onNavigateToProfile = onNavigateToProfile,
                            onNavigateToDraft = onNavigateToDraft
                        )
                    }
                }
            }
        } else if (LocalDensity.current.fontScale >= LargeFontScale) {
            // The square cards can't hold their text at the largest font scales; the rows can.
            PullToReload(viewModel::reloadAll, Modifier.fillMaxSize()) { LibraryRowList(
                sections = sections,
                playlists = uiState.playlists,
                selectedId = null,
                onCreatePlaylist = onCreatePlaylist,
                onSignIn = onNavigateToSignIn,
                onPlaylistClick = onPlaylistClick,
                modifier = Modifier.fillMaxSize()
            ) }
        } else {
            PullToReload(viewModel::reloadAll, Modifier.fillMaxSize()) { LibraryCardGrid(
                sections = sections,
                playlists = uiState.playlists,
                onCreatePlaylist = onCreatePlaylist,
                onSignIn = onNavigateToSignIn,
                onPlaylistClick = onPlaylistClick
            ) }
        }
    }

    if (showCreatePlaylistDialog) {
        PlaylistSelectionDialog(
            playlists = emptyList(),
            onDismiss = { showCreatePlaylistDialog = false },
            onSelectPlaylist = {},
            onCreatePlaylist = { playlistName ->
                viewModel.handleAction(LibraryAction.OnCreatePlaylistSubmit(playlistName))
                showCreatePlaylistDialog = false
            },
            startWithInput = true,
        )
    }
}

/** Font scale from which card grids switch to rows; 1.5 is the second-largest system setting. */
private const val LargeFontScale = 1.5f

/** [LibraryDetailViewModel] for an embedded section, with the id where the route would put it. */
@Composable
private fun libraryDetailViewModel(categoryId: String): LibraryDetailViewModel {
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val defaults = (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras
        ?: CreationExtras.Empty
    // Koin, not the default factory: the view model takes use cases.
    return koinViewModel(
        viewModelStoreOwner = owner,
        key = "library-detail-$categoryId",
        extras = MutableCreationExtras(defaults).apply {
            set(DEFAULT_ARGS_KEY, bundleOf("categoryId" to categoryId))
        }
    )
}

/** Phones: section cards and playlists in two-column grids; each opens its own page. */
@Composable
private fun LibraryCardGrid(
    sections: List<LibrarySection>,
    playlists: List<Playlist>,
    onCreatePlaylist: (() -> Unit)?,
    onSignIn: () -> Unit,
    onPlaylistClick: (String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 100.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            LibraryTitle()
        }

        items(sections, key = { it.id }) { section ->
            LibraryGridCard(
                title = section.title,
                count = section.count,
                subtitle = section.subtitle,
                icon = section.icon,
                iconTint = section.tint,
                onClick = section.onClick
            )
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            PlaylistsTitle(onCreatePlaylist.takeIf { playlists.isNotEmpty() }, modifier = Modifier.padding(top = 20.dp))
        }

        if (playlists.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { NoPlaylists(onCreatePlaylist, onSignIn) }

        items(playlists, key = { it.id }) { playlist ->
            PlaylistGridCard(
                playlist = playlist,
                onClick = { onPlaylistClick(playlist.id) }
            )
        }
    }
}

/**
 * Sections and playlists as rows: the list pane of the two-pane layout ([selectedId] highlighted), and
 * the phone layout at the largest font scales ([selectedId] null).
 */
@Composable
private fun LibraryRowList(
    sections: List<LibrarySection>,
    playlists: List<Playlist>,
    selectedId: String?,
    onCreatePlaylist: (() -> Unit)?,
    onSignIn: () -> Unit,
    onPlaylistClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { LibraryTitle() }
        items(sections, key = { it.id }) { section ->
            LibraryRow(
                title = section.title,
                subtitle = section.subtitle,
                icon = section.icon,
                tint = section.tint,
                isPremium = section.isPremium,
                isSelected = section.id == selectedId,
                isSelectable = selectedId != null,
                onClick = section.onClick
            )
        }
        item { PlaylistsTitle(null, modifier = Modifier.padding(top = 20.dp)) }
        if (playlists.isEmpty() && onCreatePlaylist == null) item { NoPlaylists(null, onSignIn) }
        if (onCreatePlaylist != null) item {
            LibraryRow(
                title = stringResource(R.string.playlist_new),
                subtitle = null,
                icon = Icons.Rounded.Add,
                tint = TextPrimary,
                isSelected = false,
                isSelectable = false,
                onClick = onCreatePlaylist
            )
        }
        items(playlists, key = { it.id }) { playlist ->
            LibraryRow(
                title = playlist.name,
                subtitle = pluralStringResource(R.plurals.playlist_puzzle_count, playlist.postCount, playlist.postCount),
                icon = Icons.Rounded.CollectionsBookmark,
                tint = Color(playlist.coverColor),
                isSelected = playlist.id == selectedId,
                isSelectable = selectedId != null,
                onClick = { onPlaylistClick(playlist.id) }
            )
        }
    }
}

@Composable
private fun LibraryTitle() {
    Text(
        text = stringResource(R.string.library_title),
        color = TextPrimary,
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = AppFont,
        modifier = Modifier
            .padding(bottom = 8.dp)
            .semantics { heading() }
    )
}

/** "Playlists", with the button for a new one when there is no empty state offering it. */
@Composable
private fun PlaylistsTitle(onCreate: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.library_playlists),
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AppFont,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        if (onCreate != null) {
            TextButton(onClick = onCreate) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                Text(
                    stringResource(R.string.playlist_new), color = NeonCyan, fontWeight = FontWeight.Bold, fontFamily = AppFont,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}

/** No playlists yet: what they are for, and the way to the first one (signing in, for guests). */
@Composable
private fun NoPlaylists(onCreate: (() -> Unit)?, onSignIn: () -> Unit) {
    DashboardCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24) {
        EmptyState(
            icon = Icons.Rounded.CollectionsBookmark,
            title = stringResource(R.string.library_playlists_empty),
            body = stringResource(if (onCreate != null) R.string.library_playlists_empty_body else R.string.library_playlists_guest_body),
            tint = PurpleAccent,
            action = stringResource(if (onCreate != null) R.string.playlist_new else R.string.account_sign_in_or_up),
            onAction = onCreate ?: onSignIn,
        )
    }
}

@Composable
private fun LibraryRow(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    tint: Color,
    isSelected: Boolean,
    isSelectable: Boolean,
    onClick: () -> Unit,
    isPremium: Boolean = false
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isSelected) SurfaceVariantDark else SurfaceDark)
            .border(if (isSelected) 1.5.dp else 1.dp, if (isSelected) NeonCyan else BorderDark, shape)
            // A pane picker in the two-pane layout (read as a selected tab); a plain button otherwise.
            .then(
                if (isSelectable) Modifier.selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
                else Modifier.rippleClickable(onClick)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFont
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontSize = 13.sp,
                    fontFamily = AppFont
                )
            }
        }
        if (isPremium) {
            ProBadge()
        }
    }
}

@Composable
private fun ProBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(GameGold.copy(alpha = 0.2f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = stringResource(R.string.common_pro_badge),
            color = GameGold,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AppFont
        )
    }
}

/** A section tile: its colour washes in from the corner, the count is the big thing to read. */
@Composable
private fun LibraryGridCard(
    title: String,
    count: Int,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit
) {
    DashboardCard(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.35f)
            .rippleClickable(onClick)
            .clearAndSetSemantics { contentDescription = "$title, $subtitle" },
        borderColor = iconTint.copy(alpha = 0.35f),
        cornerRadius = 24
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(iconTint.copy(alpha = 0.22f), iconTint.copy(alpha = 0.03f))))
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(28.dp))
                Spacer(Modifier.weight(1f))
                Text(
                    text = NumberFormat.getIntegerInstance().format(count),
                    color = if (count > 0) TextPrimary else TextMuted,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont
                )
            }
            Text(text = title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
        }
    }
}

/** A playlist: its last puzzles as a card deck, or its own pixel cover while it is empty. */
@Composable
private fun PlaylistGridCard(
    playlist: Playlist,
    onClick: () -> Unit
) {
    DashboardCard(
        modifier = Modifier.fillMaxWidth().rippleClickable(onClick),
        cornerRadius = 24
    ) {
        Column {
            val tint = Color(playlist.coverColor)
            val cover = Modifier.fillMaxWidth().aspectRatio(1.6f).background(tint.copy(alpha = 0.10f)).padding(10.dp)
            if (playlist.covers.isNotEmpty()) PuzzleDeck(playlist.covers, tint, cover)
            else CoverArt(
                cells = remember(playlist.id) { playlist.cover(rows = 5, cols = 8) },
                modifier = cover,
                alpha = 0.85f,
                empty = tint.copy(alpha = 0.08f),
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = playlist.name,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pluralStringResource(R.plurals.playlist_puzzle_count, playlist.postCount, playlist.postCount),
                    color = TextMuted,
                    fontSize = 13.sp,
                    fontFamily = AppFont,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
