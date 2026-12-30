package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF153E4D)

private val FishingColorScheme = darkColorScheme(
    primary = SeafoamMint,
    onPrimary = DeepLagoon,
    primaryContainer = OceanSlate,
    onPrimaryContainer = TextPrimaryLight,
    secondary = SunlitAmber,
    onSecondary = DeepLagoon,
    secondaryContainer = CoastalTeal,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = EmeraldCatch,
    background = DeepLagoon,
    onBackground = TextPrimaryLight,
    surface = OceanSlate,
    onSurface = TextPrimaryLight,
    surfaceVariant = ColorSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    error = CoralAlert,
    outline = GlassDarkBorder
)

private val FishingShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun FishingLifeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FishingColorScheme,
        typography = AppTypography,
        shapes = FishingShapes,
        content = content
    )
}
