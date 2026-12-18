package dev.bizenx.ghaima.ui.features.weather

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.ui.modifiers.AccessibilityGlassState
import dev.bizenx.ghaima.ui.modifiers.frostMicroCrystals
import dev.bizenx.ghaima.ui.modifiers.liquidGlassSurface
import dev.bizenx.ghaima.ui.modifiers.rainGlassSurface
import dev.bizenx.ghaima.ui.modifiers.stormVolumetricGlass

enum class ShaderPreviewMode(val label: String) {
    LIQUID_GLASS("Liquid Glass"),
    RAIN_GLASS("Rain Glass"),
    FROST_GLASS("Frost Glass"),
    STORM_SSS("Storm SSS"),
}

/**
 * Real-time interactive AGSL RuntimeShader testbed.
 *
 * Scroll the high-detail photo & typography grid behind the glass viewport to inspect:
 * - True Liquid Glass depth blur, edge refraction, RGB chromatic aberration, and 1.25dp directional bevel
 * - Metaball Rain-on-Glass teardrop UV lensing & sliding trails (zero drawLine streaks)
 * - Subtle crystalline frosted normal perturbation & low-opacity specular edges with radial falloff
 * - Volumetric Storm cloud density + internal sub-surface scattering lightning flashes
 */
@Composable
fun WeatherShaderPreviewScreen(
    modifier: Modifier = Modifier,
) {
    var mode by remember { mutableStateOf(ShaderPreviewMode.RAIN_GLASS) }
    var reduceMotion by remember { mutableStateOf(false) }
    var reduceTransparency by remember { mutableStateOf(false) }
    var increaseContrast by remember { mutableStateOf(false) }

    val accessibility = AccessibilityGlassState(
        reduceTransparency = reduceTransparency,
        increaseContrast = increaseContrast,
        reduceMotion = reduceMotion,
    )

    val shaderModifier = when (mode) {
        ShaderPreviewMode.LIQUID_GLASS -> Modifier.liquidGlassSurface(
            cornerRadius = 28.dp,
            blurRadius = 14.dp,
            refractionStrength = 1.0f,
            chromaticAberration = 1.0f,
            accessibility = accessibility,
        )
        ShaderPreviewMode.RAIN_GLASS -> Modifier
            .liquidGlassSurface(
                cornerRadius = 28.dp,
                blurRadius = 6.dp,
                refractionStrength = 0.85f,
                chromaticAberration = 0.7f,
                accessibility = accessibility,
            )
            .rainGlassSurface(
                intensity = 0.88f,
                windSlant = 0.08f,
                accessibility = accessibility,
            )
        ShaderPreviewMode.FROST_GLASS -> Modifier
            .liquidGlassSurface(
                cornerRadius = 28.dp,
                blurRadius = 10.dp,
                refractionStrength = 0.75f,
                chromaticAberration = 0.6f,
                accessibility = accessibility,
            )
            .frostMicroCrystals(
                intensity = 0.90f,
                accessibility = accessibility,
            )
        ShaderPreviewMode.STORM_SSS -> Modifier
            .liquidGlassSurface(
                cornerRadius = 28.dp,
                blurRadius = 8.dp,
                refractionStrength = 0.8f,
                chromaticAberration = 0.6f,
                accessibility = accessibility,
            )
            .rainGlassSurface(
                intensity = 0.92f,
                windSlant = 0.18f,
                accessibility = accessibility,
            )
            .stormVolumetricGlass(
                intensity = 0.95f,
                accessibility = accessibility,
            )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B1220)),
    ) {
        // 1. Live GPU shader applied directly over a REAL scrollable high-detail photo + typography grid
        // so refraction, blur, chromatic aberration, and droplet lensing are unmistakably visible.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(shaderModifier),
        ) {
            HighDetailScrollableTestBackdrop()
        }

        // 2. Floating Glass Readout Card (minimal, lets the refracted scrolling content shine through)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 18.dp, start = 20.dp, end = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(if (reduceTransparency) Color(0xEB101520) else Color(0x280D1422))
                .border(
                    width = if (increaseContrast) 1.5.dp else 1.dp,
                    color = if (increaseContrast) Color(0xCCFFFFFF) else Color(0x4DFFFFFF),
                    shape = RoundedCornerShape(28.dp),
                )
                .padding(horizontal = 22.dp, vertical = 18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "11°",
                        color = Color.White,
                        fontSize = 54.sp,
                        fontWeight = FontWeight.Light,
                        lineHeight = 56.sp,
                    )
                    Text(
                        text = "Cairo · ${mode.label}",
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Scroll background",
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        text = "to verify AGSL refraction",
                        color = Color.White.copy(alpha = 0.62f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }

        // 3. Interactive Shader Mode & Accessibility Controls Dock
        Surface(
            color = Color(0xD90E1420),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShaderPreviewMode.entries.forEach { item ->
                        FilterChip(
                            selected = mode == item,
                            onClick = { mode = item },
                            label = { Text(item.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF3A7AFE),
                                selectedLabelColor = Color.White,
                                labelColor = Color.White.copy(alpha = 0.82f),
                            ),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TogglePill("Reduce Motion", reduceMotion) { reduceMotion = !reduceMotion }
                    TogglePill("Reduce Transparency", reduceTransparency) { reduceTransparency = !reduceTransparency }
                    TogglePill("Increase Contrast", increaseContrast) { increaseContrast = !increaseContrast }
                }
            }
        }
    }
}

@Composable
private fun TogglePill(label: String, active: Boolean, onClick: () -> Unit) {
    val bg = if (active) Color(0xFF2E5C9A) else Color(0x22FFFFFF)
    val border = if (active) Color(0xAAFFFFFF) else Color(0x33FFFFFF)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(100.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun HighDetailScrollableTestBackdrop() {
    val rows = remember {
        listOf(
            "CAIRO · 30.0444° N, 31.2357° E" to "11°C · WIND 1.8 KM/H · HUMIDITY 74%",
            "ECMWF IFS HRES 0.1° TELEMETRY" to "PRESSURE 1018 hPa · DEW POINT 6°C",
            "OPTICAL REFRACTION GRID · A1" to "0123456789 · ABCDEFGHIJKLMNOPQRSTUVWXYZ",
            "CHROMATIC DISPERSION TEST · B2" to "R / G / B SUB-PIXEL EDGE SEPARATION",
            "METABALL DROPLET LENSING · C3" to "SURFACE TENSION + TRAIL MICRO-BEADS",
            "CRYSTALLINE NORMAL PERTURB · D4" to "RADIAL FALLOFF · SPECULAR FACET EDGES",
            "VOLUMETRIC CLOUD SSS · E5" to "INTERNAL LIGHTNING ATTENUATION FIELD",
            "CAIRO HOURLY · 2 AM -> 6 AM" to "10° · 10° · 10° · 9° · 9° · CLEAR NIGHT",
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF102A4C),
                    0.35f to Color(0xFF1E4C7A),
                    0.70f to Color(0xFF2A3658),
                    1f to Color(0xFF0E1626),
                ),
            ),
        contentPadding = PaddingValues(top = 170.dp, bottom = 150.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Image(
                painter = painterResource(R.drawable.scene_city),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(20.dp)),
            )
        }
        itemsIndexed(rows) { index, (title, subtitle) ->
            val accent = when (index % 4) {
                0 -> Color(0xFFFFB74D)
                1 -> Color(0xFF64B5F6)
                2 -> Color(0xFF81C784)
                else -> Color(0xFFBA68C8)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x28FFFFFF))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(accent),
                    )
                    Text(
                        text = title,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                }
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.85f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                )
            }
        }
        item {
            Image(
                painter = painterResource(R.drawable.scene_mountains),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(20.dp)),
            )
        }
    }
}
