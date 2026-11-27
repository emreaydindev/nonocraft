package com.neilb.nonocraft.domain.repository

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.model.FollowListKind
import com.neilb.nonocraft.domain.model.FollowPage
import com.neilb.nonocraft.domain.model.LibraryPage
import com.neilb.nonocraft.domain.model.PublicProfile

/** Any player's public profile, their puzzles and follow lists, and avatars. */
interface ProfileRepository {
    suspend fun getProfile(userId: String): Resource<PublicProfile>
    suspend fun getPuzzles(userId: String, limit: Int, offset: Int): Resource<LibraryPage>
    suspend fun getFollowList(userId: String, kind: FollowListKind, limit: Int, offset: Int): Resource<FollowPage>
    /** The avatar puzzle drawn as pixels; cached for the app's lifetime. */
    suspend fun getAvatar(puzzleId: String): Resource<Avatar>
}
