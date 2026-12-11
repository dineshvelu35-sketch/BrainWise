package com.brainwise.app.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.util.Calendar

/** Real foreground time per app since midnight, rebuilt from system usage events (survives restarts). */
object UsageCalc {
    /** onLauncher = the home screen is in front right now. Launcher time is never counted as app usage. */
    class Usage(val current: String?, val perApp: Map<String, Long>, val total: Long, val onLauncher: Boolean = false)

    fun hasAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        val mode = if (Build.VERSION.SDK_INT >= 29)
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        else ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun today(ctx: Context, ignore: Set<String> = emptySet()): Usage {
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(cal.timeInMillis, now)
        val e = UsageEvents.Event()
        val open = HashMap<String, Long>()
        val per = HashMap<String, Long>()
        var total = 0L
        var unionStart = -1L
        var current: String? = null
        var launcherOnTop = false

        fun close(pkg: String, t: Long) {
            open.remove(pkg)?.let { per[pkg] = (per[pkg] ?: 0L) + (t - it) }
            if (open.isEmpty() && unionStart >= 0) { total += t - unionStart; unionStart = -1 }
        }

        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            val pkg = e.packageName ?: continue
            val t = e.timeStamp
            if (pkg in ignore) { // the home screen: remember whether it is in front, but never count it
                when (e.eventType) {
                    1 -> launcherOnTop = true
                    2, 23 -> launcherOnTop = false
                }
                continue
            }
            when (e.eventType) {
                1 -> { // ACTIVITY_RESUMED
                    if (!open.containsKey(pkg)) { if (open.isEmpty()) unionStart = t; open[pkg] = t }
                    current = pkg
                    launcherOnTop = false
                }
                2, 23 -> { // ACTIVITY_PAUSED / ACTIVITY_STOPPED
                    close(pkg, t)
                    if (current == pkg) current = open.keys.lastOrNull()
                }
                16 -> { // SCREEN_NON_INTERACTIVE: nothing is in use while the screen is off
                    open.keys.toList().forEach { close(it, t) }
                    current = null
                    launcherOnTop = false
                }
            }
        }
        open.entries.toList().forEach { (pkg, start) -> per[pkg] = (per[pkg] ?: 0L) + (now - start) }
        if (unionStart >= 0) total += now - unionStart
        return Usage(current?.takeIf { open.containsKey(it) }, per, total, launcherOnTop)
    }

    fun fmt(ms: Long): String {
        val s = ms / 1000
        return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
    }
}
