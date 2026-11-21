package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Composable
fun StreamixTheme(
    darkTheme: Boolean = true,
    accentColor: Color = CrimsonPulse,
    translucentSurfaces: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val cardAlpha = if (translucentSurfaces) 0.80f else 1.0f

    val customDarkScheme = darkColorScheme(
        primary = accentColor,
        onPrimary = Color.White,
        primaryContainer = accentColor.copy(alpha = 0.22f),
        onPrimaryContainer = Color.White,
        secondary = ElectricCyan,
        onSecondary = Color(0xFF001F25),
        secondaryContainer = ElectricCyanContainer.copy(alpha = cardAlpha),
        onSecondaryContainer = OnElectricCyanContainer,
        tertiary = AmberSpotlight,
        onTertiary = Color(0xFF281900),
        tertiaryContainer = AmberContainer.copy(alpha = cardAlpha),
        onTertiaryContainer = OnAmberContainer,
        background = ObsidianBackground,
        onBackground = TextPrimaryDark,
        surface = ObsidianSurface.copy(alpha = if (translucentSurfaces) 0.88f else 1.0f),
        onSurface = TextPrimaryDark,
        surfaceVariant = ObsidianSurfaceVariant.copy(alpha = cardAlpha),
        onSurfaceVariant = TextSecondaryDark,
        surfaceContainerLow = ObsidianSurface.copy(alpha = cardAlpha),
        surfaceContainer = ObsidianSurfaceVariant.copy(alpha = cardAlpha),
        surfaceContainerHigh = ObsidianSurfaceElevated.copy(alpha = if (translucentSurfaces) 0.88f else 1.0f),
        outline = OutlineDark,
        outlineVariant = OutlineDark.copy(alpha = 0.6f)
    )

    val customLightScheme = lightColorScheme(
        primary = accentColor,
        onPrimary = Color.White,
        primaryContainer = accentColor.copy(alpha = 0.16f),
        onPrimaryContainer = TextPrimaryLight,
        secondary = LightCyan,
        onSecondary = Color.White,
        secondaryContainer = LightCyanContainer,
        onSecondaryContainer = OnLightCyanContainer,
        tertiary = AmberSpotlight,
        onTertiary = Color(0xFF281900),
        background = LightBackground,
        onBackground = TextPrimaryLight,
        surface = LightSurface.copy(alpha = if (translucentSurfaces) 0.90f else 1.0f),
        onSurface = TextPrimaryLight,
        surfaceVariant = LightSurfaceVariant.copy(alpha = cardAlpha),
        onSurfaceVariant = TextSecondaryLight,
        surfaceContainerLow = LightSurface.copy(alpha = cardAlpha),
        surfaceContainer = LightSurfaceVariant.copy(alpha = cardAlpha),
        surfaceContainerHigh = LightSurfaceVariant.copy(alpha = 0.95f),
        outline = OutlineLight
    )

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> customDarkScheme
        else -> customLightScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StreamixTypography,
        shapes = StreamixShapes,
        content = content
    )
}
