package dev.bizenx.ghaima.weather.provider

import androidx.annotation.StringRes
import dev.bizenx.ghaima.weather.model.CityResult
import dev.bizenx.ghaima.weather.model.WeatherLocation
import dev.bizenx.ghaima.weather.model.WeatherSnapshot

interface WeatherProvider {
    val id: String
    val displayName: String
    val requiresApiKey: Boolean
    val signupUrl: String?
    val minRefreshMinutes: Int get() = 0
    @get:StringRes val attributionRes: Int? get() = null

    suspend fun fetch(location: WeatherLocation, apiKey: String?): WeatherSnapshot

    suspend fun searchCities(query: String, apiKey: String?): List<CityResult>
}

class WeatherProviderException(val reason: Reason, message: String? = null) : Exception(message) {
    enum class Reason { INVALID_KEY, RATE_LIMITED, NETWORK, BAD_RESPONSE }
}

object WeatherProviders {
    val all: List<WeatherProvider> = listOf(
        OpenMeteoProvider(),
        MetNorwayProvider(),
        ImgwPibProvider(),
        WeatherChannelProvider(),
        NwsProvider(),
        PirateWeatherProvider(),
        TomorrowIoProvider(),
        VisualCrossingProvider(),
        OpenWeatherMapProvider(),
        WeatherApiProvider(),
        AccuWeatherProvider(),
        YandexWeatherProvider(),
    )

    val default: WeatherProvider get() = all.first()

    fun byId(id: String?): WeatherProvider = all.firstOrNull { it.id == id } ?: default

    // Users who set up a WeatherAPI key before other sources existed keep using it until they pick another.
    fun resolve(savedId: String?, apiKey: String?): WeatherProvider =
        if (savedId == null && !apiKey.isNullOrBlank()) byId("weatherapi") else byId(savedId)
}
