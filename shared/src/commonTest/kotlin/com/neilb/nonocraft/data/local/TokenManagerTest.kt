package com.neilb.nonocraft.data.local

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TokenManagerTest {

    private fun secureStore() = SettingsSecureStorage(MapSettings())

    @Test
    fun tokensFromAnOlderBuildMoveOutOfThePlainStore() {
        val plain = MapSettings("access_token" to "old-access", "refresh_token" to "old-refresh")
        val secure = secureStore()

        val tokens = TokenManager(plain, secure)

        assertEquals("old-access", tokens.accessToken)
        assertEquals("old-refresh", tokens.refreshToken)
        assertNull(plain.getStringOrNull("access_token"))
        assertNull(plain.getStringOrNull("refresh_token"))
        assertTrue(tokens.isLoggedIn)
    }

    @Test
    fun aFreshInstallDropsKeychainLeftoversFromTheLastInstall() {
        val secure = secureStore().apply {
            put("session_access", "stale")
            put("session_refresh", "stale")
        }

        val tokens = TokenManager(MapSettings(), secure)

        assertNull(tokens.accessToken)
        assertNull(tokens.refreshToken)
        assertFalse(tokens.isLoggedIn)
    }

    @Test
    fun laterLaunchesKeepTheSecureTokens() {
        val plain = MapSettings()
        val secure = secureStore()
        TokenManager(plain, secure).apply {
            accessToken = "a"
            refreshToken = "r"
        }

        val relaunched = TokenManager(plain, secure)

        assertEquals("a", relaunched.accessToken)
        assertEquals("r", relaunched.refreshToken)
        assertTrue(plain.keys.none { it.contains("access") || it.contains("refresh") })
    }

    @Test
    fun clearRemovesTokensAndGuestFlagsButKeepsOnboarding() {
        val plain = MapSettings()
        val secure = secureStore()
        val tokens = TokenManager(plain, secure).apply {
            accessToken = "a"
            refreshToken = "r"
            isAnonymous = true
            hasCompletedOnboarding = true
            setGuestMode()
        }

        tokens.clear()

        assertNull(secure.get("session_access"))
        assertNull(secure.get("session_refresh"))
        assertFalse(tokens.isAnonymous)
        assertFalse(tokens.hasChosenGuestMode)
        assertTrue(tokens.hasCompletedOnboarding)
    }
}
