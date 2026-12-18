package com.neilb.nonocraft.presentation.social

import com.neilb.nonocraft.data.FakeOfflineRepository

import com.neilb.nonocraft.presentation.playlist.NoGuestAuth
import com.neilb.nonocraft.presentation.playlist.FakePlaylistRepository
import androidx.lifecycle.SavedStateHandle
import com.neilb.nonocraft.common.ErrorCode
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
import com.neilb.nonocraft.domain.model.ReportReason
import com.neilb.nonocraft.domain.use_case.social.DeleteComment
import com.neilb.nonocraft.domain.use_case.social.GetComments
import com.neilb.nonocraft.domain.use_case.social.PostComment
import com.neilb.nonocraft.domain.use_case.social.ReportContent
import com.neilb.nonocraft.domain.use_case.social.SetBlocked
import com.neilb.nonocraft.domain.use_case.social.ToggleCommentLike
import com.neilb.nonocraft.domain.use_case.user.GetMyProfile
import com.neilb.nonocraft.presentation.screens.comments.CommentsNotice
import com.neilb.nonocraft.presentation.screens.comments.CommentsViewModel
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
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
import kotlin.test.assertTrue

private const val ME_JSON =
    """{"success":true,"data":{"id":"me","username":"me","email":"me@x","isPremium":false,"emailVerified":true,"stars":0,"streakCount":0}}"""

@OptIn(ExperimentalCoroutinesApi::class)
class CommentsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private val social = FakeSocialRepository().apply {
        comments += comment("c1", "a")
        comments += comment("c2", "b", likes = 3)
        comments += comment("c3", "a")
        comments += comment("other", "a", puzzleId = "p2")
    }

    private suspend fun TestScope.vm(loggedIn: Boolean = true): CommentsViewModel {
        val tokens = TokenManager(MapSettings()).apply { if (loggedIn) accessToken = "t" }
        val client = createHttpClient(MockEngine {
            respond(ME_JSON, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }, createJson(), tokens)
        val session = SessionManager(
            tokens, GetMyProfile(UserRepositoryImpl(UserApiService(client))),
            EconomyRepositoryImpl(EconomyApiService(client), TimeProvider { 0L }),
            CampaignRepositoryImpl(CampaignApiService(client)),
            GameDraftStore(MapSettings()), FakePlaylistRepository(), NoGuestAuth, FakeOfflineRepository(),
        )
        if (loggedIn) session.refreshSession()
        val vm = CommentsViewModel(
            SavedStateHandle(mapOf(CommentsViewModel.PUZZLE_ID_KEY to "p1")),
            GetComments(social), PostComment(social), DeleteComment(social), ToggleCommentLike(social),
            ReportContent(social), SetBlocked(social), social, session,
        )
        advanceUntilIdle()
        return vm
    }

    private val CommentsViewModel.ids get() = uiState.value.comments.map { it.id }

    @Test
    fun loadsThePuzzlesComments() = runTest(dispatcher) {
        val vm = vm()
        assertEquals(listOf("c1", "c2", "c3"), vm.ids)
        assertFalse(vm.uiState.value.isLoading)
        assertFalse(vm.uiState.value.isEmpty)
    }

    @Test
    fun postingTrimsReloadsAndBumpsTheCounter() = runTest(dispatcher) {
        val vm = vm()
        vm.post("  hello  "); advanceUntilIdle()
        assertTrue("POST puzzles/p1/comments hello" in social.requests)
        assertEquals("hello", vm.uiState.value.comments.first().text)
        assertEquals(1, vm.uiState.value.postedCount)

        social.failNext = ErrorCode.USER_BLOCKED
        vm.post("again"); advanceUntilIdle()
        assertEquals(ErrorCode.USER_BLOCKED, vm.uiState.value.postError)
        assertEquals(1, vm.uiState.value.postedCount, "a failed post keeps the text")
    }

    @Test
    fun deleteOnlyOwnAndRestoreOnFailure() = runTest(dispatcher) {
        val vm = vm()
        vm.delete("c1"); advanceUntilIdle()
        assertTrue(social.requests.none { it.startsWith("DELETE") }, "not own")

        vm.post("mine"); advanceUntilIdle()
        val mine = vm.uiState.value.comments.first { it.isOwn }.id
        social.failNext = ErrorCode.SERVER
        vm.delete(mine)
        assertFalse(mine in vm.ids, "optimistic")
        advanceUntilIdle()
        assertTrue(mine in vm.ids, "restored")
        assertEquals(CommentsNotice.FAILED, vm.uiState.value.notice)

        vm.delete(mine); advanceUntilIdle()
        assertFalse(mine in vm.ids)
        assertEquals(CommentsNotice.DELETED, vm.uiState.value.notice)
    }

    @Test
    fun likeTakesTheServerCount() = runTest(dispatcher) {
        val vm = vm()
        vm.toggleLike("c2")
        assertEquals(4, vm.uiState.value.comments.first { it.id == "c2" }.likeCount, "optimistic")
        advanceUntilIdle()
        vm.uiState.value.comments.first { it.id == "c2" }.let { assertTrue(it.isLiked); assertEquals(9, it.likeCount) }
    }

    @Test
    fun reportAndBlockTheAuthor() = runTest(dispatcher) {
        val vm = vm()
        vm.report("c2", ReportReason.OFFENSIVE); advanceUntilIdle()
        assertTrue("POST comment/c2/report offensive" in social.requests)
        assertEquals(CommentsNotice.REPORTED, vm.uiState.value.notice)

        vm.blockAuthor("c1"); advanceUntilIdle()
        assertTrue("POST users/a/block" in social.requests)
        assertEquals(listOf("c2"), vm.ids, "all of a's comments leave")
        assertEquals(CommentsNotice.BLOCKED, vm.uiState.value.notice)
    }

    @Test
    fun guestsCanReadButGetTheSignInPromptForActions() = runTest(dispatcher) {
        val vm = vm(loggedIn = false)
        assertEquals(3, vm.ids.size)
        vm.post("hi"); vm.toggleLike("c1"); vm.report("c1", ReportReason.SPAM); vm.blockAuthor("c1"); advanceUntilIdle()
        assertTrue(social.requests.all { it.startsWith("GET") })
        assertTrue(vm.uiState.value.showSignInPrompt)
    }

    @Test
    fun anUnverifiedEmailAsksForTheCodeThenPostsTheSameComment() = runTest(dispatcher) {
        val vm = vm()
        social.failNext = ErrorCode.EMAIL_NOT_VERIFIED
        vm.post("first!"); advanceUntilIdle()
        assertTrue(vm.uiState.value.needsEmailVerification)
        assertEquals(null, vm.uiState.value.postError, "the code sheet, not an error")
        assertEquals(0, vm.uiState.value.postedCount)

        vm.onEmailVerified(); advanceUntilIdle()
        assertFalse(vm.uiState.value.needsEmailVerification)
        assertEquals(1, vm.uiState.value.postedCount)
        assertEquals("first!", vm.uiState.value.comments.first().text)

        social.failNext = ErrorCode.EMAIL_NOT_VERIFIED
        vm.post("second"); advanceUntilIdle()
        vm.dismissEmailVerification(); advanceUntilIdle()
        assertFalse(vm.uiState.value.needsEmailVerification)
        assertEquals(1, vm.uiState.value.postedCount, "nothing posted after closing the sheet")
    }

}
