package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Use high-contrast dark typography on light industrial cards even when the device is in Night Mode
// so text inside OutlinedTextField, labels, and cards is always dark and clearly readable.
private val HighContrastReadableColorScheme = lightColorScheme(
    primary = ScgpBlue,
    onPrimary = Color.White,
    primaryContainer = ScgpBlueLight,
    onPrimaryContainer = ScgpBlueDark,
    secondary = ScgpAmber,
    onSecondary = IndustrialSlate900,
    background = IndustrialSlate50,
    surface = Color.White,
    onBackground = IndustrialSlate900,
    onSurface = IndustrialSlate900,
    surfaceVariant = IndustrialSlate100,
    onSurfaceVariant = IndustrialSlate700,
    outline = IndustrialSlate600,
    error = ScgpRed,
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HighContrastReadableColorScheme,
        typography = Typography,
        content = content
    )
}
