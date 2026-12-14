package eu.rj.birthdays.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.rj.birthdays.data.Kind
import eu.rj.birthdays.data.Settings
import eu.rj.birthdays.data.ThemeMode

private val JessyLight = lightColorScheme(
    primary = Color(0xFF9A2A68), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD8E8), onPrimaryContainer = Color(0xFF3D0024),
    secondary = Color(0xFF735763), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E5), onSecondaryContainer = Color(0xFF2A1520),
    tertiary = Color(0xFF8A4F24), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDCC2), onTertiaryContainer = Color(0xFF2E1500),
    background = Color(0xFFFFF8F8), onBackground = Color(0xFF22191C),
    surface = Color(0xFFFFF8F8), onSurface = Color(0xFF22191C),
    surfaceVariant = Color(0xFFF2DDE2), onSurfaceVariant = Color(0xFF514347),
    outline = Color(0xFF837377), outlineVariant = Color(0xFFD5C2C6),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFF0F3),
    surfaceContainer = Color(0xFFF9EAED), surfaceContainerHigh = Color(0xFFF3E4E7),
    surfaceContainerHighest = Color(0xFFEDDFE1), surfaceDim = Color(0xFFE6D6D9), surfaceBright = Color(0xFFFFF8F8),
    inverseSurface = Color(0xFF382E31), inverseOnSurface = Color(0xFFFEEDF0), inversePrimary = Color(0xFFFFAFD3),
    error = Color(0xFFBA1A1A), onError = Color.White, errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
)

private val JessyDark = darkColorScheme(
    primary = Color(0xFFFFAFD3), onPrimary = Color(0xFF5E1140),
    primaryContainer = Color(0xFF7D1150), onPrimaryContainer = Color(0xFFFFD8E8),
    secondary = Color(0xFFE1BDCB), onSecondary = Color(0xFF412A35),
    secondaryContainer = Color(0xFF5A3F4B), onSecondaryContainer = Color(0xFFFFD9E5),
    tertiary = Color(0xFFFFB68A), onTertiary = Color(0xFF4F2500),
    tertiaryContainer = Color(0xFF6D390F), onTertiaryContainer = Color(0xFFFFDCC2),
    background = Color(0xFF191113), onBackground = Color(0xFFEFDFE2),
    surface = Color(0xFF191113), onSurface = Color(0xFFEFDFE2),
    surfaceVariant = Color(0xFF514347), onSurfaceVariant = Color(0xFFD5C2C6),
    outline = Color(0xFF9E8C91), outlineVariant = Color(0xFF514347),
    surfaceContainerLowest = Color(0xFF140C0E), surfaceContainerLow = Color(0xFF22191C),
    surfaceContainer = Color(0xFF261D20), surfaceContainerHigh = Color(0xFF31282A),
    surfaceContainerHighest = Color(0xFF3C3235), surfaceDim = Color(0xFF191113), surfaceBright = Color(0xFF41373A),
    inverseSurface = Color(0xFFEFDFE2), inverseOnSurface = Color(0xFF382E31), inversePrimary = Color(0xFF9A2A68),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005), errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private val AppTypography: Typography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
        displayMedium = t.displayMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.SemiBold),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

data class ExtraColors(
    val petContainer: Color,
    val onPetContainer: Color,
    val gold: Color,
    val isDark: Boolean,
)

val LocalExtraColors = staticCompositionLocalOf { ExtraColors(Color(0xFFCDEFD0), Color(0xFF0F3818), Color(0xFFFFC94D), false) }

@Composable
fun BirthdayTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colors = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> JessyDark
        else -> JessyLight
    }
    val extra = if (dark) ExtraColors(Color(0xFF2C4F33), Color(0xFFCDEFD0), Color(0xFFFFD66E), true)
    else ExtraColors(Color(0xFFCDEFD0), Color(0xFF0F3818), Color(0xFFE5A400), false)
    androidx.compose.runtime.CompositionLocalProvider(LocalExtraColors provides extra) {
        MaterialExpressiveTheme(
            colorScheme = colors,
            motionScheme = MotionScheme.expressive(),
            shapes = AppShapes,
            typography = AppTypography,
            content = content,
        )
    }
}

/** Container-/Inhaltsfarbe pro Art – damit Menschen, Katzen & Co. sofort unterscheidbar sind. */
@Composable
@ReadOnlyComposable
fun kindColors(kind: Kind): Pair<Color, Color> {
    val c: ColorScheme = MaterialTheme.colorScheme
    val e = LocalExtraColors.current
    return when (kind) {
        Kind.HUMAN -> c.primaryContainer to c.onPrimaryContainer
        Kind.CAT -> c.tertiaryContainer to c.onTertiaryContainer
        Kind.DOG -> c.secondaryContainer to c.onSecondaryContainer
        Kind.PET -> e.petContainer to e.onPetContainer
    }
}

/** Sanfte Verlaufspaare für Avatare ohne Foto. */
val AvatarGradients = listOf(
    Color(0xFFFFB3CF) to Color(0xFFFF7EB0),
    Color(0xFFFFD6A5) to Color(0xFFFFAD6B),
    Color(0xFFB9E5FF) to Color(0xFF7CC3FF),
    Color(0xFFCDB8FF) to Color(0xFF9D7BFF),
    Color(0xFFB8F0C8) to Color(0xFF6FD39A),
    Color(0xFFFFF0A8) to Color(0xFFFFD34D),
    Color(0xFFFFC2C2) to Color(0xFFFF8A8A),
    Color(0xFFB6F2EC) to Color(0xFF5ED6C6),
)
