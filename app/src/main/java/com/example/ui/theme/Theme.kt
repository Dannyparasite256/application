package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val HighDensityColorScheme = lightColorScheme(
    primary = HighDensityPrimary,
    onPrimary = HighDensityOnPrimary,
    primaryContainer = HighDensityPrimaryContainer,
    onPrimaryContainer = HighDensityOnPrimaryContainer,
    secondary = HighDensitySecondary,
    onSecondary = Color.White,
    secondaryContainer = HighDensitySecondaryContainer,
    onSecondaryContainer = HighDensityOnSecondaryContainer,
    tertiary = HighDensitySuccessDark,
    background = HighDensityBackground,
    onBackground = TextSlate800,
    surface = HighDensitySurface,
    onSurface = TextSlate800,
    surfaceVariant = HighDensitySurfaceVariant,
    onSurfaceVariant = TextSlate500,
    outline = HighDensityBorderSubtle,
    outlineVariant = HighDensityBorder,
    error = HighDensityError,
    errorContainer = HighDensityErrorContainer
)

private val HighDensityDarkColorScheme = darkColorScheme(
    primary = Color(0xFFE8E4DC),
    onPrimary = Color(0xFF1C1B19),
    primaryContainer = Color(0xFF2A2926),
    onPrimaryContainer = Color(0xFFE8E4DC),
    secondary = Color(0xFFC4BFB6),
    onSecondary = Color(0xFF1C1B19),
    secondaryContainer = Color(0xFF2A2926),
    onSecondaryContainer = Color(0xFFE8E4DC),
    tertiary = Color(0xFF8FCBAB),
    background = Color(0xFF0E0E0D),
    onBackground = Color(0xFFE8E4DC),
    surface = Color(0xFF161615),
    onSurface = Color(0xFFE8E4DC),
    surfaceVariant = Color(0xFF242321),
    onSurfaceVariant = Color(0xFFA39E95),
    outline = Color(0xFF3A3834),
    error = Color(0xFFE7B2AC)
)

@Composable
fun JavaVpnTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) HighDensityDarkColorScheme else HighDensityColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
