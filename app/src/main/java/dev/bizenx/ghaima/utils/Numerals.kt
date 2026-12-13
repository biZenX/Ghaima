/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.utils

/**
 * Western digits in every language.
 *
 * The Arabic build was printing Arabic-Indic digits in the hour labels and the chart axis while the
 * temperatures used Western ones, which reads as two systems on one card. Asking the locale for the
 * Latin numbering system is not enough: this platform's ICU ignores it for Arabic, so the formatted
 * text is mapped instead, which is deterministic wherever it runs.
 */
fun String.latinDigits(): String {
    if (none { it in '\u0660'..'\u0669' || it in '\u06F0'..'\u06F9' }) return this
    return map { c ->
        when (c) {
            in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
            in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
            else -> c
        }
    }.joinToString("")
}
