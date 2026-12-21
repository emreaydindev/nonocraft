package com.neilb.nonocraft.presentation.screens.leaderboard

import com.neilb.nonocraft.presentation.text.authorHandle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.R
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.model.LeaderboardEntry
import com.neilb.nonocraft.domain.model.LeaderboardTab
import com.neilb.nonocraft.presentation.components.PuzzleAvatar
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.text.ErrorContext
import com.neilb.nonocraft.presentation.text.message
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.koin.androidx.compose.koinViewModel

/** Medal colours for places 1–3 (gold, silver, bronze). */
private val Silver = Color(0xFFC9D1D9)
private val Bronze = Color(0xFFD08A4E)

fun medalColor(place: Int?): Color? = when (place) {
    1 -> GameGold
    2 -> Silver
    3 -> Bronze
    else -> null
}

@Composable
fun LeaderboardTab.label(): String = stringResource(
    when (this) {
        LeaderboardTab.WEEKLY -> R.string.leaderboard_tab_weekly
        LeaderboardTab.MONTHLY -> R.string.leaderboard_tab_monthly
        LeaderboardTab.ALL_TIME -> R.string.leaderboard_tab_all_time
        LeaderboardTab.FOLLOWING -> R.string.leaderboard_tab_following
    }
)

/** Leaderboards (D§9): Weekly, Monthly, All-time, Following; your own row pinned at the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardScreen(
    onNavigateBack: () -> Unit,
    onNavigateToProfile: (String) -> Unit,
    onNavigateToSignIn: () -> Unit,
    viewModel: LeaderboardViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(listState, uiState.tab) {
        listState.scrollToItem(0)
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
                    text = stringResource(R.string.leaderboard_title),
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
            }

            TabRow(selected = uiState.tab, onSelect = viewModel::selectTab)
            ResetLine(uiState)

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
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
                            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (uiState.entries.isEmpty() || (uiState.tab == LeaderboardTab.FOLLOWING && uiState.entries.all { it.isSelf })) {
                                item { EmptyNote(uiState, onNavigateToSignIn) }
                            }
                            items(uiState.entries, key = { it.id }) { entry ->
                                RankRow(entry, uiState, onOpen = { onNavigateToProfile(entry.id) })
                            }
                            if (uiState.isLoadingMore) {
                                item { CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(28.dp)) }
                            }
                        }
                    }
                }
            }

            val me = uiState.me
            if (!uiState.isLoading && uiState.error == null && me != null && uiState.showPinnedMe) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BackgroundDark.copy(alpha = 0.92f))
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    RankRow(me, uiState, pinned = true, onOpen = { onNavigateToProfile(me.id) })
                }
            } else {
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun TabRow(selected: LeaderboardTab, onSelect: (LeaderboardTab) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LeaderboardTab.entries.forEach { tab ->
            val isSelected = tab == selected
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) NeonCyan else SurfaceDark)
                    .border(1.dp, if (isSelected) NeonCyan else BorderDark, RoundedCornerShape(20.dp))
                    .rippleClickable(Role.Tab) { onSelect(tab) }
                    .semantics { this.selected = isSelected }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = tab.label(),
                    color = if (isSelected) BackgroundDark else TextMuted,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontFamily = AppFont,
                )
            }
        }
    }
}

/** "Resets in 2d 5h" under the tabs for weekly/monthly boards. */
@Composable
private fun ResetLine(state: LeaderboardUiState) {
    val days = state.resetDays ?: return
    val hours = state.resetHours ?: 0
    if (state.isLoading) return
    val text = if (days == 0 && hours == 0) stringResource(R.string.leaderboard_resets_soon)
        else stringResource(R.string.leaderboard_resets_in, days, hours)
    val speech = if (days == 0 && hours == 0) text else stringResource(R.string.leaderboard_resets_in_a11y, days, hours)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp).clearAndSetSemantics { contentDescription = speech },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
        Text(text, color = TextMuted, fontSize = 12.sp, fontFamily = AppFont)
    }
}

@Composable
private fun EmptyNote(state: LeaderboardUiState, onSignIn: () -> Unit) {
    val following = state.tab == LeaderboardTab.FOLLOWING
    Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp).padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(
                when {
                    following && state.isGuest -> R.string.leaderboard_guest_following
                    following -> R.string.leaderboard_empty_following
                    else -> R.string.leaderboard_empty
                }
            ),
            color = TextMuted, fontFamily = AppFont, textAlign = TextAlign.Center,
        )
        if (following && state.isGuest) {
            Button(onClick = onSignIn, colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = BackgroundDark)) {
                Text(stringResource(R.string.link_account_button), fontFamily = AppFont, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RankRow(entry: LeaderboardEntry, state: LeaderboardUiState, onOpen: () -> Unit, pinned: Boolean = false) {
    val medal = medalColor(entry.rank)
    val rankText = entry.rank?.let { "$it" } ?: "–"
    val starsSpeech = pluralStringResource(R.plurals.playground_stars_a11y, entry.stars, entry.stars)
    val rankSpeech = entry.rank?.let { stringResource(R.string.leaderboard_rank_a11y, it) } ?: stringResource(R.string.leaderboard_unranked)
    val youLabel = stringResource(R.string.profile_you)
    val badgeSpeech = entry.weeklyBadge?.let { stringResource(R.string.weekly_badge_a11y, it) }
    val speech = listOfNotNull(rankSpeech, "@${entry.username}", youLabel.takeIf { entry.isSelf }, starsSpeech, badgeSpeech).joinToString(", ")
    DashboardCard(
        modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
        cornerRadius = 16,
        borderColor = when {
            entry.isSelf -> NeonCyan.copy(alpha = if (pinned) 0.9f else 0.6f)
            medal != null -> medal.copy(alpha = 0.5f)
            else -> BorderDark
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .rippleClickable(Role.Button, onOpen)
                .clearAndSetSemantics { contentDescription = speech }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(medal?.copy(alpha = 0.18f) ?: SurfaceDark),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    rankText,
                    color = medal ?: TextPrimary,
                    fontSize = if (rankText.length > 3) 11.sp else 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    maxLines = 1,
                )
            }
            PuzzleAvatar(avatar = state.avatarOf(entry), name = entry.username, size = 40.dp, accent = if (entry.isPremium) GameGold else NeonCyan)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    authorHandle(entry.username),
                    color = if (entry.isPremium) GameGold else TextPrimary,
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (entry.isSelf) Text(youLabel, color = NeonCyan, fontSize = 12.sp, fontFamily = AppFont)
                    entry.weeklyBadge?.let { WeeklyBadge(it) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.Star, contentDescription = null, tint = GameGold, modifier = Modifier.size(16.dp))
                Text("${entry.stars}", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
            }
        }
    }
}

/** Last week's top-3 badge (D§9): a small medal pill, worn this week. Reads as text for screen readers. */
@Composable
fun WeeklyBadge(place: Int, modifier: Modifier = Modifier) {
    val color = medalColor(place) ?: return
    val speech = stringResource(R.string.weekly_badge_a11y, place)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .semantics { contentDescription = speech }
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Text(stringResource(R.string.weekly_badge_label, place), color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont, maxLines = 1)
    }
}
