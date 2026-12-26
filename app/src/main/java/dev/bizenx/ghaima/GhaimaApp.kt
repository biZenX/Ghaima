package dev.bizenx.ghaima

import dev.bizenx.ghaima.weather.notify.WeatherNotifications
import android.app.Application
import android.content.Context
import dev.bizenx.ghaima.utils.AppIconManager
import dev.bizenx.ghaima.utils.CompatibilityMode
import dev.bizenx.ghaima.utils.HapticUtil
import dev.bizenx.ghaima.weather.WeatherRepository
import dev.bizenx.ghaima.weather.location.PlaceNames
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.weather.widget.WeatherWidgetUpdater
import dev.bizenx.ghaima.weather.work.WeatherScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GhaimaApp : Application() {
    companion object {
        lateinit var context: Context
            private set
    }

    // The language is applied to the base context, so notifications, widgets and every screen read
    // their strings in the chosen language, and the very first frame is already in it.
    override fun attachBaseContext(base: Context) {
        AppLanguage.load(base)
        val locale = AppLanguage.locale(AppLanguage.state.value)
        val configuration =
            android.content.res.Configuration(base.resources.configuration).apply {
                setLocale(locale)
                setLayoutDirection(locale)
            }
        super.attachBaseContext(base.createConfigurationContext(configuration))
    }

    override fun onCreate() {
        super.onCreate()
        context = applicationContext
        // Place names are resolved from the platform geocoder and remembered per coordinate, so
        // the screen can name the place on the first frame after a cold start.
        PlaceNames.attach(this)
        // The language is read before the first frame, so an Arabic-first install never shows English.
        AppLanguage.load(this)
        // And the system is told the same thing, so the launcher draws the widget's own label and
        // description in the app's language instead of the phone's.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { AppLanguage.syncSystemLocale(this@GhaimaApp) }
        HapticUtil.initialize(this)
        CompatibilityMode.initialize(this)
        AppIconManager.attach(this)
        // Warm the cached snapshot and set up background work off the main thread so the first frames aren't competing with it.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            WeatherRepository.ensureLoaded(applicationContext)
            WeatherWidgetUpdater.refreshPreview(applicationContext)
            WeatherScheduler.schedule(applicationContext, WeatherRepository.config(applicationContext).refreshIntervalMinutes)
            WeatherNotifications.scheduleSummary(applicationContext)
            WeatherNotifications.scheduleEveningSummary(applicationContext)
        }
    }
}
