package dev.bizenx.ghaima.weather.alerts

import android.content.Context
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.ui.features.weather.pollenLabel
import dev.bizenx.ghaima.ui.features.weather.pollenName
import dev.bizenx.ghaima.ui.features.weather.uvLevelRes
import dev.bizenx.ghaima.ui.features.weather.uvText
import dev.bizenx.ghaima.weather.WeatherFormat
import dev.bizenx.ghaima.weather.WeatherUnits
import dev.bizenx.ghaima.weather.aqi.AqiCategory
import dev.bizenx.ghaima.weather.aqi.PollenLevel
import dev.bizenx.ghaima.weather.aqi.PollenType
import dev.bizenx.ghaima.weather.widget.aqiLabelRes
import kotlin.math.roundToInt

object ConditionText {
    fun level(context: Context, kind: ConditionKind, level: Int, units: WeatherUnits): String = when (kind) {
        ConditionKind.FROST -> context.getString(R.string.alert_level_below, WeatherFormat.temperature(level.toDouble(), units.temperature))
        ConditionKind.WIND -> context.getString(R.string.alert_level_above, WeatherFormat.wind(level.toDouble(), units.wind, context))
        ConditionKind.UV -> context.getString(uvLevelRes(level.toDouble()))
        ConditionKind.AIR -> context.getString(aqiLabelRes(AqiCategory.from(level)))
        ConditionKind.POLLEN -> context.getString(pollenLabel(PollenLevel.from(level.toDouble())))
    }

    fun event(context: Context, event: ConditionEvent, pollen: Map<PollenType, Double>, units: WeatherUnits, now: Long): String {
        fun moment(millis: Long) = AlertTiming.moment(context, millis, now)
        val value = when (event.kind) {
            ConditionKind.FROST -> WeatherFormat.temperature(event.value, units.temperature)
            ConditionKind.WIND -> "${context.getString(R.string.weather_detail_gusts)} ${WeatherFormat.wind(event.value, units.wind, context)}"
            ConditionKind.UV -> return "${uvText(context, event.value)}, ${moment(maxOf(event.fromMillis, now))} – ${moment(event.untilMillis)}"
            ConditionKind.AIR -> "${event.value.roundToInt()} · ${context.getString(aqiLabelRes(AqiCategory.from(event.value.roundToInt())))}"
            ConditionKind.POLLEN -> return pollen.entries.sortedByDescending { it.value }.filter { PollenLevel.from(it.value) >= PollenLevel.MODERATE }
                .joinToString(", ") { (type, grains) -> "${context.getString(pollenName(type))}: ${context.getString(pollenLabel(PollenLevel.from(grains)))}" }
        }
        return if (event.peakMillis > now) context.getString(R.string.alert_value_around, value, moment(event.peakMillis)) else value
    }
}
