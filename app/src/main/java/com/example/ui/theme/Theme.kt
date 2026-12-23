package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val MaidaanDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = ObsidianBg,
    primaryContainer = EmeraldDark,
    onPrimaryContainer = EmeraldGlow,
    secondary = AmberGold,
    onSecondary = ObsidianBg,
    secondaryContainer = AmberDark,
    onSecondaryContainer = AmberGold,
    tertiary = LiveCrimson,
    onTertiary = TextPrimary,
    tertiaryContainer = LiveCrimsonDark,
    onTertiaryContainer = Color(0xFFFCA5A5),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = PitchSurface,
    onSurface = TextPrimary,
    surfaceVariant = CardSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = PitchSurface,
    surfaceContainerHigh = CardSurface,
    surfaceContainerHighest = ElevatedSurface,
    outline = BorderHairline,
    outlineVariant = Color(0xFF1B2740),
    error = LiveCrimson,
    onError = TextPrimary,
)

private val MaidaanShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MaidaanLiveTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MaidaanDarkColorScheme,
        typography = Typography,
        shapes = MaidaanShapes,
        content = content,
    )
}
