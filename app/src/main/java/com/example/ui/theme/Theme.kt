package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DropzoneDarkColorScheme =
  darkColorScheme(
    primary = DropzoneLime,
    onPrimary = DropzoneOnLime,
    primaryContainer = DropzoneLimeDim,
    onPrimaryContainer = DropzoneLime,
    secondary = DropzoneTextPrimary,
    onSecondary = DropzoneBg,
    secondaryContainer = DropzoneSurfaceElevated,
    onSecondaryContainer = DropzoneTextPrimary,
    tertiary = DropzoneWarning,
    onTertiary = DropzoneBg,
    background = DropzoneBg,
    onBackground = DropzoneTextPrimary,
    surface = DropzoneSurface,
    onSurface = DropzoneTextPrimary,
    surfaceVariant = DropzoneSurfaceElevated,
    onSurfaceVariant = DropzoneTextSecondary,
    surfaceContainerLowest = DropzoneBg,
    surfaceContainerLow = DropzoneSurface,
    surfaceContainer = DropzoneSurfaceElevated,
    surfaceContainerHigh = DropzoneSurfaceHigh,
    outline = DropzoneBorder,
    outlineVariant = DropzoneBorder,
    error = DropzoneError,
    onError = DropzoneBg,
    errorContainer = DropzoneErrorDim,
    onErrorContainer = DropzoneError,
  )

private val DropzoneShapes =
  Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(12.dp),
  )

@Composable
fun DropzoneTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = DropzoneDarkColorScheme,
    typography = DropzoneTypography,
    shapes = DropzoneShapes,
    content = content,
  )
}
