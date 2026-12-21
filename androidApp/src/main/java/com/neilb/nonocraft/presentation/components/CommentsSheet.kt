package com.neilb.nonocraft.presentation.components

import com.neilb.nonocraft.presentation.text.authorHandle
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.bundleOf
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.R
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.domain.model.Comment
import com.neilb.nonocraft.domain.model.ReportReason
import com.neilb.nonocraft.presentation.screens.comments.CommentsNotice
import com.neilb.nonocraft.presentation.screens.comments.CommentsViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.text.authorName
import com.neilb.nonocraft.presentation.text.relativeTime
import com.neilb.nonocraft.presentation.text.toMessage
import com.neilb.nonocraft.presentation.text.uppercaseForDisplay
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import org.koin.androidx.compose.koinViewModel

/**
 * Comments of [puzzleId] (DECISIONS.md §12): list, post, delete your own, like, report and block.
 * Each puzzle gets its own [CommentsViewModel]; [onSignIn] opens the sign-in flow for guests.
 */
@Composable
fun CommentsSheetContent(puzzleId: String, onSignIn: (() -> Unit)? = null, onNavigateToProfile: (userId: String) -> Unit = {}) {
    // The id goes in as default args, so Koin's SavedStateHandle (built from the extras) carries it.
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    val baseExtras = (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras ?: CreationExtras.Empty
    val viewModel: CommentsViewModel = koinViewModel(
        key = "comments-$puzzleId",
        extras = MutableCreationExtras(baseExtras).apply {
            set(DEFAULT_ARGS_KEY, bundleOf(CommentsViewModel.PUZZLE_ID_KEY to puzzleId))
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var draft by rememberSaveable(puzzleId) { mutableStateOf("") }
    var reporting by remember { mutableStateOf<Comment?>(null) }
    var blocking by remember { mutableStateOf<Comment?>(null) }

    // The sheet may be reused for the same puzzle: load fresh comments each time it opens.
    LaunchedEffect(viewModel) { viewModel.refresh() }
    LaunchedEffect(state.postedCount) { if (state.postedCount > 0) draft = "" }
    LaunchedEffect(state.notice) {
        val notice = state.notice ?: return@LaunchedEffect
        val text = when (notice) {
            CommentsNotice.REPORTED -> R.string.report_done
            CommentsNotice.BLOCKED -> R.string.block_done
            CommentsNotice.DELETED -> R.string.comments_deleted
            CommentsNotice.FAILED -> R.string.action_failed
        }
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        viewModel.dismissNotice()
    }

    if (state.needsEmailVerification) {
        EmailVerificationDialog(onVerified = viewModel::onEmailVerified, onDismiss = viewModel::dismissEmailVerification)
    }

    Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
        Text(
            text = stringResource(R.string.post_comments_title),
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AppFont,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp).semantics { heading() }
        )

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when {
                state.isLoading -> CircularProgressIndicator(color = NeonCyan, modifier = Modifier.align(Alignment.Center))
                state.error != null -> CenteredMessage(
                    title = stringResource(R.string.comments_load_failed),
                    action = stringResource(R.string.common_retry_short),
                    onAction = viewModel::refresh,
                )
                state.isEmpty -> CenteredMessage(
                    title = stringResource(R.string.post_no_comments),
                    subtitle = stringResource(R.string.comments_be_first),
                )
                else -> CommentList(
                    comments = state.comments,
                    isLoadingMore = state.isLoadingMore,
                    canLoadMore = state.canLoadMore,
                    onLoadMore = viewModel::loadMore,
                    onLike = viewModel::toggleLike,
                    onDelete = viewModel::delete,
                    onReport = { reporting = it },
                    onBlock = { blocking = it },
                    onProfile = onNavigateToProfile,
                )
            }
        }

        Composer(
            draft = draft,
            onDraftChange = { draft = it },
            isPosting = state.isPosting,
            error = state.postError?.let { code ->
                if (code == ErrorCode.VALIDATION) stringResource(R.string.comments_too_long) else code.toMessage(context)
            }?.takeIf { state.postError != ErrorCode.UNAUTHORIZED },
            onSend = { viewModel.post(draft) },
        )
    }

    reporting?.let { comment ->
        ReportReasonDialog(
            onPick = { reason -> viewModel.report(comment.id, reason); reporting = null },
            onDismiss = { reporting = null },
        )
    }
    blocking?.let { comment ->
        BlockConfirmDialog(
            username = authorName(comment.username),
            onConfirm = { viewModel.blockAuthor(comment.id); blocking = null },
            onDismiss = { blocking = null },
        )
    }
    if (state.showSignInPrompt) {
        SignInPromptDialog(
            message = stringResource(R.string.comments_sign_in_message),
            onSignIn = onSignIn?.let { { viewModel.dismissSignInPrompt(); it() } },
            onDismiss = viewModel::dismissSignInPrompt,
        )
    }
}

@Composable
private fun CommentList(
    comments: List<Comment>,
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    onLoadMore: () -> Unit,
    onLike: (String) -> Unit,
    onDelete: (String) -> Unit,
    onReport: (Comment) -> Unit,
    onBlock: (Comment) -> Unit,
    onProfile: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, canLoadMore) { if (nearEnd && canLoadMore) onLoadMore() }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        items(comments, key = { it.id }) { comment ->
            CommentRow(
                comment = comment,
                onLike = { onLike(comment.id) },
                onDelete = { onDelete(comment.id) },
                onReport = { onReport(comment) },
                onBlock = { onBlock(comment) },
                onProfile = { onProfile(comment.userId) },
            )
        }
        if (isLoadingMore) {
            item(key = "more") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: Comment,
    onLike: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    onProfile: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    val name = authorName(comment.username)
    val deleteLabel = stringResource(R.string.comments_delete)
    val reportLabel = stringResource(R.string.common_report)
    val blockLabel = stringResource(R.string.block_user, name)
    val profileLabel = stringResource(R.string.post_menu_go_to_profile, name)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = { showMenu = true })
            // One TalkBack stop per comment; the long-press menu items are offered as actions.
            .semantics(mergeDescendants = true) {
                customActions = if (comment.isOwn) {
                    listOf(
                        CustomAccessibilityAction(profileLabel) { onProfile(); true },
                        CustomAccessibilityAction(deleteLabel) { onDelete(); true },
                    )
                } else {
                    listOf(
                        CustomAccessibilityAction(profileLabel) { onProfile(); true },
                        CustomAccessibilityAction(reportLabel) { onReport(); true },
                        CustomAccessibilityAction(blockLabel) { onBlock(); true },
                    )
                }
            },
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Avatar and name open the profile; TalkBack gets it as an action of the comment.
        UserAvatar(
            puzzleId = comment.avatarPuzzleId, name = name, size = 36.dp,
            modifier = Modifier.clip(CircleShape).rippleClickable(onProfile),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    authorHandle(comment.username), color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont,
                    modifier = Modifier.pointerInput(comment.userId) { detectTapGestures { onProfile() } },
                )
                Text(relativeTime(comment.createdAtEpochMillis), color = TextMuted, fontSize = 12.sp, fontFamily = AppFont)
            }
            Text(comment.text, color = TextPrimary, fontSize = 15.sp, fontFamily = AppFont)
            Box {
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, modifier = Modifier.background(SurfaceVariantDark)) {
                    if (comment.isOwn) {
                        MenuItem(deleteLabel, Icons.Rounded.Delete) { showMenu = false; onDelete() }
                    } else {
                        MenuItem(reportLabel, Icons.Rounded.Report) { showMenu = false; onReport() }
                        MenuItem(blockLabel, Icons.Rounded.Block) { showMenu = false; onBlock() }
                    }
                }
            }
        }
        IconButton(onClick = onLike) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (comment.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(if (comment.isLiked) R.string.post_you_liked else R.string.comments_like),
                    tint = if (comment.isLiked) DangerRed else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                if (comment.likeCount > 0) {
                    Text(comment.likeCount.toString(), color = TextMuted, fontSize = 11.sp, fontFamily = AppFont)
                }
            }
        }
    }
}

@Composable
private fun MenuItem(text: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, color = DangerRed, fontFamily = AppFont, fontSize = 15.sp) },
        onClick = onClick,
        leadingIcon = { Icon(icon, contentDescription = null, tint = DangerRed, modifier = Modifier.size(20.dp)) },
        modifier = Modifier.padding(horizontal = 8.dp)
    )
}

@Composable
private fun CenteredMessage(title: String, subtitle: String? = null, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
        subtitle?.let { Text(it, color = TextMuted, fontSize = 14.sp, fontFamily = AppFont, modifier = Modifier.padding(top = 6.dp)) }
        action?.let { TextButton(onClick = onAction) { Text(it, color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold) } }
    }
}

@Composable
private fun Composer(draft: String, onDraftChange: (String) -> Unit, isPosting: Boolean, error: String?, onSend: () -> Unit) {
    val canSend = draft.isNotBlank() && !isPosting
    Column(
        modifier = Modifier.fillMaxWidth().background(SurfaceDark).navigationBarsPadding().imePadding().padding(16.dp)
    ) {
        error?.let { Text(it, color = DangerRed, fontSize = 13.sp, fontFamily = AppFont, modifier = Modifier.padding(bottom = 8.dp)) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                modifier = Modifier.weight(1f),
                maxLines = 4,
                placeholder = { Text(stringResource(R.string.post_add_comment), color = TextMuted, fontFamily = AppFont, fontSize = 14.sp) },
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = BorderDark,
                    focusedContainerColor = BackgroundDark,
                    unfocusedContainerColor = BackgroundDark,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (canSend) NeonCyan else SurfaceVariantDark)
                    .rippleClickable { if (canSend) onSend() },
                contentAlignment = Alignment.Center
            ) {
                if (isPosting) {
                    CircularProgressIndicator(color = BackgroundDark, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.common_send),
                        tint = if (canSend) BackgroundDark else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/** Reason picker for reporting a puzzle, comment or user. */
@Composable
fun ReportReasonDialog(onPick: (ReportReason) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text(stringResource(R.string.report_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                ReportReason.entries.forEach { reason ->
                    Text(
                        text = stringResource(reason.labelRes()),
                        color = TextPrimary,
                        fontFamily = AppFont,
                        fontSize = 16.sp,
                        modifier = Modifier.fillMaxWidth().rippleClickable { onPick(reason) }.padding(vertical = 12.dp)
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel), color = TextMuted, fontFamily = AppFont) }
        },
    )
}

/** "Block @name?" with what a block does. */
@Composable
fun BlockConfirmDialog(username: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text(stringResource(R.string.block_confirm_title, username), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.block_confirm_message), color = TextMuted, fontFamily = AppFont) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.block_button), color = DangerRed, fontFamily = AppFont, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel), color = TextMuted, fontFamily = AppFont) }
        },
    )
}

/** Guest tried an action that needs an account. Without [onSignIn] only "Not now" shows. */
@Composable
private fun SignInPromptDialog(message: String, onSignIn: (() -> Unit)?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text(stringResource(R.string.feed_sign_in_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = TextMuted, fontFamily = AppFont) },
        confirmButton = {
            if (onSignIn != null) {
                TextButton(onClick = onSignIn) {
                    Text(stringResource(R.string.crafting_publish_sign_in_button), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_not_now), color = TextMuted, fontFamily = AppFont) }
        },
    )
}

private fun ReportReason.labelRes(): Int = when (this) {
    ReportReason.SPAM -> R.string.report_reason_spam
    ReportReason.OFFENSIVE -> R.string.report_reason_offensive
    ReportReason.INAPPROPRIATE -> R.string.report_reason_inappropriate
    ReportReason.COPYRIGHT -> R.string.report_reason_copyright
    ReportReason.OTHER -> R.string.report_reason_other
}
