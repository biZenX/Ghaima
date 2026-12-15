/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.glass

import android.graphics.RuntimeShader
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/**
 * The chosen card style as a surface, for a card that keeps its own content and its own motion.
 *
 * The gallery's card draws the whole block itself, but the real weather page's current-conditions
 * card is upstream's, with its collapsing hero, its morphing reading and its intro. Replacing it
 * would have thrown that away, so the style is applied as a surface here instead: the same glass,
 * the same refraction, the same dot-matrix black, on top of the card that already exists.
 *
 * RAIN_GLASS runs its own frame clock only when the shader is allowed, so reduce-transparency and
 * reduce-motion both drop it back to the plain glass surface rather than animating anyway.
 */
@Composable
fun Modifier.glassCardSurface(
    style: GlassCardStyle,
    hazeState: HazeState,
    state: GlassAccessibilityState = LocalGlassState.current,
): Modifier {
    val shape = RoundedCornerShape(28.dp)
    if (style == GlassCardStyle.DOT_MATRIX_OLED) {
        // Pure black, a hairline, and never a blur: this is the OLED look, not a recoloured glass.
        return this
            .clip(shape)
            .background(Color.Black, shape)
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
    }

    // No specular hairline on the real card: he saw it in place and rejected it. Blur and tint stay.
    val glass = liquidGlass(
        hazeState = hazeState,
        variant = GlassVariant.Regular,
        state = state,
        shape = shape,
        hairline = false,
    )
    if (style != GlassCardStyle.RAIN_GLASS || !state.shaderAllowed || state.reduceMotion) {
        return this.then(glass)
    }

    val shader = remember { RuntimeShader(RAIN_SHADER) }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(shader) {
        val start = withFrameNanos { it }
        while (true) {
            val frame = withFrameNanos { it }
            time = (frame - start) / 1_000_000_000f
        }
    }
    return this
        .then(glass)
        .drawBehind {
            if (size.width <= 0f || size.height <= 0f) return@drawBehind
            shader.setFloatUniform("uTime", time)
            shader.setFloatUniform("uSize", size.width, size.height)
            val paint = android.graphics.Paint()
            paint.setShader(shader)
            drawIntoCanvas { canvas -> canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) }
        }
}
