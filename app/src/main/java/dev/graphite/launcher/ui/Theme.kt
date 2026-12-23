package dev.graphite.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.graphite.launcher.Accent
import dev.graphite.launcher.Settings

/** The graphite palette: near-black neutrals with one sharp accent. */
object G {
    val Bg0 = Color(0xFF07090C)
    val Bg1 = Color(0xFF0E1217)
    val Surface = Color(0xFF141920)
    val SurfaceHi = Color(0xFF1B212A)
    val Outline = Color(0x16FFFFFF)
    val Glass = Color(0x0FFFFFFF)
    val Text = Color(0xFFF1F4F8)
    val TextDim = Color(0xFF98A2B3)
    val TextFaint = Color(0xFF5F6978)
    val Danger = Color(0xFFFF6B6B)
}

val Accent.color: Color get() = Color(argb)

val LocalSettings = staticCompositionLocalOf { Settings() }

@Composable
fun GraphiteTheme(accent: Accent, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent.color,
            onPrimary = Color(0xFF05070A),
            secondary = accent.color,
            background = G.Bg0,
            onBackground = G.Text,
            surface = G.Surface,
            onSurface = G.Text,
            surfaceVariant = G.SurfaceHi,
            onSurfaceVariant = G.TextDim,
            surfaceContainerLow = G.Surface,
            surfaceContainer = G.Surface,
            surfaceContainerHigh = G.SurfaceHi,
            surfaceContainerHighest = G.SurfaceHi,
            outline = G.TextFaint,
            outlineVariant = G.Outline,
        ),
        content = content,
    )
}
