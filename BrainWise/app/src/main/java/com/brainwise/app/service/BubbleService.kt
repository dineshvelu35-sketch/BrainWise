package com.brainwise.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.brainwise.app.BrainWiseApp
import com.brainwise.app.MainActivity
import com.brainwise.app.R
import com.brainwise.app.data.AppSettings
import com.brainwise.app.data.BrainLogoDrawable
import com.brainwise.app.data.Foreground
import com.brainwise.app.data.Launchers
import com.brainwise.app.data.Palette
import com.brainwise.app.data.Palettes
import com.brainwise.app.data.UsageCalc
import com.brainwise.app.data.keepThemeColours
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun startBubble(ctx: Context) {
    ContextCompat.startForegroundService(ctx, Intent(ctx, BubbleService::class.java))
}

/**
 * Foreground service that draws the draggable usage bubble over other apps.
 *
 * Visibility: shown only while another app is in front. It hides on the home screen/launcher,
 * when the user double-taps it away (until restored), or for 10 minutes after a long-press.
 * Hiding only affects this view: usage tracking (Android's own records), reel counting and
 * Focus Mode (both in the accessibility service) keep running.
 */
class BubbleService : Service() {
    companion object {
        /** Second tap must start within this window after the first tap ends (brief: 250–350 ms). */
        const val DOUBLE_TAP_MS = 300L
        const val LONG_PRESS_MS = 600L
        const val ACTION_SHOW = "com.brainwise.app.SHOW_BUBBLE"
        private const val NOTIF_ID = 2
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val main = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private var root: LinearLayout? = null
    private var logo: ImageView? = null
    private var t1: TextView? = null
    private var t2: TextView? = null
    private var t3: TextView? = null
    private var lp: WindowManager.LayoutParams? = null
    private var started = false

    @Volatile private var settings = AppSettings()
    private var tempHiddenUntil = 0L      // long-press: hide for 10 minutes
    private var usageSaysLauncher = false // fallback when the accessibility service is off
    private var lastNotifHidden: Boolean? = null

    // Tap state (main thread only)
    private var pendingSingle: Runnable? = null
    private var lastTapUpAt = 0L
    private var secondTap = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel("bubble", "Usage bubble", NotificationManager.IMPORTANCE_LOW))
        }
        ServiceCompat.startForeground(this, NOTIF_ID, notification(hidden = false), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    }

    private fun notification(hidden: Boolean): android.app.Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        val show = PendingIntent.getService(this, 1, Intent(this, BubbleService::class.java).setAction(ACTION_SHOW), flags)
        return NotificationCompat.Builder(this, "bubble")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("BrainWise is tracking screen time")
            .setContentText(if (hidden) "Bubble hidden. Tracking and Focus Mode continue." else "Double-tap the bubble to hide it.")
            .setContentIntent(open)
            .setOngoing(true)
            .apply { if (hidden) addAction(0, "Show bubble", show) }
            .build()
    }

    private fun updateNotification(hidden: Boolean) {
        if (lastNotifHidden == hidden) return
        lastNotifHidden = hidden
        try { getSystemService(NotificationManager::class.java).notify(NOTIF_ID, notification(hidden)) } catch (_: Exception) { }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_SHOW) {
            tempHiddenUntil = 0L
            scope.launch { (application as BrainWiseApp).store.setBubbleHidden(false) }
        }
        if (!started) {
            started = true
            val store = (application as BrainWiseApp).store
            scope.launch {
                store.flow.collect { s ->
                    settings = s
                    withContext(Dispatchers.Main) {
                        if (!s.bubble || !Settings.canDrawOverlays(this@BubbleService)) stopSelf()
                        else {
                            if (root == null) addBubble(Palettes.get(s.theme)) else style(Palettes.get(s.theme))
                            applyVisibility()
                        }
                    }
                }
            }
            // Instant reaction to app switches reported by the accessibility service.
            scope.launch {
                Foreground.pkg.combine(Foreground.serviceActive) { p, on -> p to on }.collect {
                    withContext(Dispatchers.Main) { applyVisibility() }
                }
            }
            scope.launch {
                while (isActive) {
                    if (settings.bubbleHidden) { delay(2000); continue } // nothing to draw: skip the work
                    val ctx = this@BubbleService
                    val u = if (UsageCalc.hasAccess(ctx)) UsageCalc.today(ctx, Launchers.get(ctx)) else null
                    withContext(Dispatchers.Main) {
                        usageSaysLauncher = u?.onLauncher ?: false
                        render(u)
                        applyVisibility()
                    }
                    delay(1000)
                }
            }
        }
        return START_STICKY
    }

    private fun onLauncher(): Boolean =
        if (Foreground.serviceActive.value && Foreground.pkg.value != null) Launchers.isLauncher(this, Foreground.pkg.value)
        else usageSaysLauncher

    private fun applyVisibility() {
        val r = root ?: return
        val s = settings
        if (tempHiddenUntil != 0L && System.currentTimeMillis() >= tempHiddenUntil) tempHiddenUntil = 0L
        val show = !s.bubbleHidden && tempHiddenUntil == 0L && !onLauncher()
        val v = if (show) View.VISIBLE else View.GONE
        if (r.visibility != v) {
            r.visibility = v
            if (!show) cancelPendingTap()
        }
        updateNotification(s.bubbleHidden)
    }

    private fun label(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) { pkg.substringAfterLast('.') }

    private fun render(u: UsageCalc.Usage?) {
        if (root == null) return
        if (u == null) { t1?.text = "Usage access needed"; t2?.text = "Tap to open BrainWise"; t3?.text = ""; return }
        val cur = u.current
        t1?.text = cur?.let { label(it) } ?: "Screen time"
        t2?.text = UsageCalc.fmt(cur?.let { u.perApp[it] } ?: 0L)
        t3?.text = "Today " + UsageCalc.fmt(u.total)
    }

    private fun style(p: Palette) {
        root?.background = GradientDrawable().apply { cornerRadius = 200f; setColor(p.card); setStroke(4, p.primary) }
        logo?.setImageDrawable(BrainLogoDrawable(this, p))
        val time = if (p.dark) p.secondary else p.primary
        t1?.setTextColor(p.text); t2?.setTextColor(time); t3?.setTextColor(Palettes.mix(p.text, p.card, 0.35f))
    }

    // ------------------------------------------------------------ gestures
    private fun cancelPendingTap() {
        pendingSingle?.let { main.removeCallbacks(it) }
        pendingSingle = null
        secondTap = false
    }

    private fun openApp() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun hideByDoubleTap(v: View) {
        cancelPendingTap()
        v.visibility = View.GONE
        if (settings.haptics) v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        settings = settings.copy(bubbleHidden = true) // takes effect now, before DataStore confirms
        updateNotification(true)
        scope.launch { (application as BrainWiseApp).store.setBubbleHidden(true) }
        Toast.makeText(this, "Bubble hidden. Bring it back from the notification or BrainWise Settings.", Toast.LENGTH_SHORT).show()
    }

    private fun addBubble(p: Palette) {
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        logo = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(px(46), px(46)) }
        t1 = TextView(this).apply { textSize = 12f; typeface = Typeface.DEFAULT_BOLD }
        t2 = TextView(this).apply { textSize = 15f; typeface = Typeface.MONOSPACE }
        t3 = TextView(this).apply { textSize = 10f }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(8), 0, 0, 0)
            addView(t1); addView(t2); addView(t3)
        }
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = px(48)
            setPadding(px(8), px(6), px(16), px(6))
            addView(logo); addView(col)
            contentDescription = "BrainWise usage bubble. Tap to open BrainWise, double-tap to hide."
        }
        root = r
        r.keepThemeColours()
        style(p)
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        // NOT_FOCUSABLE also makes touches OUTSIDE the bubble go to the app underneath,
        // while every touch ON the bubble is consumed here and never reaches that app.
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START; x = px(12); y = px(160) }
        lp = params

        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0; var startY = 0; var downX = 0f; var downY = 0f; var downAt = 0L; var moved = false
        r.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val now = SystemClock.uptimeMillis()
                    startX = params.x; startY = params.y; downX = ev.rawX; downY = ev.rawY
                    downAt = now; moved = false
                    // A press that starts within the window after a tap is the second tap of a double-tap.
                    secondTap = pendingSingle != null && now - lastTapUpAt <= DOUBLE_TAP_MS
                    if (secondTap) { pendingSingle?.let { main.removeCallbacks(it) }; pendingSingle = null }
                    v.alpha = 0.85f
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downX).toInt(); val dy = (ev.rawY - downY).toInt()
                    if (!moved && (abs(dx) > slop || abs(dy) > slop)) moved = true
                    if (moved) {
                        params.x = startX + dx; params.y = startY + dy
                        try { wm.updateViewLayout(v, params) } catch (_: Exception) { }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    v.alpha = 1f
                    val now = SystemClock.uptimeMillis()
                    when {
                        moved -> secondTap = false // a drag is never a tap
                        secondTap -> { secondTap = false; hideByDoubleTap(v) }
                        now - downAt >= LONG_PRESS_MS -> {
                            tempHiddenUntil = System.currentTimeMillis() + 10 * 60_000L
                            v.visibility = View.GONE
                            Toast.makeText(this, "Bubble hidden for 10 minutes", Toast.LENGTH_SHORT).show()
                        }
                        else -> {
                            // First tap: wait to see whether a second tap follows before opening BrainWise.
                            lastTapUpAt = now
                            val single = Runnable { pendingSingle = null; openApp() }
                            pendingSingle = single
                            main.postDelayed(single, DOUBLE_TAP_MS)
                        }
                    }
                }
                MotionEvent.ACTION_CANCEL -> { v.alpha = 1f; moved = false; secondTap = false }
            }
            true // consume every touch on the bubble
        }
        try { wm.addView(r, params) } catch (_: Exception) { root = null }
    }

    override fun onDestroy() {
        cancelPendingTap()
        root?.let { try { wm.removeView(it) } catch (_: Exception) { } }
        root = null
        scope.cancel()
        super.onDestroy()
    }
}
