/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.data.repository

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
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

    /** Reconciles the system's record of the app's language with the stored choice. */
    fun syncSystemLocale(context: Context) = applyToSystem(context, state.value)

    fun set(context: Context, tag: String) {
        if (tag == state.value) return
        prefs(context).edit().putString(KEY, tag).apply()
        state.value = tag
        Locale.setDefault(locale(tag))
        applyToSystem(context, tag)
    }

    /**
     * The app's own language is also registered as the app's language with the system, so the parts
     * of the app the system draws for us follow it: the widget's label and description in the
     * launcher's picker and in the pin dialog are read by the launcher process from our package, and
     * without this they come out in the phone's language while the app speaks the chosen one. Below
     * Android 13 there is no per-app locale, so those two strings stay in the phone's language.
     */
    fun applyToSystem(context: Context, tag: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val manager = context.getSystemService(LocaleManager::class.java) ?: return
        val current = manager.applicationLocales
        if (current.size() == 1 && current[0].language == tag) return
        manager.applicationLocales = LocaleList.forLanguageTags(tag)
    }

    // Western digits in every language, including Arabic: the owner wants one numeral system across
    // the app, so the locale carries the latn numbering system and every formatter that reads it
    // follows without each one being patched.
    fun locale(tag: String): Locale = Locale.forLanguageTag("$tag-u-nu-latn")

    /**
     * A context whose resources answer in the app's language. The application's own base context is
     * localized at start up, but contexts the system hands to receivers and widget previews carry
     * the phone's configuration, so anything reading strings from one of those has to be wrapped.
     */
    fun localized(context: Context): Context {
        val locale = locale(state.value)
        val configuration =
            android.content.res.Configuration(context.resources.configuration).apply {
                setLocale(locale)
                setLayoutDirection(locale)
            }
        return context.createConfigurationContext(configuration)
    }

    fun isRtl(tag: String): Boolean =
        TextUtils.getLayoutDirectionFromLocale(locale(tag)) == android.view.View.LAYOUT_DIRECTION_RTL

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
