/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import dev.bizenx.ghaima.weather.hourIsDay
import dev.bizenx.ghaima.weather.hourStripLabel
import dev.bizenx.ghaima.weather.model.DailyForecast
import dev.bizenx.ghaima.weather.model.HourlyForecast
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val HOUR = 60 * 60_000L

/**
 * Two things in the hourly strip broke once and would break again silently: the first column lost
 * its "now" label, and a column in daylight drew a moon because the row trusted the provider's day
 * flag instead of the sun times the hero reads. Both rules are pinned here.
 */
class HourStripLabelTest {
    // A Cairo winter day, the numbers the hero and the strip both work from.
    private val sunrise = 6 * HOUR + 30 * 60_000L
    private val sunset = 17 * HOUR

    private fun snapshot(providerSaysDay: Boolean = true) =
        WeatherSnapshot(
            locationName = "Cairo",
            region = "C",
            tempC = 17.0,
            feelsLikeC = 15.0,
            condition = WeatherCondition.CLEAR,
            conditionText = "Clear",
            isDay = providerSaysDay,
            humidity = 40,
            windKph = 5.0,
            chanceOfRain = 0,
            highC = 20.0,
            lowC = 9.0,
            hourly = emptyList(),
            alerts = emptyList(),
            updatedAt = 0L,
            providerId = "test",
            daily = listOf(
                DailyForecast(
                    dayMillis = 0L,
                    highC = 20.0,
                    lowC = 9.0,
                    condition = WeatherCondition.CLEAR,
                    chanceOfRain = 0,
                    sunriseMillis = sunrise,
                    sunsetMillis = sunset,
                ),
            ),
        )

    private fun hour(atMillis: Long) =
        HourlyForecast(
            timeMillis = atMillis,
            tempC = 20.0,
            condition = WeatherCondition.CLEAR,
            isDay = true,
            chanceOfRain = 0,
        )

    @Test
    fun theColumnThatHoldsNowIsLabeledNow() {
        val now = 11 * HOUR + 30 * 60_000L
        assertEquals("Now", hourStripLabel(now, 11 * HOUR, "11am", "Now"))
        assertEquals("الآن", hourStripLabel(now, 11 * HOUR, "١١ص", "الآن"))
        assertEquals("12pm", hourStripLabel(now, 12 * HOUR, "12pm", "Now"))
    }

    @Test
    fun aColumnHoldsTheHourThatStartsIt() {
        // A column runs from its own hour up to, but not including, the next one. The column that
        // holds the present reads the now label; the column just before or after it reads its clock
        // time, even when the present sits on the exact hour.
        assertEquals("Now", hourStripLabel(11 * HOUR, 11 * HOUR, "11am", "Now"))
        assertEquals("Now", hourStripLabel(12 * HOUR - 1, 11 * HOUR, "11am", "Now"))
        assertEquals("Now", hourStripLabel(12 * HOUR, 12 * HOUR, "12pm", "Now"))
        assertEquals("12pm", hourStripLabel(12 * HOUR, 11 * HOUR, "12pm", "Now"))
        assertEquals("12pm", hourStripLabel(13 * HOUR, 12 * HOUR, "12pm", "Now"))
        assertEquals("1pm", hourStripLabel(14 * HOUR, 13 * HOUR, "1pm", "Now"))
        assertEquals("الآن", hourStripLabel(12 * HOUR + 59 * 60_000L, 12 * HOUR, "١٢م", "الآن"))
        assertEquals("١٢م", hourStripLabel(12 * HOUR - 1, 12 * HOUR, "١٢م", "الآن"))
    }

    @Test
    fun aDaytimeColumnIsDayEvenWhenTheProviderFlagSaysNight() {
        val s = snapshot(providerSaysDay = false)
        assertTrue(hourIsDay(s, hour(11 * HOUR)))
        assertTrue(hourIsDay(s, hour(16 * HOUR)))
    }

    @Test
    fun theHoursOutsideSunriseAndSunsetAreNight() {
        val s = snapshot()
        assertFalse(hourIsDay(s, hour(5 * HOUR)))
        assertFalse(hourIsDay(s, hour(6 * HOUR)))
        assertFalse(hourIsDay(s, hour(sunset)))
        assertFalse(hourIsDay(s, hour(19 * HOUR)))
    }
}
