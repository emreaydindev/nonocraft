package com.neilb.nonocraft.presentation.config

import com.neilb.nonocraft.data.FakeConfigRepository
import com.neilb.nonocraft.domain.model.AppGate
import com.neilb.nonocraft.domain.model.AppVersion
import com.neilb.nonocraft.domain.model.RemoteConfig
import com.neilb.nonocraft.domain.platform.AppInfo
import com.neilb.nonocraft.domain.platform.AppPlatform
import com.neilb.nonocraft.domain.use_case.config.DismissUpdatePrompt
import com.neilb.nonocraft.domain.use_case.config.GetAppGate
import com.neilb.nonocraft.data.remote.dto.FeatureFlagsDto
import com.neilb.nonocraft.data.remote.dto.LocalizedTextDto
import com.neilb.nonocraft.data.remote.dto.MaintenanceDto
import com.neilb.nonocraft.data.remote.dto.PlatformValuesDto
import com.neilb.nonocraft.data.remote.dto.RemoteConfigDto
import com.neilb.nonocraft.data.remote.dto.StoreUrlsDto
import com.neilb.nonocraft.data.repository.toModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class FixedAppInfo(override val version: String, override val languageCode: String = "en") : AppInfo {
    override val platform = AppPlatform.ANDROID
}

class AppGateTest {
    private val base = RemoteConfig(minVersion = "1.0.0", latestVersion = "1.0.0")

    @Test
    fun versionsCompareNumerically() {
        assertTrue(AppVersion.compare("1.10.0", "1.9.9") > 0)
        assertTrue(AppVersion.compare("1.0", "1.0.1") < 0)
        assertEquals(0, AppVersion.compare("1.2.0-debug", "1.2.0"))
        assertEquals(0, AppVersion.compare("1.2.0 (45)", "1.2.0"))
    }

    @Test
    fun gateOrder() {
        assertEquals(AppGate.Open, AppVersion.gate(base, "1.0.0", "en", null))
        assertEquals(
            AppGate.UpdateAvailable("1.1.0", "https://store"),
            AppVersion.gate(base.copy(latestVersion = "1.1.0", storeUrl = "https://store"), "1.0.0", "en", null),
        )
        // Dismissed for that latest version only.
        assertEquals(AppGate.Open, AppVersion.gate(base.copy(latestVersion = "1.1.0"), "1.0.0", "en", "1.1.0"))
        assertTrue(AppVersion.gate(base.copy(latestVersion = "1.2.0"), "1.0.0", "en", "1.1.0") is AppGate.UpdateAvailable)
        // Below the minimum: forced, whatever was dismissed.
        val forced = AppVersion.gate(base.copy(minVersion = "1.1.0", latestVersion = "1.1.0"), "1.0.9", "en", "1.1.0")
        assertEquals(AppGate.UpdateRequired("1.1.0", null), forced)
        assertTrue(forced.isBlocking)
        // Maintenance wins over a forced update.
        val m = base.copy(minVersion = "9.0.0", latestVersion = "9.0.0", maintenance = true, maintenanceMessageEn = "Back soon", maintenanceMessageTr = "Birazdan")
        assertEquals(AppGate.Maintenance("Back soon"), AppVersion.gate(m, "1.0.0", "en", null))
        assertEquals(AppGate.Maintenance("Birazdan"), AppVersion.gate(m, "1.0.0", "tr", null))
        // No Turkish text: English.
        assertEquals(AppGate.Maintenance("Back soon"), AppVersion.gate(m.copy(maintenanceMessageTr = " "), "1.0.0", "tr", null))
    }

    @Test
    fun dtoPicksThePlatform() {
        val dto = RemoteConfigDto(
            minVersion = PlatformValuesDto(android = "1.1.0", ios = "1.2.0"),
            latestVersion = PlatformValuesDto(android = "1.3.0", ios = "1.4.0"),
            features = FeatureFlagsDto(ai = false),
            maintenance = MaintenanceDto(true, LocalizedTextDto("en", "tr")),
            storeUrl = StoreUrlsDto(android = "https://play", ios = null),
        )
        val android = dto.toModel(AppPlatform.ANDROID)
        assertEquals("1.1.0", android.minVersion)
        assertEquals("1.3.0", android.latestVersion)
        assertEquals("https://play", android.storeUrl)
        assertFalse(android.aiEnabled)
        assertTrue(android.maintenance)
        val ios = dto.toModel(AppPlatform.IOS)
        assertEquals("1.2.0", ios.minVersion)
        assertEquals(null, ios.storeUrl)
    }

    @Test
    fun getAppGateUsesInstalledVersionAndDismissal() {
        val repo = FakeConfigRepository(base.copy(latestVersion = "1.1.0"))
        val gate = GetAppGate(repo, FixedAppInfo("1.0.0"))
        assertTrue(gate() is AppGate.UpdateAvailable)
        DismissUpdatePrompt(repo)("1.1.0")
        assertEquals(AppGate.Open, gate())
    }
}
