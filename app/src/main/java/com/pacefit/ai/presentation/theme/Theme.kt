package com.pacefit.ai.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Tokens from PaceFit Studio design system
val PaceBg = Color(0xFF100C0D)
val PaceSurface = Color(0xFF1B1517)
val PaceSurface2 = Color(0xFF261B1E)
val PacePrimary = Color(0xFFFF5C58)
val PaceAccent = Color(0xFFFF9180)
val PaceOnBg = Color(0xFFFFF7F5)
val PaceMuted = Color(0xFFB4A3A8)
val PaceOutline = Color(0xFF39292E)
val PaceSuccess = Color(0xFF91D4B3)
val PaceInfo = Color(0xFF94C6FF)
val PaceWarning = Color(0xFFFFC68B)

private val DarkColorScheme = darkColorScheme(
    primary = PacePrimary,
    onPrimary = Color(0xFF190C10),
    secondary = PaceAccent,
    background = PaceBg,
    surface = PaceSurface,
    surfaceVariant = PaceSurface2,
    onBackground = PaceOnBg,
    onSurface = PaceOnBg,
    onSurfaceVariant = PaceMuted,
    outline = PaceOutline,
    error = PacePrimary
)

@Composable
fun PaceFitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography(
            headlineLarge = TextStyle(
                fontWeight = FontWeight.Bold,
                fontSize = 27.sp,
                color = PaceOnBg
            ),
            headlineMedium = TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 22.sp,
                color = PaceOnBg
            ),
            titleLarge = TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                color = PaceOnBg
            ),
            bodyLarge = TextStyle(fontSize = 14.sp, color = PaceOnBg),
            bodyMedium = TextStyle(fontSize = 13.sp, color = PaceMuted),
            labelLarge = TextStyle(fontSize = 12.sp, color = PaceMuted)
        ),
        content = content
    )
}
