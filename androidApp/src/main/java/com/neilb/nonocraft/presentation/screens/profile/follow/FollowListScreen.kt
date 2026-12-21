package com.neilb.nonocraft.presentation.screens.profile.follow

import com.neilb.nonocraft.presentation.components.EmptyState
import androidx.compose.material.icons.rounded.Group
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.neilb.nonocraft.presentation.text.authorHandle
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.R
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.model.FollowListKind
import com.neilb.nonocraft.domain.model.UserSummary
import com.neilb.nonocraft.presentation.components.PuzzleAvatar
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.screens.profile.SignInPrompt
import com.neilb.nonocraft.presentation.text.ErrorContext
import com.neilb.nonocraft.presentation.text.message
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.koin.androidx.compose.koinViewModel

/** Followers or following of a player; the ViewModel reads `userId` and `kind` from the route. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowListScreen(
    onNavigateBack: () -> Unit,
    onNavigateToProfile: (String) -> Unit,
    onNavigateToSignIn: () -> Unit,
    viewModel: FollowListViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    var hasShown by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(viewModel) {
        if (hasShown) viewModel.onReturn()
        hasShown = true
        onPauseOrDispose { }
    }

    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 5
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
                    text = stringResource(if (uiState.kind == FollowListKind.FOLLOWERS) R.string.follow_list_followers_title else R.string.follow_list_following_title),
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    modifier = Modifier.semantics { heading() },
                )
            }

            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = NeonCyan) }
                uiState.error != null -> Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text((uiState.error ?: ErrorCode.UNKNOWN).message(ErrorContext.GENERAL), color = DangerRed, fontFamily = AppFont, textAlign = TextAlign.Center)
                    TextButton(onClick = viewModel::retry) { Text(stringResource(R.string.common_retry_short), color = NeonCyan, fontFamily = AppFont) }
                }
                else -> PullToRefreshBox(isRefreshing = uiState.isRefreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 18.dp, end = 18.dp, top = 8.dp,
                            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (uiState.users.isEmpty()) {
                            item {
                                val isFollowers = uiState.kind == FollowListKind.FOLLOWERS
                                EmptyState(
                                    icon = Icons.Rounded.Group,
                                    title = stringResource(if (isFollowers) R.string.follow_list_empty_followers else R.string.follow_list_empty_following),
                                    body = stringResource(if (isFollowers) R.string.follow_list_empty_followers_body else R.string.follow_list_empty_following_body),
                                )
                            }
                        }
                        items(uiState.users, key = { it.id }) { user ->
                            UserRow(
                                user = user,
                                uiState = uiState,
                                onOpen = { onNavigateToProfile(user.id) },
                                onFollow = { viewModel.toggleFollow(user.id) },
                            )
                        }
                        if (uiState.isLoadingMore) {
                            item { CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(28.dp)) }
                        }
                    }
                }
            }
        }
        if (uiState.showSignInPrompt) {
            SignInPrompt(onSignIn = { viewModel.dismissSignInPrompt(); onNavigateToSignIn() }, onDismiss = viewModel::dismissSignInPrompt)
        }
    }
}

@Composable
private fun UserRow(user: UserSummary, uiState: FollowListUiState, onOpen: () -> Unit, onFollow: () -> Unit) {
    DashboardCard(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp), cornerRadius = 16) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f).rippleClickable(Role.Button, onOpen).semantics(mergeDescendants = true) { },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PuzzleAvatar(avatar = uiState.avatarOf(user), name = user.username, size = 44.dp, accent = if (user.isPremium) GameGold else NeonCyan)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        authorHandle(user.username),
                        color = if (user.isPremium) GameGold else TextPrimary,
                        fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    user.bio?.let {
                        Text(it, color = TextMuted, fontSize = 12.sp, fontFamily = AppFont, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (uiState.showsFollow(user)) {
                val following = user.isFollowing
                Button(
                    onClick = onFollow,
                    enabled = user.id !in uiState.pendingFollows,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    border = if (following) BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)) else null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (following) SurfaceVariantDark else NeonCyan,
                        contentColor = if (following) TextPrimary else BackgroundDark,
                        disabledContainerColor = if (following) SurfaceVariantDark else NeonCyan.copy(alpha = 0.6f),
                        disabledContentColor = if (following) TextPrimary else BackgroundDark,
                    ),
                ) {
                    Text(stringResource(if (following) R.string.post_following else R.string.post_follow), fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            } else {
                Text(stringResource(R.string.profile_you), color = TextMuted, fontSize = 12.sp, fontFamily = AppFont)
            }
        }
    }
}
