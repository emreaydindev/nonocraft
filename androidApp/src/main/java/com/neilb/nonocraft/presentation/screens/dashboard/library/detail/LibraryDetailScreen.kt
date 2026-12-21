package com.neilb.nonocraft.presentation.screens.dashboard.library.detail

import com.neilb.nonocraft.presentation.model.canBeAvatar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.neilb.nonocraft.presentation.text.messageRes
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.semantics
import com.neilb.nonocraft.presentation.screens.dashboard.library.detail.LibraryDetailUiState
import com.neilb.nonocraft.presentation.navigation.LocalGameLauncher
import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.presentation.text.toMessage
import com.neilb.nonocraft.presentation.theme.DangerRed

import androidx.compose.ui.semantics.heading
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import com.neilb.nonocraft.presentation.text.title
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import com.neilb.nonocraft.presentation.adaptive.ReadableWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koin.androidx.compose.koinViewModel
import com.neilb.nonocraft.presentation.components.CommentsSheetContent
import com.neilb.nonocraft.presentation.components.AddToPlaylistDialog
import com.neilb.nonocraft.presentation.components.PostAction
import com.neilb.nonocraft.presentation.components.PostCard
import com.neilb.nonocraft.presentation.components.PostMenuSheetContent
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextSecondary
import com.neilb.nonocraft.presentation.theme.TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryDetailScreen(
    viewModel: LibraryDetailViewModel = koinViewModel(),
    /** Null when the screen is the content pane of the two-pane Library: no back button, no system bar padding. */
    onNavigateBack: (() -> Unit)?,
    /** The playlist was deleted; defaults to [onNavigateBack]. */
    onPlaylistGone: (() -> Unit)? = onNavigateBack,
    onNavigateToGame: (String) -> Unit,
    onNavigateToProfile: (String) -> Unit,
    /** Opens a local crafting draft in the editor (Library › Drafts). */
    onNavigateToDraft: (draftId: String) -> Unit
) {
    val gameLauncher = LocalGameLauncher.current
    val uiState by viewModel.uiState.collectAsState()
    val isEmbedded = onNavigateBack == null
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showOptions by remember { mutableStateOf(false) }
    // The old name, selected so typing replaces it.
    var renaming by remember { mutableStateOf<TextFieldValue?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.isPlaylistGone) { if (uiState.isPlaylistGone) onPlaylistGone?.invoke() }
    LaunchedEffect(uiState.playlistActionFailed) {
        if (uiState.playlistActionFailed) {
            Toast.makeText(context, R.string.action_failed, Toast.LENGTH_SHORT).show()
            viewModel.dismissPlaylistActionFailed()
        }
    }
    LaunchedEffect(uiState.notice) {
        val notice = uiState.notice ?: return@LaunchedEffect
        Toast.makeText(context, notice.messageRes(), Toast.LENGTH_SHORT).show()
        viewModel.dismissNotice()
    }
    // Back from a game or another screen: solved, liked and published puzzles show up.
    var hasShown by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(viewModel) {
        if (hasShown) viewModel.onReturn()
        hasShown = true
        onPauseOrDispose { }
    }
    // Next page when the end of the list comes into view.
    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index to listState.layoutInfo.totalItemsCount }
            .collect { (last, total) -> if (last != null && total > 0 && last >= total - 3) viewModel.loadMore() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        GridBackground()

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isEmbedded) Modifier.padding(top = 24.dp) else Modifier.statusBarsPadding())
                    .padding(horizontal = if (isEmbedded) 18.dp else 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onNavigateBack != null) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = TextPrimary
                        )
                    }
                }
                Text(
                    text = uiState.category.title(uiState.playlistName),
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                if (uiState.isPlaylist && uiState.playlistName != null) {
                    Box {
                        IconButton(onClick = { showOptions = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.playlist_options),
                                tint = TextPrimary
                            )
                        }
                        DropdownMenu(expanded = showOptions, onDismissRequest = { showOptions = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.playlist_rename), fontFamily = AppFont) },
                                onClick = {
                                    showOptions = false
                                    val name = uiState.playlistName.orEmpty()
                                    renaming = TextFieldValue(name, selection = TextRange(0, name.length))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.playlist_delete), color = DangerRed, fontFamily = AppFont) },
                                onClick = { showOptions = false; confirmDelete = true }
                            )
                        }
                    }
                }
            }

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonCyan)
                }
            } else if (uiState.posts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = uiState.error?.let { it.toMessage(context) }
                            ?: stringResource(if (uiState.isDownloads) R.string.library_downloads_empty else R.string.library_empty),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp),
                        color = TextMuted,
                        fontFamily = AppFont,
                        fontSize = 15.sp
                    )
                }
            } else PullToRefreshBox(isRefreshing = uiState.isRefreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().wrapContentWidth().widthIn(max = ReadableWidth),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 16.dp,
                        bottom = if (isEmbedded) 24.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    if (uiState.isDownloads) {
                        item(key = "downloads-summary") { DownloadsSummary(uiState) }
                    }
                    items(uiState.posts, key = { it.id }) { post ->
                        PostCard(
                            post = post,
                            showFollowButton = false,
                            showSocialActions = !uiState.isDrafts,
                            onAction = { action ->
                                when (action) {
                                    is PostAction.PlayClick ->
                                        if (uiState.isDrafts) onNavigateToDraft(action.postId)
                                        else gameLauncher.choose(action.postId, uiState.posts.find { it.id == action.postId }?.pattern)
                                    is PostAction.ProfileClick -> onNavigateToProfile(action.userId)
                                    else -> viewModel.handlePostAction(action)
                                }
                            }
                        )
                    }
                }
            }
        }

        if (uiState.activeCommentPostId != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { viewModel.closeComments() },
                sheetState = sheetState,
                containerColor = BackgroundDark,
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .size(32.dp, 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(BorderDark)
                    )
                }
            ) {
                CommentsSheetContent(puzzleId = uiState.activeCommentPostId!!, onNavigateToProfile = { viewModel.closeComments(); onNavigateToProfile(it) })
            }
        }

        if (uiState.activeMenuPostId != null) {
            val activePost = uiState.posts.find { it.id == uiState.activeMenuPostId }
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { viewModel.closeMenu() },
                sheetState = sheetState,
                containerColor = BackgroundDark,
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .size(32.dp, 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(BorderDark)
                    )
                }
            ) {
                if (activePost != null) {
                    PostMenuSheetContent(
                        post = activePost,
                        onPlay = {
                            viewModel.closeMenu()
                            gameLauncher.choose(activePost.id, activePost.pattern)
                        },
                        onSave = { viewModel.closeMenu() },
                        onAddToPlaylist = { viewModel.openPlaylistDialog() },
                        onGoToProfile = {
                            viewModel.closeMenu()
                            activePost.authorId?.let(onNavigateToProfile)
                        },
                        onReport = { viewModel.closeMenu() },
                        onDownload = { viewModel.downloadPuzzle(activePost.id) },
                        onRemoveFromPlaylist = if (uiState.isPlaylist) ({ viewModel.removeFromPlaylist(activePost.id) }) else null,
                        isDownloaded = uiState.isDownloads,
                        onUseAsAvatar = if (activePost.canBeAvatar(uiState.myUserId)) ({ viewModel.useAsAvatar(activePost.id) }) else null,
                    )
                }
            }
        }

        uiState.activePlaylistPostId?.let { puzzleId ->
            AddToPlaylistDialog(puzzleId = puzzleId, onDismiss = { viewModel.closePlaylistDialog() })
        }

        renaming?.let { field ->
            AlertDialog(
                onDismissRequest = { renaming = null },
                title = { Text(stringResource(R.string.playlist_rename), fontFamily = AppFont) },
                text = {
                    OutlinedTextField(
                        value = field,
                        onValueChange = { renaming = if (it.text.length <= Playlist.MAX_NAME_LENGTH) it else field },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.playlist_name_hint)) }
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = field.text.isNotBlank(),
                        onClick = { viewModel.renamePlaylist(field.text); renaming = null }
                    ) { Text(stringResource(R.string.common_save)) }
                },
                dismissButton = {
                    TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.common_cancel)) }
                }
            )
        }

        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text(stringResource(R.string.playlist_delete_title, uiState.playlistName.orEmpty()), fontFamily = AppFont) },
                text = { Text(stringResource(R.string.playlist_delete_body), fontFamily = AppFont) },
                confirmButton = {
                    TextButton(onClick = { confirmDelete = false; viewModel.deletePlaylist() }) {
                        Text(stringResource(R.string.common_delete), color = DangerRed)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.common_cancel)) }
                }
            )
        }
    }
}

/** Downloaded: manual downloads against the plan's limit, Pro's auto levels, results waiting to sync (D§6). */
@Composable
private fun DownloadsSummary(state: LibraryDetailUiState) {
    val lines = buildList {
        add(stringResource(R.string.library_downloads_summary, state.manualDownloads, state.downloadLimit))
        if (state.autoDownloads > 0) add(pluralStringResource(R.plurals.library_downloads_auto, state.autoDownloads, state.autoDownloads))
        if (state.pendingResults > 0) add(pluralStringResource(R.plurals.library_downloads_pending, state.pendingResults, state.pendingResults))
    }
    Text(
        text = lines.joinToString("\n"),
        color = TextSecondary,
        fontFamily = AppFont,
        fontSize = 14.sp,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    )
}
