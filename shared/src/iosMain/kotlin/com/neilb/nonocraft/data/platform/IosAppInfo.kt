package com.neilb.nonocraft.data.platform

import com.neilb.nonocraft.common.appLanguageTag
import com.neilb.nonocraft.domain.platform.AppInfo
import com.neilb.nonocraft.domain.platform.AppPlatform
import platform.Foundation.NSBundle

class IosAppInfo : AppInfo {
    override val platform = AppPlatform.IOS

    override val version: String by lazy {
        NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "0.0.0"
    }

    override val languageCode: String get() = appLanguageTag().take(2)
}
