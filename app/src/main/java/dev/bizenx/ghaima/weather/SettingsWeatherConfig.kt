package dev.bizenx.ghaima.weather

import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.weather.model.WeatherLocation
import dev.bizenx.ghaima.weather.provider.WeatherProviders

class SettingsWeatherConfig(private val settings: SettingsRepository) : WeatherConfig {
    override val providerId: String
        get() = WeatherProviders.resolve(settings.getWeatherProvider(), settings.getWeatherApiKey("weatherapi")).id
    override val apiKey: String? get() = settings.getWeatherApiKey(providerId)
    override val locationMode: WeatherLocationMode
        get() = if (settings.getWeatherLocationMode() == "manual") WeatherLocationMode.MANUAL else WeatherLocationMode.DEVICE
    override val manualLocation: WeatherLocation?
        get() = settings.getWeatherManualLocation()?.let { (lat, lon, name) -> WeatherLocation(lat, lon, name) }
    override val refreshIntervalMinutes: Int get() = settings.getWeatherRefreshMinutes()
}
