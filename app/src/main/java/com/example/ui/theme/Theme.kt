package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LudoDarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = BgAbyss,
    primaryContainer = GoldDeep,
    onPrimaryContainer = TextPrimary,
    secondary = EmeraldPrimary,
    onSecondary = BgAbyss,
    secondaryContainer = EmeraldDeep,
    onSecondaryContainer = TextPrimary,
    tertiary = DiamondCyan,
    onTertiary = BgAbyss,
    background = BgAbyss,
    onBackground = TextPrimary,
    surface = SurfaceGlass,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    error = DangerRed,
    onError = TextPrimary,
    outline = GoldPrimary.copy(alpha = 0.45f)
)

private val LudoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LudoPakistanTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LudoDarkColorScheme,
        typography = Typography,
        shapes = LudoShapes,
        content = content
    )
}
