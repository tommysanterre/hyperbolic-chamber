package ca.tommysanterre.snackloop

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

val DisplayFontFamily = FontFamily(
    Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
    Font(R.font.space_grotesk_bold, FontWeight.Bold)
)

val BodyFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

@Immutable
data class ChamberExtendedColors(
    val kiGold: Color,
    val kiGoldContainer: Color,
    val onKiGoldContainer: Color,
    val readySurface: Color,
    val onReadySurface: Color
)

private val LightChamberColors = ChamberExtendedColors(
    kiGold = Color(0xFF9A6800),
    kiGoldContainer = Color(0xFFFCE8A8),
    onKiGoldContainer = Color(0xFF332100),
    readySurface = Color(0xFFDCF2E4),
    onReadySurface = Color(0xFF0F4026)
)

private val DarkChamberColors = ChamberExtendedColors(
    kiGold = Color(0xFFF4C44E),
    kiGoldContainer = Color(0xFF3D2E08),
    onKiGoldContainer = Color(0xFFFFE8A3),
    readySurface = Color(0xFF143324),
    onReadySurface = Color(0xFF8EE2B2)
)

val LocalChamberColors = staticCompositionLocalOf { LightChamberColors }

object ChamberTheme {
    val extended: ChamberExtendedColors
        @Composable get() = LocalChamberColors.current
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B4D7A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD4E6F6),
    onPrimaryContainer = Color(0xFF0B2844),
    secondary = Color(0xFF565A61),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6E2D8),
    onSecondaryContainer = Color(0xFF23262B),
    tertiary = Color(0xFF9A6800),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFCE8A8),
    onTertiaryContainer = Color(0xFF332100),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFAF8F2),
    onBackground = Color(0xFF181A1E),
    surface = Color(0xFFFAF8F2),
    onSurface = Color(0xFF181A1E),
    surfaceVariant = Color(0xFFEBE6D9),
    onSurfaceVariant = Color(0xFF52504A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3EFE4),
    surfaceContainer = Color(0xFFECE6D8),
    surfaceContainerHigh = Color(0xFFE3DCCB),
    surfaceContainerHighest = Color(0xFFD8D0BC),
    outline = Color(0xFF837E72),
    outlineVariant = Color(0xFFDDD7C8),
    inverseSurface = Color(0xFF24272D),
    inverseOnSurface = Color(0xFFF4F1E8),
    inversePrimary = Color(0xFF88C2F8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF88C2F8),
    onPrimary = Color(0xFF06243E),
    primaryContainer = Color(0xFF173B5E),
    onPrimaryContainer = Color(0xFFD6EAFC),
    secondary = Color(0xFFB8BCC4),
    onSecondary = Color(0xFF22252A),
    secondaryContainer = Color(0xFF2B303A),
    onSecondaryContainer = Color(0xFFE4E6EA),
    tertiary = Color(0xFFF4C44E),
    onTertiary = Color(0xFF2E1F00),
    tertiaryContainer = Color(0xFF3D2E08),
    onTertiaryContainer = Color(0xFFFFE8A3),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF111317),
    onBackground = Color(0xFFF2EFE7),
    surface = Color(0xFF111317),
    onSurface = Color(0xFFF2EFE7),
    surfaceVariant = Color(0xFF242932),
    onSurfaceVariant = Color(0xFFB5B0A4),
    surfaceContainerLowest = Color(0xFF0B0D10),
    surfaceContainerLow = Color(0xFF181B21),
    surfaceContainer = Color(0xFF1F232B),
    surfaceContainerHigh = Color(0xFF282D37),
    surfaceContainerHighest = Color(0xFF323845),
    outline = Color(0xFF69655B),
    outlineVariant = Color(0xFF2D323B),
    inverseSurface = Color(0xFFF2EFE7),
    inverseOnSurface = Color(0xFF181A1E),
    inversePrimary = Color(0xFF1B4D7A)
)

private val HyperbolicTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.15).sp
    ),
    titleMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.1.sp
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp
    ),
    labelSmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.35.sp
    )
)

private val HyperbolicShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun isReduceMotionEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    ) == 0f
}.getOrDefault(false)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun HyperbolicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val extendedColors = if (darkTheme) DarkChamberColors else LightChamberColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalChamberColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HyperbolicTypography,
            shapes = HyperbolicShapes,
            content = content
        )
    }
}
