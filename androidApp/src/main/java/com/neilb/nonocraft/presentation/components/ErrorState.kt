package com.neilb.nonocraft.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.platform.NetworkMonitor
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.presentation.model.ErrorPicture
import com.neilb.nonocraft.presentation.text.ErrorContext
import com.neilb.nonocraft.presentation.text.message
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.OnNeon
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import kotlinx.coroutines.flow.drop
import org.koin.compose.koinInject

/** Something couldn't be loaded: a small nonogram picture, what happened, and the way on. */
@Composable
fun ErrorState(
    code: ErrorCode,
    modifier: Modifier = Modifier,
    where: ErrorContext = ErrorContext.GENERAL,
    /** Replaces the text for [code] when the screen can say it better. */
    body: String? = null,
    /** Inside a card or a sheet: a smaller picture. */
    compact: Boolean = false,
    /** The main button; null hides it. Left out by itself when trying again can't help. */
    onRetry: (() -> Unit)? = null,
    /** A better main action than trying again, e.g. Get Pro; Try again then moves below it. */
    action: Pair<String, () -> Unit>? = null,
    onBack: (() -> Unit)? = null,
) {
    val picture = ErrorPicture.of(code)
    val title = stringResource(
        when (picture) {
            ErrorPicture.OFFLINE -> R.string.error_title_offline
            ErrorPicture.SERVER -> R.string.error_title_server
            ErrorPicture.MISSING -> R.string.error_title_missing
            ErrorPicture.LOCKED -> R.string.error_title_locked
        },
    )
    val text = body ?: if (code == ErrorCode.SERVER || code == ErrorCode.UNKNOWN) stringResource(R.string.error_body_server) else code.message(where)
    val retry = onRetry?.takeIf { picture.canRetry || action != null }
    val back = stringResource(R.string.common_go_back)
    val retryText = stringResource(R.string.common_retry_short)
    // Back online: load again by itself instead of still saying "You're offline".
    if (picture == ErrorPicture.OFFLINE && onRetry != null) {
        val network = koinInject<NetworkMonitor>()
        val currentRetry by rememberUpdatedState(onRetry)
        LaunchedEffect(network) { network.isOnline.drop(1).collect { online -> if (online) currentRetry() } }
    }
    val buttons = listOfNotNull(action, retry?.let { retryText to it }, onBack?.let { back to it })

    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = if (compact) 12.dp else 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ErrorArt(picture, Modifier.size(if (compact) 104.dp else 168.dp))
        Text(
            title, color = TextPrimary, fontSize = if (compact) 18.sp else 22.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = if (compact) 14.dp else 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        Text(
            text, color = TextSecondary, fontSize = 15.sp, lineHeight = 21.sp, fontFamily = AppFont, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp).widthIn(max = 320.dp),
        )
        buttons.forEachIndexed { index, (label, onClick) ->
            if (index == 0) Button(
                onClick = onClick,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = OnNeon),
                modifier = Modifier.padding(top = if (compact) 14.dp else 24.dp).widthIn(min = 180.dp).heightIn(min = 48.dp),
            ) { Text(label, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            else TextButton(onClick = onClick, modifier = Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) {
                Text(label, color = TextSecondary, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

/** [ErrorState] as a whole page: centred, and scrollable when large text doesn't fit. */
@Composable
fun ErrorPage(
    code: ErrorCode,
    modifier: Modifier = Modifier,
    where: ErrorContext = ErrorContext.GENERAL,
    body: String? = null,
    onRetry: (() -> Unit)? = null,
    action: Pair<String, () -> Unit>? = null,
    onBack: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        ErrorState(
            code, Modifier.verticalScroll(rememberScrollState()), where, body, compact = false,
            onRetry = onRetry, action = action, onBack = onBack,
        )
    }
}

@Composable
private fun ErrorArt(picture: ErrorPicture, modifier: Modifier) {
    val accent = if (picture == ErrorPicture.LOCKED) GameGold else DangerRed
    val shape = RoundedCornerShape(20.dp)
    Canvas(modifier.background(SurfaceDark, shape).border(1.dp, BorderDark, shape).padding(12.dp)) {
        val cell = size.width / picture.art.size
        val gap = cell * 0.07f
        picture.art.forEachIndexed { r, row ->
            row.forEachIndexed { c, value ->
                drawRoundRect(
                    when (value) { '1' -> TextPrimary; '2' -> accent; else -> SurfaceVariantDark },
                    Offset(c * cell + gap, r * cell + gap), Size(cell - 2 * gap, cell - 2 * gap), CornerRadius(cell * 0.14f),
                )
            }
        }
    }
}
