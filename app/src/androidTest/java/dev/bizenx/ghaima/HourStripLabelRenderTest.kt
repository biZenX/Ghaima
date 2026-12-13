/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Rect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextStyle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.bizenx.ghaima.ui.theme.GhaimaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale

/**
 * The Arabic strip label is checked where it actually goes wrong: the string the first column reads,
 * and whether the style the strip uses leaves the glyphs whole. A line box shorter than the face
 * clips the ascenders, which is what made the hour labels look like a second font on a lower
 * baseline.
 */
@RunWith(AndroidJUnit4::class)
class HourStripLabelRenderTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun arabicConfig() =
        Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("ar-EG")) }

    /**
     * The strip takes its now label from the same string the timeline and the widgets use, so the
     * Egyptian build says the Egyptian word and a generic Arabic build says the MSA one. Pinned
     * here because the strip once printed a bare clock time and nothing failed.
     */
    @Test
    fun theNowLabelIsTheAppsOwnWordForNow() {
        val egyptian = context.createConfigurationContext(arabicConfig())
        assertEquals("دلوقتي", egyptian.getString(R.string.timeline_now))
        val msa = context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("ar")) },
        )
        assertEquals("الآن", msa.getString(R.string.timeline_now))
        assertEquals("Now", context.getString(R.string.timeline_now))
    }

    @Test
    fun theArabicStripLabelIsNotClippedByItsLineBox() {
        val config = arabicConfig()
        rule.setContent {
            CompositionLocalProvider(LocalConfiguration provides config) {
                GhaimaTheme(dynamicColor = false) {
                    Box(Modifier.background(Color.Black)) {
                        Text(
                            text = "١٢م",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag(LABEL_TAG),
                        )
                    }
                }
            }
        }
        val bitmap = rule.onNodeWithTag(LABEL_TAG).captureToImage().asAndroidBitmap()
        write(bitmap, "hour_label_ar.png")
        val ink = inkBounds(bitmap)
        assertNotNull("the label drew nothing at all", ink)
        assertTrue(
            "the label's ink starts at the top edge (y=${ink!!.top} of ${bitmap.height}), so its line box clips the glyphs",
            ink.top >= 2,
        )
        assertTrue(
            "the label's ink runs past the bottom of its box (y=${ink.bottom} of ${bitmap.height})",
            ink.bottom <= bitmap.height - 2,
        )
        assertTrue("the label's ink is only ${ink.height()}px tall, so it was cut down", ink.height() >= bitmap.height / 3)
    }

    /** The style must still be the theme's, not a bare TextStyle: a bare one would pass the clip test. */
    @Test
    fun theStripLabelStyleKeepsTheThemeLineBox() {
        var lineHeight = 0f
        var size = 0f
        rule.setContent {
            CompositionLocalProvider(LocalConfiguration provides arabicConfig()) {
                GhaimaTheme(dynamicColor = false) {
                    val style: TextStyle = MaterialTheme.typography.labelLarge
                    lineHeight = style.lineHeight.value
                    size = style.fontSize.value
                }
            }
        }
        rule.waitForIdle()
        assertTrue("labelLarge has no line height", lineHeight > 0f)
        assertTrue(
            "labelLarge's line box is ${lineHeight}sp for a ${size}sp face; Plex Sans Arabic needs 1.5x",
            lineHeight >= size * 1.5f - 0.01f,
        )
    }

    private fun inkBounds(bitmap: Bitmap): Rect? {
        var left = bitmap.width
        var top = bitmap.height
        var right = -1
        var bottom = -1
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val luma = (pixel shr 16 and 0xFF) + (pixel shr 8 and 0xFF) + (pixel and 0xFF)
                if (luma > 120) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        return if (right < 0) null else Rect(left, top, right + 1, bottom + 1)
    }

    private fun write(bitmap: Bitmap, name: String) {
        File(context.filesDir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val LABEL_TAG = "hourLabelAr"
    }
}
