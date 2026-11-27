package com.neilb.nonocraft.presentation.components

sealed interface PostAction {
    data class LikeClick(val postId: String) : PostAction
    data class CommentClick(val postId: String) : PostAction
    data class PlayClick(val postId: String) : PostAction
    data class MoreClick(val postId: String) : PostAction
    /** Opens the creator's profile; [userId] is their user id. */
    data class ProfileClick(val userId: String) : PostAction
    data class FollowClick(val postId: String) : PostAction
}
