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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bizenx.ghaima.R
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
            // The drops are drawn by the card's own draw pass, not by a child Canvas: a
            // fillMaxSize child inside a wrap-content box in a scrolling column gets an unbounded
            // height and therefore no size at all, which is why the layer composed and never drew.
            // drawBehind paints after the glass fill and before the text, which is where water sits.
            val rainShader = if (rain && state.shaderAllowed && !state.reduceMotion) {
                remember { RuntimeShader(RAIN_SHADER) }
            } else {
                null
            }
            var rainTime by remember { mutableFloatStateOf(0f) }
            LaunchedEffect(rainShader != null) {
                if (rainShader == null) return@LaunchedEffect
                val start = withFrameNanos { it }
                while (true) {
                    val frame = withFrameNanos { it }
                    rainTime = (frame - start) / 1_000_000_000f
                }
            }
            Box(
                modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        hazeState = hazeState,
                        variant = GlassVariant.Regular,
                        state = state,
                        shape = RoundedCornerShape(28.dp),
                    )
                    .drawBehind {
                        if (rainShader != null && size.width > 0f && size.height > 0f) {
                            rainShader.setFloatUniform("uTime", rainTime)
                            rainShader.setFloatUniform("uSize", size.width, size.height)
                            val paint = android.graphics.Paint()
                            paint.setShader(rainShader)
                            drawIntoCanvas { canvas -> canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) }
                        }
                    },
            ) {
                LiquidGlassCardBody(data, state)
            }
        }
    }
}

@Composable
private fun LiquidGlassCardBody(data: GlassCardData, state: GlassAccessibilityState) {
    // The reference card is centred and tall: city, day, one large icon, the temperature, the
    // condition, then three metrics with their glyphs along the bottom.
    val text = if (state.transparencyAllowed) Color.White else GlassContrast.OpaqueText
    val secondary = if (state.transparencyAllowed) Color.White.copy(alpha = 0.82f) else GlassContrast.OpaqueTextSecondary
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(data.city, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = text)
        Text(data.date, fontSize = 13.sp, color = secondary)
        Icon(
            painterResource(data.icon),
            contentDescription = data.condition,
            tint = text,
            modifier = Modifier.size(76.dp).padding(top = 4.dp),
        )
        Text(data.temperature, fontSize = 52.sp, fontWeight = FontWeight.SemiBold, color = text)
        Text(data.condition, fontSize = 15.sp, color = secondary)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Metric(stringResource(R.string.glass_metric_wind), data.wind, secondary)
            Metric(stringResource(R.string.glass_metric_rain), data.rainChance, secondary)
            Metric(stringResource(R.string.glass_metric_humidity), data.humidity, secondary)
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
    // The reference is white on pure black: temperature top-left, a two-line message top-right, the
    // halftone cloud across the middle, then an hourly row split by thin dividers.
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color.Black)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(
                data.temperature,
                fontFamily = FontFamily.Monospace,
                fontSize = 34.sp,
                color = Color.White,
                modifier = Modifier.padding(end = 14.dp),
            )
            Text(
                data.condition,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.86f),
            )
        }
        Box(Modifier.fillMaxWidth().size(height = 110.dp, width = 0.dp), contentAlignment = Alignment.Center) {
            HalftoneCloud(Modifier.fillMaxSize(), color = Color.White)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            data.hourly.forEachIndexed { index, entry ->
                if (index > 0) {
                    Box(Modifier.width(1.dp).height(38.dp).background(Color.White.copy(alpha = 0.18f)))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(entry.first, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color.White.copy(alpha = 0.55f))
                    Text(entry.second, fontFamily = FontFamily.Monospace, fontSize = 16.sp, color = Color.White)
                }
            }
        }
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
    fun lobe(cx: Float, cy: Float, rx: Float, ry: Float): Float {
        val dx = (x - cx) / rx
        val dy = (y - cy) / ry
        val d = dx * dx + dy * dy
        return (1f - d).coerceIn(0f, 1f)
    }
    // Three overlapping lobes with a flat base, which is the silhouette in the reference: a big
    // middle lobe, a smaller left one and a right shoulder, all sitting on the same baseline.
    val left = lobe(0.34f, 0.60f, 0.20f, 0.26f)
    val middle = lobe(0.50f, 0.46f, 0.24f, 0.30f)
    val right = lobe(0.66f, 0.58f, 0.19f, 0.25f)
    val base = lobe(0.50f, 0.68f, 0.34f, 0.16f)
    val union = maxOf(left, middle, right, base)
    // Density falls off towards the edge of the union, so the dots thin out instead of stopping.
    return (union * union).coerceIn(0f, 1f)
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
    // Says whether the layer is composed at all and what size it is given, because the same shader
    // draws correctly in the ladder band and not inside the card, so the difference is here.
    android.util.Log.d("GhaimaGlassRain", "composed")
    val runtimeShader = remember { RuntimeShader(RAIN_SHADER) }
    Canvas(modifier) {
        if (size.width > 0f && size.height > 0f) {
            android.util.Log.d("GhaimaGlassRain", "draw ${size.width.toInt()}x${size.height.toInt()} t=$time")
        }
        runtimeShader.setFloatUniform("uTime", time)
        runtimeShader.setFloatUniform("uSize", size.width, size.height)
        val paint = android.graphics.Paint()
        paint.setShader(runtimeShader)
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
        }
    }
}

internal const val RAIN_SHADER = """
uniform float2 uSize;
uniform float uTime;
float hash(float n) { return fract(sin(n * 12.9898) * 43758.5453); }

// Water on glass is refraction, not emission: its body carries the backdrop slightly displaced, its
// edge is a thin dark rim, and the only bright part is a small specular highlight. Sampling the real
// backdrop inside the shader is not worth the frames here, so the body takes the card's own tint at
// low alpha and the light is spent on the rim and the specular, which is what the eye reads as water.
float3 water(float2 p, float r, float dx) {
    float d = length(float2(dx, p.y));
    float body = 1.0 - smoothstep(0.0, r, d);
    float rim = smoothstep(0.55 * r, 0.92 * r, d) * (1.0 - smoothstep(0.92 * r, 1.05 * r, d));
    float spec = 1.0 - smoothstep(0.0, 0.34 * r, length(float2(dx + 0.34 * r, p.y + 0.34 * r)));
    // The body has to carry some light or the drop reads as a drawn circle: a faint lens fill, a
    // thin dark rim, a hairline bright edge, and one specular on the upper-left.
    float edge = smoothstep(0.86 * r, 0.96 * r, d) * (1.0 - smoothstep(0.96 * r, 1.06 * r, d));
    return float3(body * 0.22 + edge * 0.30, rim * 0.34, spec * 0.85);
}

half4 main(float2 coord) {
    float2 uv = coord / uSize;
    float aspect = uSize.x / uSize.y;
    float3 bright = float3(0.0);
    float3 dark = float3(0.0);
    float alpha = 0.0;
    float loop = 1.44;
    // Fine rain: thin low-alpha lines at two to four card heights per loop, so the surface moves
    // everywhere and not only where a drop is.
    for (int i = 0; i < 12; i++) {
        float fi = float(i);
        float x = hash(fi * 3.17);
        float sp = 2.0 + 2.0 * hash(fi * 7.31);
        float y = fract(hash(fi * 5.13) + uTime / loop * sp);
        float dxx = abs(uv.x - x) * aspect;
        float line = 1.0 - smoothstep(0.0, 0.0022, dxx);
        float above = fract(y - uv.y);
        float seg = 1.0 - smoothstep(0.0, 0.26, above);
        float a = line * seg * 0.07;
        bright += float3(0.85, 0.92, 1.0) * a;
        alpha = max(alpha, a);
    }
    // Many small drops and a few large ones: the small ones are what make the field read as rain.
    for (int i = 0; i < 20; i++) {
        float fi = float(i);
        float big = step(0.80, hash(fi * 4.77));
        float r = mix(0.006, 0.020, big) * (0.7 + 0.6 * hash(fi * 9.13));
        float x = hash(fi * 12.9898 + 4.1);
        float speed = (1.0 + big) / loop;
        float yh = fract(hash(fi * 39.425) + uTime * speed);
        float dx = (uv.x - x) * aspect;
        float2 p = float2(dx, uv.y - yh);
        float3 w = water(p, r, dx);
        bright += float3(0.86, 0.93, 1.0) * (w.x + w.z);
        dark += float3(0.20, 0.24, 0.30) * w.y;
        alpha = max(alpha, clamp(w.x * 0.9 + w.y + w.z, 0.0, 0.85));
        // The track: a wet groove above the head that thins along its length, dark on both sides and
        // only faintly bright down the middle. It is longer than the drop and that is the motion cue.
        float trackLen = 0.10 + 0.16 * big;
        float above = fract(yh - uv.y);
        float width = r * 0.42 * (1.0 - above / trackLen);
        float groove = (1.0 - smoothstep(0.0, max(width, 0.0006), abs(dx)))
                     * (1.0 - smoothstep(0.0, trackLen, above));
        float grooveEdge = (1.0 - smoothstep(0.0, max(width * 2.4, 0.0012), abs(dx)))
                         * (1.0 - smoothstep(0.0, trackLen, above));
        bright += float3(0.80, 0.88, 1.0) * groove * 0.10;
        dark += float3(0.16, 0.20, 0.26) * (grooveEdge - groove) * 0.9;
        alpha = max(alpha, clamp(groove * 0.35, 0.0, 0.6));
    }
    float3 col = max(bright - dark, float3(0.0));
    return half4(half3(col) * half(alpha), half(alpha));
}
"""

/**
 * The rain layer, proven link by link instead of by guesswork. Four bands, each drawn through the
 * same Canvas, paint and RuntimeShader path, with one more link added each time:
 *
 *  1 magenta, no uniforms      the layer and the paint draw at all
 *  2 one uniform (uTime)       a float uniform reaches the shader
 *  3 two uniforms (uTime,uSize) a float2 uniform reaches the shader with the right size
 *  4 the real rain shader      the drops themselves
 *
 * Whichever band stops showing colour is the broken link, and the frame says which without a log.
 */
@Composable
fun RainShaderLadder(modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Box(modifier.background(Color.Magenta))
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LadderBand("1 magenta", MAGENTA_SHADER)
        LadderBand("2 uTime", U_TIME_SHADER)
        LadderBand("3 uTime+uSize", U_SIZE_SHADER)
        LadderBand("4 rain", RAIN_SHADER)
    }
}

@Composable
private fun LadderBand(label: String, source: String) {
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            val frame = withFrameNanos { it }
            time = (frame - start) / 1_000_000_000f
        }
    }
    // A shader that fails to compile throws from its constructor, which would take the whole screen
    // down and leave the frame looking like a launch problem instead of a shader problem. The failure
    // is caught and printed in the band, so the picture carries its own diagnosis.
    val compiled = remember(source) { runCatching { RuntimeShader(source) } }
    Column {
        Text(label, fontSize = 11.sp, color = Color.White)
        val shader = compiled.getOrNull()
        if (shader == null) {
            Text(
                "shader failed: ${compiled.exceptionOrNull()?.message ?: "unknown"}",
                fontSize = 11.sp,
                color = Color(0xFFFF6B6B),
            )
        } else {
            Canvas(Modifier.fillMaxWidth().height(34.dp)) {
                runCatching {
                    shader.setFloatUniform("uTime", time)
                    shader.setFloatUniform("uSize", size.width, size.height)
                }
                val paint = android.graphics.Paint()
                paint.setShader(shader)
                drawIntoCanvas { canvas -> canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) }
            }
        }
    }
}

private const val MAGENTA_SHADER = """
half4 main(float2 coord) {
    return half4(1.0, 0.0, 1.0, 1.0);
}
"""

private const val U_TIME_SHADER = """
uniform float uTime;
half4 main(float2 coord) {
    return uTime >= 0.0 ? half4(1.0, 0.0, 0.0, 1.0) : half4(0.0, 1.0, 0.0, 1.0);
}
"""

private const val U_SIZE_SHADER = """
uniform float2 uSize;
uniform float uTime;
half4 main(float2 coord) {
    return uSize.x > 1.0 ? half4(0.0, 0.0, 1.0, 1.0) : half4(1.0, 1.0, 0.0, 1.0);
}
"""
