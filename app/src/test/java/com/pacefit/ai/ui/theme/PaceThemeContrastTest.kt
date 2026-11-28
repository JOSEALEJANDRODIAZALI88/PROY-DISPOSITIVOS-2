package com.pacefit.ai.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Palette checks, not a claim that all device/TalkBack acceptance has been performed. */
class PaceThemeContrastTest {
    private fun contrast(first: Color, second: Color): Double {
        val a = first.luminance().toDouble()
        val b = second.luminance().toDouble()
        return (maxOf(a, b) + .05) / (minOf(a, b) + .05)
    }

    private fun readable(text: Color, backgrounds: List<Color>, minimum: Double = 4.5) {
        backgrounds.forEach { background ->
            assertTrue("Contrast ${contrast(text, background)} is below $minimum",
                contrast(text, background) >= minimum)
        }
    }

    @Test fun backgroundIsDarkAndPrimaryRemainsCoral() {
        assertTrue(PaceColors.Background.luminance() < .02f)
        assertTrue(PaceColorScheme.primary == Color(0xFFFF5C58))
    }

    @Test fun bodyTextIsReadableOnCardsAndEveryHeroGradientStop() {
        readable(PaceColors.OnBackground, listOf(PaceColors.Background, PaceColors.Surface,
            PaceColors.SurfaceVariant, Color(0xFF8D2D35), Color(0xFF4C202A), Color(0xFF28161C)))
    }

    @Test fun secondaryCopyRemainsReadableOnNeutralSurfaces() {
        readable(PaceColors.Muted, listOf(PaceColors.Background, PaceColors.Surface,
            PaceColors.SurfaceVariant))
    }

    @Test fun primaryButtonUsesDarkTextReadableOnBothCoralGradientStops() {
        readable(PaceColors.OnCoral, listOf(Color(0xFFFF7A69), Color(0xFFED4B50), PaceColors.Coral))
    }

    @Test fun errorAndSelectedChipTextIsReadable() {
        readable(PaceColorScheme.onErrorContainer, listOf(PaceColorScheme.errorContainer))
        readable(Color(0xFFFFF4F1), listOf(Color(0xFF743236)))
        readable(Color(0xFFF4D3D0), listOf(Color(0xFF40262C)))
    }

    @Test fun interactiveOutlinesHaveNonTextContrast() {
        readable(PaceColors.InteractiveOutline, listOf(PaceColors.Surface,
            PaceColors.SurfaceVariant), minimum = 3.0)
    }
}
