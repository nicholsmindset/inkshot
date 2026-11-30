package com.deenhustle.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.deenhustle.app.core.Prayer

/**
 * Deen Hustle design tokens (design/IMAGE_PROMPTS.md §1, v2). The single source for colour: screens use
 * MaterialTheme roles built from these, never raw hex. `ThemeContrastTest` checks every text pair.
 */
object DhColors {
    val Emerald900 = Color(0xFF0F3D2E) // brand primary, icon base, dark hero
    val Emerald600 = Color(0xFF1F7A5A) // buttons and fills (light theme)
    val EmeraldBright = Color(0xFF5FBF95) // emerald as text/icons on dark
    val Gold400 = Color(0xFFD4A853) // signature accent; never text on light surfaces
    val GoldInk = Color(0xFF8A6A1F) // gold as text on light surfaces
    val Ivory50 = Color(0xFFF7F3EA) // light background
    val Ink950 = Color(0xFF0E1412) // dark background
    val Teal900 = Color(0xFF12343B) // dark cards, night gradients
    val Mist300 = Color(0xFFA9B8B1) // secondary text on dark, dividers
    /** Secondary text on light surfaces (from the v2 light layout block). */
    val Slate600 = Color(0xFF4A5A54)
    val White = Color(0xFFFFFFFF)
}

/** How a prayer period's sky is drawn (§1 "prayer-time light system"): gradient top → horizon, then the sun/moon. */
enum class SkyBody { SUN_BELOW, HALF_SUN, SUN, CRESCENT }

data class SkyPalette(
    val stops: List<Color>,
    val body: SkyBody,
    /** Sun/moon centre: x as a fraction of width; y as a fraction of height (horizon at [HORIZON]). */
    val bodyX: Float,
    val bodyY: Float,
    val stars: Int = 0,
    /** Midday skies are light: the hero uses dark text on an ivory scrim. Others use light text on an ink scrim. */
    val heroOnLight: Boolean = false,
    /** Scrim strength on the hero card: the minimum that keeps every hero text colour ≥ 4.5:1, plus a margin. */
    val heroScrim: Float,
) {
    companion object {
        /** The horizon sits at 72% of the height in every sky, so they crossfade cleanly. */
        const val HORIZON = 0.72f
    }
}

object PrayerSkies {
    private val c = DhColors
    val all: Map<Prayer, SkyPalette> = mapOf(
        // Minimum scrims with the sun/moon/stars counted (computed): Subuh 0.79, Syuruk 0.74, Zohor 0.43, Asar 0.43,
        // Maghrib 0.69, Isyak 0.79. Text can land anywhere (200% font), so the bodies are drawn under the scrim.
        Prayer.FAJR to SkyPalette(listOf(c.Ink950, c.Teal900, Color(0xFF2E4A45)), SkyBody.SUN_BELOW, 0.38f, SkyPalette.HORIZON, stars = 2, heroScrim = 0.82f),
        Prayer.SUNRISE to SkyPalette(listOf(c.Teal900, Color(0xFF3E6B5E), Color(0xFFE9C98A)), SkyBody.HALF_SUN, 0.30f, SkyPalette.HORIZON, heroScrim = 0.80f),
        Prayer.DHUHR to SkyPalette(listOf(c.Ivory50, Color(0xFFDCEBE2)), SkyBody.SUN, 0.50f, 0.20f, heroOnLight = true, heroScrim = 0.48f),
        Prayer.ASR to SkyPalette(listOf(c.Ivory50, Color(0xFFE8D9B5), Color(0xFF9CCBB4)), SkyBody.SUN, 0.78f, 0.36f, heroOnLight = true, heroScrim = 0.48f),
        Prayer.MAGHRIB to SkyPalette(listOf(c.Emerald600, Color(0xFFB8863A), c.Gold400), SkyBody.HALF_SUN, 0.80f, SkyPalette.HORIZON, heroScrim = 0.75f),
        Prayer.ISHA to SkyPalette(listOf(c.Ink950, c.Emerald900), SkyBody.CRESCENT, 0.82f, 0.22f, stars = 3, heroScrim = 0.82f),
    )

    /** Subuh's thin gold glow at the horizon (drawn as a line, not a gradient stop). */
    val SubuhGlow = DhColors.Gold400

}

/** Text colours for the hero card over a given sky (checked by ThemeContrastTest). */
data class HeroColors(val scrim: Color, val text: Color, val secondary: Color, val accent: Color)

fun SkyPalette.heroColors(): HeroColors =
    if (heroOnLight) HeroColors(DhColors.Ivory50, DhColors.Ink950, DhColors.Slate600, DhColors.Emerald900)
    else HeroColors(DhColors.Ink950, DhColors.Ivory50, DhColors.Mist300, DhColors.Gold400)
