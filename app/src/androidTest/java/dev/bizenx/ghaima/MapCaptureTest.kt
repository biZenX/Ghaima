/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.bizenx.ghaima.ui.activities.WeatherActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Photographs the radar card where it actually lives. The card sits inside the weather screen's
 * scroll container, so a capture that swipes from a fixed point lands on the header's own gestures
 * and photographs the wrong screen. Here the card is scrolled into view by its tag and the pixels
 * are taken from that node, which fails loudly if the card is not on the screen at all.
 */
@RunWith(AndroidJUnit4::class)
class MapCaptureTest {
    @get:Rule
    val rule = createAndroidComposeRule<WeatherActivity>()

    private fun shoot(tag: String, name: String) {
        val node = rule.onNodeWithTag(tag)
        node.performScrollTo()
        rule.waitForIdle()
        val bitmap = node.captureToImage().asAndroidBitmap()
        val dir = File(
            InstrumentationRegistry.getInstrumentation().targetContext.filesDir,
            "capture",
        ).apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun theMapCardIsOnScreenAndCanBePhotographed() {
        rule.waitUntil(180_000) {
            rule.onAllNodesWithTag("radar_map").fetchSemanticsNodes().isNotEmpty()
        }
        shoot("radar_map", "map-card")
    }
}
