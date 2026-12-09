package com.nogorpay.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Deep emerald ground, one luminous accent. Colour carries meaning:
 * accent = healthy / verified, warn = needs a look, bad = broken.
 */
@Immutable
class Palette(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val ok: Color,
    val warn: Color,
    val bad: Color,
    val dark: Boolean,
)

val DarkPalette = Palette(
    bg = Color(0xFF07221B), surface = Color(0xFF0E3027), surface2 = Color(0xFF16453A), border = Color(0xFF1D4A3E),
    text = Color(0xFFF2FBF7), muted = Color(0xFF8DB5A6), accent = Color(0xFF2FE0A0), onAccent = Color(0xFF04251B),
    ok = Color(0xFF2FE0A0), warn = Color(0xFFFFB547), bad = Color(0xFFFF8A80), dark = true,
)

val LightPalette = Palette(
    bg = Color(0xFFF3F8F5), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFE4F0EA), border = Color(0xFFD5E3DC),
    text = Color(0xFF0B1F18), muted = Color(0xFF55706A), accent = Color(0xFF0F6E4D), onAccent = Color(0xFFFFFFFF),
    ok = Color(0xFF0A7A52), warn = Color(0xFF8A5200), bad = Color(0xFFB3261E), dark = false,
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

private val Type = Typography(
    displayLarge = TextStyle(
        fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.SemiBold,
        letterSpacing = (-2).sp, fontFeatureSettings = "tnum",
    ),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun NogorTheme(content: @Composable () -> Unit) {
    val p = if (isSystemInDarkTheme()) DarkPalette else LightPalette
    val scheme = if (p.dark) {
        darkColorScheme(
            primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
            surface = p.surface, onSurface = p.text, onSurfaceVariant = p.muted, outline = p.border, error = p.bad,
        )
    } else {
        lightColorScheme(
            primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
            surface = p.surface, onSurface = p.text, onSurfaceVariant = p.muted, outline = p.border, error = p.bad,
        )
    }
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = Type, content = content)
    }
}
