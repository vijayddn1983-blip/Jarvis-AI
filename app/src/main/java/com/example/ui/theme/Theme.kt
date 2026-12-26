package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val JarvisColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = AbyssBackground,
    primaryContainer = ArcCyanContainer,
    onPrimaryContainer = ArcCyanSoft,
    secondary = NeuralBlue,
    onSecondary = HudTextPrimary,
    secondaryContainer = NeuralBlueContainer,
    onSecondaryContainer = HoloSky,
    tertiary = HoloSky,
    onTertiary = AbyssBackground,
    background = AbyssBackground,
    onBackground = HudTextPrimary,
    surface = ObsidianSurface,
    onSurface = HudTextPrimary,
    surfaceVariant = SurfaceLayerMid,
    onSurfaceVariant = HudTextSecondary,
    surfaceContainerLowest = AbyssBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = SurfaceLayerLow,
    surfaceContainerHigh = SurfaceLayerMid,
    surfaceContainerHighest = SurfaceLayerHigh,
    outline = HudOutline,
    outlineVariant = HudOutlineSubtle,
    error = StatusCrimson,
    onError = Color.White,
    errorContainer = StatusCrimsonContainer,
    onErrorContainer = Color(0xFFFFB4B4)
)

private val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
