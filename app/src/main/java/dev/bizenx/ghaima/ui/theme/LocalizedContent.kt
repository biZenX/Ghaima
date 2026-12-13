/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.theme

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.LayoutDirection
import dev.bizenx.ghaima.data.repository.AppLanguage

/**
 * Puts the whole UI in the language the user picked, without restarting anything.
 *
 * The strings come from a context whose configuration carries the chosen locale, and the layout
 * direction is provided explicitly, because Compose takes it from the window rather than from the
 * context we hand down. Switching the choice recomposes everything under this call, so the page
 * flips in place: no activity restart, no flash of the other language.
 */
@Composable
fun LocalizedContent(content: @Composable () -> Unit) {
    val tag by AppLanguage.state.collectAsState()
    val context = LocalContext.current
    val localized = remember(tag, context) {
        val locale = AppLanguage.locale(tag)
        val configuration =
            Configuration(context.resources.configuration).apply {
                setLocale(locale)
                setLayoutDirection(locale)
            }
        context.createConfigurationContext(configuration)
    }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalResources provides localized.resources,
        LocalConfiguration provides localized.resources.configuration,
        LocalLayoutDirection provides if (AppLanguage.isRtl(tag)) LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = content,
    )
}

/** The app theme with the chosen language in force, for screens that start at the theme. */
@Composable
fun LocalizedTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    LocalizedContent { GhaimaTheme(darkTheme = darkTheme, content = content) }
}
