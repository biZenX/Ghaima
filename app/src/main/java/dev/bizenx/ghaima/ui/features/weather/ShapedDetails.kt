/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.features.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.bizenx.ghaima.ui.components.WeatherDetailIcon
import dev.bizenx.ghaima.ui.theme.Text
import dev.bizenx.ghaima.weather.WeatherDetailSlot
import dev.bizenx.ghaima.weather.model.WeatherSnapshot

private val UV_COLORS = listOf(
    Color(0xFF6DD58C),
    Color(0xFFF2C94C),
    Color(0xFFF2994A),
    Color(0xFFEB5757),
    Color(0xFFBB6BD9),
)

/**
 * Material 3 Expressive shaped metric tiles for Ghaima's weather details.
 * Each tile gets a distinctive expressive shape (Cookie, Clover, Pill, SoftBurst, Rounded)
 * with subtle live data accents (UV arc, pressure gauge, humidity level).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ShapedDetailsGrid(
    items: List<Detail>,
    snapshot: WeatherSnapshot,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { detail ->
                    ShapedDetailTile(
                        detail = detail,
                        snapshot = snapshot,
                        palette = palette,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun shapeForSlot(slot: WeatherDetailSlot): Shape = when (slot) {
    WeatherDetailSlot.UV -> MaterialShapes.Sunny.toShape()
    WeatherDetailSlot.HUMIDITY -> MaterialShapes.Clover4Leaf.toShape()
    WeatherDetailSlot.PRESSURE -> MaterialShapes.Cookie9Sided.toShape()
    WeatherDetailSlot.WIND, WeatherDetailSlot.GUSTS -> CircleShape
    WeatherDetailSlot.CLOUD_COVER -> MaterialShapes.SoftBurst.toShape()
    else -> RoundedCornerShape(36.dp)
}

@Composable
private fun ShapedDetailTile(
    detail: Detail,
    snapshot: WeatherSnapshot,
    palette: WeatherPalette,
    modifier: Modifier = Modifier,
) {
    val shape = shapeForSlot(detail.slot)
    Surface(
        color = palette.card,
        shape = shape,
        modifier = modifier.aspectRatio(1f),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            // Subtle data-driven ambient gauge ring for UV / Pressure / Humidity
            when (detail.slot) {
                WeatherDetailSlot.UV -> {
                    val uv = (snapshot.extras?.uvIndex ?: 0.0).toFloat().coerceIn(0f, 11f)
                    val colorIdx = ((uv / 11f) * (UV_COLORS.lastIndex)).toInt().coerceIn(0, UV_COLORS.lastIndex)
                    Canvas(Modifier.fillMaxSize().padding(18.dp)) {
                        val stroke = 5.dp.toPx()
                        val pad = stroke / 2f
                        val s = Size(size.width - stroke, size.height - stroke)
                        drawArc(
                            color = palette.onBase.copy(alpha = 0.10f),
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = s,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = UV_COLORS[colorIdx].copy(alpha = 0.85f),
                            startAngle = 135f,
                            sweepAngle = 270f * (uv / 11f).coerceAtLeast(0.06f),
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = s,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                WeatherDetailSlot.PRESSURE -> {
                    val p = ((snapshot.extras?.pressureHpa ?: 1013.0) - 960.0).toFloat() / 80f
                    val frac = p.coerceIn(0.05f, 1f)
                    Canvas(Modifier.fillMaxSize().padding(18.dp)) {
                        val stroke = 5.dp.toPx()
                        val pad = stroke / 2f
                        val s = Size(size.width - stroke, size.height - stroke)
                        drawArc(
                            color = palette.onBase.copy(alpha = 0.10f),
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = s,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = palette.accent.copy(alpha = 0.85f),
                            startAngle = 135f,
                            sweepAngle = 270f * frac,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = s,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                else -> Unit
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WeatherDetailIcon(detail.slot, palette.accent, Modifier.size(26.dp))
                Text(
                    text = detail.value,
                    color = palette.onBase,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(detail.label),
                    color = palette.onBaseMuted,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
