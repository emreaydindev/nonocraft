package com.neilb.nonocraft.presentation.library

import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.repository.UserRepository
import com.neilb.nonocraft.data.FakeOfflineRepository

import com.neilb.nonocraft.presentation.playlist.NoGuestAuth
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.GameDraftStore
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.remote.createHttpClient
import com.neilb.nonocraft.data.remote.createJson
import com.neilb.nonocraft.data.remote.dto.CreatePuzzleRequest
import com.neilb.nonocraft.data.remote.service.CampaignApiService
import com.neilb.nonocraft.data.remote.service.EconomyApiService
import com.neilb.nonocraft.data.remote.service.UserApiService
import com.neilb.nonocraft.data.repository.CampaignRepositoryImpl
import com.neilb.nonocraft.data.repository.EconomyRepositoryImpl
import com.neilb.nonocraft.data.repository.UserRepositoryImpl
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.model.CompletionResult
import com.neilb.nonocraft.domain.model.LibraryCounts
import com.neilb.nonocraft.domain.model.LibraryList
import com.neilb.nonocraft.domain.model.LibraryPage
import com.neilb.nonocraft.domain.model.LikeResult
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.repository.LibraryRepository
import com.neilb.nonocraft.domain.repository.PuzzleRepository
import com.neilb.nonocraft.domain.use_case.user.GetMyProfile
import com.neilb.nonocraft.presentation.playlist.FakePlaylistRepository
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf

private const val ME_JSON =
    """{"success":true,"data":{"id":"me","username":"me","email":"me@x","isPremium":false,"emailVerified":true,"stars":0,"streakCount":0}}"""

/** A session signed in as `me` (one mocked `GET users/me`), or a guest. */
suspend fun testSession(loggedIn: Boolean): SessionManager {
    val tokens = TokenManager(MapSettings()).apply { if (loggedIn) accessToken = "t" }
    val client = createHttpClient(MockEngine {
        respond(ME_JSON, headers = headersOf(HttpHeaders.ContentType, "application/json"))
    }, createJson(), tokens)
    return SessionManager(
        tokens, GetMyProfile(UserRepositoryImpl(UserApiService(client))),
        EconomyRepositoryImpl(EconomyApiService(client), TimeProvider { 0L }),
        CampaignRepositoryImpl(CampaignApiService(client)),
        GameDraftStore(MapSettings()), FakePlaylistRepository(), NoGuestAuth, FakeOfflineRepository(),
    ).apply { if (loggedIn) refreshSession() }
}

fun libraryPuzzle(id: String, liked: Boolean = false, likes: Int = 0) = Puzzle(
    id = id, title = id, description = null, userId = "creator", username = "creator", size = 5,
    paletteHex = listOf("#FF0000"), grid = List(5) { List(5) { 1 } }, type = "community", difficulty = "easy",
    isPublic = true, likeCount = likes, commentCount = 0, playCount = 0, isLiked = liked, isCompleted = true,
    createdAt = null, dailyDate = null,
)

/** Pages [lists] by offset; records every call as "LIST owner offset". */
class FakeLibraryRepository(
    val lists: Map<LibraryList, List<Puzzle>> = emptyMap(),
    var counts: LibraryCounts = LibraryCounts(0, 0, 0, 0),
    val pageSize: Int = 2,
) : LibraryRepository {
    val calls = mutableListOf<String>()
    var fail: ErrorCode? = null

    override suspend fun getCounts(): Resource<LibraryCounts> = Resource.Success(counts)

    override suspend fun getPage(list: LibraryList, ownerId: String, limit: Int, offset: Int): Resource<LibraryPage> {
        calls += "$list $ownerId $offset"
        fail?.let { return Resource.Error(it) }
        val all = lists[list].orEmpty()
        return Resource.Success(LibraryPage(all.drop(offset).take(pageSize), hasMore = offset + pageSize < all.size))
    }
}

/** Only likes are used; [likeAnswer] is the server's reply. */
class FakePuzzleRepository(var likeAnswer: (String) -> Resource<LikeResult>) : PuzzleRepository {
    val liked = mutableListOf<String>()
    override suspend fun likePuzzle(id: String): Resource<LikeResult> { liked += id; return likeAnswer(id) }
    /** `GET /puzzles/:id`; unused unless a test sets it. */
    var byId: (String) -> Resource<Puzzle> = { error("unused") }
    override suspend fun getPuzzleById(id: String): Resource<Puzzle> = byId(id)
    override suspend fun getPuzzles(limit: Int?, offset: Int?, type: String?, difficulty: String?): Resource<List<Puzzle>> = error("unused")
    override suspend fun createPuzzle(request: CreatePuzzleRequest): Resource<String> = error("unused")
    override suspend fun deletePuzzle(id: String): Resource<Unit> = error("unused")
    override suspend fun completePuzzle(id: String): Resource<CompletionResult> = error("unused")
    override suspend fun playPuzzle(id: String): Resource<Unit> = error("unused")
}

/** Accepts any avatar; nothing else is used. */
object FakeAvatarUsers : UserRepository {
    override suspend fun setAvatar(puzzleId: String): Resource<Unit> = Resource.Success(Unit)
    override suspend fun setAvatarDrawing(draft: com.neilb.nonocraft.domain.model.CraftDraft): Resource<String> = Resource.Success("drawn-${draft.id}")
    override suspend fun exportData(): Resource<String> = error("unused")
    override suspend fun getMyProfile(): Resource<User> = error("unused")
    override suspend fun updateProfile(username: String?, bio: String?): Resource<Unit> = error("unused")
    override suspend fun changePassword(currentPassword: String, newPassword: String): Resource<Unit> = error("unused")
    override suspend fun changeEmail(newEmail: String): Resource<Unit> = error("unused")
    override suspend fun followUser(userId: String): Resource<Unit> = error("unused")
    override suspend fun unfollowUser(userId: String): Resource<Unit> = error("unused")
    override suspend fun deleteAccount(): Resource<Unit> = error("unused")
}

/** Waits in real time: [testSession]'s mocked HTTP client answers on its own thread, which test time doesn't drive. */
suspend fun kotlinx.coroutines.test.TestScope.awaitUntil(condition: () -> Boolean) {
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        kotlinx.coroutines.withTimeout(5_000) {
            while (!condition()) {
                testScheduler.runCurrent()
                kotlinx.coroutines.delay(5)
            }
        }
    }
}
