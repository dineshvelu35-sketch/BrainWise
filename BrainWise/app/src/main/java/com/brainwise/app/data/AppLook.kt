package com.brainwise.app.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.view.View

/**
 * Switches the phone's launcher icon to match the chosen theme.
 * The manifest has one <activity-alias> per theme, each with its own icon; exactly one is enabled.
 * Call this when BrainWise goes to the background, because switching while it is in front
 * can close the app on some phones.
 */
object LauncherIcon {
    private val aliases = listOf("LauncherCream", "LauncherPink", "LauncherRed", "LauncherBeige")
    private const val DEFAULT_ALIAS = "LauncherCream" // enabled in the manifest

    fun apply(ctx: Context, themeId: Int) {
        val pm = ctx.packageManager
        val want = aliases.getOrElse(themeId) { DEFAULT_ALIAS }
        // Enable the new icon before disabling the old one, so there is never zero launcher icons.
        for (a in aliases.sortedBy { it != want }) {
            val cn = ComponentName(ctx.packageName, "${ctx.packageName}.$a")
            val enabledNow = when (pm.getComponentEnabledSetting(cn)) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
                else -> a == DEFAULT_ALIAS
            }
            val shouldEnable = a == want
            if (enabledNow != shouldEnable) {
                try {
                    pm.setComponentEnabledSetting(
                        cn,
                        if (shouldEnable) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                } catch (_: Exception) { }
            }
        }
    }
}

/**
 * Stops the phone's "force dark" / "dark mode for all apps" from re-colouring a view.
 * BrainWise colours come only from the theme the user picked.
 */
fun View.keepThemeColours() {
    if (Build.VERSION.SDK_INT >= 29) isForceDarkAllowed = false
}
