package dev.bizenx.ghaima.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import dev.bizenx.ghaima.weather.WeatherIconSlot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Frosted Liquid Glass weather icons matching the translucent glass-cloud aesthetic:
 * - Warm glowing sun/lightning or cool blue rain/snow sitting behind/under the cloud
 * - Frosted translucent cloud body with inner color bleed and crisp specular white glass rim
 */
@Composable
internal fun LiquidGlassWeatherIcon(
    slot: WeatherIconSlot,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        when (slot) {
            WeatherIconSlot.CLEAR_DAY -> drawGlassSun(center, size.minDimension * 0.28f, withRays = true)
            WeatherIconSlot.CLEAR_NIGHT -> drawGlassMoon()
            WeatherIconSlot.PARTLY_CLOUDY_DAY -> {
                val sunCenter = Offset(size.width * 0.67f, size.height * 0.34f)
                drawGlassSun(sunCenter, size.minDimension * 0.21f, withRays = true)
                drawFrostedCloud(
                    accentGlowColor = Color(0xFFFFA726),
                    accentGlowCenter = Offset(size.width * 0.62f, size.height * 0.44f),
                )
            }
            WeatherIconSlot.PARTLY_CLOUDY_NIGHT -> {
                drawGlassMoon(Offset(size.width * 0.68f, size.height * 0.33f), size.minDimension * 0.19f)
                drawFrostedCloud(
                    accentGlowColor = Color(0xFF90CAF9),
                    accentGlowCenter = Offset(size.width * 0.62f, size.height * 0.44f),
                )
            }
            WeatherIconSlot.CLOUDY -> {
                drawFrostedCloud(
                    accentGlowColor = Color(0xFFB0BEC5),
                    accentGlowCenter = Offset(size.width * 0.50f, size.height * 0.48f),
                )
            }
            WeatherIconSlot.FOG -> {
                drawFrostedCloud(
                    accentGlowColor = Color(0xFFCFD8DC),
                    accentGlowCenter = Offset(size.width * 0.50f, size.height * 0.48f),
                    yShift = -size.height * 0.06f,
                )
                drawFogLines()
            }
            WeatherIconSlot.DRIZZLE -> {
                drawRainDrops(count = 3, heavy = false)
                drawFrostedCloud(
                    accentGlowColor = Color(0xFF448AFF),
                    accentGlowCenter = Offset(size.width * 0.52f, size.height * 0.68f),
                    yShift = -size.height * 0.08f,
                )
            }
            WeatherIconSlot.RAIN -> {
                drawRainDrops(count = 4, heavy = false)
                drawFrostedCloud(
                    accentGlowColor = Color(0xFF2979FF),
                    accentGlowCenter = Offset(size.width * 0.52f, size.height * 0.68f),
                    yShift = -size.height * 0.08f,
                )
            }
            WeatherIconSlot.HEAVY_RAIN -> {
                drawRainDrops(count = 5, heavy = true)
                drawFrostedCloud(
                    accentGlowColor = Color(0xFF2962FF),
                    accentGlowCenter = Offset(size.width * 0.52f, size.height * 0.68f),
                    yShift = -size.height * 0.08f,
                )
            }
            WeatherIconSlot.SNOW, WeatherIconSlot.SLEET, WeatherIconSlot.HAIL -> {
                drawSnowflake()
                drawFrostedCloud(
                    accentGlowColor = Color(0xFF448AFF),
                    accentGlowCenter = Offset(size.width * 0.50f, size.height * 0.70f),
                    yShift = -size.height * 0.08f,
                )
            }
            WeatherIconSlot.THUNDERSTORM -> {
                drawLightningBolt()
                drawFrostedCloud(
                    accentGlowColor = Color(0xFFFFB300),
                    accentGlowCenter = Offset(size.width * 0.54f, size.height * 0.66f),
                    yShift = -size.height * 0.08f,
                )
            }
        }
    }
}

private fun DrawScope.drawGlassSun(center: Offset, radius: Float, withRays: Boolean) {
    // Soft ambient warm halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x99FFB300), Color(0x00FF8F00)),
            center = center,
            radius = radius * 2.1f,
        ),
        radius = radius * 2.1f,
        center = center,
    )
    if (withRays) {
        val rayInner = radius * 1.32f
        val rayOuter = radius * 1.72f
        val strokeW = (radius * 0.24f).coerceAtLeast(1.6f)
        for (i in 0 until 8) {
            val angle = i * (PI / 4.0)
            val start = Offset(center.x + cos(angle).toFloat() * rayInner, center.y + sin(angle).toFloat() * rayInner)
            val end = Offset(center.x + cos(angle).toFloat() * rayOuter, center.y + sin(angle).toFloat() * rayOuter)
            drawLine(
                brush = Brush.linearGradient(listOf(Color(0xFFFFD54F), Color(0xFFFF9800)), start, end),
                start = start,
                end = end,
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
            )
        }
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFE082), Color(0xFFFFB300), Color(0xFFFB8C00)),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
            radius = radius * 1.4f,
        ),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.drawGlassMoon(
    center: Offset = this.center,
    radius: Float = size.minDimension * 0.28f,
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x6690CAF9), Color(0x0090CAF9)),
            center = center,
            radius = radius * 2.0f,
        ),
        radius = radius * 2.0f,
        center = center,
    )
    val path = Path().apply {
        addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
    }
    val cutout = Path().apply {
        val ox = center.x + radius * 0.42f
        val oy = center.y - radius * 0.22f
        addOval(Rect(ox - radius * 0.85f, oy - radius * 0.85f, ox + radius * 0.85f, oy + radius * 0.85f))
    }
    val crescent = Path().apply { op(path, cutout, androidx.compose.ui.graphics.PathOperation.Difference) }
    drawPath(
        path = crescent,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFE3F2FD), Color(0xFF90CAF9)),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius),
        ),
    )
}

private fun DrawScope.drawFrostedCloud(
    accentGlowColor: Color,
    accentGlowCenter: Offset,
    yShift: Float = 0f,
) {
    val w = size.width
    val h = size.height
    val baseY = h * 0.72f + yShift
    val left = w * 0.14f
    val right = w * 0.86f
    val bottomR = h * 0.17f

    val cloud = Path().apply {
        // Classic plump rounded glass cloud silhouette
        moveTo(left + bottomR, baseY)
        lineTo(right - bottomR, baseY)
        cubicTo(right + w * 0.04f, baseY, right + w * 0.04f, baseY - bottomR * 1.95f, right - bottomR * 0.95f, baseY - bottomR * 1.90f)
        cubicTo(right - w * 0.06f, baseY - bottomR * 3.15f, left + w * 0.24f, baseY - bottomR * 3.35f, left + w * 0.16f, baseY - bottomR * 1.95f)
        cubicTo(left - w * 0.05f, baseY - bottomR * 1.85f, left - w * 0.04f, baseY, left + bottomR, baseY)
        close()
    }

    // Translucent frosted glass fill
    drawPath(
        path = cloud,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0x52FFFFFF), Color(0x2EFFFFFF), Color(0x3DFFFFFF)),
            startY = baseY - bottomR * 3.2f,
            endY = baseY,
        ),
    )

    // Diffused inner color bleed through the frosted glass (sun / rain / lightning glow)
    drawPath(
        path = cloud,
        brush = Brush.radialGradient(
            colors = listOf(accentGlowColor.copy(alpha = 0.42f), Color.Transparent),
            center = accentGlowCenter,
            radius = size.minDimension * 0.36f,
        ),
    )

    // Crisp specular glass rim
    drawPath(
        path = cloud,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xCCFFFFFF), Color(0x55FFFFFF), Color(0xB3FFFFFF)),
            start = Offset(left, baseY - bottomR * 3f),
            end = Offset(right, baseY),
        ),
        style = Stroke(width = (size.minDimension * 0.032f).coerceIn(1f, 2.4f), join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawRainDrops(count: Int, heavy: Boolean) {
    val strokeW = (size.minDimension * if (heavy) 0.068f else 0.058f).coerceAtLeast(1.8f)
    val startY = size.height * 0.64f
    val span = size.width * 0.46f
    val leftX = size.width * 0.29f
    for (i in 0 until count) {
        val fx = if (count == 1) 0.5f else i.toFloat() / (count - 1)
        val x = leftX + fx * span
        val len = size.height * (if (i % 2 == 0) 0.20f else 0.13f)
        val top = Offset(x, startY)
        val bot = Offset(x - size.width * 0.05f, startY + len)
        drawLine(
            brush = Brush.linearGradient(listOf(Color(0xFF448AFF), Color(0xFF82B1FF)), top, bot),
            start = top,
            end = bot,
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSnowflake() {
    val cx = size.width * 0.50f
    val cy = size.height * 0.77f
    val r = size.minDimension * 0.11f
    val strokeW = (size.minDimension * 0.048f).coerceAtLeast(1.5f)
    for (i in 0 until 3) {
        val angle = i * (PI / 3.0)
        val dx = cos(angle).toFloat() * r
        val dy = sin(angle).toFloat() * r
        drawLine(
            color = Color(0xFF448AFF),
            start = Offset(cx - dx, cy - dy),
            end = Offset(cx + dx, cy + dy),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawLightningBolt() {
    val w = size.width
    val h = size.height
    val bolt = Path().apply {
        moveTo(w * 0.54f, h * 0.56f)
        lineTo(w * 0.44f, h * 0.72f)
        lineTo(w * 0.53f, h * 0.72f)
        lineTo(w * 0.47f, h * 0.89f)
        lineTo(w * 0.63f, h * 0.68f)
        lineTo(w * 0.54f, h * 0.68f)
        close()
    }
    drawPath(
        path = bolt,
        brush = Brush.verticalGradient(listOf(Color(0xFFFFD54F), Color(0xFFFFA000))),
    )
}

private fun DrawScope.drawFogLines() {
    val strokeW = (size.minDimension * 0.05f).coerceAtLeast(1.5f)
    val y1 = size.height * 0.75f
    val y2 = size.height * 0.85f
    drawLine(Color(0xB3FFFFFF), Offset(size.width * 0.22f, y1), Offset(size.width * 0.78f, y1), strokeW, StrokeCap.Round)
    drawLine(Color(0x88FFFFFF), Offset(size.width * 0.30f, y2), Offset(size.width * 0.70f, y2), strokeW, StrokeCap.Round)
}
