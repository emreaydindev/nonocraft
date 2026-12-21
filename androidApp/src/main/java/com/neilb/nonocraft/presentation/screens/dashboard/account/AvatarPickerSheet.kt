package com.neilb.nonocraft.presentation.screens.dashboard.account

import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Portrait
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.components.EmptyState
import com.neilb.nonocraft.presentation.components.PostPatternThumbnail
import com.neilb.nonocraft.domain.model.ThemePalettes
import com.neilb.nonocraft.presentation.model.PostItem
import com.neilb.nonocraft.presentation.screens.avatar.AvatarPickerViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.text.toMessage
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.AppPalette
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import androidx.compose.ui.graphics.Color
import org.koin.androidx.compose.koinViewModel

/** The profile picture: one of the player's own puzzles or one they solved, or a new drawing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvatarPickerSheet(onDismiss: () -> Unit, onDraw: () -> Unit, viewModel: AvatarPickerViewModel = koinViewModel(key = "avatar-picker")) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.open() }
    LaunchedEffect(state.isDone) { if (state.isDone) onDismiss() }
    LaunchedEffect(state.saveFailed) {
        if (state.saveFailed) {
            Toast.makeText(context, R.string.action_failed, Toast.LENGTH_SHORT).show()
            viewModel.dismissFailure()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = BackgroundDark,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.avatar_picker_title), color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                fontFamily = AppFont, modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.avatar_picker_body), color = TextMuted, fontSize = 14.sp, fontFamily = AppFont, modifier = Modifier.padding(top = 4.dp))
            Box(Modifier.fillMaxWidth().height(380.dp).padding(top = 12.dp), contentAlignment = Alignment.Center) {
                when {
                    state.isLoading -> CircularProgressIndicator(color = NeonCyan)
                    state.error != null -> EmptyState(
                        Icons.Rounded.CloudOff, state.error!!.toMessage(context),
                        action = stringResource(R.string.common_retry_short), onAction = viewModel::load,
                    )
                    state.isEmpty -> EmptyState(
                        Icons.Rounded.Portrait, stringResource(R.string.avatar_picker_empty), body = stringResource(R.string.avatar_picker_empty_body),
                    )
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(88.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.puzzles, key = { it.id }) { post ->
                            Picture(post, isCurrent = post.id == state.currentPuzzleId, isSaving = post.id == state.savingId) { viewModel.pick(post.id) }
                        }
                    }
                }
            }
            TextButton(onClick = onDraw, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Icon(Icons.Rounded.Brush, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                Text(
                    stringResource(R.string.avatar_picker_draw), color = NeonCyan, fontWeight = FontWeight.Bold, fontFamily = AppFont,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Picture(post: PostItem, isCurrent: Boolean, isSaving: Boolean, onClick: () -> Unit) {
    val palette = AppPalette.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(shape)
            .border(if (isCurrent) 3.dp else 1.dp, if (isCurrent) NeonCyan else TextMuted.copy(alpha = 0.4f), shape)
            .rippleClickable(onClick)
            .semantics { contentDescription = post.title; selected = isCurrent },
        contentAlignment = Alignment.Center,
    ) {
        PostPatternThumbnail(
            pattern = post.pattern,
            inkOf = { cell -> post.inkOf(cell)?.let { Color(ThemePalettes.boardInk(it, palette)) } },
            modifier = Modifier.fillMaxSize(),
        )
        if (isSaving) CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(28.dp))
    }
}
