package com.neilb.nonocraft

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.TokenManager
import com.neilb.nonocraft.data.remote.createHttpClient
import com.neilb.nonocraft.data.remote.createJson
import com.neilb.nonocraft.data.remote.service.AuthApiService
import com.neilb.nonocraft.data.remote.service.DailyApiService
import com.neilb.nonocraft.data.remote.service.FeedApiService
import com.neilb.nonocraft.data.remote.service.PuzzleApiService
import com.neilb.nonocraft.data.remote.service.RankingApiService
import com.neilb.nonocraft.data.remote.service.UserApiService
import com.neilb.nonocraft.data.repository.AuthRepositoryImpl
import com.neilb.nonocraft.data.repository.DailyRepositoryImpl
import com.neilb.nonocraft.data.repository.FeedRepositoryImpl
import com.neilb.nonocraft.data.repository.PuzzleRepositoryImpl
import com.neilb.nonocraft.data.repository.RankingRepositoryImpl
import com.neilb.nonocraft.data.repository.UserRepositoryImpl
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.remote.service.EconomyApiService
import com.neilb.nonocraft.data.repository.EconomyRepositoryImpl
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.domain.model.AdRewardStatus
import com.neilb.nonocraft.domain.model.GameMode
import kotlinx.coroutines.delay
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Exercises the real repositories against the API in Constants.API_URL.
 * Skipped unless NONOCRAFT_API_TESTS=1, because it creates a throwaway account.
 */
class StagingApiIntegrationTest {

    private val enabled = System.getenv("NONOCRAFT_API_TESTS") == "1"

    private val tokenManager = TokenManager(MapSettings())
    private val client = createHttpClient(OkHttp.create(), createJson(), tokenManager)
    private val auth = AuthRepositoryImpl(AuthApiService(client), tokenManager)
    private val users = UserRepositoryImpl(UserApiService(client))
    private val puzzles = PuzzleRepositoryImpl(PuzzleApiService(client))
    private val feed = FeedRepositoryImpl(FeedApiService(client))
    private val daily = DailyRepositoryImpl(DailyApiService(client), TimeProvider.System)
    private val ranking = RankingRepositoryImpl(RankingApiService(client))
    private val economy = EconomyRepositoryImpl(EconomyApiService(client), TimeProvider.System)
    private val campaign = com.neilb.nonocraft.data.repository.CampaignRepositoryImpl(com.neilb.nonocraft.data.remote.service.CampaignApiService(client))

    private fun <T> Resource<T>.describe(): String =
        if (this is Resource.Success) "Success" else "Error(${error})"

    @Test
    fun authenticatedFlow() = runBlocking {
        if (!enabled) return@runBlocking
        val name = "kmpit${Random.nextInt(100_000, 999_999)}"
        val results = linkedMapOf<String, Resource<*>>()

        val registered = auth.register("$name@example.com", name, "password123")
        assertIs<Resource.Success<*>>(registered, registered.describe())
        assertTrue(tokenManager.isLoggedIn)

        val wrongPassword = auth.login("$name@example.com", "wrong-password")
        assertIs<Resource.Error<*>>(wrongPassword)
        assertTrue(
            wrongPassword.error.code in setOf(ErrorCode.INVALID_CREDENTIALS, ErrorCode.UNAUTHORIZED),
            "bad login code: ${wrongPassword.error}",
        )

        results["login"] = auth.login("$name@example.com", "password123")
        val me = users.getMyProfile()
        results["users/me"] = me
        assertEquals(name, me.data?.username, me.describe())

        results["refresh"] = auth.refreshToken()
        results["updateProfile"] = users.updateProfile(username = null, bio = "integration test")
        results["puzzles"] = puzzles.getPuzzles(limit = 5, offset = 0, type = null, difficulty = null)
        results["puzzles(level)"] = puzzles.getPuzzles(limit = 5, offset = 0, type = "level", difficulty = null)
        // A new account starts on level 1 of the whole campaign (D§8).
        val progress = campaign.refresh()
        results["levels/progress"] = progress
        assertEquals(1, progress.data?.currentLevel, progress.describe())
        assertEquals(150, progress.data?.totalLevels, progress.describe())
        val level = puzzles.getPuzzleById("level-001")
        results["puzzle level-001"] = level
        assertTrue(level.data?.grid?.isNotEmpty() == true && level.data?.paletteHex?.isNotEmpty() == true, "level grid/palette")
        results["play"] = puzzles.playPuzzle("level-001")
        results["complete"] = puzzles.completePuzzle("level-001")
        results["like"] = puzzles.likePuzzle("level-001")
        results["comments"] = puzzles.getComments("level-001")
        results["feed/latest"] = feed.getLatest(5, 0)
        results["feed/most-liked"] = feed.getMostLiked(5, 0)
        val today = daily.getToday()
        results["daily/today"] = today
        assertTrue(today.data?.grid?.isNotEmpty() == true, "daily grid")
        val days = daily.getRecentDays(7)
        results["daily/days"] = days
        assertEquals(today.data?.id, days.data?.firstOrNull { it.isToday }?.puzzleId, days.describe())
        // A fresh account isn't Pro: the archive is closed (D§7).
        val past = days.data?.firstOrNull { !it.isToday }
        if (past != null) {
            val archive = daily.getByDate(past.date)
            assertEquals(ErrorCode.PREMIUM_REQUIRED, archive.error?.code, archive.describe())
        }
        results["ranking"] = ranking.getRanking(5, 0)
        results["ranking/my-rank"] = ranking.getMyRank()
        // Economy (DECISIONS.md §1, §2): wallet, sessions, hints, revive, fail, completion.
        val wallet = economy.refreshWallet()
        results["economy/wallet"] = wallet
        assertEquals(5, wallet.data?.crystalCap, wallet.describe())
        val classic = economy.startSession("level-001", GameMode.CLASSIC)
        results["play classic"] = classic
        assertEquals(3, classic.data?.heartsTotal, classic.describe())
        val sessionId = classic.data!!.id
        val hint = economy.hint(sessionId, List(5) { List(5) { 0 } })
        results["hint"] = hint
        val reviveWithoutAd = economy.revive(sessionId, adRef = null)
        assertEquals(ErrorCode.AD_REQUIRED, (reviveWithoutAd as? Resource.Error)?.error?.code, reviveWithoutAd.describe())
        // Rewarded ads (D§11): staging has no SSV for Google's demo units, so its claim fallback grants once per ref.
        val crystalAd = economy.claimAd("contract-crystal-${sessionId.take(8)}", AdRewardKind.CRYSTAL)
        results["economy/ads/claim crystal"] = crystalAd
        assertEquals(AdRewardStatus.AT_CAP, crystalAd.data?.status, crystalAd.describe())
        val reviveRef = "contract-revive-${sessionId.take(8)}"
        val reviveAd = economy.claimAd(reviveRef, AdRewardKind.REVIVE)
        results["economy/ads/claim revive"] = reviveAd
        assertEquals(AdRewardStatus.GRANTED, reviveAd.data?.status, reviveAd.describe())
        val revived = economy.revive(sessionId, adRef = reviveRef)
        results["revive with ad"] = revived
        assertEquals(4, revived.data?.heartsTotal, revived.describe())
        val crystalsBefore = economy.wallet.value!!.crystals
        val failResult = economy.fail(sessionId, 20, 3)
        results["fail"] = failResult
        assertEquals(1, failResult.data?.crystalsLost, failResult.describe())
        assertEquals(crystalsBefore - 1, economy.wallet.value?.crystals)
        assertTrue(economy.wallet.value?.nextCrystalAtMillis != null, "refill timer running")
        val hardcore = economy.startSession("level-001", GameMode.HARDCORE)
        results["play hardcore"] = hardcore
        assertEquals(0, hardcore.data?.heartsTotal)
        val noHint = economy.hint(hardcore.data!!.id, emptyList())
        assertEquals(ErrorCode.HINTS_NOT_ALLOWED, (noHint as? Resource.Error)?.error?.code, noHint.describe())
        val tooFast = economy.complete(hardcore.data!!.id, 0, 0)
        assertEquals(ErrorCode.INVALID_RESULT, (tooFast as? Resource.Error)?.error?.code, tooFast.describe())
        delay(4_000)
        val won = economy.complete(hardcore.data!!.id, 4, 0)
        results["complete session"] = won
        assertEquals(3, won.data?.rating, won.describe())
        val again = economy.startSession("level-001", GameMode.CLASSIC)
        results["abandon"] = economy.abandon(again.data!!.id)

        // Publishing (D§4): a frame has one solution, a 2×2 checker two.
        val frame = List(5) { r -> List(5) { c -> if (r == 0 || r == 4 || c == 0 || c == 4) 1 else 0 } }
        val draft = com.neilb.nonocraft.domain.model.CraftDraft(
            id = "local", title = "IT frame", description = "integration test", size = 5,
            palette = listOf("#FFFFFF", "#000000"), cells = frame, updatedAt = 0,
        )
        val publish = com.neilb.nonocraft.domain.use_case.puzzle.PublishPuzzle(puzzles)
        val published = publish(draft)
        results["publish"] = published
        assertIs<Resource.Success<*>>(published, published.describe())
        val readBack = puzzles.getPuzzleById(published.data!!)
        results["published puzzle"] = readBack
        assertEquals(frame, readBack.data?.grid, readBack.describe())
        val checker = List(5) { r -> List(5) { c -> if (r < 2 && c < 2 && (r + c) % 2 == 0) 1 else 0 } }
        val refused = publish(draft.copy(cells = checker))
        assertEquals(ErrorCode.PUZZLE_NOT_UNIQUE, (refused as? Resource.Error)?.error?.code, refused.describe())
        results["delete puzzle"] = puzzles.deletePuzzle(published.data!!)

        results["deleteAccount"] = users.deleteAccount()

        results.forEach { (call, result) -> println("${call.padEnd(18)} ${result.describe()}") }
        val failed = results.filterValues { it !is Resource.Success }.keys
        assertTrue(failed.isEmpty(), "Failed calls: $failed")
    }
}
