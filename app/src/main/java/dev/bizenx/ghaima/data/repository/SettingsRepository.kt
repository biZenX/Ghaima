package dev.bizenx.ghaima.data.repository

import android.content.Context
import android.content.SharedPreferences
import dev.bizenx.ghaima.ui.features.weather.MainSection
import dev.bizenx.ghaima.utils.CompatibilityFeature
import dev.bizenx.ghaima.utils.CompatibilityMode
import dev.bizenx.ghaima.utils.DeviceUtils
import dev.bizenx.ghaima.weather.WeatherIconStyle
import dev.bizenx.ghaima.weather.ai.AiProviders
import dev.bizenx.ghaima.weather.aqi.AqiProviders
import dev.bizenx.ghaima.weather.radar.RadarProviders
import dev.bizenx.ghaima.weather.effects.WeatherSimulation
import dev.bizenx.ghaima.weather.widget.WeatherWidgetUpdater
import dev.bizenx.ghaima.weather.effects.WeatherSimulationPreset

class SettingsRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secretPrefs: SharedPreferences =
        context.getSharedPreferences(SECRETS_PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        const val PREFS_NAME = "ghaima_prefs"

        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        const val KEY_DEVELOPER_MODE_ENABLED = "developer_mode_enabled"

        const val KEY_WEATHER_PROVIDER = "weather_provider"
        const val KEY_WEATHER_API_KEY = "weather_api_key"
        const val KEY_WEATHER_OPENMETEO_MODEL = "weather_openmeteo_model"
        const val KEY_WEATHER_LOCATION_MODE = "weather_location_mode"
        const val KEY_WEATHER_MANUAL_LOCATION = "weather_manual_location"
        const val KEY_WEATHER_SAVED_PLACES = "weather_saved_places"
        const val KEY_WEATHER_RECENT_PLACES = "weather_recent_places"
        const val KEY_WEATHER_UNITS = "weather_units"
        const val KEY_WEATHER_WIND_UNIT = "weather_wind_unit"
        const val KEY_WEATHER_PRESSURE_UNIT = "weather_pressure_unit"
        const val KEY_WEATHER_DISTANCE_UNIT = "weather_distance_unit"
        const val KEY_WEATHER_PRECIPITATION_UNIT = "weather_precipitation_unit"
        const val KEY_WEATHER_ICON_STYLE = "weather_icon_style"
        const val KEY_TEMPERATURE_DECIMALS = "temperature_decimals"
        const val KEY_COMPATIBILITY_MODE = "compatibility_mode"
        const val KEY_AMBIENT_FORECAST = "ambient_show_forecast"
        const val KEY_AMBIENT_TIMELINE = "ambient_timeline_mode"
        const val KEY_SCREENSAVER_AUTO_ANIMATE = "screensaver_auto_animate"
        const val KEY_WEATHER_REFRESH_MINUTES = "weather_refresh_minutes"
        const val KEY_WEATHER_EFFECTS = "weather_effects"
        const val KEY_WEATHER_HAPTICS = "weather_haptics"
        const val KEY_LOCATION_SCENE = "location_scene"
        const val KEY_AI_PROVIDER = "ai_provider"
        const val KEY_AI_API_KEY = "ai_api_key"
        const val KEY_AI_MODEL = "ai_model"
        const val KEY_AI_BASE_URL = "ai_base_url"
        const val KEY_UNSPLASH_API_KEY = "unsplash_api_key"
        const val KEY_AQI_PROVIDER = "aqi_provider"
        const val KEY_RADAR_PROVIDER = "radar_provider"
        const val KEY_MORNING_SUMMARY = "morning_summary"
        const val KEY_MORNING_SUMMARY_HOUR = "morning_summary_hour"
        const val KEY_RAIN_ALERT = "rain_alert"
        const val KEY_HEATWAVE_ALERT = "heatwave_alert"
        const val KEY_DUST_ALERT = "dust_alert"
        const val KEY_SKY_ALERT = "sky_alert"
        const val KEY_WALLPAPER_SMOOTH = "wallpaper_smooth"
        const val KEY_WALLPAPER_EFFECTS = "wallpaper_effects"
        const val KEY_LAST_RAIN_ALERT = "last_rain_alert"
        const val KEY_LAST_HEATWAVE_ALERT = "last_heatwave_alert"
        const val KEY_LAST_DUST_ALERT = "last_dust_alert"
        const val KEY_DEBUG_SIMULATED_WEATHER = "debug_simulated_weather"
        const val KEY_DEBUG_SIMULATED_ALERT = "debug_simulated_alert"
        const val KEY_DEBUG_SIMULATED_TIME = "debug_simulated_time"
        const val KEY_DEBUG_SIMULATED_SCENE = "debug_simulated_scene"
        const val KEY_DEBUG_SIMULATED_TEMP = "debug_simulated_temp"
        const val KEY_APP_ICON_MODE = "app_icon_mode"
        const val KEY_LAST_UPDATE_CHECK_MS = "last_update_check_ms"
        const val KEY_SKIPPED_UPDATE_VERSION = "skipped_update_version"
        const val KEY_UPDATE_DISMISSED_AT_MS = "update_dismissed_at_ms"

        // Display & Theme v2.0
        const val KEY_THEME_MODE = "theme_mode" // "dark", "light", "system"
        const val KEY_SOLID_CARDS = "solid_cards"
        const val KEY_DYNAMIC_WALLPAPER_ACCENT = "dynamic_wallpaper_accent"
        const val KEY_USE_SYSTEM_FONT = "use_system_font"
        const val KEY_MAIN_SECTION_ORDER = "main_section_order"
        const val KEY_AI_INLINE_CARD = "ai_inline_card"

        // Evening Summary & Custom Condition Alerts
        const val KEY_EVENING_SUMMARY = "evening_summary"
        const val KEY_EVENING_SUMMARY_HOUR = "evening_summary_hour"
        const val KEY_CUSTOM_ALERT_HIGH_TEMP = "custom_alert_high_temp"
        const val KEY_CUSTOM_ALERT_LOW_TEMP = "custom_alert_low_temp"
        const val KEY_CUSTOM_ALERT_WIND_KPH = "custom_alert_wind_kph"
        const val KEY_CUSTOM_ALERT_UV = "custom_alert_uv"
        const val KEY_LAST_CUSTOM_ALERT = "last_custom_alert"

        // Integrations & Dev Tools
        const val KEY_GADGETBRIDGE_ENABLED = "gadgetbridge_weather_enabled"
        const val KEY_DEBUG_FREEZE_APIS = "debug_freeze_apis"
        const val KEY_DEBUG_DEMO_MODE = "debug_demo_mode"

        // Toolbar Navigation, Shaped Details & Search Engine (v2.0)
        const val KEY_IMMERSIVE_NAV = "immersive_nav"
        const val KEY_TAB_ORDER = "toolbar_tab_order"
        const val KEY_SHAPED_DETAILS = "shaped_details"
        const val KEY_SEARCH_ENGINE = "search_engine"
        const val KEY_SHAKE_TO_REFRESH = "shake_to_refresh"

        const val SECRETS_PREFS_NAME = "ghaima_secrets"

        const val WEATHER_UNITS_SYSTEM = "system"
        const val WEATHER_UNITS_SCIENTIFIC = "scientific"
        const val WEATHER_UNITS_CELSIUS = "celsius"
        const val WEATHER_UNITS_FAHRENHEIT = "fahrenheit"

        fun weatherApiKeyName(providerId: String) = "${KEY_WEATHER_API_KEY}_$providerId"
    }

    fun getBoolean(key: String, default: Boolean = false): Boolean = prefs.getBoolean(key, default)

    fun getString(key: String, default: String? = null): String? = prefs.getString(key, default)

    fun getInt(key: String, default: Int = 0): Int = prefs.getInt(key, default)

    fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
        refreshWidgetsIfSimulation(key)
    }

    fun putString(key: String, value: String?) {
        prefs.edit().putString(key, value).apply()
        refreshWidgetsIfSimulation(key)
    }

    private fun refreshWidgetsIfSimulation(key: String) {
        if (key.startsWith("debug_") || key == KEY_DEVELOPER_MODE_ENABLED) WeatherWidgetUpdater.updateAll(appContext)
    }

    fun putInt(key: String, value: Int) = prefs.edit().putInt(key, value).apply()

    fun isOnboardingCompleted(): Boolean = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)

    fun setOnboardingCompleted(completed: Boolean) = putBoolean(KEY_ONBOARDING_COMPLETED, completed)

    fun isDeveloperModeEnabled(): Boolean = getBoolean(KEY_DEVELOPER_MODE_ENABLED, false)
    fun setDeveloperModeEnabled(enabled: Boolean) = putBoolean(KEY_DEVELOPER_MODE_ENABLED, enabled)



    fun registerChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    fun isWeatherEffectsEnabled(): Boolean = getBoolean(KEY_WEATHER_EFFECTS, true)
    fun setWeatherEffectsEnabled(enabled: Boolean) = putBoolean(KEY_WEATHER_EFFECTS, enabled)

    fun isLocationSceneEnabled(): Boolean = getBoolean(KEY_LOCATION_SCENE, false)
    fun setLocationSceneEnabled(enabled: Boolean) = putBoolean(KEY_LOCATION_SCENE, enabled)

    fun isWeatherHapticsEnabled(): Boolean = getBoolean(KEY_WEATHER_HAPTICS, true)
    fun setWeatherHapticsEnabled(enabled: Boolean) = putBoolean(KEY_WEATHER_HAPTICS, enabled)

    fun getWeatherProvider(): String? = getString(KEY_WEATHER_PROVIDER, null)
    fun setWeatherProvider(id: String) = putString(KEY_WEATHER_PROVIDER, id)

    fun isWeatherExperimentalEnabled(): Boolean = isDeveloperModeEnabled()

    fun getSimulatedWeather(): WeatherSimulationPreset? =
        if (isWeatherExperimentalEnabled()) {
            WeatherSimulation.find(getString(KEY_DEBUG_SIMULATED_WEATHER, WeatherSimulation.OFF))
        } else {
            null
        }

    fun getSimulatedAlertId(): String? =
        if (isWeatherExperimentalEnabled()) getString(KEY_DEBUG_SIMULATED_ALERT, WeatherSimulation.OFF)?.takeIf { it != WeatherSimulation.OFF } else null

    fun getSimulatedTimeOfDay(): String? =
        if (isWeatherExperimentalEnabled()) getString(KEY_DEBUG_SIMULATED_TIME, "auto")?.takeIf { it != "auto" } else null

    fun getSimulatedScene(): String? =
        if (isWeatherExperimentalEnabled()) getString(KEY_DEBUG_SIMULATED_SCENE, "auto")?.takeIf { it != "auto" } else null

    fun getSimulatedTempC(): Double? =
        if (isWeatherExperimentalEnabled()) getString(KEY_DEBUG_SIMULATED_TEMP, "auto")?.toDoubleOrNull() else null

    fun getWeatherOpenMeteoModel(): String? = getString(KEY_WEATHER_OPENMETEO_MODEL, null)?.takeIf { it.isNotBlank() }
    fun setWeatherOpenMeteoModel(model: String?) = putString(KEY_WEATHER_OPENMETEO_MODEL, model.orEmpty())

    fun getWeatherApiKey(providerId: String): String? {
        val key = weatherApiKeyName(providerId)
        return (secretPrefs.getString(key, null) ?: getString(key, null))?.takeIf { it.isNotBlank() }
    }

    fun setWeatherApiKey(providerId: String, key: String?) {
        val name = weatherApiKeyName(providerId)
        val clean = key?.trim().orEmpty()
        secretPrefs.edit().putString(name, clean).apply()
        if (prefs.contains(name)) prefs.edit().remove(name).apply()
    }

    fun getUnsplashApiKey(): String? =
        (secretPrefs.getString(KEY_UNSPLASH_API_KEY, null) ?: getString(KEY_UNSPLASH_API_KEY, null))?.takeIf { it.isNotBlank() }

    fun setUnsplashApiKey(key: String?) {
        val clean = key?.trim().orEmpty()
        secretPrefs.edit().putString(KEY_UNSPLASH_API_KEY, clean).apply()
        if (prefs.contains(KEY_UNSPLASH_API_KEY)) prefs.edit().remove(KEY_UNSPLASH_API_KEY).apply()
    }

    fun getWeatherLocationMode(): String = getString(KEY_WEATHER_LOCATION_MODE, "device") ?: "device"
    fun setWeatherLocationMode(mode: String) = putString(KEY_WEATHER_LOCATION_MODE, mode)

    // Stored as "lat|lon|name".
    fun getWeatherManualLocation(): Triple<Double, Double, String>? {
        val parts = getString(KEY_WEATHER_MANUAL_LOCATION, null)?.split("|", limit = 3) ?: return null
        if (parts.size != 3) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lon = parts[1].toDoubleOrNull() ?: return null
        return Triple(lat, lon, parts[2])
    }

    fun setWeatherManualLocation(latitude: Double, longitude: Double, name: String) =
        putString(KEY_WEATHER_MANUAL_LOCATION, "$latitude|$longitude|${name.replace("|", " ")}")

    /**
     * The country the phone is actually in, which is what decides metric or imperial for the
     * "system" unit option. The SIM comes first, then the network, and the device region only when
     * neither is available: an Egyptian SIM on a phone set to English (US) must not read Fahrenheit.
     */
    @Suppress("DEPRECATION", "MissingPermission")
    fun deviceCountryIso(): String {
        val telephony = appContext.getSystemService(Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
        val sim = runCatching { telephony?.simCountryIso }.getOrNull().orEmpty().uppercase(java.util.Locale.ROOT)
        val network = runCatching { telephony?.networkCountryIso }.getOrNull().orEmpty().uppercase(java.util.Locale.ROOT)
        val region = appContext.resources.configuration.locales[0]?.country.orEmpty().uppercase(java.util.Locale.ROOT)
        // Which of the three answered, so a capture of the units can say why rather than leave it to
        // inference. The screenshot harness reads this line.
        val resolved = when {
            sim.length == 2 -> sim
            network.length == 2 -> network
            else -> region
        }
        return resolved
    }

    fun getWeatherUnits(): String = getString(KEY_WEATHER_UNITS, WEATHER_UNITS_SCIENTIFIC) ?: WEATHER_UNITS_SCIENTIFIC

    /** How many decimal places a temperature shows: 0, 1 or 2. */
    fun getTemperatureDecimals(): Int = getInt(KEY_TEMPERATURE_DECIMALS, 0).coerceIn(0, 2)

    fun setTemperatureDecimals(places: Int) {
        putInt(KEY_TEMPERATURE_DECIMALS, places.coerceIn(0, 2))
        WeatherWidgetUpdater.updateAll(appContext)
    }
    fun setWeatherUnits(units: String) {
        putString(KEY_WEATHER_UNITS, units)
        WeatherWidgetUpdater.updateAll(appContext)
    }

    fun getWindUnit(): String = getString(KEY_WEATHER_WIND_UNIT, WEATHER_UNITS_SCIENTIFIC) ?: WEATHER_UNITS_SCIENTIFIC
    fun setWindUnit(unit: String) = putString(KEY_WEATHER_WIND_UNIT, unit)

    fun getPressureUnit(): String = getString(KEY_WEATHER_PRESSURE_UNIT, WEATHER_UNITS_SCIENTIFIC) ?: WEATHER_UNITS_SCIENTIFIC
    fun setPressureUnit(unit: String) = putString(KEY_WEATHER_PRESSURE_UNIT, unit)

    fun getDistanceUnit(): String = getString(KEY_WEATHER_DISTANCE_UNIT, WEATHER_UNITS_SCIENTIFIC) ?: WEATHER_UNITS_SCIENTIFIC
    fun setDistanceUnit(unit: String) = putString(KEY_WEATHER_DISTANCE_UNIT, unit)

    fun getPrecipitationUnit(): String = getString(KEY_WEATHER_PRECIPITATION_UNIT, WEATHER_UNITS_SCIENTIFIC) ?: WEATHER_UNITS_SCIENTIFIC
    fun setPrecipitationUnit(unit: String) = putString(KEY_WEATHER_PRECIPITATION_UNIT, unit)

    fun getWeatherIconStyle(): String = getString(KEY_WEATHER_ICON_STYLE, null) ?: WeatherIconStyle.Default.id
    fun setWeatherIconStyle(id: String) {
        putString(KEY_WEATHER_ICON_STYLE, id)
        WeatherWidgetUpdater.updateAll(appContext)
        WeatherWidgetUpdater.refreshPreview(appContext)
    }

    fun isAmbientForecastEnabled(): Boolean = getBoolean(KEY_AMBIENT_FORECAST, true)

    fun isAmbientTimelineEnabled(): Boolean = getBoolean(KEY_AMBIENT_TIMELINE, false)

    fun setAmbientTimelineEnabled(enabled: Boolean) = putBoolean(KEY_AMBIENT_TIMELINE, enabled)

    fun isScreensaverAutoAnimateEnabled(): Boolean = getBoolean(KEY_SCREENSAVER_AUTO_ANIMATE, false)

    fun setScreensaverAutoAnimateEnabled(enabled: Boolean) = putBoolean(KEY_SCREENSAVER_AUTO_ANIMATE, enabled)

    fun setAmbientForecastEnabled(enabled: Boolean) = putBoolean(KEY_AMBIENT_FORECAST, enabled)

    /**
     * Only the user's own choice is stored. The low-end guess used to be written into the same key,
     * which meant one reading of the device could pin the app into compatibility mode for good,
     * with the glass switched off and no way back except clearing the app's data.
     */
    fun isCompatibilityMode(): Boolean {
        if (prefs.contains(KEY_COMPATIBILITY_MODE)) return getBoolean(KEY_COMPATIBILITY_MODE, false)
        return DeviceUtils.isLowEndDevice(appContext)
    }

    fun isCompatibilityFeatureEnabled(feature: CompatibilityFeature): Boolean = getBoolean(feature.key, true)

    fun setCompatibilityFeatureEnabled(feature: CompatibilityFeature, enabled: Boolean) {
        putBoolean(feature.key, enabled)
        CompatibilityMode.setFeature(feature, enabled)
    }

    fun setCompatibilityMode(enabled: Boolean) {
        putBoolean(KEY_COMPATIBILITY_MODE, enabled)
        CompatibilityMode.enabled.value = enabled
    }

    fun getWeatherRefreshMinutes(): Int = getInt(KEY_WEATHER_REFRESH_MINUTES, 60)
    fun setWeatherRefreshMinutes(minutes: Int) = putInt(KEY_WEATHER_REFRESH_MINUTES, minutes)

    fun aiApiKeyName(providerId: String) = "${KEY_AI_API_KEY}_$providerId"

    fun getAiProvider(): String = getString(KEY_AI_PROVIDER, AiProviders.OFF_ID) ?: AiProviders.OFF_ID
    fun setAiProvider(id: String) = putString(KEY_AI_PROVIDER, id)

    fun isAiAdviceAvailable(): Boolean {
        val provider = AiProviders.byId(getAiProvider())
        return !provider.isOff && (!provider.requiresApiKey || getAiApiKey(provider.id) != null)
    }

    fun getAiApiKey(providerId: String): String? {
        val key = aiApiKeyName(providerId)
        return (secretPrefs.getString(key, null) ?: getString(key, null))?.takeIf { it.isNotBlank() }
    }

    fun setAiApiKey(providerId: String, key: String?) {
        val name = aiApiKeyName(providerId)
        val clean = key?.trim().orEmpty()
        secretPrefs.edit().putString(name, clean).apply()
        if (prefs.contains(name)) prefs.edit().remove(name).apply()
    }

    fun getAiModel(providerId: String): String? =
        getString("${KEY_AI_MODEL}_$providerId", null)?.takeIf { it.isNotBlank() }

    fun setAiModel(providerId: String, model: String?) = putString("${KEY_AI_MODEL}_$providerId", model?.trim().orEmpty())

    fun getAiBaseUrl(providerId: String): String? =
        getString("${KEY_AI_BASE_URL}_$providerId", null)?.takeIf { it.isNotBlank() }

    fun setAiBaseUrl(providerId: String, url: String?) = putString("${KEY_AI_BASE_URL}_$providerId", url?.trim().orEmpty())

    fun getAqiProvider(): String = getString(KEY_AQI_PROVIDER, AqiProviders.OPEN_METEO_ID) ?: AqiProviders.OPEN_METEO_ID
    fun setAqiProvider(id: String) = putString(KEY_AQI_PROVIDER, id)

    fun isMainSectionVisible(section: MainSection): Boolean = getBoolean(section.key, true)
    fun setMainSectionVisible(section: MainSection, visible: Boolean) = putBoolean(section.key, visible)

    fun isMorningSummaryEnabled(): Boolean = getBoolean(KEY_MORNING_SUMMARY, false)
    fun setMorningSummaryEnabled(enabled: Boolean) = putBoolean(KEY_MORNING_SUMMARY, enabled)
    fun getMorningSummaryHour(): Int = getInt(KEY_MORNING_SUMMARY_HOUR, 7)
    fun setMorningSummaryHour(hour: Int) = putInt(KEY_MORNING_SUMMARY_HOUR, hour)
    fun isRainAlertEnabled(): Boolean = getBoolean(KEY_RAIN_ALERT, false)
    fun setRainAlertEnabled(enabled: Boolean) = putBoolean(KEY_RAIN_ALERT, enabled)
    fun isHeatwaveAlertEnabled(): Boolean = getBoolean(KEY_HEATWAVE_ALERT, false)
    fun setHeatwaveAlertEnabled(enabled: Boolean) = putBoolean(KEY_HEATWAVE_ALERT, enabled)
    fun isDustAlertEnabled(): Boolean = getBoolean(KEY_DUST_ALERT, false)
    fun setDustAlertEnabled(enabled: Boolean) = putBoolean(KEY_DUST_ALERT, enabled)
    fun isWallpaperEffectsEnabled(): Boolean = getBoolean(KEY_WALLPAPER_EFFECTS, true)
    fun setWallpaperEffectsEnabled(enabled: Boolean) = putBoolean(KEY_WALLPAPER_EFFECTS, enabled)

    fun isWallpaperSmoothEnabled(): Boolean = getBoolean(KEY_WALLPAPER_SMOOTH, false)
    fun setWallpaperSmoothEnabled(enabled: Boolean) = putBoolean(KEY_WALLPAPER_SMOOTH, enabled)

    fun isSkyAlertEnabled(): Boolean = getBoolean(KEY_SKY_ALERT, false)
    fun setSkyAlertEnabled(enabled: Boolean) = putBoolean(KEY_SKY_ALERT, enabled)

    fun getLastRainAlertMillis(): Long = prefs.getLong(KEY_LAST_RAIN_ALERT, 0L)
    fun setLastRainAlertMillis(millis: Long) = prefs.edit().putLong(KEY_LAST_RAIN_ALERT, millis).apply()
    fun getLastHeatwaveAlertMillis(): Long = prefs.getLong(KEY_LAST_HEATWAVE_ALERT, 0L)
    fun setLastHeatwaveAlertMillis(millis: Long) = prefs.edit().putLong(KEY_LAST_HEATWAVE_ALERT, millis).apply()
    fun getLastDustAlertMillis(): Long = prefs.getLong(KEY_LAST_DUST_ALERT, 0L)
    fun setLastDustAlertMillis(millis: Long) = prefs.edit().putLong(KEY_LAST_DUST_ALERT, millis).apply()

    fun getRadarProvider(): String = getString(KEY_RADAR_PROVIDER, RadarProviders.OFF_ID) ?: RadarProviders.OFF_ID
    fun setRadarProvider(id: String) = putString(KEY_RADAR_PROVIDER, id)

    fun getAppIconMode(): String = getString(KEY_APP_ICON_MODE, "default") ?: "default"
    fun setAppIconMode(mode: String) = putString(KEY_APP_ICON_MODE, mode)

    fun getLastUpdateCheckMs(): Long = prefs.getLong(KEY_LAST_UPDATE_CHECK_MS, 0L)
    fun setLastUpdateCheckMs(millis: Long) = prefs.edit().putLong(KEY_LAST_UPDATE_CHECK_MS, millis).apply()

    fun getSkippedUpdateVersion(): String? = getString(KEY_SKIPPED_UPDATE_VERSION, null)?.takeIf { it.isNotBlank() }
    fun setSkippedUpdateVersion(version: String?) = putString(KEY_SKIPPED_UPDATE_VERSION, version.orEmpty())

    fun getUpdateDismissedAtMs(): Long = prefs.getLong(KEY_UPDATE_DISMISSED_AT_MS, 0L)
    fun setUpdateDismissedAtMs(millis: Long) = prefs.edit().putLong(KEY_UPDATE_DISMISSED_AT_MS, millis).apply()

    // Display & Theme v2.0
    fun getThemeMode(): String = getString(KEY_THEME_MODE, "dark") ?: "dark"
    fun setThemeMode(mode: String) = putString(KEY_THEME_MODE, mode)

    fun isSolidCardsEnabled(): Boolean = getBoolean(KEY_SOLID_CARDS, false)
    fun setSolidCardsEnabled(enabled: Boolean) = putBoolean(KEY_SOLID_CARDS, enabled)

    fun isDynamicWallpaperAccentEnabled(): Boolean = getBoolean(KEY_DYNAMIC_WALLPAPER_ACCENT, false)
    fun setDynamicWallpaperAccentEnabled(enabled: Boolean) = putBoolean(KEY_DYNAMIC_WALLPAPER_ACCENT, enabled)

    fun isUseSystemFontEnabled(): Boolean = getBoolean(KEY_USE_SYSTEM_FONT, false)
    fun setUseSystemFontEnabled(enabled: Boolean) {
        putBoolean(KEY_USE_SYSTEM_FONT, enabled)
        WeatherWidgetUpdater.updateAll(appContext)
    }

    fun isAiInlineCardEnabled(): Boolean = getBoolean(KEY_AI_INLINE_CARD, true)
    fun setAiInlineCardEnabled(enabled: Boolean) = putBoolean(KEY_AI_INLINE_CARD, enabled)

    fun getMainSectionOrder(): List<MainSection> {
        val raw = getString(KEY_MAIN_SECTION_ORDER, null)
        if (raw.isNullOrBlank()) return MainSection.entries.toList()
        val parsed = raw.split(",").mapNotNull { key -> MainSection.entries.firstOrNull { it.key == key } }
        val missing = MainSection.entries.filterNot { it in parsed }
        return parsed + missing
    }

    fun setMainSectionOrder(order: List<MainSection>) {
        putString(KEY_MAIN_SECTION_ORDER, order.joinToString(",") { it.key })
    }

    // Evening Summary & Custom Condition Alerts
    fun isEveningSummaryEnabled(): Boolean = getBoolean(KEY_EVENING_SUMMARY, false)
    fun setEveningSummaryEnabled(enabled: Boolean) = putBoolean(KEY_EVENING_SUMMARY, enabled)
    fun getEveningSummaryHour(): Int = getInt(KEY_EVENING_SUMMARY_HOUR, 20)
    fun setEveningSummaryHour(hour: Int) = putInt(KEY_EVENING_SUMMARY_HOUR, hour)

    fun getCustomAlertHighTempC(): Int = getInt(KEY_CUSTOM_ALERT_HIGH_TEMP, 0)
    fun setCustomAlertHighTempC(c: Int) = putInt(KEY_CUSTOM_ALERT_HIGH_TEMP, c)
    fun getCustomAlertLowTempC(): Int = getInt(KEY_CUSTOM_ALERT_LOW_TEMP, -999)
    fun setCustomAlertLowTempC(c: Int) = putInt(KEY_CUSTOM_ALERT_LOW_TEMP, c)
    fun getCustomAlertWindKph(): Int = getInt(KEY_CUSTOM_ALERT_WIND_KPH, 0)
    fun setCustomAlertWindKph(kph: Int) = putInt(KEY_CUSTOM_ALERT_WIND_KPH, kph)
    fun getCustomAlertUv(): Int = getInt(KEY_CUSTOM_ALERT_UV, 0)
    fun setCustomAlertUv(uv: Int) = putInt(KEY_CUSTOM_ALERT_UV, uv)
    fun getLastCustomAlertMillis(): Long = prefs.getLong(KEY_LAST_CUSTOM_ALERT, 0L)
    fun setLastCustomAlertMillis(millis: Long) = prefs.edit().putLong(KEY_LAST_CUSTOM_ALERT, millis).apply()

    // Integrations & Developer Options
    fun isGadgetbridgeEnabled(): Boolean = getBoolean(KEY_GADGETBRIDGE_ENABLED, false)
    fun setGadgetbridgeEnabled(enabled: Boolean) = putBoolean(KEY_GADGETBRIDGE_ENABLED, enabled)

    fun isFreezeApisEnabled(): Boolean = isDeveloperModeEnabled() && getBoolean(KEY_DEBUG_FREEZE_APIS, false)
    fun setFreezeApisEnabled(enabled: Boolean) = putBoolean(KEY_DEBUG_FREEZE_APIS, enabled)

    fun isDemoModeEnabled(): Boolean = isDeveloperModeEnabled() && getBoolean(KEY_DEBUG_DEMO_MODE, false)
    fun setDemoModeEnabled(enabled: Boolean) = putBoolean(KEY_DEBUG_DEMO_MODE, enabled)

    // Toolbar Navigation, Shaped Details & Search Engine (v2.0)
    fun isImmersiveNavEnabled(): Boolean = getBoolean(KEY_IMMERSIVE_NAV, false)
    fun setImmersiveNavEnabled(enabled: Boolean) = putBoolean(KEY_IMMERSIVE_NAV, enabled)

    fun getTabOrder(): String = getString(KEY_TAB_ORDER, "home,conditions,activities,sky") ?: "home,conditions,activities,sky"
    fun setTabOrder(order: String) = putString(KEY_TAB_ORDER, order)

    fun isShapedDetailsEnabled(): Boolean = getBoolean(KEY_SHAPED_DETAILS, true)
    fun setShapedDetailsEnabled(enabled: Boolean) = putBoolean(KEY_SHAPED_DETAILS, enabled)

    fun getSearchEngine(): String = getString(KEY_SEARCH_ENGINE, "google") ?: "google"
    fun setSearchEngine(engine: String) = putString(KEY_SEARCH_ENGINE, engine)

    fun isShakeToRefreshEnabled(): Boolean = getBoolean(KEY_SHAKE_TO_REFRESH, false)
    fun setShakeToRefreshEnabled(enabled: Boolean) = putBoolean(KEY_SHAKE_TO_REFRESH, enabled)
}
