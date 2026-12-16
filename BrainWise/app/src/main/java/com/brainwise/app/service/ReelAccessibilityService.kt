package com.brainwise.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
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
    /**
     * True only while a reel/short player is visible and fills the app window, i.e. the
     * full-screen viewer is open. Reel previews in a feed, Shorts shelves and the Reels tab
     * kept alive in the background carry the same view ids, so a match alone is not enough.
     */
    fun isReelScreen(p: Platform, root: AccessibilityNodeInfo): Boolean {
        val win = Rect()
        root.getBoundsInScreen(win)
        if (win.width() <= 0 || win.height() <= 0) return false
        val r = Rect()
        val stack = mutableListOf(root)
        var seen = 0
        while (stack.isNotEmpty() && seen < 600) {
            val n = stack.removeAt(stack.lastIndex)
            seen++
            if (!n.isVisibleToUser) continue // hidden tabs and off-screen views can't be "watched"
            val id = n.viewIdResourceName?.lowercase()
            if (id != null && p.keys.any { id.contains(it) }) {
                n.getBoundsInScreen(r)
                if (fillsWindow(r, win)) return true
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.add(it) }
        }
        return false
    }

    /** A full-screen player: (almost) the whole width and most of the height of the app window. */
    fun fillsWindow(r: Rect, win: Rect): Boolean =
        ReelGeometry.fillsWindow(r.width(), r.height(), win.width(), win.height())

    /**
     * Identity of the short video fully on screen, or null when no single page is (mid-swipe,
     * pager not found). The pager is the platform's known pager view, else the deepest
     * scrollable view that fills the window. The key is the page's list position when the app
     * reports it, otherwise the page view's own accessibility identity (adjacent pages of a
     * pager are always different views). Reads geometry and ids only, never text.
     */
    fun settledPageKey(p: Platform, root: AccessibilityNodeInfo): Long? {
        val win = Rect()
        root.getBoundsInScreen(win)
        val pager = findPager(p, root, win) ?: return null
        val pr = Rect()
        pager.getBoundsInScreen(pr)
        val cr = Rect()
        var page: AccessibilityNodeInfo? = null
        for (i in 0 until pager.childCount) {
            val c = pager.getChild(i) ?: continue
            if (!c.isVisibleToUser) continue
            c.getBoundsInScreen(cr)
            if (ReelGeometry.isSettledPage(cr.width(), cr.height(), pr.width(), pr.height())) {
                if (page != null) return null // two full pages: ambiguous, decide nothing
                page = c
            }
        }
        val settled = page ?: return null
        val row = settled.collectionItemInfo?.rowIndex ?: -1
        return if (row >= 0) PageTransitionTracker.positionKey(row) else PageTransitionTracker.identityKey(settled.hashCode())
    }

    private fun findPager(p: Platform, root: AccessibilityNodeInfo, win: Rect): AccessibilityNodeInfo? {
        val keys = PlatformRules.pagerKeys(p)
        val r = Rect()
        val stack = mutableListOf(root to 0)
        var best: AccessibilityNodeInfo? = null
        var bestDepth = -1
        var seen = 0
        while (stack.isNotEmpty() && seen < 600) {
            val (n, depth) = stack.removeAt(stack.lastIndex)
            seen++
            if (!n.isVisibleToUser) continue
            n.getBoundsInScreen(r)
            // Children are clipped to their parent, so nothing under a smaller view can fill the window.
            if (!fillsWindow(r, win)) continue
            val id = n.viewIdResourceName?.lowercase()
            if (id != null && keys.any { id.contains(it) }) return n
            if (n.isScrollable && depth > bestDepth) { best = n; bestDepth = depth }
            for (i in 0 until n.childCount) n.getChild(i)?.let { stack.add(it to depth + 1) }
        }
        return best
    }
}

/** Troubleshooting log (debuggable builds only): numbers and platform names, never screen text. */
object ReelLog {
    @Volatile var enabled = false
    inline fun d(msg: () -> String) { if (enabled) android.util.Log.d("BrainWiseReels", msg()) }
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
    private companion object { const val UNSET = -1 } // AccessibilityRecord's "not set" value
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var settings = AppSettings()
    private var cachedDate = ""
    private var todayTotal = 0
    private var inReels = false
    private val scrollTracker = ScrollTransitionTracker()
    private val pageTracker = PageTransitionTracker()
    private var sessionPlatform: Platform? = null
    private val main = Handler(Looper.getMainLooper())
    private var settleCheck: Runnable? = null
    private var lastPageCheck = 0L
    private var leftAt = 0L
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
        ReelLog.enabled = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        scope.launch {
            app.store.flow.collect { s ->
                settings = s
                withContext(Dispatchers.Main) { if (!s.overlay) hideOverlay() else updateOverlay() }
            }
        }
        // Follow the stored counts, so "Delete all counts" (or any other change) takes effect
        // at once instead of after the service restarts.
        scope.launch {
            app.db.dao().observeAll().collect { rows ->
                val d = Dates.today()
                val t = rows.filter { it.date == d }.sumOf { it.count }
                withContext(Dispatchers.Main) { cachedDate = d; todayTotal = t; updateOverlay() }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        // Tell the floating bubble which app is in front (instantly hides it on the home screen).
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) Foreground.report(this, e.packageName?.toString())
        if (handleFocus()) return

        // Only the app actually in front matters, and only its own events. BrainWise's floating
        // counter and bubble, the status bar, notifications and the keyboard all send events too;
        // they are ignored here so they can never end a session, start one, or add a count.
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: return
        if (e.packageName?.toString() != pkg) return
        if (pkg == packageName) { leaveReels(); return }
        val platform = Platform.fromPkg(pkg)
        if (platform == null) { leaveReels(); return }

        val reel = PlatformDetector.isReelScreen(platform, root)
        if (!reel) { leaveReels(); return }

        rollDay()
        val s = settings
        if (s.blockMode && todayTotal >= s.dailyLimit) { block(); return }

        if (!inReels) {
            inReels = true
            showOverlay()
            // Opening the player is not a transition, so it never counts. A brief flicker out of
            // the player (a dialog, the screen refreshing) keeps the session's tracking.
            if (SystemClock.elapsedRealtime() - leftAt > 3000 || platform != sessionPlatform) resetSwipeTracking()
            sessionPlatform = platform
            ReelLog.d { "enter ${platform.name} strategy=${PlatformRules.strategy(platform)}" }
            if (PlatformRules.strategy(platform) == TransitionStrategy.PAGE_IDENTITY) checkPage(platform, root)
            return
        }
        when (PlatformRules.strategy(platform)) {
            TransitionStrategy.SCROLL_METADATA ->
                if (e.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && confirmedNextReel(e, root)) registerReel(platform)
            TransitionStrategy.PAGE_IDENTITY -> {
                val t = e.eventType
                if (t == AccessibilityEvent.TYPE_VIEW_SCROLLED) pageTracker.onScroll()
                if (t == AccessibilityEvent.TYPE_VIEW_SCROLLED || t == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastPageCheck >= 200) { lastPageCheck = now; checkPage(platform, root) }
                    // Read the screen again once the swipe animation has ended, so the page it
                    // settled on is seen even if the app sends no further events.
                    if (t == AccessibilityEvent.TYPE_VIEW_SCROLLED) scheduleSettleCheck(platform)
                }
            }
        }
    }

    private fun resetSwipeTracking() {
        scrollTracker.reset()
        pageTracker.reset()
        cancelSettleCheck()
    }

    /**
     * Instagram: true only for a confirmed move to another full-screen video, from the pager's
     * own scroll events (see [ScrollTransitionTracker]). Scrolls from anything smaller than the
     * full-screen pager (comments, captions, carousels, the feed) never qualify.
     */
    private fun confirmedNextReel(e: AccessibilityEvent, root: AccessibilityNodeInfo): Boolean {
        val src = try { e.source } catch (_: Exception) { null } ?: return false
        val win = Rect().also { root.getBoundsInScreen(it) }
        val r = Rect().also { src.getBoundsInScreen(it) }
        if (!PlatformDetector.fillsWindow(r, win)) return false
        var dy = 0
        if (Build.VERSION.SDK_INT >= 28) {
            dy = e.scrollDeltaY
            if (dy == UNSET) dy = 0
        }
        val moved = scrollTracker.onPagerScroll(r.height(), dy, e.fromIndex, e.toIndex)
        ReelLog.d { "INSTAGRAM scroll h=${r.height()} dy=$dy from=${e.fromIndex} to=${e.toIndex} moved=$moved" }
        return moved
    }

    /** YouTube / Facebook / Snapchat: compare the page fully on screen with the last one seen. */
    private fun checkPage(p: Platform, given: AccessibilityNodeInfo? = null) {
        if (!inReels || sessionPlatform != p) return
        val root = given ?: try { rootInActiveWindow } catch (_: Exception) { null } ?: return
        if (root.packageName?.toString() != p.pkg) return
        val key = try { PlatformDetector.settledPageKey(p, root) } catch (_: Exception) { null }
        val moved = pageTracker.onSettledPage(key)
        ReelLog.d { "${p.name} page key=${key?.let { java.lang.Long.toHexString(it) }} moved=$moved" }
        if (moved) registerReel(p)
    }

    private fun scheduleSettleCheck(p: Platform) {
        cancelSettleCheck()
        val r = Runnable { settleCheck = null; checkPage(p) }
        settleCheck = r
        main.postDelayed(r, 400)
    }

    private fun cancelSettleCheck() {
        settleCheck?.let { main.removeCallbacks(it) }
        settleCheck = null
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
        if (inReels) {
            inReels = false
            leftAt = SystemClock.elapsedRealtime()
            cancelSettleCheck()
            hideOverlay()
            ReelLog.d { "leave ${sessionPlatform?.name}" }
        }
    }

    private fun registerReel(p: Platform) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastCountAt < 900) return
        lastCountAt = now
        todayTotal++
        ReelLog.d { "count ${p.name} today=$todayTotal" }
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
        cancelSettleCheck()
        hideOverlay()
        hideBlock()
        scope.cancel()
        super.onDestroy()
    }
}
