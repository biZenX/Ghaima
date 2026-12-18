package dev.bizenx.ghaima.weather.provider

import dev.bizenx.ghaima.BuildConfig

import dev.bizenx.ghaima.weather.model.CityResult
import dev.bizenx.ghaima.weather.location.PlaceNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal object ProviderHttp {
    val USER_AGENT = "${BuildConfig.APPLICATION_ID}/${BuildConfig.VERSION_NAME} github.com/biZenX/Ghaima"
    private const val TIMEOUT_MS = 15_000

    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): String = request(url, headers, null)

    suspend fun post(url: String, body: String, headers: Map<String, String> = emptyMap()): String = request(url, headers, body)

    class Response(val code: Int, val body: String)

    suspend fun postForResponse(url: String, body: String, headers: Map<String, String> = emptyMap()): Response = execute(url, headers, body)

    private suspend fun request(url: String, headers: Map<String, String>, body: String?): String {
        val response = execute(url, headers, body)
        val code = response.code
        if (code == HttpURLConnection.HTTP_UNAUTHORIZED || code == HttpURLConnection.HTTP_FORBIDDEN) {
            throw WeatherProviderException(WeatherProviderException.Reason.INVALID_KEY)
        }
        if (code == 429) throw WeatherProviderException(WeatherProviderException.Reason.RATE_LIMITED)
        if (code !in 200..299) {
            throw WeatherProviderException(WeatherProviderException.Reason.BAD_RESPONSE, "HTTP $code")
        }
        return response.body
    }

    private suspend fun execute(url: String, headers: Map<String, String>, body: String?): Response = withContext(Dispatchers.IO) {
        val connection = try {
            URL(url).openConnection() as HttpURLConnection
        } catch (e: IOException) {
            throw WeatherProviderException(WeatherProviderException.Reason.NETWORK, e.message)
        }
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("User-Agent", USER_AGENT)
            headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            Response(code, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } catch (e: IOException) {
            throw WeatherProviderException(WeatherProviderException.Reason.NETWORK, e.message)
        } finally {
            connection.disconnect()
        }
    }

    suspend fun searchCities(query: String): List<CityResult> {
        if (query.isBlank()) return emptyList()
        val json = try {
            // Ask for place names in the app's own language, so an Arabic build shows القاهرة
            // and not Cairo.
            val language = dev.bizenx.ghaima.data.repository.AppLanguage.locale(dev.bizenx.ghaima.data.repository.AppLanguage.state.value).language.ifBlank { "en" }
            JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?name=${encode(query.trim())}&count=8&language=$language&format=json"))
        } catch (e: JSONException) {
            throw WeatherProviderException(WeatherProviderException.Reason.BAD_RESPONSE, e.message)
        }
        val results = json.optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).map { i ->
            val o = results.getJSONObject(i)
            CityResult(
                name = o.optString("name"),
                region = o.optString("admin1"),
                country = o.optString("country"),
                latitude = o.optDouble("latitude"),
                longitude = o.optDouble("longitude"),
            )
        }
    }

    // The name for a coordinate, shared by every provider: the remembered answer, then the
    // platform geocoder, then the online lookup below. PlaceNames holds the order and the reasons.
    suspend fun reverseGeocode(latitude: Double, longitude: Double): Pair<String, String>? =
        PlaceNames.resolve(latitude, longitude)

    // The online reverse geocoder on its own. Best effort by design: it is the last resort, so a
    // failure returns null rather than failing a forecast that is otherwise fine.
    suspend fun networkReverseGeocode(latitude: Double, longitude: Double): Pair<String, String>? = try {
        val language = dev.bizenx.ghaima.data.repository.AppLanguage.locale(dev.bizenx.ghaima.data.repository.AppLanguage.state.value).language.ifBlank { "en" }
        val json = JSONObject(
            get("https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$latitude&longitude=$longitude&localityLanguage=$language"),
        )
        val name = json.optString("city").ifBlank { json.optString("locality") }
        val region = json.optString("principalSubdivision").ifBlank { json.optString("countryName") }
        if (name.isBlank()) null else name to region
    } catch (_: Exception) {
        null
    }
}
