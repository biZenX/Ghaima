package dev.bizenx.ghaima.weather.effects

import androidx.annotation.StringRes
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.weather.effects.WeatherEffectLayer.Clouds
import dev.bizenx.ghaima.weather.model.AlertSeverity
import dev.bizenx.ghaima.weather.model.WeatherAlert
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import dev.bizenx.ghaima.weather.effects.WeatherEffectLayer.Fog
import dev.bizenx.ghaima.weather.effects.WeatherEffectLayer.Hail
import dev.bizenx.ghaima.weather.effects.WeatherEffectLayer.Lightning
import dev.bizenx.ghaima.weather.effects.WeatherEffectLayer.Rain
import dev.bizenx.ghaima.weather.effects.WeatherEffectLayer.Snow
import dev.bizenx.ghaima.weather.effects.WeatherEffectLayer.Stars
import dev.bizenx.ghaima.weather.effects.WeatherEffectLayer.SunGlow

class WeatherSimulationPreset(val id: String, val label: String, @StringRes val labelRes: Int, val spec: WeatherEffectSpec)

class AlertSimulationPreset(val id: String, val label: String, @StringRes val labelRes: Int, val severities: List<AlertSeverity>)

object WeatherSimulation {
    const val OFF = "off"

    val alertPresets = listOf(
        AlertSimulationPreset(OFF, "Off", R.string.sim_alert_off, emptyList()),
        AlertSimulationPreset("minor", "Minor", R.string.sim_alert_minor, listOf(AlertSeverity.MINOR)),
        AlertSimulationPreset("moderate", "Moderate", R.string.sim_alert_moderate, listOf(AlertSeverity.MODERATE)),
        AlertSimulationPreset("severe", "Severe", R.string.sim_alert_severe, listOf(AlertSeverity.SEVERE)),
        AlertSimulationPreset("extreme", "Extreme", R.string.sim_alert_extreme, listOf(AlertSeverity.EXTREME)),
        AlertSimulationPreset("unknown", "Unknown", R.string.sim_alert_unknown, listOf(AlertSeverity.UNKNOWN)),
        AlertSimulationPreset(
            "all",
            "All severities",
            R.string.sim_alert_all,
            listOf(AlertSeverity.EXTREME, AlertSeverity.SEVERE, AlertSeverity.MODERATE, AlertSeverity.MINOR),
        ),
    )

    fun alertsFor(id: String?, now: Long): List<WeatherAlert>? {
        val preset = alertPresets.firstOrNull { it.id == id && it.id != OFF } ?: return null
        return preset.severities.map { severity ->
            val name = severity.name.lowercase().replaceFirstChar { it.uppercase() }
            WeatherAlert(
                id = "sim_${severity.name}",
                event = "$name weather alert",
                headline = "$name weather alert in effect for your area",
                severity = severity,
                description = "Simulated ${severity.name.lowercase()} alert for testing how alerts are shown.",
                effectiveMillis = now,
                expiresMillis = now + 6 * 60 * 60_000L,
            )
        }
    }

    val presets = listOf(
        WeatherSimulationPreset(OFF, "Off", R.string.sim_weather_off, WeatherEffectSpec.None),
        preset("sunny", "Sunny", R.string.sim_weather_sunny, SunGlow(1f)),
        preset("clear_night", "Clear night", R.string.sim_weather_clear_night, Stars(1f)),
        preset("partly_cloudy", "Partly cloudy", R.string.sim_weather_partly_cloudy, SunGlow(0.5f), Clouds(0.4f)),
        preset("partly_cloudy_night", "Partly cloudy night", R.string.sim_weather_partly_cloudy_night, Stars(0.4f), Clouds(0.4f)),
        preset("cloudy", "Cloudy", R.string.sim_weather_cloudy, Clouds(0.85f)),
        preset("overcast", "Overcast sky", R.string.sim_weather_overcast, Clouds(1f)),
        preset("light_fog", "Light fog", R.string.sim_weather_light_fog, Fog(0.5f)),
        preset("fog", "Dense fog", R.string.sim_weather_fog, Fog(1f)),
        preset("drizzle", "Drizzle", R.string.sim_weather_drizzle, Clouds(0.5f), Rain(0.3f, 0f)),
        preset("rain", "Rain", R.string.sim_weather_rain, Clouds(0.6f), Rain(0.6f, 0.1f)),
        preset("heavy_rain", "Heavy rain", R.string.sim_weather_heavy_rain, Clouds(0.8f), Rain(1f, 0.2f)),
        preset("windy_rain", "Windy rain", R.string.sim_weather_windy_rain, Clouds(0.7f), Rain(0.8f, 0.6f)),
        preset("sleet", "Sleet", R.string.sim_weather_sleet, Rain(0.45f, 0.1f), Snow(0.4f)),
        preset("light_snow", "Light snow", R.string.sim_weather_light_snow, Clouds(0.4f), Snow(0.35f)),
        preset("snow", "Snow", R.string.sim_weather_snow, Clouds(0.4f), Snow(0.75f)),
        preset("blizzard", "Blizzard", R.string.sim_weather_blizzard, Clouds(0.9f), Snow(1f), Fog(0.5f)),
        preset("hail", "Hail", R.string.sim_weather_hail, Clouds(0.6f), Hail(0.8f)),
        preset("thunderstorm", "Thunderstorm", R.string.sim_weather_thunderstorm, Clouds(0.9f), Rain(0.8f, 0.2f), Lightning(1f)),
        preset("dry_lightning", "Dry lightning", R.string.sim_weather_dry_lightning, Clouds(0.7f), Lightning(1f)),
        preset("everything", "Everything", R.string.sim_weather_everything, Clouds(1f), Rain(1f, 0.4f), Snow(1f), Hail(1f), Lightning(1f)),
    )

    fun apply(snapshot: WeatherSnapshot, preset: WeatherSimulationPreset): WeatherSnapshot =
        snapshot.copy(
            condition = conditionOf(preset.spec),
            conditionText = preset.label,
            isDay = preset.spec.layers.none { it is Stars },
        )

    fun withTimeOfDay(snapshot: WeatherSnapshot, override: String?): WeatherSnapshot =
        if (override == null) snapshot else snapshot.copy(isDay = override != "night")

    fun timeFor(snapshot: WeatherSnapshot?, override: String?, clock: Long): Long {
        val rise = snapshot?.extras?.sunriseMillis
        val set = snapshot?.extras?.sunsetMillis
        if (override == null || rise == null || set == null) return clock
        val day = 24 * 60 * 60_000L
        val shift = Math.floorDiv(clock - rise, day) * day
        val r = rise + shift
        val s = set + shift
        return when (override) {
            "dawn" -> r
            "day" -> (r + s) / 2
            "dusk" -> s
            else -> (s + r + day) / 2
        }
    }

    private fun conditionOf(spec: WeatherEffectSpec): WeatherCondition {
        val layers = spec.layers
        val rain = layers.filterIsInstance<Rain>().firstOrNull()
        return when {
            layers.any { it is Lightning } -> WeatherCondition.THUNDERSTORM
            layers.any { it is Hail } -> WeatherCondition.HAIL
            layers.any { it is Snow } && rain != null -> WeatherCondition.SLEET
            layers.any { it is Snow } -> WeatherCondition.SNOW
            rain != null -> if (rain.intensity >= 0.9f) WeatherCondition.HEAVY_RAIN else if (rain.intensity > 0.4f) WeatherCondition.RAIN else WeatherCondition.DRIZZLE
            layers.any { it is Fog } -> WeatherCondition.FOG
            layers.any { it is Clouds && it.intensity > 0.7f } -> WeatherCondition.CLOUDY
            layers.any { it is Clouds } -> WeatherCondition.PARTLY_CLOUDY
            else -> WeatherCondition.CLEAR
        }
    }

    fun find(id: String?): WeatherSimulationPreset? = presets.firstOrNull { it.id == id && it.id != OFF }

    private fun preset(id: String, label: String, @StringRes labelRes: Int, vararg layers: WeatherEffectLayer) =
        WeatherSimulationPreset(id, label, labelRes, WeatherEffectSpec(layers.toList()))
}
