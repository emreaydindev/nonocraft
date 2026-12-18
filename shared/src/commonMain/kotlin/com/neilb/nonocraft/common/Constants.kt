package com.neilb.nonocraft.common

object Constants {
    const val API_URL = "https://staging-api.nonocraft.emreaydin.dev/"
    const val GOOGLE_CLIENT_ID = "942802809735-rlkgqe41j2puq8v0gd838se60v5spiv5.apps.googleusercontent.com"
    const val PRIVACY_POLICY_URL = "${API_URL}legal/privacy-policy"
    const val TERMS_OF_SERVICE_URL = "${API_URL}legal/terms-of-service"
    const val SUPPORT_EMAIL = "emreaydn+nonocraft-help@proton.me"

    /**
     * Economy numbers from DECISIONS.md §1, §3, §4 and §7, mirrored for display and offline play.
     * The server is authoritative: online games take hearts, crystals and hints from the API.
     */
    /** DECISIONS.md §6; the backend's `offlineDownloads` / `offlineAutoCampaignLevels`. */
    object Offline {
        const val DOWNLOADS_FREE = 10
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
