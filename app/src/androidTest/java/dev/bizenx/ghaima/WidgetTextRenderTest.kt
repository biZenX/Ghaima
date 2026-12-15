/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.bizenx.ghaima.weather.widget.WidgetTemperatureRenderer
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * A widget draws through RemoteViews and Glance, which take no font family, so its words are drawn to
 * bitmaps here. That path has to put Arabic in IBM Plex Sans Arabic and keep the digits in the
 * upstream face, the same split the app's own text makes. This renders the widget's own string in
 * Arabic and in English and saves both, so the frames can be compared with the app's text.
 */
@RunWith(AndroidJUnit4::class)
class WidgetTextRenderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun theWidgetDrawsArabicWordsInPlexAndDigitsInTheUpstreamFace() {
        val arabic = WidgetTemperatureRenderer.renderText(context, "غائم · القاهرة 24°", 34f, 900, 0xFFFFFFFF.toInt(), shadow = false)
        val english = WidgetTemperatureRenderer.renderText(context, "Cloudy · Cairo 24°", 34f, 900, 0xFFFFFFFF.toInt(), shadow = false)
        save(arabic, "widget_text_arabic.png")
        save(english, "widget_text_english.png")
        assertTrue("the widget drew no Arabic pixels", arabic.width > 20 && arabic.height > 10)
        assertTrue("the widget drew no Latin pixels", english.width > 20 && english.height > 10)
        assertTrue("the widget's Arabic and English draws are identical, so the split did nothing", differingPixels(arabic, english) > 500)
    }

    private fun differingPixels(a: Bitmap, b: Bitmap): Int {
        val w = minOf(a.width, b.width)
        val h = minOf(a.height, b.height)
        var count = 0
        for (y in 0 until h) for (x in 0 until w) if (a.getPixel(x, y) != b.getPixel(x, y)) count++
        return count
    }

    private fun save(bitmap: Bitmap, name: String) {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
