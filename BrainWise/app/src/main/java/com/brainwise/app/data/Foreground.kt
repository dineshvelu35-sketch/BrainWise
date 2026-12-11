package com.brainwise.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.inputmethod.InputMethodManager
import kotlinx.coroutines.flow.MutableStateFlow

/** Packages that are the phone's home screen / launcher. Cached for a minute so the bubble loop stays cheap. */
object Launchers {
    // Settings registers a "FallbackHome" activity; it must never be treated as the home screen.
    private val notLaunchers = setOf("com.android.settings", "android", "com.android.systemui")
    @Volatile private var cache: Set<String> = emptySet()
    @Volatile private var cachedAt = 0L

    fun get(ctx: Context): Set<String> {
        val now = SystemClock.elapsedRealtime()
        if (cache.isNotEmpty() && now - cachedAt < 60_000) return cache
        val pm = ctx.packageManager
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val set = mutableSetOf<String>()
        try {
            pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName?.let { set += it }
            pm.queryIntentActivities(home, 0).forEach { set += it.activityInfo.packageName }
        } catch (_: Exception) { }
        cache = set - notLaunchers
        cachedAt = now
        return cache
    }

    fun isLauncher(ctx: Context, pkg: String?): Boolean = pkg != null && pkg in get(ctx)
}

/**
 * The app currently on screen, as reported instantly by the accessibility service.
 * When the service is off, the bubble falls back to Android's usage records (about 1 s slower).
 */
object Foreground {
    val pkg = MutableStateFlow<String?>(null)
    val serviceActive = MutableStateFlow(false)
    @Volatile private var imeCache: Set<String>? = null

    /** Keyboards and the notification shade open windows too, but they are not "the app being used". */
    private fun ignored(ctx: Context, p: String): Boolean {
        if (p == "com.android.systemui") return true
        val imes = imeCache ?: try {
            ctx.getSystemService(InputMethodManager::class.java).inputMethodList.map { it.packageName }.toSet()
        } catch (_: Exception) { emptySet() }.also { imeCache = it }
        return p in imes
    }

    fun report(ctx: Context, p: String?) {
        if (p == null || p.isEmpty() || ignored(ctx, p)) return
        if (pkg.value != p) pkg.value = p
    }
}
