package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SayDarkColorScheme = darkColorScheme(
    primary = SayOlivePrimary,
    onPrimary = Color(0xFF0E1802),
    primaryContainer = SayOliveContainer,
    onPrimaryContainer = Color(0xFFD9F99D),
    secondary = SayAmberGold,
    onSecondary = Color(0xFF1F1200),
    secondaryContainer = SayAmberContainer,
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = SayDeepNavy,
    onTertiary = Color(0xFFE2E8F0),
    tertiaryContainer = Color(0xFF1E293B),
    onTertiaryContainer = Color(0xFFCBD5E1),
    background = SayObsidian,
    onBackground = SayTextPrimaryDark,
    surface = SaySurfaceDark,
    onSurface = SayTextPrimaryDark,
    surfaceVariant = SaySurfaceElevated,
    onSurfaceVariant = SayTextSecondaryDark,
    outline = SayOutlineDark,
    error = SayCrimson,
    onError = Color.White,
    errorContainer = SayCrimsonContainer,
    onErrorContainer = Color(0xFFFECACA)
)

private val SayLightColorScheme = lightColorScheme(
    primary = SayOliveLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F99D),
    onPrimaryContainer = Color(0xFF1A2E05),
    secondary = SayAmberLightAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = SayDeepNavy,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE2E8F0),
    onTertiaryContainer = Color(0xFF0F172A),
    background = SayCreamLight,
    onBackground = SayTextPrimaryLight,
    surface = SaySurfaceLight,
    onSurface = SayTextPrimaryLight,
    surfaceVariant = SaySurfaceVariantLight,
    onSurfaceVariant = SayTextSecondaryLight,
    outline = SayOutlineLight,
    error = SayCrimson,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

val SayShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SayTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SayDarkColorScheme else SayLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = SayTypography,
        shapes = SayShapes,
        content = content
    )
}
