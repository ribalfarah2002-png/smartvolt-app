package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SmartDarkColorScheme = darkColorScheme(
    primary = ElectricGold,
    secondary = CyberTeal,
    tertiary = GlowGreen,
    background = DarkBackground,
    surface = CardBackground,
    onPrimary = OnPrimaryDark,
    onSecondary = OnSecondaryDark,
    onBackground = OnBackgroundDark,
    onSurface = OnSurfaceDark,
    error = ErrorRed,
    onError = Color.White
)

private val SmartLightColorScheme = lightColorScheme(
    primary = Color(0xFFE65100), // Rich warning orange
    secondary = Color(0xFF006064), // Deep cyan
    tertiary = Color(0xFF2E7D32), // Forest green
    background = Color(0xFFF1F3F9), // Soft light grey/blue
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF1E2130),
    onSurface = Color(0xFF1E2130),
    error = Color(0xFFC62828),
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Force dark theme to preserve the Immersive dark/cyber visual brand identity
    dynamicColor: Boolean = false, // Disable dynamic color to maintain our energy brand's visual identity
    content: @Composable () -> Unit
) {
    val colorScheme = SmartDarkColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
