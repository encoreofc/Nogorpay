package com.nogorpay.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Tonal system in the Material 3 manner: a quiet ground, one calm primary, and containers that
 * carry meaning. Green = working, amber = look at this, red = broken. Nothing is decoration.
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
    val accentContainer: Color,
    val onAccentContainer: Color,
    val ok: Color,
    val warn: Color,
    val warnContainer: Color,
    val onWarnContainer: Color,
    val bad: Color,
    val badContainer: Color,
    val onBadContainer: Color,
    val dark: Boolean,
)

val DarkPalette = Palette(
    bg = Color(0xFF0F1511), surface = Color(0xFF19201C), surface2 = Color(0xFF232B26), border = Color(0xFF313B35),
    text = Color(0xFFE1E8E2), muted = Color(0xFF9BA79F),
    accent = Color(0xFF7FDBA9), onAccent = Color(0xFF003822),
    accentContainer = Color(0xFF0B4F33), onAccentContainer = Color(0xFFC8EFD9),
    ok = Color(0xFF7FDBA9),
    warn = Color(0xFFF2C060), warnContainer = Color(0xFF4A3500), onWarnContainer = Color(0xFFFFDDA8),
    bad = Color(0xFFFFB4A9), badContainer = Color(0xFF5C1A14), onBadContainer = Color(0xFFFFDAD5),
    dark = true,
)

val LightPalette = Palette(
    bg = Color(0xFFF7FAF7), surface = Color(0xFFEDF2EE), surface2 = Color(0xFFE1E9E3), border = Color(0xFFD0DAD3),
    text = Color(0xFF181D1A), muted = Color(0xFF59645D),
    accent = Color(0xFF1B6B4B), onAccent = Color(0xFFFFFFFF),
    accentContainer = Color(0xFFC8EFD9), onAccentContainer = Color(0xFF002114),
    ok = Color(0xFF17603F),
    warn = Color(0xFF7A5200), warnContainer = Color(0xFFFFDDA8), onWarnContainer = Color(0xFF271900),
    bad = Color(0xFFB3261E), badContainer = Color(0xFFFADCD8), onBadContainer = Color(0xFF410002),
    dark = false,
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

private val Type = Typography(
    displayLarge = TextStyle(
        fontSize = 48.sp, lineHeight = 56.sp, fontWeight = FontWeight.SemiBold,
        letterSpacing = (-1).sp, fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun NogorTheme(content: @Composable () -> Unit) {
    val p = if (isSystemInDarkTheme()) DarkPalette else LightPalette
    val scheme = if (p.dark) {
        darkColorScheme(
            primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.accentContainer, onPrimaryContainer = p.onAccentContainer,
            secondaryContainer = p.accentContainer, onSecondaryContainer = p.onAccentContainer,
            surfaceContainer = p.surface, surfaceContainerHigh = p.surface2, surfaceContainerHighest = p.surface2, background = p.bg, onBackground = p.text,
            surface = p.surface, onSurface = p.text, onSurfaceVariant = p.muted, outline = p.border, error = p.bad,
        )
    } else {
        lightColorScheme(
            primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.accentContainer, onPrimaryContainer = p.onAccentContainer,
            secondaryContainer = p.accentContainer, onSecondaryContainer = p.onAccentContainer,
            surfaceContainer = p.surface, surfaceContainerHigh = p.surface2, surfaceContainerHighest = p.surface2, background = p.bg, onBackground = p.text,
            surface = p.surface, onSurface = p.text, onSurfaceVariant = p.muted, outline = p.border, error = p.bad,
        )
    }
    val view = LocalView.current
    val context = LocalContext.current
    val haptics = remember(view) { Haptics(view, context.getSharedPreferences("nogorpay_ui", Context.MODE_PRIVATE)) }
    CompositionLocalProvider(LocalPalette provides p, LocalHaptics provides haptics) {
        MaterialTheme(colorScheme = scheme, typography = Type, content = content)
    }
}
