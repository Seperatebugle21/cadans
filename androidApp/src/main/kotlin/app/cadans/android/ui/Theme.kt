package app.cadans.android.ui

import android.app.Activity
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.cadans.android.R
import app.cadans.android.ui.parts.SpringPress
import app.cadans.home.Home
import app.cadans.home.Place
import app.cadans.model.Food

/**
 * The colours on one coloured field. [ink] and [quiet] are for text and were measured against [field] and
 * [panel] (at least 4.5 to 1). [mark] draws charts and meters, [pop] is the bright one that asks for attention.
 */
@Immutable
data class Ground(
    val field: Color,
    val ink: Color,
    val quiet: Color,
    val panel: Color,
    val outline: Color,
    val rule: Color,
    val mark: Color,
    val pop: Color,
    val onPop: Color,
    val action: Color,
    val onAction: Color,
    val sheet: Color,
    val error: Color,
) {
    val dark = field.luminance() < 0.2f

    /** The same place on a sheet. Quiet blocks let the colour behind them through, so they also fit on a colour that rises. */
    val onSheet: Ground get() = copy(panel = ink.copy(alpha = if (dark) 0.06f else 0.08f))

    /** The same place on a card that is not plain, such as the one that fills with water. */
    val onCard: Ground get() = copy(panel = ink.copy(alpha = if (dark) 0.12f else 0.1f))

    /** What rises on the card about water. In the evening the soft colours are too close to the card itself. */
    val water: Color get() = if (dark) Color(0xFF1D4F6B) else sheet
}

private val night = Color(0xFF1C0803)
private val alarm = Color(0xFFFFB4A8)

private fun day(field: Long, ink: Long, quiet: Long, panel: Long, outline: Long, rule: Long, sheet: Long, error: Long) =
    Ground(Color(field), Color(ink), Color(quiet), Color(panel), Color(outline), Color(rule), Color(ink), Color.White, Color(ink), Color(ink), Color.White, Color(sheet), Color(error))

private fun evening(field: Long, ink: Long, quiet: Long, panel: Long, outline: Long, rule: Long, bright: Long) =
    Ground(Color(field), Color(ink), Color(quiet), Color(panel), Color(outline), Color(rule), Color(bright), Color(bright), Color(field), Color(bright), Color(field), Color(panel), alarm)

private val days = mapOf(
    Place.Home to day(0xFFFFFFFF, 0xFF1B0F0B, 0xFF6B625F, 0xFFF1F1F0, 0xFF96918F, 0xFFDBD9D8, 0xFFFFFFFF, 0xFFB3261E).copy(pop = Color(0xFFFF6540)),
    Place.Training to day(0xFFFF6540, 0xFF210600, 0xFF42140A, 0xFFED5D3B, 0xFF802F1C, 0xFFDB5636, 0xFFFFE0D6, 0xFF5C0A12),
    Place.Food to day(0xFFFFC62E, 0xFF2B1D00, 0xFF5F460A, 0xFFEEB82A, 0xFF8F6C16, 0xFFDDAB27, 0xFFFFEBB0, 0xFF9A1008),
    Place.Health to Ground(
        Color(0xFF1F3FE0), Color.White, Color(0xFFE4E8FB), Color(0xFF3C58E4), Color(0xFF93A3F0), Color(0xFF435EE5),
        Color.White, Color(0xFFFFC62E), Color(0xFF2B1D00), Color.White, Color(0xFF1F3FE0), Color(0xFF1733BE), Color(0xFFFFD0C7),
    ),
    Place.Friends to day(0xFF6FE3AE, 0xFF04251A, 0xFF1E533E, 0xFF66D4A2, 0xFF367E60, 0xFF5EC596, 0xFFC9F7E0, 0xFF8C0C10),
    Place.Sky to day(0xFF93D2FF, 0xFF03223B, 0xFF254C69, 0xFF87C4EF, 0xFF457395, 0xFF7CB6E0, 0xFFD6EEFF, 0xFF8C0C10),
    Place.Blush to day(0xFFFFD6C9, 0xFF2A0A02, 0xFF6C4940, 0xFFEEC6B9, 0xFF997469, 0xFFDDB5A9, 0xFFFFE9E2, 0xFF9A1008).copy(pop = Color(0xFFFF6540)),
    Place.Night to evening(0xFF1C0803, 0xFFFFEDE6, 0xFFB09A92, 0xFF37241F, 0xFF75605A, 0xFF40302B, 0xFFFF7452),
)

private val evenings = mapOf(
    Place.Home to evening(0xFF120D0B, 0xFFF6ECE7, 0xFF9F9793, 0xFF292321, 0xFF66605C, 0xFF36312E, 0xFFFF7452),
    Place.Training to evening(0xFF260B04, 0xFFFFD9CC, 0xFFAE8D82, 0xFF3C2018, 0xFF7B5B52, 0xFF492C24, 0xFFFF7452),
    Place.Food to evening(0xFF241800, 0xFFFFE9B0, 0xFFAE9B6F, 0xFF3A2D12, 0xFF756541, 0xFF47391C, 0xFFFFC62E),
    Place.Health to evening(0xFF0B1445, 0xFFE3E8FF, 0xFF969CBD, 0xFF212958, 0xFF5D658C, 0xFF2E3663, 0xFF8FA2FF),
    Place.Friends to evening(0xFF04231A, 0xFFCFF7E4, 0xFF84A899, 0xFF18382E, 0xFF4F7165, 0xFF24453A, 0xFF5FDCA4),
    Place.Sky to evening(0xFF04202F, 0xFFD3EEFF, 0xFF88A4B4, 0xFF193544, 0xFF536E7E, 0xFF254150, 0xFF7CC7FA),
    Place.Blush to evening(0xFF33170E, 0xFFFFDDD2, 0xFFB8988D, 0xFF472B22, 0xFF83645A, 0xFF54372D, 0xFFFF9B80),
    Place.Night to evening(0xFF000000, 0xFFFFEDE6, 0xFF9E8F89, 0xFF1F1512, 0xFF6B5E59, 0xFF2E2320, 0xFFFF7452),
)

/** The bar with the parts of the app, and the panel under a workout. They stay dark on every colour. */
val Night = night

private fun Ground.scheme(): ColorScheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = action, onPrimary = onAction, primaryContainer = panel, onPrimaryContainer = ink,
    secondary = ink, onSecondary = field, secondaryContainer = action, onSecondaryContainer = onAction,
    tertiary = pop, onTertiary = onPop, tertiaryContainer = panel, onTertiaryContainer = ink,
    background = field, onBackground = ink, surface = field, onSurface = ink, surfaceVariant = panel, onSurfaceVariant = quiet,
    surfaceContainerLowest = sheet, surfaceContainerLow = sheet, surfaceContainer = sheet, surfaceContainerHigh = sheet, surfaceContainerHighest = panel,
    inverseSurface = night, inverseOnSurface = Color.White, inversePrimary = Color(0xFFFFB49F),
    outline = outline, outlineVariant = rule, error = error, onError = field, errorContainer = panel, onErrorContainer = ink,
)

private val daySchemes = days.mapValues { it.value.scheme() }
private val eveningSchemes = evenings.mapValues { it.value.scheme() }

val LocalGround = staticCompositionLocalOf { days.getValue(Place.Home) }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalEvening = staticCompositionLocalOf { false }

private val funnel = FontFamily(Font(R.font.funnel_medium, FontWeight.Medium), Font(R.font.funnel_bold, FontWeight.Bold), Font(R.font.funnel_black, FontWeight.ExtraBold))
private val tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/** Large text breaks into lines of about the same length, without one lost letter on the last line. */
private fun TextStyle.balanced() = copy(lineBreak = LineBreak.Heading)

private fun face(size: Int, weight: FontWeight, line: Double, spacing: Double = 0.0) =
    TextStyle(fontFamily = funnel, fontWeight = weight, fontSize = size.sp, lineHeight = line.em, letterSpacing = spacing.em, lineHeightStyle = tight)

/** The numbers and names that lead a screen. */
object Figure {
    val giant = face(92, FontWeight.ExtraBold, 0.96, -0.04)
    val large = face(60, FontWeight.ExtraBold, 1.0, -0.035)
    val medium = face(36, FontWeight.ExtraBold, 1.05, -0.03)
    val small = face(24, FontWeight.Bold, 1.15, -0.02)
}

private val typography = Typography(
    displayLarge = Figure.giant,
    displayMedium = Figure.large,
    displaySmall = face(50, FontWeight.ExtraBold, 0.98, -0.035).balanced(),
    headlineLarge = face(40, FontWeight.ExtraBold, 1.0, -0.03).balanced(),
    headlineMedium = face(34, FontWeight.ExtraBold, 1.04, -0.025).balanced(),
    headlineSmall = face(28, FontWeight.ExtraBold, 1.08, -0.02).balanced(),
    titleLarge = face(24, FontWeight.Bold, 1.15, -0.015),
    titleMedium = face(19, FontWeight.Bold, 1.25, -0.01),
    titleSmall = face(16, FontWeight.Bold, 1.3),
    bodyLarge = face(17, FontWeight.Medium, 1.35),
    bodyMedium = face(15, FontWeight.Medium, 1.4),
    bodySmall = face(13, FontWeight.Medium, 1.4),
    labelLarge = face(16, FontWeight.Bold, 1.25),
    labelMedium = face(14, FontWeight.Bold, 1.25),
    labelSmall = face(13, FontWeight.Medium, 1.25),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(18.dp), small = RoundedCornerShape(20.dp), medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(30.dp), extraLarge = RoundedCornerShape(38.dp),
)

/** [theme] is "light", "dark" or empty to follow the device. */
@Composable
fun CadansTheme(theme: String = "", place: Place = Place.Home, content: @Composable () -> Unit) {
    val evening = when (theme) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val resolver = LocalContext.current.contentResolver
    val still = remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    CompositionLocalProvider(LocalEvening provides evening, LocalReducedMotion provides still) { Painted(place, content) }
}

/** Everything inside has the colours of [place]. */
@Composable
fun Painted(place: Place, content: @Composable () -> Unit) {
    val evening = LocalEvening.current
    val ground = groundOf(place)
    MaterialTheme(colorScheme = (if (evening) eveningSchemes else daySchemes).getValue(place), typography = typography, shapes = shapes) {
        CompositionLocalProvider(
            LocalGround provides ground, LocalContentColor provides ground.ink, LocalIndication provides SpringPress,
            LocalTextStyle provides typography.bodyLarge, content = content,
        )
    }
}

@Composable
fun groundOf(place: Place): Ground = (if (LocalEvening.current) evenings else days).getValue(place)

/** Makes the clock, the battery and the buttons of the phone readable on this colour. */
@Composable
fun StatusBarOn(ground: Ground) {
    val view = LocalView.current
    LaunchedEffect(ground.field, ground.dark) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).run {
            isAppearanceLightStatusBars = !ground.dark
            isAppearanceLightNavigationBars = !ground.dark
        }
        // Newer versions put a veil behind their buttons themselves, in a shade that suits them.
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < 29) window.navigationBarColor = ground.field.copy(alpha = 0.9f).toArgb()
    }
}
