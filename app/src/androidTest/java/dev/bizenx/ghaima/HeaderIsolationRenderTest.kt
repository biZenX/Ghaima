package dev.bizenx.ghaima

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.bizenx.ghaima.ui.features.weather.Header
import dev.bizenx.ghaima.ui.features.weather.WeatherPalette
import dev.bizenx.ghaima.ui.features.weather.headerIsolationRamp
import dev.bizenx.ghaima.ui.modifiers.headerIsolation
import dev.bizenx.ghaima.weather.TemperatureUnit
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Renders the real header over real content that has scrolled under it, at a partial collapse, so the
 * isolation layer can be checked on a device instead of reasoned about. The screenshot lands in the
 * app's external files dir; CI pulls it out.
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
    fun collapsedHeaderIsolatesWhatScrollsUnderIt() {
        val palette = WeatherPalette.Neutral
        rule.setContent {
            var band by remember { mutableFloatStateOf(0f) }
            val density = LocalDensity.current
            val feather = with(density) { 56.dp.toPx() }
            val ramp = headerIsolationRamp(0.35f)
            MaterialTheme(
                colorScheme =
                    darkColorScheme(
                        primary = palette.accent,
                        onPrimary = Color.Black,
                        surface = palette.base,
                        onSurface = palette.onBase,
                    ),
            ) {
                Box(Modifier.fillMaxSize().background(palette.base).testTag("root")) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .headerIsolation(
                                bandPx = band,
                                featherPx = feather,
                                ramp = ramp,
                                scrimColor = palette.base,
                            ),
                    ) {
                        // Stands in for the cards that scroll under the header: same shapes, same words.
                        Column(
                            Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp)
                                .padding(top = with(density) { (band * 0.35f).toDp() }),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            FakeCard("Moon", "16%", "Full moon in 11 days", palette)
                            FakeCard("Humidity", "42%", "Dew point 4°", palette)
                            FakeCard("Wind", "6 km/h", "From the north", palette)
                            FakeCard("Sunrise", "6:41", "Sunset 17:02", palette)
                        }
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .onSizeChanged { band = it.height.toFloat() },
                        horizontalAlignment = Alignment.CenterHorizontally,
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
        }
        rule.waitForIdle()
        val bitmap = rule.onNodeWithTag("root").captureToImage().asAndroidBitmap()
        // The internal files dir, not the external one: scoped storage blocks an adb pull of
        // /sdcard/Android/data, but run-as can read this one out of a debug build.
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        File(dir, "header_isolation_collapsed.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @androidx.compose.runtime.Composable
    private fun FakeCard(
        label: String,
        value: String,
        detail: String,
        palette: WeatherPalette,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.card)
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(label, color = palette.onBaseMuted, fontSize = 14.sp)
            Text(value, color = palette.onBase, fontSize = 34.sp, textAlign = TextAlign.Start)
            Text(detail, color = palette.onBaseMuted, fontSize = 15.sp)
        }
    }
}
