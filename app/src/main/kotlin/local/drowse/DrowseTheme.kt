package local.drowse

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal enum class DrowseTheme(val label: String) {
    Dark("Dark"),
    Light("Light");

    val colors: ColorScheme
        get() = when (this) {
            Dark -> DarkColors
            Light -> LightColors
        }
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFFBAC9FF),
    onPrimary = Color(0xFF19284F),
    primaryContainer = Color(0xFF272E42),
    onPrimaryContainer = Color(0xFFDEE5FF),
    secondaryContainer = Color(0xFF2B2B2B),
    onSecondaryContainer = Color(0xFFEEEEEE),
    background = Color(0xFF101010),
    onBackground = Color(0xFFEEEEEE),
    surface = Color(0xFF1C1C1C),
    onSurface = Color(0xFFEEEEEE),
    surfaceVariant = Color(0xFF303030),
    onSurfaceVariant = Color(0xFFB6B6B6),
    outline = Color(0xFF777777),
    outlineVariant = Color(0xFF333333),
    surfaceDim = Color(0xFF101010),
    surfaceBright = Color(0xFF343434),
    surfaceContainerLowest = Color(0xFF0C0C0C),
    surfaceContainerLow = Color(0xFF171717),
    surfaceContainer = Color(0xFF1C1C1C),
    surfaceContainerHigh = Color(0xFF222222),
    surfaceContainerHighest = Color(0xFF292929),
    error = Color(0xFFFFB4AB),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF354F91),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE6FF),
    onPrimaryContainer = Color(0xFF1C3265),
    secondaryContainer = Color(0xFFE1E7F5),
    onSecondaryContainer = Color(0xFF29354C),
    background = Color(0xFFF8F8FD),
    onBackground = Color(0xFF192236),
    surface = Color(0xFFEFF2FA),
    onSurface = Color(0xFF192236),
    surfaceVariant = Color(0xFFE0E6F4),
    onSurfaceVariant = Color(0xFF4B566E),
    outline = Color(0xFF69778E),
    outlineVariant = Color(0xFFC9D1E3),
    surfaceContainerHigh = Color(0xFFE9EDF7),
)
