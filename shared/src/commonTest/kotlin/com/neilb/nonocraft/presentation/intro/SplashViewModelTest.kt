package com.neilb.nonocraft.presentation.intro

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
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.use_case.user.GetMyProfile
import com.neilb.nonocraft.presentation.playlist.FakePlaylistRepository
import com.neilb.nonocraft.presentation.playlist.NoGuestAuth
import com.neilb.nonocraft.presentation.screens.intro.SplashDestination
import com.neilb.nonocraft.presentation.screens.intro.SplashViewModel
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SplashViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
    private val me = """{"success":true,"data":{"id":"me","username":"me","email":"me@x","isPremium":false,"emailVerified":true,"stars":0,"streakCount":0}}"""

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private fun tokens(signedIn: Boolean, onboarded: Boolean = true, tutorial: Boolean = true) =
        TokenManager(MapSettings()).apply {
            hasCompletedOnboarding = onboarded
            hasSeenTutorial = tutorial
            if (signedIn) {
                accessToken = "access"
                refreshToken = "refresh"
            }
        }

    private suspend fun destination(tokens: TokenManager, handler: MockRequestHandler): SplashDestination {
        val client = createHttpClient(MockEngine(handler), createJson(), tokens)
        val session = SessionManager(
            tokens, GetMyProfile(UserRepositoryImpl(UserApiService(client))),
            EconomyRepositoryImpl(EconomyApiService(client), TimeProvider { 0L }),
            CampaignRepositoryImpl(CampaignApiService(client)),
            GameDraftStore(MapSettings()), FakePlaylistRepository(), NoGuestAuth, FakeOfflineRepository(),
        )
        return SplashViewModel(tokens, session).destination.first { it != SplashDestination.Loading }
    }

    @Test
    fun aSignedInPlayerGoesHome() = runTest(dispatcher) {
        assertEquals(SplashDestination.Dashboard, destination(tokens(signedIn = true)) { respond(me, HttpStatusCode.OK, jsonHeaders) })
    }

    @Test
    fun anOfflineLaunchKeepsASignedInPlayerSignedIn() = runTest(dispatcher) {
        val tokens = tokens(signedIn = true)

        val destination = destination(tokens) { throw IOException("offline") }

        assertEquals(SplashDestination.Dashboard, destination)
        assertTrue(tokens.isLoggedIn)
    }

    @Test
    fun aServerOutageKeepsASignedInPlayerSignedIn() = runTest(dispatcher) {
        val tokens = tokens(signedIn = true)

        val destination = destination(tokens) { respond("""{"success":false}""", HttpStatusCode.ServiceUnavailable, jsonHeaders) }

        assertEquals(SplashDestination.Dashboard, destination)
        assertTrue(tokens.isLoggedIn)
    }

    @Test
    fun aRevokedSessionGoesToSignIn() = runTest(dispatcher) {
        val tokens = tokens(signedIn = true)

        val destination = destination(tokens) { respond("""{"success":false}""", HttpStatusCode.Unauthorized, jsonHeaders) }

        assertEquals(SplashDestination.AuthGateway, destination)
        assertFalse(tokens.isLoggedIn)
    }

    @Test
    fun theFirstLaunchShowsOnboarding() = runTest(dispatcher) {
        assertEquals(SplashDestination.Onboarding, destination(tokens(signedIn = false, onboarded = false)) { error("offline guest") })
    }

    @Test
    fun aPlayerWhoSkippedTheTutorialSeesItFirst() = runTest(dispatcher) {
        val destination = destination(tokens(signedIn = true, tutorial = false)) { respond(me, HttpStatusCode.OK, jsonHeaders) }
        assertEquals(SplashDestination.Tutorial, destination)
    }
}
