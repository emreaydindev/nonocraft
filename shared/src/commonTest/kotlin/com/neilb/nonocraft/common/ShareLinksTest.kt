package com.neilb.nonocraft.common

import com.neilb.nonocraft.presentation.model.PostItem
import com.neilb.nonocraft.presentation.model.toShareContent
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShareLinksTest {
    private val id = "ecb2a803-8ed6-42b3-9cae-c73cd0ba570e"

    @AfterTest
    fun resetEnvironment() {
        Constants.environment = AppEnvironment.STAGING
    }

    @Test
    fun linksUseTheBuildsWebHost() {
        Constants.environment = AppEnvironment.STAGING
        assertEquals("https://staging.nonocraft.emreaydin.dev/p/$id", ShareLinks.puzzleUrl(id))
        assertEquals("https://staging-api.nonocraft.emreaydin.dev/", Constants.API_URL)
        assertEquals("https://staging.nonocraft.emreaydin.dev/privacy", Constants.PRIVACY_POLICY_URL)
        Constants.environment = AppEnvironment.PRODUCTION
        assertEquals("https://nonocraft.emreaydin.dev/p/$id", ShareLinks.puzzleUrl(id))
        assertEquals("https://api.nonocraft.emreaydin.dev/", Constants.API_URL)
        assertEquals("https://nonocraft.emreaydin.dev/terms", Constants.TERMS_OF_SERVICE_URL)
        assertEquals(AppEnvironment.PRODUCTION, AppEnvironment.from(" Production "))
        assertEquals(AppEnvironment.STAGING, AppEnvironment.from(null))
        assertEquals(AppEnvironment.STAGING, AppEnvironment.from("staging"))
    }

    @Test
    fun buildsAndParsesWebAndAppLinks() {
        Constants.environment = AppEnvironment.PRODUCTION
        assertEquals("https://nonocraft.emreaydin.dev/p/$id", ShareLinks.puzzleUrl(id))
        assertEquals(id, ShareLinks.puzzleIdFrom("https://staging.nonocraft.emreaydin.dev/p/$id"))
        assertEquals(id, ShareLinks.puzzleIdFrom(ShareLinks.puzzleUrl(id)))
        assertEquals(id, ShareLinks.puzzleIdFrom("https://nonocraft.emreaydin.dev/p/$id/"))
        assertEquals(id, ShareLinks.puzzleIdFrom("https://www.Nonocraft.emreaydin.dev/p/$id?utm_source=x"))
        assertEquals(id, ShareLinks.puzzleIdFrom("http://nonocraft.emreaydin.dev/p/$id#top"))
        assertEquals(id, ShareLinks.puzzleIdFrom("nonocraft://p/$id"))
        assertEquals("level-001", ShareLinks.puzzleIdFrom("  nonocraft://p/level-001\n"))
    }

    @Test
    fun rejectsOtherLinks() {
        listOf(
            "https://nonocraft.emreaydin.dev/",
            "https://nonocraft.emreaydin.dev/p/",
            "https://nonocraft.emreaydin.dev/p/$id/og.png",
            "https://evil.example/p/$id",
            "https://nonocraft.emreaydin.dev.evil.example/p/$id",
            "https://evil.nonocraft.emreaydin.dev/p/$id",
            "nonocraft://profile/$id",
            "https://nonocraft.emreaydin.dev/p/a%2Fb",
            "com.googleusercontent.apps.123:/oauth?code=x",
        ).forEach { assertNull(ShareLinks.puzzleIdFrom(it), it) }
    }

    @Test
    fun shareContentCarriesLinkAndColours() {
        val post = PostItem(
            id = id, title = "Cat", author = "neko", createdAtEpochMillis = null, likes = 0, comments = 0,
            isLiked = false, difficulty = null, size = 2, accentColor = 0xFF888888,
            pattern = listOf(listOf(1, 0), listOf(2, 3)),
            palette = listOf(0xFFFFFFFF, 0xFFE24B4A, 0xFF00FFDC),
        )
        Constants.environment = AppEnvironment.PRODUCTION
        val share = post.toShareContent()
        assertEquals("nonocraft.emreaydin.dev/p/$id", share.shortUrl)
        assertEquals(2, share.width)
        assertEquals(0xFFE24B4A, share.colorAt(1))
        assertEquals(0xFF00FFDC, share.colorAt(2))
        assertEquals(0xFF000000, share.colorAt(3)) // no palette entry: black
    }
}
