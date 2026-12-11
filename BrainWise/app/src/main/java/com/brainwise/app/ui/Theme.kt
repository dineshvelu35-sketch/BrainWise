package com.brainwise.app.ui

import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import com.brainwise.app.R
import com.brainwise.app.data.Palette
import com.brainwise.app.data.Palettes
import com.brainwise.app.data.keepThemeColours

val Red = Color(0xFFEF4444)

/** Semantic colours. *Text variants are tuned for readable contrast on that theme's surfaces. */
@Immutable
data class Extras(
    val success: Color, val warning: Color, val info: Color, val danger: Color,
    val successText: Color, val warningText: Color, val infoText: Color, val dangerText: Color,
    val heroA: Color, val heroB: Color, val onHero: Color,
    val ring: Color, val over: Color,
)

val LocalPalette = staticCompositionLocalOf { Palettes.all[0] }
val LocalExtras = staticCompositionLocalOf { extrasFor(Palettes.all[0]) }

private fun extrasFor(p: Palette): Extras {
    val dark = p.dark
    return Extras(
        success = Color(0xFF36C98F), warning = Color(0xFFFFAD5C), info = Color(p.secondary), danger = Red,
        successText = if (dark) Color(0xFF5EDCA8) else Color(0xFF0F7A55),
        warningText = if (dark) Color(0xFFFFB870) else Color(0xFF9A4A00),
        infoText = if (dark) Color(p.secondary) else Color(Palettes.mix(p.secondary, android.graphics.Color.BLACK, 0.35f)),
        dangerText = if (dark) Color(0xFFFF8A8A) else Color(0xFFB91C1C),
        heroA = Color(p.heroA), heroB = Color(p.heroB), onHero = Color(p.onHero),
        ring = Color(p.ring), over = Color(p.alert),
    )
}

/** Splash style for each theme id (Android 13+ remembers it for the next cold start). */
fun splashStyleFor(themeId: Int): Int = when (themeId) {
    1 -> R.style.Theme_BrainWise_Starting_Pink
    2 -> R.style.Theme_BrainWise_Starting_Red
    3 -> R.style.Theme_BrainWise_Starting_Beige
    else -> R.style.Theme_BrainWise_Starting
}

/**
 * themeId picks one of four fixed palettes. Bright stays bright and dark stays dark:
 * this deliberately never calls isSystemInDarkTheme() and never uses dynamic colour.
 */
@Composable
fun BrainWiseTheme(themeId: Int, content: @Composable () -> Unit) {
    val p: Palette = Palettes.get(themeId)
    val dark = p.dark
    fun c(i: Int) = Color(i)
    fun m(a: Int, b: Int, t: Float) = Color(Palettes.mix(a, b, t))
    fun on(bgc: Int) = if (Color(bgc).luminance() > 0.45f) Color(0xFF151515) else Color(0xFFFFFBF2)
    val onBg = c(p.text)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c(p.primary), onPrimary = c(p.onPrimary),
        primaryContainer = m(p.card, p.primary, 0.22f), onPrimaryContainer = onBg,
        inversePrimary = c(p.accent),
        secondary = c(p.secondary), onSecondary = on(p.secondary),
        secondaryContainer = m(p.card, p.highlight, 0.55f), onSecondaryContainer = onBg,
        tertiary = c(p.highlight), onTertiary = on(p.highlight),
        tertiaryContainer = m(p.card, p.highlight, 0.35f), onTertiaryContainer = onBg,
        background = c(p.bg), onBackground = onBg,
        surface = c(p.card), onSurface = onBg,
        surfaceVariant = m(p.card, p.text, 0.08f), onSurfaceVariant = m(p.text, p.bg, 0.30f),
        surfaceTint = Color.Transparent,
        surfaceBright = c(p.bg2), surfaceDim = m(p.card, p.text, 0.05f),
        surfaceContainerLowest = c(p.bg2), surfaceContainerLow = m(p.bg, p.card, 0.5f),
        surfaceContainer = c(p.card), surfaceContainerHigh = m(p.card, p.text, 0.04f),
        surfaceContainerHighest = m(p.card, p.text, 0.08f),
        inverseSurface = onBg, inverseOnSurface = c(p.bg),
        error = Red, onError = Color.White,
        outline = m(p.bg, p.text, 0.30f), outlineVariant = m(p.bg, p.text, 0.15f),
        scrim = Color.Black,
    )
    val view = LocalView.current
    // Runs once per theme change (not on every recomposition).
    LaunchedEffect(p.id) {
        val act = view.context as? ComponentActivity ?: return@LaunchedEffect
        // Status + navigation bar icons follow the chosen theme, not the phone setting.
        val bars = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        act.enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        act.window.setBackgroundDrawable(ColorDrawable(p.bg))
        act.window.decorView.keepThemeColours()
        if (Build.VERSION.SDK_INT >= 33) {
            try { act.splashScreen.setSplashScreenTheme(splashStyleFor(p.id)) } catch (_: Exception) { }
        }
    }
    CompositionLocalProvider(LocalPalette provides p, LocalExtras provides extrasFor(p)) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
