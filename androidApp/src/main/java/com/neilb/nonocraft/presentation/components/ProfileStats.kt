package com.neilb.nonocraft.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import java.text.NumberFormat

/** One number under a profile header; [onClick] makes it a button (followers / following open their list). */
data class ProfileStat(val value: Int, val label: String, val onClick: (() -> Unit)? = null)

/** Puzzles, likes, followers, following: equal columns, labels wrap at large font sizes. */
@Composable
fun ProfileStatsRow(stats: List<ProfileStat>, modifier: Modifier = Modifier) {
    val format = NumberFormat.getIntegerInstance()
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        stats.forEach { stat ->
            val base = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                // "12 Followers" as one stop instead of the number and the label apart.
                modifier = (stat.onClick?.let { base.rippleClickable(Role.Button, it) } ?: base)
                    .semantics(mergeDescendants = true) { }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
            ) {
                Text(format.format(stat.value), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
                Text(stat.label, color = TextMuted, fontSize = 12.sp, fontFamily = AppFont, textAlign = TextAlign.Center)
            }
        }
    }
}
