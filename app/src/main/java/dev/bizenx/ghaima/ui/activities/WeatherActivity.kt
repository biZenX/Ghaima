package dev.bizenx.ghaima.ui.activities

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dev.bizenx.ghaima.BuildConfig
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.ui.components.dialogs.AppUpdateSheet
import dev.bizenx.ghaima.ui.features.onboarding.OnboardingScreen
import dev.bizenx.ghaima.ui.features.weather.WeatherScreen
import dev.bizenx.ghaima.ui.theme.GhaimaTheme
import dev.bizenx.ghaima.ui.theme.LocalizedContent
import dev.bizenx.ghaima.update.AppUpdater
import dev.bizenx.ghaima.update.UpdateState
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
        window.isNavigationBarContrastEnforced = false
        window.isStatusBarContrastEnforced = false
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        AppUpdater.cleanupOldApks(this)
        setContent {
            LocalizedContent {
            var onboarded by remember { mutableStateOf(!onboarding) }
            val updateState by AppUpdater.state.collectAsState()
            var showUpdateSheet by remember { mutableStateOf(false) }

            LaunchedEffect(onboarded) {
                if (onboarded && !BuildConfig.PLAY_BUILD) {
                    val result = AppUpdater.checkForUpdate(this@WeatherActivity, manual = false)
                    if (result is UpdateState.Available) {
                        showUpdateSheet = true
                    }
                }
            }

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
                if (showUpdateSheet && (
                        updateState is UpdateState.Available ||
                            updateState is UpdateState.Downloading ||
                            updateState is UpdateState.ReadyToInstall ||
                            (updateState is UpdateState.Error && (updateState as UpdateState.Error).release != null)
                        )
                ) {
                    AppUpdateSheet(
                        state = updateState,
                        autoPrompted = true,
                        onDismiss = { showUpdateSheet = false },
                    )
                }
            }
            }
        }
    }
}

private const val SPLASH_MAX_MS = 1200L
