/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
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
import dev.bizenx.ghaima.ui.components.WeatherDetailIcon
import dev.bizenx.ghaima.ui.components.WeatherIcon
import dev.bizenx.ghaima.weather.WeatherDetailSlot
import dev.bizenx.ghaima.weather.WeatherIconSlot
import dev.bizenx.ghaima.weather.WeatherIconStyle
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Draws the hand-built packs at the size the app uses them, on a dark surface and a light one,
 * so the shapes are judged as icons rather than as vector source.
 */
@RunWith(AndroidJUnit4::class)
class IconPackRenderTest {
    @get:Rule
    val rule = createComposeRule()

    private val packs = listOf(WeatherIconStyle.GLASS, WeatherIconStyle.CLAY)

    @Test
    fun theGlassAndClayPacksDrawOnBothSurfaces() {
        rule.setContent {
            Column(Modifier.fillMaxSize()) {
                surface("iconDark", Color(0xFF0B1220), Color.White, Modifier.weight(1f).fillMaxWidth())
                surface("iconLight", Color(0xFFF4F1FA), Color(0xFF191428), Modifier.weight(1f).fillMaxWidth())
            }
        }
        rule.waitForIdle()
        listOf("iconDark", "iconLight").forEach { tag ->
            val bitmap = rule.onNodeWithTag(tag).captureToImage().asAndroidBitmap()
            val dir = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
            File(dir, "$tag.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            assertTrue("$tag capture is empty", bitmap.width > 100 && bitmap.height > 100)
        }
    }

    @androidx.compose.runtime.Composable
    private fun surface(tag: String, background: Color, ink: Color, modifier: Modifier) {
        Box(modifier.background(background).testTag(tag)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                packs.forEach { style ->
                    Text(style.id, color = ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WeatherIconSlot.entries.forEach { slot ->
                            WeatherIcon(slot, ink, Modifier.size(24.dp), style)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WeatherDetailSlot.entries.forEach { slot ->
                            WeatherDetailIcon(slot, ink, Modifier.size(24.dp), style)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WeatherIconSlot.entries.take(7).forEach { slot ->
                            WeatherIcon(slot, ink, Modifier.size(48.dp), style)
                        }
                    }
                }
            }
        }
    }
}
