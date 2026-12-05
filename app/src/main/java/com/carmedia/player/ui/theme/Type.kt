package com.carmedia.player.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.carmedia.player.R

/**
 * Roboto (Regular / Medium / Bold) bundled in res/font so the look matches the mockups even
 * when an OEM head unit replaces the system sans-serif. The files come from the Android SDK
 * platform fonts (Apache 2.0) and cover Vietnamese diacritics.
 */
val Roboto = FontFamily(
    Font(R.font.roboto_regular, FontWeight.Normal),
    Font(R.font.roboto_medium, FontWeight.Medium),
    Font(R.font.roboto_bold, FontWeight.Bold),
)

private val base = TextStyle(fontFamily = Roboto, fontWeight = FontWeight.Normal, letterSpacing = 0.sp)

/**
 * Text is Normal weight by default. Weight is reserved for hierarchy:
 * - Bold: hero/display only.
 * - Medium: screen titles, section headers, now-playing title, clock.
 * Everything else (nav labels, list rows, chips, buttons, body) stays Normal.
 *
 * Sizes are tuned for the 1920×1080 @ 240dpi reference (1280×720dp) — readable at arm's
 * length without looking heavy (docs/02 typography).
 */
val CarTypography = Typography(
    displaySmall = base.copy(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
    headlineMedium = base.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium),
    headlineSmall = base.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
    titleLarge = base.copy(fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    titleMedium = base.copy(fontSize = 17.sp, lineHeight = 22.sp),
    titleSmall = base.copy(fontSize = 16.sp, lineHeight = 21.sp),
    bodyLarge = base.copy(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = base.copy(fontSize = 15.sp, lineHeight = 20.sp),
    bodySmall = base.copy(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = base.copy(fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = base.copy(fontSize = 14.sp, lineHeight = 18.sp),
    labelSmall = base.copy(fontSize = 12.sp, lineHeight = 16.sp),
)
