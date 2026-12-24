package com.neilb.nonocraft.presentation.screens.profile

import com.neilb.nonocraft.presentation.components.EmptyState
import androidx.compose.material.icons.rounded.Brush
import com.neilb.nonocraft.presentation.components.ErrorPage
import com.neilb.nonocraft.presentation.components.DeletePostDialog
import com.neilb.nonocraft.presentation.model.isOwn
import com.neilb.nonocraft.presentation.text.authorHandle
import com.neilb.nonocraft.presentation.model.canBeAvatar
import com.neilb.nonocraft.presentation.text.messageRes
import com.neilb.nonocraft.presentation.screens.leaderboard.WeeklyBadge

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.FollowListKind
import com.neilb.nonocraft.presentation.components.AddToPlaylistDialog
import com.neilb.nonocraft.presentation.components.BlockConfirmDialog
import com.neilb.nonocraft.presentation.components.CommentsSheetContent
import com.neilb.nonocraft.presentation.components.PostAction
import com.neilb.nonocraft.presentation.components.PostCard
import com.neilb.nonocraft.presentation.components.PostMenuSheetContent
import com.neilb.nonocraft.presentation.components.ProfileStat
import com.neilb.nonocraft.presentation.components.ProfileStatsRow
import com.neilb.nonocraft.presentation.components.PuzzleAvatar
import com.neilb.nonocraft.presentation.components.ReportReasonDialog
import com.neilb.nonocraft.presentation.model.PostItem
import com.neilb.nonocraft.presentation.navigation.LocalGameLauncher
import com.neilb.nonocraft.presentation.navigation.LocalOpenPremium
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedNotice
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.koin.androidx.compose.koinViewModel

/** A player's public profile; the ViewModel reads `userId` from the navigation route. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onNavigateBack: () -> Unit,
    onNavigateToCrafting: () -> Unit,
    onNavigateToFollowList: (userId: String, kind: FollowListKind) -> Unit,
    onNavigateToSignIn: () -> Unit,
    onNavigateToProfile: (String) -> Unit,
    viewModel: ProfileViewModel = koinViewModel(),
) {
    val gameLauncher = LocalGameLauncher.current
    val openPremium = LocalOpenPremium.current
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var reportingPostId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingPost by remember { mutableStateOf<PostItem?>(null) }
    var confirmBlock by remember { mutableStateOf(false) }
    val name = uiState.profile?.username.orEmpty()

    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 3
        }.distinctUntilChanged().filter { it }.collect { viewModel.loadMore() }
    }

    Box(modifier = Modifier.fillMaxSize().background(BackgroundDark)) {
        GridBackground()

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = TextPrimary)
                }
                Text(
                    text = stringResource(R.string.profile_title),
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    modifier = Modifier.semantics { heading() },
                )
            }

            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = NeonCyan) }
                uiState.profile == null ->
                    ErrorPage(uiState.error ?: com.neilb.nonocraft.common.ErrorCode.UNKNOWN, onRetry = viewModel::retry)
                else -> PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = viewModel::refresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 18.dp, end = 18.dp, top = 16.dp,
                            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        item {
                            ProfileHeaderCard(
                                uiState = uiState,
                                onFollow = viewModel::toggleFollow,
                                onUnblock = viewModel::unblock,
                                onFollowList = { kind -> onNavigateToFollowList(uiState.userId, kind) },
                            )
                        }
                        if (uiState.isBlocked) {
                            item { CenteredNote(stringResource(R.string.profile_blocked)) }
                        } else if (uiState.posts.isEmpty() && uiState.isOwnProfile) {
                            item {
                                EmptyState(
                                    icon = Icons.Rounded.Brush,
                                    title = stringResource(R.string.profile_create_title),
                                    body = stringResource(R.string.profile_create_body),
                                    action = stringResource(R.string.profile_create_action),
                                    onAction = onNavigateToCrafting,
                                )
                            }
                        } else if (uiState.posts.isEmpty()) {
                            item { CenteredNote(stringResource(R.string.profile_empty_puzzles)) }
                        }
                        items(uiState.posts, key = { it.id }) { post ->
                            Box(modifier = Modifier.widthIn(max = ContentMaxWidth)) {
                                PostCard(
                                    post = post,
                                    showFollowButton = false,
                                    onAction = { action ->
                                        when (action) {
                                            is PostAction.PlayClick -> gameLauncher.choose(action.postId, post.pattern)
                                            // Already on this creator's profile.
                                            is PostAction.ProfileClick -> {}
                                            else -> viewModel.handlePostAction(action)
                                        }
                                    },
                                )
                            }
                        }
                        if (uiState.isLoadingMore) {
                            item { CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(28.dp)) }
                        }
                    }
                }
            }
        }

        if (uiState.activeCommentPostId != null) {
            ModalBottomSheet(
                onDismissRequest = viewModel::closeComments,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = BackgroundDark,
                dragHandle = { SheetHandle() },
            ) {
                CommentsSheetContent(puzzleId = uiState.activeCommentPostId!!, onSignIn = { viewModel.closeComments(); onNavigateToSignIn() }, onNavigateToProfile = { viewModel.closeComments(); if (it != uiState.userId) onNavigateToProfile(it) })
            }
        }

        if (uiState.activeMenuPostId != null) {
            val activePost: PostItem? = uiState.posts.find { it.id == uiState.activeMenuPostId }
            ModalBottomSheet(
                onDismissRequest = viewModel::closeMenu,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = BackgroundDark,
                dragHandle = { SheetHandle() },
            ) {
                if (activePost != null) {
                    PostMenuSheetContent(
                        post = activePost,
                        onPlay = { viewModel.closeMenu(); gameLauncher.choose(activePost.id, activePost.pattern) },
                        onAddToPlaylist = viewModel::openPlaylistDialog,
                        onGoToProfile = viewModel::closeMenu,
                        onReport = if (activePost.isOwn(uiState.myUserId)) null else ({ reportingPostId = activePost.id; viewModel.closeMenu() }),
                        onDelete = if (activePost.isOwn(uiState.myUserId)) ({ deletingPost = activePost; viewModel.closeMenu() }) else null,
                        onBlock = if (uiState.isOwnProfile) null else ({ confirmBlock = true; viewModel.closeMenu() }),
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
        if (confirmBlock) {
            BlockConfirmDialog(
                username = name,
                onConfirm = { viewModel.blockUser(); confirmBlock = false },
                onDismiss = { confirmBlock = false },
            )
        }
        LaunchedEffect(uiState.notice) {
            val notice = uiState.notice ?: return@LaunchedEffect
            if (notice == FeedNotice.DOWNLOAD_PRO) openPremium()
            else Toast.makeText(context, notice.messageRes(), Toast.LENGTH_SHORT).show()
            viewModel.dismissNotice()
        }
        if (uiState.showSignInPrompt) {
            SignInPrompt(onSignIn = { viewModel.dismissSignInPrompt(); onNavigateToSignIn() }, onDismiss = viewModel::dismissSignInPrompt)
        }
        deletingPost?.let { post ->
            DeletePostDialog(post.title, onConfirm = { viewModel.deletePost(post.id); deletingPost = null }, onDismiss = { deletingPost = null })
        }
        uiState.activePlaylistPostId?.let { puzzleId ->
            AddToPlaylistDialog(puzzleId = puzzleId, onDismiss = viewModel::closePlaylistDialog)
        }
    }
}

private val ContentMaxWidth = 640.dp

@Composable
private fun ProfileHeaderCard(
    uiState: ProfileUiState,
    onFollow: () -> Unit,
    onUnblock: () -> Unit,
    onFollowList: (FollowListKind) -> Unit,
) {
    val profile = uiState.profile ?: return
    DashboardCard(modifier = Modifier.fillMaxWidth().widthIn(max = ContentMaxWidth), cornerRadius = 24) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Pro players get the gold highlight (D§: Pro perks).
            PuzzleAvatar(avatar = uiState.visibleAvatar, name = profile.username, size = 80.dp, accent = if (profile.isPremium) GameGold else NeonCyan)
            Text(
                text = authorHandle(profile.username),
                color = if (profile.isPremium) GameGold else TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFont,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
            profile.weeklyBadge?.let { WeeklyBadge(it, Modifier.padding(top = 6.dp)) }
            if (!uiState.isBlocked && (profile.bio != null || uiState.isOwnProfile)) Text(
                text = profile.bio ?: stringResource(R.string.common_bio_placeholder),
                color = TextMuted,
                fontSize = 14.sp,
                fontFamily = AppFont,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp),
            )
            ProfileStatsRow(
                modifier = Modifier.padding(top = 20.dp),
                stats = listOf(
                    ProfileStat(profile.postsCount, stringResource(R.string.profile_stat_puzzles)),
                    ProfileStat(profile.likesCount, stringResource(R.string.profile_stat_likes)),
                    ProfileStat(profile.followersCount, stringResource(R.string.profile_stat_followers)) { onFollowList(FollowListKind.FOLLOWERS) },
                    ProfileStat(profile.followingCount, stringResource(R.string.profile_stat_following)) { onFollowList(FollowListKind.FOLLOWING) },
                ),
            )
            when {
                uiState.isBlocked -> OutlinedButton(onClick = onUnblock, modifier = Modifier.padding(top = 20.dp)) {
                    Text(stringResource(R.string.profile_unblock), color = TextPrimary, fontFamily = AppFont)
                }
                uiState.showsFollowButton -> {
                    val following = profile.isFollowing
                    Button(
                        onClick = onFollow,
                        enabled = !uiState.isFollowPending,
                        modifier = Modifier.padding(top = 20.dp).widthIn(min = 160.dp),
                        // "Following" is the quiet state: outlined, so it still reads as a button on the card.
                        border = if (following) BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)) else null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (following) SurfaceDark else NeonCyan,
                            contentColor = if (following) TextPrimary else BackgroundDark,
                            disabledContainerColor = if (following) SurfaceDark else NeonCyan.copy(alpha = 0.6f),
                            disabledContentColor = if (following) TextPrimary else BackgroundDark,
                        ),
                    ) {
                        Text(
                            stringResource(if (following) R.string.post_following else R.string.post_follow),
                            fontFamily = AppFont,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredNote(text: String) {
    Text(
        text = text,
        color = TextMuted,
        fontFamily = AppFont,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(24.dp),
    )
}

@Composable
private fun SheetHandle() {
    Box(
        modifier = Modifier
            .padding(vertical = 12.dp)
            .size(32.dp, 4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(BorderDark),
    )
}

@Composable
internal fun SignInPrompt(onSignIn: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text(stringResource(R.string.feed_sign_in_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.feed_sign_in_message), color = TextMuted, fontFamily = AppFont) },
        confirmButton = {
            TextButton(onClick = onSignIn) {
                Text(stringResource(R.string.crafting_publish_sign_in_button), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_not_now), color = TextMuted, fontFamily = AppFont) }
        },
    )
}
