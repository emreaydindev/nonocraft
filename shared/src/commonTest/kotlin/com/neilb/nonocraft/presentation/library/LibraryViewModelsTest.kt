package com.neilb.nonocraft.presentation.library
import com.neilb.nonocraft.data.FakeOfflineRepository
import com.neilb.nonocraft.data.FixedProMonetization
import com.neilb.nonocraft.domain.use_case.offline.*

import androidx.lifecycle.SavedStateHandle
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.CraftDraftStore
import com.neilb.nonocraft.domain.model.CraftDraft
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.model.LibraryCounts
import com.neilb.nonocraft.domain.model.LibraryList
import com.neilb.nonocraft.domain.model.LikeResult
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.DailyRepository
import com.neilb.nonocraft.domain.use_case.user.SetAvatar
import com.neilb.nonocraft.presentation.screens.dashboard.feed.FeedNotice
import com.neilb.nonocraft.presentation.social.FakeSocialRepository
import com.neilb.nonocraft.domain.use_case.daily.GetDailyDays
import com.neilb.nonocraft.domain.use_case.library.GetLibraryCounts
import com.neilb.nonocraft.domain.use_case.library.GetLibraryPage
import com.neilb.nonocraft.domain.use_case.playlist.CreatePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.DeletePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylistPuzzles
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylists
import com.neilb.nonocraft.domain.use_case.playlist.RenamePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.SetPuzzleInPlaylist
import com.neilb.nonocraft.domain.use_case.puzzle.ToggleLike
import com.neilb.nonocraft.presentation.playlist.FakePlaylistRepository
import com.neilb.nonocraft.presentation.screens.dashboard.library.LibraryViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.library.detail.LibraryCategory
import com.neilb.nonocraft.presentation.screens.dashboard.library.detail.LibraryDetailViewModel
import com.russhwolf.settings.MapSettings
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

private object NoDaily : DailyRepository {
    override suspend fun getToday(): Resource<Puzzle> = error("unused")
    override suspend fun getByDate(date: String): Resource<Puzzle> = error("unused")
    override suspend fun getRecentDays(count: Int): Resource<List<DailyDay>> = error("unused")
}

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private val library = FakeLibraryRepository(
        lists = mapOf(
            LibraryList.LIKED to listOf(libraryPuzzle("l1", liked = true, likes = 4), libraryPuzzle("l2", liked = true), libraryPuzzle("l3", liked = true)),
            LibraryList.SOLVED to listOf(libraryPuzzle("s1")),
            LibraryList.SHARED to listOf(libraryPuzzle("mine")),
        ),
        counts = LibraryCounts(liked = 3, solved = 1, shared = 1, dailies = 7),
    )
    private val puzzles = FakePuzzleRepository { Resource.Success(LikeResult(isLiked = false, likeCount = 3)) }
    private val drafts = CraftDraftStore(MapSettings())
    private val playlists = FakePlaylistRepository()
    private val offline = FakeOfflineRepository()
    private val social = FakeSocialRepository()

    private suspend fun TestScope.detail(categoryId: String, loggedIn: Boolean = true): LibraryDetailViewModel {
        val vm = LibraryDetailViewModel(
            SavedStateHandle(mapOf("categoryId" to categoryId)), GetDailyDays(NoDaily),
            GetPlaylist(playlists), GetPlaylistPuzzles(playlists), RenamePlaylist(playlists), DeletePlaylist(playlists),
            SetPuzzleInPlaylist(playlists), playlists, GetLibraryPage(library), ToggleLike(puzzles), drafts, testSession(loggedIn),
            ObserveDownloads(offline), DownloadPuzzle(offline, puzzles, OfflineAllowance(FixedProMonetization())), RemoveDownload(offline),
            OfflineAllowance(FixedProMonetization()), SetAvatar(FakeAvatarUsers), com.neilb.nonocraft.domain.use_case.puzzle.DeletePuzzle(puzzles), com.neilb.nonocraft.domain.use_case.social.ReportContent(social), social,
        )
        advanceUntilIdle()
        return vm
    }

    private val LibraryDetailViewModel.ids get() = uiState.value.posts.map { it.id }

    @Test
    fun likedPagesFromTheServer() = runTest(dispatcher) {
        val vm = detail("liked")
        assertEquals(LibraryCategory.LIKED, vm.uiState.value.category)
        assertEquals(listOf("l1", "l2"), vm.ids)
        assertTrue(vm.uiState.value.canLoadMore)
        vm.loadMore(); advanceUntilIdle()
        assertEquals(listOf("l1", "l2", "l3"), vm.ids)
        assertFalse(vm.uiState.value.canLoadMore)
        assertEquals(listOf("LIKED me 0", "LIKED me 2"), library.calls)
    }

    @Test
    fun comingBackKeepsLoadedPagesAndCommentsMoveTheCount() = runTest(dispatcher) {
        val vm = detail("liked")
        vm.loadMore(); advanceUntilIdle()
        vm.onReturn(); advanceUntilIdle()
        assertEquals(listOf("l1", "l2", "l3"), vm.ids)
        assertEquals("LIKED me 0", library.calls.last())

        val before = vm.uiState.value.posts.first().comments
        social.createComment("l1", "hi"); advanceUntilIdle()
        assertEquals(before + 1, vm.uiState.value.posts.first().comments)
    }

    @Test
    fun useAsAvatarSaysSo() = runTest(dispatcher) {
        val vm = detail("completed")
        vm.useAsAvatar("s1"); advanceUntilIdle()
        assertEquals(FeedNotice.AVATAR_SET, vm.uiState.value.notice)
    }

    @Test
    fun solvedAndSharedUseTheirOwnLists() = runTest(dispatcher) {
        assertEquals(listOf("s1"), detail("completed").ids)
        assertEquals(listOf("mine"), detail("shared").ids)
        assertEquals(listOf("SOLVED me 0", "SHARED me 0"), library.calls)
    }

    @Test
    fun guestsGetSignInInsteadOfARequest() = runTest(dispatcher) {
        val vm = detail("liked", loggedIn = false)
        assertEquals(ErrorCode.UNAUTHORIZED, vm.uiState.value.error)
        assertTrue(vm.ids.isEmpty())
        assertTrue(library.calls.isEmpty())
    }

    @Test
    fun likeTakesTheServersAnswer() = runTest(dispatcher) {
        val vm = detail("liked")
        vm.handlePostAction(com.neilb.nonocraft.presentation.components.PostAction.LikeClick("l1"))
        assertFalse(vm.uiState.value.posts.first().isLiked)
        advanceUntilIdle()
        assertEquals(listOf("l1"), puzzles.liked)
        assertEquals(3, vm.uiState.value.posts.first().likes)
    }

    @Test
    fun draftsListTheLocalDraftsAndFollowChanges() = runTest(dispatcher) {
        drafts.save(CraftDraft("d1", "Cat", "", 5, listOf("#FFFFFF", "#FF0000", "#00FF00"), List(5) { List(5) { 1 } }, updatedAt = 1))
        drafts.save(CraftDraft("d0", "Line", "", 5, listOf("#FFFFFF", "#000000"), List(5) { List(5) { 1 } }, updatedAt = 0))
        val vm = detail("drafts")
        assertTrue(vm.uiState.value.isDrafts)
        assertEquals(listOf("d1", "d0"), vm.ids)
        // Colour drafts show their first ink colour; mono ones (black ink) a visible accent instead.
        assertEquals(0xFFFF0000, vm.uiState.value.posts[0].accentColor)
        assertEquals(0xFF4CAF50, vm.uiState.value.posts[1].accentColor)
        drafts.delete("d1"); drafts.delete("d0"); advanceUntilIdle()
        assertTrue(vm.ids.isEmpty())
        assertTrue(library.calls.isEmpty())
    }

    @Test
    fun downloadedStaysEmpty() = runTest(dispatcher) {
        val vm = detail("downloaded")
        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.ids.isEmpty())
    }

    @Test
    fun libraryTilesShowServerCountsAndLocalDrafts() = runTest(dispatcher) {
        drafts.save(CraftDraft("d1", "", "", 5, listOf("#FFFFFF", "#000000"), List(5) { List(5) { 0 } }, updatedAt = 1))
        val vm = LibraryViewModel(GetPlaylists(playlists), CreatePlaylist(playlists), GetLibraryCounts(library), playlists, drafts, testSession(true), ObserveDownloads(offline))
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(listOf(3, 1, 1, 7, 1, 0), listOf(state.likedArtsCount, state.completedLevelsCount, state.sharedArtsCount, state.completedDailiesCount, state.draftArtsCount, state.downloadedLevelsCount))

        library.counts = LibraryCounts(liked = 4, solved = 1, shared = 1, dailies = 7)
        vm.refresh(); advanceUntilIdle()
        assertEquals(4, vm.uiState.value.likedArtsCount)
    }
}
