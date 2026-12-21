package com.neilb.nonocraft.presentation.screens.gameplay.components

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.rounded.HeartBroken
import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.GameMode
import com.neilb.nonocraft.domain.model.StoreProduct
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.PurpleAccent
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary

/** `mm:ss`, e.g. the next crystal's timer. */
fun formatCountdown(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    return "%02d:%02d".format(s / 60, s % 60)
}

/** Spoken form of a countdown ("12 minutes 5 seconds"), the same words on TalkBack and VoiceOver. */
fun countdownSpeech(resources: Resources, seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    val minutes = (s / 60).toInt()
    val secs = (s % 60).toInt()
    return listOfNotNull(
        if (minutes > 0) resources.getQuantityString(R.plurals.game_minutes, minutes, minutes) else null,
        resources.getQuantityString(R.plurals.game_seconds, secs, secs),
    ).joinToString(" ")
}

/** Hearts for this puzzle (3 / 5 Pro, +1 after a revive); Hardcore shows a badge instead. */
@Composable
fun HeartsRow(current: Int, total: Int, isHardcore: Boolean, isOffline: Boolean, modifier: Modifier = Modifier) {
    val description = pluralStringResource(R.plurals.game_hearts_a11y, current, current, total)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isHardcore) {
            Badge(stringResource(R.string.game_hardcore_badge), DangerRed)
        } else {
            Row(
                modifier = Modifier.clearAndSetSemantics { contentDescription = description },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(total) { index ->
                    val hasLife = index < current
                    Icon(
                        imageVector = if (hasLife) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (hasLife) DangerRed else DangerRed.copy(alpha = 0.3f),
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .size(24.dp),
                    )
                }
            }
        }
        if (isOffline) {
            Spacer(Modifier.width(10.dp))
            Badge(stringResource(R.string.game_offline_badge), TextSecondary)
        }
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontFamily = AppFont,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        letterSpacing = 2.sp,
        modifier = Modifier
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** 1–3 stars, read as one stop ("2 of 3 stars"). */
@Composable
fun StarRating(rating: Int, modifier: Modifier = Modifier, starSize: Int = 40) {
    val description = pluralStringResource(R.plurals.rating_a11y, rating, rating)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(3) { index ->
            val lit = index < rating
            Icon(
                imageVector = if (lit) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                tint = if (lit) GameGold else GameGold.copy(alpha = 0.35f),
                modifier = Modifier.size(starSize.dp),
            )
        }
    }
}

/** Picked before a feed, library or profile puzzle starts. Colored only for puzzles with ≥ 2 colours (D§2). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameModeSheet(colourCount: Int, onPlay: (GameMode) -> Unit, onDismiss: () -> Unit) {
    val modes = buildList {
        add(GameMode.CLASSIC)
        add(GameMode.HARDCORE)
        if (colourCount >= 2) add(GameMode.COLORED)
    }
    var selected by remember { mutableStateOf(GameMode.CLASSIC) }
    val title = stringResource(R.string.mode_title)
    EconomySheet(title = title, onDismiss = onDismiss) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            modes.forEach { mode ->
                val (name, desc, color) = when (mode) {
                    GameMode.CLASSIC -> Triple(R.string.mode_classic, R.string.mode_classic_desc, NeonCyan)
                    GameMode.HARDCORE -> Triple(R.string.mode_hardcore, R.string.mode_hardcore_desc, DangerRed)
                    GameMode.COLORED -> Triple(R.string.mode_colored, R.string.mode_colored_desc, PurpleAccent)
                }
                val isSelected = mode == selected
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .background(if (isSelected) color.copy(alpha = 0.12f) else SurfaceVariantDark, RoundedCornerShape(16.dp))
                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) color else BorderDark, RoundedCornerShape(16.dp))
                        .selectable(selected = isSelected, role = Role.RadioButton) { selected = mode }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(stringResource(name), color = if (isSelected) color else TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(stringResource(desc), color = TextSecondary, fontFamily = AppFont, fontSize = 14.sp)
                }
            }
        }
        PrimaryButton(stringResource(R.string.mode_play), NeonCyan) { onPlay(selected) }
    }
}

/**
 * Hearts reached 0. Free players revive with a rewarded ad; Pro revives free once. Giving up costs a
 * free player 1 crystal (online only). The card can't be swiped away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviveCard(
    needsAd: Boolean,
    isBusy: Boolean,
    showsCrystalCost: Boolean,
    adsAvailable: Boolean,
    isAdRunning: Boolean,
    errorText: String? = null,
    onRevive: () -> Unit,
    onGiveUp: () -> Unit,
) {
    GameDialogCard(title = stringResource(R.string.revive_title), accent = DangerRed) {
        Icon(Icons.Rounded.HeartBroken, contentDescription = null, tint = DangerRed, modifier = Modifier.size(44.dp))
        DialogTitle(stringResource(R.string.revive_title), TextPrimary)
        Text(
            stringResource(R.string.revive_body), color = TextSecondary, fontFamily = AppFont, fontSize = 16.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 10.dp),
        )
        if (needsAd) {
            PrimaryButton(stringResource(R.string.revive_watch_ad), NeonCyan, enabled = adsAvailable, isBusy = isBusy, onClick = onRevive)
            AdStatusNote(adsAvailable = adsAvailable, isAdRunning = isAdRunning, errorText = errorText)
        } else {
            PrimaryButton(stringResource(R.string.revive_pro_free), GameGold, isBusy = isBusy, onClick = onRevive)
        }
        SecondaryButton(stringResource(R.string.revive_give_up), enabled = !isBusy, onClick = onGiveUp)
        if (showsCrystalCost) NoteText(stringResource(R.string.revive_give_up_cost))
    }
}

/** A free player at 0 crystals tried to start an online puzzle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoCrystalsSheet(
    secondsLeft: Long?,
    adsAvailable: Boolean,
    isAdRunning: Boolean,
    errorText: String? = null,
    onWatchAd: () -> Unit,
    onGoPro: () -> Unit,
    onPlayRandom: () -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalContext.current.resources
    EconomySheet(title = stringResource(R.string.crystals_empty_title), onDismiss = onDismiss) {
        BodyText(stringResource(R.string.crystals_empty_body))
        if (secondsLeft != null) {
            val spoken = stringResource(R.string.crystals_next_in, countdownSpeech(resources, secondsLeft))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics { contentDescription = spoken },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Diamond, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.crystals_next_in, formatCountdown(secondsLeft)),
                    color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 20.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        PrimaryButton(stringResource(R.string.crystals_watch_ad), NeonCyan, enabled = adsAvailable, isBusy = isAdRunning, onClick = onWatchAd)
        AdStatusNote(adsAvailable = adsAvailable, isAdRunning = isAdRunning, errorText = errorText)
        PrimaryButton(stringResource(R.string.crystals_go_pro), GameGold, onClick = onGoPro)
        SecondaryButton(stringResource(R.string.crystals_play_random), onClick = onPlayRandom)
    }
}

/**
 * No hints left (free player, online game): a rewarded ad for 1 hint, the hint packs with store
 * prices (D§3), or Pro.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutOfHintsSheet(
    adsAvailable: Boolean,
    isAdRunning: Boolean,
    errorText: String? = null,
    hintPacks: List<StoreProduct>,
    isPurchasing: Boolean,
    onWatchAd: () -> Unit,
    onBuyPack: (String) -> Unit,
    onGoPro: () -> Unit,
    onDismiss: () -> Unit,
) {
    EconomySheet(title = stringResource(R.string.hints_empty_title), onDismiss = onDismiss) {
        BodyText(stringResource(R.string.hints_empty_body))
        PrimaryButton(stringResource(R.string.hints_watch_ad), NeonCyan, enabled = adsAvailable, isBusy = isAdRunning, onClick = onWatchAd)
        AdStatusNote(adsAvailable = adsAvailable, isAdRunning = isAdRunning, errorText = errorText)
        if (hintPacks.isNotEmpty()) {
            Text(
                stringResource(R.string.hints_packs), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                modifier = Modifier.semantics { heading() },
            )
            hintPacks.forEach { pack ->
                val count = pack.kind?.hints ?: 0
                SecondaryButton(
                    stringResource(R.string.hints_pack_button, pluralStringResource(R.plurals.hints_pack_name, count, count), pack.priceText),
                    enabled = !isPurchasing,
                    onClick = { onBuyPack(pack.id) },
                )
            }
        }
        PrimaryButton(stringResource(R.string.hints_go_pro), GameGold, onClick = onGoPro)
    }
}

/** Under an ad button: "Confirming your reward…" while it runs, else why no ad can be offered. */
@Composable
private fun AdStatusNote(adsAvailable: Boolean, isAdRunning: Boolean, errorText: String? = null) {
    when {
        errorText != null && !isAdRunning -> Text(
            errorText, color = TextPrimary, fontFamily = AppFont, fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        )
        isAdRunning -> Text(
            stringResource(R.string.ad_verifying), color = TextMuted, fontFamily = AppFont, fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        )
        !adsAvailable -> NoteText(stringResource(R.string.error_ad_not_ready))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EconomySheet(
    title: String,
    onDismiss: () -> Unit,
    isDismissible: Boolean = true,
    content: @Composable () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { isDismissible || it != SheetValue.Hidden },
    )
    ModalBottomSheet(
        onDismissRequest = { if (isDismissible) onDismiss() },
        sheetState = sheetState,
        containerColor = SurfaceDark,
        dragHandle = {
            Box(
                Modifier
                    .padding(vertical = 12.dp)
                    .size(32.dp, 4.dp)
                    .background(BorderDark, RoundedCornerShape(2.dp)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .semantics { paneTitle = title }
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = title,
                color = TextPrimary,
                fontFamily = AppFont,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

@Composable
private fun BodyText(text: String) {
    Text(text, color = TextSecondary, fontFamily = AppFont, fontSize = 15.sp)
}

@Composable
private fun NoteText(text: String) {
    Text(text, color = TextMuted, fontFamily = AppFont, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun PrimaryButton(text: String, color: Color, enabled: Boolean = true, isBusy: Boolean = false, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled && !isBusy,
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = BackgroundDark,
            disabledContainerColor = SurfaceVariantDark,
            disabledContentColor = TextMuted,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        if (isBusy) CircularProgressIndicator(color = BackgroundDark, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        else Text(text, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun SecondaryButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), icon: ImageVector? = null, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier.heightIn(min = 52.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
    }
}
