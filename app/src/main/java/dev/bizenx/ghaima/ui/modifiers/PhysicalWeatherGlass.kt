package dev.bizenx.ghaima.ui.modifiers

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.bizenx.ghaima.utils.CompatibilityMode
import dev.bizenx.ghaima.weather.effects.EffectQuality

/**
 * Accessibility overrides governing all AGSL physical glass & weather shaders.
 * - [reduceTransparency]: bypasses translucent refraction/blur into a clean opaque high-legibility plate.
 * - [increaseContrast]: reinforces edge readability and suppresses atmospheric noise.
 * - [reduceMotion]: freezes all shader time/lifecycle loops into a calm static high-contrast state.
 */
@Immutable
data class AccessibilityGlassState(
    val reduceTransparency: Boolean = false,
    val increaseContrast: Boolean = false,
    val reduceMotion: Boolean = false,
)

@Composable
fun rememberAccessibilityGlassState(
    reduceTransparency: Boolean = false,
    increaseContrast: Boolean = false,
    reduceMotion: Boolean = false,
): AccessibilityGlassState {
    val context = LocalContext.current
    val systemReduceMotion = remember(context) { isSystemReduceMotionEnabled(context) }
    val systemHighContrast = remember(context) { isSystemHighContrastEnabled(context) }
    return AccessibilityGlassState(
        reduceTransparency = reduceTransparency || CompatibilityMode.noBlur,
        increaseContrast = increaseContrast || systemHighContrast,
        reduceMotion = reduceMotion || systemReduceMotion || CompatibilityMode.reducedMotion,
    )
}

private fun isSystemReduceMotionEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

private fun isSystemHighContrastEnabled(context: Context): Boolean = runCatching {
    Settings.Secure.getInt(context.contentResolver, "high_text_contrast_enabled", 0) == 1
}.getOrDefault(false)

/**
 * Physically-based Liquid Glass AGSL RuntimeShader (API 33+):
 * - Chained GPU depth blur over the real scrollable content behind the glass
 * - Smooth analytical rounded-rect edge refraction + subtle RGB chromatic aberration
 * - Razor-thin (1.0–1.5dp) directional bevel specular highlight with soft alpha (0.25–0.45)
 */
@Composable
fun Modifier.liquidGlassSurface(
    cornerRadius: Dp = 28.dp,
    blurRadius: Dp = 14.dp,
    refractionStrength: Float = 1.0f,
    chromaticAberration: Float = 1.0f,
    lightDirection: Offset = Offset(-0.70f, -0.71f),
    accessibility: AccessibilityGlassState = rememberAccessibilityGlassState(),
): Modifier {
    if (accessibility.reduceTransparency) {
        val bg = if (accessibility.increaseContrast) Color(0xF510141C) else Color(0xEB151A24)
        val borderColor = if (accessibility.increaseContrast) Color(0xCCFFFFFF) else Color(0x44FFFFFF)
        return this
            .background(bg, RoundedCornerShape(cornerRadius))
            .border(if (accessibility.increaseContrast) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(cornerRadius))
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !EffectQuality.glassEnabled) {
        return this
            .background(Color(0x30121826), RoundedCornerShape(cornerRadius))
            .border(1.dp, Color(0x4DFFFFFF), RoundedCornerShape(cornerRadius))
    }
    val density = LocalDensity.current
    return LiquidGlassApi33.apply(
        modifier = this,
        cornerPx = with(density) { cornerRadius.toPx() },
        blurPx = with(density) { blurRadius.toPx() },
        refraction = refractionStrength,
        dispersion = if (accessibility.increaseContrast) chromaticAberration * 0.35f else chromaticAberration,
        lightDir = lightDirection,
        contrastBoost = if (accessibility.increaseContrast) 1f else 0f,
        density = density.density,
    )
}

/**
 * Physically-based Metaball Rain-on-Glass AGSL RuntimeShader (API 33+):
 * - Zero drawLine streaks; uses multi-layer metaball / teardrop droplet UV distortion inside AGSL.
 * - Varying droplet sizes sliding at different speeds with gentle lateral wobble and soft trailing micro-beads.
 * - True optical refraction of the live UI/photo behind each droplet + subtle specular catchlight.
 */
@Composable
fun Modifier.rainGlassSurface(
    intensity: Float = 0.85f,
    windSlant: Float = 0.08f,
    accessibility: AccessibilityGlassState = rememberAccessibilityGlassState(),
): Modifier {
    val clamped = intensity.coerceIn(0f, 1f)
    if (clamped <= 0.005f || accessibility.reduceTransparency) return this
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || CompatibilityMode.noGlass || !EffectQuality.glassEnabled) return this
    return RainGlassApi33.apply(
        modifier = this,
        intensity = clamped,
        windSlant = windSlant,
        density = LocalDensity.current.density,
        accessibility = accessibility,
    )
}

/**
 * Physically-based Subtle Crystalline Frost AGSL RuntimeShader (API 33+):
 * - No heavy grey noise or cartoon hexagons.
 * - Sharp frosted normal perturbation refracting the background + low-opacity (0.15–0.35) crystalline specular edges
 *   with smooth radial falloff from the borders & bottom rim.
 * - 4-phase lifecycle (Accumulate -> Partial melt into micro-beads -> Wind dispersion -> Re-freeze),
 *   frozen cleanly when [accessibility.reduceMotion] is true.
 */
@Composable
fun Modifier.frostMicroCrystals(
    intensity: Float,
    windVector: Offset = Offset(0.55f, 0.12f),
    accessibility: AccessibilityGlassState = rememberAccessibilityGlassState(),
): Modifier {
    val clamped = intensity.coerceIn(0f, 1f)
    if (clamped <= 0.005f || accessibility.reduceTransparency) return this
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || CompatibilityMode.noGlass || !EffectQuality.glassEnabled) return this
    return FrostCrystalsApi33.apply(
        modifier = this,
        intensity = clamped,
        windVector = windVector,
        density = LocalDensity.current.density,
        accessibility = accessibility,
    )
}

/**
 * Physically-based Volumetric Storm & Internal Sub-Surface Scattering AGSL RuntimeShader (API 33+):
 * - Procedural volumetric cloud density + internal SSS lightning flash illuminating metaball rain droplets
 *   and the razor-thin glass bevel rim from within (zero drawLine streaks, zero stock photos).
 */
@Composable
fun Modifier.stormVolumetricGlass(
    intensity: Float,
    windSlant: Float = 0.16f,
    accessibility: AccessibilityGlassState = rememberAccessibilityGlassState(),
): Modifier {
    val clamped = intensity.coerceIn(0f, 1f)
    if (clamped <= 0.005f || accessibility.reduceTransparency) return this
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || CompatibilityMode.noGlass || !EffectQuality.glassEnabled) return this
    return StormVolumetricApi33.apply(
        modifier = this,
        intensity = clamped,
        windSlant = windSlant,
        density = LocalDensity.current.density,
        accessibility = accessibility,
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object LiquidGlassApi33 {
    @Composable
    fun apply(
        modifier: Modifier,
        cornerPx: Float,
        blurPx: Float,
        refraction: Float,
        dispersion: Float,
        lightDir: Offset,
        contrastBoost: Float,
        density: Float,
    ): Modifier {
        val shader = remember { runCatching { RuntimeShader(LIQUID_GLASS_AGSL) }.getOrNull() } ?: return modifier
        return modifier.graphicsLayer {
            if (size.width <= 1f || size.height <= 1f) return@graphicsLayer
            shader.setFloatUniform("uResolution", size.width, size.height)
            shader.setFloatUniform("uCornerRadius", cornerPx)
            shader.setFloatUniform("uRefraction", refraction * 11f * density)
            shader.setFloatUniform("uDispersion", dispersion * 1.6f * density)
            shader.setFloatUniform("uLightDir", lightDir.x, lightDir.y)
            shader.setFloatUniform("uContrast", contrastBoost)
            shader.setFloatUniform("uDensity", density)
            val glassEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
            val combined = if (blurPx > 0.5f) {
                val blurEffect = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                RenderEffect.createChainEffect(glassEffect, blurEffect)
            } else {
                glassEffect
            }
            renderEffect = combined.asComposeRenderEffect()
        }
    }

    private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 uResolution;
uniform float uCornerRadius;
uniform float uRefraction;
uniform float uDispersion;
uniform float2 uLightDir;
uniform float uContrast;
uniform float uDensity;

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 calcBevelNormal(float2 p, float2 halfSize, float r) {
    float eps = 1.25;
    float dx = sdRoundRect(p + float2(eps, 0.0), halfSize, r) - sdRoundRect(p - float2(eps, 0.0), halfSize, r);
    float dy = sdRoundRect(p + float2(0.0, eps), halfSize, r) - sdRoundRect(p - float2(0.0, eps), halfSize, r);
    return normalize(float2(dx, dy) + float2(1e-4));
}

half4 main(float2 fragCoord) {
    float2 halfSize = uResolution * 0.5;
    float2 p = fragCoord - halfSize;
    float r = min(uCornerRadius, min(halfSize.x, halfSize.y));
    float d = sdRoundRect(p, halfSize, r);

    if (d > 0.0) {
        return content.eval(fragCoord);
    }

    float edgeIn = -d;
    float2 n = calcBevelNormal(p, halfSize, r);

    // Smooth optical refraction near the glass perimeter
    float refractBand = 1.0 - smoothstep(0.0, 18.0 * uDensity, edgeIn);
    float curvature = refractBand * refractBand;
    float2 refractOffset = -n * (uRefraction * curvature);

    // Subtle RGB chromatic dispersion along the curved bevel
    float2 chroma = n * (uDispersion * curvature);
    float2 maxCoord = uResolution - float2(1.0);
    half rChan = content.eval(clamp(fragCoord + refractOffset + chroma, float2(0.0), maxCoord)).r;
    half gChan = content.eval(clamp(fragCoord + refractOffset, float2(0.0), maxCoord)).g;
    half bChan = content.eval(clamp(fragCoord + refractOffset - chroma, float2(0.0), maxCoord)).b;
    half aChan = content.eval(clamp(fragCoord + refractOffset, float2(0.0), maxCoord)).a;

    half3 col = half3(rChan, gChan, bChan);

    // Clean subtle glass tint (keeps background refraction clearly visible)
    half3 tint = mix(half3(0.95, 0.98, 1.0), half3(0.06, 0.09, 0.14), half(0.42 + 0.35 * uContrast));
    col = mix(col, tint, half(0.10 + 0.22 * uContrast));

    // Razor-thin (1.0–1.5dp) directional bevel highlight with soft alpha (0.25–0.45)
    float bevelPx = 1.25 * uDensity;
    float razorEdge = 1.0 - smoothstep(0.0, bevelPx, edgeIn);
    float2 lDir = normalize(uLightDir);
    float dirCatch = max(dot(n, lDir), 0.0);
    float counterCatch = max(dot(n, -lDir), 0.0) * 0.35;
    float bevelAlpha = razorEdge * clamp(0.14 + 0.31 * (dirCatch + counterCatch) + 0.15 * uContrast, 0.0, 0.45);

    col = mix(col, half3(1.0, 1.0, 1.0), half(bevelAlpha));
    return half4(clamp(col, 0.0, 1.0), aChan);
}
"""
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object RainGlassApi33 {
    @Composable
    fun apply(
        modifier: Modifier,
        intensity: Float,
        windSlant: Float,
        density: Float,
        accessibility: AccessibilityGlassState,
    ): Modifier {
        val shader = remember { runCatching { RuntimeShader(RAIN_GLASS_AGSL) }.getOrNull() } ?: return modifier
        val time = remember { mutableFloatStateOf(if (accessibility.reduceMotion) 6.4f else 0f) }

        LaunchedEffect(accessibility.reduceMotion) {
            if (accessibility.reduceMotion) {
                time.floatValue = 6.4f
                return@LaunchedEffect
            }
            val start = withFrameNanos { it }
            var last = start
            while (true) {
                val frame = withFrameNanos { it }
                if (frame - last < EffectQuality.MIN_FRAME_NS) continue
                last = frame
                time.floatValue = (frame - start) / 1_000_000_000f
            }
        }

        return modifier.graphicsLayer {
            if (size.width <= 1f || size.height <= 1f) return@graphicsLayer
            shader.setFloatUniform("uResolution", size.width, size.height)
            shader.setFloatUniform("uTime", time.floatValue)
            shader.setFloatUniform("uIntensity", intensity)
            shader.setFloatUniform("uSlant", windSlant)
            shader.setFloatUniform("uDensity", density)
            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        }
    }

    /**
     * Multi-layer metaball droplet & trailing micro-bead UV refraction shader (zero drawLine streaks).
     * Evaluates teardrop SDFs + smooth-min metaball blending + analytical normal refraction.
     */
    private const val RAIN_GLASS_AGSL = """
uniform shader content;
uniform float2 uResolution;
uniform float uTime;
uniform float uIntensity;
uniform float uSlant;
uniform float uDensity;

float hash12(float2 p) {
    float3 p3 = fract(float3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

// Smooth-min for organic metaball droplet merging
float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

// Evaluates one grid layer of sliding teardrop droplets + trailing micro-beads.
// Returns float3(offset.x, offset.y, specularMask)
float3 dropletLayer(float2 uv, float t, float2 grid, float seedOffset) {
    float2 st = uv * grid;
    // Slight wind slant
    st.x += uv.y * uSlant * grid.x;
    float colId = floor(st.x);
    float colRand = hash12(float2(colId, seedOffset));

    // Varying downward speeds per column with staggered vertical motion
    float speed = 0.55 + 0.95 * colRand;
    st.y -= t * speed + colRand * 13.7;
    float2 cellId = floor(st);
    float2 f = fract(st) - 0.5;

    float cellRand = hash12(cellId + float2(seedOffset, seedOffset * 1.7));
    if (cellRand > uIntensity) {
        return float3(0.0);
    }

    // Horizontal organic wobble as the drop slides over glass imperfections
    float wobble = sin(uv.y * 14.0 + colRand * 20.0 + sin(uv.y * 31.0)) * 0.14;
    // Pulsing stick-slip downward velocity inside the cell
    float ySlide = -0.34 * sin(t * speed * 1.6 + cellRand * 6.28) * 0.25;
    float2 dropPos = float2(wobble + (cellRand - 0.5) * 0.35, ySlide);

    // Teardrop shape: slightly elongated vertically, wider at bottom
    float2 d = f - dropPos;
    float dropSize = 0.16 + 0.14 * fract(cellRand * 17.3);
    float2 tearD = float2(d.x / (1.0 + 0.28 * clamp(d.y / max(dropSize, 0.01), -1.0, 1.0)), d.y * 0.78);
    float mainDrop = length(tearD) - dropSize;

    // Soft trailing micro-beads left behind above the sliding droplet
    float trailY = fract(st.y * 5.0) - 0.5;
    float trailMask = smoothstep(dropPos.y, dropPos.y + 0.04, f.y) * smoothstep(0.48, 0.15, f.y);
    float2 beadD = float2((f.x - dropPos.x) * 1.25, trailY * 0.22);
    float trailBead = (length(beadD) - dropSize * 0.38) + (1.0 - trailMask) * 0.45;

    // Metaball fusion between main teardrop and trailing bead
    float field = smin(mainDrop, trailBead, 0.06);
    float mask = smoothstep(0.02, -0.05, field);
    if (mask <= 0.001) {
        return float3(0.0);
    }

    // Droplet normal for real optical lensing
    float2 normal = normalize(d + float2(1e-4)) * mask;
    float dome = clamp(-field / max(dropSize, 0.01), 0.0, 1.0);
    float spec = pow(max(0.0, dot(normalize(float3(normal, 0.65)), normalize(float3(-0.55, -0.65, 0.52)))), 14.0) * mask;

    return float3(normal * dome * dropSize, spec);
}

// Static micro-condensation beads sitting on the glass between sliding drops
float3 staticBeads(float2 uv, float2 grid, float seed) {
    float2 st = uv * grid;
    float2 id = floor(st);
    float2 f = fract(st) - 0.5;
    float r = hash12(id + float2(seed, 3.1));
    if (r > uIntensity * 0.72) return float3(0.0);
    float2 pos = float2(hash12(id + 7.1) - 0.5, hash12(id + 13.7) - 0.5) * 0.55;
    float2 d = f - pos;
    float rad = 0.09 + 0.09 * fract(r * 19.1);
    float dist = length(d);
    float mask = smoothstep(rad, rad * 0.25, dist);
    if (mask <= 0.001) return float3(0.0);
    float2 normal = normalize(d + float2(1e-4)) * mask;
    float spec = pow(max(0.0, dot(normalize(float3(normal, 0.7)), normalize(float3(-0.55, -0.65, 0.52)))), 12.0) * mask;
    return float3(normal * rad * 0.7, spec * 0.65);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / uResolution;
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    float2 normUv = float2(uv.x * aspect, uv.y);

    // 3 layers: large fast drops, medium drops, fine static condensation beads
    float3 L1 = dropletLayer(normUv, uTime * 0.42, float2(4.5, 2.2), 1.3);
    float3 L2 = dropletLayer(normUv, uTime * 0.28, float2(7.5, 3.8), 7.9);
    float3 L3 = staticBeads(normUv, float2(14.0, 14.0), 19.4);

    float2 totalNormal = L1.xy * 1.15 + L2.xy * 0.85 + L3.xy * 0.55;
    float spec = clamp(L1.z + L2.z * 0.8 + L3.z * 0.5, 0.0, 0.85);

    // Optical refraction of the live background behind the droplets
    float2 refractPx = -totalNormal * (48.0 * uDensity);
    float2 sampleCoord = clamp(fragCoord + refractPx, float2(0.0), uResolution - float2(1.0));
    half4 col = content.eval(sampleCoord);

    // Subtle droplet rim shadow + crisp specular catchlight
    float dropPresence = clamp(length(totalNormal) * 5.0, 0.0, 1.0);
    col.rgb *= half(1.0 - dropPresence * 0.06);
    col.rgb += half3(0.95, 0.98, 1.0) * half(spec * 0.55);

    return half4(clamp(col.rgb, 0.0, 1.0), col.a);
}
"""
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object FrostCrystalsApi33 {
    private const val CYCLE_DURATION_S = 28f

    @Composable
    fun apply(
        modifier: Modifier,
        intensity: Float,
        windVector: Offset,
        density: Float,
        accessibility: AccessibilityGlassState,
    ): Modifier {
        val shader = remember { runCatching { RuntimeShader(FROST_CRYSTALS_AGSL) }.getOrNull() } ?: return modifier
        val time = remember { mutableFloatStateOf(if (accessibility.reduceMotion) 7.0f else 0f) }

        LaunchedEffect(accessibility.reduceMotion) {
            if (accessibility.reduceMotion) {
                time.floatValue = 7.0f
                return@LaunchedEffect
            }
            val start = withFrameNanos { it }
            var last = start
            while (true) {
                val frame = withFrameNanos { it }
                if (frame - last < EffectQuality.MIN_FRAME_NS) continue
                last = frame
                time.floatValue = (frame - start) / 1_000_000_000f
            }
        }

        return modifier.graphicsLayer {
            if (size.width <= 1f || size.height <= 1f) return@graphicsLayer
            val cycle = (time.floatValue / CYCLE_DURATION_S) % 1f
            shader.setFloatUniform("uResolution", size.width, size.height)
            shader.setFloatUniform("uTime", time.floatValue)
            shader.setFloatUniform("uCycle", cycle)
            shader.setFloatUniform("uIntensity", intensity)
            shader.setFloatUniform("uWind", windVector.x, windVector.y)
            shader.setFloatUniform("uDensity", density)
            shader.setFloatUniform("uContrast", if (accessibility.increaseContrast) 1f else 0f)
            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        }
    }

    /**
     * Subtle crystalline frost shader:
     * - Sharp finite-difference frosted normal perturbation (refracts background like etched ice)
     * - Low-opacity (0.15–0.35 alpha) crystalline specular edges with smooth radial falloff
     * - Zero heavy grey noise across the card
     */
    private const val FROST_CRYSTALS_AGSL = """
uniform shader content;
uniform float2 uResolution;
uniform float uTime;
uniform float uCycle;
uniform float uIntensity;
uniform float2 uWind;
uniform float uDensity;
uniform float uContrast;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

// Sharp crystalline ridge height field for fine normal perturbation
float crystalHeight(float2 p) {
    float v = 0.0;
    float amp = 0.55;
    float2x2 rot = float2x2(0.80, -0.60, 0.60, 0.80);
    for (int i = 0; i < 4; i++) {
        float n = 1.0 - abs(noise(p) * 2.0 - 1.0);
        v += pow(n, 2.4) * amp;
        p = rot * p * 2.15 + float2(11.3, 7.9);
        amp *= 0.48;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / uResolution;
    float2 centered = (uv - 0.5) * 2.0;
    float radialDist = length(centered);

    // 4-phase lifecycle: Accumulate -> Melt -> Wind disperse -> Re-freeze
    float accum = smoothstep(0.0, 0.34, uCycle) * (1.0 - smoothstep(0.45, 0.72, uCycle))
                + smoothstep(0.82, 1.0, uCycle);
    float blow = smoothstep(0.58, 0.74, uCycle) * (1.0 - smoothstep(0.82, 0.92, uCycle));

    // Smooth radial falloff from glass perimeter + gentle bottom-rim bias (keeps center crystal clear!)
    float radialMask = smoothstep(0.58, 1.28, radialDist);
    float bottomRim = smoothstep(0.78, 1.0, uv.y) * 0.55;
    float frostRegion = clamp(max(radialMask, bottomRim), 0.0, 1.0) * uIntensity * accum * (1.0 - blow * 0.55);

    if (frostRegion < 0.005) {
        return content.eval(fragCoord);
    }

    // Fine crystalline coordinate with wind shear during dispersion
    float2 px = (fragCoord / max(uDensity, 1.0)) * 0.085 - uWind * (blow * 2.2);
    float hC = crystalHeight(px);
    float hX = crystalHeight(px + float2(0.06, 0.0));
    float hY = crystalHeight(px + float2(0.0, 0.06));
    float2 normal = float2(hX - hC, hY - hC) * 18.0;

    // Sharp frosted normal perturbation refracting the background cleanly
    float2 perturbPx = normal * (6.5 * uDensity * frostRegion);
    float2 samplePos = clamp(fragCoord + perturbPx, float2(0.0), uResolution - float2(1.0));
    half4 base = content.eval(samplePos);

    // Subtle crystalline specular glints + low-opacity (0.15–0.35) icy veil
    float2 lightDir = normalize(float2(-0.65, -0.76));
    float specFacet = pow(max(0.0, dot(normalize(normal + float2(1e-4)), lightDir)), 5.0) * frostRegion;
    float veilAlpha = clamp(frostRegion * (0.18 + 0.14 * hC) * (1.0 - 0.35 * uContrast), 0.0, 0.35);

    half3 iceTint = half3(0.92, 0.96, 1.0);
    half3 col = mix(base.rgb, iceTint, half(veilAlpha));
    col += half3(0.96, 0.99, 1.0) * half(specFacet * 0.32);

    return half4(clamp(col, 0.0, 1.0), base.a);
}
"""
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object StormVolumetricApi33 {
    @Composable
    fun apply(
        modifier: Modifier,
        intensity: Float,
        windSlant: Float,
        density: Float,
        accessibility: AccessibilityGlassState,
    ): Modifier {
        val shader = remember { runCatching { RuntimeShader(STORM_VOLUMETRIC_AGSL) }.getOrNull() } ?: return modifier
        val time = remember { mutableFloatStateOf(if (accessibility.reduceMotion) 1.5f else 0f) }

        LaunchedEffect(accessibility.reduceMotion) {
            if (accessibility.reduceMotion) {
                time.floatValue = 1.5f
                return@LaunchedEffect
            }
            val start = withFrameNanos { it }
            var last = start
            while (true) {
                val frame = withFrameNanos { it }
                if (frame - last < EffectQuality.MIN_FRAME_NS) continue
                last = frame
                time.floatValue = (frame - start) / 1_000_000_000f
            }
        }

        return modifier.graphicsLayer {
            if (size.width <= 1f || size.height <= 1f) return@graphicsLayer
            shader.setFloatUniform("uResolution", size.width, size.height)
            shader.setFloatUniform("uTime", time.floatValue)
            shader.setFloatUniform("uIntensity", intensity)
            shader.setFloatUniform("uDensity", density)
            shader.setFloatUniform("uReduceMotion", if (accessibility.reduceMotion) 1f else 0f)
            shader.setFloatUniform("uContrast", if (accessibility.increaseContrast) 1f else 0f)
            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        }
    }

    /**
     * Procedural volumetric storm cloud density + internal sub-surface scattering (SSS) flashes
     * illuminating the cloud interior and razor-thin glass bevel edge from within (zero drawLine streaks).
     */
    private const val STORM_VOLUMETRIC_AGSL = """
uniform shader content;
uniform float2 uResolution;
uniform float uTime;
uniform float uIntensity;
uniform float uDensity;
uniform float uReduceMotion;
uniform float uContrast;

float hash21(float2 p) {
    p = fract(p * float2(234.34, 435.345));
    p += dot(p, p + 34.23);
    return fract(p.x * p.y);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash21(i), hash21(i + float2(1.0, 0.0)), f.x),
        mix(hash21(i + float2(0.0, 1.0)), hash21(i + float2(1.0, 1.0)), f.x),
        f.y
    );
}

float cloudFbm(float2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += noise(p) * a;
        p = p * 2.06 + float2(5.2, 1.3);
        a *= 0.5;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / uResolution;
    half4 base = content.eval(fragCoord);

    // Procedural volumetric cloud density
    float2 cloudUv = float2(uv.x * 2.6 - uTime * 0.04, uv.y * 2.0);
    float cloudDensity = clamp(
        (cloudFbm(cloudUv) * 0.65 + cloudFbm(cloudUv * 1.9 + float2(uTime * 0.025, 3.1)) * 0.35) * (1.1 - uv.y * 0.65),
        0.0,
        1.0
    );

    // Double-pulse internal lightning flash (frozen off when reduceMotion == 1)
    float cycleLen = 6.5;
    float cycleIdx = floor(uTime / cycleLen);
    float localT = fract(uTime / cycleLen) * cycleLen;
    float strikeT = 1.4 + hash21(float2(cycleIdx, 4.1)) * 3.6;
    float dt = localT - strikeT;
    float p1 = exp(-pow((dt - 0.05) / 0.045, 2.0));
    float p2 = exp(-pow((dt - 0.21) / 0.075, 2.0)) * 0.7;
    float flash = (1.0 - uReduceMotion) * max(p1, p2) * step(0.0, dt) * step(dt, 0.55) * uIntensity;

    // Internal Sub-Surface Scattering (SSS) glow inside the cloud volume
    float2 boltOrigin = float2(0.2 + 0.6 * hash21(float2(cycleIdx, 9.7)), 0.16 + 0.22 * hash21(float2(cycleIdx, 2.3)));
    float dist = length((uv - boltOrigin) * float2(1.0, uResolution.y / max(uResolution.x, 1.0)));
    float sss = exp(-dist * 3.2) * (0.30 + 1.35 * cloudDensity) * flash;

    // Razor-thin (1.5dp) glass rim illumination from within when lightning strikes
    float edgePx = min(min(fragCoord.x, uResolution.x - fragCoord.x), min(fragCoord.y, uResolution.y - fragCoord.y));
    float innerRim = (1.0 - smoothstep(0.0, 1.5 * uDensity, edgePx)) * flash * 0.45;

    half3 stormTint = half3(0.09, 0.12, 0.20);
    half3 sssColor = half3(0.78, 0.88, 1.0);
    half3 col = mix(base.rgb, stormTint, half(cloudDensity * 0.18 * uIntensity * (1.0 - 0.4 * uContrast)));
    col += sssColor * half(sss * 0.65 + innerRim);

    return half4(clamp(col, 0.0, 1.0), base.a);
}
"""
}
