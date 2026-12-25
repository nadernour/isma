package app.isma.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// The colors of the icon: navy stands for his voice (primary), gold for the user's turn (tertiary).

private val lightColors = lightColorScheme(
    primary = Color(0xFF24407A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E2FF),
    onPrimaryContainer = Color(0xFF1B3566),
    inversePrimary = Color(0xFFAFC5FF),
    secondary = Color(0xFF535E78),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E1F7),
    onSecondaryContainer = Color(0xFF24365F),
    tertiary = Color(0xFF7E5A00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDF9B),
    onTertiaryContainer = Color(0xFF5C4100),
    background = Color(0xFFFAFAFE),
    onBackground = Color(0xFF171B26),
    surface = Color(0xFFFAFAFE),
    onSurface = Color(0xFF171B26),
    surfaceVariant = Color(0xFFDFE2EE),
    onSurfaceVariant = Color(0xFF434959),
    surfaceTint = Color(0xFF24407A),
    inverseSurface = Color(0xFF2C303B),
    inverseOnSurface = Color(0xFFEFF0F7),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF737989),
    outlineVariant = Color(0xFFC3C7D6),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFAFAFE),
    surfaceContainer = Color(0xFFECEEF4),
    surfaceContainerHigh = Color(0xFFE6E8EF),
    surfaceContainerHighest = Color(0xFFE0E3EA),
    surfaceContainerLow = Color(0xFFF3F4FA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD8DAE2),
)

private val darkColors = darkColorScheme(
    primary = Color(0xFFAFC5FF),
    onPrimary = Color(0xFF10285A),
    primaryContainer = Color(0xFF2B4577),
    onPrimaryContainer = Color(0xFFD9E2FF),
    inversePrimary = Color(0xFF24407A),
    secondary = Color(0xFFBBC6E4),
    onSecondary = Color(0xFF253048),
    secondaryContainer = Color(0xFF2F4069),
    onSecondaryContainer = Color(0xFFDBE4FF),
    tertiary = Color(0xFFE6C06A),
    onTertiary = Color(0xFF3F2E00),
    tertiaryContainer = Color(0xFF5C4300),
    onTertiaryContainer = Color(0xFFFFDF9B),
    background = Color(0xFF0D111C),
    onBackground = Color(0xFFE4E7F2),
    surface = Color(0xFF0D111C),
    onSurface = Color(0xFFE4E7F2),
    surfaceVariant = Color(0xFF434959),
    onSurfaceVariant = Color(0xFFBEC5D8),
    surfaceTint = Color(0xFFAFC5FF),
    inverseSurface = Color(0xFFE4E7F2),
    inverseOnSurface = Color(0xFF2C303B),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8C93A6),
    outlineVariant = Color(0xFF434959),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF262D40),
    surfaceContainer = Color(0xFF131826),
    surfaceContainerHigh = Color(0xFF1D2333),
    surfaceContainerHighest = Color(0xFF282E40),
    surfaceContainerLow = Color(0xFF101522),
    surfaceContainerLowest = Color(0xFF080B14),
    surfaceDim = Color(0xFF0D111C),
)

@Composable
fun IsmaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = if (darkTheme) darkColors else lightColors,
        content = content,
    )
}

/** Rows that are brighter than the background behind them, in light and in dark. */
@Composable
fun listItemColors(): ListItemColors =
    ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright)
