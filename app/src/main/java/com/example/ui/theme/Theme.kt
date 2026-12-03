package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = VoyageDarkPrimary,
    onPrimary = VoyageDarkOnPrimary,
    primaryContainer = VoyageDarkPrimaryContainer,
    onPrimaryContainer = VoyageDarkOnPrimaryContainer,
    secondary = VoyageDarkSecondary,
    onSecondary = VoyageDarkOnSecondary,
    secondaryContainer = VoyageDarkSecondaryContainer,
    onSecondaryContainer = VoyageDarkOnSecondaryContainer,
    tertiary = VoyageDarkTertiary,
    onTertiary = VoyageDarkOnTertiary,
    tertiaryContainer = VoyageDarkTertiaryContainer,
    onTertiaryContainer = VoyageDarkOnTertiaryContainer,
    background = VoyageDarkBackground,
    onBackground = VoyageDarkOnSurface,
    surface = VoyageDarkSurface,
    onSurface = VoyageDarkOnSurface,
    surfaceVariant = VoyageDarkSurfaceVariant,
    onSurfaceVariant = VoyageDarkOnSurfaceVariant,
    outline = VoyageDarkOutline,
    error = VoyageError,
    errorContainer = VoyageErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = VoyagePrimary,
    onPrimary = VoyageOnPrimary,
    primaryContainer = VoyagePrimaryContainer,
    onPrimaryContainer = VoyageOnPrimaryContainer,
    secondary = VoyageSecondary,
    onSecondary = VoyageOnSecondary,
    secondaryContainer = VoyageSecondaryContainer,
    onSecondaryContainer = VoyageOnSecondaryContainer,
    tertiary = VoyageTertiary,
    onTertiary = VoyageOnTertiary,
    tertiaryContainer = VoyageTertiaryContainer,
    onTertiaryContainer = VoyageOnTertiaryContainer,
    background = VoyageBackground,
    onBackground = VoyageOnSurface,
    surface = VoyageSurface,
    onSurface = VoyageOnSurface,
    surfaceVariant = VoyageSurfaceVariant,
    onSurfaceVariant = VoyageOnSurfaceVariant,
    outline = VoyageOutline,
    error = VoyageError,
    errorContainer = VoyageErrorContainer
)

val VoyageShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VoyageTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = VoyageShapes,
        content = content
    )
}
