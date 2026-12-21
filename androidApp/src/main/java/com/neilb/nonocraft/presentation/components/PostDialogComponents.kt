package com.neilb.nonocraft.presentation.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.CollectionsBookmark
import com.neilb.nonocraft.presentation.text.authorName
import com.neilb.nonocraft.presentation.text.uppercaseForDisplay
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.res.pluralStringResource
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import com.neilb.nonocraft.presentation.text.relativeTime
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.neilb.nonocraft.presentation.model.PostItem
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.PurpleAccent
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary

@Composable
fun PostMenuSheetContent(
    post: PostItem,
    onPlay: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onGoToProfile: () -> Unit,
    /** Null hides the row (own posts). */
    onReport: (() -> Unit)?,
    /** Own puzzles only. */
    onDelete: (() -> Unit)? = null,
    /** Null hides the row (own posts, demo posts). */
    onBlock: (() -> Unit)? = null,
    /** Set inside one of your playlists. */
    onRemoveFromPlaylist: (() -> Unit)? = null,
    /** Library › Downloaded: the download row removes the download (D§6). */
    isDownloaded: Boolean = false,
    /** Null hides the row (only solved puzzles and the player's own can be an avatar). */
    onUseAsAvatar: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp)
    ) {
        MenuRowItem(icon = Icons.Rounded.PlayArrow, text = stringResource(R.string.post_menu_play_now), onClick = onPlay)
        MenuRowItem(icon = Icons.AutoMirrored.Rounded.PlaylistAdd, text = stringResource(R.string.post_menu_add_to_playlist), onClick = onAddToPlaylist)
        if (onRemoveFromPlaylist != null) {
            MenuRowItem(icon = Icons.Rounded.PlaylistRemove, text = stringResource(R.string.post_menu_remove_from_playlist), onClick = onRemoveFromPlaylist)
        }

        MenuRowItem(
            icon = if (isDownloaded) Icons.Rounded.DeleteOutline else Icons.Rounded.Download,
            text = stringResource(if (isDownloaded) R.string.post_menu_remove_download else R.string.post_menu_download),
            onClick = onDownload
        )

        onUseAsAvatar?.let {
            MenuRowItem(icon = Icons.Rounded.AccountCircle, text = stringResource(R.string.post_menu_use_as_avatar), onClick = it)
        }
        post.author?.let { author ->
            MenuRowItem(icon = Icons.Rounded.Person, text = stringResource(R.string.post_menu_go_to_profile, authorName(author)), onClick = onGoToProfile)
        }
        onReport?.let { MenuRowItem(icon = Icons.Rounded.Report, text = stringResource(R.string.common_report), tint = DangerRed, onClick = it) }
        onDelete?.let { MenuRowItem(icon = Icons.Rounded.DeleteOutline, text = stringResource(R.string.post_menu_delete), tint = DangerRed, onClick = it) }
        if (onBlock != null && post.author != null) {
            MenuRowItem(icon = Icons.Rounded.Block, text = stringResource(R.string.block_user, post.author!!), tint = DangerRed, onClick = onBlock)
        }
    }
}

/** "Delete this puzzle?" with what that does. */
@Composable
fun DeletePostDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text(stringResource(R.string.post_delete_title, title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.post_delete_body), color = TextMuted, fontFamily = AppFont) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.common_delete), color = DangerRed, fontFamily = AppFont, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel), color = TextMuted, fontFamily = AppFont) } },
    )
}

/**
 * Playlist picker: each row toggles (check mark = [Playlist.containsPuzzle]) and the dialog stays open;
 * "Create new list" makes one. With [showChecks] false (Library's "New list") it is create-only.
 * [clearInputKey] changes after a create so the field empties.
 */
@Composable
fun PlaylistSelectionDialog(
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    showChecks: Boolean = false,
    isLoading: Boolean = false,
    pendingIds: Set<String> = emptySet(),
    isCreating: Boolean = false,
    clearInputKey: Int = 0,
    startWithInput: Boolean = false,
) {
    var showCreateInput by remember { mutableStateOf(startWithInput) }
    var newPlaylistName by remember { mutableStateOf("") }
    LaunchedEffect(clearInputKey) {
        if (clearInputKey > 0) {
            newPlaylistName = ""
            showCreateInput = false
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(SurfaceDark)
                .border(1.dp, BorderDark, RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(if (showChecks) R.string.playlist_add_to_list else R.string.playlist_new),
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFont,
                        modifier = Modifier.semantics { heading() }
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.common_close),
                        tint = TextMuted,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .rippleClickable(onDismiss)
                            .padding(12.dp)
                            .size(24.dp)
                    )
                }

                if (isLoading) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PurpleAccent, modifier = Modifier.size(28.dp))
                    }
                } else if (showChecks && playlists.isEmpty()) {
                    Text(
                        text = stringResource(R.string.playlist_none_yet),
                        color = TextMuted,
                        fontSize = 13.sp,
                        fontFamily = AppFont
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(playlists, key = { it.id }) { playlist ->
                        val inList = stringResource(R.string.playlist_in_list)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceVariantDark)
                                .rippleClickable { if (playlist.id !in pendingIds) onSelectPlaylist(playlist.id) }
                                .semantics {
                                    role = Role.Checkbox
                                    if (showChecks && playlist.containsPuzzle) stateDescription = inList
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CollectionsBookmark,
                                contentDescription = null,
                                tint = Color(playlist.coverColor),
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = AppFont
                                )
                                Text(
                                    text = pluralStringResource(R.plurals.playlist_puzzle_count, playlist.postCount, playlist.postCount),
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    fontFamily = AppFont
                                )
                            }
                            if (showChecks && playlist.containsPuzzle) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                if (showCreateInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newPlaylistName,
                            onValueChange = { newPlaylistName = it.take(Playlist.MAX_NAME_LENGTH) },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.playlist_name_hint),
                                    color = TextMuted,
                                    fontSize = 13.sp,
                                    fontFamily = AppFont
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PurpleAccent,
                                unfocusedBorderColor = BorderDark,
                                focusedContainerColor = BackgroundDark,
                                unfocusedContainerColor = BackgroundDark,
                                focusedTextColor = TextPrimary
                            )
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(PurpleAccent)
                                .rippleClickable {
                                    if (newPlaylistName.isNotBlank() && !isCreating) {
                                        onCreatePlaylist(newPlaylistName)
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = stringResource(if (showChecks) R.string.common_add else R.string.common_create),
                                color = BackgroundDark,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFont
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .rippleClickable { showCreateInput = true }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(PurpleAccent.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = PurpleAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.playlist_create_new),
                            color = PurpleAccent,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = AppFont
                        )
                    }
                }
            }
        }
    }
}

