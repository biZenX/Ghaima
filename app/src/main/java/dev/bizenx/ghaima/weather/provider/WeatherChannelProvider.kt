/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.weather.provider

import dev.bizenx.ghaima.weather.model.CityResult
import dev.bizenx.ghaima.weather.model.DailyForecast
import dev.bizenx.ghaima.weather.model.HourlyForecast
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.model.WeatherExtras
import dev.bizenx.ghaima.weather.model.WeatherLocation
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

class WeatherChannelProvider : WeatherProvider {
    override val id = "twc"
    override val displayName = "The Weather Channel"
    override val requiresApiKey = true
    override val signupUrl = "https://www.wunderground.com/member/api-keys"

    override suspend fun fetch(location: WeatherLocation, apiKey: String?): WeatherSnapshot {
        val key = requireKey(apiKey)
        return try {
            val (daily, current, hourly, place) = coroutineScope {
                val dailyDef = async { JSONObject(get("v3/wx/forecast/daily/15day", location, key)) }
                val currentDef = async { optional { JSONObject(get("v3/wx/observations/current", location, key)) } }
                val hourlyDef = async { optional { JSONObject(get("v3/wx/forecast/hourly/2day", location, key)) } }
                val placeDef = async {
                    location.name?.let { it to "" } ?: ProviderHttp.reverseGeocode(location.latitude, location.longitude)
                }
                Quad(dailyDef.await(), currentDef.await(), hourlyDef.await(), placeDef.await())
            }
            parse(place, current, hourly, daily)
        } catch (e: JSONException) {
            throw WeatherProviderException(WeatherProviderException.Reason.BAD_RESPONSE, e.message)
        }
    }

    override suspend fun searchCities(query: String, apiKey: String?): List<CityResult> = ProviderHttp.searchCities(query)

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private suspend fun get(path: String, location: WeatherLocation, key: String): String =
        ProviderHttp.get("$BASE_URL/$path?geocode=${location.query}&units=m&language=en-US&format=json&apiKey=${ProviderHttp.encode(key)}")

    private inline fun <T> optional(block: () -> T): T? = try {
        block()
    } catch (e: WeatherProviderException) {
        if (e.reason == WeatherProviderException.Reason.NETWORK || e.reason == WeatherProviderException.Reason.RATE_LIMITED) throw e
        null
    } catch (_: JSONException) {
        null
    }

    private fun requireKey(apiKey: String?): String {
        val key = apiKey?.trim().orEmpty()
        if (key.isEmpty()) throw WeatherProviderException(WeatherProviderException.Reason.INVALID_KEY)
        return key
    }

    private fun parse(
        place: Pair<String, String>?,
        current: JSONObject?,
        hourlyJson: JSONObject?,
        dailyJson: JSONObject,
    ): WeatherSnapshot {
        val now = System.currentTimeMillis()
        val days = parseDaily(dailyJson)
        if (days.isEmpty()) throw WeatherProviderException(WeatherProviderException.Reason.BAD_RESPONSE, "No daily forecast")
        val parts = dailyJson.optJSONArray("daypart")?.optJSONObject(0)
        val hourly = hourlyJson?.let(::parseHourly).orEmpty()
        val nextHour = hourly.firstOrNull { it.timeMillis + HOUR_MS > now }
        val part = firstPart(parts)

        val tempC = current.num("temperature") ?: nextHour?.tempC ?: parts?.optJSONArray("temperature").num(part) ?: days.first().highC
        val condition = current.int("iconCode")?.let(::conditionFor)
            ?: nextHour?.condition
            ?: conditionFor(parts?.optJSONArray("iconCode").int(part))
        val isDay = (current?.optString("dayOrNight") ?: parts?.optJSONArray("dayOrNight")?.optString(part))?.let { it != "N" }
            ?: nextHour?.isDay ?: true
        val phrase = current?.optString("wxPhraseLong")?.takeIf { it.isNotBlank() }
            ?: parts?.optJSONArray("wxPhraseLong")?.optString(part)?.takeIf { it.isNotBlank() && it != "null" }
            .orEmpty()

        return WeatherSnapshot(
            locationName = place?.first.orEmpty(),
            region = place?.second.orEmpty(),
            tempC = tempC,
            feelsLikeC = current.num("temperatureFeelsLike") ?: nextHour?.feelsLikeC ?: tempC,
            condition = condition,
            conditionText = phrase,
            isDay = isDay,
            humidity = current.int("relativeHumidity") ?: nextHour?.humidity ?: parts?.optJSONArray("relativeHumidity").int(part),
            windKph = current.num("windSpeed") ?: nextHour?.windKph ?: parts?.optJSONArray("windSpeed").num(part) ?: 0.0,
            chanceOfRain = days.first().chanceOfRain,
            highC = days.first().highC,
            lowC = days.first().lowC,
            hourly = hourly,
            alerts = emptyList(),
            updatedAt = now,
            providerId = id,
            extras = WeatherExtras(
                pressureHpa = current.num("pressureMeanSeaLevel") ?: current.num("pressureAltimeter"),
                visibilityKm = current.num("visibility"),
                dewPointC = current.num("temperatureDewPoint"),
                cloudCover = current.int("cloudCover") ?: nextHour?.cloudCover,
                uvIndex = current.num("uvIndex") ?: nextHour?.uvIndex,
                windGustKph = current.num("windGust") ?: nextHour?.windGustKph,
                windDirectionDeg = current.num("windDirection") ?: nextHour?.windDirectionDeg,
                precipitationMm = current.num("precip1Hour") ?: nextHour?.precipitationMm,
                sunriseMillis = days.first().sunriseMillis,
                sunsetMillis = days.first().sunsetMillis,
            ),
            daily = days,
        )
    }

    private fun parseDaily(json: JSONObject): List<DailyForecast> {
        val highs = json.optJSONArray("calendarDayTemperatureMax") ?: json.optJSONArray("temperatureMax") ?: return emptyList()
        val lows = json.optJSONArray("calendarDayTemperatureMin") ?: json.optJSONArray("temperatureMin") ?: return emptyList()
        val validTimes = json.optJSONArray("validTimeLocal") ?: return emptyList()
        val sunrises = json.optJSONArray("sunriseTimeUtc")
        val sunsets = json.optJSONArray("sunsetTimeUtc")
        val parts = json.optJSONArray("daypart")?.optJSONObject(0)
        val iconCodes = parts?.optJSONArray("iconCode")
        val precipChances = parts?.optJSONArray("precipChance")
        val qpf = json.optJSONArray("qpf")
        val qpfSnow = json.optJSONArray("qpfSnow")

        return buildList {
            for (i in 0 until validTimes.length()) {
                val dayMillis = localMidnight(validTimes.optString(i)) ?: continue
                val hi = highs.num(i) ?: continue
                val lo = lows.num(i) ?: continue
                val dayIdx = i * 2
                val nightIdx = dayIdx + 1
                val icon = iconCodes.int(dayIdx) ?: iconCodes.int(nightIdx)
                val rain = maxOf(precipChances.int(dayIdx) ?: 0, precipChances.int(nightIdx) ?: 0)
                add(
                    DailyForecast(
                        dayMillis = dayMillis,
                        highC = hi,
                        lowC = lo,
                        condition = conditionFor(icon),
                        chanceOfRain = rain,
                        precipitationMm = qpf.num(i),
                        snowfallCm = qpfSnow.num(i),
                        sunriseMillis = sunrises.long(i)?.times(1000L),
                        sunsetMillis = sunsets.long(i)?.times(1000L),
                    ),
                )
            }
        }
    }

    private fun parseHourly(json: JSONObject): List<HourlyForecast> {
        val times = json.optJSONArray("validTimeUtc") ?: return emptyList()
        val temps = json.optJSONArray("temperature") ?: return emptyList()
        return buildList {
            for (i in 0 until times.length()) {
                val time = times.long(i)?.times(1000L) ?: continue
                val temp = temps.num(i) ?: continue
                add(
                    HourlyForecast(
                        timeMillis = time,
                        tempC = temp,
                        condition = conditionFor(json.optJSONArray("iconCode").int(i)),
                        isDay = json.optJSONArray("dayOrNight")?.optString(i) != "N",
                        chanceOfRain = json.optJSONArray("precipChance").int(i) ?: 0,
                        precipitationMm = json.optJSONArray("qpf").num(i),
                        snowfallCm = json.optJSONArray("qpfSnow").num(i),
                        feelsLikeC = json.optJSONArray("temperatureFeelsLike").num(i),
                        humidity = json.optJSONArray("relativeHumidity").int(i),
                        windKph = json.optJSONArray("windSpeed").num(i),
                        windGustKph = json.optJSONArray("windGust").num(i),
                        windDirectionDeg = json.optJSONArray("windDirection").num(i),
                        uvIndex = json.optJSONArray("uvIndex").num(i),
                        cloudCover = json.optJSONArray("cloudCover").int(i),
                    ),
                )
            }
        }
    }

    private fun firstPart(parts: JSONObject?): Int {
        val icons = parts?.optJSONArray("iconCode") ?: return 0
        return (0 until icons.length()).firstOrNull { !icons.isNull(it) } ?: 0
    }

    private fun localMidnight(stamp: String): Long? = runCatching {
        val local = OffsetDateTime.parse(stamp, LOCAL_TIME)
        local.toLocalDate().atStartOfDay().atOffset(local.offset).toInstant().toEpochMilli()
    }.getOrNull()

    private fun JSONArray?.num(i: Int): Double? =
        this?.takeIf { i in 0 until it.length() && !it.isNull(i) }?.optDouble(i)?.takeUnless { it.isNaN() }

    private fun JSONArray?.int(i: Int): Int? = num(i)?.toInt()

    private fun JSONArray?.long(i: Int): Long? = num(i)?.toLong()

    private fun JSONObject?.num(name: String): Double? =
        this?.takeIf { it.has(name) && !it.isNull(name) }?.optDouble(name)?.takeUnless { it.isNaN() }

    private fun JSONObject?.int(name: String): Int? = num(name)?.toInt()

    private fun conditionFor(icon: Int?): WeatherCondition = when (icon) {
        0, 1, 2, 3, 4, 37, 38, 47 -> WeatherCondition.THUNDERSTORM
        5, 6, 7, 10, 18 -> WeatherCondition.SLEET
        8, 9 -> WeatherCondition.DRIZZLE
        11, 12, 39, 45 -> WeatherCondition.RAIN
        40 -> WeatherCondition.HEAVY_RAIN
        13, 14, 15, 16, 25, 41, 42, 43, 46 -> WeatherCondition.SNOW
        17, 35 -> WeatherCondition.HAIL
        19, 20, 21, 22 -> WeatherCondition.FOG
        23, 24, 31, 32, 33, 34, 36 -> WeatherCondition.CLEAR
        29, 30 -> WeatherCondition.PARTLY_CLOUDY
        26, 27, 28 -> WeatherCondition.CLOUDY
        else -> WeatherCondition.UNKNOWN
    }

    private companion object {
        const val BASE_URL = "https://api.weather.com"
        const val HOUR_MS = 60 * 60_000L
        val LOCAL_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ")
    }
}
