package dev.bizenx.ghaima.weather.provider

import dev.bizenx.ghaima.weather.model.CityResult
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.model.WeatherLocation
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/**
 * IMGW-PIB (Instytut Meteorologii i Gospodarki Wodnej) open synoptic weather provider.
 * Free public API with no API key required; combines live Polish synoptic station readings
 * with Open-Meteo hourly/daily forecast enrichment when available.
 */
class ImgwPibProvider : WeatherProvider {
    override val id = "imgw_pib"
    override val displayName = "IMGW-PIB"
    override val requiresApiKey = false
    override val signupUrl: String? = null

    private val openMeteoFallback = OpenMeteoProvider()

    override suspend fun fetch(location: WeatherLocation, apiKey: String?): WeatherSnapshot {
        val (synopText, baseSnapshot) = coroutineScope {
            val synop = async { runCatching { ProviderHttp.get("https://danepubliczne.imgw.pl/api/data/synop") }.getOrNull() }
            val forecast = async { openMeteoFallback.fetch(location, null) }
            synop.await() to forecast.await()
        }
        val stations = synopText?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return baseSnapshot.copy(providerId = id)
        val nearest = findNearestStation(stations, location) ?: return baseSnapshot.copy(providerId = id)

        val temp = nearest.optString("temperatura").toDoubleOrNull() ?: baseSnapshot.tempC
        val windMs = nearest.optString("predkosc_wiatru").toDoubleOrNull()
        val windKph = windMs?.let { it * 3.6 } ?: baseSnapshot.windKph
        val humidity = nearest.optString("wilgotnosc_wzgledna").toDoubleOrNull()?.toInt() ?: baseSnapshot.humidity
        val pressure = nearest.optString("cisnienie").toDoubleOrNull() ?: baseSnapshot.extras?.pressureHpa
        val rainMm = nearest.optString("suma_opadu").toDoubleOrNull() ?: 0.0
        val condition = when {
            rainMm >= 5.0 -> WeatherCondition.HEAVY_RAIN
            rainMm > 0.2 -> WeatherCondition.RAIN
            else -> baseSnapshot.condition
        }

        return baseSnapshot.copy(
            tempC = temp,
            windKph = windKph,
            humidity = humidity,
            extras = baseSnapshot.extras?.copy(pressureHpa = pressure),
            condition = condition,
            providerId = id,
        )
    }

    override suspend fun searchCities(query: String, apiKey: String?): List<CityResult> = ProviderHttp.searchCities(query)

    private fun findNearestStation(stations: JSONArray, location: WeatherLocation): JSONObject? {
        // Match by station name if location name is in Poland, otherwise fall back to Warsaw if close to Poland.
        val name = location.name.orEmpty().lowercase()
        var byName: JSONObject? = null
        var warsaw: JSONObject? = null
        for (i in 0 until stations.length()) {
            val obj = stations.optJSONObject(i) ?: continue
            val st = obj.optString("stacja").lowercase()
            if (name.isNotBlank() && (st.contains(name) || name.contains(st))) {
                byName = obj
                break
            }
            if (st.contains("warszawa")) warsaw = obj
        }
        if (byName != null) return byName
        val inPolandBounds = location.latitude in 49.0..55.0 && location.longitude in 14.0..24.5
        return if (inPolandBounds) warsaw ?: stations.optJSONObject(0) else null
    }
}
