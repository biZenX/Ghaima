/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.glass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.bizenx.ghaima.weather.WeatherIconSlot
import dev.bizenx.ghaima.weather.WeatherIconStyle

/**
 * One icon, whichever pack the user picked.
 *
 * The existing packs are drawables and stay drawables. The four new packs are drawn from the slot
 * itself, which is why they need no art per condition and scale to any size without assets; they
 * still go through this one call site, so the app's condition mapper keeps deciding the picture.
 */
@Composable
fun WeatherIconView(
    style: WeatherIconStyle,
    slot: WeatherIconSlot,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
) {
    if (!style.procedural) {
        Icon(painterResource(style.icon(slot)), contentDescription = null, tint = tint, modifier = modifier)
        return
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            when (style) {
                WeatherIconStyle.GLASS_VECTOR -> drawGlassVector(slot)
                WeatherIconStyle.CLAY_3D -> drawClay(slot)
                WeatherIconStyle.HALFTONE_DOTS -> drawHalftone(slot)
                WeatherIconStyle.FROSTED_GLOW -> drawFrostedGlow(slot)
                else -> Unit
            }
        }
    }
}

/** The body of the icon: a sun, a moon, or a cloud, plus whatever falls out of it. */
private fun DrawScope.sun(color: Color, cx: Float, cy: Float, r: Float, rays: Boolean = true) {
    drawCircle(color, r, Offset(cx, cy))
    if (!rays) return
    for (i in 0 until 8) {
        val a = (i * Math.PI / 4).toFloat()
        val from = Offset(cx + cos(a) * r * 1.25f, cy + sin(a) * r * 1.25f)
        val to = Offset(cx + cos(a) * r * 1.7f, cy + sin(a) * r * 1.7f)
        drawLine(color.copy(alpha = 0.8f), from, to, strokeWidth = r * 0.16f)
    }
}

private fun DrawScope.cloud(color: Color, cx: Float, cy: Float, w: Float, alpha: Float = 1f) {
    val r = w * 0.26f
    drawCircle(color.copy(alpha = alpha), r, Offset(cx - w * 0.22f, cy + r * 0.25f))
    drawCircle(color.copy(alpha = alpha), r * 1.25f, Offset(cx, cy - r * 0.15f))
    drawCircle(color.copy(alpha = alpha), r * 0.9f, Offset(cx + w * 0.24f, cy + r * 0.2f))
    drawRoundRect(
        color = color.copy(alpha = alpha),
        topLeft = Offset(cx - w * 0.34f, cy + r * 0.1f),
        size = Size(w * 0.68f, r * 1.3f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.6f),
    )
}

private fun DrawScope.drops(color: Color, cx: Float, cy: Float, w: Float, count: Int) {
    repeat(count) { i ->
        val x = cx - w * 0.3f + w * 0.6f * i / (count - 1).coerceAtLeast(1)
        drawLine(color, Offset(x, cy), Offset(x - w * 0.04f, cy + w * 0.22f), strokeWidth = w * 0.035f)
    }
}

private fun DrawScope.bolt(color: Color, cx: Float, cy: Float, w: Float) {
    val path = androidx.compose.ui.graphics.Path().apply {
        moveTo(cx + w * 0.02f, cy - w * 0.1f)
        lineTo(cx - w * 0.12f, cy + w * 0.1f)
        lineTo(cx + w * 0.01f, cy + w * 0.08f)
        lineTo(cx - w * 0.06f, cy + w * 0.3f)
        lineTo(cx + w * 0.16f, cy + w * 0.04f)
        lineTo(cx + w * 0.03f, cy + w * 0.06f)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawGlassVector(slot: WeatherIconSlot) {
    val w = size.minDimension
    val cx = size.width / 2f
    val cy = size.height / 2f
    val sunColor = Color(0xFFFFD166)
    val bodyTop = Color(0xFFCFE3F5)
    val bodyBase = Color(0xFF6E93B8)

    // The reference clouds are blue with a gradient that goes lighter at the top and deeper at the
    // base, and they sit on a soft shadow: that is what gives them volume and lifts them off the
    // background. Flat white reads as a paper cutout however translucent it is.
    fun cloudShape(alpha: Float, brushFor: (Float, Float, Float) -> Brush) {
        val r = w * 0.20f
        drawCircle(brushFor(cx - w * 0.24f, cy + r * 0.3f, r), r, Offset(cx - w * 0.24f, cy + r * 0.3f), alpha = alpha)
        drawCircle(brushFor(cx - w * 0.02f, cy - r * 0.25f, r * 1.25f), r * 1.25f, Offset(cx - w * 0.02f, cy - r * 0.25f), alpha = alpha)
        drawCircle(brushFor(cx + w * 0.22f, cy + r * 0.22f, r * 0.95f), r * 0.95f, Offset(cx + w * 0.22f, cy + r * 0.22f), alpha = alpha)
        drawRoundRect(
            brush = brushFor(cx, cy + r * 0.55f, w * 0.34f),
            topLeft = Offset(cx - w * 0.34f, cy + r * 0.05f),
            size = Size(w * 0.68f, r * 1.5f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.5f),
            alpha = alpha,
        )
    }

    if (slot == WeatherIconSlot.CLEAR_DAY || slot == WeatherIconSlot.PARTLY_CLOUDY_DAY) {
        sun(sunColor, cx + w * 0.18f, cy - w * 0.2f, w * 0.17f)
    }
    if (slot == WeatherIconSlot.CLEAR_NIGHT || slot == WeatherIconSlot.PARTLY_CLOUDY_NIGHT) {
        drawCircle(Color(0xFFB8C4FF), w * 0.22f, Offset(cx + w * 0.14f, cy - w * 0.18f))
    }

    val cloudy = slot in setOf(
        WeatherIconSlot.CLOUDY, WeatherIconSlot.FOG, WeatherIconSlot.DRIZZLE, WeatherIconSlot.RAIN,
        WeatherIconSlot.HEAVY_RAIN, WeatherIconSlot.SLEET, WeatherIconSlot.SNOW, WeatherIconSlot.HAIL,
        WeatherIconSlot.THUNDERSTORM, WeatherIconSlot.PARTLY_CLOUDY_DAY, WeatherIconSlot.PARTLY_CLOUDY_NIGHT,
    )
    if (cloudy) {
        // Soft shadow first, so the body has something to sit on.
        cloudShape(0.30f) { x, y, r ->
            Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(x, y + r * 0.9f),
                radius = r * 1.9f,
            )
        }
        cloudShape(1f) { _, _, _ ->
            Brush.verticalGradient(
                colors = listOf(bodyTop, bodyBase),
                startY = cy - w * 0.3f,
                endY = cy + w * 0.34f,
            )
        }
        // The specular arc on the upper-left, which is what makes it read as glass rather than clay.
        drawArc(
            color = Color.White.copy(alpha = 0.75f),
            startAngle = 190f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.30f, cy - w * 0.18f),
            size = Size(w * 0.42f, w * 0.42f),
            style = Stroke(width = w * 0.026f),
        )
    }
    when (slot) {
        WeatherIconSlot.DRIZZLE, WeatherIconSlot.RAIN, WeatherIconSlot.HEAVY_RAIN, WeatherIconSlot.SLEET ->
            drops(Color(0xFF7CC4FF), cx, cy + w * 0.36f, w * 0.6f, if (slot == WeatherIconSlot.HEAVY_RAIN) 5 else 3)
        WeatherIconSlot.SNOW ->
            repeat(3) { i -> drawCircle(Color.White, w * 0.045f, Offset(cx - w * 0.16f + w * 0.16f * i, cy + w * 0.4f)) }
        WeatherIconSlot.THUNDERSTORM -> bolt(Color(0xFFFFE066), cx, cy + w * 0.26f, w)
        else -> Unit
    }
}

private fun DrawScope.drawClay(slot: WeatherIconSlot) {
    val w = size.minDimension
    val cx = size.width / 2f
    val cy = size.height / 2f
    fun ball(color: Color, x: Float, y: Float, r: Float) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.85f), color, color.copy(alpha = 0.85f)),
                center = Offset(x - r * 0.35f, y - r * 0.4f),
                radius = r * 1.8f,
            ),
            radius = r,
            center = Offset(x, y),
        )
    }
    val sunColor = Color(0xFFFFC24D)
    val cloudColor = Color(0xFFE8EEF7)
    if (slot == WeatherIconSlot.CLEAR_DAY || slot == WeatherIconSlot.PARTLY_CLOUDY_DAY) ball(sunColor, cx + w * 0.14f, cy - w * 0.16f, w * 0.22f)
    if (slot == WeatherIconSlot.CLEAR_NIGHT || slot == WeatherIconSlot.PARTLY_CLOUDY_NIGHT) ball(Color(0xFF9FB2FF), cx + w * 0.12f, cy - w * 0.14f, w * 0.24f)
    if (slot !in setOf(WeatherIconSlot.CLEAR_DAY, WeatherIconSlot.CLEAR_NIGHT)) {
        ball(cloudColor, cx - w * 0.14f, cy + w * 0.1f, w * 0.2f)
        ball(cloudColor, cx + w * 0.02f, cy + w * 0.02f, w * 0.26f)
        ball(cloudColor, cx + w * 0.2f, cy + w * 0.12f, w * 0.18f)
    }
    when (slot) {
        WeatherIconSlot.RAIN, WeatherIconSlot.HEAVY_RAIN, WeatherIconSlot.DRIZZLE ->
            drops(Color(0xFF5AA9E6), cx, cy + w * 0.3f, w * 0.6f, 3)
        WeatherIconSlot.THUNDERSTORM -> bolt(Color(0xFFFFC24D), cx, cy + w * 0.24f, w)
        WeatherIconSlot.SNOW -> repeat(3) { i -> ball(Color.White, cx - w * 0.16f + w * 0.16f * i, cy + w * 0.34f, w * 0.05f) }
        else -> Unit
    }
}

private fun DrawScope.drawHalftone(slot: WeatherIconSlot) {
    val w = size.minDimension
    val cx = size.width / 2f
    val cy = size.height / 2f
    val step = w / 22f
    fun dots(mask: (Float, Float) -> Float) {
        var y = 0f
        while (y < size.height) {
            var x = 0f
            while (x < size.width) {
                val m = mask(x / size.width, y / size.height)
                if (m > 0.12f) {
                    drawCircle(Color.White.copy(alpha = 0.25f + 0.75f * m), step * 0.42f * (0.5f + m), Offset(x, y))
                }
                x += step
            }
            y += step
        }
    }
    fun lobe(px: Float, py: Float, rx: Float, ry: Float, x: Float, y: Float): Float {
        val dx = (x - px) / rx
        val dy = (y - py) / ry
        return (1f - (dx * dx + dy * dy)).coerceIn(0f, 1f)
    }
    when (slot) {
        WeatherIconSlot.CLEAR_DAY, WeatherIconSlot.CLEAR_NIGHT -> dots { x, y ->
            lobe(0.5f, 0.5f, 0.32f, 0.32f, x, y)
        }
        else -> dots { x, y ->
            maxOf(
                lobe(0.34f, 0.60f, 0.20f, 0.24f, x, y),
                lobe(0.50f, 0.46f, 0.24f, 0.28f, x, y),
                lobe(0.66f, 0.58f, 0.19f, 0.23f, x, y),
                lobe(0.50f, 0.68f, 0.34f, 0.15f, x, y),
            )
        }
    }
    if (slot == WeatherIconSlot.THUNDERSTORM) bolt(Color(0xFFFFE066), cx, cy + w * 0.24f, w)
}

private fun DrawScope.drawFrostedGlow(slot: WeatherIconSlot) {
    val w = size.minDimension
    val cx = size.width / 2f
    val cy = size.height / 2f
    val glow = when (slot) {
        WeatherIconSlot.CLEAR_NIGHT, WeatherIconSlot.PARTLY_CLOUDY_NIGHT -> Color(0xFF6EC1FF)
        WeatherIconSlot.RAIN, WeatherIconSlot.HEAVY_RAIN, WeatherIconSlot.DRIZZLE -> Color(0xFF7CC4FF)
        WeatherIconSlot.THUNDERSTORM -> Color(0xFFFFE066).copy(alpha = 0.5f)
        else -> Color(0xFFFFD166).copy(alpha = 0.6f)
    }
    // The halo sits outside the silhouette and fades, so the cloud's outline is what you see first.
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glow.copy(alpha = glow.alpha * 0.55f), Color.Transparent),
            center = Offset(cx + w * 0.06f, cy - w * 0.02f),
            radius = w * 0.62f,
        ),
        radius = w * 0.62f,
        center = Offset(cx + w * 0.06f, cy - w * 0.02f),
    )
    // One silhouette: the middle lobe is the highest, the outer ones clearly lower, and the base is
    // narrower than the widest lobe so it is a cloud and not a dome.
    val path = androidx.compose.ui.graphics.Path().apply {
        moveTo(cx - w * 0.28f, cy + w * 0.28f)
        lineTo(cx - w * 0.30f, cy + w * 0.06f)
        cubicTo(cx - w * 0.34f, cy - w * 0.08f, cx - w * 0.22f, cy - w * 0.16f, cx - w * 0.12f, cy - w * 0.12f)
        cubicTo(cx - w * 0.10f, cy - w * 0.34f, cx + w * 0.10f, cy - w * 0.36f, cx + w * 0.14f, cy - w * 0.12f)
        cubicTo(cx + w * 0.26f, cy - w * 0.10f, cx + w * 0.34f, cy + w * 0.02f, cx + w * 0.30f, cy + w * 0.12f)
        lineTo(cx + w * 0.26f, cy + w * 0.28f)
        close()
    }
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.96f), Color.White.copy(alpha = 0.62f)),
            startY = cy - w * 0.3f,
            endY = cy + w * 0.28f,
        ),
    )
    // The light bleeding through the body, kept low so it does not become a wash.
    drawPath(
        path = path,
        brush = Brush.radialGradient(
            colors = listOf(glow.copy(alpha = 0.35f), Color.Transparent),
            center = Offset(cx + w * 0.08f, cy - w * 0.04f),
            radius = w * 0.34f,
        ),
    )
    // A lighter rim all the way round: the outline is what reads as a cloud.
    drawPath(path = path, color = Color.White.copy(alpha = 0.85f), style = Stroke(width = w * 0.022f))
    if (slot == WeatherIconSlot.THUNDERSTORM) bolt(Color(0xFFFFE066), cx, cy + w * 0.24f, w)
    if (slot == WeatherIconSlot.RAIN || slot == WeatherIconSlot.HEAVY_RAIN || slot == WeatherIconSlot.DRIZZLE) {
        drops(Color(0xFF7CC4FF), cx, cy + w * 0.32f, w * 0.5f, 3)
    }
}

private fun cos(a: Float) = kotlin.math.cos(a)
private fun sin(a: Float) = kotlin.math.sin(a)
