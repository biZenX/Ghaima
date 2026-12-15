/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.glass

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState

/** What the card shows, independent of where the numbers come from. */
data class GlassCardData(
    val city: String,
    val date: String,
    val temperature: String,
    val condition: String,
    val wind: String,
    val rainChance: String,
    val humidity: String,
    val hourly: List<Pair<String, String>> = emptyList(),
    @DrawableRes val icon: Int,
)

/**
 * The three card looks the spec asks for, drawn by one composable so they share the same data and the
 * same accessibility rule.
 *
 * LIQUID_GLASS and RAIN_GLASS are the same card: RAIN_GLASS adds the refraction layer, and only when
 * the state allows a shader and motion. DOT_MATRIX_OLED is a different drawing, not a recolour: pure
 * black, a monospace hourly row and a dot-matrix cloud, and it never blurs.
 */
@Composable
fun GlassWeatherCard(
    data: GlassCardData,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    state: GlassAccessibilityState = LocalGlassState.current,
    style: GlassCardStyle = state.cardStyle,
) {
    when (style) {
        GlassCardStyle.DOT_MATRIX_OLED -> DotMatrixCard(data, modifier)
        GlassCardStyle.LIQUID_GLASS, GlassCardStyle.RAIN_GLASS -> {
            val rain = style == GlassCardStyle.RAIN_GLASS
            Box(
                modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        hazeState = hazeState,
                        variant = GlassVariant.Regular,
                        state = state,
                        shape = RoundedCornerShape(28.dp),
                    ),
            ) {
                if (rain && state.shaderAllowed && !state.reduceMotion) {
                    RainRefractionLayer(Modifier.fillMaxSize())
                }
                LiquidGlassCardBody(data, state)
            }
        }
    }
}

@Composable
private fun LiquidGlassCardBody(data: GlassCardData, state: GlassAccessibilityState) {
    val text = if (state.transparencyAllowed) Color.White else GlassContrast.OpaqueText
    val secondary = if (state.transparencyAllowed) Color.White.copy(alpha = 0.72f) else GlassContrast.OpaqueTextSecondary
    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(data.city, style = MaterialTheme.typography.titleMedium, color = text)
                Text(data.date, style = MaterialTheme.typography.bodySmall, color = secondary)
            }
            Icon(painterResource(data.icon), contentDescription = data.condition, tint = text, modifier = Modifier.size(36.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(data.temperature, fontSize = 56.sp, fontWeight = FontWeight.Light, color = text)
            Text(data.condition, style = MaterialTheme.typography.titleMedium, color = secondary)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Metric("wind", data.wind, secondary)
            Metric("rain", data.rainChance, secondary)
            Metric("humidity", data.humidity, secondary)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

/**
 * Dot-matrix OLED: pure black, monospace hourly row, and a cloud drawn as a halftone of dots. No
 * blur, no translucency, so it reads the same in every accessibility state.
 */
@Composable
private fun DotMatrixCard(data: GlassCardData, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color.Black)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                data.city,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                color = Color(0xFFB6FF3C),
            )
            Text(data.date, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color(0xFF6E7A5A))
        }
        Box(Modifier.fillMaxWidth().size(height = 96.dp, width = 0.dp), contentAlignment = Alignment.Center) {
            HalftoneCloud(Modifier.fillMaxSize(), color = Color(0xFFB6FF3C))
        }
        Text(
            text = data.hourly.takeIf { it.isNotEmpty() }?.joinToString("  |  ") { "${it.first} ${it.second}" }
                ?: "${data.temperature}  |  ${data.condition}",
            fontFamily = FontFamily.Monospace,
            fontSize = 15.sp,
            color = Color(0xFFB6FF3C),
        )
    }
}

/** A cloud as a grid of dots whose radius follows a soft mask, drawn procedurally. */
@Composable
private fun HalftoneCloud(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val step = 6.dp.toPx()
        val cols = (size.width / step).toInt()
        val rows = (size.height / step).toInt()
        if (cols <= 0 || rows <= 0) return@Canvas
        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val nx = col.toFloat() / cols
                val ny = row.toFloat() / rows
                val cloud = cloudMask(nx, ny)
                if (cloud <= 0.08f) continue
                drawCircle(
                    color = color.copy(alpha = 0.25f + 0.75f * cloud),
                    radius = step * 0.32f * (0.4f + cloud),
                    center = Offset(col * step + step / 2f, row * step + step / 2f),
                )
            }
        }
    }
}

/** Soft union of three lobes: the silhouette the dots are sampled from. */
private fun cloudMask(x: Float, y: Float): Float {
    fun lobe(cx: Float, cy: Float, r: Float): Float {
        val dx = (x - cx) / r
        val dy = (y - cy) / r
        val d = dx * dx + dy * dy
        return (1f - d).coerceIn(0f, 1f)
    }
    return maxOf(lobe(0.36f, 0.62f, 0.30f), lobe(0.56f, 0.46f, 0.34f), lobe(0.74f, 0.64f, 0.26f))
}

/**
 * The refraction layer for RAIN_GLASS: a RuntimeShader that draws sliding drops with a bright rim and
 * a dark tail. It is an overlay, not a sample of the backdrop, so it refracts by drawing the water
 * rather than by bending what is behind it. API 33+ only; below that and under reduce motion the card
 * is the plain liquid glass, which is why this is called only when [GlassAccessibilityState.shaderAllowed].
 */
@Composable
private fun RainRefractionLayer(modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            val frame = withFrameNanos { it }
            time = (frame - start) / 1_000_000_000f
        }
    }
    val runtimeShader = remember { RuntimeShader(RAIN_SHADER) }
    Canvas(modifier) {
        runtimeShader.setFloatUniform("uTime", time)
        runtimeShader.setFloatUniform("uSize", size.width, size.height)
        val paint = android.graphics.Paint()
        paint.setShader(runtimeShader)
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
        }
    }
}

private const val RAIN_SHADER = """
uniform float2 uSize;
uniform float uTime;
half4 main(float2 coord) {
    float2 uv = coord / uSize;
    float3 col = float3(0.0);
    float alpha = 0.0;
    for (int i = 0; i < 9; i++) {
        float fi = float(i);
        float x = fract(sin(fi * 12.9898) * 43758.5453);
        float speed = 0.10 + 0.12 * fract(sin(fi * 78.233) * 12543.123);
        float y = fract(fract(sin(fi * 39.425) * 24634.6345) + uTime * speed);
        float2 d = uv - float2(x, y);
        d.x *= uSize.x / uSize.y;
        float r = length(d);
        float drop = smoothstep(0.030, 0.0, r);
        float tail = smoothstep(0.035, 0.0, abs(d.x)) * smoothstep(0.16, 0.0, max(d.y, 0.0)) * 0.35;
        float rim = smoothstep(0.034, 0.026, r) * 0.6;
        float shade = drop * 0.22 + rim + tail;
        col += float3(0.85, 0.92, 1.0) * shade;
        alpha = max(alpha, clamp(drop * 0.55 + rim + tail, 0.0, 0.85));
    }
    return half4(half3(col), half(alpha));
}
"""
