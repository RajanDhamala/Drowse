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
    primary = Color(0xFFBFE7A5),
    onPrimary = Color(0xFF152412),
    primaryContainer = Color(0xFF31482D),
    onPrimaryContainer = Color(0xFFD5EFBF),
    secondaryContainer = Color(0xFF33463B),
    onSecondaryContainer = Color(0xFFE2F0DB),
    background = Color(0xFF101416),
    onBackground = Color(0xFFEDF1E8),
    surface = Color(0xFF1C2324),
    onSurface = Color(0xFFEDF1E8),
    surfaceVariant = Color(0xFF303C39),
    onSurfaceVariant = Color(0xFFB2BCB4),
    outline = Color(0xFF82938C),
    outlineVariant = Color(0xFF2B3535),
    surfaceContainerHigh = Color(0xFF26302F),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF315D44),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCAE8D0),
    onPrimaryContainer = Color(0xFF173722),
    secondaryContainer = Color(0xFFDCE9D8),
    onSecondaryContainer = Color(0xFF244333),
    background = Color(0xFFF7F8F2),
    onBackground = Color(0xFF17221B),
    surface = Color(0xFFEDF2E9),
    onSurface = Color(0xFF17221B),
    surfaceVariant = Color(0xFFDDE6DA),
    onSurfaceVariant = Color(0xFF475950),
    outline = Color(0xFF637568),
    outlineVariant = Color(0xFFC5D2C5),
    surfaceContainerHigh = Color(0xFFE7EEE4),
)
