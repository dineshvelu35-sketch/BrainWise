package com.brainwise.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import com.brainwise.app.R

/**
 * One fixed colour theme. All colours are plain ARGB ints so Compose, the accessibility
 * overlays and the floating bubble share exactly one design system.
 *
 * `dark` only tells the code which way to tune contrast (light text on a deep background or the reverse).
 * It is a fixed property of the theme and is NEVER taken from the phone's dark-mode setting.
 *
 * primary / onPrimary = button colour and its text colour.
 * accent              = the theme's "primary accent" from the design brief.
 * secondary           = secondary accent (charts, progress bars, info text on dark themes).
 * highlight           = soft highlight colour (selection tints, chips).
 * brain*              = mascot colours, used for accents that sit next to the mascot.
 * ring / alert        = Home progress ring and over-limit colours.
 */
class Palette(
    val id: Int,
    val name: String,
    val dark: Boolean,
    val mood: String,
    val bg: Int,
    val bg2: Int,
    val card: Int,
    val text: Int,
    val primary: Int,
    val onPrimary: Int,
    val accent: Int,
    val secondary: Int,
    val highlight: Int,
    val heroA: Int,
    val heroB: Int,
    val onHero: Int,
    val brain: Int,
    val brainDetail: Int,
    val brainGlow: Int,
    /** Progress-ring colour on the Home hero card. */
    val ring: Int,
    /** "Over the limit" colour (must stand out from this theme's accent). */
    val alert: Int = 0xFFEF4444.toInt(),
) {
    /** Shown to the user. Themes are never called "bright" or "dark": each one simply stays as it is. */
    val label: String get() = name
}

private fun c(hex: Long) = hex.toInt()

object Palettes {
    val all = listOf(
        Palette(
            id = 0, name = "Cream & Black", dark = false,
            mood = "Minimal, elegant, premium and distraction-free",
            bg = c(0xFFF5EEDC), bg2 = c(0xFFFFF9EF), card = c(0xFFECE2C9), text = c(0xFF151515),
            primary = c(0xFF222222), onPrimary = c(0xFFF5EEDC),
            accent = c(0xFF222222), secondary = c(0xFF9C7F52), highlight = c(0xFFE3D2AE),
            heroA = c(0xFF2A2724), heroB = c(0xFF151413), onHero = c(0xFFF5EEDC),
            brain = c(0xFFF5EEDC), brainDetail = c(0xFF222222), brainGlow = c(0xFFE3D2AE),
            ring = c(0xFFE3D2AE),
        ),
        Palette(
            id = 1, name = "White & Dark Pink", dark = false,
            mood = "Modern, energetic, attractive and friendly",
            bg = c(0xFFFFFFFF), bg2 = c(0xFFFFF7FA), card = c(0xFFFDF0F5), text = c(0xFF2B2B2E),
            primary = c(0xFFC2185B), onPrimary = c(0xFFFFFFFF),
            accent = c(0xFFC2185B), secondary = c(0xFFD9779A), highlight = c(0xFFF8BBD0),
            heroA = c(0xFFC2185B), heroB = c(0xFF7E0F3E), onHero = c(0xFFFFFFFF),
            brain = c(0xFFFDE4EE), brainDetail = c(0xFFC2185B), brainGlow = c(0xFFF8BBD0),
            ring = c(0xFFF8BBD0),
        ),
        Palette(
            id = 2, name = "Black & Red", dark = true,
            mood = "Bold, intense, powerful and focused",
            bg = c(0xFF0D0D0D), bg2 = c(0xFF070707), card = c(0xFF1C1C1C), text = c(0xFFF5F5F5),
            primary = c(0xFFD32F2F), onPrimary = c(0xFFFFFFFF),
            accent = c(0xFFD32F2F), secondary = c(0xFFFF6B6B), highlight = c(0xFF7F1D1D),
            heroA = c(0xFF5C0F0F), heroB = c(0xFF1A0505), onHero = c(0xFFFFFFFF),
            brain = c(0xFFE53935), brainDetail = c(0xFF1A0A0A), brainGlow = c(0xFFFF8A80),
            ring = c(0xFFFF6B6B), alert = c(0xFFFFB300),
        ),
        Palette(
            id = 3, name = "Black & Beige", dark = true,
            mood = "Premium, minimal, luxurious and professional",
            bg = c(0xFF121212), bg2 = c(0xFF0B0B0B), card = c(0xFF242424), text = c(0xFFF3EADF),
            primary = c(0xFFD8C3A5), onPrimary = c(0xFF121212),
            accent = c(0xFFD8C3A5), secondary = c(0xFFBFA98A), highlight = c(0xFF8B7355),
            heroA = c(0xFF2E2A25), heroB = c(0xFF151413), onHero = c(0xFFF3EADF),
            brain = c(0xFFD8C3A5), brainDetail = c(0xFF2A2118), brainGlow = c(0xFFF0E4D2),
            ring = c(0xFFD8C3A5),
        ),
    )

    fun get(id: Int): Palette = all.getOrElse(id) { all[0] }
    fun mix(a: Int, b: Int, t: Float): Int = ColorUtils.blendARGB(a, b, t)
}

/**
 * The BrainWise mascot artwork, one image per theme (res/drawable-nodpi/mascot_*.webp),
 * scaled to fit and centred in whatever bounds it is given.
 */
class BrainLogoDrawable(ctx: Context, p: Palette) : Drawable() {
    private val bmp: Bitmap = cache.getOrPut(p.id) {
        BitmapFactory.decodeResource(ctx.applicationContext.resources, resFor(p.id))
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()

    override fun draw(c: Canvas) {
        val s = minOf(bounds.width(), bounds.height()).toFloat()
        if (s <= 0f) return
        val l = bounds.left + (bounds.width() - s) / 2
        val t = bounds.top + (bounds.height() - s) / 2
        dst.set(l, t, l + s, t + s)
        c.drawBitmap(bmp, null, dst, paint)
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    companion object {
        private val cache = HashMap<Int, Bitmap>()
        fun resFor(id: Int): Int = when (id) {
            1 -> R.drawable.mascot_pink
            2 -> R.drawable.mascot_red
            3 -> R.drawable.mascot_beige
            else -> R.drawable.mascot_cream
        }
    }
}
