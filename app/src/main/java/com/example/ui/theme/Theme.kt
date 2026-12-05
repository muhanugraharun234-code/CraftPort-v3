package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ForgeDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = DiamondSecondary,
    onSecondary = DiamondOnSecondary,
    secondaryContainer = DiamondContainer,
    onSecondaryContainer = DiamondOnContainer,
    tertiary = RedstoneTertiary,
    onTertiary = RedstoneOnTertiary,
    tertiaryContainer = RedstoneContainer,
    onTertiaryContainer = RedstoneOnContainer,
    background = ObsidianBg,
    onBackground = TextLight,
    surface = ObsidianSurface,
    onSurface = TextLight,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextMuted,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceBright,
    outline = ObsidianOutline,
    error = RedstoneTertiary,
    onError = Color.White
)

private val ForgeLightColorScheme = lightColorScheme(
    primary = EmeraldLightPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldLightContainer,
    onPrimaryContainer = EmeraldLightOnContainer,
    secondary = Color(0xFF006494),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE5FF),
    onSecondaryContainer = Color(0xFF001E31),
    tertiary = Color(0xFFB3361B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDAD2),
    onTertiaryContainer = Color(0xFF3C0800),
    background = BlueprintBg,
    onBackground = Color(0xFF111820),
    surface = BlueprintSurface,
    onSurface = Color(0xFF111820),
    surfaceVariant = BlueprintSurfaceHigh,
    onSurfaceVariant = Color(0xFF475569),
    outline = BlueprintOutline
)

private val ForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun BedrockForgeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ForgeDarkColorScheme else ForgeLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ForgeTypography,
        shapes = ForgeShapes,
        content = content
    )
}
