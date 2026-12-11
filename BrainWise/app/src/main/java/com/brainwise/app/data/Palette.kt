package com.brainwise.app.data

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils

/** All colours are plain ints so Compose, the accessibility overlay and the bubble share one design system. */
class Palette(
    val id: Int, val name: String, val dark: Boolean,
    val primary: Int, val secondary: Int, val bg: Int, val card: Int, val text: Int, val onPrimary: Int,
)

object Palettes {
    val all = listOf(
        Palette(0, "Ocean Blue", false, 0xFF1E6FF0.toInt(), 0xFF67E8F9.toInt(), 0xFFF5FAFF.toInt(), 0xFFE6F1FD.toInt(), 0xFF0F1E33.toInt(), Color.WHITE),
        Palette(1, "Focus Purple", false, 0xFF7C3AED.toInt(), 0xFFC4B5FD.toInt(), 0xFFF8F5FF.toInt(), 0xFFEDE7FD.toInt(), 0xFF21153D.toInt(), Color.WHITE),
        Palette(2, "Midnight Navy", true, 0xFF2F6BFF.toInt(), 0xFF22D3EE.toInt(), 0xFF0A1226.toInt(), 0xFF17223B.toInt(), 0xFFE6EDFB.toInt(), Color.WHITE),
        Palette(3, "Forest Green", true, 0xFF10B981.toInt(), 0xFFA7F3D0.toInt(), 0xFF0B1A14.toInt(), 0xFF17281F.toInt(), 0xFFE3F4EA.toInt(), 0xFF04201A.toInt()),
    )
    fun get(id: Int): Palette = all.getOrElse(id) { all[0] }
    fun mix(a: Int, b: Int, t: Float): Int = ColorUtils.blendARGB(a, b, t)
}

/** The "lazy brain" mascot: folded brain, half-closed eyes, small smile, sleepy "z". Tinted from the palette. */
class BrainLogoDrawable(private val p: Palette) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(c: Canvas) {
        val s = minOf(bounds.width(), bounds.height()).toFloat()
        if (s <= 0f) return
        val ox = bounds.left + (bounds.width() - s) / 2
        val oy = bounds.top + (bounds.height() - s) / 2
        fun x(v: Float) = ox + v * s
        fun y(v: Float) = oy + v * s
        val deep = Palettes.mix(p.primary, Color.BLACK, 0.35f)
        val light = Palettes.mix(p.primary, p.secondary, 0.6f)

        paint.style = Paint.Style.FILL
        paint.color = deep
        c.drawRoundRect(RectF(x(.44f), y(.78f), x(.56f), y(.93f)), .04f * s, .04f * s, paint)
        paint.color = p.primary
        c.drawCircle(x(.35f), y(.40f), .25f * s, paint)
        c.drawCircle(x(.65f), y(.40f), .25f * s, paint)
        c.drawCircle(x(.50f), y(.60f), .28f * s, paint)
        c.drawCircle(x(.30f), y(.58f), .18f * s, paint)
        c.drawCircle(x(.70f), y(.58f), .18f * s, paint)
        paint.color = light
        paint.alpha = 150
        c.drawCircle(x(.30f), y(.27f), .08f * s, paint)
        paint.alpha = 255

        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = .025f * s
        paint.color = deep
        c.drawArc(RectF(x(.22f), y(.18f), x(.46f), y(.40f)), 200f, 160f, false, paint)
        c.drawArc(RectF(x(.54f), y(.18f), x(.78f), y(.40f)), 180f, 160f, false, paint)
        c.drawLine(x(.5f), y(.16f), x(.5f), y(.36f), paint)

        for (cx in floatArrayOf(.38f, .62f)) {
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            c.drawCircle(x(cx), y(.58f), .078f * s, paint)
            paint.color = 0xFF1B1B2B.toInt()
            c.drawCircle(x(cx), y(.60f), .03f * s, paint)
            paint.color = deep // heavy eyelid covers the top half
            c.drawArc(RectF(x(cx - .085f), y(.495f), x(cx + .085f), y(.665f)), 180f, 180f, true, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.color = deep
        c.drawArc(RectF(x(.44f), y(.68f), x(.58f), y(.76f)), 20f, 140f, false, paint)
        paint.style = Paint.Style.FILL
        paint.color = light
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = .14f * s
        c.drawText("z", x(.82f), y(.17f), paint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
