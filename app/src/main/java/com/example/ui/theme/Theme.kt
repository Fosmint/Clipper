package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ClipperDarkColorScheme = darkColorScheme(
    primary = ClipperColors.Coral,
    onPrimary = ClipperColors.TextPrimary,
    primaryContainer = ClipperColors.CoralSoft,
    onPrimaryContainer = ClipperColors.Coral,
    secondary = ClipperColors.CoralDeep,
    onSecondary = ClipperColors.TextPrimary,
    secondaryContainer = ClipperColors.SurfaceElevated,
    onSecondaryContainer = ClipperColors.TextPrimary,
    background = ClipperColors.Background,
    onBackground = ClipperColors.TextPrimary,
    surface = ClipperColors.Surface,
    onSurface = ClipperColors.TextPrimary,
    surfaceVariant = ClipperColors.SurfaceElevated,
    onSurfaceVariant = ClipperColors.TextSecondary,
    outline = ClipperColors.Border,
    outlineVariant = ClipperColors.BorderSubtle,
    error = ClipperColors.Error,
    onError = ClipperColors.TextPrimary,
    errorContainer = ClipperColors.ErrorSoft,
    onErrorContainer = ClipperColors.Error
)

private val ClipperShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun ClipperTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClipperDarkColorScheme,
        typography = ClipperTypography,
        shapes = ClipperShapes,
        content = content
    )
}
