package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val ClipperSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val ClipperMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold)
)

val ClipperTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = ClipperSans,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp,
        color = ClipperColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = ClipperSans,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
        color = ClipperColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = ClipperSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = ClipperColors.TextPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = ClipperSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = ClipperColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = ClipperSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = ClipperColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = ClipperSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = ClipperColors.TextSecondary
    ),
    bodySmall = TextStyle(
        fontFamily = ClipperSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = ClipperColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = ClipperSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
        color = ClipperColors.TextPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = ClipperSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        color = ClipperColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = ClipperMono,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        color = ClipperColors.TextSecondary
    )
)
