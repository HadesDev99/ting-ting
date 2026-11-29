package com.tuan.tingting.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BlueSoftSurface,
    onPrimaryContainer = BrandBlueDark,
    secondary = IndigoAccent,
    onSecondary = Color.White,
    secondaryContainer = IndigoSoft,
    onSecondaryContainer = IndigoAccent,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    error = CoralRed,
    errorContainer = CoralContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = BrandBlueLight,
    onPrimary = Color(0xFF0A192F),
    primaryContainer = BlueContainerDark,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFA5B4FC),
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = Color(0xFF312E81),
    onSecondaryContainer = Color(0xFFE0E7FF),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    error = Color(0xFFFB7185),
    errorContainer = Color(0xFF881337)
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Immutable
data class BadgeColors(
    val container: Color,
    val onContainer: Color
)

private val LocalIsDarkTheme = compositionLocalOf<Boolean?> { null }

object TingTingBadgeColors {
    val warning: BadgeColors
        @Composable
        get() = if (LocalIsDarkTheme.current ?: isSystemInDarkTheme()) {
            BadgeColors(
                container = AmberBadgeDarkContainer,
                onContainer = AmberBadgeDarkOnContainer
            )
        } else {
            BadgeColors(
                container = AmberBadgeLightContainer,
                onContainer = AmberBadgeLightOnContainer
            )
        }

    val error: BadgeColors
        @Composable
        get() = if (LocalIsDarkTheme.current ?: isSystemInDarkTheme()) {
            BadgeColors(
                container = CoralBadgeDarkContainer,
                onContainer = CoralBadgeDarkOnContainer
            )
        } else {
            BadgeColors(
                container = CoralBadgeLightContainer,
                onContainer = CoralBadgeLightOnContainer
            )
        }

    val info: BadgeColors
        @Composable
        get() = if (LocalIsDarkTheme.current ?: isSystemInDarkTheme()) {
            BadgeColors(
                container = IndigoBadgeDarkContainer,
                onContainer = IndigoBadgeDarkOnContainer
            )
        } else {
            BadgeColors(
                container = IndigoBadgeLightContainer,
                onContainer = IndigoBadgeLightOnContainer
            )
        }
}

@Composable
fun TingTingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
