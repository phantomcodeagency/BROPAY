package com.brootp.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val BroBlack = Color(0xFF000000)
val BroSurface = Color(0xFF0B0B0C)
val BroSurfaceElevated = Color(0xFF141416)
val BroSurfaceSubtle = Color(0xFF1C1C1F)
val BroBorder = Color(0xFF27272A)
val BroWhite = Color(0xFFFFFFFF)
val BroMutedText = Color(0xFFA1A1AA)
val BroEmerald = Color(0xFF22C55E)
val BroAmber = Color(0xFFF59E0B)
val BroCrimson = Color(0xFFEF4444)

private val BroOtpColorScheme = darkColorScheme(
    primary = BroWhite,
    onPrimary = BroBlack,
    primaryContainer = BroSurfaceElevated,
    onPrimaryContainer = BroWhite,
    secondary = Color(0xFFD4D4D8),
    onSecondary = BroBlack,
    secondaryContainer = BroSurfaceSubtle,
    onSecondaryContainer = BroWhite,
    background = BroBlack,
    onBackground = BroWhite,
    surface = BroSurface,
    onSurface = BroWhite,
    surfaceVariant = BroSurfaceElevated,
    onSurfaceVariant = BroMutedText,
    outline = BroBorder,
    outlineVariant = Color(0xFF1F1F23),
    error = BroCrimson,
    onError = BroWhite
)

private val BroOtpTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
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
        lineHeight = 17.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun BroOtpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BroOtpColorScheme,
        typography = BroOtpTypography,
        content = content
    )
}
