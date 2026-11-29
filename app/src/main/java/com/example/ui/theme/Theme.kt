package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AmoledDarkColorScheme = darkColorScheme(
    primary = StudioPrimary,
    onPrimary = StudioTextPrimary,
    primaryContainer = StudioPrimaryContainer,
    onPrimaryContainer = StudioTextPrimary,
    secondary = StudioSecondary,
    onSecondary = StudioBackground,
    secondaryContainer = StudioSecondaryContainer,
    onSecondaryContainer = StudioSecondary,
    tertiary = StudioInfo,
    background = StudioBackground,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = StudioTextSecondary,
    outline = StudioBorder,
    outlineVariant = StudioSurfaceHighlight,
    error = StudioError,
    onError = StudioTextPrimary
)

private val StudioLightColorScheme = lightColorScheme(
    primary = StudioPrimary,
    onPrimary = StudioTextPrimary,
    primaryContainer = StudioPrimaryLight.copy(alpha = 0.2f),
    onPrimaryContainer = StudioPrimary,
    secondary = ColorTokens.LightSecondary,
    onSecondary = StudioTextPrimary,
    secondaryContainer = StudioSecondary.copy(alpha = 0.16f),
    onSecondaryContainer = ColorTokens.LightSecondary,
    background = LightStudioBackground,
    onBackground = LightStudioTextPrimary,
    surface = LightStudioSurface,
    onSurface = LightStudioTextPrimary,
    surfaceVariant = LightStudioSurfaceVariant,
    onSurfaceVariant = LightStudioTextSecondary,
    outline = ColorTokens.LightBorder,
    error = StudioError,
    onError = StudioTextPrimary
)

private object ColorTokens {
    val LightSecondary = androidx.compose.ui.graphics.Color(0xFF0284C7)
    val LightBorder = androidx.compose.ui.graphics.Color(0xFFCBD5E1)
}

val FlutterStudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun FlutterStudioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AmoledDarkColorScheme else StudioLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FlutterStudioTypography,
        shapes = FlutterStudioShapes,
        content = content
    )
}
