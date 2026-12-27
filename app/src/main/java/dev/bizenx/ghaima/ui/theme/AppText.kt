/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: AppText.kt
 * Description: Text that renders Arabic words in IBM Plex Sans Arabic and everything else in the
 * upstream face, per the owner's rule.
 */

package dev.bizenx.ghaima.ui.theme

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.bizenx.ghaima.R

/**
 * IBM Plex Sans Arabic, the owner's choice for Arabic words.
 *
 * It cannot ride along as a second entry in one family: Compose resolves one Font per weight and
 * style, so a second same-weight entry never acts as a per-glyph fallback and the Arabic fell
 * through to the device's own Arabic face. The upstream face also covers no Arabic codepoint at all
 * (checked against its cmap), so there is nothing there to fall back from. The split is therefore
 * made on the text itself, by script.
 */
val PlexArabic =
    FontFamily(
        Font(R.font.ibm_plex_sans_arabic_regular, weight = FontWeight.Normal),
        Font(R.font.ibm_plex_sans_arabic_medium, weight = FontWeight.Medium),
        Font(R.font.ibm_plex_sans_arabic_semibold, weight = FontWeight.SemiBold),
        Font(R.font.ibm_plex_sans_arabic_bold, weight = FontWeight.Bold),
    )

/** Arabic letters, the Arabic presentation forms, and the Arabic block's marks and digits. */
private val ArabicRuns =
    Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\u08A0-\\u08FF\\uFB50-\\uFDFF\\uFE70-\\uFEFF]+")

/**
 * The same text with every Arabic run styled in [PlexArabic]. Latin letters and every numeral are
 * left in the surrounding style, which is the upstream face, so "19° العظمى" keeps their digits and
 * takes Plex only for the word.
 */
fun arabicInPlex(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    for (match in ArabicRuns.findAll(text)) {
        addStyle(SpanStyle(fontFamily = PlexArabic), match.range.first, match.range.last + 1)
    }
}

fun arabicInPlex(text: AnnotatedString): AnnotatedString = buildAnnotatedString {
    append(text)
    for (match in ArabicRuns.findAll(text.text)) {
        addStyle(SpanStyle(fontFamily = PlexArabic), match.range.first, match.range.last + 1)
    }
}

@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    autoSize: TextAutoSize? = null,
    fontSize: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    fontStyle: androidx.compose.ui.text.font.FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    textDecoration: androidx.compose.ui.text.style.TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    if (SystemFontState.enabled) {
        MaterialText(
            text = text,
            modifier = modifier,
            color = color,
            autoSize = autoSize,
            fontSize = fontSize,
            fontStyle = fontStyle,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            letterSpacing = letterSpacing,
            textDecoration = textDecoration,
            textAlign = textAlign,
            lineHeight = lineHeight,
            overflow = overflow,
            softWrap = softWrap,
            maxLines = maxLines,
            minLines = minLines,
            onTextLayout = { r -> onTextLayout?.invoke(r) },
            style = style,
        )
    } else {
        MaterialText(
            text = arabicInPlex(text),
            modifier = modifier,
            color = color,
            autoSize = autoSize,
            fontSize = fontSize,
            fontStyle = fontStyle,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            letterSpacing = letterSpacing,
            textDecoration = textDecoration,
            textAlign = textAlign,
            lineHeight = lineHeight,
            overflow = overflow,
            softWrap = softWrap,
            maxLines = maxLines,
            minLines = minLines,
            onTextLayout = { r -> onTextLayout?.invoke(r) },
            style = style,
        )
    }
}

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    autoSize: TextAutoSize? = null,
    fontSize: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    fontStyle: androidx.compose.ui.text.font.FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    textDecoration: androidx.compose.ui.text.style.TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    MaterialText(
        text = if (SystemFontState.enabled) text else arabicInPlex(text),
        modifier = modifier,
        color = color,
        autoSize = autoSize,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        inlineContent = inlineContent,
        onTextLayout = onTextLayout,
        style = style,
    )
}
