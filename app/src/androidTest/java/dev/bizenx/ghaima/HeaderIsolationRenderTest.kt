/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.bizenx.ghaima.ui.features.weather.Header
import dev.bizenx.ghaima.ui.features.weather.WeatherPalette
import dev.bizenx.ghaima.weather.TemperatureUnit
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Renders the real header and then *checks the pixels*, because a screenshot nobody asserts on
 * let a missing degree sign pass as fixed three times.
 */
@RunWith(AndroidJUnit4::class)
class HeaderIsolationRenderTest {
    @get:Rule
    val rule = createComposeRule()

    private val snapshot =
        WeatherSnapshot(
            locationName = "Cairo",
            region = "Egypt",
            tempC = 11.0,
            feelsLikeC = 9.0,
            condition = WeatherCondition.CLEAR,
            conditionText = "Clear sky",
            isDay = false,
            humidity = 42,
            windKph = 6.0,
            chanceOfRain = 0,
            highC = 19.0,
            lowC = 9.0,
            hourly = emptyList(),
            alerts = emptyList(),
            updatedAt = 0L,
            providerId = "render",
        )

    @Test
    fun theHeroDrawsItsDegreeSign() {
        val palette = WeatherPalette.Neutral
        rule.setContent {
            MaterialTheme(
                colorScheme =
                    darkColorScheme(
                        primary = palette.accent,
                        onPrimary = Color.Black,
                        surface = palette.base,
                        onSurface = palette.onBase,
                    ),
            ) {
                Box(
                    Modifier.fillMaxSize().background(palette.base).testTag("root"),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Header(
                        snapshot = snapshot,
                        unit = TemperatureUnit.CELSIUS,
                        palette = palette,
                        progress = 0.35f,
                        ambient = 0f,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
        }
        rule.waitForIdle()
        val bitmap = rule.onNodeWithTag("root").captureToImage().asAndroidBitmap()
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        File(dir, "header_isolation_collapsed.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        assertDegreeSignDrawn(bitmap)
    }

    /**
     * Fails when the hero draws its number and nothing else. The degree is a ring: a small
     * connected component to the right of the digits whose fill ratio is well under a solid box.
     */
    private fun assertDegreeSignDrawn(bitmap: Bitmap) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val bright = BooleanArray(w * h) { i ->
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            (0.299 * r + 0.587 * g + 0.114 * b) > 170.0
        }

        val seen = BooleanArray(w * h)
        val components = mutableListOf<IntArray>()
        val stack = ArrayDeque<Int>()
        for (start in 0 until w * h) {
            if (!bright[start] || seen[start]) continue
            var count = 0
            var x0 = w
            var y0 = h
            var x1 = -1
            var y1 = -1
            stack.clear()
            stack.addLast(start)
            seen[start] = true
            while (stack.isNotEmpty()) {
                val i = stack.removeLast()
                count++
                val x = i % w
                val y = i / w
                if (x < x0) x0 = x
                if (x > x1) x1 = x
                if (y < y0) y0 = y
                if (y > y1) y1 = y
                if (x > 0 && bright[i - 1] && !seen[i - 1]) { seen[i - 1] = true; stack.addLast(i - 1) }
                if (x < w - 1 && bright[i + 1] && !seen[i + 1]) { seen[i + 1] = true; stack.addLast(i + 1) }
                if (y > 0 && bright[i - w] && !seen[i - w]) { seen[i - w] = true; stack.addLast(i - w) }
                if (y < h - 1 && bright[i + w] && !seen[i + w]) { seen[i + w] = true; stack.addLast(i + w) }
            }
            components += intArrayOf(x0, y0, x1, y1, count)
        }

        val digits = components.maxByOrNull { it[2] - it[0] }
        assertTrue("the header drew nothing bright at all", digits != null)
        val rightEdge = digits!![2]
        val degree =
            components.filter { c ->
                val boxW = c[2] - c[0] + 1
                val boxH = c[3] - c[1] + 1
                val fill = c[4].toFloat() / (boxW * boxH).toFloat()
                c[0] > rightEdge && c[4] in 8..600 && fill < 0.75f
            }
        assertTrue(
            "no degree sign to the right of the digits (digits end at x=$rightEdge, " +
                "components=${components.size})",
            degree.isNotEmpty(),
        )
    }
}
