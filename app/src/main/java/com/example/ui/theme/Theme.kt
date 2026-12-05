package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = AlexIndigo,
    onPrimary = Color.White,
    primaryContainer = AlexIndigoContainer,
    onPrimaryContainer = AlexOnIndigoContainer,
    secondary = AlexTeal,
    onSecondary = Color.White,
    secondaryContainer = AlexTealContainer,
    onSecondaryContainer = AlexOnTealContainer,
    tertiary = AlexAmber,
    onTertiary = Color.White,
    tertiaryContainer = AlexAmberContainer,
    onTertiaryContainer = AlexOnAmberContainer,
    background = AlexLightBackground,
    onBackground = AlexInkPrimary,
    surface = AlexSurface,
    onSurface = AlexInkPrimary,
    surfaceVariant = AlexSurfaceContainer,
    onSurfaceVariant = AlexInkSecondary,
    surfaceContainerLow = AlexSurfaceLow,
    surfaceContainer = AlexSurfaceContainer,
    surfaceContainerHigh = AlexSurfaceHigh,
    outline = AlexOutline,
    outlineVariant = AlexOutlineVariant,
    error = AlexError,
    onError = Color.White,
    errorContainer = AlexErrorContainer,
    onErrorContainer = AlexOnErrorContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = AlexDarkPrimary,
    onPrimary = AlexDarkOnPrimary,
    primaryContainer = AlexDarkPrimaryContainer,
    onPrimaryContainer = AlexDarkOnPrimaryContainer,
    secondary = AlexDarkSecondary,
    onSecondary = AlexDarkOnSecondary,
    secondaryContainer = AlexDarkSecondaryContainer,
    onSecondaryContainer = AlexDarkOnSecondaryContainer,
    tertiary = AlexDarkTertiary,
    onTertiary = AlexDarkOnTertiary,
    tertiaryContainer = AlexDarkTertiaryContainer,
    onTertiaryContainer = AlexDarkOnTertiaryContainer,
    background = AlexDarkBackground,
    onBackground = AlexDarkInk,
    surface = AlexDarkSurface,
    onSurface = AlexDarkInk,
    surfaceVariant = AlexDarkSurfaceContainer,
    onSurfaceVariant = AlexDarkInkMuted,
    surfaceContainerLow = AlexDarkBackground,
    surfaceContainer = AlexDarkSurfaceContainer,
    surfaceContainerHigh = AlexDarkSurfaceHigh,
    outline = AlexDarkOutline,
    outlineVariant = AlexDarkOutlineVariant,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun ReverseGapTheme(
    isArabic: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildAppTypography(isArabic = isArabic),
        shapes = AppShapes,
        content = content,
    )
}
