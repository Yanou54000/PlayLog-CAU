package com.example.playlog.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = LavenderLight,
    onPrimary = InkSoft,
    primaryContainer = Violet,
    onPrimaryContainer = Color.White,
    secondaryContainer = Violet,
    onSecondaryContainer = Color.White,
    tertiary = Teal,
    background = Ink,
    onBackground = Color.White,
    surface = Ink,
    onSurface = Color.White,
    surfaceVariant = InkRaised,
    onSurfaceVariant = MutedLight,
    surfaceContainer = InkSoft,
    surfaceContainerHigh = InkSoft,
    surfaceContainerHighest = InkRaised,
    error = Coral
)

private val LightColorScheme = lightColorScheme(
    primary = Violet,
    onPrimary = Color.White,
    primaryContainer = Lavender,
    onPrimaryContainer = Violet,
    secondary = Sky,
    secondaryContainer = Violet,
    onSecondaryContainer = Color.White,
    tertiary = Teal,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Lavender,
    onSurfaceVariant = Muted,
    surfaceContainer = Mist,
    surfaceContainerHigh = Lavender,
    surfaceContainerHighest = Lavender,
    outline = LavenderDark,
    outlineVariant = LavenderDark,
    error = Coral
)

/**
 * Theme of the app, with the colours of the project proposal: violet, lavender and navy. They are fixed so
 * the app looks the same on every phone.
 *
 * @param darkTheme true to use the dark colours
 * @param content the screens of the app
 */
@Composable
fun PlayLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
