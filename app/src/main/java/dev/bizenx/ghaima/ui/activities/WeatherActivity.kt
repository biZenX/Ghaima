package dev.bizenx.ghaima.ui.activities

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import kotlinx.coroutines.runBlocking
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dev.bizenx.ghaima.BuildConfig
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.ui.features.onboarding.OnboardingScreen
import dev.bizenx.ghaima.ui.features.weather.WeatherScreen
import dev.bizenx.ghaima.ui.theme.GhaimaTheme
import dev.bizenx.ghaima.ui.theme.LocalizedContent
import dev.bizenx.ghaima.weather.WeatherRepository

class WeatherActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        // One clock for the whole launch, so a measurement can say how long each step took instead of
        // describing the app as fast or slow.
        dev.bizenx.ghaima.utils.Perf.mark("activity-create")
        val startedAt = SystemClock.uptimeMillis()
        // Hold the splash until the cached weather is ready so the UI doesn't pop from empty to full, with a cap so it can't hang.
        val settings = SettingsRepository(this)
        val onboarding = !settings.isOnboardingCompleted()
        splash.setKeepOnScreenCondition { !onboarding && !WeatherRepository.isLoaded && SystemClock.uptimeMillis() - startedAt < SPLASH_MAX_MS }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Debug-only: the capture asks the launcher to pin the widget through the API meant for it,
        // because the widget picker's drag cannot be driven from a shell.
        // Debug-only: the rain-loop study widget is a raw RemoteViews provider, pinned the same way.
        if (BuildConfig.DEBUG && intent?.getBooleanExtra("pin_rain", false) == true) {
            val rainManager = android.appwidget.AppWidgetManager.getInstance(this)
            if (rainManager.isRequestPinAppWidgetSupported) {
                rainManager.requestPinAppWidget(
                    android.content.ComponentName(this, dev.bizenx.ghaima.widget.probe.RainWidgetProvider::class.java),
                    null,
                    null,
                )
            }
        }
        // Debug-only: the widget probe from the study needs the same pin path, its own provider.
        if (BuildConfig.DEBUG && intent?.getBooleanExtra("pin_probe", false) == true) {
            val probeManager = android.appwidget.AppWidgetManager.getInstance(this)
            if (probeManager.isRequestPinAppWidgetSupported) {
                probeManager.requestPinAppWidget(
                    android.content.ComponentName(this, dev.bizenx.ghaima.widget.probe.ProbeWidgetProvider::class.java),
                    null,
                    null,
                )
            }
        }
        if (BuildConfig.DEBUG && intent?.getBooleanExtra("pin_widget", false) == true) {
            val manager = android.appwidget.AppWidgetManager.getInstance(this)
            if (manager.isRequestPinAppWidgetSupported) {
                manager.requestPinAppWidget(
                    android.content.ComponentName(this, dev.bizenx.ghaima.weather.widget.WeatherWidgetReceiver::class.java),
                    null,
                    null,
                )
            }
        }
        window.isNavigationBarContrastEnforced = false
        window.isStatusBarContrastEnforced = false
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        // Debug-only: let a capture run choose the card and icon packs without tapping Settings.
        if (BuildConfig.DEBUG) {
            // A capture run lands on a fresh install, so onboarding would be the only thing in the
            // frame. Any of these extras means a run wants the weather page itself.
            if (intent?.getBooleanExtra("skip_onboarding", false) == true ||
                intent?.getStringExtra("glass_style") != null ||
                intent?.getStringExtra("icon_style") != null
            ) {
                dev.bizenx.ghaima.data.repository.SettingsRepository(this)
                    .setOnboardingCompleted(true)
            }
            intent?.getStringExtra("glass_style")?.let { id ->
                runBlocking {
                    dev.bizenx.ghaima.ui.glass.GlassSettingsRepository(this@WeatherActivity)
                        .setCardStyle(dev.bizenx.ghaima.ui.glass.GlassCardStyle.fromId(id))
                }
            }
            intent?.getStringExtra("icon_style")?.let { id ->
                dev.bizenx.ghaima.data.repository.SettingsRepository(this@WeatherActivity)
                    .setWeatherIconStyle(dev.bizenx.ghaima.weather.WeatherIconStyle.fromId(id).id)
            }
        }
        if (BuildConfig.DEBUG && intent?.getBooleanExtra("glass_gallery", false) == true) {
            setContent {
                dev.bizenx.ghaima.ui.glass.GlassGalleryScreen()
            }
            return
        }
        setContent {
            LocalizedContent {
            var onboarded by remember { mutableStateOf(!onboarding) }
            Box(Modifier.fillMaxSize()) {
                if (onboarded) {
                    WeatherScreen(onOpenSettings = { startActivity(Intent(this@WeatherActivity, SettingsActivity::class.java)) })
                }
                AnimatedVisibility(
                    visible = !onboarded,
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut() + slideOutVertically { it },
                ) {
                    GhaimaTheme(darkTheme = true) {
                        OnboardingScreen(
                            onFinished = {
                                settings.setOnboardingCompleted(true)
                                onboarded = true
                            },
                        )
                    }
                }
            }
            }
        }
    }
}

private const val SPLASH_MAX_MS = 1200L
