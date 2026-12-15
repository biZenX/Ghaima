/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.glass

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect

/**
 * The glass state every surface reads, after the user's choices and the system's overrides have been
 * reconciled.
 *
 * The rule the spec sets is the one thing that must never be softened: when the user turns on reduce
 * transparency, or the system is in increased contrast, blur and the refraction shader are off and the
 * surfaces are opaque with a crisp border. That is why [transparencyAllowed] is a single flag that
 * every glass surface checks rather than each surface deciding for itself.
 */
@Immutable
data class GlassAccessibilityState(
    val tint: Float,
    val reduceTransparency: Boolean,
    val increaseContrast: Boolean,
    val reduceMotion: Boolean,
    val cardStyle: GlassCardStyle,
) {
    /** False whenever anything, the user or the system, has asked for less transparency. */
    val transparencyAllowed: Boolean get() = !reduceTransparency && !increaseContrast

    /** The shader needs API 33 and a surface that is allowed to be translucent at all. */
    val shaderAllowed: Boolean get() = transparencyAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** How much tint to apply to the glass, in the range the surfaces expect. */
    val effectiveTint: Float get() = if (transparencyAllowed) tint else 1f
}

/** The glass state for the current composition; surfaces read it instead of their own settings. */
val LocalGlassState: ProvidableCompositionLocal<GlassAccessibilityState> = compositionLocalOf {
    GlassAccessibilityState(
        tint = GlassSettings.DEFAULT_TINT,
        reduceTransparency = false,
        increaseContrast = false,
        reduceMotion = false,
        cardStyle = GlassCardStyle.LIQUID_GLASS,
    )
}

/** Reads the two system overrides. They are settings the user can change while the app runs. */
object SystemGlassOverrides {

    /** Increase Contrast, from Android 14. Below that there is no such setting and it is false. */
    fun increaseContrast(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        val manager = context.getSystemService(UiModeManager::class.java) ?: return false
        // getContrast() reports the system's contrast level as 0..1; the Increase Contrast switch
        // raises it above the default, and anything at half or more is treated as increased.
        return manager.contrast >= 0.5f
    }

    /** Reduce Motion is the system animation scale being zero. */
    fun reduceMotion(context: Context): Boolean =
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}

/**
 * Builds the live glass state: the stored settings from DataStore, reconciled with the two system
 * overrides, and refreshed when the user returns to the app after changing them in the system.
 */
@Composable
fun rememberGlassState(context: Context = LocalContext.current): GlassAccessibilityState {
    val stored by GlassSettingsRepository(context).settings.collectAsStateWithLifecycle(
        initialValue = GlassSettings(),
    )
    var increaseContrast by remember { mutableStateOf(SystemGlassOverrides.increaseContrast(context)) }
    var reduceMotion by remember { mutableStateOf(SystemGlassOverrides.reduceMotion(context)) }

    // The overrides are plain system settings with no change callback, so they are re-read whenever
    // the app comes back to the foreground, which is when the user could have changed them.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                increaseContrast = SystemGlassOverrides.increaseContrast(context)
                reduceMotion = SystemGlassOverrides.reduceMotion(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return GlassAccessibilityState(
        tint = stored.tint,
        reduceTransparency = stored.reduceTransparency,
        increaseContrast = increaseContrast,
        reduceMotion = reduceMotion,
        cardStyle = stored.cardStyle,
    )
}

/** The colours an opaque, high-contrast glass surface uses when transparency is not allowed. */
object GlassContrast {
    val OpaqueSurface: Color = Color(0xFF101418)
    val OpaqueBorder: Color = Color(0xFFFFFFFF)
    val OpaqueText: Color = Color(0xFFFFFFFF)
    val OpaqueTextSecondary: Color = Color(0xFFE6EAF0)
    val BorderWidthDp = 1.5f
}
