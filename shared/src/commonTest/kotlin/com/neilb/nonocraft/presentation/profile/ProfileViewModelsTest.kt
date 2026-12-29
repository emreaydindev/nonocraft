package com.neilb.nonocraft.presentation.profile
import com.neilb.nonocraft.data.FakeOfflineRepository
import com.neilb.nonocraft.data.FixedProMonetization
import com.neilb.nonocraft.domain.use_case.offline.*

import androidx.lifecycle.SavedStateHandle
import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.model.FollowListKind
import com.neilb.nonocraft.domain.model.FollowPage
import com.neilb.nonocraft.domain.model.LibraryPage
import com.neilb.nonocraft.domain.model.LikeResult
import com.neilb.nonocraft.domain.model.PublicProfile
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.model.UserSummary
import com.neilb.nonocraft.domain.repository.ProfileRepository
import com.neilb.nonocraft.domain.repository.UserRepository
import com.neilb.nonocraft.domain.use_case.profile.GetAvatar
import com.neilb.nonocraft.domain.use_case.profile.GetFollowList
import com.neilb.nonocraft.domain.use_case.profile.GetUserProfile
import com.neilb.nonocraft.domain.use_case.profile.GetUserPuzzles
import com.neilb.nonocraft.domain.use_case.puzzle.ToggleLike
import com.neilb.nonocraft.domain.use_case.social.ReportContent
import com.neilb.nonocraft.domain.use_case.social.SetBlocked
import com.neilb.nonocraft.domain.use_case.user.SetAvatar
import com.neilb.nonocraft.domain.use_case.user.SetFollowing
import com.neilb.nonocraft.presentation.library.FakePuzzleRepository
import com.neilb.nonocraft.presentation.library.libraryPuzzle
import com.neilb.nonocraft.presentation.library.testSession
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedNotice
import com.neilb.nonocraft.presentation.screens.profile.ProfileViewModel
import com.neilb.nonocraft.presentation.screens.profile.follow.FollowListViewModel
import com.neilb.nonocraft.presentation.social.FakeSocialRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun profile(id: String = "creator", following: Boolean = false, blocked: Boolean = false, self: Boolean = false, avatar: String? = "av") = PublicProfile(
    id = id, username = "name_$id", bio = null, avatarPuzzleId = avatar, isPremium = false, stars = 3, streakCount = 0,
    solvedPuzzles = 4, solvedDailies = 1, followersCount = 10, followingCount = 2, postsCount = 3, likesCount = 7,
    isFollowing = following, isBlocked = blocked, isSelf = self,
)

private fun summary(id: String, following: Boolean = false, self: Boolean = false) =
    UserSummary(id = id, username = "name_$id", bio = null, avatarPuzzleId = "av_$id", isPremium = false, isFollowing = following, isSelf = self)

private class FakeProfiles : ProfileRepository {
    var profile: Resource<PublicProfile> = Resource.Success(profile())
    val puzzles = listOf(libraryPuzzle("p1"), libraryPuzzle("p2"), libraryPuzzle("p3"))
    val followers = listOf(summary("me", self = true), summary("a", following = true), summary("b"))
    val calls = mutableListOf<String>()
    val pageSize = 2

    override suspend fun getProfile(userId: String): Resource<PublicProfile> { calls += "profile $userId"; return profile }
    override suspend fun getPuzzles(userId: String, limit: Int, offset: Int): Resource<LibraryPage> {
        calls += "puzzles $userId $offset"
        return Resource.Success(LibraryPage(puzzles.drop(offset).take(pageSize), hasMore = offset + pageSize < puzzles.size))
    }
    override suspend fun getFollowList(userId: String, kind: FollowListKind, limit: Int, offset: Int): Resource<FollowPage> {
        calls += "$kind $userId $offset"
        return Resource.Success(FollowPage(followers.drop(offset).take(pageSize), hasMore = offset + pageSize < followers.size))
    }
    override suspend fun getAvatar(puzzleId: String): Resource<Avatar> {
        calls += "avatar $puzzleId"
        return Resource.Success(Avatar(listOf(listOf(1)), listOf(0xFF00FF00)))
    }
}

private class FakeUsers : UserRepository {
    val requests = mutableListOf<String>()
    var fail: ErrorCode? = null
    private fun answer(): Resource<Unit> = fail?.let { Resource.Error(AppError(it)) } ?: Resource.Success(Unit)
    override suspend fun followUser(userId: String): Resource<Unit> { requests += "follow $userId"; return answer() }
    override suspend fun unfollowUser(userId: String): Resource<Unit> { requests += "unfollow $userId"; return answer() }
    override suspend fun getMyProfile(): Resource<User> = error("unused")
    override suspend fun updateProfile(username: String?, bio: String?): Resource<Unit> = error("unused")
    override suspend fun changePassword(currentPassword: String, newPassword: String): Resource<Unit> = error("unused")
    override suspend fun changeEmail(newEmail: String): Resource<Unit> = error("unused")
    override suspend fun setAvatar(puzzleId: String): Resource<Unit> { requests += "avatar $puzzleId"; return Resource.Success(Unit) }
    override suspend fun setAvatarDrawing(draft: com.neilb.nonocraft.domain.model.CraftDraft): Resource<String> = error("unused")
    override suspend fun exportData(): Resource<String> = error("unused")
    override suspend fun deleteAccount(): Resource<Unit> = error("unused")
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private val profiles = FakeProfiles()
    private val users = FakeUsers()
    private val social = FakeSocialRepository()
    private val puzzles = FakePuzzleRepository { Resource.Success(LikeResult(isLiked = true, likeCount = 5)) }

    private suspend fun TestScope.profileVm(userId: String = "creator", loggedIn: Boolean = true): ProfileViewModel {
        val vm = ProfileViewModel(
            SavedStateHandle(mapOf(ProfileViewModel.USER_ID_KEY to userId)),
            GetUserProfile(profiles), GetUserPuzzles(profiles), GetAvatar(profiles), ToggleLike(puzzles), SetFollowing(users),
            ReportContent(social), SetBlocked(social), testSession(loggedIn), social,
            DownloadPuzzle(FakeOfflineRepository(), puzzles, OfflineAllowance(FixedProMonetization())), SetAvatar(users), com.neilb.nonocraft.domain.use_case.puzzle.DeletePuzzle(puzzles),
        )
        advanceUntilIdle()
        return vm
    }

    private suspend fun TestScope.followVm(loggedIn: Boolean = true): FollowListViewModel {
        val vm = FollowListViewModel(
            SavedStateHandle(mapOf(FollowListViewModel.USER_ID_KEY to "creator", FollowListViewModel.KIND_KEY to "followers")),
            GetFollowList(profiles), GetAvatar(profiles), SetFollowing(users), testSession(loggedIn),
        )
        advanceUntilIdle()
        return vm
    }

    @Test
    fun loadsTheRequestedUsersProfilePuzzlesAndAvatar() = runTest(dispatcher) {
        val vm = profileVm()
        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals("name_creator", state.profile?.username)
        assertEquals(7, state.profile?.likesCount)
        assertEquals(listOf("p1", "p2"), state.posts.map { it.id })
        assertTrue(state.canLoadMore)
        assertEquals(listOf(listOf(1)), state.avatar?.cells)
        assertTrue(state.showsFollowButton)
        assertTrue("profile creator" in profiles.calls && "puzzles creator 0" in profiles.calls)

        vm.loadMore(); advanceUntilIdle()
        assertEquals(listOf("p1", "p2", "p3"), vm.uiState.value.posts.map { it.id })
        assertFalse(vm.uiState.value.canLoadMore)
    }

    @Test
    fun followFlipsButtonAndCountAndRollsBackOnFailure() = runTest(dispatcher) {
        val vm = profileVm()
        vm.toggleFollow(); advanceUntilIdle()
        assertEquals(listOf("follow creator"), users.requests)
        assertEquals(true, vm.uiState.value.profile?.isFollowing)
        assertEquals(11, vm.uiState.value.profile?.followersCount)
        assertTrue(vm.uiState.value.posts.all { it.isFollowed })

        users.fail = ErrorCode.NETWORK
        vm.toggleFollow(); advanceUntilIdle()
        assertEquals(true, vm.uiState.value.profile?.isFollowing)
        assertEquals(11, vm.uiState.value.profile?.followersCount)
        assertEquals(FeedNotice.FAILED, vm.uiState.value.notice)
    }

    @Test
    fun guestsGetTheSignInPromptInsteadOfAFollow() = runTest(dispatcher) {
        val vm = profileVm(loggedIn = false)
        vm.toggleFollow(); advanceUntilIdle()
        assertTrue(users.requests.isEmpty())
        assertTrue(vm.uiState.value.showSignInPrompt)
        vm.toggleLike("p1"); advanceUntilIdle()
        assertTrue(puzzles.liked.isEmpty())
    }

    @Test
    fun ownProfileHasNoFollowButton() = runTest(dispatcher) {
        profiles.profile = Resource.Success(profile(id = "me", self = true))
        val vm = profileVm(userId = "me")
        assertTrue(vm.uiState.value.isOwnProfile)
        assertFalse(vm.uiState.value.showsFollowButton)
        vm.toggleFollow(); advanceUntilIdle()
        assertTrue(users.requests.isEmpty())
    }

    @Test
    fun blockedProfileShowsNoPuzzlesAndUnblockReloads() = runTest(dispatcher) {
        profiles.profile = Resource.Success(profile(blocked = true))
        val vm = profileVm()
        assertTrue(vm.uiState.value.isBlocked)
        assertTrue(vm.uiState.value.posts.isEmpty())
        assertFalse(vm.uiState.value.showsFollowButton)

        profiles.profile = Resource.Success(profile())
        vm.unblock(); advanceUntilIdle()
        assertTrue("DELETE users/creator/block" in social.requests)
        assertFalse(vm.uiState.value.isBlocked)
        assertEquals(listOf("p1", "p2"), vm.uiState.value.posts.map { it.id })
    }

    @Test
    fun blockFromAPostMenuEmptiesTheProfile() = runTest(dispatcher) {
        val vm = profileVm()
        vm.openMenu("p1")
        profiles.profile = Resource.Success(profile(blocked = true))
        vm.blockUser(); advanceUntilIdle()
        assertTrue("POST users/creator/block" in social.requests)
        assertTrue(vm.uiState.value.posts.isEmpty())
        assertTrue(vm.uiState.value.isBlocked)
        assertEquals(FeedNotice.BLOCKED, vm.uiState.value.notice)
        assertNull(vm.uiState.value.activeMenuPostId)
        assertEquals(2, profiles.calls.count { it == "profile creator" })
    }

    @Test
    fun likeUsesTheServersAnswer() = runTest(dispatcher) {
        val vm = profileVm()
        vm.toggleLike("p1"); advanceUntilIdle()
        assertEquals(listOf("p1"), puzzles.liked)
        val post = vm.uiState.value.posts.first { it.id == "p1" }
        assertTrue(post.isLiked)
        assertEquals(5, post.likes)
    }

    @Test
    fun profileErrorShowsOnlyWithoutAProfile() = runTest(dispatcher) {
        profiles.profile = Resource.Error(AppError(ErrorCode.NETWORK))
        val vm = profileVm()
        assertEquals(ErrorCode.NETWORK, vm.uiState.value.error)
        profiles.profile = Resource.Success(profile())
        vm.retry(); advanceUntilIdle()
        assertNull(vm.uiState.value.error)
        assertEquals("name_creator", vm.uiState.value.profile?.username)
    }

    @Test
    fun followListPagesLoadsAvatarsAndFollowsRows() = runTest(dispatcher) {
        val vm = followVm()
        val state = vm.uiState.value
        assertEquals(FollowListKind.FOLLOWERS, state.kind)
        assertEquals(listOf("me", "a"), state.users.map { it.id })
        assertFalse(state.showsFollow(state.users[0]))
        assertTrue(state.showsFollow(state.users[1]))
        assertEquals(setOf("av_me", "av_a"), state.avatars.keys)

        vm.loadMore(); advanceUntilIdle()
        assertEquals(listOf("me", "a", "b"), vm.uiState.value.users.map { it.id })

        vm.toggleFollow("b"); advanceUntilIdle()
        assertEquals(listOf("follow b"), users.requests)
        assertTrue(vm.uiState.value.users.first { it.id == "b" }.isFollowing)

        vm.toggleFollow("me"); advanceUntilIdle()
        assertEquals(listOf("follow b"), users.requests)

        users.fail = ErrorCode.NETWORK
        vm.toggleFollow("a"); advanceUntilIdle()
        assertTrue(vm.uiState.value.users.first { it.id == "a" }.isFollowing)
        assertTrue(vm.uiState.value.pendingFollows.isEmpty())
    }

    @Test
    fun followListGuestGetsSignInPrompt() = runTest(dispatcher) {
        val vm = followVm(loggedIn = false)
        vm.toggleFollow("a"); advanceUntilIdle()
        assertTrue(users.requests.isEmpty())
        assertTrue(vm.uiState.value.showSignInPrompt)
    }
}
