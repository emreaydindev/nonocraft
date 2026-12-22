package com.neilb.nonocraft.presentation.components

import com.neilb.nonocraft.presentation.text.postTitle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.foundation.layout.fillMaxSize
import com.neilb.nonocraft.presentation.theme.BrightGreen
import com.neilb.nonocraft.presentation.model.cover
import com.neilb.nonocraft.presentation.model.madeWith
import com.neilb.nonocraft.presentation.model.showsPicture
import com.neilb.nonocraft.presentation.text.authorHandle
import com.neilb.nonocraft.domain.model.ThemePalettes
import com.neilb.nonocraft.presentation.theme.AppPalette
import com.neilb.nonocraft.presentation.text.uppercaseForDisplay
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.pluralStringResource
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import com.neilb.nonocraft.presentation.text.label
import com.neilb.nonocraft.presentation.text.boardSizeText
import com.neilb.nonocraft.presentation.text.relativeTime
import com.neilb.nonocraft.presentation.text.authorName
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.neilb.nonocraft.presentation.model.toShareContent
import com.neilb.nonocraft.presentation.share.ShareChoiceDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.presentation.model.PostItem
import com.neilb.nonocraft.presentation.adaptive.AdaptiveRow
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary

@Composable
fun PostCard(
    post: PostItem,
    showFollowButton: Boolean = true,
    /** Like, comment and the post menu; off for local drafts, which aren't posts yet. */
    showSocialActions: Boolean = true,
    onAction: (PostAction) -> Unit
) {
    val moreOptionsLabel = stringResource(R.string.post_more_options)
    val likeDescription = pluralStringResource(R.plurals.post_like_a11y, post.likes, post.likes)
    val likeState = stringResource(if (post.isLiked) R.string.post_liked else R.string.post_not_liked)
    val commentsDescription = pluralStringResource(R.plurals.post_comments_a11y, post.comments, post.comments)
    val shareLabel = stringResource(R.string.share_a11y)
    val showsPicture = post.showsPicture()
    val isSolved = post.isSolved || post.bestRating != null
    var showShare by remember { mutableStateOf(false) }
    if (showShare) ShareChoiceDialog(post.toShareContent(), onDismiss = { showShare = false })
    DashboardCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AdaptiveRow(modifier = Modifier.fillMaxWidth()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.rippleClickable { post.authorId?.let { onAction(PostAction.ProfileClick(it)) } }
                ) {
                    UserAvatar(
                        puzzleId = post.authorAvatarPuzzleId,
                        name = authorName(post.author),
                        size = 36.dp,
                        accent = Color(ThemePalettes.boardInk(post.accentColor, AppPalette.current)),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = authorHandle(post.author),
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFont
                        )
                        Text(
                            text = relativeTime(post.createdAtEpochMillis),
                            color = TextMuted,
                            fontSize = 11.sp,
                            fontFamily = AppFont
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showFollowButton) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (post.isFollowed) SurfaceVariantDark else NeonCyan)
                                .rippleClickable { onAction(PostAction.FollowClick(post.id)) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (post.isFollowed) stringResource(R.string.post_following) else stringResource(R.string.post_follow),
                                color = if (post.isFollowed) TextPrimary else BackgroundDark,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFont
                            )
                        }
                    }
                    if (showSocialActions) Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .rippleClickable { onAction(PostAction.MoreClick(post.id)) }
                            .semantics { contentDescription = moreOptionsLabel }
                            .padding(12.dp)
                            .size(24.dp)
                    )
                }
            }

            if (post.isPinned) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = GameGold, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.post_editors_pick), color = GameGold, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(BackgroundDark)
                    .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (showsPicture) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val palette = AppPalette.current
                        val inks = remember(post, palette) { post.shownInks(palette) }
                        post.pattern.forEach { row ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                row.forEach { cell ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(post.inkOf(cell, inks)?.let { Color(it) } ?: SurfaceVariantDark)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    HiddenPicture(post)
                }
            }

            post.madeWith()?.let { MadeWithLabel(it, Modifier.fillMaxWidth()) }

            if (showSocialActions) Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .rippleClickable { onAction(PostAction.LikeClick(post.id)) }
                        .clearAndSetSemantics {
                            contentDescription = likeDescription
                            stateDescription = likeState
                        }
                ) {
                    Icon(
                        imageVector = if (post.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (post.isLiked) DangerRed else TextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = post.likes.toString(),
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = AppFont
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .rippleClickable { onAction(PostAction.CommentClick(post.id)) }
                        .clearAndSetSemantics { contentDescription = commentsDescription }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = post.comments.toString(),
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = AppFont
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .rippleClickable { showShare = true }
                        .semantics { contentDescription = shareLabel }
                        .padding(12.dp)
                        .size(22.dp)
                )
            }

            AdaptiveRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceVariantDark)
                    .padding(12.dp),
                columnSpacing = 10.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = postTitle(post),
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFont
                    )
                    Text(
                        text = listOfNotNull(boardSizeText(post.size), post.difficulty?.label()).joinToString(" · "),
                        color = TextMuted,
                        fontSize = 12.sp,
                        fontFamily = AppFont
                    )
                    if (isSolved) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = BrightGreen, modifier = Modifier.size(16.dp))
                            Text(stringResource(R.string.post_solved), color = BrightGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
                            post.bestRating?.let { BestRating(it) }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(NeonCyan)
                        .rippleClickable { onAction(PostAction.PlayClick(post.id)) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (post.isDraft) Icons.Rounded.Edit else if (isSolved) Icons.Rounded.Replay else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = BackgroundDark,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(if (post.isDraft) R.string.common_edit else if (isSolved) R.string.post_play_again else R.string.common_play),
                            color = BackgroundDark,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFont
                        )
                    }
                }
            }
        }
    }
}

/** An unsolved level or daily: its colours as a pattern and a question mark, never the answer. */
@Composable
private fun HiddenPicture(post: PostItem) {
    val label = stringResource(R.string.post_hidden_a11y)
    Box(Modifier.fillMaxWidth().aspectRatio(2f).clearAndSetSemantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        CoverArt(post.cover(rows = 7, cols = 14), Modifier.fillMaxSize(), alpha = 0.55f)
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(BackgroundDark).border(2.dp, NeonCyan, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("?", color = NeonCyan, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
        }
    }
}

/** The player's best result as three stars (Library › Solved). */
@Composable
private fun BestRating(rating: Int) {
    val label = stringResource(R.string.post_best_rating_a11y, rating)
    Row(modifier = Modifier.clearAndSetSemantics { contentDescription = label }) {
        repeat(3) { i ->
            Icon(
                imageVector = if (i < rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = null,
                tint = if (i < rating) GameGold else TextMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
