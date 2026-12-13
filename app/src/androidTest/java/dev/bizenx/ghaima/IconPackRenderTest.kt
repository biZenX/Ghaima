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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
 * Draws the two hand-built packs at the size they are used in the app and at twice that, so the
 * shapes can be looked at rather than assumed from the vector source.
 */
@RunWith(AndroidJUnit4::class)
class IconPackRenderTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun theGlassAndClayPacksDraw() {
        rule.setContent {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B1220)).testTag("iconRoot")) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    WeatherIconStyle.entries.filter { it == WeatherIconStyle.GLASS || it == WeatherIconStyle.CLAY }.forEach { style ->
                        Text(style.id, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WeatherIconSlot.entries.forEach { slot ->
                                WeatherIcon(slot, Color(0xFFA9C6FF), Modifier.size(24.dp), style)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WeatherDetailSlot.entries.forEach { slot ->
                                WeatherDetailIcon(slot, Color(0xFFA9C6FF), Modifier.size(24.dp), style)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            WeatherIconSlot.entries.take(6).forEach { slot ->
                                WeatherIcon(slot, Color(0xFFA9C6FF), Modifier.size(48.dp), style)
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        val bitmap = rule.onNodeWithTag("iconRoot").captureToImage().asAndroidBitmap()
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        File(dir, "icon_packs.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("the pack capture is empty", bitmap.width > 100 && bitmap.height > 100)
    }
}
