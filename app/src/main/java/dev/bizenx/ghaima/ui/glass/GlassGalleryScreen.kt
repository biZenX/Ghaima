/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.glass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bizenx.ghaima.R
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Every card look side by side over the app's own sky, so the choice is made by looking rather than
 * by reading. Debug-only entry point: the activity shows it when it is started with the gallery extra.
 */
@Composable
fun GlassGalleryScreen() {
    val context = LocalContext.current
    val glass = rememberGlassState(context)
    val hazeState = rememberHazeState()
    val data = GlassCardData(
        city = "القاهرة",
        date = "الاثنين 15 ديسمبر",
        temperature = "19°",
        condition = "صافٍ",
        wind = "12 كم/س",
        rainChance = "5%",
        humidity = "48%",
        hourly = listOf("13:00" to "21°", "14:00" to "22°", "15:00" to "22°"),
        icon = R.drawable.rounded_sunny_24,
    )

    CompositionLocalProvider(LocalGlassState provides glass) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF14609F), Color(0xFF0C3C66))))
                    .hazeSource(hazeState),
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp)
                    // Clear the status bar: the frames are the product, so a collided header is a defect.
                    .padding(top = 36.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("LIQUID_GLASS", style = MaterialTheme.typography.labelLarge, color = Color.White)
                GlassWeatherCard(data, hazeState, state = glass, style = GlassCardStyle.LIQUID_GLASS)
                Text("RAIN_GLASS", style = MaterialTheme.typography.labelLarge, color = Color.White)
                GlassWeatherCard(data, hazeState, state = glass, style = GlassCardStyle.RAIN_GLASS)
                Text("RAIN_GLASS shader ladder", style = MaterialTheme.typography.labelLarge, color = Color.White)
                RainShaderLadder(Modifier.fillMaxWidth())
                Text("DOT_MATRIX_OLED", style = MaterialTheme.typography.labelLarge, color = Color.White)
                GlassWeatherCard(data, hazeState, state = glass, style = GlassCardStyle.DOT_MATRIX_OLED)
                Text("Icon packs: clear day, partly cloudy, rain, thunder", style = MaterialTheme.typography.labelLarge, color = Color.White)
                listOf(
                    dev.bizenx.ghaima.weather.WeatherIconStyle.GLASS_VECTOR,
                    dev.bizenx.ghaima.weather.WeatherIconStyle.FROSTED_GLOW,
                    dev.bizenx.ghaima.weather.WeatherIconStyle.CLAY_3D,
                    dev.bizenx.ghaima.weather.WeatherIconStyle.HALFTONE_DOTS,
                ).forEach { pack ->
                    Text(pack.id, fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        listOf(
                            dev.bizenx.ghaima.weather.WeatherIconSlot.CLEAR_DAY,
                            dev.bizenx.ghaima.weather.WeatherIconSlot.PARTLY_CLOUDY_DAY,
                            dev.bizenx.ghaima.weather.WeatherIconSlot.RAIN,
                            dev.bizenx.ghaima.weather.WeatherIconSlot.THUNDERSTORM,
                        ).forEach { slot ->
                            WeatherIconView(pack, slot, Modifier.size(64.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * FROSTED_GLOW: a frosted cloud over a glowing body, drawn with Canvas so it needs no assets and
 * scales to any size. The glow is the blurred halo, the cloud is the frosted plate on top of it.
 */
@Composable
fun FrostedGlowIcon(modifier: Modifier = Modifier, sun: Boolean) {
    val glow = if (sun) Color(0xFFFFD166) else Color(0xFF6EC1FF)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // The body behind the cloud.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.95f), glow.copy(alpha = 0f)),
                center = Offset(w * 0.62f, h * 0.36f),
                radius = w * 0.42f,
            ),
            radius = w * 0.42f,
            center = Offset(w * 0.62f, h * 0.36f),
        )
        // Frosted cloud: three overlapping lobes with a soft white fill and a lighter rim.
        val lobes = listOf(
            Triple(0.36f, 0.62f, 0.22f),
            Triple(0.52f, 0.50f, 0.26f),
            Triple(0.70f, 0.64f, 0.20f),
        )
        lobes.forEach { (cx, cy, r) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.92f), Color.White.copy(alpha = 0.55f)),
                    center = Offset(w * cx, h * cy),
                    radius = w * r,
                ),
                radius = w * r,
                center = Offset(w * cx, h * cy),
            )
        }
        drawCircle(
            color = Color.White.copy(alpha = 0.55f),
            radius = w * 0.27f,
            center = Offset(w * 0.52f, h * 0.50f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.012f),
        )
    }
}
