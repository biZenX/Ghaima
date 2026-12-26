/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.LayoutDirection
import dev.bizenx.ghaima.data.repository.AppLanguage

/**
 * A context that speaks the chosen language while staying the same context the activity handed
 * down.
 *
 * Handing Compose a bare context built with createConfigurationContext looks equivalent and is not:
 * that context is not the activity, so anything that asks it for the activity result registry, the
 * permission launchers above all, finds nothing and throws. This wrapper keeps the activity as its
 * base and only swaps the resources, so the strings change and everything else keeps working.
 */
private class LocalizedContext(
    base: Context,
    private val localized: Context,
) : ContextWrapper(base), ActivityResultRegistryOwner {
    private val registryOwner = base as? ActivityResultRegistryOwner

    override fun getResources(): Resources = localized.resources

    override fun getAssets() = localized.assets

    override val activityResultRegistry: ActivityResultRegistry
        get() = registryOwner?.activityResultRegistry ?: error("no ActivityResultRegistryOwner")
}

/**
 * Puts the whole UI in the language the user picked, without restarting anything.
 *
 * The strings come from resources carrying the chosen locale, and the layout direction is provided
 * explicitly, because Compose takes it from the window rather than from the resources we hand down.
 * Switching the choice recomposes everything under this call, so the page flips in place: no
 * activity restart, no flash of the other language.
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
        LocalizedContext(context, context.createConfigurationContext(configuration))
    }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalResources provides localized.resources,
        LocalConfiguration provides localized.resources.configuration,
        LocalLayoutDirection provides if (AppLanguage.isRtl(tag)) LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = content,
    )
}

/** The app theme with the chosen language and light/dark mode in force, for screens that start at the theme. */
@Composable
fun LocalizedTheme(darkTheme: Boolean = isAppInDarkTheme(), content: @Composable () -> Unit) {
    SystemBarsAppearance(dark = darkTheme)
    LocalizedContent { GhaimaTheme(darkTheme = darkTheme, content = content) }
}
