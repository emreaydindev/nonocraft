package com.neilb.nonocraft.presentation.screens.dashboard.feed

import com.neilb.nonocraft.presentation.components.ErrorState
import com.neilb.nonocraft.presentation.components.EmptyState
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GridOn
import com.neilb.nonocraft.presentation.components.DeletePostDialog
import com.neilb.nonocraft.presentation.model.isOwn
import com.neilb.nonocraft.presentation.model.canBeAvatar
import com.neilb.nonocraft.presentation.text.messageRes
import com.neilb.nonocraft.presentation.navigation.LocalGameLauncher
import com.neilb.nonocraft.presentation.navigation.LocalOpenPremium

import androidx.compose.ui.semantics.onClick
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.components.NativeAdCard
import androidx.compose.ui.res.stringResource
import com.neilb.nonocraft.presentation.text.label
import com.neilb.nonocraft.presentation.text.ErrorContext
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koin.androidx.compose.koinViewModel
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.neilb.nonocraft.presentation.adaptive.ListPaneWidth
import com.neilb.nonocraft.presentation.adaptive.ReadableWidth
import com.neilb.nonocraft.presentation.adaptive.isWideWindow
import com.neilb.nonocraft.presentation.components.PostRow
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.neilb.nonocraft.presentation.model.PostItem
import com.neilb.nonocraft.presentation.components.CommentsSheetContent
import com.neilb.nonocraft.presentation.components.ReportReasonDialog
import com.neilb.nonocraft.presentation.components.BlockConfirmDialog
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedNotice
import com.neilb.nonocraft.presentation.text.authorName
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.neilb.nonocraft.presentation.components.AddToPlaylistDialog
import com.neilb.nonocraft.presentation.components.PostAction
import com.neilb.nonocraft.presentation.components.PostCard
import com.neilb.nonocraft.presentation.components.PostMenuSheetContent
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.PurpleAccent
import com.neilb.nonocraft.presentation.theme.OnAccent
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    viewModel: FeedViewModel = koinViewModel(),
    onNavigateToGame: (String) -> Unit,
    onNavigateToProfile: (String) -> Unit,
    onNavigateToCrafting: () -> Unit,
    onNavigateToSignIn: () -> Unit = {},
) {
    val gameLauncher = LocalGameLauncher.current
    val openPremium = LocalOpenPremium.current
    val createLabel = stringResource(R.string.common_create)
    val uiState by viewModel.uiState.collectAsState()

    val listState = rememberLazyListState()
    // Post shown in the preview pane of the two-pane layout; the first post until one is picked.
    var selectedPostId by rememberSaveable { mutableStateOf<String?>(null) }
    var reportingPostId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingPost by remember { mutableStateOf<PostItem?>(null) }
    var blockingPost by remember { mutableStateOf<PostItem?>(null) }
    val context = LocalContext.current
    val isFabExpanded = listState.isScrollingUp()

    // Infinite scroll: ask for the next page when the last few entries come on screen.
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 4
        }.distinctUntilChanged().filter { it }.collect { viewModel.loadMore() }
    }
    // A page that doesn't fill the screen never scrolls, so check again after each page lands.
    LaunchedEffect(uiState.posts.size, uiState.canLoadMore) {
        val info = listState.layoutInfo
        if (uiState.canLoadMore && (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 4) viewModel.loadMore()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        GridBackground()

        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = stringResource(R.string.feed_title),
                color = TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFont,
                modifier = Modifier
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .semantics { heading() }
            )

            val filterRow: @Composable () -> Unit = {
                FeedFilterRow(
                    selectedTab = uiState.selectedTab,
                    selectedTimeRange = uiState.selectedTimeRange,
                    showTimeRangeDropdown = uiState.showTimeRangeDropdown,
                    handDrawnOnly = uiState.handDrawnOnly,
                    onToggleHandDrawn = { viewModel.toggleHandDrawn() },
                    onTabSelected = { viewModel.selectTab(it) },
                    onTimeRangeSelect = { viewModel.selectTimeRange(it) },
                    onDismissTimeRange = { viewModel.dismissTimeRangeDropdown() }
                )
            }
            val onPostAction: (PostAction) -> Unit = { action ->
                when (action) {
                    is PostAction.PlayClick -> gameLauncher.choose(action.postId, uiState.posts.find { it.id == action.postId }?.pattern)
                    is PostAction.ProfileClick -> onNavigateToProfile(action.userId)
                    else -> viewModel.handlePostAction(action)
                }
            }

            if (isWideWindow()) {
                // Tablets, unfolded foldables and wide windows: post list on the left, the picked post's
                // card on the right (same as the iOS two-pane Explore).
                val selectedPost = uiState.posts.firstOrNull { it.id == selectedPostId } ?: uiState.posts.firstOrNull()
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.width(ListPaneWidth).fillMaxHeight()) {
                        filterRow()
                        PullToRefreshBox(
                            isRefreshing = uiState.isRefreshing,
                            onRefresh = viewModel::refresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 88.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                feedItems(uiState, viewModel::refresh) { post ->
                                    PostRow(
                                        post = post,
                                        isSelected = post.id == selectedPost?.id,
                                        onClick = { selectedPostId = post.id }
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(BorderDark)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (selectedPost != null) {
                            key(selectedPost.id) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = ReadableWidth)
                                        .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 88.dp)
                                ) {
                                    PostCard(
                                        post = selectedPost,
                                        showFollowButton = uiState.showsFollow(selectedPost),
                                        onAction = onPostAction
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                filterRow()

                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = viewModel::refresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 18.dp,
                            end = 18.dp,
                            top = 16.dp,
                            bottom = 88.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        feedItems(uiState, viewModel::refresh) { post ->
                            PostCard(
                                post = post,
                                showFollowButton = uiState.showsFollow(post),
                                onAction = onPostAction
                            )
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onNavigateToCrafting,
            expanded = isFabExpanded,
            icon = { Icon(Icons.Filled.Brush, contentDescription = null) },
            text = {
                Text(
                    text = stringResource(R.string.common_create),
                    fontFamily = AppFont,
                    fontWeight = FontWeight.Bold
                )
            },
            containerColor = PurpleAccent,
            contentColor = OnAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                // One label whether the text is shown or collapsed (it is hidden while animating).
                .clearAndSetSemantics {
                    contentDescription = createLabel
                    role = Role.Button
                    onClick { onNavigateToCrafting(); true }
                }
        )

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
                CommentsSheetContent(puzzleId = uiState.activeCommentPostId!!, onSignIn = { viewModel.closeComments(); onNavigateToSignIn() }, onNavigateToProfile = { viewModel.closeComments(); onNavigateToProfile(it) })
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
                        onAddToPlaylist = { viewModel.openPlaylistDialog() },
                        onGoToProfile = {
                            viewModel.closeMenu()
                            activePost.authorId?.let(onNavigateToProfile)
                        },
                        onReport = if (activePost.isOwn(uiState.myUserId)) null else ({ reportingPostId = activePost.id; viewModel.closeMenu() }),
                        onDelete = if (activePost.isOwn(uiState.myUserId)) ({ deletingPost = activePost; viewModel.closeMenu() }) else null,
                        onBlock = activePost.authorId?.takeIf { it != uiState.myUserId }?.let {
                            { blockingPost = activePost; viewModel.closeMenu() }
                        },
                        onDownload = { viewModel.downloadPuzzle(activePost.id) },
                        onUseAsAvatar = if (activePost.canBeAvatar(uiState.myUserId)) ({ viewModel.useAsAvatar(activePost.id) }) else null,
                    )
                }
            }
        }

        reportingPostId?.let { postId ->
            ReportReasonDialog(
                onPick = { reason -> viewModel.reportPost(postId, reason); reportingPostId = null },
                onDismiss = { reportingPostId = null },
            )
        }
        blockingPost?.let { post ->
            BlockConfirmDialog(
                username = authorName(post.author),
                onConfirm = { viewModel.blockAuthor(post.id); blockingPost = null },
                onDismiss = { blockingPost = null },
            )
        }
        LaunchedEffect(uiState.notice) {
            val notice = uiState.notice ?: return@LaunchedEffect
            if (notice == FeedNotice.DOWNLOAD_PRO) openPremium()
            else Toast.makeText(context, notice.messageRes(), Toast.LENGTH_SHORT).show()
            viewModel.dismissNotice()
        }

        if (uiState.showSignInPrompt) {
            AlertDialog(
                onDismissRequest = viewModel::dismissSignInPrompt,
                containerColor = SurfaceDark,
                title = { Text(stringResource(R.string.feed_sign_in_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
                text = { Text(stringResource(R.string.feed_sign_in_message), color = TextMuted, fontFamily = AppFont) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissSignInPrompt(); onNavigateToSignIn() }) {
                        Text(stringResource(R.string.crafting_publish_sign_in_button), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissSignInPrompt) {
                        Text(stringResource(R.string.common_not_now), color = TextMuted, fontFamily = AppFont)
                    }
                },
            )
        }

        deletingPost?.let { post ->
            DeletePostDialog(post.title, onConfirm = { viewModel.deletePost(post.id); deletingPost = null }, onDismiss = { deletingPost = null })
        }
        uiState.activePlaylistPostId?.let { puzzleId ->
            AddToPlaylistDialog(puzzleId = puzzleId, onDismiss = { viewModel.closePlaylistDialog() })
        }
    }
}

/** Loading, error and empty states; the posts otherwise. */
private fun LazyListScope.feedItems(
    uiState: FeedUiState,
    onRetry: () -> Unit,
    post: @Composable (PostItem) -> Unit
) {
    if (uiState.isLoading) {
        item {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NeonCyan)
            }
        }
    } else if (uiState.error != null) {
        item {
            ErrorState(uiState.error!!, where = ErrorContext.FEED, onRetry = onRetry)
        }
    } else if (uiState.posts.isEmpty()) {
        item {
            val isFollowing = uiState.selectedTab == FeedTab.FOLLOWING
            if (uiState.handDrawnOnly) EmptyState(
                icon = Icons.Filled.Brush,
                title = stringResource(R.string.feed_empty_hand),
                body = stringResource(R.string.feed_empty_hand_body),
            ) else EmptyState(
                icon = if (isFollowing) Icons.Rounded.Group else Icons.Rounded.GridOn,
                title = stringResource(if (isFollowing) R.string.feed_empty_following else R.string.feed_empty),
                body = stringResource(if (isFollowing) R.string.feed_empty_following_body else R.string.feed_empty_body),
            )
        }
    } else {
        items(uiState.entries, key = { it.key }) { entry ->
            when (entry) {
                is FeedEntry.Post -> post(entry.post)
                is FeedEntry.NativeAd -> NativeAdCard(slot = entry.slot)
            }
        }
        if (uiState.isLoadingMore) {
            item(key = "loading-more") {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonCyan)
                }
            }
        }
    }
}

@Composable
private fun FeedFilterRow(
    selectedTab: FeedTab,
    selectedTimeRange: TimeRange,
    showTimeRangeDropdown: Boolean,
    handDrawnOnly: Boolean,
    onToggleHandDrawn: () -> Unit,
    onTabSelected: (FeedTab) -> Unit,
    onTimeRangeSelect: (TimeRange) -> Unit,
    onDismissTimeRange: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // First in the row: real pixel art is what Explore is for (D§10). Combines with any tab.
        HandDrawnChip(isOn = handDrawnOnly, onClick = onToggleHandDrawn)
        FeedTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            val supportsTimeRange = tab == FeedTab.LATEST || tab == FeedTab.MOST_LIKED

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) NeonCyan else SurfaceDark)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) NeonCyan else BorderDark,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .rippleClickable(Role.Tab) { onTabSelected(tab) }
                    .semantics { selected = isSelected }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tab.label(),
                        color = if (isSelected) BackgroundDark else TextMuted,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = AppFont
                    )
                    if (supportsTimeRange) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = if (isSelected) BackgroundDark else TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (isSelected && supportsTimeRange) {
                    DropdownMenu(
                        expanded = showTimeRangeDropdown,
                        onDismissRequest = onDismissTimeRange,
                        modifier = Modifier
                            .background(SurfaceDark)
                            .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                            .width(160.dp)
                    ) {
                        TimeRange.entries.forEach { range ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = range.label(),
                                        color = if (range == selectedTimeRange) NeonCyan else TextPrimary,
                                        fontFamily = AppFont,
                                        fontSize = 14.sp,
                                        fontWeight = if (range == selectedTimeRange) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                onClick = { onTimeRangeSelect(range) },
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .semantics { selected = range == selectedTimeRange }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HandDrawnChip(isOn: Boolean, onClick: () -> Unit) {
    val content = if (isOn) OnAccent else TextPrimary
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isOn) PurpleAccent else SurfaceDark)
            .border(1.dp, PurpleAccent, RoundedCornerShape(20.dp))
            .rippleClickable(Role.Checkbox) { onClick() }
            .semantics { toggleableState = ToggleableState(isOn) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (isOn) Icons.Rounded.Check else Icons.Filled.Brush, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(R.string.feed_filter_hand),
            color = content,
            fontSize = 13.sp,
            fontWeight = if (isOn) FontWeight.Bold else FontWeight.Medium,
            fontFamily = AppFont,
        )
    }
}

@Composable
private fun LazyListState.isScrollingUp(): Boolean {
    var previousIndex by remember(this) { mutableIntStateOf(firstVisibleItemIndex) }
    var previousScrollOffset by remember(this) { mutableIntStateOf(firstVisibleItemScrollOffset) }

    return remember(this) {
        derivedStateOf {
            if (previousIndex != firstVisibleItemIndex) {
                previousIndex > firstVisibleItemIndex
            } else {
                previousScrollOffset >= firstVisibleItemScrollOffset
            }.also {
                previousIndex = firstVisibleItemIndex
                previousScrollOffset = firstVisibleItemScrollOffset
            }
        }
    }.value
}