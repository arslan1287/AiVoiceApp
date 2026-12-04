package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val StudioDarkColorScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = Color(0xFF001F26),
    primaryContainer = CyanPulseDark,
    onPrimaryContainer = Color(0xFFA6F5FF),
    secondary = AmberWave,
    onSecondary = Color(0xFF281800),
    secondaryContainer = AmberWaveDark,
    onSecondaryContainer = Color(0xFFFFDF99),
    tertiary = EmeraldLive,
    onTertiary = Color(0xFF002819),
    background = StudioDarkBackground,
    onBackground = StudioDarkTextPrimary,
    surface = StudioDarkSurface,
    onSurface = StudioDarkTextPrimary,
    surfaceVariant = StudioDarkSurfaceElevated,
    onSurfaceVariant = StudioDarkTextSecondary,
    surfaceContainerLowest = Color(0xFF070A10),
    surfaceContainerLow = StudioDarkSurface,
    surfaceContainer = StudioDarkSurfaceElevated,
    surfaceContainerHigh = StudioDarkSurfaceHigh,
    outline = StudioDarkOutline,
    outlineVariant = Color(0xFF212C42),
    error = CoralAlert,
    onError = Color(0xFF33000E),
)

private val StudioLightColorScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = Color.White,
    primaryContainer = CyanSoftContainer,
    onPrimaryContainer = Color(0xFF001F26),
    secondary = AmberDeep,
    onSecondary = Color.White,
    secondaryContainer = AmberSoftContainer,
    onSecondaryContainer = Color(0xFF2E1800),
    tertiary = Color(0xFF007A53),
    onTertiary = Color.White,
    background = StudioLightBackground,
    onBackground = StudioLightTextPrimary,
    surface = StudioLightSurface,
    onSurface = StudioLightTextPrimary,
    surfaceVariant = StudioLightSurfaceElevated,
    onSurfaceVariant = StudioLightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9FBFE),
    surfaceContainer = StudioLightSurfaceElevated,
    surfaceContainerHigh = StudioLightSurfaceHigh,
    outline = StudioLightOutline,
    outlineVariant = Color(0xFFDCE3EE),
    error = CoralDeep,
    onError = Color.White,
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AIReactionStudioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
