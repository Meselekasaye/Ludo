package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = TerracottaRose,
    onPrimary = Color.White,
    primaryContainer = SoftBlush,
    onPrimaryContainer = OnSoftBlush,
    secondary = TibebGold,
    onSecondary = Color.White,
    secondaryContainer = SoftGoldContainer,
    onSecondaryContainer = OnSoftGoldContainer,
    tertiary = HighlandEmerald,
    onTertiary = Color.White,
    tertiaryContainer = SoftEmeraldContainer,
    onTertiaryContainer = OnSoftEmeraldContainer,
    background = IvoryBackground,
    onBackground = EspressoOnSurface,
    surface = IvorySurface,
    onSurface = EspressoOnSurface,
    surfaceVariant = CreamSurfaceContainer,
    onSurfaceVariant = MochaOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = CreamSurfaceLow,
    surfaceContainer = CreamSurfaceContainer,
    surfaceContainerHigh = CreamSurfaceHigh,
    surfaceContainerHighest = CreamSurfaceHigh,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = ErrorLight,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = RoseDarkPrimary,
    onPrimary = RoseDarkOnPrimary,
    primaryContainer = RoseDarkContainer,
    onPrimaryContainer = RoseDarkOnContainer,
    secondary = GoldDarkSecondary,
    onSecondary = GoldDarkOnSecondary,
    secondaryContainer = GoldDarkContainer,
    onSecondaryContainer = GoldDarkOnContainer,
    tertiary = EmeraldDarkTertiary,
    onTertiary = EmeraldDarkOnTertiary,
    tertiaryContainer = EmeraldDarkContainer,
    onTertiaryContainer = EmeraldDarkOnContainer,
    background = EspressoDarkBg,
    onBackground = ParchmentOnDark,
    surface = EspressoDarkSurface,
    onSurface = ParchmentOnDark,
    surfaceVariant = MochaDarkContainer,
    onSurfaceVariant = TaupeOnDarkVariant,
    surfaceContainerLowest = Color(0xFF110C0B),
    surfaceContainerLow = MochaDarkLow,
    surfaceContainer = MochaDarkContainer,
    surfaceContainerHigh = MochaDarkHigh,
    surfaceContainerHighest = MochaDarkHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ErrorDark,
    onError = Color(0xFF690005)
)

val HabeshaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun HabeshaLoveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isAmharic: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildHabeshaTypography(isAmharic = isAmharic),
        shapes = HabeshaShapes,
        content = content
    )
}
