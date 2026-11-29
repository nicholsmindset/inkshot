package com.deenhustle.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Calm, premium: deep emerald on warm off-white / near-black. Contrast checked ≥ 4.5:1 for text.
private val Emerald = Color(0xFF0B5D4B)
private val EmeraldLight = Color(0xFF7FD9BC)
private val WarmOffWhite = Color(0xFFFAF7F0)
private val WarmSurface = Color(0xFFF2EDE3)
private val NearBlack = Color(0xFF121412)
private val NearBlackSurface = Color(0xFF1C1F1C)

private val LightColors = lightColorScheme(
    primary = Emerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBDF),
    onPrimaryContainer = Color(0xFF002118),
    background = WarmOffWhite,
    onBackground = Color(0xFF1B1C1A),
    surface = WarmOffWhite,
    onSurface = Color(0xFF1B1C1A),
    surfaceVariant = WarmSurface,
    onSurfaceVariant = Color(0xFF4A4F4B),
    surfaceContainer = WarmSurface,
    outline = Color(0xFF767B77),
)

private val DarkColors = darkColorScheme(
    primary = EmeraldLight,
    onPrimary = Color(0xFF00382B),
    primaryContainer = Color(0xFF0F4D3F),
    onPrimaryContainer = Color(0xFFCDEBDF),
    background = NearBlack,
    onBackground = Color(0xFFE4E2DD),
    surface = NearBlack,
    onSurface = Color(0xFFE4E2DD),
    surfaceVariant = NearBlackSurface,
    onSurfaceVariant = Color(0xFFC2C7C2),
    surfaceContainer = NearBlackSurface,
    outline = Color(0xFF8C918D),
)

/** Colours outside Material's scheme: amber marks "Calculated" (not MUIS) times. */
@Immutable
data class ExtraColors(val calculated: Color, val onCalculated: Color)

private val LightExtra = ExtraColors(calculated = Color(0xFFFFE2B0), onCalculated = Color(0xFF5C3A00))
private val DarkExtra = ExtraColors(calculated = Color(0xFF5C3A00), onCalculated = Color(0xFFFFDDA8))

val LocalExtraColors = staticCompositionLocalOf { LightExtra }

@Composable
fun DeenHustleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    androidx.compose.runtime.CompositionLocalProvider(LocalExtraColors provides if (darkTheme) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
    }
}
