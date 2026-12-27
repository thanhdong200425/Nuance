package com.nuance.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nuance.app.R
import com.nuance.app.data.model.ThemeMode
import com.nuance.app.ui.components.NuanceMotion

object NuanceFonts {
    val EditorialSerif = FontFamily(
        Font(R.font.spectral_medium, FontWeight.Medium),
        Font(R.font.spectral_semibold, FontWeight.SemiBold),
        Font(R.font.spectral_bold, FontWeight.Bold),
    )

    val UiSans = FontFamily(
        Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
        Font(R.font.be_vietnam_pro_italic, FontWeight.Normal, FontStyle.Italic),
        Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
        Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
        Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
    )
}

object NuancePalette {
    // Light (Warm Paper)
    val LightBackground = Color(0xFFFAF8F4)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFF2EEE6)
    val LightInk = Color(0xFF1C1917)
    val LightMuted = Color(0xFF6B645C)
    val LightAccent = Color(0xFFC25934)
    val LightAccentContainer = Color(0xFFF8E9E2)
    val LightSaved = Color(0xFF2F6F4E)
    val LightSavedContainer = Color(0xFFE4F1EA)
    val LightOutline = Color(0xFFE5DDD0)
    val LightOutlineVariant = Color(0xFFEFE9DF)
    val LightError = Color(0xFFB53D30)
    val LightErrorContainer = Color(0xFFFBEAE8)

    // Dark (Warm Charcoal)
    val DarkBackground = Color(0xFF181715)
    val DarkSurface = Color(0xFF22201D)
    val DarkSurfaceVariant = Color(0xFF2A2723)
    val DarkInk = Color(0xFFF5F2EB)
    val DarkMuted = Color(0xFFA8A095)
    val DarkAccent = Color(0xFFE07A52)
    val DarkAccentContainer = Color(0xFF3A251D)
    val DarkSaved = Color(0xFF68B88E)
    val DarkSavedContainer = Color(0xFF1D3227)
    val DarkOutline = Color(0xFF35312C)
    val DarkOutlineVariant = Color(0xFF2B2723)
    val DarkError = Color(0xFFE57368)
    val DarkErrorContainer = Color(0xFF3B1E1B)
}

private val LightColors = lightColorScheme(
    primary = NuancePalette.LightAccent,
    onPrimary = Color.White,
    primaryContainer = NuancePalette.LightAccentContainer,
    onPrimaryContainer = NuancePalette.LightAccent,
    secondary = NuancePalette.LightSaved,
    onSecondary = Color.White,
    secondaryContainer = NuancePalette.LightSavedContainer,
    onSecondaryContainer = NuancePalette.LightSaved,
    background = NuancePalette.LightBackground,
    onBackground = NuancePalette.LightInk,
    surface = NuancePalette.LightSurface,
    onSurface = NuancePalette.LightInk,
    surfaceVariant = NuancePalette.LightSurfaceVariant,
    onSurfaceVariant = NuancePalette.LightMuted,
    outline = NuancePalette.LightOutline,
    outlineVariant = NuancePalette.LightOutlineVariant,
    error = NuancePalette.LightError,
    onError = Color.White,
    errorContainer = NuancePalette.LightErrorContainer,
    onErrorContainer = NuancePalette.LightError,
)

private val DarkColors = darkColorScheme(
    primary = NuancePalette.DarkAccent,
    onPrimary = NuancePalette.DarkBackground,
    primaryContainer = NuancePalette.DarkAccentContainer,
    onPrimaryContainer = NuancePalette.DarkAccent,
    secondary = NuancePalette.DarkSaved,
    onSecondary = NuancePalette.DarkBackground,
    secondaryContainer = NuancePalette.DarkSavedContainer,
    onSecondaryContainer = NuancePalette.DarkSaved,
    background = NuancePalette.DarkBackground,
    onBackground = NuancePalette.DarkInk,
    surface = NuancePalette.DarkSurface,
    onSurface = NuancePalette.DarkInk,
    surfaceVariant = NuancePalette.DarkSurfaceVariant,
    onSurfaceVariant = NuancePalette.DarkMuted,
    outline = NuancePalette.DarkOutline,
    outlineVariant = NuancePalette.DarkOutlineVariant,
    error = NuancePalette.DarkError,
    onError = NuancePalette.DarkBackground,
    errorContainer = NuancePalette.DarkErrorContainer,
    onErrorContainer = NuancePalette.DarkError,
)

private val NuanceTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = NuanceFonts.EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = NuanceFonts.EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = NuanceFonts.EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = NuanceFonts.EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = NuanceFonts.UiSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = NuanceFonts.UiSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.05).sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = NuanceFonts.UiSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = NuanceFonts.UiSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = NuanceFonts.UiSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = NuanceFonts.UiSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = NuanceFonts.UiSans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = NuanceFonts.UiSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
    ),
)

@Composable
fun NuanceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val targetScheme = if (darkTheme) DarkColors else LightColors
    val animatedScheme = targetScheme.animateNuanceColors()

    MaterialTheme(
        colorScheme = animatedScheme,
        typography = NuanceTypography,
        content = content,
    )
}

@Composable
private fun ColorScheme.animateNuanceColors(): ColorScheme {
    val spec = NuanceMotion.ColorSpec
    val animPrimary by animateColorAsState(primary, spec, label = "themePrimary")
    val animOnPrimary by animateColorAsState(onPrimary, spec, label = "themeOnPrimary")
    val animPrimaryContainer by animateColorAsState(primaryContainer, spec, label = "themePrimaryContainer")
    val animOnPrimaryContainer by animateColorAsState(onPrimaryContainer, spec, label = "themeOnPrimaryContainer")
    val animSecondary by animateColorAsState(secondary, spec, label = "themeSecondary")
    val animOnSecondary by animateColorAsState(onSecondary, spec, label = "themeOnSecondary")
    val animSecondaryContainer by animateColorAsState(secondaryContainer, spec, label = "themeSecondaryContainer")
    val animOnSecondaryContainer by animateColorAsState(onSecondaryContainer, spec, label = "themeOnSecondaryContainer")
    val animBackground by animateColorAsState(background, spec, label = "themeBackground")
    val animOnBackground by animateColorAsState(onBackground, spec, label = "themeOnBackground")
    val animSurface by animateColorAsState(surface, spec, label = "themeSurface")
    val animOnSurface by animateColorAsState(onSurface, spec, label = "themeOnSurface")
    val animSurfaceVariant by animateColorAsState(surfaceVariant, spec, label = "themeSurfaceVariant")
    val animOnSurfaceVariant by animateColorAsState(onSurfaceVariant, spec, label = "themeOnSurfaceVariant")
    val animOutline by animateColorAsState(outline, spec, label = "themeOutline")
    val animOutlineVariant by animateColorAsState(outlineVariant, spec, label = "themeOutlineVariant")
    val animError by animateColorAsState(error, spec, label = "themeError")
    val animOnError by animateColorAsState(onError, spec, label = "themeOnError")
    val animErrorContainer by animateColorAsState(errorContainer, spec, label = "themeErrorContainer")
    val animOnErrorContainer by animateColorAsState(onErrorContainer, spec, label = "themeOnErrorContainer")

    if (
        animPrimary == primary &&
        animOnPrimary == onPrimary &&
        animPrimaryContainer == primaryContainer &&
        animOnPrimaryContainer == onPrimaryContainer &&
        animSecondary == secondary &&
        animOnSecondary == onSecondary &&
        animSecondaryContainer == secondaryContainer &&
        animOnSecondaryContainer == onSecondaryContainer &&
        animBackground == background &&
        animOnBackground == onBackground &&
        animSurface == surface &&
        animOnSurface == onSurface &&
        animSurfaceVariant == surfaceVariant &&
        animOnSurfaceVariant == onSurfaceVariant &&
        animOutline == outline &&
        animOutlineVariant == outlineVariant &&
        animError == error &&
        animOnError == onError &&
        animErrorContainer == errorContainer &&
        animOnErrorContainer == onErrorContainer
    ) {
        return this
    }

    return copy(
        primary = animPrimary,
        onPrimary = animOnPrimary,
        primaryContainer = animPrimaryContainer,
        onPrimaryContainer = animOnPrimaryContainer,
        secondary = animSecondary,
        onSecondary = animOnSecondary,
        secondaryContainer = animSecondaryContainer,
        onSecondaryContainer = animOnSecondaryContainer,
        background = animBackground,
        onBackground = animOnBackground,
        surface = animSurface,
        onSurface = animOnSurface,
        surfaceVariant = animSurfaceVariant,
        onSurfaceVariant = animOnSurfaceVariant,
        outline = animOutline,
        outlineVariant = animOutlineVariant,
        error = animError,
        onError = animOnError,
        errorContainer = animErrorContainer,
        onErrorContainer = animOnErrorContainer,
    )
}

@Composable
fun NuanceTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    NuanceTheme(darkTheme = useDark, content = content)
}
