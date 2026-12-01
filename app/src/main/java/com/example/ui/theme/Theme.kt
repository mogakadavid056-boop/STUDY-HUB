package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkGoldColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = ObsidianDark,
    primaryContainer = GoldDark,
    onPrimaryContainer = GoldLight,
    secondary = GoldMedium,
    onSecondary = ObsidianDark,
    tertiary = GoldLight,
    onTertiary = ObsidianDark,
    background = ObsidianDark,
    onBackground = TextHighContrast,
    surface = ObsidianMedium,
    onSurface = TextHighContrast,
    surfaceVariant = ObsidianLight,
    onSurfaceVariant = TextMediumContrast,
    outline = GoldDark
)

private val LightGoldColorScheme = lightColorScheme(
    primary = GoldPrimary,
    onPrimary = ObsidianDark,
    primaryContainer = GoldLight,
    onPrimaryContainer = GoldDark,
    secondary = GoldMedium,
    onSecondary = ObsidianDark,
    tertiary = GoldDark,
    onTertiary = Color.White,
    background = NotebookPaperBg, // Cream paper look for Light Mode
    onBackground = ObsidianDark,
    surface = Color(0xFFFFFDF9), // Pure white paper surface
    onSurface = ObsidianDark,
    surfaceVariant = Color(0xFFF3EEE3), // Warm gray card outline
    onSurfaceVariant = Color(0xFF55524A), // Muted dark text
    outline = GoldDark
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Toggled dynamically from ViewModel state
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkGoldColorScheme else LightGoldColorScheme
    
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
