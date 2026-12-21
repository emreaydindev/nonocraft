package com.neilb.nonocraft.presentation.screens.settings.subscreens.blocked

import com.neilb.nonocraft.presentation.text.authorHandle
import android.widget.Toast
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.components.UserAvatar
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.text.authorName
import com.neilb.nonocraft.presentation.text.message
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import org.koin.androidx.compose.koinViewModel

/** Settings › Blocked users (D§12). */
@Composable
fun BlockedUsersScreen(onNavigateBack: () -> Unit, viewModel: BlockedUsersViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(state.actionFailed) {
        if (state.actionFailed) {
            Toast.makeText(context, R.string.action_failed, Toast.LENGTH_SHORT).show()
            viewModel.dismissActionFailed()
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(BackgroundDark)) {
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = TextPrimary)
            }
            Text(
                stringResource(R.string.settings_blocked_users), color = TextPrimary, fontSize = 20.sp,
                fontWeight = FontWeight.Bold, fontFamily = AppFont, modifier = Modifier.semantics { heading() },
            )
        }
        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = NeonCyan) }
            state.error != null -> Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(state.error!!.message(), color = DangerRed, fontFamily = AppFont, textAlign = TextAlign.Center)
                TextButton(onClick = viewModel::load) { Text(stringResource(R.string.common_retry_short), color = NeonCyan, fontFamily = AppFont) }
            }
            state.users.isEmpty() -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.blocked_users_empty), color = TextMuted, fontFamily = AppFont, textAlign = TextAlign.Center)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 18.dp, end = 18.dp, top = 8.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items(state.users, key = { it.id }) { user ->
                    val name = authorName(user.username)
                    DashboardCard(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp), cornerRadius = 16) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            UserAvatar(puzzleId = user.avatarPuzzleId, name = name, size = 44.dp)
                            Text(
                                authorHandle(name), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { viewModel.unblock(user.id) }, enabled = user.id !in state.pending) {
                                Text(stringResource(R.string.profile_unblock), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                if (state.canLoadMore) {
                    item {
                        LaunchedEffect(state.users.size) { viewModel.loadMore() }
                        CircularProgressIndicator(color = NeonCyan)
                    }
                }
            }
        }
    }
}
