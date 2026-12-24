package com.neilb.nonocraft.presentation.screens.dashboard.account

import com.neilb.nonocraft.presentation.components.PullToReload
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.rounded.Edit
import com.neilb.nonocraft.presentation.theme.OnNeon
import com.neilb.nonocraft.presentation.screens.leaderboard.WeeklyBadge
import com.neilb.nonocraft.presentation.text.uppercaseForDisplay
import androidx.compose.ui.semantics.contentDescription
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.neilb.nonocraft.domain.model.FollowListKind
import com.neilb.nonocraft.presentation.components.ProfileStat
import com.neilb.nonocraft.presentation.components.ProfileStatsRow
import com.neilb.nonocraft.presentation.components.PuzzleAvatar
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koin.androidx.compose.koinViewModel
import com.neilb.nonocraft.presentation.screens.auth.components.PrimaryAuthButton
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.PurpleAccent
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary

@Composable
fun AccountScreen(
    onNavigateToPremium: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToCrafting: () -> Unit,
    hasGoldHighlight: Boolean = true,
    onNavigateToAuthGateway: () -> Unit,
    onNavigateToProfile: (String) -> Unit = {},
    onNavigateToFollowList: (userId: String, kind: FollowListKind) -> Unit = { _, _ -> },
    viewModel: AccountViewModel = koinViewModel()
) {

    val uiState by viewModel.uiState.collectAsState()
    // Follows and likes elsewhere change the numbers: fetch fresh ones each time the tab shows.
    LaunchedEffect(Unit) { viewModel.refresh() }
    var picksAvatar by rememberSaveable { mutableStateOf(false) }
    if (picksAvatar) AvatarPickerSheet(onDismiss = { picksAvatar = false }, onDraw = { picksAvatar = false; onNavigateToCrafting() })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark),
    ) {
        GridBackground()

        PullToReload(viewModel::reloadAll, Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 16.dp, bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.account_title),
                color = TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFont,
                modifier = Modifier
                    .padding(bottom = 16.dp, top = 16.dp)
                    .semantics { heading() }
            )

            DashboardCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24
            ) {
                ProfileHeader(
                    uiState = uiState,
                    onNavigateToAuthGateway = onNavigateToAuthGateway,
                    onEditAvatar = { if (uiState.isGuest) onNavigateToAuthGateway() else picksAvatar = true },
                    onFollowList = { kind -> uiState.userId?.let { onNavigateToFollowList(it, kind) } },
                )
            }

            Spacer(Modifier.height(24.dp))

            uiState.userId?.let { myId ->
                MenuRow(
                    icon = Icons.Rounded.Person,
                    iconColor = NeonCyan,
                    label = stringResource(R.string.account_view_public_profile),
                    onClick = { onNavigateToProfile(myId) },
                )
                Spacer(Modifier.height(8.dp))
            }
            MenuRow(
                icon = Icons.Rounded.WorkspacePremium,
                iconColor = GameGold,
                label = stringResource(if (uiState.isPro) R.string.premium_active_title else R.string.account_go_premium),
                onClick = onNavigateToPremium,
            )
            Spacer(Modifier.height(8.dp))
            MenuRow(
                icon = Icons.Rounded.Settings,
                iconColor = TextSecondary,
                label = stringResource(R.string.common_settings),
                onClick = onNavigateToSettings,
            )
        }
        }
    }
}

@Composable
private fun ProfileHeader(
    uiState: AccountUiState,
    onEditAvatar: () -> Unit,
    onNavigateToAuthGateway: () -> Unit,
    onFollowList: (FollowListKind) -> Unit,
) {
    val editAvatarLabel = stringResource(R.string.account_edit_avatar)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .rippleClickable(onEditAvatar)
                .clearAndSetSemantics { contentDescription = editAvatarLabel },
        ) {
            PuzzleAvatar(
                avatar = uiState.avatar,
                name = if (uiState.isGuest) "?" else uiState.username.removePrefix("@").ifEmpty { "N" },
                size = 80.dp,
                accent = if (uiState.isPro) GameGold else NeonCyan,
            )
            if (!uiState.isGuest) Box(
                modifier = Modifier.align(Alignment.BottomEnd).size(26.dp).clip(CircleShape).background(NeonCyan),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Edit, contentDescription = null, tint = OnNeon, modifier = Modifier.size(15.dp)) }
        }

        Spacer(Modifier.height(12.dp))

        if (uiState.isGuest) {
            Text(stringResource(R.string.account_guest_user), color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.account_guest_hint), color = TextMuted, fontSize = 13.sp, fontFamily = AppFont)
            Spacer(Modifier.height(16.dp))
            PrimaryAuthButton(text = stringResource(R.string.account_sign_in_or_up), onClick = onNavigateToAuthGateway)
        } else {
            Text(uiState.username, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
            uiState.weeklyBadge?.let { WeeklyBadge(it, Modifier.padding(top = 6.dp)) }
            Spacer(Modifier.height(4.dp))
            Text(uiState.bio ?: stringResource(R.string.common_bio_placeholder), color = TextMuted, fontSize = 14.sp, fontFamily = AppFont)
            uiState.stats?.let { stats ->
                ProfileStatsRow(
                    modifier = Modifier.padding(top = 20.dp),
                    stats = listOf(
                        ProfileStat(stats.puzzles, stringResource(R.string.profile_stat_puzzles)),
                        ProfileStat(stats.likes, stringResource(R.string.profile_stat_likes)),
                        ProfileStat(stats.followers, stringResource(R.string.profile_stat_followers)) { onFollowList(FollowListKind.FOLLOWERS) },
                        ProfileStat(stats.following, stringResource(R.string.profile_stat_following)) { onFollowList(FollowListKind.FOLLOWING) },
                    ),
                )
            }
        }
    }
}


@Composable
private fun MenuRow(
    icon: ImageVector,
    iconColor: Color,
    label: String,
    onClick: () -> Unit,
    backgroundColor: Color = SurfaceDark,
    borderColor: Color = BorderDark,
    textColor: Color = TextPrimary,
) {
    DashboardCard(
        modifier = Modifier
            .fillMaxWidth()
            .rippleClickable(onClick),
        backgroundColor = backgroundColor,
        borderColor = borderColor,
        cornerRadius = 14,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
                )
                Text(label, color = textColor, fontSize = 14.sp, fontWeight = FontWeight.Medium, fontFamily = AppFont)
            }
            Text("›", color = TextMuted, fontSize = 20.sp, modifier = Modifier.clearAndSetSemantics { })
        }
    }
}