/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: HeaderIsolationModifier.kt
 * Description: Keeps the band under the collapsing header free of whatever scrolls through it.
 */

package dev.bizenx.ghaima.ui.modifiers

import android.os.Build
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.bizenx.ghaima.utils.CompatibilityMode
import dev.bizenx.ghaima.utils.DeviceUtils
import dev.bizenx.ghaima.weather.effects.EffectQuality

/**
 * Isolates the band behind the collapsing header from the content scrolling under it.
 *
 * The fade, the blur and the scrim are one layer so they can never drift apart:
 * - the fade and the blur always cover the header's measured height plus a feather, so no scroll
 *   position can leave content sitting legibly under a still-large header,
 * - the blur radius and the scrim alpha follow [ramp], which is 0 while the header is expanded and
 *   1 once it has collapsed, so the layer arrives with the collapse instead of switching on.
 *
 * [bandPx] is the measured header height, [featherPx] softens its lower edge, and the header itself
 * is drawn after this layer, so its text stays crisp.
 */
internal fun Modifier.headerIsolation(
    bandPx: Float,
    featherPx: Float,
    ramp: Float,
    scrimColor: Color,
    maxBlurPx: Float = 36f,
): Modifier =
    composed {
        val context = LocalContext.current
        val density = LocalDensity.current
        val isPowerSave = remember(context) { DeviceUtils.isPowerSaveMode(context) }

        val strength = ramp.coerceIn(0f, 1f)
        val blurRadius = maxBlurPx * strength
        val canBlur =
            blurRadius > 0.5f && !isPowerSave && !CompatibilityMode.noBlur &&
                EffectQuality.blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        this
            .drawWithContent {
                drawContent()
                // A little air under the header, so a card's line cannot sit flush against it.
                val clear = if (bandPx > 0f) bandPx + with(density) { 12.dp.toPx() } else 0f
                if (clear > 0f) {
                    // Nothing shows through the header itself. A solid transparent rect with DstIn
                    // clears the content's alpha for the header's whole measured height, so the
                    // header's own last line cannot sit over a card's text.
                    drawRect(
                        color = Color.Transparent,
                        size = Size(size.width, clear),
                        blendMode = BlendMode.DstIn,
                    )
                    // Then the content comes back over the feather, below the header.
                    if (featherPx > 0f) {
                        drawRect(
                            brush =
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black),
                                    startY = clear,
                                    endY = clear + featherPx,
                                ),
                            size = Size(size.width, clear + featherPx),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    val scrimAlpha = 0.92f * strength
                    if (scrimAlpha > 0.01f) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to scrimColor.copy(alpha = scrimAlpha),
                                0.72f to scrimColor.copy(alpha = scrimAlpha * 0.88f),
                                1f to Color.Transparent,
                            ),
                            size = Size(size.width, clear),
                        )
                    }
                }
            }
            .then(
                if (canBlur) {
                    Modifier.blur {
                        edgeTreatment = BlurredEdgeTreatment.Rectangle
                        val radiusDp = with(density) { blurRadius.toDp() }
                        val total = size.height.toPx()
                        radius =
                            if (total > 0f && clear > 0f) {
                                val bandFraction = ((clear + featherPx) / total).coerceIn(0f, 0.85f)
                                BlurRadiusSpec.verticalGradient(
                                    listOf(
                                        BlurStop(0.0f, radiusDp),
                                        BlurStop(bandFraction, radiusDp * 0.85f),
                                        BlurStop((bandFraction + 0.06f).coerceAtMost(1f), 0.dp),
                                        BlurStop(1.0f, 0.dp),
                                    ),
                                )
                            } else {
                                BlurRadiusSpec.verticalGradient(startRadius = radiusDp, endRadius = 0.dp)
                            }
                    }
                } else {
                    Modifier
                },
            )
    }
