package com.neilb.nonocraft.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.use_case.profile.GetAvatar
import com.neilb.nonocraft.presentation.theme.NeonCyan
import org.koin.compose.koinInject

/** A [PuzzleAvatar] that loads its own puzzle (cached in shared), for post cards, comments and user rows. */
@Composable
fun UserAvatar(puzzleId: String?, name: String, size: Dp, modifier: Modifier = Modifier, accent: Color = NeonCyan) {
    val getAvatar = koinInject<GetAvatar>()
    val avatar by produceState<Avatar?>(null, puzzleId) { value = puzzleId?.let { getAvatar(it).data } }
    PuzzleAvatar(avatar = avatar, name = name, size = size, modifier = modifier, accent = accent)
}
