package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AniMorphColorScheme = darkColorScheme(
    primary = SakuraPink,
    onPrimary = TextPrimary,
    primaryContainer = SakuraPinkContainer,
    onPrimaryContainer = SakuraPinkSoft,
    secondary = CyberCyan,
    onSecondary = MidnightCanvas,
    secondaryContainer = CyberCyanContainer,
    onSecondaryContainer = CyberCyanSoft,
    tertiary = GoldenAmber,
    onTertiary = MidnightCanvas,
    background = MidnightCanvas,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHighest,
    outline = StudioBorder,
    outlineVariant = StudioBorder.copy(alpha = 0.6f),
    error = ErrorCoral,
    onError = MidnightCanvas,
)

private val AniMorphShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AniMorphTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AniMorphColorScheme,
        typography = AniMorphTypography,
        shapes = AniMorphShapes,
        content = content,
    )
}
