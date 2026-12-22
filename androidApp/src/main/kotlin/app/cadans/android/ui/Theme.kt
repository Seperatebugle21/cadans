package app.cadans.android.ui

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadans.android.R

/**
 * One colour for each part of life, used for marks and icons and never for text. The set was
 * checked for colour blindness, and a label or icon always says the same thing.
 */
@Immutable
data class DomainColors(val train: Color, val fuel: Color, val recover: Color, val move: Color, val live: Color, val onLive: Color)

private val lightDomains = DomainColors(Color(0xFFA8321A), Color(0xFFA87900), Color(0xFF2B4C9B), Color(0xFF0F8F74), Color(0xFFC4390F), Color.White)
private val darkDomains = DomainColors(Color(0xFFE0533A), Color(0xFFC79400), Color(0xFF6F92F0), Color(0xFF1FA98C), Color(0xFFFF8A66), Color(0xFF2B0A02))

val LocalDomains = staticCompositionLocalOf { lightDomains }
val LocalReducedMotion = staticCompositionLocalOf { false }

private val light: ColorScheme = lightColorScheme(
    primary = Color(0xFF0A5C66), onPrimary = Color.White,
    primaryContainer = Color(0xFFCFE6E8), onPrimaryContainer = Color(0xFF05343A),
    secondary = Color(0xFF3F5A5F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE8E9), onSecondaryContainer = Color(0xFF12292D),
    tertiary = Color(0xFFC4390F), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDBD0), onTertiaryContainer = Color(0xFF3B0A00),
    background = Color(0xFFF4F6F5), onBackground = Color(0xFF0E1719),
    surface = Color(0xFFF4F6F5), onSurface = Color(0xFF0E1719),
    surfaceVariant = Color(0xFFDFE5E5), onSurfaceVariant = Color(0xFF4A585C),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEBEFEE), surfaceContainerHigh = Color(0xFFE4E9E8), surfaceContainerHighest = Color(0xFFDDE4E3),
    outline = Color(0xFF6B797D), outlineVariant = Color(0xFFCBD3D3),
    error = Color(0xFFB3261E), onError = Color.White, errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
)

private val dark: ColorScheme = darkColorScheme(
    primary = Color(0xFF5CC4CC), onPrimary = Color(0xFF00363C),
    primaryContainer = Color(0xFF0F4A52), onPrimaryContainer = Color(0xFFC6EEF1),
    secondary = Color(0xFFADC5C9), onSecondary = Color(0xFF17292C),
    secondaryContainer = Color(0xFF263B3F), onSecondaryContainer = Color(0xFFD6E6E8),
    tertiary = Color(0xFFFF8A66), onTertiary = Color(0xFF2B0A02),
    tertiaryContainer = Color(0xFF6E2410), onTertiaryContainer = Color(0xFFFFDBD0),
    background = Color(0xFF0C1315), onBackground = Color(0xFFEDF2F1),
    surface = Color(0xFF0C1315), onSurface = Color(0xFFEDF2F1),
    surfaceVariant = Color(0xFF2A3639), onSurfaceVariant = Color(0xFFA9B8BC),
    surfaceContainerLowest = Color(0xFF080E0F), surfaceContainerLow = Color(0xFF152024),
    surfaceContainer = Color(0xFF18242A), surfaceContainerHigh = Color(0xFF1F2D32), surfaceContainerHighest = Color(0xFF28373C),
    outline = Color(0xFF7F8F93), outlineVariant = Color(0xFF334145),
    error = Color(0xFFF2B8B5), onError = Color(0xFF601410), errorContainer = Color(0xFF8C1D18), onErrorContainer = Color(0xFFF9DEDC),
)

private val figures = FontFamily(Font(R.font.cadans_display, FontWeight.SemiBold))

/** Wide figures for the few numbers that lead a screen. Everything else uses the system font. */
object Figure {
    val large = TextStyle(fontFamily = figures, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 48.sp, fontFeatureSettings = "tnum")
    val medium = TextStyle(fontFamily = figures, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp, fontFeatureSettings = "tnum")
    val small = TextStyle(fontFamily = figures, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, fontFeatureSettings = "tnum")
}

private val typography = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.copy(letterSpacing = 0.sp),
        bodyMedium = bodyMedium.copy(letterSpacing = 0.sp),
    )
}

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp), extraLarge = RoundedCornerShape(24.dp),
)

/** [theme] is "light", "dark" or empty to follow the device. */
@Composable
fun CadansTheme(theme: String = "", content: @Composable () -> Unit) {
    val useDark = when (theme) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val resolver = LocalContext.current.contentResolver
    val still = remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    CompositionLocalProvider(LocalDomains provides if (useDark) darkDomains else lightDomains, LocalReducedMotion provides still) {
        MaterialTheme(colorScheme = if (useDark) dark else light, typography = typography, shapes = shapes, content = content)
    }
}
