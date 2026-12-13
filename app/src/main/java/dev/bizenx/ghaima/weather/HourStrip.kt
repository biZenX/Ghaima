/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.weather

import dev.bizenx.ghaima.weather.model.HourlyForecast
import dev.bizenx.ghaima.weather.model.WeatherSnapshot

private const val HOUR_MS = 60 * 60_000L

/**
 * The label for one column of the hourly strip.
 *
 * The strip starts at the hour that holds the present, so that column reads "now" and every other
 * column reads its clock time. The share card and the widgets already label their first column this
 * way; keeping the rule in one function is what stops the strip drifting back to a bare clock time.
 */
fun hourStripLabel(nowMillis: Long, hourMillis: Long, hourText: String, nowText: String): String =
    if (nowMillis in hourMillis until hourMillis + HOUR_MS) nowText else hourText

/**
 * Day or night for one column of the strip, from the day's sun times, the same source the hero
 * reads. The provider's own day flag used to drive this row, so a column in broad daylight could
 * draw a moon while the hero above it drew a sun.
 */
fun hourIsDay(snapshot: WeatherSnapshot, hour: HourlyForecast): Boolean =
    snapshot.isDayAt(hour.timeMillis)
