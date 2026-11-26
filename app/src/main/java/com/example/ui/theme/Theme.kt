package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val SudanDarkColorScheme = darkColorScheme(
    primary = EmeraldNeon,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldDeepContainer,
    onPrimaryContainer = EmeraldSoftTint,
    secondary = SudanGold,
    onSecondary = SudanGoldOn,
    secondaryContainer = SudanGoldContainer,
    onSecondaryContainer = SudanGoldLight,
    tertiary = EmeraldLaser,
    onTertiary = EmeraldOnPrimary,
    background = ObsidianBlack,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutline,
    error = ErrorRedDark,
    onError = ObsidianBlack,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorRedDark
)

private val SudanLightColorScheme = lightColorScheme(
    primary = EmeraldLightPrimary,
    onPrimary = IvorySurface,
    primaryContainer = EmeraldLightContainer,
    onPrimaryContainer = EmeraldDeepContainer,
    secondary = GoldLightSecondary,
    onSecondary = IvorySurface,
    secondaryContainer = GoldLightContainer,
    onSecondaryContainer = SudanGoldOn,
    tertiary = EmeraldNeon,
    onTertiary = IvorySurface,
    background = IvoryBackground,
    onBackground = TextPrimaryLight,
    surface = IvorySurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = IvorySurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerHigh = IvorySurfaceElevated,
    outline = IvoryOutline,
    outlineVariant = IvoryOutline,
    error = ErrorRedLight,
    onError = IvorySurface,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorRedLight
)

val SudanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SudanAiTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SudanDarkColorScheme else SudanLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SudanTypography,
        shapes = SudanShapes,
        content = content
    )
}
