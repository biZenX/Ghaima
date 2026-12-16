/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: GlassBackdrop.kt
 * Description: The real backdrop blur behind every card on the home screen.
 */

package dev.bizenx.ghaima.ui.features.weather

import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import dev.bizenx.ghaima.weather.effects.RainSurface
import dev.bizenx.ghaima.weather.effects.EffectQuality
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import androidx.compose.ui.unit.dp

/**
 * Real backdrop blur for the cards, drawn once for all of them.
 *
 * A Compose card cannot blur what is behind it, so the page draws the sky a second time, blurred,
 * and keeps only the part that falls under a card: every card already registers its rounded rect
 * for the rain, so the mask is that same set of shapes. What a card shows through its tint is
 * therefore the sky as it actually is at that spot on the page, diffused by the glass, rather than
 * a flat fill or a decoration of the card's own.
 *
 * Only shapes the app has already placed are masked, and the layer is skipped entirely where blur
 * is unavailable or switched off, so the page falls back to the plain translucent tint.
 */
/**
 * What the last drawn frame actually masked.
 *
 * The failure the owner reports is not a wrong blur, it is the blur quietly going away until the
 * app's cache is cleared. A backdrop that draws nothing looks exactly like a design choice, so the
 * numbers behind it are recorded here: zero masked rects while cards are on screen is the bug.
 */
internal object GlassBackdropStats {
    @Volatile var enabled: Boolean = false
    @Volatile var registeredSurfaces: Int = 0
    @Volatile var maskedRects: Int = 0
}

@Composable
internal fun GlassBackdrop(
    snapshot: WeatherSnapshot?,
    now: () -> Long,
    palette: WeatherPalette,
    collapse: () -> Float,
    surfaces: SnapshotStateMap<String, RainSurfaceSource>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isPowerSave = remember(context) { dev.bizenx.ghaima.utils.DeviceUtils.isPowerSaveMode(context) }
    // A switch the screenshot harness flips to capture the page with and without the backdrop. The
    // two frames must differ inside a card; if they do not, the backdrop is drawing nothing.
    // Read while the page is alive, not once: the screenshot harness flips this between two
    // captures of the same frame, and a relaunch between them would move the sky and make the pair
    // incomparable.
    var switchedOff by remember { mutableStateOf(readGlassSwitch(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(250)
            switchedOff = readGlassSwitch(context)
        }
    }
    // The card glass is one offscreen layer holding a still sky, so it costs nothing per frame and
    // it is not part of the effects budget. It is off only when the device is in power save, when
    // the platform cannot blur, or when the screenshot harness asks for the comparison frame.
    //
    // Compatibility mode deliberately does not appear here. Its "no glass" switch is about the rain
    // running down the screen, and compatibility mode is also switched on by a low-end device
    // guess, so letting it gate the card backdrop is how the whole page went flat.
    val enabled =
        !switchedOff && !isPowerSave && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    GlassBackdropStats.enabled = enabled
    val lastLogged = remember { intArrayOf(-1) }
    if (!enabled) {
        if (lastLogged[0] != -2) {
            Log.d(
                "AtmoGlass",
                "backdrop off: switchedOff=$switchedOff powerSave=$isPowerSave " +
                    "level=${EffectQuality.level} sdk=${Build.VERSION.SDK_INT}",
            )
            lastLogged[0] = -2
        }
        GlassBackdropStats.maskedRects = 0
        GlassBackdropStats.registeredSurfaces = surfaces.size
        return
    }

    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        // The sky again, softened. Unbounded edges keep the blur from fading out inside the layer.
        Box(Modifier.fillMaxSize().blur(26.dp, BlurredEdgeTreatment.Unbounded)) {
            Box(Modifier.fillMaxSize().background(pageSkyBrush(palette)))
        }
        // Upstream has no glass layer: its sky body sits in the ambient and its cards let it through.
        // Ours blurs a copy of the sky under every card, which swallowed the body, so the body is
        // drawn here, after the blur and before the mask, with upstream's own drawSkyBody.
        snapshot?.let { SkyBody(it, now, collapse) }
        // Keep only what falls under a card, using the rounded rects the cards registered.
        Canvas(Modifier.fillMaxSize()) {
            var masked = 0
            // One path, one DstIn. Drawn rect by rect, the second mask intersected the first and
            // the layer kept only the overlap; with no rects resolved at all the whole layer stayed
            // on screen, which is the wash over the entire page.
            val mask = Path()
            surfaces.forEach { (key, source) ->
                val surface: RainSurface = source.resolve(key) ?: return@forEach
                mask.addRoundRect(
                    RoundRect(surface.rect, CornerRadius(surface.cornerRadius, surface.cornerRadius)),
                )
                masked++
            }
            if (masked == 0) {
                drawRect(Color.Black, blendMode = BlendMode.Clear)
            } else {
                drawPath(mask, Color.Black, blendMode = BlendMode.DstIn)
            }
            GlassBackdropStats.maskedRects = masked
            GlassBackdropStats.registeredSurfaces = surfaces.size
            if (masked != lastLogged[0]) {
                Log.d("AtmoGlass", "masked=$masked registered=${surfaces.size}")
                lastLogged[0] = masked
            }
        }
    }
}

private fun readGlassSwitch(context: android.content.Context): Boolean =
    Settings.Global.getInt(context.contentResolver, "atmo_no_glass", 0) == 1
