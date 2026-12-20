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
        AppIconStyle.CLUE_GRID -> "LauncherClueGrid"
        AppIconStyle.PAPER -> "LauncherPaper"
        AppIconStyle.PROTOTYPE -> "LauncherPrototype"
        AppIconStyle.SYNTHWAVE -> "LauncherSynthwave"
        AppIconStyle.GOLD_NEON -> "LauncherGoldNeon"
    }

    @DrawableRes
    fun preview(icon: AppIconStyle): Int = when (icon) {
        AppIconStyle.CLASSIC -> R.drawable.icon_preview_classic
        AppIconStyle.CLUE_GRID -> R.drawable.icon_preview_clue_grid
        AppIconStyle.PAPER -> R.drawable.icon_preview_paper
        AppIconStyle.PROTOTYPE -> R.drawable.icon_preview_prototype
        AppIconStyle.SYNTHWAVE -> R.drawable.icon_preview_synthwave
        AppIconStyle.GOLD_NEON -> R.drawable.icon_preview_gold_neon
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
