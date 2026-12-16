package com.brainwise.app.data

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils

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
 * brain*              = mascot colours, so the lazy brain keeps one identity in every theme.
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
 * The BrainWise mascot: natural folds, raised brows, bright wide-open eyes, rosy cheeks, a
 * cheerful open smile and a small "z" flourish at the top right. Shape and proportions never
 * change; only the three brain colours come from the palette. A detail-coloured outline keeps
 * it readable on any background and at small sizes.
 */
class BrainLogoDrawable(private val p: Palette) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(c: Canvas) {
        val s = minOf(bounds.width(), bounds.height()).toFloat()
        if (s <= 0f) return
        val ox = bounds.left + (bounds.width() - s) / 2
        val oy = bounds.top + (bounds.height() - s) / 2
        fun x(v: Float) = ox + v * s
        fun y(v: Float) = oy + v * s
        val lobes = arrayOf(
            floatArrayOf(.35f, .40f, .25f), floatArrayOf(.65f, .40f, .25f), floatArrayOf(.50f, .60f, .28f),
            floatArrayOf(.30f, .58f, .18f), floatArrayOf(.70f, .58f, .18f),
        )
        val line = .028f * s

        // Stem (accent-coloured on dark themes so it never disappears into the background)
        paint.style = Paint.Style.FILL
        paint.color = if (p.dark) p.secondary else p.brainDetail
        c.drawRoundRect(RectF(x(.44f), y(.78f), x(.56f), y(.93f)), .04f * s, .04f * s, paint)

        // Outline: the same lobes, slightly larger, in the detail colour; the fill covers the inside.
        paint.color = if (p.dark) p.secondary else p.brainDetail
        for (l in lobes) c.drawCircle(x(l[0]), y(l[1]), l[2] * s + line, paint)
        paint.color = p.brain
        for (l in lobes) c.drawCircle(x(l[0]), y(l[1]), l[2] * s, paint)

        // Rosy cheeks
        paint.style = Paint.Style.FILL
        paint.color = p.brainGlow
        paint.alpha = 150
        c.drawCircle(x(.24f), y(.67f), .05f * s, paint)
        c.drawCircle(x(.76f), y(.67f), .05f * s, paint)
        paint.alpha = 255

        // Fold lines across the top of the scalp
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = line
        paint.color = p.brainDetail
        c.drawArc(RectF(x(.22f), y(.18f), x(.46f), y(.40f)), 200f, 160f, false, paint)
        c.drawArc(RectF(x(.54f), y(.18f), x(.78f), y(.40f)), 180f, 160f, false, paint)
        c.drawLine(x(.5f), y(.16f), x(.5f), y(.36f), paint)

        // Side folds: a gentle crease down each temple, so the dome reads as a wrinkled
        // brain all the way round, not just on top.
        paint.strokeWidth = line * 0.8f
        val foldL = Path().apply { moveTo(x(.315f), y(.33f)); quadTo(x(.265f), y(.435f), x(.315f), y(.54f)) }
        val foldR = Path().apply { moveTo(x(.685f), y(.33f)); quadTo(x(.735f), y(.435f), x(.685f), y(.54f)) }
        c.drawPath(foldL, paint)
        c.drawPath(foldR, paint)

        // Brows: a quick confident arch, not a hooded lid
        paint.strokeWidth = line * 0.85f
        c.drawArc(RectF(x(.30f), y(.43f), x(.46f), y(.49f)), 200f, 140f, false, paint)
        c.drawArc(RectF(x(.54f), y(.43f), x(.70f), y(.49f)), 180f, 140f, false, paint)

        // Bright, wide-open eyes: white eyeball, dark outline, big pupil, a sparkle of light
        for (cx in floatArrayOf(.38f, .62f)) {
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            c.drawCircle(x(cx), y(.58f), .082f * s, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = line * 0.6f
            paint.color = p.brainDetail
            c.drawCircle(x(cx), y(.58f), .082f * s, paint)
            paint.style = Paint.Style.FILL
            paint.color = 0xFF1B1B1B.toInt()
            c.drawCircle(x(cx), y(.59f), .034f * s, paint)
            paint.color = Color.WHITE
            c.drawCircle(x(cx - .02f), y(.575f), .013f * s, paint)
        }

        // Cheerful open smile
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = line * 1.1f
        paint.color = p.brainDetail
        c.drawArc(RectF(x(.40f), y(.655f), x(.62f), y(.775f)), 15f, 150f, false, paint)

        // Little "z": the one wink at its old sleepy self
        paint.style = Paint.Style.FILL
        paint.color = if (p.dark) p.brainGlow else p.brainDetail
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = .14f * s
        c.drawText("z", x(.82f), y(.17f), paint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
