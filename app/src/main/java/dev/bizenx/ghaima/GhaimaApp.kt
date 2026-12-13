package dev.bizenx.ghaima

import dev.bizenx.ghaima.weather.notify.WeatherNotifications
import android.app.Application
import android.content.Context
import dev.bizenx.ghaima.utils.CompatibilityMode
import dev.bizenx.ghaima.utils.HapticUtil
import dev.bizenx.ghaima.weather.WeatherRepository
import dev.bizenx.ghaima.weather.location.PlaceNames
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

    override fun onCreate() {
        super.onCreate()
        context = applicationContext
        // Place names are resolved from the platform geocoder and remembered per coordinate, so
        // the screen can name the place on the first frame after a cold start.
        PlaceNames.attach(this)
        HapticUtil.initialize(this)
        CompatibilityMode.initialize(this)
        // Warm the cached snapshot and set up background work off the main thread so the first frames aren't competing with it.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            WeatherRepository.ensureLoaded(applicationContext)
            WeatherWidgetUpdater.refreshPreview(applicationContext)
            WeatherScheduler.schedule(applicationContext, WeatherRepository.config(applicationContext).refreshIntervalMinutes)
            WeatherNotifications.scheduleSummary(applicationContext)
        }
    }
}
