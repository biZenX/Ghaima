/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur

/** The two glass variants the spec names. Clear is the one that needs a scrim over bright content. */
enum class GlassVariant { Regular, Clear }

/** How dark the scrim is under the clear variant when the content behind it may be bright. */
private const val CLEAR_SCRIM_ALPHA = 0.35f

/**
 * A liquid-glass surface: the backdrop blurred behind the card, a tint whose strength is the user's
 * slider, a specular hairline at the edge, and, for the clear variant, a 35% scrim so text stays
 * readable over a bright photo.
 *
 * The accessibility rule is applied here rather than in each card: when transparency is not allowed,
 * this returns an opaque high-contrast surface with a 1.5dp border and no blur at all. Callers cannot
 * forget it, and the same call site keeps its shape and size, so switching the override on does not
 * reflow the screen.
 *
 * The caller marks what sits behind the glass with [androidx.compose.ui.Modifier.hazeSource] on the
 * same [HazeState]; without a source the effect draws the fallback tint only.
 */
@Composable
fun Modifier.liquidGlass(
    hazeState: HazeState,
    variant: GlassVariant = GlassVariant.Regular,
    state: GlassAccessibilityState = LocalGlassState.current,
    shape: Shape = RoundedCornerShape(28.dp),
    blurRadius: Dp = 24.dp,
    // The specular hairline is part of the material, but the owner saw it in place on the real
    // card and rejected it: the card keeps its blur and its tint and loses the white edge.
    hairline: Boolean = true,
): Modifier {
    if (!state.transparencyAllowed) {
        return this
            .clip(shape)
            .background(GlassContrast.OpaqueSurface, shape)
            .border(GlassContrast.BorderWidthDp.dp, GlassContrast.OpaqueBorder, shape)
    }

    // The slider drives how milky the glass is, not how strong the blur is: the blur is the material
    // and the tint is the user's taste, so the two are separate.
    val fill = Color.White.copy(alpha = 0.04f + 0.14f * state.tint)
    val edge = Color.White.copy(alpha = 0.28f + 0.34f * state.tint)
    // The Haze 2 style is a small DSL of functions, not properties.
    val style = HazeBlurStyle {
        blurEnabled(true)
        blurRadius(blurRadius)
        backgroundColor(fill)
        noiseFactor(0.06f)
    }
    return this
        .clip(shape)
        .hazeBlur(HazeInput.Sources(hazeState), style = style)
        .then(if (variant == GlassVariant.Clear) Modifier.background(Color.Black.copy(alpha = CLEAR_SCRIM_ALPHA)) else Modifier)
        .then(if (hairline) Modifier.border(1.dp, edge, shape) else Modifier)
}
