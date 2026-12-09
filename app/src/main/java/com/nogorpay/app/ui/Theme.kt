package com.nogorpay.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Same tokens as the website.
val Ok = Color(0xFF4CA585)
val Bad = Color(0xFFC9665D)
val Muted = Color(0xFF8D929A)
val Border = Color(0xFF272A2F)

private val Colors = darkColorScheme(
    primary = Color(0xFF2F6F5E),
    onPrimary = Color(0xFFF2F3F4),
    background = Color(0xFF0E0F11),
    onBackground = Color(0xFFE6E7E9),
    surface = Color(0xFF15171A),
    onSurface = Color(0xFFE6E7E9),
    onSurfaceVariant = Muted,
    outline = Border,
    error = Bad,
)

private val Type = Typography(
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun NogorTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
}
