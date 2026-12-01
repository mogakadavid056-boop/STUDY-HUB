package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkAcademicColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = ObsidianDark,
    primaryContainer = ObsidianLight,
    onPrimaryContainer = GoldLight,
    secondary = GoldMedium,
    onSecondary = ObsidianDark,
    secondaryContainer = ObsidianLight,
    onSecondaryContainer = TextHighContrast,
    tertiary = GoldLight,
    onTertiary = ObsidianDark,
    background = ObsidianDark,
    onBackground = TextHighContrast,
    surface = ObsidianMedium,
    onSurface = TextHighContrast,
    surfaceVariant = ObsidianLight,
    onSurfaceVariant = TextMediumContrast,
    outline = GlassBorderGold,
    outlineVariant = GlassBorderWhite,
    error = StatusNeedsHelpRed,
    onError = ObsidianDark
)

private val LightAcademicColorScheme = lightColorScheme(
    primary = GoldDark,
    onPrimary = NotebookPaperCard,
    primaryContainer = GoldLight,
    onPrimaryContainer = InkDark,
    secondary = GoldPrimary,
    onSecondary = InkDark,
    secondaryContainer = NotebookPaperLine,
    onSecondaryContainer = InkDark,
    tertiary = GoldDark,
    onTertiary = NotebookPaperCard,
    background = NotebookPaperBg,
    onBackground = InkDark,
    surface = NotebookPaperCard,
    onSurface = InkDark,
    surfaceVariant = NotebookPaperBg,
    onSurfaceVariant = InkMuted,
    outline = GoldDark,
    outlineVariant = NotebookPaperLine,
    error = StatusNeedsHelpRed,
    onError = NotebookPaperCard
)

private val AcademicShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkAcademicColorScheme else LightAcademicColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AcademicShapes,
        content = content
    )
}
