/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Weather
 * File: WeatherSummary.kt
 * Description: The one plain sentence under the hero reading. Built from the same numbers the rest
 * of the header uses, so it can never disagree with them.
 */

package dev.bizenx.ghaima.ui.features.weather

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.weather.model.WeatherSnapshot

/**
 * How warm a stretch of hours is, in the words the sentence uses. Seven bands rather than a
 * temperature, because the sentence says what the day feels like, not what the thermometer says.
 */
private enum class Band(@StringRes val label: Int) {
    FIRE(R.string.summary_band_fire),
    HOT(R.string.summary_band_hot),
    WARM(R.string.summary_band_warm),
    MILD(R.string.summary_band_mild),
    // COOLISH shares the plain word with COLD: "مائل للبرودة" pushed the advice onto a second line,
    // and a sentence that breaks mid-phrase is worse than one that is a shade less precise.
    COOLISH(R.string.summary_band_cold),
    COLD(R.string.summary_band_cold),
    FREEZING(R.string.summary_band_freezing),
}

private fun bandFor(celsius: Double): Band = when {
    celsius >= 40.0 -> Band.FIRE
    celsius >= 33.0 -> Band.HOT
    celsius >= 26.0 -> Band.WARM
    celsius >= 20.0 -> Band.MILD
    celsius >= 14.0 -> Band.COOLISH
    celsius >= 7.0 -> Band.COLD
    else -> Band.FREEZING
}

/** The first hour in the next [HORIZON_HOURS] that looks wet, if there is one. */
private fun WeatherSnapshot.firstWetHour(now: Long): dev.bizenx.ghaima.weather.model.HourlyForecast? =
    upcomingHours(now)
        .take(HORIZON_HOURS)
        .firstOrNull { it.chanceOfRain >= RAIN_CHANCE || (it.precipitationMm ?: 0.0) >= RAIN_MM }

private const val HORIZON_HOURS = 12
private const val RAIN_CHANCE = 40
private const val RAIN_MM = 0.2
private const val HEAVY_MM = 2.5
private const val HEAT_C = 40.0
private const val SPREAD_C = 9.0
private const val WINDY_KPH = 30.0

/**
 * One sentence for the place on screen: what the day and night feel like, or when the rain comes,
 * and one thing worth doing about it. Advice is dropped rather than padded when nothing applies.
 */
@Composable
internal fun weatherSummary(snapshot: WeatherSnapshot, now: Long = System.currentTimeMillis()): String {
    val context = LocalContext.current
    val high = snapshot.todayHighC(now)
    val low = snapshot.todayLowC(now)

    val advice = when {
        snapshot.firstWetHour(now) != null -> stringResource(R.string.summary_advice_umbrella)
        high >= HEAT_C -> stringResource(R.string.summary_advice_heat)
        high - low >= SPREAD_C -> stringResource(R.string.summary_advice_jacket)
        snapshot.windKph >= WINDY_KPH -> stringResource(R.string.summary_advice_wind)
        else -> null
    }

    val wet = snapshot.firstWetHour(now)
    if (wet != null) {
        val what = stringResource(
            if ((wet.precipitationMm ?: 0.0) >= HEAVY_MM) R.string.summary_rain_heavy else R.string.summary_rain_light,
        )
        val whenText = formatHour(context, wet.timeMillis, snapshot.timeZone())
        val line = stringResource(R.string.summary_rain_line, what, whenText)
        return if (advice == null) line else context.getString(R.string.summary_join, line, advice)
    }

    val day = bandFor(high)
    val night = bandFor(low)
    val core = if (day == night) {
        stringResource(R.string.summary_single, stringResource(day.label))
    } else {
        stringResource(R.string.summary_day_night, stringResource(day.label), stringResource(night.label))
    }
    return if (advice == null) core else context.getString(R.string.summary_join, core, advice)
}
