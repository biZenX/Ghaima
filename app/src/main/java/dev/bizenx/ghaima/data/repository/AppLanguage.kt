/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.data.repository

import android.content.Context
import android.text.TextUtils
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

/**
 * The language the app speaks, kept apart from the device's own language.
 *
 * Arabic is the default and the app is Arabic first: a fresh install on an English phone opens in
 * Arabic, and English is a choice the user makes. The choice is stored here and read once at start
 * up, so the first frame is already in the right language instead of switching after it is drawn.
 */
object AppLanguage {
    const val ARABIC = "ar"
    const val ENGLISH = "en"

    private const val PREFS = "app_language"
    private const val KEY = "language"

    val state = MutableStateFlow(ARABIC)

    fun load(context: Context) {
        state.value = prefs(context).getString(KEY, ARABIC)?.takeIf { it.isNotBlank() } ?: ARABIC
        Locale.setDefault(locale(state.value))
    }

    fun set(context: Context, tag: String) {
        if (tag == state.value) return
        prefs(context).edit().putString(KEY, tag).apply()
        state.value = tag
        Locale.setDefault(locale(tag))
    }

    // Western digits in every language, including Arabic: the owner wants one numeral system across
    // the app, so the locale carries the latn numbering system and every formatter that reads it
    // follows without each one being patched.
    fun locale(tag: String): Locale = Locale.forLanguageTag("$tag-u-nu-latn")

    fun isRtl(tag: String): Boolean =
        TextUtils.getLayoutDirectionFromLocale(locale(tag)) == android.view.View.LAYOUT_DIRECTION_RTL

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
