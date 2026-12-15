/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.bizenx.ghaima.ui.theme.AppFontFamily
import dev.bizenx.ghaima.ui.theme.GoogleSansFlex
import dev.bizenx.ghaima.ui.theme.PlexArabic
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/**
 * The approved faces have to be inside the APK and reaching the text, not requested by name and
 * silently replaced by the system face. Both are checked here: the font resources load, and the
 * same Arabic sentence rendered in the bundled family and in the platform default produces
 * different glyphs. A family that never reached the text renders identically to the fallback.
 */
@RunWith(AndroidJUnit4::class)
class ArabicFontRenderTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun bothApprovedFamiliesAreBundledInTheApk() {
        val arabic = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_arabic_regular)
        assertNotNull("IBM Plex Sans Arabic is not in the APK at res/font", arabic)
        val latin = ResourcesCompat.getFont(context, R.font.google_sans_flex)
        assertNotNull("Google Sans Flex is not in the APK at res/font", latin)

        // A loaded font measures text differently from the platform default; an identical width
        // would mean the resource never took effect.
        val sample = "غيمة اليوم صافي"
        val bundled = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = arabic; textSize = 48f }.measureText(sample)
        val fallback = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT; textSize = 48f }.measureText(sample)
        assertTrue(
            "the bundled Arabic face measures the same as the platform default ($bundled px), so it is not in use",
            abs(bundled - fallback) > 1f,
        )
    }

    @Test
    fun arabicTextUsesTheBundledFaceRatherThanTheSystemFallback() {
        var family by mutableStateOf(PlexArabic)
        rule.setContent {
            Box(Modifier.size(420.dp).background(Color.White)) {
                Text(
                    text = "غيمة · القاهرة · صافي 24°",
                    style = TextStyle(fontFamily = family, fontSize = 34.sp, color = Color.Black),
                    modifier = Modifier.testTag(SAMPLE_TAG),
                )
            }
        }
        rule.waitForIdle()
        val bundled = rule.onNodeWithTag(SAMPLE_TAG).captureToImage().asAndroidBitmap()
        save(bundled, "arabic_plex.png")

        rule.runOnIdle { family = FontFamily.Default }
        rule.waitForIdle()
        val fallback = rule.onNodeWithTag(SAMPLE_TAG).captureToImage().asAndroidBitmap()
        save(fallback, "arabic_fallback.png")

        val diff = differingPixels(bundled, fallback)
        assertTrue(
            "the bundled face and the platform fallback render the same pixels ($diff), so the Arabic " +
                "family is not reaching the text",
            diff > 500,
        )
    }

    @Test
    fun latinUsesGoogleSansFlex() {
        var family by mutableStateOf(GoogleSansFlex)
        rule.setContent {
            Box(Modifier.size(420.dp).background(Color.White)) {
                Text(
                    text = "Ghaima · Cairo · Clear 24°",
                    style = TextStyle(fontFamily = family, fontSize = 34.sp, color = Color.Black),
                    modifier = Modifier.testTag(SAMPLE_TAG),
                )
            }
        }
        rule.waitForIdle()
        val bundled = rule.onNodeWithTag(SAMPLE_TAG).captureToImage().asAndroidBitmap()
        save(bundled, "latin_google_sans.png")

        rule.runOnIdle { family = FontFamily.Default }
        rule.waitForIdle()
        val fallback = rule.onNodeWithTag(SAMPLE_TAG).captureToImage().asAndroidBitmap()
        save(fallback, "latin_fallback.png")

        val diff = differingPixels(bundled, fallback)
        assertTrue("Google Sans Flex renders the same pixels as the platform default ($diff)", diff > 500)
    }


    /**
     * The app's own Text, not a family handed to it in a test: the Arabic words in a mixed string
     * must come out in IBM Plex Sans Arabic, and must not come out as the device's Arabic face.
     * Three renders of the same string: through the app's Text, through a plain Material Text with
     * the single AppFontFamily (what the app used before the split), and through a plain Material
     * Text with the platform default.
     */
    @Test
    fun appTextSplitsArabicIntoPlexAndLeavesTheRestInTheUpstreamFace() {
        val sample = "غيمة · القاهرة · صافي 24°"
        val style = TextStyle(fontFamily = AppFontFamily, fontSize = 34.sp, color = Color.Black)
        var mode by mutableStateOf(0)
        rule.setContent {
            Box(Modifier.size(420.dp).background(Color.White)) {
                when (mode) {
                    0 -> dev.bizenx.ghaima.ui.theme.Text(
                        text = sample, style = style, modifier = Modifier.testTag(SAMPLE_TAG),
                    )
                    1 -> Text(
                        text = sample, style = style, modifier = Modifier.testTag(SAMPLE_TAG),
                    )
                    else -> Text(
                        text = sample,
                        style = style.copy(fontFamily = FontFamily.Default),
                        modifier = Modifier.testTag(SAMPLE_TAG),
                    )
                }
            }
        }
        rule.waitForIdle()
        val app = rule.onNodeWithTag(SAMPLE_TAG).captureToImage().asAndroidBitmap()
        save(app, "app_text_arabic.png")
        rule.runOnIdle { mode = 1 }
        rule.waitForIdle()
        val singleFamily = rule.onNodeWithTag(SAMPLE_TAG).captureToImage().asAndroidBitmap()
        save(singleFamily, "app_text_single_family.png")
        rule.runOnIdle { mode = 2 }
        rule.waitForIdle()
        val device = rule.onNodeWithTag(SAMPLE_TAG).captureToImage().asAndroidBitmap()
        save(device, "app_text_device_face.png")

        assertTrue(
            "the app's Text renders the same pixels as one un-split family, so the Arabic run is not being split",
            differingPixels(app, singleFamily) > 500,
        )
        assertTrue(
            "the app's Text renders the same pixels as the device's own Arabic face, so Plex is not reaching it",
            differingPixels(app, device) > 500,
        )
    }

    private fun differingPixels(a: android.graphics.Bitmap, b: android.graphics.Bitmap): Int {
        val w = minOf(a.width, b.width)
        val h = minOf(a.height, b.height)
        var count = 0
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (a.getPixel(x, y) != b.getPixel(x, y)) count++
            }
        }
        return count
    }

    private fun save(bitmap: android.graphics.Bitmap, name: String) {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        File(dir, name).outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val SAMPLE_TAG = "font_sample"
    }
}
