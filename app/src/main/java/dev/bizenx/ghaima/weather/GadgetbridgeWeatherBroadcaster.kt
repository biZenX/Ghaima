/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.weather

import android.content.Context
import android.content.Intent
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Broadcasts Ghaima's live weather data using the open Gadgetbridge Generic Weather intent
 * (`nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER`) so smartwatches, fitness bands,
 * and external automation apps can receive live weather updates directly from Ghaima.
 */
object GadgetbridgeWeatherBroadcaster {
    const val ACTION_GENERIC_WEATHER = "nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER"
    const val EXTRA_WEATHER_JSON = "WeatherJson"

    fun broadcastIfEnabled(context: Context, snapshot: WeatherSnapshot) {
        if (!SettingsRepository(context).isGadgetbridgeEnabled()) return
        broadcast(context, snapshot)
    }

    fun broadcast(context: Context, snapshot: WeatherSnapshot) {
        val payload = buildJson(snapshot)
        val intent = Intent(ACTION_GENERIC_WEATHER).apply {
            putExtra(EXTRA_WEATHER_JSON, payload)
        }
        runCatching { context.applicationContext.sendBroadcast(intent) }
    }

    internal fun buildJson(snapshot: WeatherSnapshot): String {
        val root = JSONObject()
        val tempK = (snapshot.tempC + 273.15).roundToInt()
        root.put("timestamp", (snapshot.updatedAt / 1000L).toInt())
        root.put("location", snapshot.locationName)
        root.put("currentTemp", tempK)
        root.put("currentConditionCode", openWeatherCodeFor(snapshot.condition))
        root.put("currentCondition", snapshot.conditionText)
        snapshot.humidity?.let { root.put("currentHumidity", it) }
        root.put("windSpeed", snapshot.windKph.toFloat())
        snapshot.extras?.windDirectionDeg?.let { root.put("windDirection", it) }
        snapshot.extras?.uvIndex?.let { root.put("uvIndex", it) }
        root.put("feelsLikeTemp", (snapshot.feelsLikeC + 273.15).roundToInt())
        snapshot.extras?.pressureHpa?.let { root.put("pressure", it.toFloat()) }
        snapshot.chanceOfRain?.let { root.put("precipProbability", it) }
        snapshot.extras?.sunriseMillis?.let { root.put("sunRise", (it / 1000L).toInt()) }
        snapshot.extras?.sunsetMillis?.let { root.put("sunSet", (it / 1000L).toInt()) }

        val days = snapshot.daily.orEmpty()
        days.firstOrNull()?.let { today ->
            root.put("todayMinTemp", (today.lowC + 273.15).roundToInt())
            root.put("todayMaxTemp", (today.highC + 273.15).roundToInt())
        }

        val forecasts = JSONArray()
        days.drop(1).take(7).forEach { day ->
            forecasts.put(
                JSONObject().apply {
                    put("conditionCode", openWeatherCodeFor(day.condition))
                    put("minTemp", (day.lowC + 273.15).roundToInt())
                    put("maxTemp", (day.highC + 273.15).roundToInt())
                    put("precipProbability", day.chanceOfRain)
                },
            )
        }
        root.put("forecasts", forecasts)
        return root.toString()
    }

    private fun openWeatherCodeFor(condition: WeatherCondition): Int = when (condition) {
        WeatherCondition.CLEAR -> 800
        WeatherCondition.PARTLY_CLOUDY -> 802
        WeatherCondition.CLOUDY -> 804
        WeatherCondition.FOG -> 741
        WeatherCondition.DRIZZLE -> 300
        WeatherCondition.RAIN -> 500
        WeatherCondition.HEAVY_RAIN -> 502
        WeatherCondition.SLEET -> 611
        WeatherCondition.SNOW -> 601
        WeatherCondition.HAIL -> 511
        WeatherCondition.THUNDERSTORM -> 211
        WeatherCondition.UNKNOWN -> 800
    }
}
