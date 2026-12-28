package com.dlauncher.tv.ui.theme

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object DColors {
    val Background = Color(0xFF07090D)
    val Surface = Color(0xFF141923)
    val SurfaceElevated = Color(0xFF1B2331)
    val SurfaceGlass = Color(0xCC141923)
    val Border = Color(0x1FFFFFFF)
    val BorderStrong = Color(0x38FFFFFF)
    val Accent = Color(0xFF2E7DFF)
    val AccentGlow = Color(0x662E7DFF)
    val AccentSoft = Color(0x262E7DFF)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val Success = Color(0xFF22C55E)
    val Warning = Color(0xFFF59E0B)
    val Danger = Color(0xFFEF4444)
    val GamingAccent = Color(0xFF38BDF8)
}

@Immutable
data class DLauncherScale(
    val isTv: Boolean,
    val isCompact: Boolean,
    val overscanH: Dp,
    val overscanV: Dp,
    val cardCorner: Dp,
    val gridColumns: Int,
    val scaleFactor: Float
)

val LocalDScale = staticCompositionLocalOf {
    DLauncherScale(
        isTv = true,
        isCompact = false,
        overscanH = 28.dp,
        overscanV = 20.dp,
        cardCorner = 14.dp,
        gridColumns = 5,
        scaleFactor = 1f
    )
}

fun Modifier.overscanSafe(scale: DLauncherScale): Modifier =
    this.padding(horizontal = scale.overscanH, vertical = scale.overscanV)

private val DarkColorScheme = darkColorScheme(
    primary = DColors.Accent,
    onPrimary = Color.White,
    secondary = DColors.GamingAccent,
    onSecondary = Color.White,
    background = DColors.Background,
    onBackground = DColors.TextPrimary,
    surface = DColors.Surface,
    onSurface = DColors.TextPrimary,
    surfaceVariant = DColors.SurfaceElevated,
    onSurfaceVariant = DColors.TextSecondary,
    outline = DColors.Border,
    error = DColors.Danger
)

private val DTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 56.sp,
        lineHeight = 62.sp,
        letterSpacing = (-1.5).sp,
        color = DColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        color = DColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = DColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = DColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
        color = DColors.TextSecondary
    )
)

@Composable
fun DLauncherTheme(content: @Composable () -> Unit) {
    val config = LocalConfiguration.current
    val widthDp = config.screenWidthDp
    val scale = when {
        widthDp >= 1200 -> DLauncherScale(
            isTv = true, isCompact = false,
            overscanH = 38.dp, overscanV = 24.dp,
            cardCorner = 16.dp, gridColumns = 6, scaleFactor = 1.08f
        )
        widthDp >= 840 -> DLauncherScale(
            isTv = true, isCompact = false,
            overscanH = 28.dp, overscanV = 18.dp,
            cardCorner = 14.dp, gridColumns = 5, scaleFactor = 1.0f
        )
        widthDp >= 600 -> DLauncherScale(
            isTv = false, isCompact = false,
            overscanH = 18.dp, overscanV = 14.dp,
            cardCorner = 14.dp, gridColumns = 4, scaleFactor = 0.94f
        )
        else -> DLauncherScale(
            isTv = false, isCompact = true,
            overscanH = 12.dp, overscanV = 12.dp,
            cardCorner = 12.dp, gridColumns = 3, scaleFactor = 0.88f
        )
    }

    CompositionLocalProvider(LocalDScale provides scale) {
        MaterialTheme(
            colorScheme = DarkColorScheme,
            typography = DTypography,
            content = content
        )
    }
}
