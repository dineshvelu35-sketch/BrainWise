package com.brainwise.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import android.widget.Toast
import com.brainwise.app.BrainWiseApp
import com.brainwise.app.data.AppSettings
import com.brainwise.app.data.Dates
import com.brainwise.app.data.Platform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object PlatformDetector {
    /** Bounded walk of the window tree looking for view ids that identify a reel/short player. */
    fun isReelScreen(p: Platform, root: AccessibilityNodeInfo): Boolean {
        val stack = mutableListOf(root)
        var seen = 0
        while (stack.isNotEmpty() && seen < 600) {
            val n = stack.removeAt(stack.lastIndex)
            seen++
            val id = n.viewIdResourceName?.lowercase()
            if (id != null && p.keys.any { id.contains(it) }) return true
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.add(it) }
        }
        return false
    }
}

object Haptics {
    @Suppress("DEPRECATION")
    fun buzz(ctx: Context, ms: Long = 40) {
        val v = ctx.getSystemService(Vibrator::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        else v.vibrate(ms)
    }
}

class ReelAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var settings = AppSettings()
    private var cachedDate = ""
    private var todayTotal = 0
    private var inReels = false
    private var lastCountAt = 0L
    private var lastBlockAt = 0L
    private var overlay: TextView? = null
    private var overlayAdded = false
    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val app get() = application as BrainWiseApp

    override fun onServiceConnected() {
        super.onServiceConnected()
        scope.launch {
            app.store.flow.collect { s ->
                settings = s
                withContext(Dispatchers.Main) { if (!s.overlay) hideOverlay() else updateOverlay() }
            }
        }
        scope.launch {
            val d = Dates.today()
            val t = app.db.dao().totalForDay(d)
            withContext(Dispatchers.Main) { cachedDate = d; todayTotal = t }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val pkg = e.packageName?.toString()
        if (pkg == packageName) return
        val platform = Platform.fromPkg(pkg)
        if (platform == null) { leaveReels(); return }

        val root = rootInActiveWindow ?: return
        val reel = PlatformDetector.isReelScreen(platform, root)
        if (!reel) { leaveReels(); return }

        rollDay()
        val s = settings
        if (s.blockMode && todayTotal >= s.dailyLimit) { block(); return }

        if (!inReels) {
            inReels = true
            showOverlay()
            registerReel(platform)
        } else if (e.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            registerReel(platform)
        }
    }

    private fun rollDay() {
        val d = Dates.today()
        if (d != cachedDate) { cachedDate = d; todayTotal = 0 }
    }

    private fun leaveReels() {
        if (inReels) { inReels = false; hideOverlay() }
    }

    private fun registerReel(p: Platform) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastCountAt < 900) return
        lastCountAt = now
        todayTotal++
        val d = cachedDate
        scope.launch { app.db.dao().bump(d, p.name) }
        updateOverlay()

        val limit = settings.dailyLimit
        if (todayTotal == limit || (todayTotal > limit && (todayTotal - limit) % 10 == 0)) {
            Toast.makeText(this, "BrainWise: daily limit of $limit reached", Toast.LENGTH_LONG).show()
            if (settings.haptics) Haptics.buzz(this, 120)
        }
    }

    private fun block() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBlockAt < 1500) return
        lastBlockAt = now
        Toast.makeText(this, "BrainWise: daily limit reached. See you tomorrow!", Toast.LENGTH_LONG).show()
        if (settings.haptics) Haptics.buzz(this, 200)
        performGlobalAction(GLOBAL_ACTION_HOME)
        inReels = false
        hideOverlay()
    }

    private fun showOverlay() {
        if (!settings.overlay) return
        if (overlay == null) {
            overlay = TextView(this).apply {
                setTextColor(Color.WHITE)
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(36, 18, 36, 18)
            }
        }
        updateOverlay()
        if (!overlayAdded) {
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT,
            ).apply { gravity = Gravity.TOP or Gravity.END; x = 24; y = 220 }
            try { wm.addView(overlay, lp); overlayAdded = true } catch (_: Exception) { }
        }
    }

    private fun updateOverlay() {
        val tv = overlay ?: return
        val limit = settings.dailyLimit
        tv.text = "\uD83E\uDDE0 $todayTotal / $limit"
        val c = when {
            todayTotal >= limit -> 0xFFDC2626
            todayTotal >= limit * 0.8 -> 0xFFC2410C
            else -> 0xFF6255E7
        }
        tv.background = GradientDrawable().apply { cornerRadius = 80f; setColor(c.toInt()) }
    }

    private fun hideOverlay() {
        if (overlayAdded) {
            try { wm.removeView(overlay) } catch (_: Exception) { }
            overlayAdded = false
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        hideOverlay()
        scope.cancel()
        super.onDestroy()
    }
}
