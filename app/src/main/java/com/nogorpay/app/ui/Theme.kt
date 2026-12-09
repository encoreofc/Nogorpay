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

/** Same tokens as the website: neutral surfaces, one restrained accent, hairline borders. */
@Immutable
class Palette(
    val bg: Color,
    val surface: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val ok: Color,
    val bad: Color,
    val dark: Boolean,
)

val DarkPalette = Palette(
    bg = Color(0xFF0E0F11), surface = Color(0xFF15171A), border = Color(0xFF272A2F),
    text = Color(0xFFE6E7E9), muted = Color(0xFF8D929A), accent = Color(0xFF2F6F5E),
    onAccent = Color(0xFFF2F3F4), ok = Color(0xFF4CA585), bad = Color(0xFFC9665D), dark = true,
)

val LightPalette = Palette(
    bg = Color(0xFFF6F7F8), surface = Color(0xFFFFFFFF), border = Color(0xFFDCDFE3),
    text = Color(0xFF15171A), muted = Color(0xFF5E656E), accent = Color(0xFF2F6F5E),
    onAccent = Color(0xFFFFFFFF), ok = Color(0xFF2A7A5C), bad = Color(0xFFB3453C), dark = false,
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

private val Type = Typography(
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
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
