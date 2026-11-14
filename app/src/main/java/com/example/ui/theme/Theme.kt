package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = ScgpBlueLight,
    onPrimary = IndustrialSlate900,
    primaryContainer = ScgpBlueDark,
    onPrimaryContainer = Color.White,
    secondary = ScgpAmber,
    onSecondary = IndustrialSlate900,
    background = IndustrialSlate900,
    surface = IndustrialSlate800,
    onBackground = Color.White,
    onSurface = Color.White,
    surfaceVariant = IndustrialSlate700,
    onSurfaceVariant = IndustrialSlate200,
    error = ScgpRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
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
    error = ScgpRed,
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Keep SCGP corporate brand colors consistent
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
