package com.leetcked.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal val Ink = Color(0xFF0D0F12)
internal val Panel = Color(0xFF14171C)
internal val Surface = Color(0xFF1B1F26)
internal val Elevated = Color(0xFF232831)
internal val Divider = Color(0xFF2A3038)
internal val Orange = Color(0xFFFFA116)
internal val WarmWhite = Color(0xFFF5F7FA)
internal val Secondary = Color(0xFFA8AFBB)
internal val Muted = Color(0xFF8B929E)
internal val Mint = Color(0xFF34D399)
internal val Warning = Color(0xFFFBBF24)
internal val ErrorRed = Color(0xFFF87171)

private val LeetckedColors = darkColorScheme(
    primary = Orange,
    onPrimary = Ink,
    primaryContainer = Color(0xFF3C2A13),
    onPrimaryContainer = Orange,
    secondary = Secondary,
    onSecondary = Ink,
    secondaryContainer = Elevated,
    onSecondaryContainer = WarmWhite,
    tertiary = Mint,
    onTertiary = Ink,
    background = Ink,
    onBackground = WarmWhite,
    surface = Panel,
    surfaceDim = Ink,
    surfaceBright = Elevated,
    surfaceContainerLowest = Ink,
    surfaceContainerLow = Panel,
    surfaceContainer = Panel,
    surfaceContainerHigh = Surface,
    surfaceContainerHighest = Elevated,
    surfaceTint = Orange,
    inverseSurface = WarmWhite,
    inverseOnSurface = Ink,
    inversePrimary = Ink,
    onSurface = WarmWhite,
    surfaceVariant = Surface,
    onSurfaceVariant = Secondary,
    outline = Divider,
    outlineVariant = Divider,
    error = ErrorRed,
    onError = Ink,
    errorContainer = Color(0xFF3B2226),
    onErrorContainer = Color(0xFFFFD0D0),
)

private val LeetckedTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 46.sp,
        lineHeight = 50.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.6).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-.8).sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-.5).sp,
    ),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = .7.sp,
    ),
)

@Composable
internal fun LeetckedTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LeetckedColors,
        typography = LeetckedTypography,
    ) {
        CompositionLocalProvider(LocalContentColor provides WarmWhite, content = content)
    }
}
