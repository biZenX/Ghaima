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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import dev.bizenx.ghaima.weather.effects.RainSurface
import dev.bizenx.ghaima.utils.CompatibilityMode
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
    val enabled =
        !isPowerSave && !CompatibilityMode.noBlur && EffectQuality.blurEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    if (!enabled) return

    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        // The sky again, softened. Unbounded edges keep the blur from fading out inside the layer.
        Box(Modifier.fillMaxSize().blur(26.dp, BlurredEdgeTreatment.Unbounded)) {
            Box(Modifier.fillMaxSize().background(pageSkyBrush(palette)))
            snapshot?.let { SkyBody(it, now, collapse) }
        }
        // Keep only what falls under a card, using the rounded rects the cards registered.
        Canvas(Modifier.fillMaxSize()) {
            surfaces.forEach { (key, source) ->
                val surface: RainSurface = source.resolve(key) ?: return@forEach
                drawRoundRect(
                    color = Color.Black,
                    topLeft = Offset(surface.rect.left, surface.rect.top),
                    size = Size(surface.rect.width, surface.rect.height),
                    cornerRadius = CornerRadius(surface.cornerRadius, surface.cornerRadius),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }
}
