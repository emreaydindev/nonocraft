package com.neilb.nonocraft.data.session

import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.FakeOfflineRepository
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

    private fun session(tokens: TokenManager, handler: MockRequestHandler): SessionManager {
        val client = createHttpClient(MockEngine(handler), createJson(), tokens)
        return SessionManager(
            tokens, GetMyProfile(UserRepositoryImpl(UserApiService(client))),
            EconomyRepositoryImpl(EconomyApiService(client), TimeProvider { 0L }),
            CampaignRepositoryImpl(CampaignApiService(client)),
            GameDraftStore(MapSettings()), FakePlaylistRepository(), NoGuestAuth, FakeOfflineRepository(),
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
}
