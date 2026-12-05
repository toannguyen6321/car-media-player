package com.carmedia.player.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Roboto is the platform default. Title 24–32sp, body 16–20sp (docs/02).
private val base = TextStyle(fontFamily = FontFamily.Default)

val CarTypography = Typography(
    displaySmall = base.copy(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
    headlineMedium = base.copy(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = base.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = base.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = base.copy(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
    titleSmall = base.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    bodyLarge = base.copy(fontSize = 20.sp, lineHeight = 28.sp),
    bodyMedium = base.copy(fontSize = 18.sp, lineHeight = 24.sp),
    bodySmall = base.copy(fontSize = 16.sp, lineHeight = 22.sp),
    labelLarge = base.copy(fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    labelMedium = base.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelSmall = base.copy(fontSize = 14.sp, lineHeight = 18.sp),
)
