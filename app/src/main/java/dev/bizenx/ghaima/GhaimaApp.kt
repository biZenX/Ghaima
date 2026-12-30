package dev.bizenx.ghaima

import dev.bizenx.ghaima.weather.notify.QuietTime
import dev.bizenx.ghaima.weather.notify.WeatherNotifications
import android.app.Application
import android.content.Context
import android.content.res.Configuration
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.supporter.Supporter
import dev.bizenx.ghaima.ui.theme.SystemFontState
import dev.bizenx.ghaima.utils.AppIconManager
import dev.bizenx.ghaima.utils.CompatibilityMode
import dev.bizenx.ghaima.utils.HapticUtil
import dev.bizenx.ghaima.weather.WeatherRepository
import dev.bizenx.ghaima.weather.share.WeatherSharing
import dev.bizenx.ghaima.weather.widget.WeatherWidgetUpdater
import dev.bizenx.ghaima.weather.widget.WidgetRedraw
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

    // Other apps can reach the content provider before onCreate runs.
    override fun attachBaseContext(base: Context) {
        AppLanguage.load(base)
        val locale = AppLanguage.locale(AppLanguage.state.value)
        val config = android.content.res.Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        super.attachBaseContext(base.createConfigurationContext(config))
        context = this
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        WidgetRedraw.onConfigurationChanged(this, newConfig)
    }

    override fun onCreate() {
        super.onCreate()
        AppLanguage.load(this)
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { AppLanguage.syncSystemLocale(this@GhaimaApp) }
        SettingsRepository.keepOldDefaults(this)
        SettingsRepository.moveApiKeys(this)
        HapticUtil.initialize(this)
        CompatibilityMode.initialize(this)
        SystemFontState.initialize(this)
        Supporter.initialize(this)
        AppIconManager.attach(this)
        // Warm the cached snapshot and set up background work off the main thread so the first frames aren't competing with it.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            WeatherRepository.ensureLoaded(applicationContext)
            WeatherWidgetUpdater.refreshPreview(applicationContext)
            WeatherScheduler.schedule(applicationContext, WeatherRepository.config(applicationContext).refreshIntervalMinutes)
            WeatherNotifications.scheduleSummaries(applicationContext)
            WidgetRedraw.start(applicationContext)
            QuietTime.watch(applicationContext)
            WeatherSharing.watch(applicationContext)
        }
    }
}
