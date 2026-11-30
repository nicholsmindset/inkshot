package com.deenhustle.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deenhustle.app.R

// Colour roles from the v2 tokens (design/IMAGE_PROMPTS.md §1). Every text pair is checked by ThemeContrastTest.
internal val LightColors = lightColorScheme(
    primary = DhColors.Emerald600,
    onPrimary = DhColors.White,
    primaryContainer = Color(0xFFDCEBE2),
    onPrimaryContainer = DhColors.Emerald900,
    secondary = DhColors.Emerald900,
    onSecondary = DhColors.Ivory50,
    secondaryContainer = Color(0xFFDCEBE2),
    onSecondaryContainer = DhColors.Emerald900,
    tertiary = DhColors.GoldInk,
    onTertiary = DhColors.White,
    tertiaryContainer = Color(0xFFF1E2BF),
    onTertiaryContainer = DhColors.Ink950,
    background = DhColors.Ivory50,
    onBackground = DhColors.Ink950,
    surface = DhColors.Ivory50,
    onSurface = DhColors.Ink950,
    surfaceVariant = Color(0xFFEEF6F0), // current-row highlight: a hue shift, as light as ivory so gold-ink and emerald text still pass
    onSurfaceVariant = DhColors.Slate600,
    surfaceContainerLowest = DhColors.White,
    surfaceContainerLow = DhColors.White,
    surfaceContainer = Color(0xFFFBF8F2),
    surfaceContainerHigh = DhColors.White,
    surfaceContainerHighest = DhColors.White,
    outline = Color(0xFF6C7A73),
    outlineVariant = Color(0xFFD5D9D2),
)

internal val DarkColors = darkColorScheme(
    primary = DhColors.EmeraldBright,
    onPrimary = DhColors.Ink950,
    primaryContainer = DhColors.Emerald900,
    onPrimaryContainer = DhColors.Ivory50,
    secondary = DhColors.Mist300,
    onSecondary = DhColors.Ink950,
    secondaryContainer = DhColors.Teal900,
    onSecondaryContainer = DhColors.Ivory50,
    tertiary = DhColors.Gold400,
    onTertiary = DhColors.Ink950,
    tertiaryContainer = Color(0xFF3A3017),
    onTertiaryContainer = Color(0xFFF1E2BF),
    background = DhColors.Ink950,
    onBackground = DhColors.Ivory50,
    surface = DhColors.Ink950,
    onSurface = DhColors.Ivory50,
    surfaceVariant = DhColors.Teal900,
    onSurfaceVariant = DhColors.Mist300,
    surfaceContainerLowest = DhColors.Ink950,
    surfaceContainerLow = Color(0xFF101C1A),
    surfaceContainer = Color(0xFF112828),
    surfaceContainerHigh = DhColors.Teal900,
    surfaceContainerHighest = DhColors.Teal900,
    outline = Color(0xFF7E8F88),
    outlineVariant = Color(0xFF2A3F40),
)

/** Colours outside Material's scheme. */
@Immutable
data class ExtraColors(
    /** Amber marks "Calculated" (not MUIS) times. */
    val calculated: Color,
    val onCalculated: Color,
    /** Gold that is safe as text on this theme's surfaces (gold-ink on light, gold-400 on dark). */
    val accentText: Color,
    /** The signature gold for fills, dots and progress (never text on light). */
    val accentFill: Color,
)

internal val LightExtra = ExtraColors(Color(0xFFFFE2B0), Color(0xFF5C3A00), DhColors.GoldInk, DhColors.Gold400)
internal val DarkExtra = ExtraColors(Color(0xFF5C3A00), Color(0xFFFFDDA8), DhColors.Gold400, DhColors.Gold400)

val LocalExtraColors = staticCompositionLocalOf { LightExtra }

/** Plus Jakarta Sans (OFL, licenses/PlusJakartaSans-OFL.txt), one variable font file for every weight. */
private fun jakarta(weight: Int) = Font(
    R.font.plus_jakarta_sans,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Jakarta = FontFamily(jakarta(300), jakarta(400), jakarta(500), jakarta(600), jakarta(700))

/** Countdown numerals: tabular figures so the digits don't jitter every second. */
val TabularNumbers = TextStyle(fontFeatureSettings = "tnum")

private val Base = Typography()

private fun TextStyle.j() = copy(fontFamily = Jakarta)

internal val DhTypography = Typography(
    displayLarge = Base.displayLarge.j(),
    displayMedium = Base.displayMedium.j(),
    // §1: Display 40/48 SemiBold.
    displaySmall = Base.displaySmall.j().copy(fontSize = 40.sp, lineHeight = 48.sp, fontWeight = FontWeight.SemiBold),
    headlineLarge = Base.headlineLarge.j(),
    headlineMedium = Base.headlineMedium.j().copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = Base.headlineSmall.j(),
    // §1: Title 22/28 SemiBold.
    titleLarge = Base.titleLarge.j().copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.j().copy(fontWeight = FontWeight.Medium),
    titleSmall = Base.titleSmall.j(),
    // §1: Body 16/24 Regular.
    bodyLarge = Base.bodyLarge.j().copy(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = Base.bodyMedium.j(),
    bodySmall = Base.bodySmall.j(),
    labelLarge = Base.labelLarge.j(),
    // §1: Label 13/16 Medium.
    labelMedium = Base.labelMedium.j().copy(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = Base.labelSmall.j(),
)

// §1: cards 16dp, larger surfaces 24dp.
internal val DhShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun DeenHustleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalExtraColors provides if (darkTheme) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = DhTypography,
            shapes = DhShapes,
            content = content,
        )
    }
}
