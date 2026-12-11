package com.brainwise.app.ui

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.brainwise.app.data.Palette
import com.brainwise.app.data.Palettes

val Red = Color(0xFFEF4444)

/** Semantic colours. *Text variants are tuned for readable contrast on that theme's surfaces. */
@Immutable
data class Extras(
    val success: Color, val warning: Color, val info: Color, val danger: Color,
    val successText: Color, val warningText: Color, val infoText: Color, val dangerText: Color,
    val heroA: Color, val heroB: Color,
)

val LocalPalette = staticCompositionLocalOf { Palettes.all[0] }
val LocalExtras = staticCompositionLocalOf {
    Extras(Color(0xFF36C98F), Color(0xFFFFAD5C), Color(0xFF38D9E6), Red, Color(0xFF0F7A55), Color(0xFF9A4A00), Color(0xFF0B7A85), Color(0xFFB91C1C), Color(0xFF1E6FF0), Color(0xFF0A3A8A))
}

/** themeId picks one of four palettes. It never looks at the phone's own dark/light setting. */
@Composable
fun BrainWiseTheme(themeId: Int, content: @Composable () -> Unit) {
    val p: Palette = Palettes.get(themeId)
    val dark = p.dark
    fun c(i: Int) = Color(i)
    fun m(a: Int, b: Int, t: Float) = Color(Palettes.mix(a, b, t))
    val onBg = c(p.text)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c(p.primary), onPrimary = c(p.onPrimary),
        primaryContainer = m(p.card, p.primary, 0.30f), onPrimaryContainer = onBg,
        secondary = c(p.secondary), onSecondary = if (dark) Color(0xFF06201A) else Color(0xFF1B1B2B),
        secondaryContainer = m(p.card, p.secondary, 0.35f), onSecondaryContainer = onBg,
        tertiary = c(p.secondary), onTertiary = if (dark) Color(0xFF06201A) else Color(0xFF1B1B2B),
        background = c(p.bg), onBackground = onBg,
        surface = c(p.card), onSurface = onBg,
        surfaceVariant = m(p.card, p.primary, 0.10f), onSurfaceVariant = m(p.text, p.bg, 0.35f),
        error = Red, outline = m(p.bg, p.text, 0.22f),
    )
    val extras = Extras(
        success = Color(0xFF36C98F), warning = Color(0xFFFFAD5C), info = c(p.secondary), danger = Red,
        successText = if (dark) Color(0xFF36C98F) else Color(0xFF0F7A55),
        warningText = if (dark) Color(0xFFFFAD5C) else Color(0xFF9A4A00),
        infoText = if (dark) c(p.secondary) else m(p.primary, android.graphics.Color.BLACK, 0.2f),
        dangerText = if (dark) Color(0xFFFF7B7B) else Color(0xFFB91C1C),
        heroA = m(p.primary, android.graphics.Color.BLACK, 0.30f),
        heroB = m(p.primary, android.graphics.Color.BLACK, 0.60f),
    )
    val view = LocalView.current
    SideEffect {
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        val ic = WindowCompat.getInsetsController(w, view)
        ic.isAppearanceLightStatusBars = !dark
        ic.isAppearanceLightNavigationBars = !dark
    }
    CompositionLocalProvider(LocalPalette provides p, LocalExtras provides extras) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
