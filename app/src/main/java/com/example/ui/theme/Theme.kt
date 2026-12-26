package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HorizonDarkColorScheme = darkColorScheme(
    primary = SolarAmber,
    onPrimary = ObsidianBg,
    primaryContainer = SolarAmberDeep,
    onPrimaryContainer = AlabasterInk,
    secondary = CoastalTeal,
    onSecondary = ObsidianBg,
    secondaryContainer = SlateElevated,
    onSecondaryContainer = AlabasterInk,
    tertiary = HorizonSky,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = AlabasterInk,
    surface = SlateSurface,
    onSurface = AlabasterInk,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = MistInk,
    outline = SlateBorder,
    outlineVariant = SlateBorder.copy(alpha = 0.5f),
    error = CaliperRed,
    onError = AlabasterInk
)

val HorizonShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun InfiniteHorizonsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HorizonDarkColorScheme,
        typography = Typography,
        shapes = HorizonShapes,
        content = content
    )
}
