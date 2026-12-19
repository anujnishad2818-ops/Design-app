package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VoltLabColorScheme = darkColorScheme(
    primary = CopperAmber,
    onPrimary = BenchBackground,
    primaryContainer = CopperAmberContainer,
    onPrimaryContainer = CopperAmber,
    secondary = ElectricCyan,
    onSecondary = BenchBackground,
    secondaryContainer = ElectricCyanContainer,
    onSecondaryContainer = ElectricCyan,
    tertiary = SafeGreen,
    onTertiary = BenchBackground,
    tertiaryContainer = SafeGreenContainer,
    onTertiaryContainer = SafeGreen,
    background = BenchBackground,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = BenchBackground,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceContainerHigh,
    surfaceContainerHighest = SurfaceBorder,
    outline = SurfaceBorder,
    outlineVariant = BenchGridMajor,
    error = DangerRed,
    onError = TextPrimary,
    errorContainer = DangerRedContainer,
    onErrorContainer = DangerRed
)

val VoltLabShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun VoltLabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VoltLabColorScheme,
        typography = VoltLabTypography,
        shapes = VoltLabShapes,
        content = content
    )
}
