package dev.bizenx.ghaima.ui.activities

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.bizenx.ghaima.ui.features.weather.WeatherShaderPreviewScreen
import dev.bizenx.ghaima.ui.theme.GhaimaTheme

/**
 * Debug-only launcher activity for inspecting the live AGSL RuntimeShaders
 * (`LiquidGlass`, `RainGlass`, `FrostGlass`, `StormVolumetric`) on a real phone or emulator:
 *
 *   adb shell am start -n dev.bizenx.ghaima/dev.bizenx.ghaima.ui.activities.WeatherShaderPreviewActivity
 */
class WeatherShaderPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            GhaimaTheme(darkTheme = true) {
                WeatherShaderPreviewScreen()
            }
        }
    }
}
