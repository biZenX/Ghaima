/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: Type.kt
 * Description: UI layout element for Type.kt.
 */

package dev.bizenx.ghaima.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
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

// Set of Material typography styles using GoogleSansFlexRounded (Arabic runs are styled in PlexArabic by AppText.kt)
val Typography =
    Typography(
        displayLarge =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Normal,
                fontSize = 57.sp,
                lineHeight = 64.sp,
                letterSpacing = (-0.25).sp,
            ),
        displayMedium =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Normal,
                fontSize = 45.sp,
                lineHeight = 52.sp,
                letterSpacing = 0.sp,
            ),
        displaySmall =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Normal,
                fontSize = 36.sp,
                lineHeight = 44.sp,
                letterSpacing = 0.sp,
            ),
        headlineLarge =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Normal,
                fontSize = 32.sp,
                lineHeight = 40.sp,
                letterSpacing = 0.sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Normal,
                fontSize = 28.sp,
                lineHeight = 36.sp,
                letterSpacing = 0.sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Normal,
                fontSize = 24.sp,
                lineHeight = 32.sp,
                letterSpacing = 0.sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Normal,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                letterSpacing = 0.sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.15.sp,
            ),
        titleSmall =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                lineHeight = 24.sp,
                letterSpacing = 0.5.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.25.sp,
            ),
        bodySmall =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.4.sp,
            ),
        labelLarge =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.5.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = GoogleSansFlex,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.5.sp,
            ),
    )

/**
 * Plex Sans Arabic's own line box is 1.5em (ascent 1085 and descent 415 per 1000 units). Material's
 * Latin line heights are tighter than that, and a line box shorter than the face clips the tops of
 * ascenders and the dots under Arabic glyphs.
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

private val GhaimaTypography = Typography.withFontFamily(GoogleSansFlexRounded)
private val SystemTypography = Typography.withFontFamily(FontFamily.Default)

val AppTypography: Typography
    get() = if (SystemFontState.enabled) SystemTypography else GhaimaTypography

private fun Typography.withFontFamily(family: FontFamily): Typography =
    copy(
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
