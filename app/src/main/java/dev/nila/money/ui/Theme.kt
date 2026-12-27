package dev.nila.money.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.nila.money.domain.ThemeChoice

val Mint = Color(0xFF91F5D8)
val Peach = Color(0xFFFFB99B)
val Lilac = Color(0xFFBFB7FF)
val Night = Color(0xFF10132B)

private val midnight = darkColorScheme(
    primary = Mint, onPrimary = Color(0xFF06382F),
    primaryContainer = Color(0xFF193F3A), onPrimaryContainer = Mint,
    secondary = Lilac, secondaryContainer = Color(0xFF333555), onSecondaryContainer = Lilac,
    tertiary = Peach, error = Color(0xFFFFA097),
    background = Color(0xFF0A0F1B), surface = Color(0xFF151D2D),
    surfaceContainer = Color(0xFF151D2D), surfaceContainerHigh = Color(0xFF20293C),
    surfaceVariant = Color(0xFF232C40), outlineVariant = Color(0xFF2B364B),
    onSurface = Color(0xFFF3F6FF), onBackground = Color(0xFFF3F6FF),
    onSurfaceVariant = Color(0xFFA8B5CE), outline = Color(0xFF8492AC)
)
// Black canvas and panels, with contrast reserved for controls and sheet edges.
private val amoled = midnight.copy(
    background = Color.Black, surface = Color.Black, surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF090B0C),
    surfaceContainer = Color(0xFF0C0E10), surfaceContainerHigh = Color(0xFF15181B),
    surfaceContainerHighest = Color(0xFF1D2023), surfaceVariant = Color(0xFF1A1E21),
    surfaceDim = Color.Black, surfaceBright = Color(0xFF202428),
    onBackground = Color(0xFFF5F7F9), onSurface = Color(0xFFF5F7F9),
    onSurfaceVariant = Color(0xFFABB3BD), outline = Color(0xFF858D97),
    outlineVariant = Color(0xFF2A3035), primaryContainer = Color(0xFF0C2A23),
    secondaryContainer = Color(0xFF201E30)
)

private val daylight = lightColorScheme(
    primary = Color(0xFF006954), onPrimary = Color.White,
    primaryContainer = Color(0xFFD0F5E9), onPrimaryContainer = Color(0xFF005B49),
    secondary = Color(0xFF5E50A5), secondaryContainer = Color(0xFFEAE6FF),
    onSecondaryContainer = Color(0xFF514692), tertiary = Color(0xFFAD4526),
    error = Color(0xFFB42E32), background = Color(0xFFF4F6FA), surface = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF4F5FA),
    surfaceVariant = Color(0xFFEAEFF6), outlineVariant = Color(0xFFDFE5EF),
    onSurface = Color(0xFF121B32), onBackground = Color(0xFF121B32),
    onSurfaceVariant = Color(0xFF57647B), outline = Color(0xFF717F98)
)
private val darkTints = listOf(Mint, Peach, Color(0xFF8ECAFF), Lilac, Color(0xFFFFDA80),
    Color(0xFF78DCE6), Color(0xFFFF94B5), Color(0xFFC0E793), Color(0xFFBDCADE))
private val lightTints = listOf(0x006954, 0xB55124, 0x2066BA, 0x7253BC, 0x95640C,
    0x087B8B, 0xBD386F, 0x507B1F, 0x5C6E88).map { Color(0xFF000000L or it.toLong()) }
private val LocalTints = staticCompositionLocalOf { darkTints }
val colors @Composable get() = MaterialTheme.colorScheme
val muted @Composable get() = colors.onSurfaceVariant
@Composable fun tint(index: Int) = LocalTints.current[index]

@Composable
fun NilaTheme(mode: ThemeChoice, content: @Composable () -> Unit) {
    val scheme = when (mode) {
        ThemeChoice.SYSTEM -> if (isSystemInDarkTheme()) midnight else daylight
        ThemeChoice.DARK -> midnight
        ThemeChoice.LIGHT -> daylight
        ThemeChoice.AMOLED -> amoled
    }
    CompositionLocalProvider(LocalTints provides if (scheme === daylight) lightTints else darkTints) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

val isAmoled @Composable get() = colors.background == Color.Black
