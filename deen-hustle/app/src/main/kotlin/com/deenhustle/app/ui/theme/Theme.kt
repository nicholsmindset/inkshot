package com.deenhustle.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Deep emerald primary on warm off-white / near-black backgrounds.
private val Emerald = Color(0xFF0B5D4B)
private val EmeraldLight = Color(0xFF6FD3B4)
private val WarmOffWhite = Color(0xFFFAF7F0)
private val NearBlack = Color(0xFF121412)

private val LightColors = lightColorScheme(
    primary = Emerald,
    onPrimary = Color.White,
    background = WarmOffWhite,
    onBackground = Color(0xFF1B1C1A),
    surface = WarmOffWhite,
    onSurface = Color(0xFF1B1C1A),
)

private val DarkColors = darkColorScheme(
    primary = EmeraldLight,
    onPrimary = Color(0xFF00382B),
    background = NearBlack,
    onBackground = Color(0xFFE4E2DD),
    surface = NearBlack,
    onSurface = Color(0xFFE4E2DD),
)

@Composable
fun DeenHustleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
