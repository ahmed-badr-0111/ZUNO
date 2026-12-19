package com.ahmedbadr.myai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ZUNO identity: true black canvas, deep blue-black surfaces, electric-blue accents.
private val ZunoDarkColorScheme = darkColorScheme(
    primary = Color(0xFF2F9BFF),
    onPrimary = Color(0xFF001B33),
    primaryContainer = Color(0xFF073B70),
    onPrimaryContainer = Color(0xFFD9ECFF),
    inversePrimary = Color(0xFF78BDFF),
    secondary = Color(0xFF75C8FF),
    onSecondary = Color(0xFF002B45),
    secondaryContainer = Color(0xFF073653),
    onSecondaryContainer = Color(0xFFD4F0FF),
    tertiary = Color(0xFF4D83FF),
    onTertiary = Color(0xFF001A42),
    tertiaryContainer = Color(0xFF173B79),
    onTertiaryContainer = Color(0xFFDFE8FF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF1F6FF),
    surface = Color(0xFF080D16),
    onSurface = Color(0xFFF1F6FF),
    surfaceVariant = Color(0xFF101B2B),
    onSurfaceVariant = Color(0xFFB9CBE0),
    surfaceTint = Color(0xFF2F9BFF),
    inverseSurface = Color(0xFFE4F1FF),
    inverseOnSurface = Color(0xFF101722),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF52708F),
    outlineVariant = Color(0xFF26384D),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF1B2A40),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF070C14),
    surfaceContainer = Color(0xFF0B1320),
    surfaceContainerHigh = Color(0xFF101B2B),
    surfaceContainerHighest = Color(0xFF16243A)
)

@Composable
fun MyAiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZunoDarkColorScheme,
        content = content
    )
}
