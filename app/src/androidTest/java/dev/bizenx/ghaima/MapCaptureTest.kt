/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import android.content.Intent
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.bizenx.ghaima.ui.activities.WeatherActivity
import dev.bizenx.ghaima.ui.features.weather.MapCaptureHooks
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Photographs the radar card in every layer, in the card and in the full-screen map, without a
 * single swipe. The card lives inside the weather screen's scroll container, so a capture that
 * swipes at fixed coordinates ends up on the header's gestures and photographs the wrong screen;
 * instead the app is asked to reveal the card, put it on a named layer and expand it, and the frame
 * is taken from the window. Nothing here waits on Compose idleness, because the map runs a
 * continuous rotation loop and the composition never goes quiet.
 */
@RunWith(AndroidJUnit4::class)
class MapCaptureTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val layers = listOf("WIND", "RAIN", "TEMPERATURE", "CLOUDS", "SATELLITE")

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun save(bitmap: Bitmap, name: String) {
        val dir = File(instrumentation.targetContext.filesDir, "capture").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun shoot(name: String) {
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        assertNotNull("no frame for $name", bitmap)
        save(bitmap, name)
    }

    private fun setLanguage(tag: String) {
        instrumentation.targetContext
            .getSharedPreferences("app_language", android.content.Context.MODE_PRIVATE)
            .edit().putString("language", tag).commit()
    }

    private fun pass(tag: String) {
        onMain { MapCaptureHooks.reveal = false; MapCaptureHooks.fullscreen = false; MapCaptureHooks.layerName = null; MapCaptureHooks.revision++ }
        setLanguage(tag)
        val intent = Intent(instrumentation.targetContext, WeatherActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val activity = instrumentation.startActivitySync(intent)
        assertNotNull("the weather screen never started in $tag", activity)
        try {
            Thread.sleep(15_000)
            onMain { MapCaptureHooks.reveal = true; MapCaptureHooks.revision++ }
            Thread.sleep(5_000)
            for (layer in layers) {
                onMain { MapCaptureHooks.layerName = layer; MapCaptureHooks.revision++ }
                Thread.sleep(10_000)
                shoot("map-card-$tag-$layer")
            }
            onMain { MapCaptureHooks.fullscreen = true; MapCaptureHooks.revision++ }
            Thread.sleep(12_000)
            for (layer in layers) {
                onMain { MapCaptureHooks.layerName = layer; MapCaptureHooks.revision++ }
                Thread.sleep(12_000)
                shoot("map-full-$tag-$layer")
            }
        } finally {
            activity.finish()
        }
    }

    @Test
    fun theMapIsPhotographedInEveryLayerInBothLanguagesAndBothSizes() {
        pass("ar")
        pass("en")
        setLanguage("ar")
    }
}
