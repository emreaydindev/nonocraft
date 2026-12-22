package com.neilb.nonocraft.presentation.screens.settings.subscreens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary

/** Asked when the player picks the gold theme or the gold icon without the other. Tapping outside keeps just the pick. */
@Composable
fun GoldMatchDialog(pickedTheme: Boolean, onAnswer: (both: Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = { onAnswer(false) },
        containerColor = SurfaceDark,
        title = { Text(stringResource(R.string.gold_match_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
        text = {
            Text(
                stringResource(if (pickedTheme) R.string.gold_match_icon else R.string.gold_match_theme),
                color = TextSecondary, fontFamily = AppFont,
            )
        },
        confirmButton = {
            TextButton(onClick = { onAnswer(true) }) {
                Text(stringResource(R.string.gold_match_both), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = { onAnswer(false) }) {
                Text(
                    stringResource(if (pickedTheme) R.string.gold_match_only_theme else R.string.gold_match_only_icon),
                    color = TextSecondary, fontFamily = AppFont,
                )
            }
        },
    )
}
