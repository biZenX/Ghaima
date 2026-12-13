package dev.bizenx.ghaima.weather

import dev.bizenx.ghaima.weather.model.WeatherLocation

enum class WeatherLocationMode { DEVICE, MANUAL }

interface WeatherConfig {
    val providerId: String
    val apiKey: String?
    val locationMode: WeatherLocationMode
    val manualLocation: WeatherLocation?
    val refreshIntervalMinutes: Int
}
