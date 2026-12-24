package app.talqeen.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Green stands for his voice (primary) and amber for the user's turn (tertiary).

private val lightColors = lightColorScheme(
    primary = Color(0xFF006B5B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF94F4DE),
    onPrimaryContainer = Color(0xFF005144),
    inversePrimary = Color(0xFF78D7C2),
    secondary = Color(0xFF4E635D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD0E8E0),
    onSecondaryContainer = Color(0xFF364B45),
    tertiary = Color(0xFF8A5100),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCBD),
    onTertiaryContainer = Color(0xFF683C00),
    background = Color(0xFFF8FAF7),
    onBackground = Color(0xFF191C1B),
    surface = Color(0xFFF8FAF7),
    onSurface = Color(0xFF191C1B),
    surfaceVariant = Color(0xFFDBE5E0),
    onSurfaceVariant = Color(0xFF3F4946),
    surfaceTint = Color(0xFF006B5B),
    inverseSurface = Color(0xFF2E3130),
    inverseOnSurface = Color(0xFFEFF1EF),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF6F7976),
    outlineVariant = Color(0xFFBEC9C5),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF8FAF7),
    surfaceContainer = Color(0xFFECEEEC),
    surfaceContainerHigh = Color(0xFFE6E9E6),
    surfaceContainerHighest = Color(0xFFE0E3E1),
    surfaceContainerLow = Color(0xFFF2F4F2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD8DBD8),
)

private val darkColors = darkColorScheme(
    primary = Color(0xFF78D7C2),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF005144),
    onPrimaryContainer = Color(0xFF94F4DE),
    inversePrimary = Color(0xFF006B5B),
    secondary = Color(0xFFB5CBC4),
    onSecondary = Color(0xFF20342F),
    secondaryContainer = Color(0xFF364B45),
    onSecondaryContainer = Color(0xFFD0E8E0),
    tertiary = Color(0xFFFFB86D),
    onTertiary = Color(0xFF492900),
    tertiaryContainer = Color(0xFF683C00),
    onTertiaryContainer = Color(0xFFFFDCBD),
    background = Color(0xFF101413),
    onBackground = Color(0xFFE0E3E1),
    surface = Color(0xFF101413),
    onSurface = Color(0xFFE0E3E1),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C5),
    surfaceTint = Color(0xFF78D7C2),
    inverseSurface = Color(0xFFE0E3E1),
    inverseOnSurface = Color(0xFF2E3130),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF89938F),
    outlineVariant = Color(0xFF3F4946),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF363A38),
    surfaceContainer = Color(0xFF1D201F),
    surfaceContainerHigh = Color(0xFF272B29),
    surfaceContainerHighest = Color(0xFF323634),
    surfaceContainerLow = Color(0xFF191C1B),
    surfaceContainerLowest = Color(0xFF0B0F0E),
    surfaceDim = Color(0xFF101413),
)

@Composable
fun TalqeenTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = if (darkTheme) darkColors else lightColors,
        content = content,
    )
}

/** Rows that are brighter than the background behind them, in light and in dark. */
@Composable
fun listItemColors(): ListItemColors =
    ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright)
