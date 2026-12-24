package com.neilb.nonocraft.presentation.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.model.OfflineSaveState
import com.neilb.nonocraft.presentation.navigation.LocalOpenPremium
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.text.toMessage
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary

/** Keeps this page's puzzles for offline play (D§6); [doneText] once they are all here. */
@Composable
fun OfflineSaveButton(
    state: OfflineSaveState,
    text: String,
    doneText: String,
    onSave: () -> Unit,
    onErrorShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val openPremium = LocalOpenPremium.current
    LaunchedEffect(state.error) {
        val error = state.error ?: return@LaunchedEffect
        Toast.makeText(context, error.toMessage(context), Toast.LENGTH_SHORT).show()
        onErrorShown()
    }
    if (!state.isVisible) return
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .clip(shape)
            .background(SurfaceDark)
            .border(1.dp, if (state.isDone) BorderDark else NeonCyan.copy(alpha = 0.5f), shape)
            .then(
                if (state.isDone || state.isSaving) Modifier
                else Modifier.rippleClickable { if (state.isLocked) openPremium() else onSave() }
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.isSaving) CircularProgressIndicator(Modifier.size(18.dp), color = NeonCyan, strokeWidth = 2.dp)
        else Icon(if (state.isDone) Icons.Rounded.DownloadDone else Icons.Rounded.Download, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
        Text(
            if (state.isSaving) stringResource(R.string.offline_saving) else if (state.isDone) doneText else text,
            color = if (state.isDone) TextSecondary else TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
        )
    }
}
