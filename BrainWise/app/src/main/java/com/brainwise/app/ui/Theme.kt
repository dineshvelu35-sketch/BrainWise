package com.brainwise.app.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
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

val Indigo = Color(0xFF6255E7)
val Purple = Color(0xFFA78BFA)
val Cyan = Color(0xFF38D9E6)
val Green = Color(0xFF36C98F)
val Orange = Color(0xFFFFAD5C)
val Red = Color(0xFFEF4444)

/** Fill colours are the brand colours; *Text variants are darkened for WCAG AA on light surfaces. */
@Immutable
data class Extras(
    val success: Color, val warning: Color, val info: Color, val danger: Color,
    val successText: Color, val warningText: Color, val infoText: Color, val dangerText: Color,
)

val LocalExtras = staticCompositionLocalOf {
    Extras(Green, Orange, Cyan, Red, Green, Orange, Cyan, Red)
}

@Composable
fun BrainWiseTheme(mode: Int, content: @Composable () -> Unit) {
    val dark = when (mode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val scheme = if (dark) darkColorScheme(
        primary = Indigo, onPrimary = Color.White,
        primaryContainer = Color(0xFF3B3399), onPrimaryContainer = Color(0xFFE4E1FF),
        secondary = Purple, onSecondary = Color(0xFF1A1033),
        secondaryContainer = Color(0xFF3A3560), onSecondaryContainer = Color(0xFFEDE9FF),
        tertiary = Cyan, onTertiary = Color(0xFF00363B),
        background = Color(0xFF11111B), onBackground = Color(0xFFEDEDF7),
        surface = Color(0xFF1E1E2E), onSurface = Color(0xFFEDEDF7),
        surfaceVariant = Color(0xFF2A2A3D), onSurfaceVariant = Color(0xFFB9B9CF),
        error = Red, outline = Color(0xFF45455F),
    ) else lightColorScheme(
        primary = Indigo, onPrimary = Color.White,
        primaryContainer = Color(0xFFE4E1FF), onPrimaryContainer = Color(0xFF1E1470),
        secondary = Color(0xFF7C5CE0), onSecondary = Color.White,
        secondaryContainer = Color(0xFFE9E4FF), onSecondaryContainer = Color(0xFF2A1A66),
        tertiary = Color(0xFF0B7A85), onTertiary = Color.White,
        background = Color(0xFFF7F7FC), onBackground = Color(0xFF1B1B2B),
        surface = Color.White, onSurface = Color(0xFF1B1B2B),
        surfaceVariant = Color(0xFFEDEDF7), onSurfaceVariant = Color(0xFF55556B),
        error = Red, outline = Color(0xFFCFCFE0),
    )
    val extras = if (dark) Extras(Green, Orange, Cyan, Red, Green, Orange, Cyan, Color(0xFFFF7B7B))
    else Extras(Green, Orange, Cyan, Red, Color(0xFF0F7A55), Color(0xFF9A4A00), Color(0xFF0B7A85), Color(0xFFB91C1C))

    val view = LocalView.current
    SideEffect {
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        val c = WindowCompat.getInsetsController(w, view)
        c.isAppearanceLightStatusBars = !dark
        c.isAppearanceLightNavigationBars = !dark
    }
    CompositionLocalProvider(LocalExtras provides extras) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
