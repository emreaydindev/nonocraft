package com.neilb.nonocraft.presentation.components

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.bundleOf
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.screens.playlist.AddToPlaylistViewModel
import com.neilb.nonocraft.presentation.text.toMessage
import org.koin.androidx.compose.koinViewModel

/** The add-to-playlist picker for [puzzleId], backed by its own [AddToPlaylistViewModel]. */
@Composable
fun AddToPlaylistDialog(puzzleId: String, onDismiss: () -> Unit) {
    // Same as the comments sheet: the id goes in as default args so Koin's SavedStateHandle carries it.
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val baseExtras = (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras ?: CreationExtras.Empty
    val viewModel: AddToPlaylistViewModel = koinViewModel(
        key = "add-to-playlist-$puzzleId",
        extras = MutableCreationExtras(baseExtras).apply {
            set(DEFAULT_ARGS_KEY, bundleOf(AddToPlaylistViewModel.PUZZLE_ID_KEY to puzzleId))
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Reopened for the same puzzle: the check marks may have changed elsewhere.
    LaunchedEffect(viewModel) { viewModel.refresh() }
    LaunchedEffect(state.actionFailed) {
        if (state.actionFailed) {
            Toast.makeText(context, R.string.action_failed, Toast.LENGTH_SHORT).show()
            viewModel.dismissActionFailed()
        }
    }
    LaunchedEffect(state.createError) {
        state.createError?.let { Toast.makeText(context, it.toMessage(context), Toast.LENGTH_SHORT).show() }
    }
    LaunchedEffect(state.error) {
        state.error?.let { Toast.makeText(context, it.toMessage(context), Toast.LENGTH_SHORT).show() }
    }

    PlaylistSelectionDialog(
        playlists = state.playlists,
        onDismiss = onDismiss,
        onSelectPlaylist = viewModel::toggle,
        onCreatePlaylist = viewModel::create,
        showChecks = true,
        isLoading = state.isLoading,
        pendingIds = state.pendingIds,
        isCreating = state.isCreating,
        clearInputKey = state.createdCount,
    )
}
