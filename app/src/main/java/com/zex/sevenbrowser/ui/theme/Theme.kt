package com.zex.sevenbrowser.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightPalette = lightColorScheme(
    primary = Color(0xFF1B4F9C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3ECFA),
    onPrimaryContainer = Color(0xFF174284),
    secondary = Color(0xFF3E4C5E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEEF1F5),
    onSecondaryContainer = Color(0xFF14181F),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF14181F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14181F),
    surfaceVariant = Color(0xFFEEF1F5),
    onSurfaceVariant = Color(0xFF4B5563),
    outline = Color(0xFF647082),
    outlineVariant = Color(0xFFD9DFE7),
    error = Color(0xFFB42318),
    onError = Color(0xFFFFFFFF)
)

private val DarkPalette = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF0D2347),
    primaryContainer = Color(0xFF1E3252),
    onPrimaryContainer = Color(0xFFD6E5FC),
    secondary = Color(0xFFB0BCCB),
    onSecondary = Color(0xFF18202B),
    secondaryContainer = Color(0xFF232934),
    onSecondaryContainer = Color(0xFFE8ECF1),
    background = Color(0xFF111419),
    onBackground = Color(0xFFE8ECF1),
    surface = Color(0xFF181C23),
    onSurface = Color(0xFFE8ECF1),
    surfaceVariant = Color(0xFF232934),
    onSurfaceVariant = Color(0xFF9AA5B4),
    outline = Color(0xFF7F8C9E),
    outlineVariant = Color(0xFF2F3643),
    error = Color(0xFFF29089),
    onError = Color(0xFF470D0A)
)

private val IncognitoPalette: ColorScheme = darkColorScheme(
    primary = Color(0xFFC5CEDB),
    onPrimary = Color(0xFF1A1D24),
    primaryContainer = Color(0xFF323746),
    onPrimaryContainer = Color(0xFFECEFF4),
    secondary = Color(0xFFA3AAB8),
    onSecondary = Color(0xFF1A1D24),
    secondaryContainer = Color(0xFF242832),
    onSecondaryContainer = Color(0xFFECEFF4),
    background = Color(0xFF15181F),
    onBackground = Color(0xFFECEFF4),
    surface = Color(0xFF1A1D24),
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = Color(0xFF242832),
    onSurfaceVariant = Color(0xFFA3AAB8),
    outline = Color(0xFF7F8C9E),
    outlineVariant = Color(0xFF343A47),
    error = Color(0xFFF29089),
    onError = Color(0xFF470D0A)
)

private val BrowserTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

private val BrowserShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SevenBrowserTheme(
    darkTheme: Boolean,
    incognito: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = when {
        incognito -> IncognitoPalette
        darkTheme -> DarkPalette
        else -> LightPalette
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = BrowserTypography,
        shapes = BrowserShapes,
        content = content
    )
}
