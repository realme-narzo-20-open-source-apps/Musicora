package app.harmonia.ytmusic.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

// App palette (dark and light).
val CrimsonRed = Color(0xFFFF3B4E)
val CrimsonRedDark = Color(0xFFD92638)
val CharcoalBg = Color(0xFF0E1014)
val CharcoalSurface = Color(0xFF161920)
val CharcoalSurfaceVariant = Color(0xFF212630)
val CharcoalOutline = Color(0xFF343B48)
val TextPrimaryDark = Color(0xFFF3F5F8)
val TextSecondaryDark = Color(0xFFA7B0BF)

val LightBg = Color(0xFFF8F9FB)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFECEFF4)
val LightOutline = Color(0xFFD5DBE5)
val TextPrimaryLight = Color(0xFF111318)
val TextSecondaryLight = Color(0xFF565E6D)

val EmeraldAccent = Color(0xFF2EC27E)

private val DarkColorScheme = darkColorScheme(
    primary = CrimsonRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5C111B),
    onPrimaryContainer = Color(0xFFFFDAD9),
    secondary = EmeraldAccent,
    onSecondary = Color(0xFF002112),
    background = CharcoalBg,
    onBackground = TextPrimaryDark,
    surface = CharcoalSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CharcoalSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = CharcoalOutline,
    error = Color(0xFFFF6B6B),
)

private val LightColorScheme = lightColorScheme(
    primary = CrimsonRedDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD9),
    onPrimaryContainer = Color(0xFF410008),
    secondary = Color(0xFF0D8A53),
    onSecondary = Color.White,
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = LightOutline,
    error = Color(0xFFBA1A1A),
)

val MusicoraTypography = Typography(
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 19.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 14.sp),
)

// The screens refer to these names; they follow the active (dark or light) color scheme.
val HarmoniaBackground: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background
val HarmoniaSurface: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surface
val HarmoniaSurfaceHigh: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceVariant
val HarmoniaAccent: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary
val HarmoniaAccentSoft: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
val HarmoniaTextPrimary: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onBackground
val HarmoniaTextSecondary: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
val HarmoniaOutline: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outline
val HarmoniaEmerald: Color = EmeraldAccent

@Composable
fun HarmoniaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        // Status/navigation bar icons follow the theme (dark icons on the light theme).
        DisposableEffect(view, darkTheme) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            onDispose { }
        }
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = MusicoraTypography,
        content = content,
    )
}
