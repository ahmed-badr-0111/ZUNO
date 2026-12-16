package com.ahmedbadr.myai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Gemini-inspired dark palette: true-black canvas, warm charcoal surfaces,
// soft neutral text, and a restrained Google-style blue accent.
private val MyAiDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF284777),
    onPrimaryContainer = Color(0xFFD3E3FD),
    inversePrimary = Color(0xFF4D78B8),
    secondary = Color(0xFFC2C7D0),
    onSecondary = Color(0xFF29313D),
    secondaryContainer = Color(0xFF3B414B),
    onSecondaryContainer = Color(0xFFE0E4EC),
    tertiary = Color(0xFFD3BFEA),
    onTertiary = Color(0xFF382B4B),
    tertiaryContainer = Color(0xFF514064),
    onTertiaryContainer = Color(0xFFEEDCFF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFEAE9E7),
    surface = Color(0xFF131415),
    onSurface = Color(0xFFEAE9E7),
    surfaceVariant = Color(0xFF262624),
    onSurfaceVariant = Color(0xFFC4C1B9),
    surfaceTint = Color(0xFFA8C7FA),
    inverseSurface = Color(0xFFEAE9E7),
    inverseOnSurface = Color(0xFF292A2B),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF77736C),
    outlineVariant = Color(0xFF3A3A38),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF333333),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF101112),
    surfaceContainer = Color(0xFF171819),
    surfaceContainerHigh = Color(0xFF202122),
    surfaceContainerHighest = Color(0xFF262624)
)

@Composable
fun MyAiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MyAiDarkColorScheme,
        content = content
    )
}
