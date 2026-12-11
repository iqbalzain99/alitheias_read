package com.miz.alitheiasread.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun textStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    spacing: Double
) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = spacing.sp
)

// System font, but with firmer weights and a tighter display scale so titles
// read as deliberate; body stays 14sp and labels never drop below 12sp.
val Typography = Typography(
    displayLarge = textStyle(40, 48, FontWeight.SemiBold, -0.5),
    displayMedium = textStyle(34, 42, FontWeight.SemiBold, -0.4),
    displaySmall = textStyle(30, 38, FontWeight.SemiBold, -0.3),
    headlineLarge = textStyle(28, 36, FontWeight.SemiBold, -0.3),
    headlineMedium = textStyle(24, 32, FontWeight.SemiBold, -0.2),
    headlineSmall = textStyle(21, 28, FontWeight.SemiBold, -0.1),
    titleLarge = textStyle(21, 28, FontWeight.SemiBold, -0.1),
    titleMedium = textStyle(16, 24, FontWeight.SemiBold, 0.0),
    titleSmall = textStyle(14, 20, FontWeight.SemiBold, 0.1),
    bodyLarge = textStyle(16, 24, FontWeight.Normal, 0.1),
    bodyMedium = textStyle(14, 22, FontWeight.Normal, 0.15),
    bodySmall = textStyle(12, 18, FontWeight.Normal, 0.2),
    labelLarge = textStyle(14, 20, FontWeight.Medium, 0.1),
    labelMedium = textStyle(12, 16, FontWeight.Medium, 0.3),
    labelSmall = textStyle(12, 16, FontWeight.Medium, 0.3)
)
