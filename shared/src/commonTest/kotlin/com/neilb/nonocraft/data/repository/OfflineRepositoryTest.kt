package com.neilb.nonocraft.data.repository

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.FixedProMonetization
import com.neilb.nonocraft.data.local.OfflineStore
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.remote.createHttpClient
import com.neilb.nonocraft.data.remote.createJson
import com.neilb.nonocraft.data.remote.service.OfflineApiService
import com.neilb.nonocraft.domain.model.OfflineResult
import com.neilb.nonocraft.domain.model.Puzzle
import com.neilb.nonocraft.domain.use_case.offline.DownloadPuzzle
import com.neilb.nonocraft.domain.use_case.offline.OfflineAllowance
import com.neilb.nonocraft.presentation.library.FakePuzzleRepository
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class OfflineRepositoryTest {
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val requests = mutableListOf<HttpRequestData>()
    private val settings = MapSettings()

    private fun repo(handler: suspend MockRequestHandleScope.(HttpRequestData) -> io.ktor.client.request.HttpResponseData): OfflineRepositoryImpl {
        val tokens = TokenManager(MapSettings()).apply { accessToken = "t" }
        val engine = MockEngine { req -> requests += req; handler(req) }
        return OfflineRepositoryImpl(OfflineApiService(createHttpClient(engine, createJson(), tokens)), OfflineStore(settings), TimeProvider { 1_000L })
    }

    private fun result(i: Int) = OfflineResult("id-$i", "p$i", "classic", "won", 60, 0, "2026-12-19", playedAtMillis = i.toLong())

    private fun sent(req: HttpRequestData) =
        Json.parseToJsonElement((req.body as TextContent).text).jsonObject["results"]!!.jsonArray

    private fun puzzle(id: String) = Puzzle(
        id = id, title = id, description = null, userId = "u", username = "maker", size = 5,
        paletteHex = listOf("#FFFFFF", "#000000"), grid = List(5) { r -> List(5) { if (r == 0) 1 else 0 } },
        type = "community", difficulty = null, isPublic = true, likeCount = 1, commentCount = 0, playCount = 0,
        isLiked = false, isCompleted = false, createdAt = null, dailyDate = null,
    )

    @Test
    fun syncSendsInPlayOrderAndDropsAppliedAndRejectedResults() = runTest {
        val r = repo { req ->
            val items = sent(req).map { it.jsonObject["clientSessionId"]!!.jsonPrimitive.content }
            val answers = items.joinToString(",") { id ->
                when (id) {
                    "id-2" -> """{"clientSessionId":"$id","status":"rejected","code":"LEVEL_LOCKED"}"""
                    else -> """{"clientSessionId":"$id","status":"applied","rating":3,"starsEarned":4}"""
                }
            }
            respond("""{"success":true,"data":{"results":[$answers]}}""", HttpStatusCode.OK, json)
        }
        r.enqueue(result(3)); r.enqueue(result(1)); r.enqueue(result(2))
        val summary = r.sync()
        assertIs<Resource.Success<*>>(summary)
        assertEquals(2, summary.data!!.applied)
        assertEquals(1, summary.data!!.rejected)
        assertEquals(8, summary.data!!.starsEarned)
        assertEquals(listOf("id-1", "id-2", "id-3"), sent(requests.single()).map { it.jsonObject["clientSessionId"]!!.jsonPrimitive.content })
        assertEquals(1L, sent(requests.single())[0].jsonObject["playedAt"]!!.jsonPrimitive.content.toLong())
        assertTrue(r.pendingResults.value.isEmpty())
    }

    @Test
    fun aFailedSyncKeepsTheQueueAcrossARestart() = runTest {
        val r = repo { respond("""{"success":false,"code":"INTERNAL"}""", HttpStatusCode.InternalServerError, json) }
        r.enqueue(result(1))
        assertIs<Resource.Error<*>>(r.sync())
        assertEquals(1, r.pendingResults.value.size)
        // A new store over the same settings (app restart) still has it.
        assertEquals(listOf("id-1"), OfflineStore(settings).queue.value.map { it.clientSessionId })
    }

    @Test
    fun bigQueuesGoInBatchesOf50() = runTest {
        val r = repo { req ->
            val answers = sent(req).joinToString(",") { """{"status":"duplicate"}""" }
            respond("""{"success":true,"data":{"results":[$answers]}}""", HttpStatusCode.OK, json)
        }
        repeat(120) { r.enqueue(result(it)) }
        r.sync()
        assertEquals(listOf(50, 50, 20), requests.map { sent(it).size })
        assertTrue(r.pendingResults.value.isEmpty())
    }

    @Test
    fun autoLevelsAreReplacedOnRefreshButManualDownloadsStay() = runTest {
        var bundle = listOf("level-002", "level-003")
        val r = repo { req ->
            val levels = bundle.joinToString(",") { id ->
                """{"id":"$id","title":"$id","size":5,"paletteHex":"[\"#FFFFFF\",\"#000000\"]","type":"level","grid":{"cells":[[1,0,0,0,0],[0,0,0,0,0],[0,0,0,0,0],[0,0,0,0,0],[0,0,0,0,0]]}}"""
            }
            assertEquals("50", req.url.parameters["count"])
            respond("""{"success":true,"data":{"levels":[$levels],"count":${bundle.size},"max":50}}""", HttpStatusCode.OK, json)
        }
        r.saveManual(puzzle("level-003"))
        assertEquals(2, r.refreshAutoLevels(50).data)
        assertEquals(setOf("level-002" to true, "level-003" to false), r.downloads.value.map { it.puzzle.id to it.isAuto }.toSet())

        bundle = listOf("level-003", "level-004")
        r.refreshAutoLevels(50)
        assertEquals(setOf("level-003" to false, "level-004" to true), r.downloads.value.map { it.puzzle.id to it.isAuto }.toSet())
        assertEquals(5, r.get("level-004")!!.puzzle.grid.size)

        r.clearAuto()
        assertEquals(listOf("level-003"), r.downloads.value.map { it.puzzle.id })
        // The store survives a restart with its grids.
        assertEquals(listOf("level-003"), OfflineStore(settings).downloads.value.map { it.puzzle.id })
        assertEquals(1, OfflineStore(settings).downloads.value.single().puzzle.grid[0][0])
    }

    @Test
    fun downloadsAreProOnlyUpToTwoHundred() = runTest {
        val r = repo { error("unused") }
        val puzzles = FakePuzzleRepository { error("unused") }.apply { byId = { Resource.Success(puzzle(it)) } }
        val free = DownloadPuzzle(r, puzzles, OfflineAllowance(FixedProMonetization(pro = false)))
        assertEquals(ErrorCode.PREMIUM_REQUIRED, free("new").error?.code)

        val pro = DownloadPuzzle(r, puzzles, OfflineAllowance(FixedProMonetization(pro = true)))
        repeat(200) { r.saveManual(puzzle("p$it")) }
        assertEquals(ErrorCode.DOWNLOAD_LIMIT, pro("new").error?.code)
        // Downloading one already kept again is a refresh, not a new download.
        assertIs<Resource.Success<*>>(pro("p3"))
        assertEquals(200, r.downloads.value.size)
    }
}
