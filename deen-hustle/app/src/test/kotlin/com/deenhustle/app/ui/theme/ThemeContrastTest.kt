package com.deenhustle.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG 2.1 contrast for every text pair the theme defines (design §1). Never loosen: fix the token. */
class ThemeContrastTest {
    private fun ratio(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private val failures = mutableListOf<String>()
    private fun check(name: String, fg: Color, bg: Color, min: Double = 4.5) {
        val r = ratio(fg, bg)
        if (r < min) failures += "%s: %.2f < %.1f".format(name, r, min)
    }

    private fun scheme(label: String, s: ColorScheme, extra: ExtraColors) {
        val surfaces = mapOf(
            "background" to s.background, "surface" to s.surface, "surfaceVariant" to s.surfaceVariant,
            "containerLowest" to s.surfaceContainerLowest, "containerLow" to s.surfaceContainerLow,
            "container" to s.surfaceContainer, "containerHigh" to s.surfaceContainerHigh, "containerHighest" to s.surfaceContainerHighest,
        )
        surfaces.forEach { (n, bg) ->
            check("$label onSurface/$n", s.onSurface, bg)
            check("$label onSurfaceVariant/$n", s.onSurfaceVariant, bg)
            check("$label primary-as-text/$n", s.primary, bg)
            check("$label tertiary-as-text/$n", s.tertiary, bg)
            check("$label accentText/$n", extra.accentText, bg)
            check("$label outline/$n", s.outline, bg, min = 3.0) // non-text UI boundary
        }
        check("$label onBackground", s.onBackground, s.background)
        check("$label onPrimary", s.onPrimary, s.primary)
        check("$label onPrimaryContainer", s.onPrimaryContainer, s.primaryContainer)
        check("$label onSecondary", s.onSecondary, s.secondary)
        check("$label onSecondaryContainer", s.onSecondaryContainer, s.secondaryContainer)
        check("$label onTertiary", s.onTertiary, s.tertiary)
        check("$label onTertiaryContainer", s.onTertiaryContainer, s.tertiaryContainer)
        check("$label onError", s.onError, s.error)
        check("$label onCalculated", extra.onCalculated, extra.calculated)
    }

    @Test
    fun everyThemeTextPairMeetsAA() {
        scheme("light", LightColors, LightExtra)
        scheme("dark", DarkColors, DarkExtra)
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun heroTextIsReadableOnEverySky() {
        PrayerSkies.all.forEach { (prayer, sky) ->
            val hero = sky.heroColors()
            // Sky stops plus everything drawn under the scrim: the gold sun/moon/glow and ivory stars.
            val stops = sky.stops + DhColors.Gold400 + (if (sky.stars > 0) listOf(DhColors.Ivory50) else emptyList())
            stops.forEach { stop ->
                val bg = hero.scrim.copy(alpha = sky.heroScrim).compositeOver(stop)
                check("hero text on $prayer", hero.text, bg)
                check("hero secondary on $prayer", hero.secondary, bg)
                check("hero accent on $prayer", hero.accent, bg)
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun goldIsNeverTextOnLight() {
        assertNotEquals(DhColors.Gold400, LightExtra.accentText)
        assertNotEquals(DhColors.Gold400, LightColors.tertiary)
        assertTrue(ratio(DhColors.Gold400, DhColors.Ivory50) < 4.5) // documents why
    }

    @Test
    fun tokenTableMatchesTheDesignDoc() {
        // Spot-check the measured values in design/IMAGE_PROMPTS.md §1.
        assertEquals(16.8, ratio(DhColors.Ivory50, DhColors.Ink950), 0.05)
        assertEquals(4.56, ratio(DhColors.GoldInk, DhColors.Ivory50), 0.05)
        assertEquals(8.31, ratio(DhColors.EmeraldBright, DhColors.Ink950), 0.05)
    }

    @Test
    fun skiesShareOneHorizonAndCoverEveryPrayer() {
        assertEquals(6, PrayerSkies.all.size)
        PrayerSkies.all.values.forEach { assertTrue(it.bodyY <= SkyPalette.HORIZON) }
    }
}
