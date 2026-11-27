package com.neilb.nonocraft.presentation.screens.settings.subscreens.notifications

import androidx.compose.foundation.selection.toggleable
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.theme.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.common.showToast
import com.neilb.nonocraft.domain.model.NotificationPreferences
import com.neilb.nonocraft.presentation.text.toMessage
import org.koin.androidx.compose.koinViewModel

@Composable
fun NotificationSettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: NotificationSettingsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Shown until the server answered; a failed load leaves them off and greyed out.
    val prefs = state.preferences ?: NotificationPreferences()
    val enabled = state.canEdit

    // A failed change: the switch already went back; say why.
    LaunchedEffect(state.error, state.preferences != null) {
        val error = state.error ?: return@LaunchedEffect
        if (state.preferences != null) {
            context.showToast(error.toMessage(context))
            viewModel.dismissError()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(BackgroundDark).navigationBarsPadding()) {
        GridBackground()

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = TextPrimary)
                }
                Text(stringResource(R.string.settings_notifications), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont, modifier = Modifier.semantics { heading() })
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                when {
                    state.needsSignIn -> NotificationNote(stringResource(R.string.notif_sign_in))
                    state.preferences == null && state.error != null -> {
                        NotificationNote(stringResource(R.string.notif_load_failed))
                        TextButton(onClick = viewModel::load) {
                            Text(stringResource(R.string.common_retry_short), color = NeonCyan, fontFamily = AppFont)
                        }
                    }
                }
                if (state.isLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = NeonCyan, trackColor = SurfaceVariantDark)
                }
                DashboardCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20) {
                    Column {
                        NotificationSwitchRow(stringResource(R.string.notif_daily), prefs.dailyReminder, enabled, viewModel::setDailyReminder)
                        HorizontalDivider(color = BorderDark, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        NotificationSwitchRow(stringResource(R.string.notif_followers), prefs.newFollowers, enabled, viewModel::setNewFollowers)
                        HorizontalDivider(color = BorderDark, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        NotificationSwitchRow(stringResource(R.string.notif_likes_comments), prefs.likesAndComments, enabled, viewModel::setLikesAndComments)
                        HorizontalDivider(color = BorderDark, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        NotificationSwitchRow(stringResource(R.string.notif_announcements), prefs.announcements, enabled, viewModel::setAnnouncements)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationNote(text: String) {
    Text(text, color = TextMuted, fontSize = 14.sp, fontFamily = AppFont, modifier = Modifier.padding(horizontal = 4.dp))
}

@Composable
private fun NotificationSwitchRow(label: String, isChecked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isChecked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Takes the free width and wraps, so the switch never gets pushed off the card.
        Text(
            label,
            color = if (enabled) TextPrimary else TextMuted,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = AppFont,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Switch(
            checked = isChecked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = BackgroundDark,
                checkedTrackColor = NeonCyan,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = SurfaceVariantDark,
                uncheckedBorderColor = BorderDark
            )
        )
    }
}