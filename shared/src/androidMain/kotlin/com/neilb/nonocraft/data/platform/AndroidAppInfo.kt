package com.neilb.nonocraft.data.platform

import android.content.Context
import android.os.Build
import com.neilb.nonocraft.domain.platform.AppInfo
import com.neilb.nonocraft.domain.platform.AppPlatform
import java.util.Locale

class AndroidAppInfo(private val context: Context) : AppInfo {
    override val platform = AppPlatform.ANDROID

    override val version: String by lazy {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        info.versionName ?: "0.0.0"
    }

    /** `Locale.getDefault()` follows the per-app language (AppCompat sets it). */
    override val languageCode: String get() = Locale.getDefault().language
}
