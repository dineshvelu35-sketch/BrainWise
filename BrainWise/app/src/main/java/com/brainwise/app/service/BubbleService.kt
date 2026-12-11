package com.brainwise.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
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
import com.brainwise.app.data.BrainLogoDrawable
import com.brainwise.app.data.Palette
import com.brainwise.app.data.Palettes
import com.brainwise.app.data.UsageCalc
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun startBubble(ctx: Context) {
    ContextCompat.startForegroundService(ctx, Intent(ctx, BubbleService::class.java))
}

/** Foreground service that draws the draggable usage bubble over other apps. */
class BubbleService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var wm: WindowManager
    private var root: LinearLayout? = null
    private var logo: ImageView? = null
    private var t1: TextView? = null
    private var t2: TextView? = null
    private var t3: TextView? = null
    private var lp: WindowManager.LayoutParams? = null
    private var hiddenUntil = 0L
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel("bubble", "Usage bubble", NotificationManager.IMPORTANCE_LOW))
        }
        val n = NotificationCompat.Builder(this, "bubble")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("BrainWise is tracking screen time")
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(this, 2, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!started) {
            started = true
            val store = (application as BrainWiseApp).store
            scope.launch {
                store.flow.collect { s ->
                    withContext(Dispatchers.Main) {
                        if (!s.bubble || !Settings.canDrawOverlays(this@BubbleService)) stopSelf()
                        else { if (root == null) addBubble(Palettes.get(s.theme)) else style(Palettes.get(s.theme)) }
                    }
                }
            }
            scope.launch {
                while (isActive) {
                    val u = if (UsageCalc.hasAccess(this@BubbleService)) UsageCalc.today(this@BubbleService) else null
                    withContext(Dispatchers.Main) { render(u) }
                    delay(1000)
                }
            }
        }
        return START_STICKY
    }

    private fun label(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) { pkg.substringAfterLast('.') }

    private fun render(u: UsageCalc.Usage?) {
        val r = root ?: return
        if (hiddenUntil != 0L && System.currentTimeMillis() > hiddenUntil) { hiddenUntil = 0L; r.visibility = View.VISIBLE }
        if (u == null) { t1?.text = "Usage access needed"; t2?.text = "Tap to open BrainWise"; t3?.text = ""; return }
        val cur = u.current
        t1?.text = cur?.let { label(it) } ?: "Screen time"
        t2?.text = UsageCalc.fmt(cur?.let { u.perApp[it] } ?: 0L)
        t3?.text = "Today " + UsageCalc.fmt(u.total)
    }

    private fun style(p: Palette) {
        root?.background = GradientDrawable().apply { cornerRadius = 200f; setColor(p.card); setStroke(4, p.primary) }
        logo?.setImageDrawable(BrainLogoDrawable(p))
        t1?.setTextColor(p.text); t2?.setTextColor(p.primary); t3?.setTextColor(Palettes.mix(p.text, p.card, 0.35f))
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
            setPadding(px(8), px(6), px(16), px(6))
            addView(logo); addView(col)
        }
        root = r
        style(p)
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START; x = px(12); y = px(160) }
        lp = params

        var startX = 0; var startY = 0; var downX = 0f; var downY = 0f; var downAt = 0L; var moved = false
        r.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x; startY = params.y; downX = ev.rawX; downY = ev.rawY
                    downAt = SystemClock.elapsedRealtime(); moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downX).toInt(); val dy = (ev.rawY - downY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    if (moved) { params.x = startX + dx; params.y = startY + dy; wm.updateViewLayout(v, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        if (SystemClock.elapsedRealtime() - downAt > 600) {
                            hiddenUntil = System.currentTimeMillis() + 10 * 60_000L
                            v.visibility = View.GONE
                            Toast.makeText(this, "Bubble hidden for 10 minutes", Toast.LENGTH_SHORT).show()
                        } else {
                            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                    true
                }
                else -> false
            }
        }
        try { wm.addView(r, params) } catch (_: Exception) { root = null }
    }

    override fun onDestroy() {
        root?.let { try { wm.removeView(it) } catch (_: Exception) { } }
        root = null
        scope.cancel()
        super.onDestroy()
    }
}
