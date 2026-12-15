/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: Type.kt
 * Description: UI layout element for Type.kt.
 */

package dev.bizenx.ghaima.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.bizenx.ghaima.R

@OptIn(ExperimentalTextApi::class)
val GoogleSansFlexRounded =
    FontFamily(
        Font(
            R.font.google_sans_flex,
            weight = FontWeight.Normal,
            variationSettings =
                FontVariation.Settings(
                    FontVariation.Setting("ROND", 100f),
                    FontVariation.weight(FontWeight.Normal.weight),
                ),
        ),
        Font(
            R.font.google_sans_flex,
            weight = FontWeight.Medium,
            variationSettings =
                FontVariation.Settings(
                    FontVariation.Setting("ROND", 100f),
                    FontVariation.weight(FontWeight.Medium.weight),
                ),
        ),
        Font(
            R.font.google_sans_flex,
            weight = FontWeight.SemiBold,
            variationSettings =
                FontVariation.Settings(
                    FontVariation.Setting("ROND", 100f),
                    FontVariation.weight(FontWeight.SemiBold.weight),
                ),
        ),
        Font(
            R.font.google_sans_flex,
            weight = FontWeight.Bold,
            variationSettings =
                FontVariation.Settings(
                    FontVariation.Setting("ROND", 100f),
                    FontVariation.weight(FontWeight.Bold.weight),
                ),
        ),
    )

val GoogleSansFlex = GoogleSansFlexRounded

/**
 * The app's one family: the owner's rule is that Latin letters and every numeral render in the
 * upstream face, and Arabic words render in IBM Plex Sans Arabic. Listing their face first and Plex
 * after it, weight by weight, lets the platform resolve each glyph: their face covers Latin and the
 * digits, and anything it does not cover — the Arabic — falls through to Plex.
 */
val AppFontFamily =
    FontFamily(
        Font(
            R.font.google_sans_flex,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(FontVariation.Setting("ROND", 100f), FontVariation.weight(FontWeight.Normal.weight)),
        ),
        Font(R.font.ibm_plex_sans_arabic_regular, weight = FontWeight.Normal),
        Font(
            R.font.google_sans_flex,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(FontVariation.Setting("ROND", 100f), FontVariation.weight(FontWeight.Medium.weight)),
        ),
        Font(R.font.ibm_plex_sans_arabic_medium, weight = FontWeight.Medium),
        Font(
            R.font.google_sans_flex,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.Setting("ROND", 100f), FontVariation.weight(FontWeight.SemiBold.weight)),
        ),
        Font(R.font.ibm_plex_sans_arabic_semibold, weight = FontWeight.SemiBold),
        Font(
            R.font.google_sans_flex,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.Setting("ROND", 100f), FontVariation.weight(FontWeight.Bold.weight)),
        ),
        Font(R.font.ibm_plex_sans_arabic_bold, weight = FontWeight.Bold),
    )

/**
 * Plex Sans Arabic's own line box is 1.5em (ascent 1085 and descent 415 per 1000 units). Material's
 * Latin line heights are tighter than that, and a line box shorter than the face clips the tops of
 * the ascenders and the dots under ص and م. That clip is what made the strip's hour labels look like
 * a second font sitting off the baseline.
 */
private const val ARABIC_LINE_RATIO = 1.5f

private fun TextStyle.forApp(family: FontFamily): TextStyle {
    val minimum = (fontSize.value * ARABIC_LINE_RATIO).sp
    return copy(
        fontFamily = family,
        lineHeight = if (lineHeight.value.isNaN() || lineHeight.value < minimum.value) minimum else lineHeight,
        platformStyle = PlatformTextStyle(includeFontPadding = true),
    )
}

/** The same type scale in another family, so an Arabic build does not keep Latin faces. */
fun Typography.withFontFamily(family: FontFamily): Typography =
    Typography(
        displayLarge = displayLarge.forApp(family),
        displayMedium = displayMedium.forApp(family),
        displaySmall = displaySmall.forApp(family),
        headlineLarge = headlineLarge.forApp(family),
        headlineMedium = headlineMedium.forApp(family),
        headlineSmall = headlineSmall.forApp(family),
        titleLarge = titleLarge.forApp(family),
        titleMedium = titleMedium.forApp(family),
        titleSmall = titleSmall.forApp(family),
        bodyLarge = bodyLarge.forApp(family),
        bodyMedium = bodyMedium.forApp(family),
        bodySmall = bodySmall.forApp(family),
        labelLarge = labelLarge.forApp(family),
        labelMedium = labelMedium.forApp(family),
        labelSmall = labelSmall.forApp(family),
    )

// Set of Material typography styles to start with, using GoogleSansFlex throughout
val Typography =
    Typography(
        displayLarge =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 57.sp,
                lineHeight = 64.sp,
                letterSpacing = (-0.25).sp,
            ),
        displayMedium =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 45.sp,
                lineHeight = 52.sp,
                letterSpacing = 0.sp,
            ),
        displaySmall =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 36.sp,
                lineHeight = 44.sp,
                letterSpacing = 0.sp,
            ),
        headlineLarge =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 32.sp,
                lineHeight = 40.sp,
                letterSpacing = 0.sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 28.sp,
                lineHeight = 36.sp,
                letterSpacing = 0.sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 24.sp,
                lineHeight = 32.sp,
                letterSpacing = 0.sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                letterSpacing = 0.sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.15.sp,
            ),
        titleSmall =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.5.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.25.sp,
            ),
        bodySmall =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.4.sp,
            ),
        labelLarge =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                // 1.5x the face, which is Plex Sans Arabic's own line box: a tighter box clips the
                // tops of its ascenders and the dots under ص and م on the hour strip.
                lineHeight = 21.sp,
                letterSpacing = 0.1.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.5.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.5.sp,
            ),
    )
