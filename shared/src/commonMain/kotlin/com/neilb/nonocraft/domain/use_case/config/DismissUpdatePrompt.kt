package com.neilb.nonocraft.domain.use_case.config

import com.neilb.nonocraft.domain.repository.ConfigRepository

/** "Later" on the update-available prompt: it stays away until a newer latest version. */
class DismissUpdatePrompt(private val repository: ConfigRepository) {
    operator fun invoke(latestVersion: String) {
        repository.dismissedLatestVersion = latestVersion
    }
}
