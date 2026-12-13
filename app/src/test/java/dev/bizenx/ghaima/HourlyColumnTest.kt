/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import dev.bizenx.ghaima.weather.model.HourlyForecast
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

private const val HOUR = 60 * 60_000L

/**
 * The strip's columns come straight from the forecast's own timestamps and are labelled in the
 * place's zone. A capture once looked like two hours were missing between "now" and the next
 * column, so the arithmetic is asserted here instead of being judged from a screenshot.
 */
class HourlyColumnTest {
    private val cairo = TimeZone.getTimeZone("Africa/Cairo")

    private fun cairoHour(hour: Int): Long =
        Calendar.getInstance(cairo).apply {
            clear()
            set(2026, Calendar.DECEMBER, 13, hour, 0, 0)
        }.timeInMillis

    private fun hourOfDay(millis: Long): Int =
        Calendar.getInstance(cairo).apply { timeInMillis = millis }.get(Calendar.HOUR_OF_DAY)

    private fun snapshot(hours: List<Int>) =
        WeatherSnapshot(
            locationName = "Cairo",
            region = "C",
            tempC = 19.0,
            feelsLikeC = 16.0,
            condition = WeatherCondition.CLEAR,
            conditionText = "Clear",
            isDay = true,
            humidity = 40,
            windKph = 5.0,
            chanceOfRain = 0,
            highC = 20.0,
            lowC = 9.0,
            hourly = hours.map {
                HourlyForecast(
                    timeMillis = cairoHour(it),
                    tempC = 19.0,
                    condition = WeatherCondition.CLEAR,
                    isDay = true,
                    chanceOfRain = 0,
                )
            },
            alerts = emptyList(),
            updatedAt = 0L,
            providerId = "test",
            timeZoneId = "Africa/Cairo",
        )

    @Test
    fun theFirstColumnIsTheHourThePresentSitsIn() {
        val now = cairoHour(12) + 12 * 60_000L
        val first = snapshot(listOf(11, 12, 13, 14)).upcomingHours(now).first()
        assertTrue(
            "the first column starts at ${hourOfDay(first.timeMillis)}:00, which does not contain the present",
            now >= first.timeMillis && now < first.timeMillis + HOUR,
        )
        assertEquals(12, hourOfDay(first.timeMillis))
    }

    @Test
    fun theColumnAfterNowIsTheNextHourAndTheColumnsRunOneHourApart() {
        val now = cairoHour(12) + 12 * 60_000L
        val columns = snapshot(listOf(10, 11, 12, 13, 14, 15)).upcomingHours(now)
        assertEquals(listOf(12, 13, 14, 15), columns.map { hourOfDay(it.timeMillis) })
        assertEquals(13, hourOfDay(columns[1].timeMillis))
        columns.zipWithNext { earlier, later ->
            assertEquals("columns are not one hour apart", HOUR, later.timeMillis - earlier.timeMillis)
        }
    }

    @Test
    fun theLabelComesFromTheTimestampSoAMissingHourIsNotRenumbered() {
        // If the provider skips an hour, the strip must show the gap, not relabel 15:00 as 14:00.
        val now = cairoHour(12) + 5 * 60_000L
        val columns = snapshot(listOf(12, 13, 15)).upcomingHours(now)
        assertEquals(listOf(12, 13, 15), columns.map { hourOfDay(it.timeMillis) })
    }
}
