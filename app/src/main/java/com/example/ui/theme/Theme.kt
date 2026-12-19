package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LabDarkColorScheme = darkColorScheme(
    primary = LabCyan,
    onPrimary = LabBgDeep,
    primaryContainer = LabCyanContainer,
    onPrimaryContainer = LabCyan,
    secondary = LabBlue,
    onSecondary = LabTextPrimary,
    secondaryContainer = LabBlueContainer,
    onSecondaryContainer = LabBlue,
    tertiary = LabEmerald,
    onTertiary = LabBgDeep,
    tertiaryContainer = LabEmeraldContainer,
    onTertiaryContainer = LabEmerald,
    background = LabBgDeep,
    onBackground = LabTextPrimary,
    surface = LabBgSurface,
    onSurface = LabTextPrimary,
    surfaceVariant = LabCard,
    onSurfaceVariant = LabTextSecondary,
    surfaceContainerLowest = LabBgDeep,
    surfaceContainerLow = LabBgSurface,
    surfaceContainer = LabCard,
    surfaceContainerHigh = LabCardElevated,
    outline = LabBorder,
    outlineVariant = LabBorderBright,
    error = LabRose,
    onError = LabTextPrimary,
    errorContainer = LabRoseContainer,
    onErrorContainer = LabRose
)

val LabShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ChemLabTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LabDarkColorScheme,
        typography = LabTypography,
        shapes = LabShapes,
        content = content
    )
}
