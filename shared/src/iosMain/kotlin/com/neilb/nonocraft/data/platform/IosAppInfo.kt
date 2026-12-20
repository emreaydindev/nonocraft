package com.neilb.nonocraft.data.platform

import com.neilb.nonocraft.domain.platform.AppInfo
import com.neilb.nonocraft.domain.platform.AppPlatform
import platform.Foundation.NSBundle

class IosAppInfo : AppInfo {
    override val platform = AppPlatform.IOS

    override val version: String by lazy {
        NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "0.0.0"
    }

    /** The localisation the bundle actually runs in (follows the per-app language in Settings). */
    override val languageCode: String
        get() = (NSBundle.mainBundle.preferredLocalizations.firstOrNull() as? String)?.take(2) ?: "en"
}
