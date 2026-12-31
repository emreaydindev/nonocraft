package com.neilb.nonocraft.presentation.settings

import com.neilb.nonocraft.common.Resource
import com.neilb.nonocraft.data.local.PreferencesStore
import com.neilb.nonocraft.domain.model.AppIconStyle
import com.neilb.nonocraft.domain.model.AppTheme
import com.neilb.nonocraft.domain.model.Appearance
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.ChapterTheme
import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.model.PurchaseResult
import com.neilb.nonocraft.domain.model.StoreProduct
import com.neilb.nonocraft.domain.model.ThemePalettes
import com.neilb.nonocraft.domain.repository.MonetizationRepository
import com.neilb.nonocraft.domain.use_case.settings.ObserveAppearance
import com.neilb.nonocraft.domain.use_case.settings.SelectAppearance
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class FakePro(pro: Boolean) : MonetizationRepository {
    override val entitlement = MutableStateFlow(Entitlement(isPro = pro))
    override val isPro = MutableStateFlow(pro)
    override fun identify(userId: String?) = Unit
    override suspend fun products(): Resource<List<StoreProduct>> = Resource.Success(emptyList())
    override suspend fun purchase(productId: String): Resource<PurchaseResult> = error("unused")
    override suspend fun restore(): Resource<PurchaseResult> = error("unused")
}

class AppearanceTest {
    @Test
    fun everyPaletteMeetsItsContrastRules() {
        AppTheme.entries.flatMap { listOf(ThemePalettes.of(it, true), ThemePalettes.of(it, false)) }.distinct().forEach { p ->
            listOf(p.background, p.surface, p.surfaceVariant).forEach { bg ->
                assertTrue(ThemePalettes.contrast(p.textPrimary, bg) >= 7.0, "primary text on $bg in $p")
                assertTrue(ThemePalettes.contrast(p.textSecondary, bg) >= 4.5, "secondary text on $bg in $p")
                assertTrue(ThemePalettes.contrast(p.textMuted, bg) >= 4.5, "muted text on $bg in $p")
                assertTrue(ThemePalettes.contrast(p.primary, bg) >= 3.0, "primary accent on $bg in $p")
            }
            assertTrue(ThemePalettes.contrast(p.onPrimary, p.primary) >= 4.5, "on-primary in $p")
        }
    }

    @Test
    fun systemFollowsTheDeviceAndTheOthersDoNot() {
        assertEquals(ThemePalettes.dark, ThemePalettes.of(AppTheme.SYSTEM, systemIsDark = true))
        assertEquals(ThemePalettes.light, ThemePalettes.of(AppTheme.SYSTEM, systemIsDark = false))
        assertEquals(ThemePalettes.cyberpunk, ThemePalettes.of(AppTheme.CYBERPUNK, systemIsDark = false))
        assertEquals(ThemePalettes.light, ThemePalettes.of(AppTheme.LIGHT, systemIsDark = true))
    }

    @Test
    fun proChoicesAreRefusedWithoutProAndFreeOnesAreSaved() {
        val settings = MapSettings()
        val store = PreferencesStore(settings)
        val select = SelectAppearance(store, FakePro(false))
        assertFalse(select.theme(AppTheme.CYBERPUNK))
        assertFalse(select.icon(AppIconStyle.GOLD_NEON))
        assertTrue(select.theme(AppTheme.AMOLED))
        assertTrue(select.icon(AppIconStyle.CLUE_GRID))
        // Saved and read back by a fresh store.
        val again = PreferencesStore(settings).preferences.value
        assertEquals(AppTheme.AMOLED, again.theme)
        assertEquals(AppIconStyle.CLUE_GRID, again.appIcon)
    }

    @Test
    fun aProChoiceFallsBackWhenProEndsAndReturnsWithIt() = runTest(UnconfinedTestDispatcher()) {
        val store = PreferencesStore(MapSettings())
        val pro = FakePro(true)
        assertTrue(SelectAppearance(store, pro).theme(AppTheme.RETRO_WAVE))
        assertTrue(SelectAppearance(store, pro).icon(AppIconStyle.GOLD_NEON))
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val appearance = ObserveAppearance(store, pro)(scope.backgroundScope)
        assertEquals(AppTheme.RETRO_WAVE, appearance.value.theme)
        assertEquals(AppIconStyle.GOLD_NEON, appearance.value.icon)

        pro.isPro.value = false
        // Held for a moment first, so a launch race doesn't flip the launcher icon.
        assertEquals(AppTheme.RETRO_WAVE, appearance.value.theme)
        testScheduler.advanceTimeBy(ObserveAppearance.FALLBACK_DELAY_MS + 1)
        assertEquals(AppTheme.DEFAULT, appearance.value.theme)
        assertEquals(AppIconStyle.CLASSIC, appearance.value.icon)
        assertEquals(AppTheme.RETRO_WAVE, appearance.value.selectedTheme)
        assertTrue(appearance.value.isLocked(AppTheme.RETRO_WAVE))

        pro.isPro.value = true
        assertEquals(AppTheme.RETRO_WAVE, appearance.value.theme)
    }

    @Test
    fun aShortNotProBlipAtLaunchNeverChangesTheIcon() = runTest(UnconfinedTestDispatcher()) {
        val store = PreferencesStore(MapSettings())
        val pro = FakePro(true)
        SelectAppearance(store, pro).icon(AppIconStyle.GOLD_NEON)
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val seen = mutableListOf<AppIconStyle>()
        val appearance = ObserveAppearance(store, pro)(scope.backgroundScope)
        scope.backgroundScope.launch { appearance.collect { seen += it.icon } }
        pro.isPro.value = false
        testScheduler.advanceTimeBy(1_000)
        pro.isPro.value = true
        testScheduler.advanceTimeBy(10_000)
        assertEquals(listOf(AppIconStyle.GOLD_NEON), seen.distinct())
    }

    @Test
    fun aSavedProChoiceStaysUntilProIsKnown() {
        val unknown = com.neilb.nonocraft.domain.model.Appearance(AppTheme.CYBERPUNK, AppIconStyle.GOLD_NEON, isPro = false, isProKnown = false)
        assertEquals(AppTheme.CYBERPUNK, unknown.theme)
        assertEquals(AppIconStyle.GOLD_NEON, unknown.icon)
        val known = unknown.copy(isProKnown = true)
        assertEquals(AppTheme.DEFAULT, known.theme)
        assertEquals(AppIconStyle.CLASSIC, known.icon)
    }

    @Test
    fun unknownSavedIdsFallBackToDefaults() {
        val settings = MapSettings().apply { putString("pref_theme", "neon_pink"); putString("pref_app_icon", "?") }
        val prefs = PreferencesStore(settings).preferences.value
        assertEquals(AppTheme.DEFAULT, prefs.theme)
        assertEquals(AppIconStyle.CLASSIC, prefs.appIcon)
    }

    @Test
    fun darkPuzzleColoursAreLightenedOnDarkThemesAndLeftAloneOnLight() {
        for (theme in AppTheme.entries) {
            val p = ThemePalettes.of(theme, systemIsDark = true)
            for (ink in listOf(0xFF000000, 0xFF0B1F4B, 0xFF5B2A0C, 0xFF7A0000)) {
                val shown = ThemePalettes.boardInk(ink, p)
                if (p.isDark) assertTrue(ThemePalettes.contrast(shown, p.surface) >= 3.2, "$ink in $theme") else assertEquals(ink, shown)
            }
        }
        // Navy stays blue.
        val navy = ThemePalettes.boardInk(0xFF0B1F4B, ThemePalettes.dark)
        assertTrue((navy and 0xFF) > ((navy shr 16) and 0xFF))
    }

    @Test
    fun paleColoursOfADrawingKeepTheirHueOnLight() {
        val white = 0xFFFFFFFF; val pale = 0xFFCBD5E1; val yellow = 0xFFFACC15; val black = 0xFF000000; val grey = 0xFF94A3B8
        val drawing = listOf(white, pale, yellow, black, grey)
        for (inks in listOf(ThemePalettes.pictureInks(drawing, ThemePalettes.light), ThemePalettes.gameInks(drawing, ThemePalettes.light))) {
            assertEquals(listOf(black, grey), inks.drop(3), "clear colours stay")
            for (i in inks.indices) {
                assertTrue(ThemePalettes.contrast(inks[i], ThemePalettes.light.surface) >= ThemePalettes.MIN_INK_CONTRAST)
                for (j in 0 until i) assertTrue(inks[i] != inks[j])
            }
            assertTrue(inks.take(3).all { ThemePalettes.contrast(it, black) > 4 }, "none turns dark: $inks")
            assertTrue(((inks[2] shr 16) and 0xFF) > (inks[2] and 0xFF) * 4, "yellow stays yellow")
        }
        // A lone white ink still becomes readable text colour, and dark themes are untouched.
        assertEquals(listOf(ThemePalettes.light.textPrimary), ThemePalettes.pictureInks(listOf(white), ThemePalettes.light))
        assertEquals(drawing.map { ThemePalettes.boardInk(it, ThemePalettes.dark) }, ThemePalettes.gameInks(drawing, ThemePalettes.dark))
    }

    @Test
    fun aPuzzleInOneGreyIsPlayedInTheThemesColour() {
        for (theme in listOf(ThemePalettes.dark, ThemePalettes.light, ThemePalettes.amoled, ThemePalettes.cyberpunk, ThemePalettes.retroWave, ThemePalettes.gold)) {
            for (ink in listOf(0xFF475569, 0xFF000000, 0xFFFFFFFF)) {
                assertEquals(listOf(theme.primary), ThemePalettes.gameInks(listOf(ink), theme))
                assertTrue(ThemePalettes.contrast(theme.primary, theme.surface) >= ThemePalettes.MIN_INK_CONTRAST_DARK)
            }
        }
        // A lone real colour stays, and so does the finished picture.
        assertEquals(listOf(0xFFE11D48), ThemePalettes.gameInks(listOf(0xFFE11D48), ThemePalettes.dark))
        assertTrue(ThemePalettes.pictureInks(listOf(0xFF475569), ThemePalettes.light) == listOf(0xFF475569))
    }

    @Test
    fun chapterColoursAreReadable() {
        assertEquals(CampaignProgress.chapterOf(CampaignProgress.DEFAULT_TOTAL_LEVELS), ChapterTheme.entries.size)
        assertEquals(100, ChapterTheme.entries.map { it.id }.toSet().size)
        assertEquals("Derin Deniz" to "Deep Sea", ChapterTheme.of(11).title("tr") to ChapterTheme.of(11).title("en"))
        for (theme in ChapterTheme.entries) for (app in AppTheme.entries) {
            val p = ThemePalettes.of(app, systemIsDark = true)
            assertTrue(ThemePalettes.contrast(theme.accent(p.isDark), p.surface) >= 4.5, "$theme on $app")
            assertTrue(ThemePalettes.contrast(theme.accent(p.isDark), p.background) >= 4.5, "$theme text on $app")
        }
    }

    @Test
    fun goldOffersItsOtherHalfOnce() {
        val pro = Appearance(isPro = true)
        assertEquals(AppIconStyle.GOLD_NEON, pro.matchingIcon(AppTheme.GOLD))
        assertEquals(AppTheme.GOLD, pro.matchingTheme(AppIconStyle.GOLD_NEON))
        assertEquals(null, pro.matchingIcon(AppTheme.CYBERPUNK))
        assertEquals(null, pro.copy(selectedIcon = AppIconStyle.GOLD_NEON).matchingIcon(AppTheme.GOLD))
        assertEquals(null, pro.copy(selectedTheme = AppTheme.GOLD).matchingIcon(AppTheme.GOLD), "already on it")
        assertEquals(null, Appearance().matchingIcon(AppTheme.GOLD), "locked: the paywall opens instead")
    }

    @Test
    fun theLogoTakesTheThemesColour() {
        assertEquals(null, ThemePalettes.logoMatrix(ThemePalettes.dark), "the neon cube is already cyan")
        val m = ThemePalettes.logoMatrix(ThemePalettes.gold)!!
        fun out(r: Float, g: Float, b: Float) = (0..2).map { ((m[it * 3] * r + m[it * 3 + 1] * g + m[it * 3 + 2] * b) * 255).toInt() }
        assertEquals(listOf(255, 200, 61), out(0f, 1f, 1f), "cyan turns gold")
        assertEquals(listOf(25, 25, 25), out(0.1f, 0.1f, 0.1f), "dark cells stay dark")
    }

    @Test
    fun lightAndPrototypeOfferEachOtherWithoutPro() {
        val free = Appearance()
        assertEquals(AppIconStyle.PROTOTYPE, free.matchingIcon(AppTheme.LIGHT))
        assertEquals(AppTheme.LIGHT, free.matchingTheme(AppIconStyle.PROTOTYPE))
        assertEquals(null, free.copy(selectedTheme = AppTheme.LIGHT).matchingTheme(AppIconStyle.PROTOTYPE))
        assertEquals(null, free.matchingIcon(AppTheme.AMOLED))
    }
}
