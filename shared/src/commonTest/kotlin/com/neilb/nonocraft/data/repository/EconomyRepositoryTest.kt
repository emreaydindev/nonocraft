package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.mapper.toHintBoard
import com.neilb.nonocraft.data.remote.createHttpClient
import com.neilb.nonocraft.data.remote.createJson
import com.neilb.nonocraft.data.remote.service.EconomyApiService
import com.neilb.nonocraft.domain.model.GameMode
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Instant

class EconomyRepositoryTest {
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val now = Instant.parse("2026-11-18T10:00:00Z").toEpochMilliseconds()
    private val time = object : TimeProvider {
        override fun nowMillis() = now
        override fun localDate() = "2026-11-18"
    }
    private val requests = mutableListOf<HttpRequestData>()

    private fun repo(handler: suspend MockRequestHandleScope.(HttpRequestData) -> io.ktor.client.request.HttpResponseData): EconomyRepositoryImpl {
        val tokens = TokenManager(MapSettings()).apply { accessToken = "t" }
        val engine = MockEngine { req -> requests += req; handler(req) }
        return EconomyRepositoryImpl(EconomyApiService(createHttpClient(engine, createJson(), tokens)), time)
    }

    private fun body(req: HttpRequestData) = (req.body as TextContent).text

    @Test
    fun walletMapsAndShiftsServerTimeToTheDeviceClock() = runTest {
        // The server clock is 60 s behind the device: the next crystal moves 60 s later on the device.
        val r = repo {
            respond(
                """{"success":true,"data":{"crystals":3,"crystalCap":5,"unlimitedCrystals":false,
                "nextCrystalAt":"2026-11-18T10:10:00.000Z","crystalRefillSeconds":1800,"hints":4,"unlimitedHints":false,
                "streakFreezes":1,"streakFreezeCap":2,"isPro":false,"rewardedAds":{"remainingToday":10,"dailyCap":10},
                "serverTime":"2026-11-18T09:59:00.000Z"}}""", HttpStatusCode.OK, json
            )
        }
        val result = r.refreshWallet()
        assertIs<Resource.Success<*>>(result)
        val w = r.wallet.value!!
        assertEquals(3, w.crystals)
        assertEquals(4, w.hints)
        assertEquals(1, w.streakFreezes)
        assertEquals(Instant.parse("2026-11-18T10:11:00Z").toEpochMilliseconds(), w.nextCrystalAtMillis)
        assertEquals(11 * 60L, w.secondsUntilNextCrystal(now))
        assertEquals("localDate=2026-11-18", requests.single().url.encodedQuery)
    }

    @Test
    fun aLostResultIsSentOnceMoreAndARefusedOneIsNot() = runTest {
        var calls = 0
        val lost = repo {
            if (++calls == 1) throw kotlinx.io.IOException("dropped")
            respond("{\"success\":true,\"data\":{\"sessionId\":\"s1\",\"rating\":3,\"starsAwarded\":4,\"totalStars\":9,\"bestRating\":3,\"isNewBest\":true,\"replayed\":true}}", HttpStatusCode.OK, json)
        }
        assertIs<Resource.Success<*>>(lost.complete("s1", 60, 0))
        assertEquals(2, calls)

        calls = 0
        val refused = repo { calls++; respond("{\"success\":false,\"code\":\"INVALID_RESULT\"}", HttpStatusCode.UnprocessableEntity, json) }
        assertEquals(ErrorCode.INVALID_RESULT, refused.complete("s1", 1, 0).error?.code)
        assertEquals(1, calls)
    }

    @Test
    fun offlineLaunchShowsTheLastWallet() = runTest {
        val cache = com.neilb.nonocraft.data.local.SessionCache(MapSettings())
        cache.wallet = com.neilb.nonocraft.domain.model.Wallet(crystals = 2, hints = 4)
        val tokens = TokenManager(MapSettings()).apply { accessToken = "t" }
        val engine = MockEngine { throw kotlinx.io.IOException("offline") }
        val r = EconomyRepositoryImpl(EconomyApiService(createHttpClient(engine, createJson(), tokens)), time, cache)
        r.refreshWallet()
        assertEquals(4, r.wallet.value?.hints)
        r.clear()
        assertNull(cache.wallet)
    }

    @Test
    fun startSessionSendsModeAndPublishesTheWallet() = runTest {
        val r = repo {
            respond(
                """{"success":true,"data":{"sessionId":"s1","mode":"hardcore","hearts":0,"heartsTotal":0,"revivesAllowed":0,
                "reviveNeedsAd":false,"hintsAllowed":false,"isPro":false,"wallet":{"crystals":5,"hints":3}}}""",
                HttpStatusCode.Created, json
            )
        }
        val s = (r.startSession("p1", GameMode.HARDCORE) as Resource.Success).data!!
        assertEquals(GameMode.HARDCORE, s.mode)
        assertEquals(0, s.heartsTotal)
        assertEquals(false, s.canRevive)
        assertEquals("/puzzles/p1/play", requests.single().url.encodedPath)
        assertEquals("""{"mode":"hardcore","localDate":"2026-11-18"}""", body(requests.single()))
        assertEquals(5, r.wallet.value?.crystals)
    }

    @Test
    fun noCrystalsComesBackAsItsCode() = runTest {
        val r = repo { respond("""{"success":false,"error":"No crystals","code":"NO_CRYSTALS"}""", HttpStatusCode.Forbidden, json) }
        val result = r.startSession("p1", GameMode.CLASSIC)
        assertIs<Resource.Error<*>>(result)
        assertEquals(ErrorCode.NO_CRYSTALS, result.error.code)
        assertNull(r.wallet.value)
    }

    @Test
    fun hintSendsTheBoardInServerEncodingAndUpdatesTheWallet() = runTest {
        var call = 0
        val r = repo {
            if (call++ == 0) respond("""{"success":true,"data":{"crystals":5,"hints":2}}""", HttpStatusCode.OK, json)
            else respond("""{"success":true,"data":{"row":0,"col":1,"value":1,"hintsLeft":1,"unlimitedHints":false,"hintsUsed":1}}""", HttpStatusCode.OK, json)
        }
        r.refreshWallet()
        val h = (r.hint("s1", listOf(listOf(0, -1, 2))) as Resource.Success).data!!
        assertEquals(1, h.col)
        assertEquals("""{"cells":[[-1,0,2]]}""", body(requests.last()))
        assertEquals(1, r.wallet.value?.hints)
    }

    @Test
    fun completionAndFailMap() = runTest {
        val r = repo { req ->
            if (req.url.encodedPath.endsWith("complete"))
                respond("""{"success":true,"data":{"rating":2,"bestRating":3,"isNewBest":false,"starsEarned":0,"totalStars":40,"daily":{"streakCount":4}}}""", HttpStatusCode.OK, json)
            else respond("""{"success":true,"data":{"crystalsLost":1,"wallet":{"crystals":4,"hints":3,"nextCrystalAt":"2026-11-18T10:30:00Z","serverTime":"2026-11-18T10:00:00Z"}}}""", HttpStatusCode.OK, json)
        }
        val done = (r.complete("s1", 90, 1) as Resource.Success).data!!
        assertEquals(2, done.rating)
        assertEquals(4, done.streakCount)
        assertEquals("""{"timeSeconds":90,"mistakes":1}""", body(requests.last()))
        val failed = (r.fail("s2", 30, 3) as Resource.Success).data!!
        assertEquals(1, failed.crystalsLost)
        assertEquals(4, r.wallet.value?.crystals)
        assertEquals(30 * 60L, r.wallet.value?.secondsUntilNextCrystal(now))
    }

    @Test
    fun boardEncoding() {
        assertEquals(listOf(listOf(-1, 0, 3)), listOf(listOf(0, -1, 3)).toHintBoard())
    }
}
