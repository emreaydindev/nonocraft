package com.neilb.nonocraft.presentation.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.AppIconStyle

/**
 * Switches the launcher icon by enabling one `activity-alias` (AndroidManifest, S23) and disabling the
 * others. Some launchers take a few seconds to show the new icon and drop the old home-screen shortcut.
 */
object AppIconSwitcher {
    private fun aliasName(icon: AppIconStyle) = when (icon) {
        AppIconStyle.CLASSIC -> "LauncherClassic"
        AppIconStyle.NIGHT -> "LauncherNight"
        AppIconStyle.NEON_CUBE -> "LauncherNeonCube"
        AppIconStyle.EIGHT_BIT -> "LauncherEightBit"
        AppIconStyle.SYNTHWAVE -> "LauncherSynthwave"
        AppIconStyle.GOLD_CROWN -> "LauncherGoldCrown"
    }

    @DrawableRes
    fun preview(icon: AppIconStyle): Int = when (icon) {
        AppIconStyle.CLASSIC -> R.drawable.icon_preview_classic
        AppIconStyle.NIGHT -> R.drawable.icon_preview_night
        AppIconStyle.NEON_CUBE -> R.drawable.icon_preview_neon_cube
        AppIconStyle.EIGHT_BIT -> R.drawable.icon_preview_eight_bit
        AppIconStyle.SYNTHWAVE -> R.drawable.icon_preview_synthwave
        AppIconStyle.GOLD_CROWN -> R.drawable.icon_preview_gold_crown
    }

    /** Does nothing when [icon] is already the launcher entry. */
    fun apply(context: Context, icon: AppIconStyle) {
        val pm = context.packageManager
        // Aliases are declared under the namespace package (.MainActivity's), not the application id.
        val pkg = context.packageName
        val ns = "com.neilb.nonocraft"
        fun component(i: AppIconStyle) = ComponentName(pkg, "$ns.${aliasName(i)}")
        fun isEnabled(i: AppIconStyle): Boolean = when (pm.getComponentEnabledSetting(component(i))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> i == AppIconStyle.CLASSIC
            else -> false
        }
        if (isEnabled(icon) && AppIconStyle.entries.none { it != icon && isEnabled(it) }) return
        // Enable the new entry first so the app never has no launcher entry.
        pm.setComponentEnabledSetting(component(icon), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        AppIconStyle.entries.filter { it != icon }.forEach {
            pm.setComponentEnabledSetting(component(it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }
}
