package com.neilb.nonocraft.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.model.MadeWith
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.TextMuted

/** How a drawing was made. Work done entirely by hand stands out; the rest is stated quietly. */
@Composable
fun MadeWithLabel(made: MadeWith, modifier: Modifier = Modifier) {
    val isHand = made == MadeWith.HAND
    val color = if (isHand) NeonCyan else TextMuted
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = when (made) {
                MadeWith.HAND, MadeWith.HAND_AI_COLORS -> Icons.Rounded.Brush
                MadeWith.PHOTO, MadeWith.PHOTO_AI_COLORS -> Icons.Rounded.PhotoCamera
                MadeWith.AI -> Icons.Rounded.AutoAwesome
            },
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(
                when (made) {
                    MadeWith.HAND -> R.string.made_hand
                    MadeWith.HAND_AI_COLORS -> R.string.made_hand_ai_colors
                    MadeWith.PHOTO -> R.string.made_photo
                    MadeWith.PHOTO_AI_COLORS -> R.string.made_photo_ai_colors
                    MadeWith.AI -> R.string.made_ai
                }
            ),
            color = color,
            fontSize = 12.sp,
            fontWeight = if (isHand) FontWeight.Bold else FontWeight.Medium,
            fontFamily = AppFont,
        )
    }
}
