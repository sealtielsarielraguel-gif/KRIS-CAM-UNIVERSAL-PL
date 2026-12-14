package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KrisCamDarkScheme = darkColorScheme(
  primary = EmeraldLuxury,
  onPrimary = ObsidianVoid,
  primaryContainer = EmeraldForest,
  onPrimaryContainer = EmeraldMist,
  secondary = MetatronGold,
  onSecondary = ObsidianVoid,
  secondaryContainer = ColorTokens.GoldContainer,
  onSecondaryContainer = MetatronGoldBright,
  tertiary = MetatronSilver,
  onTertiary = ObsidianVoid,
  tertiaryContainer = EmeraldShadowSurface,
  onTertiaryContainer = MetatronSilverBright,
  background = ObsidianVoid,
  onBackground = TextPrimary,
  surface = ObsidianSurface,
  onSurface = TextPrimary,
  surfaceVariant = BasaltSurface,
  onSurfaceVariant = TextSecondary,
  surfaceContainerLow = ObsidianSurface,
  surfaceContainer = BasaltSurface,
  surfaceContainerHigh = EmeraldShadowSurface,
  surfaceContainerHighest = ElevatedCardSurface,
  outline = OutlineGoldSubtle,
  outlineVariant = OutlineSilverSubtle,
  error = StatusError,
  onError = TextPrimary
)

private object ColorTokens {
  val GoldContainer = androidx.compose.ui.graphics.Color(0xFF28210B)
}

val KrisCamShapes = Shapes(
  extraSmall = RoundedCornerShape(8.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(18.dp),
  extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun KrisCamTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = KrisCamDarkScheme,
    typography = KrisCamTypography,
    shapes = KrisCamShapes,
    content = content
  )
}
