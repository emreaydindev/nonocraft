package com.neilb.nonocraft.presentation.feed
import com.neilb.nonocraft.data.FixedProMonetization
import com.neilb.nonocraft.domain.use_case.offline.*

import com.neilb.nonocraft.data.FakeOfflineRepository

import com.neilb.nonocraft.presentation.playlist.NoGuestAuth
import com.neilb.nonocraft.presentation.playlist.FakePlaylistRepository
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.AppError
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.data.remote.dto.CreatePuzzleRequest
import com.neilb.nonocraft.domain.model.CompletionResult
import com.neilb.nonocraft.domain.model.FeedKind
import com.neilb.nonocraft.domain.model.FeedRange
import com.neilb.nonocraft.domain.model.LikeResult
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.repository.FeedRepository
import com.neilb.nonocraft.domain.repository.PuzzleRepository
import com.neilb.nonocraft.domain.repository.UserRepository
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.GameDraftStore
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.remote.createHttpClient
import com.neilb.nonocraft.data.remote.createJson
import com.neilb.nonocraft.data.remote.service.CampaignApiService
import com.neilb.nonocraft.data.remote.service.EconomyApiService
import com.neilb.nonocraft.data.remote.service.UserApiService
import com.neilb.nonocraft.data.repository.CampaignRepositoryImpl
import com.neilb.nonocraft.data.repository.EconomyRepositoryImpl
import com.neilb.nonocraft.data.repository.UserRepositoryImpl
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.model.PurchaseResult
import com.neilb.nonocraft.domain.model.StoreProduct
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import com.neilb.nonocraft.domain.use_case.feed.GetFeed
import com.neilb.nonocraft.domain.use_case.monetization.ObserveEntitlement
import com.neilb.nonocraft.domain.use_case.puzzle.ToggleLike
import com.neilb.nonocraft.domain.use_case.user.GetMyProfile
import com.neilb.nonocraft.domain.use_case.user.SetAvatar
import com.neilb.nonocraft.domain.use_case.user.SetFollowing
import com.neilb.nonocraft.domain.model.ReportReason
import com.neilb.nonocraft.domain.use_case.social.ReportContent
import com.neilb.nonocraft.domain.use_case.social.SetBlocked
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedNotice
import com.neilb.nonocraft.presentation.social.FakeSocialRepository
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedTab
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.feed.TimeRange
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
import kotlin.test.assertTrue

private class Pro(pro: Boolean = false) : MonetizationRepository {
    override val entitlement = MutableStateFlow(Entitlement(isPro = pro))
    override val isPro = MutableStateFlow(pro)
    override fun identify(userId: String?) = Unit
    override suspend fun products(): Resource<List<StoreProduct>> = Resource.Success(emptyList())
    override suspend fun purchase(productId: String): Resource<PurchaseResult> = error("unused")
    override suspend fun restore(): Resource<PurchaseResult> = error("unused")
}

private const val PROFILE_JSON =
    """{"success":true,"data":{"id":"me","username":"me","email":"me@x","isPremium":false,"emailVerified":true,"stars":0,"streakCount":0}}"""

private fun item(id: String, creator: String, liked: Boolean = false, following: Boolean = false, likes: Int = 6) = Puzzle(
    id = id, title = id, description = null, userId = creator, username = "name_$creator", size = 5,
    paletteHex = listOf("#000000"), grid = List(5) { listOf(1, 0, 1, 0, 1) }, type = "community", difficulty = "easy",
    isPublic = true, likeCount = likes, commentCount = 0, playCount = 0, isLiked = liked, isCompleted = false,
    isFollowing = following, createdAt = null, dailyDate = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {
    private val offline = FakeOfflineRepository()

    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    /** Requests the app made, as "METHOD path?query". */
    private val requests = mutableListOf<String>()
    /** Feed page for an offset; default: two posts by "a" and one by "b". */
    private var feedPage: (offset: Int) -> List<Puzzle> = { listOf(item("p1", "a"), item("p2", "a"), item("p3", "b")) }
    private var likeAnswer: () -> Resource<LikeResult> = { Resource.Success(LikeResult(isLiked = true, likeCount = 7)) }
    private var followAnswer: () -> Resource<Unit> = { Resource.Success(Unit) }
    private val social = FakeSocialRepository()

    private inner class Feed : FeedRepository {
        override suspend fun getFeed(kind: FeedKind, range: FeedRange, limit: Int, offset: Int, handDrawnOnly: Boolean): Resource<List<Puzzle>> {
            requests += "GET feed/${kind.path}?range=${range.apiValue}${if (handDrawnOnly) "&made=hand" else ""}&limit=$limit&offset=$offset"
            return Resource.Success(feedPage(offset))
        }
    }

    private inner class Puzzles : PuzzleRepository {
        override suspend fun likePuzzle(id: String): Resource<LikeResult> { requests += "POST puzzles/$id/like"; return likeAnswer() }
        override suspend fun getPuzzleById(id: String): Resource<Puzzle> = error("unused")
        override suspend fun getPuzzles(limit: Int?, offset: Int?, type: String?, difficulty: String?): Resource<List<Puzzle>> = error("unused")
        override suspend fun createPuzzle(request: CreatePuzzleRequest): Resource<String> = error("unused")
        override suspend fun deletePuzzle(id: String): Resource<Unit> = error("unused")
        override suspend fun completePuzzle(id: String): Resource<CompletionResult> = error("unused")
        override suspend fun playPuzzle(id: String): Resource<Unit> = error("unused")
    }

    private inner class Users : UserRepository {
        override suspend fun followUser(userId: String): Resource<Unit> { requests += "POST users/$userId/follow"; return followAnswer() }
        override suspend fun unfollowUser(userId: String): Resource<Unit> { requests += "DELETE users/$userId/follow"; return followAnswer() }
        override suspend fun getMyProfile(): Resource<User> = error("unused")
        override suspend fun updateProfile(username: String?, bio: String?): Resource<Unit> = error("unused")
        override suspend fun changePassword(currentPassword: String, newPassword: String): Resource<Unit> = error("unused")
        override suspend fun changeEmail(newEmail: String): Resource<Unit> = error("unused")
        override suspend fun setAvatar(puzzleId: String): Resource<Unit> { requests += "avatar $puzzleId"; return Resource.Success(Unit) }
        override suspend fun setAvatarDrawing(draft: com.neilb.nonocraft.domain.model.CraftDraft): Resource<String> = error("unused")
        override suspend fun exportData(): Resource<String> = error("unused")
        override suspend fun deleteAccount(): Resource<Unit> = error("unused")
    }

    private suspend fun TestScope.vm(loggedIn: Boolean = true): FeedViewModel {
        val tokens = TokenManager(MapSettings()).apply { if (loggedIn) accessToken = "t" }
        // Only the profile goes over (mock) HTTP: the session needs it to know who is signed in.
        val client = createHttpClient(MockEngine {
            respond(PROFILE_JSON, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }, createJson(), tokens)
        val session = SessionManager(
            tokens, GetMyProfile(UserRepositoryImpl(UserApiService(client))),
            EconomyRepositoryImpl(EconomyApiService(client), TimeProvider { 0L }),
            CampaignRepositoryImpl(CampaignApiService(client)),
            GameDraftStore(MapSettings()), FakePlaylistRepository(), NoGuestAuth, FakeOfflineRepository(),
        )
        if (loggedIn) session.refreshSession()
        val vm = FeedViewModel(GetFeed(Feed()), ToggleLike(Puzzles()), SetFollowing(Users()), session, ObserveEntitlement(Pro()), ReportContent(social), SetBlocked(social), social, DownloadPuzzle(offline, Puzzles(), OfflineAllowance(FixedProMonetization())), SetAvatar(Users()), com.neilb.nonocraft.domain.use_case.puzzle.DeletePuzzle(Puzzles()))
        advanceUntilIdle()
        return vm
    }

    private fun feedRequests() = requests.filter { it.startsWith("GET feed/") }

    @Test
    fun theHandDrawnFilterStaysOnAcrossTabsAndPages() = runTest(dispatcher) {
        feedPage = { offset -> List(20) { item("p${offset + it}", "a") } }
        val vm = vm()
        requests.clear()
        vm.toggleHandDrawn(); advanceUntilIdle()
        assertTrue(vm.uiState.value.handDrawnOnly)
        vm.loadMore(); advanceUntilIdle()
        vm.selectTab(FeedTab.LATEST); advanceUntilIdle()
        vm.toggleHandDrawn(); advanceUntilIdle()
        assertEquals(
            listOf(
                "GET feed/featured?range=all&made=hand&limit=20&offset=0",
                "GET feed/featured?range=all&made=hand&limit=20&offset=20",
                "GET feed/latest?range=all&made=hand&limit=20&offset=0",
                "GET feed/latest?range=all&limit=20&offset=0",
            ),
            feedRequests(),
        )
    }

    @Test
    fun tabsAndRangesLoadTheirOwnEndpoint() = runTest(dispatcher) {
        val vm = vm()
        assertEquals("GET feed/featured?range=all&limit=20&offset=0", feedRequests().single())
        assertEquals(listOf("p1", "p2", "p3"), vm.uiState.value.posts.map { it.id })
        assertEquals("name_a", vm.uiState.value.posts.first().author)

        vm.selectTab(FeedTab.MOST_LIKED); advanceUntilIdle()
        vm.selectTimeRange(TimeRange.WEEK); advanceUntilIdle()
        vm.selectTab(FeedTab.LATEST); advanceUntilIdle()
        vm.selectTimeRange(TimeRange.TODAY); advanceUntilIdle()
        vm.selectTab(FeedTab.FOLLOWING); advanceUntilIdle()
        assertEquals(
            listOf(
                "GET feed/most-liked?range=all&limit=20&offset=0",
                "GET feed/most-liked?range=week&limit=20&offset=0",
                "GET feed/latest?range=week&limit=20&offset=0",
                "GET feed/latest?range=today&limit=20&offset=0",
                "GET feed/following?range=today&limit=20&offset=0",
            ),
            feedRequests().drop(1),
        )
    }

    @Test
    fun pagingAppendsUntilAShortPageAndRefreshStartsOver() = runTest(dispatcher) {
        feedPage = { offset -> List(if (offset == 0) 20 else 5) { item("p${offset + it}", "a") } }
        val vm = vm()
        assertTrue(vm.uiState.value.canLoadMore)
        vm.loadMore(); advanceUntilIdle()
        assertEquals(25, vm.uiState.value.posts.size)
        assertFalse(vm.uiState.value.canLoadMore)
        vm.loadMore(); advanceUntilIdle()
        assertEquals(2, feedRequests().size, "no request past the last page")
        assertEquals("GET feed/featured?range=all&limit=20&offset=20", feedRequests().last())

        vm.refresh(); advanceUntilIdle()
        assertEquals("GET feed/featured?range=all&limit=20&offset=0", feedRequests().last())
        assertEquals(20, vm.uiState.value.posts.size)
        assertFalse(vm.uiState.value.isRefreshing)
    }

    @Test
    fun likeTakesTheServerCountAndRollsBackOnFailure() = runTest(dispatcher) {
        val vm = vm()
        vm.toggleLike("p1"); advanceUntilIdle()
        assertTrue("POST puzzles/p1/like" in requests)
        vm.uiState.value.posts.first().let { assertTrue(it.isLiked); assertEquals(7, it.likes) }

        likeAnswer = { Resource.Error(AppError(ErrorCode.SERVER)) }
        vm.toggleLike("p1")
        vm.uiState.value.posts.first().let { assertFalse(it.isLiked, "optimistic"); assertEquals(6, it.likes) }
        advanceUntilIdle()
        vm.uiState.value.posts.first().let { assertTrue(it.isLiked, "rolled back"); assertEquals(7, it.likes) }
    }

    @Test
    fun followFlipsEveryPostOfTheCreatorAndRollsBackOnFailure() = runTest(dispatcher) {
        val vm = vm()
        vm.toggleFollow("p1"); advanceUntilIdle()
        assertTrue("POST users/a/follow" in requests)
        assertEquals(listOf(true, true, false), vm.uiState.value.posts.map { it.isFollowed })

        vm.toggleFollow("p2"); advanceUntilIdle()
        assertTrue("DELETE users/a/follow" in requests)
        assertEquals(listOf(false, false, false), vm.uiState.value.posts.map { it.isFollowed })

        followAnswer = { Resource.Error(AppError(ErrorCode.SERVER)) }
        vm.toggleFollow("p3"); advanceUntilIdle()
        assertFalse(vm.uiState.value.posts[2].isFollowed)
    }

    @Test
    fun guestsGetTheSignInPromptAndOwnPostsNoFollowButton() = runTest(dispatcher) {
        feedPage = { listOf(item("mine", "me"), item("p3", "b")) }
        val guest = vm(loggedIn = false)
        guest.toggleLike("p3"); guest.toggleFollow("p3"); advanceUntilIdle()
        assertTrue(guest.uiState.value.showSignInPrompt)
        assertTrue(requests.none { it.startsWith("POST") || it.startsWith("DELETE") })
        guest.dismissSignInPrompt()
        assertFalse(guest.uiState.value.showSignInPrompt)

        val me = vm()
        val (mine, theirs) = me.uiState.value.posts
        assertFalse(me.uiState.value.showsFollow(mine))
        assertTrue(me.uiState.value.showsFollow(theirs))
    }

    @Test
    fun reportAndBlockFromThePostMenu() = runTest(dispatcher) {
        val vm = vm()
        vm.openMenu("p1")
        vm.reportPost("p1", ReportReason.SPAM); advanceUntilIdle()
        assertTrue("POST puzzle/p1/report spam" in social.requests)
        assertEquals(FeedNotice.REPORTED, vm.uiState.value.notice)
        assertEquals(null, vm.uiState.value.activeMenuPostId)
        vm.dismissNotice()

        vm.blockAuthor("p1"); advanceUntilIdle()
        assertTrue("POST users/a/block" in social.requests)
        assertEquals(listOf("p3"), vm.uiState.value.posts.map { it.id }, "every post of the blocked creator leaves")
        assertEquals(FeedNotice.BLOCKED, vm.uiState.value.notice)
    }

    @Test
    fun guestsCannotReportOrBlock() = runTest(dispatcher) {
        val vm = vm(loggedIn = false)
        vm.reportPost("p1", ReportReason.SPAM)
        vm.blockAuthor("p1"); advanceUntilIdle()
        assertTrue(social.requests.isEmpty())
        assertTrue(vm.uiState.value.showSignInPrompt)
    }
}
