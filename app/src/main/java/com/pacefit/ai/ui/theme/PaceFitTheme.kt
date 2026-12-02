package com.pacefit.ai.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pacefit.ai.R

object PaceColors {
    val Background = Color.Black
    val SecondaryBackground = Color(0xFF080808)
    val Surface = Color(0xFF171717)
    val SurfaceVariant = Color(0xFF202020)
    val Red = Color(0xFFFF0808)
    val ActionRed = Color(0xFFE60000)
    val DeepRed = Color(0xFF800D05)
    val Burgundy = Color(0xFF310703)
    val Accent = Color(0xFFFF665B)
    val LightSurface = Color(0xFFFAFAFA)
    val OnBackground = Color.White
    val Muted = Color(0xFFA7A7A7)
    val Disabled = Color(0xFF666666)
    val Outline = Color(0xFF292929)
    val InteractiveOutline = Color(0xFF747474)
    val Success = Color(0xFF91D4B3)
    val Info = Color(0xFF94C6FF)
    val Warning = Color(0xFFFFC68B)

    // Compatibilidad para vistas del módulo Integrante 3
    val Coral = Color(0xFFFF5C58)
    val Apricot = Color(0xFFFF9180)
    val OnCoral = Color(0xFF190C10)
}

val PaceColorScheme = darkColorScheme(
    primary = PaceColors.Accent, onPrimary = PaceColors.Background,
    primaryContainer = PaceColors.Burgundy, onPrimaryContainer = PaceColors.OnBackground,
    secondary = PaceColors.Muted, onSecondary = PaceColors.Background,
    secondaryContainer = PaceColors.SurfaceVariant, onSecondaryContainer = PaceColors.OnBackground,
    tertiary = PaceColors.Info, onTertiary = Color(0xFF0C223B),
    tertiaryContainer = Color(0xFF202A39), onTertiaryContainer = Color(0xFFD9E9FF),
    background = PaceColors.Background, onBackground = PaceColors.OnBackground,
    surface = PaceColors.Surface, onSurface = PaceColors.OnBackground,
    surfaceVariant = PaceColors.SurfaceVariant, onSurfaceVariant = PaceColors.Muted,
    surfaceTint = Color.Transparent,
    surfaceDim = PaceColors.Background, surfaceBright = PaceColors.Outline,
    surfaceContainerLowest = PaceColors.SecondaryBackground, surfaceContainerLow = PaceColors.Surface,
    surfaceContainer = PaceColors.Surface, surfaceContainerHigh = PaceColors.SurfaceVariant,
    surfaceContainerHighest = PaceColors.Outline,
    outline = PaceColors.InteractiveOutline, outlineVariant = PaceColors.Outline,
    inverseSurface = PaceColors.OnBackground, inverseOnSurface = PaceColors.Background,
    inversePrimary = PaceColors.DeepRed,
    error = Color(0xFFFFB4AB), onError = Color(0xFF391111),
    errorContainer = Color(0xFF4A2028), onErrorContainer = Color(0xFFFFD2D1),
)

private val Manrope = FontFamily(
    Font(R.font.manrope_light, FontWeight.Light),
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
)

private fun type(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Manrope, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val PaceTypography = Typography(
    displayLarge = type(64, 72, FontWeight.Light), displayMedium = type(56, 64, FontWeight.Light),
    displaySmall = type(48, 54, FontWeight.Light),
    headlineLarge = type(30, 38, FontWeight.Medium), headlineMedium = type(28, 36, FontWeight.Medium),
    headlineSmall = type(26, 34, FontWeight.Medium),
    titleLarge = type(20, 28, FontWeight.Medium), titleMedium = type(16, 24, FontWeight.Medium),
    titleSmall = type(14, 20, FontWeight.SemiBold),
    bodyLarge = type(16, 24), bodyMedium = type(14, 21), bodySmall = type(12, 18),
    labelLarge = type(14, 20, FontWeight.SemiBold), labelMedium = type(12, 18, FontWeight.Medium),
    labelSmall = type(12, 18, FontWeight.Medium),
)

@Composable
fun PaceFitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PaceColorScheme, typography = PaceTypography,
        shapes = Shapes(extraSmall = RoundedCornerShape(14.dp), small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(28.dp)),
        content = content,
    )
}