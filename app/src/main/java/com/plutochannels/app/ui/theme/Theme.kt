package com.plutochannels.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object PlutoColors {
    val Background = Color(0xFF0B0D10)
    val Surface = Color(0xFF14181E)
    val SurfaceElevated = Color(0xFF1C222B)
    val SurfaceHover = Color(0xFF232B36)
    val Border = Color(0xFF252C36)
    val BorderStrong = Color(0xFF333D4B)

    val Yellow = Color(0xFFF5E600)
    val YellowSoft = Color(0x22F5E600)
    val OnYellow = Color(0xFF0B0D10)

    val LiveGreen = Color(0xFF22C55E)
    val LiveGreenSoft = Color(0x2222C55E)
    val InfoBlue = Color(0xFF38BDF8)
    val InfoBlueSoft = Color(0x2238BDF8)
    val WarnAmber = Color(0xFFF59E0B)
    val WarnAmberSoft = Color(0x22F59E0B)
    val ErrorRed = Color(0xFFEF4444)
    val ErrorRedSoft = Color(0x22EF4444)

    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)
}

private val PlutoDarkScheme = darkColorScheme(
    primary = PlutoColors.Yellow,
    onPrimary = PlutoColors.OnYellow,
    secondary = PlutoColors.InfoBlue,
    onSecondary = PlutoColors.Background,
    background = PlutoColors.Background,
    onBackground = PlutoColors.TextPrimary,
    surface = PlutoColors.Surface,
    onSurface = PlutoColors.TextPrimary,
    surfaceVariant = PlutoColors.SurfaceElevated,
    onSurfaceVariant = PlutoColors.TextSecondary,
    outline = PlutoColors.Border,
    error = PlutoColors.ErrorRed,
    onError = Color.White
)

private val PlutoTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun PlutoChannelsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PlutoDarkScheme,
        typography = PlutoTypography,
        content = content
    )
}
