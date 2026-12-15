package uz.echo.weather.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Colours of the "liquid glass" surfaces: frosted white in light mode, smoked glass in dark mode. */
@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val text: Color,
    val secondary: Color,
    val tertiary: Color,
    val fill: Brush,
    val border: Brush,
    val highlight: Color,
    val divider: Color,
    val track: Color,
    val rain: Color,
    val snow: Color,
    val sun: Color,
)

val LightGlass = GlassPalette(
    isDark = false,
    text = Color(0xFF0F1E33),
    secondary = Color(0xFF0F1E33).copy(alpha = 0.62f),
    tertiary = Color(0xFF0F1E33).copy(alpha = 0.40f),
    fill = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.40f))),
    border = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.75f))),
    highlight = Color.White.copy(alpha = 0.55f),
    divider = Color(0xFF0F1E33).copy(alpha = 0.10f),
    track = Color(0xFF0F1E33).copy(alpha = 0.10f),
    rain = Color(0xFF1E7BE6),
    snow = Color(0xFF5B8FD9),
    sun = Color(0xFFF2A007),
)

val DarkGlass = GlassPalette(
    isDark = true,
    text = Color.White,
    secondary = Color.White.copy(alpha = 0.66f),
    tertiary = Color.White.copy(alpha = 0.42f),
    fill = Brush.verticalGradient(listOf(Color(0xFF0B1224).copy(alpha = 0.42f), Color(0xFF050912).copy(alpha = 0.30f))),
    border = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.16f))),
    highlight = Color.White.copy(alpha = 0.08f),
    divider = Color.White.copy(alpha = 0.12f),
    track = Color.White.copy(alpha = 0.14f),
    rain = Color(0xFF7CC0FF),
    snow = Color(0xFFCFE6FF),
    sun = Color(0xFFFFD25E),
)

val LocalGlass = staticCompositionLocalOf { LightGlass }

private val typography = Typography(
    displayLarge = TextStyle(fontSize = 104.sp, fontWeight = FontWeight.Thin, letterSpacing = (-4).sp),
    headlineMedium = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Normal),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
)

@Composable
fun EchoTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) {
        darkColorScheme(primary = Color(0xFF7CC0FF), surface = Color(0xFF111A2E), onSurface = Color.White)
    } else {
        lightColorScheme(primary = Color(0xFF1E7BE6), surface = Color(0xFFF3F7FC), onSurface = Color(0xFF0F1E33))
    }
    CompositionLocalProvider(LocalGlass provides if (dark) DarkGlass else LightGlass) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
