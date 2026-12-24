package com.neilb.nonocraft.domain.model

/** Server switches for this platform (`GET /config`), already picked for the running OS. */
data class RemoteConfig(
    val minVersion: String,
    val latestVersion: String,
    val aiEnabled: Boolean = true,
    val adsEnabled: Boolean = true,
    val socialEnabled: Boolean = true,
    val maintenance: Boolean = false,
    val maintenanceMessageEn: String = "",
    val maintenanceMessageTr: String = "",
    /** Store page for the update button; null = open the store's search for the app. */
    val storeUrl: String? = null,
    /** The player's country wants a yes before usage statistics; null until the server said so. */
    val analyticsConsentRequired: Boolean? = null,
) {
    /** Turkish when the device is Turkish and a Turkish text exists, else English (D§14). */
    fun maintenanceMessage(languageCode: String): String =
        if (languageCode.startsWith("tr") && maintenanceMessageTr.isNotBlank()) maintenanceMessageTr else maintenanceMessageEn

    companion object {
        /** Before the first answer: nothing is blocked or hidden. */
        val DEFAULT = RemoteConfig(minVersion = "0.0.0", latestVersion = "0.0.0")
    }
}

/** What the app shows over everything else, from the config and the installed version. */
sealed interface AppGate {
    data object Open : AppGate

    /** A newer build exists; the player may dismiss it (once per latest version). */
    data class UpdateAvailable(val latestVersion: String, val storeUrl: String?) : AppGate

    /** The installed build is below the minimum: nothing else until it is updated. */
    data class UpdateRequired(val minVersion: String, val storeUrl: String?) : AppGate

    /** The server is in maintenance; `message` is in the device language when there is one. */
    data class Maintenance(val message: String) : AppGate

    val isBlocking: Boolean get() = this is UpdateRequired || this is Maintenance
}

object AppVersion {
    /** Numeric compare of `major.minor.patch` (missing or non-numeric parts count as 0); negative when a < b. */
    fun compare(a: String, b: String): Int {
        val pa = parts(a)
        val pb = parts(b)
        for (i in 0 until 3) {
            val d = pa[i].compareTo(pb[i])
            if (d != 0) return d
        }
        return 0
    }

    private fun parts(v: String): List<Int> {
        // "1.2.0-debug" or "1.2.0 (45)" → 1, 2, 0
        val core = v.trim().takeWhile { it.isDigit() || it == '.' }
        val nums = core.split('.').map { it.toIntOrNull() ?: 0 }
        return List(3) { nums.getOrElse(it) { 0 } }
    }

    /**
     * Maintenance wins over everything (the server is down either way), then a forced update, then a
     * soft one unless the player already dismissed that latest version.
     */
    fun gate(config: RemoteConfig, installed: String, languageCode: String, dismissedLatest: String?): AppGate = when {
        config.maintenance -> AppGate.Maintenance(config.maintenanceMessage(languageCode))
        compare(installed, config.minVersion) < 0 -> AppGate.UpdateRequired(config.minVersion, config.storeUrl)
        compare(installed, config.latestVersion) < 0 && dismissedLatest != config.latestVersion ->
            AppGate.UpdateAvailable(config.latestVersion, config.storeUrl)
        else -> AppGate.Open
    }
}
