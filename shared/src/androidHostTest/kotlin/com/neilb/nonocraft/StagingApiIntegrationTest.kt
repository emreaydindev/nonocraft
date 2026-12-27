package com.neilb.nonocraft

import com.neilb.nonocraft.domain.model.GuestOutcome
import com.neilb.nonocraft.data.local.DeviceSecretStore
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.LocalDates
import com.neilb.nonocraft.domain.model.DailyAccess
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
import com.neilb.nonocraft.domain.model.FeedKind
import com.neilb.nonocraft.domain.model.FeedRange
import com.neilb.nonocraft.data.repository.PuzzleRepositoryImpl
import com.neilb.nonocraft.data.repository.RankingRepositoryImpl
import com.neilb.nonocraft.data.repository.UserRepositoryImpl
import com.neilb.nonocraft.common.TimeProvider
import com.neilb.nonocraft.data.remote.service.EconomyApiService
import com.neilb.nonocraft.data.repository.EconomyRepositoryImpl
import com.neilb.nonocraft.domain.model.AdRewardKind
import com.neilb.nonocraft.domain.model.AiFeature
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
    private val auth = AuthRepositoryImpl(AuthApiService(client), tokenManager, DeviceSecretStore(MapSettings()))
    private val users = UserRepositoryImpl(UserApiService(client))
    private val puzzles = PuzzleRepositoryImpl(PuzzleApiService(client))
    private val feed = FeedRepositoryImpl(FeedApiService(client))
    private val social = com.neilb.nonocraft.data.repository.SocialRepositoryImpl(com.neilb.nonocraft.data.remote.service.SocialApiService(client))
    private val daily = DailyRepositoryImpl(DailyApiService(client), TimeProvider.System)
    private val ranking = RankingRepositoryImpl(RankingApiService(client))
    private val economy = EconomyRepositoryImpl(EconomyApiService(client), TimeProvider.System)
    private val playlists = com.neilb.nonocraft.data.repository.PlaylistRepositoryImpl(com.neilb.nonocraft.data.remote.service.PlaylistApiService(client))
    private val campaign = com.neilb.nonocraft.data.repository.CampaignRepositoryImpl(com.neilb.nonocraft.data.remote.service.CampaignApiService(client))
    private val library = com.neilb.nonocraft.data.repository.LibraryRepositoryImpl(com.neilb.nonocraft.data.remote.service.LibraryApiService(client))
    private val profiles = com.neilb.nonocraft.data.repository.ProfileRepositoryImpl(
        com.neilb.nonocraft.data.remote.service.ProfileApiService(client), PuzzleApiService(client),
    )

    private val notifications = com.neilb.nonocraft.data.repository.NotificationRepositoryImpl(
        com.neilb.nonocraft.data.remote.service.NotificationApiService(client),
    )

    private fun <T> Resource<T>.describe(): String =
        if (this is Resource.Success) "Success" else "Error(${error})"

    /**
     * The reset request reaches the code check. A wrong code must answer INVALID_CODE; VALIDATION means
     * the request itself is incomplete and no code would ever work.
     */
    @Test
    fun resetPasswordRequest() = runBlocking {
        if (!enabled) return@runBlocking
        val reset = auth.resetPassword("nobody@example.com", "000000", "Password456")
        assertEquals(ErrorCode.INVALID_CODE, (reset as? Resource.Error)?.error?.code, reset.describe())
    }

    /** D§12: a silent guest plays on the server, signing up keeps the same account, logging in merges it. */
    @Test
    fun guestAccounts() = runBlocking {
        if (!enabled) return@runBlocking
        fun device(): Triple<TokenManager, AuthRepositoryImpl, Pair<PuzzleRepositoryImpl, com.neilb.nonocraft.data.repository.CampaignRepositoryImpl>> {
            val tokens = TokenManager(MapSettings())
            val http = createHttpClient(OkHttp.create(), createJson(), tokens)
            val repo = AuthRepositoryImpl(AuthApiService(http), tokens, DeviceSecretStore(MapSettings()))
            return Triple(tokens, repo, PuzzleRepositoryImpl(PuzzleApiService(http)) to
                com.neilb.nonocraft.data.repository.CampaignRepositoryImpl(com.neilb.nonocraft.data.remote.service.CampaignApiService(http)))
        }

        // Upgrade in place: same user id after sign-up, progress kept.
        val (tokensA, authA, apisA) = device()
        val guestA = authA.signInAsGuest()
        assertIs<Resource.Success<*>>(guestA, guestA.describe())
        assertTrue(tokensA.isAnonymous && tokensA.isLoggedIn && !tokensA.isRegistered)
        assertEquals(guestA.data?.user?.id, authA.signInAsGuest().data?.user?.id, "same device secret, same guest")
        apisA.first.playPuzzle("level-001")
        apisA.first.completePuzzle("level-001")
        val nameA = "kmpga${Random.nextInt(100_000, 999_999)}"
        val upgraded = authA.register("$nameA@example.com", nameA, "password123")
        assertIs<Resource.Success<*>>(upgraded, upgraded.describe())
        assertEquals(guestA.data?.user?.id, upgraded.data?.user?.id)
        assertEquals(GuestOutcome.UPGRADED, upgraded.data?.guestOutcome)
        assertTrue(tokensA.isRegistered)
        assertEquals(2, apisA.second.refresh().data?.currentLevel)

        // Merge: a second guest solves level 1, then logs into a fresh account that has nothing.
        val (_, authB, apisB) = device()
        val nameB = "kmpgb${Random.nextInt(100_000, 999_999)}"
        assertIs<Resource.Success<*>>(authB.register("$nameB@example.com", nameB, "password123"))
        val (tokensC, authC, apisC) = device()
        assertIs<Resource.Success<*>>(authC.signInAsGuest())
        apisC.first.playPuzzle("level-001")
        apisC.first.completePuzzle("level-001")
        val merged = authC.login(nameB, "password123")
        assertIs<Resource.Success<*>>(merged, merged.describe())
        assertEquals(GuestOutcome.MERGED, merged.data?.guestOutcome)
        assertTrue(tokensC.isRegistered)
        assertEquals(2, apisC.second.refresh().data?.currentLevel, "guest's level 1 moved into the account")
        assertEquals(2, apisB.second.refresh().data?.currentLevel)
    }

    /** Offline play (D§6): a downloaded level won offline syncs once; the level bundle is Pro only. */
    /** S21: `/config` decodes on both platforms, needs no token, and has the web's legal links. */
    @Test
    fun remoteConfig() = runBlocking {
        if (!enabled) return@runBlocking
        val settings = MapSettings()
        val json = createJson()
        val http = createHttpClient(OkHttp.create(), json, TokenManager(MapSettings()))
        val service = com.neilb.nonocraft.data.remote.service.ConfigApiService(http)
        val raw = service.getConfig()
        assertTrue(raw.success)
        val dto = assertNotNull(raw.data)
        assertEquals("https://nonocraft.emreaydin.dev/privacy", dto.legal?.privacy)
        for (platform in com.neilb.nonocraft.domain.platform.AppPlatform.entries) {
            val info = object : com.neilb.nonocraft.domain.platform.AppInfo {
                override val platform = platform
                override val version = "1.0.0"
                override val languageCode = "en"
            }
            val repo = com.neilb.nonocraft.data.repository.ConfigRepositoryImpl(service, settings, info, json)
            val result = repo.refresh()
            assertIs<Resource.Success<*>>(result, result.describe())
            val cfg = result.data!!
            assertTrue(com.neilb.nonocraft.domain.model.AppVersion.compare(cfg.latestVersion, cfg.minVersion) >= 0)
            // A second repository starts from the cache (offline launch).
            val cached = com.neilb.nonocraft.data.repository.ConfigRepositoryImpl(service, settings, info, json).config.value
            assertEquals(cfg.copy(maintenance = false), cached)
        }
    }

    @Test
    fun aiQuotaAndTools() = runBlocking {
        if (!enabled) return@runBlocking
        val tokens = TokenManager(MapSettings())
        val json = createJson()
        val http = createHttpClient(OkHttp.create(), json, tokens)
        val guest = AuthRepositoryImpl(AuthApiService(http), tokens, DeviceSecretStore(MapSettings())).signInAsGuest()
        assertIs<Resource.Success<*>>(guest, guest.describe())
        val ai = com.neilb.nonocraft.data.repository.AiRepositoryImpl(com.neilb.nonocraft.data.remote.service.AiApiService(http), json)

        val quota = ai.quota()
        assertIs<Resource.Success<*>>(quota, quota.describe())
        val q = quota.data!!
        assertTrue(q.enabled)
        assertEquals(3, q.features[AiFeature.Generate]?.limit)
        assertEquals(1, q.features[AiFeature.Photo]?.limit)
        assertEquals(true, q.features[AiFeature.Colorize]?.isProOnly)
        assertEquals(1, q.features[AiFeature.Hint]?.remaining)

        // Two diagonal pairs have two answers: the hint changes cells and uses the one free hint.
        val ambiguous = List(6) { r -> List(6) { c -> if ((r == 0 && c == 0) || (r == 1 && c == 1)) 1 else 0 } }
        val hint = ai.hint(ambiguous)
        assertIs<Resource.Success<*>>(hint, hint.describe())
        assertTrue(hint.data!!.changes.isNotEmpty())
        assertEquals(ErrorCode.DAILY_LIMIT_REACHED, ai.hint(ambiguous).error?.code)

        assertEquals(ErrorCode.PREMIUM_REQUIRED, ai.colorize(ambiguous, 3, null).error?.code)

        // A dark disc on white, 60×60 RGB.
        val side = 60
        val pixels = ByteArray(side * side * 3) { i ->
            val p = i / 3; val x = p % side - side / 2; val y = p / side - side / 2
            (if (x * x + y * y < 20 * 20) 20 else 235).toByte()
        }
        val photo = ai.photo(java.util.Base64.getEncoder().encodeToString(pixels), side, side, 10, 2)
        assertIs<Resource.Success<*>>(photo, photo.describe())
        assertEquals(10, photo.data!!.cells.size)
        assertEquals(0, ai.quota().data?.features?.get(AiFeature.Photo)?.remaining)
    }

    /** Push token (S21 continued): register twice (re-register keeps the hour), then unregister, as a guest. */
    @Test
    fun pushTokens() = runBlocking {
        if (!enabled) return@runBlocking
        val tokens = TokenManager(MapSettings())
        val http = createHttpClient(OkHttp.create(), createJson(), tokens)
        val guest = AuthRepositoryImpl(AuthApiService(http), tokens, DeviceSecretStore(MapSettings())).signInAsGuest()
        assertIs<Resource.Success<*>>(guest, guest.describe())
        val repo = com.neilb.nonocraft.data.repository.NotificationRepositoryImpl(com.neilb.nonocraft.data.remote.service.NotificationApiService(http))
        val fakeToken = "contract-test-token-" + System.currentTimeMillis()
        val reg = repo.registerPushToken(fakeToken, "android", 180)
        assertIs<Resource.Success<*>>(reg, reg.describe())
        val again = repo.registerPushToken(fakeToken, "android", 180)
        assertIs<Resource.Success<*>>(again, again.describe())
        val unreg = repo.unregisterPushToken(fakeToken)
        assertIs<Resource.Success<*>>(unreg, unreg.describe())
    }

    @Test
    fun offlineResults() = runBlocking {
        if (!enabled) return@runBlocking
        val tokens = TokenManager(MapSettings())
        val http = createHttpClient(OkHttp.create(), createJson(), tokens)
        val guest = AuthRepositoryImpl(AuthApiService(http), tokens, DeviceSecretStore(MapSettings())).signInAsGuest()
        assertIs<Resource.Success<*>>(guest, guest.describe())
        val levels = com.neilb.nonocraft.data.repository.CampaignRepositoryImpl(com.neilb.nonocraft.data.remote.service.CampaignApiService(http))
        val offline = com.neilb.nonocraft.data.repository.OfflineRepositoryImpl(
            com.neilb.nonocraft.data.remote.service.OfflineApiService(http), com.neilb.nonocraft.data.local.OfflineStore(MapSettings()), TimeProvider.System,
        )

        val bundle = offline.refreshAutoLevels(50)
        assertEquals(ErrorCode.PREMIUM_REQUIRED, bundle.error?.code, bundle.describe())

        val level = PuzzleRepositoryImpl(PuzzleApiService(http)).getPuzzleById("level-001")
        assertIs<Resource.Success<*>>(level, level.describe())
        offline.saveManual(level.data!!)
        val result = com.neilb.nonocraft.domain.model.OfflineResult(
            clientSessionId = java.util.UUID.randomUUID().toString(), puzzleId = "level-001", mode = "classic", outcome = "won",
            timeSeconds = 60, mistakes = 0, localDate = TimeProvider.System.localDate(), playedAtMillis = System.currentTimeMillis() - 1000,
        )
        offline.enqueue(result)
        val first = offline.sync()
        assertIs<Resource.Success<*>>(first, first.describe())
        assertEquals(1, first.data!!.applied)
        assertTrue(first.data!!.starsEarned > 0, "a level win earns ranking stars")
        assertEquals(2, levels.refresh().data?.currentLevel)

        // The same result again (a retry after a lost answer) changes nothing.
        offline.enqueue(result)
        val again = offline.sync()
        assertEquals(1, again.data?.applied)
        assertEquals(0, again.data?.starsEarned)
        assertTrue(offline.pendingResults.value.isEmpty())
        assertEquals(2, levels.refresh().data?.currentLevel)
        // The chapter map's picture of that level (`GET /puzzles/levels/solved`).
        val art = levels.loadSolvedArt(1)
        assertIs<Resource.Success<*>>(art, art.describe())
        assertEquals(setOf(1), levels.solvedArt.value.keys)
        assertEquals(level.data!!.grid, levels.solvedArt.value.getValue(1).cells)
    }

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

        // E-mail verification (D§12): a new account can't publish or comment until the code sheet's
        // calls verify it. Staging returns the code for @example.com (EMAIL_STUB_CODES).
        val box = List(5) { r -> List(5) { c -> if (r == 0 || r == 4 || c == 0 || c == 4) 1 else 0 } }
        val unverified = com.neilb.nonocraft.domain.use_case.puzzle.PublishPuzzle(puzzles)(
            com.neilb.nonocraft.domain.model.CraftDraft(
                id = "local", title = "IT unverified", description = "", size = 5,
                palette = listOf("#FFFFFF", "#000000"), cells = box, updatedAt = 0,
            )
        )
        assertEquals(ErrorCode.EMAIL_NOT_VERIFIED, (unverified as? Resource.Error)?.error?.code, unverified.describe())
        assertEquals(false, users.getMyProfile().data?.emailVerified)
        val sent = AuthApiService(client).sendVerificationCode()
        val code = sent.data?.debugCode
        assertTrue(code != null && code.length == 6, "staging debugCode: $sent")
        val wrong = auth.verifyEmailCode(if (code == "000000") "111111" else "000000")
        assertEquals(ErrorCode.INVALID_CODE, (wrong as? Resource.Error)?.error?.code, wrong.describe())
        val verified = auth.verifyEmailCode(code!!)
        results["verify-email"] = verified
        assertEquals(true, verified.data, verified.describe())
        assertEquals(true, users.getMyProfile().data?.emailVerified)
        assertEquals(true, auth.sendVerificationCode().data?.alreadyVerified)
        results["puzzles"] = puzzles.getPuzzles(limit = 5, offset = 0, type = null, difficulty = null)
        results["puzzles(level)"] = puzzles.getPuzzles(limit = 5, offset = 0, type = "level", difficulty = null)
        // A new account starts on level 1 of the whole campaign (D§8).
        val progress = campaign.refresh()
        results["levels/progress"] = progress
        assertEquals(1, progress.data?.currentLevel, progress.describe())
        assertEquals(1500, progress.data?.totalLevels, progress.describe())
        val level = puzzles.getPuzzleById("level-001")
        results["puzzle level-001"] = level
        assertTrue(level.data?.grid?.isNotEmpty() == true && level.data?.paletteHex?.isNotEmpty() == true, "level grid/palette")
        results["play"] = puzzles.playPuzzle("level-001")
        results["complete"] = puzzles.completePuzzle("level-001")
        results["like"] = puzzles.likePuzzle("level-001")
        // Explore (D§10): community only, every tab and range, creator and caller state on items.
        val latest = feed.getFeed(FeedKind.LATEST, FeedRange.ALL, 5, 0)
        results["feed/latest"] = latest
        assertTrue(latest.data.orEmpty().all { it.type == "community" }, "feed is community-only")
        results["feed/latest week"] = feed.getFeed(FeedKind.LATEST, FeedRange.WEEK, 5, 0)
        results["feed/most-liked month"] = feed.getFeed(FeedKind.MOST_LIKED, FeedRange.MONTH, 5, 0)
        results["feed/featured"] = feed.getFeed(FeedKind.FEATURED, FeedRange.ALL, 5, 0)
        val post = latest.data?.firstOrNull { it.userId.isNotBlank() }
        if (post != null) {
            assertTrue(!post.username.isNullOrBlank(), "feed item has creatorUsername")
            assertTrue(post.grid.isNotEmpty(), "feed item has the grid")
            val liked = puzzles.likePuzzle(post.id)
            results["like feed post"] = liked
            assertEquals(true, liked.data?.isLiked, liked.describe())
            val follow = users.followUser(post.userId)
            results["follow creator"] = follow
            val following = feed.getFeed(FeedKind.FOLLOWING, FeedRange.ALL, 50, 0)
            results["feed/following"] = following
            val seen = following.data?.firstOrNull { it.id == post.id }
            assertEquals(true, seen?.isLiked, following.describe())
            assertEquals(true, seen?.isFollowing, following.describe())
            // Like toggles back; unfollow clears it.
            assertEquals(false, puzzles.likePuzzle(post.id).data?.isLiked)
            results["unfollow creator"] = users.unfollowUser(post.userId)
            val after = feed.getFeed(FeedKind.LATEST, FeedRange.ALL, 5, 0).data?.firstOrNull { it.id == post.id }
            assertEquals(false, after?.isLiked)
            assertEquals(false, after?.isFollowing)

            // Comments, report, block (D§12).
            val posted = social.createComment(post.id, "  kmp contract test  ")
            results["comment"] = posted
            val commentId = posted.data!!
            val comments = social.getComments(post.id, 30, 0)
            results["comments"] = comments
            val mine = comments.data?.firstOrNull { it.id == commentId }
            assertEquals("kmp contract test", mine?.text, comments.describe())
            assertEquals(name, mine?.username)
            assertEquals(true, mine?.isOwn)
            val commentLike = social.toggleCommentLike(commentId)
            assertEquals(true, commentLike.data?.isLiked, commentLike.describe())
            assertEquals(1, commentLike.data?.likeCount)
            val report = social.report(com.neilb.nonocraft.domain.model.ReportTarget.COMMENT, commentId, com.neilb.nonocraft.domain.model.ReportReason.SPAM)
            results["report comment"] = report
            assertIs<Resource.Success<*>>(report, report.describe())
            val again = social.report(com.neilb.nonocraft.domain.model.ReportTarget.COMMENT, commentId, com.neilb.nonocraft.domain.model.ReportReason.SPAM)
            assertEquals(ErrorCode.CONFLICT, again.error?.code, again.describe())
            results["delete comment"] = social.deleteComment(commentId, post.id)
            assertTrue(social.getComments(post.id, 30, 0).data.orEmpty().none { it.id == commentId }, "deleted comment gone")

            val block = social.setBlocked(post.userId, true)
            results["block creator"] = block
            assertIs<Resource.Success<*>>(block, block.describe())
            assertEquals(setOf(post.userId), social.blockedUserIds.value)
            val blocks = social.getBlockedUsers(50, 0)
            assertTrue(blocks.data.orEmpty().any { it.id == post.userId }, blocks.describe())
            val hidden = feed.getFeed(FeedKind.LATEST, FeedRange.ALL, 50, 0)
            assertTrue(hidden.data.orEmpty().none { it.userId == post.userId }, "blocked creator hidden from the feed")
            assertEquals(ErrorCode.USER_BLOCKED, users.followUser(post.userId).error?.code)
            results["unblock creator"] = social.setBlocked(post.userId, false)
            assertTrue(feed.getFeed(FeedKind.LATEST, FeedRange.ALL, 50, 0).data.orEmpty().any { it.id == post.id }, "back after unblock")
        }
        val today = daily.getToday()
        results["daily/today"] = today
        assertTrue(today.data?.grid?.isNotEmpty() == true, "daily grid")
        val days = daily.getRecentDays(7)
        results["daily/days"] = days
        assertEquals(today.data?.id, days.data?.firstOrNull { it.isToday }?.puzzleId, days.describe())
        // The calendar page: how far back it goes, and a month.
        val first = daily.getFirstDate()
        assertTrue(first.data != null && first.data!! <= today.data!!.dailyDate!!, first.describe())
        assertTrue(daily.getDays(first.data!!.take(8) + "01", first.data!!.take(8) + "28").data!!.any { it.date == first.data })
        // A fresh account isn't Pro: the last five days are open, older ones are the archive, none is early (D§7).
        val now = today.data!!.dailyDate!!
        assertTrue(daily.getByDate(LocalDates.plusDays(now, -DailyAccess.FREE_PAST_DAYS)).data != null)
        assertEquals(ErrorCode.PREMIUM_REQUIRED, daily.getByDate(LocalDates.plusDays(now, -DailyAccess.FREE_PAST_DAYS - 1)).error?.code)
        assertEquals(ErrorCode.DAILY_NOT_RELEASED, daily.getByDate("2027-07-15").error?.code)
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

        checkLeaderboards(results)

        val (frame, published) = checkPublishing(results)

        // Playlists: create, add, picker flag, feed-shaped puzzles, rename, remove, delete.
        val playlist = playlists.create("  IT list  ")
        results["create playlist"] = playlist
        assertEquals("IT list", playlist.data?.name, playlist.describe())
        val plId = playlist.data!!.id
        results["add to playlist"] = playlists.addPuzzle(plId, published.data!!)
        results["add again"] = playlists.addPuzzle(plId, published.data!!)
        val picker = playlists.getPlaylistsFor(published.data!!)
        results["playlists for puzzle"] = picker
        assertEquals(true, picker.data?.firstOrNull { it.id == plId }?.containsPuzzle, picker.describe())
        assertEquals(1, picker.data?.firstOrNull { it.id == plId }?.postCount, picker.describe())
        val inList = playlists.getPuzzles(plId, 20, 0)
        results["playlist puzzles"] = inList
        assertEquals(frame, inList.data?.singleOrNull()?.grid, inList.describe())
        val renamed = playlists.rename(plId, "IT renamed")
        results["rename playlist"] = renamed
        assertEquals("IT renamed", renamed.data?.name, renamed.describe())
        results["remove from playlist"] = playlists.removePuzzle(plId, published.data!!)
        assertEquals(0, playlists.getPuzzles(plId, 20, 0).data?.size)
        results["delete playlist"] = playlists.delete(plId)
        assertTrue(playlists.refresh().data.orEmpty().none { it.id == plId }, "playlist gone")

        // Library: liking the published puzzle puts it in Liked; it is in Shared with the creator's name.
        val meProfile = users.getMyProfile().data!!
        assertEquals(true, puzzles.likePuzzle(published.data!!).data?.isLiked)
        val likedPage = library.getPage(com.neilb.nonocraft.domain.model.LibraryList.LIKED, meProfile.id, 20, 0)
        results["library liked"] = likedPage
        assertEquals(published.data, likedPage.data?.puzzles?.firstOrNull()?.id, likedPage.describe())
        assertEquals(true, likedPage.data?.puzzles?.first()?.isLiked)
        val sharedPage = library.getPage(com.neilb.nonocraft.domain.model.LibraryList.SHARED, meProfile.id, 20, 0)
        results["library shared"] = sharedPage
        assertEquals(meProfile.username, sharedPage.data?.puzzles?.firstOrNull { it.id == published.data }?.username, sharedPage.describe())
        val solvedPage = library.getPage(com.neilb.nonocraft.domain.model.LibraryList.SOLVED, meProfile.id, 20, 0)
        results["library solved"] = solvedPage
        val counts = library.getCounts()
        results["library counts"] = counts
        assertEquals(likedPage.data?.puzzles?.size, counts.data?.liked, counts.describe())
        assertEquals(sharedPage.data?.puzzles?.size, counts.data?.shared, counts.describe())
        assertEquals(solvedPage.data?.puzzles?.size, counts.data?.solved, counts.describe())

        // Profiles (Core MVP #11): own public profile, puzzles with caller state, avatar, follow lists.
        val ownProfile = profiles.getProfile(meProfile.id)
        results["profile self"] = ownProfile
        assertEquals(true, ownProfile.data?.isSelf, ownProfile.describe())
        assertEquals(sharedPage.data?.puzzles?.size, ownProfile.data?.postsCount, ownProfile.describe())
        assertTrue((ownProfile.data?.likesCount ?: 0) >= 1, "own like counts on the profile")
        val profilePuzzles = profiles.getPuzzles(meProfile.id, 20, 0)
        results["profile puzzles"] = profilePuzzles
        assertEquals(true, profilePuzzles.data?.puzzles?.firstOrNull { it.id == published.data }?.isLiked, profilePuzzles.describe())
        val avatar = profiles.getAvatar(published.data!!)
        results["avatar"] = avatar
        assertTrue(avatar.data?.cells?.isNotEmpty() == true && avatar.data?.colors?.isNotEmpty() == true, avatar.describe())
        val creator = feed.getFeed(FeedKind.LATEST, FeedRange.ALL, 20, 0).data?.firstOrNull { it.userId.isNotBlank() && it.userId != meProfile.id }?.userId
        if (creator != null) {
            results["follow for profile"] = users.followUser(creator)
            val other = profiles.getProfile(creator)
            results["profile other"] = other
            assertEquals(true, other.data?.isFollowing, other.describe())
            assertEquals(false, other.data?.isSelf, other.describe())
            val followers = profiles.getFollowList(creator, com.neilb.nonocraft.domain.model.FollowListKind.FOLLOWERS, 50, 0)
            results["followers"] = followers
            assertEquals(true, followers.data?.users?.firstOrNull { it.id == meProfile.id }?.isSelf, followers.describe())
            val following = profiles.getFollowList(meProfile.id, com.neilb.nonocraft.domain.model.FollowListKind.FOLLOWING, 50, 0)
            results["following"] = following
            assertEquals(true, following.data?.users?.firstOrNull { it.id == creator }?.isFollowing, following.describe())
            results["unfollow for profile"] = users.unfollowUser(creator)
        }

        // Notification switches (S13): defaults, then a full save that comes back as sent.
        val notifDefaults = notifications.getPreferences()
        results["notif prefs"] = notifDefaults
        assertEquals(com.neilb.nonocraft.domain.model.NotificationPreferences(), notifDefaults.data, notifDefaults.describe())
        val wanted = com.neilb.nonocraft.domain.model.NotificationPreferences(
            dailyReminder = false, newFollowers = true, likesAndComments = false, announcements = true,
        )
        val saved = notifications.updatePreferences(wanted)
        results["notif prefs put"] = saved
        assertEquals(wanted, saved.data, saved.describe())
        assertEquals(wanted, notifications.getPreferences().data)


        results["delete puzzle"] = puzzles.deletePuzzle(published.data!!)

        results["exportData"] = checkExportAndAvatar()
        results["deleteAccount"] = users.deleteAccount()

        results.forEach { (call, result) -> println("${call.padEnd(18)} ${result.describe()}") }
        val failed = results.filterValues { it !is Resource.Success }.keys
        assertTrue(failed.isEmpty(), "Failed calls: $failed")
    }

    /** On its own because the calling test is close to the JVM's method size limit. Returns the board and the published id. */
    private suspend fun checkPublishing(results: MutableMap<String, Resource<*>>): Pair<List<List<Int>>, Resource<String>> {
        // Publishing (D§4): a frame has one solution, a diagonal many, a corner checker leaves lines empty.
        val frame = List(5) { r -> List(5) { c -> if (r == 0 || r == 4 || c == 0 || c == 4) 1 else 0 } }
        val draft = com.neilb.nonocraft.domain.model.CraftDraft(
            id = "local", title = "IT frame", description = "integration test", size = 5,
            palette = listOf("#FFFFFF", "#000000"), cells = frame, updatedAt = 0,
        )
        val publish = com.neilb.nonocraft.domain.use_case.puzzle.PublishPuzzle(puzzles)
        val published = publish(draft.copy(origin = com.neilb.nonocraft.domain.model.PuzzleOrigin.HAND))
        results["publish"] = published
        assertIs<Resource.Success<*>>(published, published.describe())
        val readBack = puzzles.getPuzzleById(published.data!!)
        results["published puzzle"] = readBack
        assertEquals(frame, readBack.data?.grid, readBack.describe())
        // How it was made comes back with it, and puts it in the hand-drawn filter.
        assertEquals(com.neilb.nonocraft.domain.model.PuzzleOrigin.HAND, readBack.data?.origin, readBack.describe())
        // Share links: the public read names the creator; an unknown id is PUZZLE_NOT_FOUND.
        assertEquals(true, readBack.data?.username?.isNotBlank(), readBack.describe())
        val unknown = puzzles.getPuzzleById("s18-does-not-exist")
        assertEquals(ErrorCode.PUZZLE_NOT_FOUND, (unknown as? Resource.Error)?.error?.code, unknown.describe())
        val checker = List(5) { r -> List(5) { c -> if (r < 2 && c < 2 && (r + c) % 2 == 0) 1 else 0 } }
        val refused = publish(draft.copy(cells = checker))
        assertEquals(ErrorCode.PUZZLE_EMPTY_LINE, (refused as? Resource.Error)?.error?.code, refused.describe())
        val diagonal = publish(draft.copy(cells = List(5) { r -> List(5) { c -> if (r == c) 1 else 0 } }))
        assertEquals(ErrorCode.PUZZLE_NOT_UNIQUE, (diagonal as? Resource.Error)?.error?.code, diagonal.describe())
        return frame to published
    }

    /** Leaderboards (D§9), after a win: this account is ranked on this week's board and on its own Following board. */
    private suspend fun checkLeaderboards(results: MutableMap<String, Resource<*>>) {
        val weekly = ranking.getLeaderboard(com.neilb.nonocraft.domain.model.LeaderboardTab.WEEKLY, 5, 0)
        results["ranking weekly"] = weekly
        val myRow = weekly.data?.me
        assertTrue(myRow != null && myRow.isSelf && myRow.stars > 0 && myRow.rank != null, weekly.describe())
        assertNotNull(weekly.data?.resetsAtMs, weekly.describe())
        val allTime = ranking.getLeaderboard(com.neilb.nonocraft.domain.model.LeaderboardTab.ALL_TIME, 5, 0)
        results["ranking all"] = allTime
        assertEquals(null, allTime.data?.resetsAtMs, allTime.describe())
        val followingBoard = ranking.getLeaderboard(com.neilb.nonocraft.domain.model.LeaderboardTab.FOLLOWING, 5, 0)
        results["ranking following"] = followingBoard
        assertTrue(followingBoard.data?.entries.orEmpty().any { it.id == myRow!!.id }, followingBoard.describe())
        assertNotNull(followingBoard.data?.me?.rank, followingBoard.describe())
    }

    /** Its own method: [authenticatedFlow] is at the JVM's method size limit. */
    private suspend fun checkExportAndAvatar(): Resource<*> {
        val export = users.exportData()
        assertTrue(export.data.orEmpty().contains("exportedAt"), export.describe())
        assertEquals(ErrorCode.PUZZLE_NOT_FOUND, users.setAvatar("not-a-puzzle").error?.code)
        return export
    }
}
