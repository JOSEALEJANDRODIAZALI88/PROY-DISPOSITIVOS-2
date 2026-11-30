package com.pacefit.ai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tokens from the user's original resources/estetica kit, not downloaded artist assets. */
object PaceColors {
    val Background = Color(0xFF100C0D)
    val Surface = Color(0xFF1B1517)
    val SurfaceVariant = Color(0xFF261B1E)
    val Coral = Color(0xFFFF5C58)
    val Apricot = Color(0xFFFF9180)
    val OnBackground = Color(0xFFFFF7F5)
    val OnCoral = Color(0xFF190C10)
    val Muted = Color(0xFFB4A3A8)
    val Outline = Color(0xFF39292E)
    val InteractiveOutline = Color(0xFF866571)
    val Success = Color(0xFF91D4B3)
    val Info = Color(0xFF94C6FF)
    val Warning = Color(0xFFFFC68B)
}

val PaceColorScheme = darkColorScheme(
    primary = PaceColors.Coral, onPrimary = PaceColors.OnCoral,
    primaryContainer = Color(0xFF54272D), onPrimaryContainer = PaceColors.OnBackground,
    secondary = PaceColors.Apricot, onSecondary = PaceColors.OnCoral,
    secondaryContainer = Color(0xFF442329), onSecondaryContainer = Color(0xFFFFF4F1),
    tertiary = PaceColors.Info, onTertiary = Color(0xFF0C223B),
    tertiaryContainer = Color(0xFF202A39), onTertiaryContainer = Color(0xFFD9E9FF),
    background = PaceColors.Background, onBackground = PaceColors.OnBackground,
    surface = PaceColors.Surface, onSurface = PaceColors.OnBackground,
    surfaceVariant = PaceColors.SurfaceVariant, onSurfaceVariant = PaceColors.Muted,
    surfaceTint = PaceColors.Coral,
    surfaceDim = PaceColors.Background, surfaceBright = Color(0xFF392A30),
    surfaceContainerLowest = Color(0xFF151013), surfaceContainerLow = PaceColors.Surface,
    surfaceContainer = Color(0xFF21181C), surfaceContainerHigh = PaceColors.SurfaceVariant,
    surfaceContainerHighest = Color(0xFF312329),
    outline = PaceColors.InteractiveOutline, outlineVariant = PaceColors.Outline,
    inverseSurface = PaceColors.OnBackground, inverseOnSurface = PaceColors.Background,
    inversePrimary = Color(0xFF993A3B),
    error = Color(0xFFFFB4AB), onError = Color(0xFF391111),
    errorContainer = Color(0xFF4A2028), onErrorContainer = Color(0xFFFFD2D1),
)

private fun type(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = FontFamily.SansSerif, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val PaceTypography = Typography(
    displayLarge = type(64, 72, FontWeight.Bold), displayMedium = type(56, 64, FontWeight.Bold),
    displaySmall = type(48, 54, FontWeight.Bold),
    headlineLarge = type(32, 40, FontWeight.Bold), headlineMedium = type(27, 34, FontWeight.Bold),
    headlineSmall = type(25, 32, FontWeight.Bold),
    titleLarge = type(20, 28, FontWeight.SemiBold), titleMedium = type(16, 24, FontWeight.SemiBold),
    titleSmall = type(14, 20, FontWeight.SemiBold),
    bodyLarge = type(16, 24), bodyMedium = type(14, 21), bodySmall = type(12, 18),
    labelLarge = type(14, 20, FontWeight.SemiBold), labelMedium = type(12, 18, FontWeight.Medium),
    labelSmall = type(12, 18, FontWeight.Medium),
)

@Composable
fun PaceFitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PaceColorScheme, typography = PaceTypography,
        shapes = Shapes(extraSmall = RoundedCornerShape(13.dp), small = RoundedCornerShape(13.dp),
            medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp)),
        content = content,
    )
}
