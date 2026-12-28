package com.neilb.nonocraft.data.session

import com.neilb.nonocraft.domain.repository.AuthRepository
import com.neilb.nonocraft.domain.model.GameDraft
import com.neilb.nonocraft.domain.model.AuthResult
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.FakeOfflineRepository
import com.neilb.nonocraft.data.local.GameDraftStore
import com.neilb.nonocraft.data.local.SessionCache
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.remote.createHttpClient
import com.neilb.nonocraft.data.remote.createJson
import com.neilb.nonocraft.data.remote.service.CampaignApiService
import com.neilb.nonocraft.data.remote.service.EconomyApiService
import com.neilb.nonocraft.data.remote.service.UserApiService
import com.neilb.nonocraft.data.repository.CampaignRepositoryImpl
import com.neilb.nonocraft.data.repository.EconomyRepositoryImpl
import com.neilb.nonocraft.data.repository.UserRepositoryImpl
import com.neilb.nonocraft.domain.model.User
import com.neilb.nonocraft.domain.use_case.user.GetMyProfile
import com.neilb.nonocraft.presentation.playlist.FakePlaylistRepository
import com.neilb.nonocraft.presentation.playlist.NoGuestAuth
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionManagerTest {

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    private val drafts = GameDraftStore(MapSettings())

    private fun session(tokens: TokenManager, cache: SessionCache? = null, auth: AuthRepository = NoGuestAuth, handler: MockRequestHandler): SessionManager {
        val client = createHttpClient(MockEngine(handler), createJson(), tokens)
        return SessionManager(
            tokens, GetMyProfile(UserRepositoryImpl(UserApiService(client))),
            EconomyRepositoryImpl(EconomyApiService(client), TimeProvider { 0L }),
            CampaignRepositoryImpl(CampaignApiService(client)),
            drafts, FakePlaylistRepository(), auth, FakeOfflineRepository(), cache,
        )
    }

    private fun signedIn() = TokenManager(MapSettings()).apply {
        accessToken = "access"
        refreshToken = "refresh"
    }

    @Test
    fun anOfflineCheckKeepsTheSession() = runTest {
        val tokens = signedIn()
        val manager = session(tokens) { throw IOException("offline") }

        assertFalse(manager.refreshSession())
        assertEquals("access", tokens.accessToken)
        assertTrue(tokens.isLoggedIn)
    }

    @Test
    fun aServerErrorKeepsTheSession() = runTest {
        val tokens = signedIn()
        val manager = session(tokens) { respond("""{"success":false}""", HttpStatusCode.InternalServerError, jsonHeaders) }

        assertFalse(manager.refreshSession())
        assertTrue(tokens.isLoggedIn)
    }

    @Test
    fun anUnauthorizedCheckSignsOut() = runTest {
        val tokens = signedIn()
        val manager = session(tokens) { respond("""{"success":false}""", HttpStatusCode.Unauthorized, jsonHeaders) }

        assertFalse(manager.refreshSession())
        assertNull(tokens.accessToken)
        assertNull(tokens.refreshToken)
    }

    @Test
    fun aRejectedRegisteredSessionAsksForSignIn() = runTest {
        val tokens = signedIn()
        val manager = session(tokens) { error("no request expected") }

        manager.onSessionRejected()

        assertTrue(manager.sessionExpired.value)
        assertFalse(tokens.isLoggedIn)
        manager.acknowledgeSessionExpired()
        assertFalse(manager.sessionExpired.value)
    }

    @Test
    fun aRejectedGuestSessionSignsTheGuestBackInSilently() = runTest {
        val tokens = signedIn().apply {
            isAnonymous = true
            setGuestMode()
        }
        val manager = session(tokens) { error("no request expected") }

        manager.onSessionRejected()

        // NoGuestAuth fails like an offline launch: the guest stays a guest and retries next launch.
        assertFalse(manager.sessionExpired.value)
        assertTrue(tokens.hasChosenGuestMode)
        assertFalse(tokens.isLoggedIn)
    }

    /** The server gives this install's guest a new session. */
    private class GuestIsBack(private val tokens: TokenManager) : AuthRepository by NoGuestAuth {
        var signIns = 0
        override suspend fun signInAsGuest(): Resource<AuthResult> {
            signIns++
            tokens.accessToken = "new"
            tokens.refreshToken = "new-refresh"
            tokens.isAnonymous = true
            return Resource.Success(AuthResult("new", "new-refresh", null))
        }
    }

    private suspend fun guestAfterAMonth(previousId: String, check: suspend (SessionManager, TokenManager, GuestIsBack) -> Unit) {
        val tokens = signedIn().apply { isAnonymous = true; setGuestMode() }
        val auth = GuestIsBack(tokens)
        drafts.save(GameDraft(gameId = "p1", size = 1, progressPercent = 0, savedAtMillis = 0, userGrid = listOf(listOf(0))))
        val cache = SessionCache(MapSettings()).apply { user = player.copy(id = previousId, isAnonymous = true) }
        val manager = session(tokens, cache, auth) { request ->
            if (request.headers[HttpHeaders.Authorization] == "Bearer new") respond(PROFILE, headers = jsonHeaders)
            else respond("""{"success":false}""", HttpStatusCode.Unauthorized, jsonHeaders)
        }
        manager.restoreSession()
        assertTrue(manager.refreshSession())
        check(manager, tokens, auth)
    }

    @Test
    fun aGuestBackAfterAMonthKeepsAccountAndDraft() = runTest {
        guestAfterAMonth("me") { manager, tokens, auth ->
            assertEquals("me", manager.userProfile.value?.id)
            assertTrue(tokens.hasChosenGuestMode)
            assertFalse(manager.sessionExpired.value)
            assertEquals("p1", drafts.draft.value?.gameId)
            assertEquals(1, auth.signIns)
        }
    }

    @Test
    fun aGuestTheServerNoLongerKnowsStartsClean() = runTest {
        guestAfterAMonth("somebody-else") { manager, _, _ ->
            assertEquals("me", manager.userProfile.value?.id)
            assertNull(drafts.draft.value)
        }
    }

    private val player = User(
        id = "me", email = "", username = "me", bio = null, avatarPuzzleId = null, isPremium = false, emailVerified = true, stars = 3,
        streakCount = 0, solvedPuzzles = 0, solvedDailies = 0, followersCount = 0, followingCount = 0, postsCount = 0,
    )

    @Test
    fun aLaunchOpensWithTheLastKnownProfileWithoutTheServer() = runTest {
        val manager = session(signedIn(), SessionCache(MapSettings()).apply { user = player }) { error("no request expected") }

        assertTrue(manager.restoreSession())
        assertEquals("me", manager.userProfile.value?.username)
    }

    @Test
    fun aLaunchWithoutAKnownProfileAsksTheServer() = runTest {
        assertFalse(session(signedIn(), SessionCache(MapSettings())) { error("no request expected") }.restoreSession())
    }

    @Test
    fun aSessionRefusedAfterARestoredLaunchAsksForSignIn() = runTest {
        val tokens = signedIn()
        val manager = session(tokens, SessionCache(MapSettings()).apply { user = player }) {
            respond("""{"success":false}""", HttpStatusCode.Unauthorized, jsonHeaders)
        }
        manager.restoreSession()

        assertFalse(manager.refreshSession())
        assertTrue(manager.sessionExpired.value)
        assertFalse(tokens.isLoggedIn)
    }
}

private const val PROFILE =
    """{"success":true,"data":{"id":"me","username":"guest_1","email":"","isPremium":false,"emailVerified":false,"stars":0,"streakCount":0,"isAnonymous":true}}"""
