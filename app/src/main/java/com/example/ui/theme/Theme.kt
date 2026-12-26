package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val BlackSiteColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = ObsidianBg,
    primaryContainer = BunkerSurfaceElevated,
    onPrimaryContainer = AmberGlow,
    secondary = LaserGreen,
    onSecondary = ObsidianBg,
    tertiary = ThreatCrimson,
    onTertiary = TungstenWhite,
    background = ObsidianBg,
    onBackground = TungstenWhite,
    surface = BunkerSurface,
    onSurface = TungstenWhite,
    surfaceVariant = BunkerSurfaceElevated,
    onSurfaceVariant = SteelMuted,
    outline = SteelBorder
)

@Composable
fun BlackSiteTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BlackSiteColorScheme,
        typography = AppTypography,
        content = content
    )
}
