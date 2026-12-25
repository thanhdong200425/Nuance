package com.nuance.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object NuancePalette {
    // Light (Warm Paper)
    val LightBackground = Color(0xFFFAF8F4)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFF2EEE6)
    val LightInk = Color(0xFF1C1917)
    val LightMuted = Color(0xFF6B645C)
    val LightAccent = Color(0xFFC25934)
    val LightSaved = Color(0xFF2F6F4E)

    // Dark (Warm Charcoal)
    val DarkBackground = Color(0xFF181715)
    val DarkSurface = Color(0xFF22201D)
    val DarkSurfaceVariant = Color(0xFF2A2723)
    val DarkInk = Color(0xFFF5F2EB)
    val DarkMuted = Color(0xFFA8A095)
    val DarkAccent = Color(0xFFE07A52)
    val DarkSaved = Color(0xFF68B88E)
}

private val LightColors = lightColorScheme(
    primary = NuancePalette.LightAccent,
    onPrimary = Color.White,
    secondary = NuancePalette.LightSaved,
    onSecondary = Color.White,
    background = NuancePalette.LightBackground,
    onBackground = NuancePalette.LightInk,
    surface = NuancePalette.LightSurface,
    onSurface = NuancePalette.LightInk,
    surfaceVariant = NuancePalette.LightSurfaceVariant,
    onSurfaceVariant = NuancePalette.LightMuted,
)

private val DarkColors = darkColorScheme(
    primary = NuancePalette.DarkAccent,
    onPrimary = NuancePalette.DarkBackground,
    secondary = NuancePalette.DarkSaved,
    onSecondary = NuancePalette.DarkBackground,
    background = NuancePalette.DarkBackground,
    onBackground = NuancePalette.DarkInk,
    surface = NuancePalette.DarkSurface,
    onSurface = NuancePalette.DarkInk,
    surfaceVariant = NuancePalette.DarkSurfaceVariant,
    onSurfaceVariant = NuancePalette.DarkMuted,
)

private val NuanceTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

@Composable
fun NuanceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = NuanceTypography,
        content = content,
    )
}
