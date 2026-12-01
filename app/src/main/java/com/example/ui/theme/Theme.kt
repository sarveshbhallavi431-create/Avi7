package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
  primary = MintPrimaryDark,
  onPrimary = MintOnPrimaryDark,
  primaryContainer = MintContainerDark,
  onPrimaryContainer = MintOnContainerDark,
  secondary = AmberSecondaryDark,
  onSecondary = AmberOnSecondaryDark,
  secondaryContainer = AmberContainerDark,
  onSecondaryContainer = AmberOnContainerDark,
  tertiary = CyanTertiaryDark,
  onTertiary = CyanOnTertiaryDark,
  tertiaryContainer = CyanContainerDark,
  onTertiaryContainer = CyanOnContainerDark,
  background = DarkBackground,
  onBackground = DarkOnSurface,
  surface = DarkSurface,
  onSurface = DarkOnSurface,
  surfaceVariant = DarkSurfaceVariant,
  onSurfaceVariant = DarkOnSurfaceVariant,
  surfaceContainerLow = DarkSurface,
  surfaceContainer = DarkSurfaceElevated,
  surfaceContainerHigh = DarkSurfaceVariant,
  outline = DarkOutline,
  outlineVariant = DarkOutline,
  error = DarkError,
  onError = DarkOnError,
)

private val LightColorScheme = lightColorScheme(
  primary = MintPrimaryLight,
  onPrimary = MintOnPrimaryLight,
  primaryContainer = MintContainerLight,
  onPrimaryContainer = MintOnContainerLight,
  secondary = AmberSecondaryLight,
  onSecondary = AmberOnSecondaryLight,
  secondaryContainer = AmberContainerLight,
  onSecondaryContainer = AmberOnContainerLight,
  tertiary = CyanTertiaryLight,
  onTertiary = CyanOnTertiaryLight,
  tertiaryContainer = CyanContainerLight,
  onTertiaryContainer = CyanOnContainerLight,
  background = LightBackground,
  onBackground = LightOnSurface,
  surface = LightSurface,
  onSurface = LightOnSurface,
  surfaceVariant = LightSurfaceVariant,
  onSurfaceVariant = LightOnSurfaceVariant,
  surfaceContainerLow = LightSurface,
  surfaceContainer = LightSurfaceVariant,
  surfaceContainerHigh = LightSurfaceVariant,
  outline = LightOutline,
  outlineVariant = LightOutline,
  error = LightError,
  onError = LightOnError,
)

val ApkModShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun ApkModTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = ApkModShapes,
    content = content,
  )
}
