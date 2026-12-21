package com.neilb.nonocraft.common

/**
 * Which backend and web host a build talks to. Android picks it per build type (debug → staging,
 * release → production, `-Pnonocraft.env=` overrides); iOS per configuration (`NonocraftEnvironment`
 * in Info.plist: Debug → staging, Release → production). Set once in `initKoin` before anything
 * reads [Constants.API_URL] or builds a share link.
 */
enum class AppEnvironment(val apiUrl: String, val webHost: String) {
    STAGING("https://staging-api.nonocraft.emreaydin.dev/", "staging.nonocraft.emreaydin.dev"),
    PRODUCTION("https://api.nonocraft.emreaydin.dev/", "nonocraft.emreaydin.dev");

    companion object {
        /** "production" (any case) → [PRODUCTION]; anything else, including blank, → [STAGING]. */
        fun from(name: String?): AppEnvironment =
            if (name?.trim().equals("production", ignoreCase = true)) PRODUCTION else STAGING
    }
}
