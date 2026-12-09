package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TugDarkColorScheme = darkColorScheme(
    primary = TugGold,
    onPrimary = TugObsidian,
    primaryContainer = TugGoldDark,
    onPrimaryContainer = TugGoldLight,
    secondary = TugGoldLight,
    onSecondary = TugObsidian,
    background = TugBlack,
    onBackground = TugTextPrimary,
    surface = TugCard,
    onSurface = TugTextPrimary,
    surfaceVariant = TugObsidian,
    onSurfaceVariant = TugTextSecondary,
    outline = TugBorder,
    error = TugRose,
)

@Composable
fun Tug777Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TugDarkColorScheme,
        typography = TugTypography,
        content = content,
    )
}
