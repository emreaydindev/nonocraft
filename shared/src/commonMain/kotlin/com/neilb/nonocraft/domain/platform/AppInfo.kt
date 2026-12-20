package com.neilb.nonocraft.domain.platform

/** The installed build, for the version checks against `/config`. */
interface AppInfo {
    val platform: AppPlatform

    /** Marketing version (`versionName` / `CFBundleShortVersionString`), e.g. "1.2.0". */
    val version: String

    /** The app's current UI language ("tr", "en"), following the in-app language choice. */
    val languageCode: String
}

enum class AppPlatform { ANDROID, IOS }
