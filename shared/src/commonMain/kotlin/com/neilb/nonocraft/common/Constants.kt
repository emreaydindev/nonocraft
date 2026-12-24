package com.neilb.nonocraft.common

object Constants {
    /** Set by `initKoin` from the platform build; staging until then (tests, previews). */
    var environment: AppEnvironment = AppEnvironment.STAGING
        internal set

    val API_URL: String get() = environment.apiUrl
    /** The web client of the Firebase project `nonocraft-a9e9b`: the audience of the ID tokens Android asks for. */
    const val GOOGLE_CLIENT_ID = "1052046387290-u0spfaisrt0vdapjrjpn72ett8mqmmeo.apps.googleusercontent.com"
    /** The public web pages (store requirement: reachable without login), on this build's web host. */
    val PRIVACY_POLICY_URL: String get() = "https://${environment.webHost}/privacy"
    val TERMS_OF_SERVICE_URL: String get() = "https://${environment.webHost}/terms"
    const val SUPPORT_EMAIL = "emreaydn+nonocraft-help@proton.me"

    /**
     * Economy numbers from DECISIONS.md §1, §3, §4 and §7, mirrored for display and offline play.
     * The server is authoritative: online games take hearts, crystals and hints from the API.
     */
    /** DECISIONS.md §6, all of it Pro; the backend's `offlineDownloads` / `offlineAutoCampaignLevels`. */
    object Offline {
        const val DOWNLOADS_PRO = 200
        const val AUTO_LEVELS_PRO = 50
        /** Results per `POST /sessions/offline` (the server's `OFFLINE_BATCH_MAX`). */
        const val SYNC_BATCH = 50
    }

    object Economy {
        const val HEARTS_FREE = 3
        const val HEARTS_PRO = 5
        const val HEARTS_HARDCORE = 0
        const val REVIVES_PER_PUZZLE = 1
        const val CRYSTAL_CAP = 5
        const val CRYSTAL_REFILL_MINUTES = 30
        const val STARTING_HINTS = 3
        const val DAILY_LOGIN_HINTS = 1
        const val FREE_HINT_CAP = 5
        const val REWARDED_ADS_PER_DAY = 10
        const val BOARD_MIN = 5
        const val BOARD_MAX_FREE = 15
        const val BOARD_MAX_PRO = 30
        const val STREAK_FREEZE_CAP_FREE = 2
        const val STREAK_FREEZE_CAP_PRO = 3
        const val FREEZE_EVERY_STREAK_DAYS = 7
        const val COMMUNITY_STARS_PER_DAY = 150
        const val HARDCORE_STAR_MULTIPLIER = 2
        const val DAILY_STAR_MULTIPLIER = 2
    }
}
