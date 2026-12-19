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

private val DarkColorScheme = darkColorScheme(
    primary = CyanSignal,
    onPrimary = Color(0xFF00242B),
    primaryContainer = CyanContainer,
    onPrimaryContainer = CyanOnContainer,
    secondary = AmberDial,
    onSecondary = Color(0xFF2B1B00),
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberOnContainer,
    tertiary = EmeraldLive,
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = Color(0xFFBBF7D0),
    background = ObsidianNight,
    onBackground = TextPrimaryDark,
    surface = DeepSlate,
    onSurface = TextPrimaryDark,
    surfaceVariant = StudioNavy,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = DeepSlate,
    surfaceContainer = StudioNavy,
    surfaceContainerHigh = ConsoleSurface,
    surfaceContainerHighest = ElevatedTuner,
    outline = OutlineDark,
    error = CoralAlert,
    onError = Color(0xFF3B090C),
    errorContainer = CoralContainer,
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColorScheme = lightColorScheme(
    primary = CyanSignalDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFF7FF),
    onPrimaryContainer = Color(0xFF002026),
    secondary = AmberDialDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5B4),
    onSecondaryContainer = Color(0xFF2D1B00),
    tertiary = Color(0xFF15803D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCFCE7),
    onTertiaryContainer = Color(0xFF052E16),
    background = DaylightBg,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = DaylightBg,
    surfaceContainer = DaylightSurface,
    surfaceContainerHigh = DaylightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFD6E2F0),
    outline = OutlineLight,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val WorldRadioShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WorldRadioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = WorldRadioShapes,
        content = content
    )
}
