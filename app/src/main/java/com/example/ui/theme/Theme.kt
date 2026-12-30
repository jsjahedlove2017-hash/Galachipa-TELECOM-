package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

private val GalachipaDarkScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = TextOnNeon,
    primaryContainer = NavyElevated,
    onPrimaryContainer = NeonSky,
    secondary = GoldPrimary,
    onSecondary = TextOnGold,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = GoldLight,
    tertiary = EmeraldPaid,
    onTertiary = TextOnNeon,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldPaid,
    error = CoralDue,
    onError = TextPrimary,
    errorContainer = CoralContainer,
    onErrorContainer = CoralDue,
    background = NavyBackground,
    onBackground = TextPrimary,
    surface = NavySurface,
    onSurface = TextPrimary,
    surfaceVariant = NavyCard,
    onSurfaceVariant = TextSecondary,
    outline = NavyBorder,
    outlineVariant = NavyElevated,
    surfaceContainerLowest = NavyVoid,
    surfaceContainerLow = NavySurface,
    surfaceContainer = NavyCard,
    surfaceContainerHigh = NavyElevated,
    surfaceContainerHighest = NavyBorder
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object GalachipaGradients {
    val Gold = Brush.linearGradient(colors = listOf(GoldPrimary, GoldLight))
    val NeonBlue = Brush.linearGradient(colors = listOf(NeonDeep, NeonCyan))
    val NavyHero = Brush.verticalGradient(colors = listOf(NavyElevated, NavySurface, NavyBackground))
    val GoldNeonBorder = Brush.linearGradient(colors = listOf(GoldPrimary, NeonCyan))
    val Emerald = Brush.linearGradient(colors = listOf(EmeraldPaid, NeonCyan))
}

@Composable
fun GalachipaMartTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GalachipaDarkScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
