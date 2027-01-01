package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MyEqDarkColorScheme = darkColorScheme(
  primary = StudioCyan,
  onPrimary = ObsidianBg,
  primaryContainer = StudioCyanContainer,
  onPrimaryContainer = StudioCyan,
  secondary = StudioAmber,
  onSecondary = ObsidianBg,
  secondaryContainer = StudioAmberContainer,
  onSecondaryContainer = StudioAmber,
  tertiary = StudioEmerald,
  onTertiary = ObsidianBg,
  tertiaryContainer = StudioEmeraldContainer,
  onTertiaryContainer = StudioEmerald,
  error = StudioCoral,
  onError = ObsidianBg,
  errorContainer = StudioCoralContainer,
  onErrorContainer = StudioCoral,
  background = ObsidianBg,
  onBackground = TextPrimary,
  surface = RackSurface,
  onSurface = TextPrimary,
  surfaceVariant = RackSurfaceElevated,
  onSurfaceVariant = TextSecondary,
  outline = RackHairline,
  outlineVariant = RackHairlineSubtle,
  surfaceContainerLowest = ObsidianBg,
  surfaceContainerLow = RackSurface,
  surfaceContainer = RackSurfaceElevated,
  surfaceContainerHigh = RackSurfaceHighest,
  surfaceContainerHighest = RackSurfaceHighest
)

val MyEqShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MyEqTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = MyEqDarkColorScheme,
    typography = MyEqTypography,
    shapes = MyEqShapes,
    content = content
  )
}
