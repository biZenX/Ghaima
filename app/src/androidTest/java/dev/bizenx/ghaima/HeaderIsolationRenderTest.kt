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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.bizenx.ghaima.ui.features.weather.HERO_READING_TAG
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
 * Renders the real header and then checks the hero reading two ways: the text it actually holds,
 * and the pixels inside that text's own node.
 *
 * The pixel pass runs on the reading node alone, captured twice from the same composition, once
 * with the degree and once without. Whatever appears in the first and not the second is the glyph
 * itself, so a decoration in the background cannot stand in for it - which is exactly how a missing
 * degree sign passed as fixed four times.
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

    private fun host(progress: Float, degrees: Boolean) {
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
                    Modifier.fillMaxSize().background(palette.base),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Header(
                        snapshot = snapshot,
                        unit = TemperatureUnit.CELSIUS,
                        palette = palette,
                        progress = progress,
                        ambient = 0f,
                        modifier = Modifier.padding(horizontal = 20.dp),
                        showDegree = degrees,
                    )
                }
            }
        }
    }

    /** The reading is one run of text that holds the degree character. */
    @Test
    fun theReadingHoldsTheDegreeCharacter() {
        host(progress = 0f, degrees = true)
        rule.waitForIdle()
        val text =
            rule.onNodeWithTag(HERO_READING_TAG, useUnmergedTree = true)
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .joinToString("") { it.text }
        save(rule.onNodeWithTag(HERO_READING_TAG, useUnmergedTree = true).captureToImage().asAndroidBitmap(), "hero_reading_semantics.png")
        assertTrue("the hero reading is \"$text\", which carries no degree sign", text.contains('\u00b0'))
    }

    /** With the degree the run is wider than the same run without it, at both header states. */
    @Test
    fun theDegreeWidensTheRun() {
        var degrees by mutableStateOf(true)
        val palette = WeatherPalette.Neutral
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(surface = palette.base, onSurface = palette.onBase)) {
                Box(Modifier.fillMaxSize().background(palette.base), contentAlignment = Alignment.TopCenter) {
                    Header(
                        snapshot = snapshot,
                        unit = TemperatureUnit.CELSIUS,
                        palette = palette,
                        progress = 0f,
                        ambient = 0f,
                        modifier = Modifier.padding(horizontal = 20.dp),
                        showDegree = degrees,
                    )
                }
            }
        }
        rule.waitForIdle()
        val withDegree = rule.onNodeWithTag(HERO_READING_TAG, useUnmergedTree = true).run {
            val bounds = getUnclippedBoundsInRoot()
            bounds.right - bounds.left
        }
        rule.runOnIdle { degrees = false }
        rule.waitForIdle()
        val without = rule.onNodeWithTag(HERO_READING_TAG, useUnmergedTree = true).run {
            val bounds = getUnclippedBoundsInRoot()
            bounds.right - bounds.left
        }
        assertTrue(
            "the run did not grow by a degree sign: $withDegree with it, $without without it",
            withDegree > without,
        )
    }

    /**
     * The glyph's pixels: present with the degree, gone without it, in the same node. Captured at
     * the expanded header, which is what the home screen shows.
     */
    @Test
    fun theDegreeRingIsDrawnAndOnlyWhenItIsAskedFor() {
        var degrees by mutableStateOf(true)
        val palette = WeatherPalette.Neutral
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(surface = palette.base, onSurface = palette.onBase)) {
                Box(Modifier.fillMaxSize().background(palette.base), contentAlignment = Alignment.TopCenter) {
                    Header(
                        snapshot = snapshot,
                        unit = TemperatureUnit.CELSIUS,
                        palette = palette,
                        progress = 0f,
                        ambient = 0f,
                        modifier = Modifier.padding(horizontal = 20.dp),
                        showDegree = degrees,
                    )
                }
            }
        }
        rule.waitForIdle()
        val on = rule.onNodeWithTag(HERO_READING_TAG, useUnmergedTree = true).captureToImage().asAndroidBitmap()
        save(on, "hero_degree_on.png")
        val onRing = degreeRing(on)
        assertTrue("the degree was asked for and no ring appeared beside the digits", onRing != null)

        rule.runOnIdle { degrees = false }
        rule.waitForIdle()
        val off = rule.onNodeWithTag(HERO_READING_TAG, useUnmergedTree = true).captureToImage().asAndroidBitmap()
        save(off, "hero_degree_off.png")
        val offRing = degreeRing(off)
        assertTrue(
            "with the degree switched off something still sits beside the digits at " +
                "${offRing?.joinToString()} - the check cannot tell a glyph from decoration",
            offRing == null,
        )
    }

    private fun save(bitmap: Bitmap, name: String) {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * The ring beside the digits, or null. The digits are the two heaviest bright components; the
     * ring is a light one to their right, above their midline.
     */
    private fun degreeRing(bitmap: Bitmap): IntArray? {
        val parts = components(bitmap)
        if (parts.size < 2) return null
        val digits = parts.sortedByDescending { it[4] }.take(2)
        val rightEdge = digits.maxOf { it[2] }
        val digitTop = digits.minOf { it[1] }
        val digitBottom = digits.maxOf { it[3] }
        val digitHeight = digitBottom - digitTop + 1
        return parts.firstOrNull { c ->
            val boxW = c[2] - c[0] + 1
            val boxH = c[3] - c[1] + 1
            val fill = c[4].toFloat() / (boxW * boxH).toFloat()
            c[0] > rightEdge &&
                c[4] >= 15 &&
                fill < 0.75f &&
                boxH >= digitHeight * 0.05f &&
                boxH <= digitHeight * 0.75f &&
                c[1] < digitTop + digitHeight * 0.5f
        }
    }

    private fun components(bitmap: Bitmap): List<IntArray> {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val bright = BooleanArray(w * h) { i ->
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            (0.299 * r + 0.587 * g + 0.114 * b) > 150.0
        }
        val seen = BooleanArray(w * h)
        val out = mutableListOf<IntArray>()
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
            out += intArrayOf(x0, y0, x1, y1, count)
        }
        return out
    }
}
