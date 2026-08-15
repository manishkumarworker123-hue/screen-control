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
    primary = FocusPrimaryLight,
    onPrimary = Color(0xFF003062),
    primaryContainer = FocusPrimaryDark,
    onPrimaryContainer = FocusPrimaryContainer,
    secondary = Color(0xFF74D1FF),
    onSecondary = Color(0xFF003549),
    secondaryContainer = FocusSecondaryDark,
    onSecondaryContainer = FocusSecondaryContainer,
    tertiary = Color(0xFFD6BAE4),
    onTertiary = Color(0xFF3B2748),
    tertiaryContainer = FocusTertiary,
    onTertiaryContainer = FocusTertiaryContainer,
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkSurfaceBorder,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val LightColorScheme = lightColorScheme(
    primary = FocusPrimary,
    onPrimary = Color.White,
    primaryContainer = FocusPrimaryContainer,
    onPrimaryContainer = FocusOnPrimaryContainer,
    secondary = FocusSecondary,
    onSecondary = Color.White,
    secondaryContainer = FocusSecondaryContainer,
    onSecondaryContainer = FocusOnSecondaryContainer,
    tertiary = FocusTertiary,
    onTertiary = Color.White,
    tertiaryContainer = FocusTertiaryContainer,
    onTertiaryContainer = FocusOnTertiaryContainer,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightSurfaceBorder,
    error = FocusError,
    onError = Color.White,
    errorContainer = FocusErrorContainer,
    onErrorContainer = FocusOnErrorContainer
)

@Composable
fun FocusLockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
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

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) = FocusLockTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, content = content)
