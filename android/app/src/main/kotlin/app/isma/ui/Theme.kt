package app.isma.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Ink on old paper, with the colors of the icon: navy stands for his voice (primary), gold for the
// user's turn (tertiary).

internal val lightColors = lightColorScheme(
    primary = Color(0xFF24407A),
    onPrimary = Color(0xFFFFF9EC),
    primaryContainer = Color(0xFFDCE0EC),
    onPrimaryContainer = Color(0xFF1B3566),
    inversePrimary = Color(0xFFB4C8F5),
    secondary = Color(0xFF6A543C),
    onSecondary = Color(0xFFFFF9EC),
    secondaryContainer = Color(0xFFE6DCC9),
    onSecondaryContainer = Color(0xFF3B2A1A),
    tertiary = Color(0xFF7E5A00),
    onTertiary = Color(0xFFFFF9EC),
    tertiaryContainer = Color(0xFFFFDF9B),
    onTertiaryContainer = Color(0xFF5C4100),
    background = Color(0xFFF4EAD5),
    onBackground = Color(0xFF3B2A1A),
    surface = Color(0xFFF4EAD5),
    onSurface = Color(0xFF3B2A1A),
    surfaceVariant = Color(0xFFE6DCC9),
    onSurfaceVariant = Color(0xFF6A543C),
    surfaceTint = Color(0xFF24407A),
    inverseSurface = Color(0xFF3B2A1A),
    inverseOnSurface = Color(0xFFF4EAD5),
    error = Color(0xFFA32018),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF857055),
    outlineVariant = Color(0xFFD9C8A6),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFF9EC),
    surfaceContainer = Color(0xFFF4EAD5),
    surfaceContainerHigh = Color(0xFFFFF9EC),
    surfaceContainerHighest = Color(0xFFE6DCC9),
    surfaceContainerLow = Color(0xFFF4EAD5),
    surfaceContainerLowest = Color(0xFFFFF9EC),
    surfaceDim = Color(0xFFE6DCC9),
)

internal val darkColors = darkColorScheme(
    primary = Color(0xFFB4C8F5),
    onPrimary = Color(0xFF1E1711),
    primaryContainer = Color(0xFF33415F),
    onPrimaryContainer = Color(0xFFDCE5FF),
    inversePrimary = Color(0xFF24407A),
    secondary = Color(0xFFC4B294),
    onSecondary = Color(0xFF2B221A),
    secondaryContainer = Color(0xFF3A3029),
    onSecondaryContainer = Color(0xFFF0E4CC),
    tertiary = Color(0xFFE6C06A),
    onTertiary = Color(0xFF3F2E00),
    tertiaryContainer = Color(0xFF5C4300),
    onTertiaryContainer = Color(0xFFFFDF9B),
    background = Color(0xFF1E1711),
    onBackground = Color(0xFFF0E4CC),
    surface = Color(0xFF1E1711),
    onSurface = Color(0xFFF0E4CC),
    surfaceVariant = Color(0xFF3A3029),
    onSurfaceVariant = Color(0xFFC4B294),
    surfaceTint = Color(0xFFB4C8F5),
    inverseSurface = Color(0xFFF0E4CC),
    inverseOnSurface = Color(0xFF3B2A1A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF9A8769),
    outlineVariant = Color(0xFF4A3C2D),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2B221A),
    surfaceContainer = Color(0xFF1E1711),
    surfaceContainerHigh = Color(0xFF3A3029), // The menu has no visible shadow on the list
    surfaceContainerHighest = Color(0xFF3A3029),
    surfaceContainerLow = Color(0xFF1E1711),
    surfaceContainerLowest = Color(0xFF17110C),
    surfaceDim = Color(0xFF1E1711),
)

/** For the night. On many phones, black pixels are off and need no power. */
internal val blackColors = darkColors.copy(
    onPrimary = Color(0xFF1A1A1A),
    secondary = Color(0xFFB4B4B4),
    onSecondary = Color(0xFF1A1A1A),
    secondaryContainer = Color(0xFF303030),
    onSecondaryContainer = Color(0xFFE2E2E2),
    background = Color(0xFF000000),
    onBackground = Color(0xFFE2E2E2),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFE2E2E2),
    surfaceVariant = Color(0xFF303030),
    onSurfaceVariant = Color(0xFFB4B4B4),
    inverseSurface = Color(0xFFE2E2E2),
    inverseOnSurface = Color(0xFF1A1A1A),
    outline = Color(0xFF8C8C8C),
    outlineVariant = Color(0xFF3D3D3D),
    surfaceBright = Color(0xFF212121),
    surfaceContainer = Color(0xFF000000),
    surfaceContainerHigh = Color(0xFF303030),
    surfaceContainerHighest = Color(0xFF303030),
    surfaceContainerLow = Color(0xFF141414), // A sheet needs an edge on the black screen
    surfaceContainerLowest = Color(0xFF000000),
    surfaceDim = Color(0xFF000000),
)

// Four sizes are enough: titles, names and numbers, buttons, and small notes (bodyMedium).
private val typography = Typography().run {
    copy(
        headlineSmall = headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
        titleLarge = titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
        titleMedium = titleMedium.copy(fontSize = 17.sp, lineHeight = 24.sp),
    )
}

/** @param isBlack whether the dark theme is black. */
@Composable
fun IsmaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialExpressiveTheme(
        colorScheme = when {
            !darkTheme -> lightColors
            isBlack -> blackColors
            else -> darkColors
        },
        typography = typography,
        content = content,
    )
}

/** Rows that are brighter than the background behind them, in light and in dark. */
@Composable
fun listItemColors(): ListItemColors =
    ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright)

/** The chosen one of several rows is blue. */
@Composable
fun choiceColors(): ListItemColors = ListItemDefaults.segmentedColors(
    containerColor = MaterialTheme.colorScheme.surfaceBright,
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedContentColor = MaterialTheme.colorScheme.onPrimary,
    selectedTrailingContentColor = MaterialTheme.colorScheme.onPrimary,
)

/** The shapes of a row that is joined with the rows above and below it. */
@Composable
fun joinedShapes(index: Int, count: Int): ListItemShapes =
    ListItemDefaults.shapes(shape = shapeInColumn(index, count), selectedShape = SingleShape)
