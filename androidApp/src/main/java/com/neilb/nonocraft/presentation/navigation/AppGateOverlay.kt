package com.neilb.nonocraft.presentation.navigation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.AppGate
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary

/**
 * Remote config gate (`/config`): force update and maintenance cover the whole app in a dialog that
 * can't be dismissed (above any screen's own dialogs); "update available" is a dismissible prompt.
 * Re-checks whenever the app comes back to the foreground.
 */
@Composable
fun AppGateOverlay(viewModel: AppViewModel) {
    val state by viewModel.gateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.checkRemoteConfig() }

    when (val g = state.gate) {
        AppGate.Open -> Unit
        is AppGate.UpdateAvailable -> AlertDialog(
            onDismissRequest = viewModel::dismissUpdate,
            containerColor = SurfaceDark,
            title = { Text(stringResource(R.string.app_gate_update_available_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.app_gate_update_available_body, g.latestVersion), color = TextMuted, fontFamily = AppFont) },
            confirmButton = {
                TextButton(onClick = { openStore(context, g.storeUrl) }) {
                    Text(stringResource(R.string.app_gate_update), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissUpdate) {
                    Text(stringResource(R.string.app_gate_later), color = TextMuted, fontFamily = AppFont)
                }
            },
        )
        is AppGate.UpdateRequired -> BlockingGate(
            icon = Icons.Rounded.SystemUpdate,
            title = stringResource(R.string.app_gate_update_required_title),
            body = stringResource(R.string.app_gate_update_required_body, g.minVersion),
            action = stringResource(R.string.app_gate_update),
            isBusy = false,
            onAction = { openStore(context, g.storeUrl) },
        )
        is AppGate.Maintenance -> BlockingGate(
            icon = Icons.Rounded.Build,
            title = stringResource(R.string.app_gate_maintenance_title),
            body = g.message.ifBlank { stringResource(R.string.app_gate_maintenance_body) },
            action = stringResource(R.string.common_retry_short),
            isBusy = state.isChecking,
            onAction = { viewModel.checkRemoteConfig(force = true) },
        )
    }
}

@Composable
private fun BlockingGate(
    icon: ImageVector,
    title: String,
    body: String,
    action: String,
    isBusy: Boolean,
    onAction: () -> Unit,
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundDark)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(Modifier.widthIn(max = 420.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(64.dp))
                Spacer(Modifier.height(24.dp))
                Text(
                    title, color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 24.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(12.dp))
                Text(body, color = TextMuted, fontFamily = AppFont, fontSize = 16.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(32.dp))
                Button(
                    onClick = onAction,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = BackgroundDark),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    if (isBusy) CircularProgressIndicator(color = BackgroundDark, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    else Text(action, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}

/** The store page from `/config`, else the Play Store app, else its web page. */
private fun openStore(context: Context, storeUrl: String?) {
    val candidates = listOfNotNull(
        storeUrl,
        "market://details?id=${context.packageName}",
        "https://play.google.com/store/apps/details?id=${context.packageName}",
    )
    for (url in candidates) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
            // Try the next one.
        }
    }
}
