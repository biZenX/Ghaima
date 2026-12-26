/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.features.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.ui.core.sheets.GhaimaBottomSheet
import dev.bizenx.ghaima.ui.theme.Text
import dev.bizenx.ghaima.weather.scene.SceneType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class GlobeScenePin(
    val scene: SceneType,
    val labelRes: Int,
    val latDeg: Float,
    val lonDeg: Float,
)

private val GLOBE_PINS = listOf(
    GlobeScenePin(SceneType.DESERT, R.string.scene_desert, 30.0f, 31.2f),
    GlobeScenePin(SceneType.MOUNTAINS, R.string.scene_mountains, 46.5f, 7.9f),
    GlobeScenePin(SceneType.COASTAL_CITY, R.string.scene_coastal_city, 31.2f, 29.9f),
    GlobeScenePin(SceneType.CITY, R.string.scene_city, 35.6f, 139.7f),
    GlobeScenePin(SceneType.FOREST, R.string.scene_forest, 60.1f, 24.9f),
    GlobeScenePin(SceneType.COAST, R.string.scene_coast, -33.8f, 151.2f),
    GlobeScenePin(SceneType.HILLS, R.string.scene_hills, 55.9f, -3.2f),
    GlobeScenePin(SceneType.FIELDS, R.string.scene_fields, 41.8f, -87.6f),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SceneGlobeSheet(onDismiss: () -> Unit) {
    var rotLon by remember { mutableFloatStateOf(30f) }
    var rotLat by remember { mutableFloatStateOf(20f) }
    var selected by remember { mutableStateOf(GLOBE_PINS.first()) }

    GhaimaBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.scene_globe_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth(),
            )

            Canvas(
                modifier = Modifier
                    .size(260.dp)
                    .pointerInput(Unit) {
                        detectDragGestures { _, drag ->
                            rotLon = (rotLon - drag.x * 0.45f) % 360f
                            rotLat = (rotLat + drag.y * 0.35f).coerceIn(-65f, 65f)
                        }
                    },
            ) {
                val r = size.minDimension * 0.46f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val center = Offset(cx, cy)

                // Atmospheric glow + globe sphere
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF1A4E8A), Color(0xFF0D284D), Color(0xFF071529)),
                        center = Offset(cx - r * 0.25f, cy - r * 0.25f),
                        radius = r * 1.4f,
                    ),
                    radius = r,
                    center = center,
                )
                drawCircle(
                    color = Color(0x667CC4FF),
                    radius = r,
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )

                val lat0 = rotLat * PI / 180.0
                val lon0 = rotLon * PI / 180.0

                fun project(latDeg: Float, lonDeg: Float): Pair<Offset, Boolean> {
                    val lat = latDeg * PI / 180.0
                    val lon = lonDeg * PI / 180.0
                    val cosC = sin(lat0) * sin(lat) + cos(lat0) * cos(lat) * cos(lon - lon0)
                    val x = r * (cos(lat) * sin(lon - lon0)).toFloat()
                    val y = -r * (cos(lat0) * sin(lat) - sin(lat0) * cos(lat) * cos(lon - lon0)).toFloat()
                    return Offset(cx + x, cy + y) to (cosC >= 0.0)
                }

                // Meridians & parallels wireframe
                for (lat in listOf(-60, -30, 0, 30, 60)) {
                    var prev: Offset? = null
                    for (lon in -180..180 step 12) {
                        val (pt, visible) = project(lat.toFloat(), lon.toFloat())
                        if (visible && prev != null) {
                            drawLine(Color(0x28A8D4FF), prev, pt, strokeWidth = 1.dp.toPx())
                        }
                        prev = if (visible) pt else null
                    }
                }
                for (lon in -180 until 180 step 30) {
                    var prev: Offset? = null
                    for (lat in -84..84 step 12) {
                        val (pt, visible) = project(lat.toFloat(), lon.toFloat())
                        if (visible && prev != null) {
                            drawLine(Color(0x28A8D4FF), prev, pt, strokeWidth = 1.dp.toPx())
                        }
                        prev = if (visible) pt else null
                    }
                }

                // Scene pins
                GLOBE_PINS.forEach { pin ->
                    val (pt, visible) = project(pin.latDeg, pin.lonDeg)
                    if (visible) {
                        val isSel = pin.scene == selected.scene
                        drawCircle(
                            color = if (isSel) Color(0x66FFD166) else Color(0x447CC4FF),
                            radius = if (isSel) 11.dp.toPx() else 7.dp.toPx(),
                            center = pt,
                        )
                        drawCircle(
                            color = if (isSel) Color(0xFFFFD166) else Color(0xFF9CD4FF),
                            radius = if (isSel) 5.dp.toPx() else 3.5.dp.toPx(),
                            center = pt,
                        )
                    }
                }
            }

            // Quick scene selector row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GLOBE_PINS.take(4).forEach { pin ->
                    val isSel = pin.scene == selected.scene
                    Surface(
                        onClick = {
                            selected = pin
                            rotLon = pin.lonDeg
                            rotLat = pin.latDeg
                        },
                        color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = stringResource(pin.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.scene_globe_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
