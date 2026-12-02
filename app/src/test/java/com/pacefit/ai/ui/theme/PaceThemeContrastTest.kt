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

    @Test fun brandingUsesBlackAndRed() {
        assertTrue(PaceColors.Background == Color.Black)
        assertTrue(PaceColors.Red == Color(0xFFFF0808))
    }

    @Test fun bodyTextIsReadableOnCardsAndEveryHeroGradientStop() {
        readable(PaceColors.OnBackground, listOf(PaceColors.Background, PaceColors.Surface,
            PaceColors.SurfaceVariant, PaceColors.Burgundy, PaceColors.DeepRed))
        readable(PaceColors.SurfaceVariant, listOf(PaceColors.LightSurface))
    }

    @Test fun secondaryCopyRemainsReadableOnNeutralSurfaces() {
        readable(PaceColors.Muted, listOf(PaceColors.Background, PaceColors.Surface,
            PaceColors.SurfaceVariant))
    }

    @Test fun primaryButtonAndAccentTextMeetContrast() {
        readable(PaceColors.OnBackground, listOf(PaceColors.ActionRed))
        readable(PaceColors.Accent, listOf(PaceColors.Background, PaceColors.Surface, PaceColors.SurfaceVariant))
    }

    @Test fun errorAndSelectedChipTextIsReadable() {
        readable(PaceColorScheme.onErrorContainer, listOf(PaceColorScheme.errorContainer))
        readable(PaceColors.OnBackground, listOf(PaceColors.Burgundy, PaceColors.SurfaceVariant))
    }

    @Test fun interactiveOutlinesHaveNonTextContrast() {
        readable(PaceColors.InteractiveOutline, listOf(PaceColors.Surface,
            PaceColors.SurfaceVariant), minimum = 3.0)
    }
}
