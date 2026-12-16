package com.brainwise.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.brainwise.app.BrainWiseApp
import com.brainwise.app.MainActivity
import com.brainwise.app.data.BrainLogoDrawable
import com.brainwise.app.data.Distractions
import com.brainwise.app.data.Foreground
import com.brainwise.app.data.keepThemeColours
import com.brainwise.app.data.Palettes
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    private var blockView: View? = null
    private var blockTimer: TextView? = null
    private var blockJob: Job? = null
    private var lastScan = 0L
    private var lastHome = 0L
    private val essential by lazy { Distractions.essential(this) }
    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val app get() = application as BrainWiseApp

    override fun onServiceConnected() {
        super.onServiceConnected()
        Foreground.serviceActive.value = true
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
        // Tell the floating bubble which app is in front (instantly hides it on the home screen).
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) Foreground.report(this, e.packageName?.toString())
        if (handleFocus()) return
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


    // ---------------- Focus Mode enforcement ----------------
    /**
     * Looks at EVERY visible window (not just the focused one), so floating/freeform windows,
     * split-screen and picture-in-picture panes of a blocked app are caught too.
     * Returns true while the block screen is showing.
     */
    private fun handleFocus(): Boolean {
        val s = settings
        if (s.focusEnd <= System.currentTimeMillis()) { hideBlock(); return false }
        val now = SystemClock.elapsedRealtime()
        if (now - lastScan < 250) return blockView != null
        lastScan = now

        val blocked = s.blocked - essential
        var found = false
        try {
            for (w in windows) {
                val pkg = w.root?.packageName?.toString() ?: continue
                if (pkg in blocked) { found = true; break }
            }
        } catch (_: Exception) { }
        val active = try { rootInActiveWindow?.packageName?.toString() } catch (_: Exception) { null }
        if (!found && active != null && active in blocked) found = true

        // When the user is inside BrainWise itself (e.g. to end the session) the cover steps aside.
        if (found && active != packageName) {
            showBlock()
            if (now - lastHome > 2000) { lastHome = now; performGlobalAction(GLOBAL_ACTION_HOME) }
            return true
        }
        hideBlock()
        return false
    }

    private fun remainingText(): String {
        val sec = ((settings.focusEnd - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
        return "%02d:%02d:%02d".format(sec / 3600, (sec % 3600) / 60, sec % 60)
    }

    private fun showBlock() {
        if (blockView != null) return
        val p = Palettes.get(settings.theme)
        val svc = this
        val d = resources.displayMetrics.density
        fun tv(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(svc).apply {
            this.text = text; textSize = size; setTextColor(color); gravity = Gravity.CENTER
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, (8 * d).toInt(), 0, (8 * d).toInt())
        }
        val timer = tv(remainingText(), 44f, if (p.dark) p.secondary else p.primary, true)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(p.bg)
            setPadding((32 * d).toInt(), (32 * d).toInt(), (32 * d).toInt(), (32 * d).toInt())
            isClickable = true // swallow every touch so the blocked app underneath cannot be used
            addView(ImageView(svc).apply {
                setImageDrawable(BrainLogoDrawable(svc, p))
                layoutParams = LinearLayout.LayoutParams((150 * d).toInt(), (150 * d).toInt())
            })
            addView(tv("Your focus matters more than this scroll.", 22f, p.text, true))
            addView(tv("Focus time left", 14f, Palettes.mix(p.text, p.bg, 0.4f)))
            addView(timer)
            addView(tv("Session: ${settings.focusMin} min", 14f, Palettes.mix(p.text, p.bg, 0.4f)))
            addView(tv("Every minute you resist makes the next one easier.", 15f, p.text))
            addView(Button(svc).apply {
                text = "Back to BrainWise"
                setTextColor(p.onPrimary)
                background = GradientDrawable().apply { cornerRadius = 80f; setColor(p.primary) }
                setPadding((28 * d).toInt(), (14 * d).toInt(), (28 * d).toInt(), (14 * d).toInt())
                setOnClickListener {
                    hideBlock()
                    startActivity(Intent(svc, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            })
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.OPAQUE,
        )
        root.keepThemeColours()
        try { wm.addView(root, lp) } catch (_: Exception) { return }
        blockView = root
        blockTimer = timer
        blockJob = scope.launch(Dispatchers.Main) {
            while (blockView != null) {
                blockTimer?.text = remainingText()
                if (settings.focusEnd <= System.currentTimeMillis()) { hideBlock(); break }
                delay(1000)
            }
        }
    }

    private fun hideBlock() {
        blockJob?.cancel()
        blockJob = null
        blockView?.let { try { wm.removeView(it) } catch (_: Exception) { } }
        blockView = null
        blockTimer = null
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
                keepThemeColours()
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
        // Counter always uses the chosen theme; the symbol shows how close you are to the limit.
        val p = Palettes.get(settings.theme)
        val mark = when {
            todayTotal >= limit -> "\u26D4 "          // no-entry sign
            todayTotal >= limit * 0.8 -> "\u26A0\uFE0F " // warning sign
            else -> "\uD83E\uDDE0 "                // brain
        }
        tv.text = "$mark$todayTotal / $limit"
        tv.setTextColor(p.onPrimary)
        tv.background = GradientDrawable().apply {
            cornerRadius = 80f
            setColor(p.primary)
            setStroke(3, if (todayTotal >= limit) p.alert else p.onPrimary)
        }
    }

    private fun hideOverlay() {
        if (overlayAdded) {
            try { wm.removeView(overlay) } catch (_: Exception) { }
            overlayAdded = false
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        Foreground.serviceActive.value = false
        hideOverlay()
        hideBlock()
        scope.cancel()
        super.onDestroy()
    }
}
