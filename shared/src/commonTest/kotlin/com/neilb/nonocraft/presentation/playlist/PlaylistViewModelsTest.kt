package com.neilb.nonocraft.presentation.playlist
import com.neilb.nonocraft.data.FakeOfflineRepository
import com.neilb.nonocraft.data.FixedProMonetization
import com.neilb.nonocraft.domain.use_case.offline.*

import androidx.lifecycle.SavedStateHandle
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.domain.model.Playlist
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.DailyRepository
import com.neilb.nonocraft.domain.use_case.daily.GetDailyDays
import com.neilb.nonocraft.domain.use_case.playlist.CreatePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.DeletePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylist
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylistPuzzles
import com.neilb.nonocraft.domain.use_case.playlist.GetPlaylists
import com.neilb.nonocraft.domain.use_case.playlist.RenamePlaylist
import com.neilb.nonocraft.domain.use_case.playlist.SetPuzzleInPlaylist
import com.neilb.nonocraft.presentation.screens.dashboard.library.detail.LibraryCategory
import com.neilb.nonocraft.presentation.screens.dashboard.library.detail.LibraryDetailViewModel
import com.neilb.nonocraft.presentation.screens.playlist.AddToPlaylistViewModel
import com.neilb.nonocraft.data.local.CraftDraftStore
import com.neilb.nonocraft.domain.use_case.library.GetLibraryPage
import com.neilb.nonocraft.domain.use_case.puzzle.ToggleLike
import com.neilb.nonocraft.presentation.library.FakeLibraryRepository
import com.neilb.nonocraft.presentation.library.FakePuzzleRepository
import com.neilb.nonocraft.presentation.library.testSession
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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

private fun puzzle(id: String) = Puzzle(
    id = id, title = id, description = null, userId = "creator", username = "creator", size = 5,
    paletteHex = listOf("#FF0000"), grid = List(5) { List(5) { 1 } }, type = "community", difficulty = "easy",
    isPublic = true, likeCount = 0, commentCount = 0, playCount = 0, isLiked = false, isCompleted = false,
    createdAt = null, dailyDate = null,
)

private object NoDaily : DailyRepository {
    override suspend fun getToday(): Resource<Puzzle> = error("unused")
    override suspend fun getByDate(date: String): Resource<Puzzle> = error("unused")
    override suspend fun getRecentDays(count: Int): Resource<List<DailyDay>> = error("unused")
}

@OptIn(ExperimentalCoroutinesApi::class)
class PlaylistViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    @BeforeTest fun setUp() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun tearDown() { Dispatchers.resetMain() }

    private val repo = FakePlaylistRepository(
        initial = listOf(Playlist("a", "Hard", "", 0), Playlist("b", "Cute", "", 0)),
        puzzles = mapOf("p1" to puzzle("p1"), "p2" to puzzle("p2")),
    ).apply { members["a"] = mutableListOf("p1", "p2") }

    private fun picker() = AddToPlaylistViewModel(
        SavedStateHandle(mapOf(AddToPlaylistViewModel.PUZZLE_ID_KEY to "p1")),
        GetPlaylists(repo), CreatePlaylist(repo), SetPuzzleInPlaylist(repo),
    )

    private suspend fun detail(id: String = "a") = LibraryDetailViewModel(
        SavedStateHandle(mapOf("categoryId" to id)), GetDailyDays(NoDaily),
        GetPlaylist(repo), GetPlaylistPuzzles(repo), RenamePlaylist(repo), DeletePlaylist(repo), SetPuzzleInPlaylist(repo), repo,
        GetLibraryPage(FakeLibraryRepository()), ToggleLike(FakePuzzleRepository { error("unused") }),
        CraftDraftStore(MapSettings()), testSession(loggedIn = true),
        ObserveDownloads(FakeOfflineRepository()), DownloadPuzzle(FakeOfflineRepository(), FakePuzzleRepository { error("unused") }, OfflineAllowance(FixedProMonetization())),
        RemoveDownload(FakeOfflineRepository()), OfflineAllowance(FixedProMonetization()),
        com.neilb.nonocraft.domain.use_case.user.SetAvatar(com.neilb.nonocraft.presentation.library.FakeAvatarUsers), com.neilb.nonocraft.domain.use_case.puzzle.DeletePuzzle(FakePuzzleRepository { error("unused") }), com.neilb.nonocraft.domain.use_case.social.ReportContent(com.neilb.nonocraft.presentation.social.FakeSocialRepository()), com.neilb.nonocraft.presentation.social.FakeSocialRepository(),
    )

    @Test
    fun pickerChecksPlaylistsHoldingThePuzzleAndToggles() = runTest(dispatcher) {
        val vm = picker()
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(listOf(true, false), state.playlists.map { it.containsPuzzle })

        vm.toggle("b")
        assertTrue(vm.uiState.value.playlists.first { it.id == "b" }.containsPuzzle)
        advanceUntilIdle()
        assertEquals(listOf("p1"), repo.members["b"]?.toList())

        vm.toggle("a")
        advanceUntilIdle()
        assertEquals(listOf("p2"), repo.members["a"]?.toList())
        assertFalse(vm.uiState.value.playlists.first { it.id == "a" }.containsPuzzle)
    }

    @Test
    fun pickerRollsBackAFailedToggle() = runTest(dispatcher) {
        val vm = picker()
        advanceUntilIdle()
        repo.failNext = ErrorCode.NETWORK
        vm.toggle("b")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.playlists.first { it.id == "b" }.containsPuzzle)
        assertTrue(vm.uiState.value.actionFailed)
    }

    @Test
    fun pickerCreatesAPlaylistWithThePuzzleIn() = runTest(dispatcher) {
        val vm = picker()
        advanceUntilIdle()
        vm.create("  New one ")
        advanceUntilIdle()
        val first = vm.uiState.value.playlists.first()
        assertEquals("New one", first.name)
        assertTrue(first.containsPuzzle)
        assertEquals(1, vm.uiState.value.createdCount)
        assertEquals(listOf("p1"), repo.members[first.id]?.toList())
        // The shared cache (Library) has it too.
        assertEquals("New one", repo.playlists.value!!.first().name)

        vm.create("   ")
        advanceUntilIdle()
        assertEquals(ErrorCode.VALIDATION, vm.uiState.value.createError)
    }

    @Test
    fun detailShowsRealPuzzlesAndRemoves() = runTest(dispatcher) {
        val vm = detail()
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(LibraryCategory.PLAYLIST, state.category)
        assertEquals("Hard", state.playlistName)
        assertEquals(listOf("p1", "p2"), state.posts.map { it.id })

        vm.removeFromPlaylist("p1")
        advanceUntilIdle()
        assertEquals(listOf("p2"), vm.uiState.value.posts.map { it.id })
        assertEquals(listOf("p2"), repo.members["a"]?.toList())
    }

    @Test
    fun detailReloadsWhenAPickerChangesIt() = runTest(dispatcher) {
        val vm = detail("b")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.posts.isEmpty())
        repo.addPuzzle("b", "p2")
        advanceUntilIdle()
        assertEquals(listOf("p2"), vm.uiState.value.posts.map { it.id })
    }

    @Test
    fun detailRenamesAndDeletes() = runTest(dispatcher) {
        val vm = detail()
        advanceUntilIdle()
        vm.renamePlaylist("Harder")
        advanceUntilIdle()
        assertEquals("Harder", vm.uiState.value.playlistName)
        assertEquals("Harder", repo.playlists.value!!.first { it.id == "a" }.name)

        vm.deletePlaylist()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isPlaylistGone)
        assertTrue(repo.playlists.value!!.none { it.id == "a" })
    }

    @Test
    fun detailOfADeletedPlaylistCloses() = runTest(dispatcher) {
        val vm = detail("gone")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isPlaylistGone)
    }
}
