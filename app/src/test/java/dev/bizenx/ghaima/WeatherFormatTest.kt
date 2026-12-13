/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import dev.bizenx.ghaima.weather.DistanceUnit
import dev.bizenx.ghaima.weather.PrecipitationUnit
import dev.bizenx.ghaima.weather.PressureUnit
import dev.bizenx.ghaima.weather.TemperatureUnit
import dev.bizenx.ghaima.weather.WeatherFormat
import dev.bizenx.ghaima.weather.WindSpeedUnit
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The units are the thing a reader notices first, so the conversions and the trimming are pinned
 * down here instead of being eyeballed on a screenshot.
 */
class WeatherFormatTest {
    @Test
    fun celsiusKeepsTheRequestedDecimalsAndDropsTrailingZeros() {
        assertEquals("11°", WeatherFormat.temperature(11.0, TemperatureUnit.CELSIUS, 1))
        assertEquals("11.5°", WeatherFormat.temperature(11.46, TemperatureUnit.CELSIUS, 1))
        assertEquals("11.46°", WeatherFormat.temperature(11.456, TemperatureUnit.CELSIUS, 2))
        assertEquals("11°", WeatherFormat.temperature(11.4, TemperatureUnit.CELSIUS, 0))
        assertEquals("0°", WeatherFormat.temperature(0.0, TemperatureUnit.CELSIUS, 0))
    }

    @Test
    fun fahrenheitConversionIsExactAtTheFixedPoints() {
        assertEquals("32°", WeatherFormat.temperature(0.0, TemperatureUnit.FAHRENHEIT, 0))
        assertEquals("212°", WeatherFormat.temperature(100.0, TemperatureUnit.FAHRENHEIT, 0))
        assertEquals("-40°", WeatherFormat.temperature(-40.0, TemperatureUnit.FAHRENHEIT, 0))
        assertEquals("50°", WeatherFormat.temperature(10.0, TemperatureUnit.FAHRENHEIT, 0))
    }

    @Test
    fun missingReadingsShowAPlaceholderInsteadOfGarbage() {
        assertEquals("--", WeatherFormat.temperature(Double.NaN, TemperatureUnit.CELSIUS))
        assertEquals("--", WeatherFormat.wind(Double.POSITIVE_INFINITY, WindSpeedUnit.KPH))
        assertEquals("--", WeatherFormat.pressure(Double.NaN, PressureUnit.ATM))
        assertEquals("--", WeatherFormat.distance(Double.NEGATIVE_INFINITY, DistanceUnit.KM))
        assertEquals("--", WeatherFormat.precipitation(Double.NaN, PrecipitationUnit.CM))
    }

    @Test
    fun windConvertsFromKilometresPerHour() {
        assertEquals("10 km/h", WeatherFormat.wind(10.0, WindSpeedUnit.KPH))
        assertEquals("10 mph", WeatherFormat.wind(16.09344, WindSpeedUnit.MPH))
        assertEquals("1 m/s", WeatherFormat.wind(3.6, WindSpeedUnit.MPS))
        assertEquals("1 kn", WeatherFormat.wind(1.852, WindSpeedUnit.KNOTS))
    }

    @Test
    fun pressureReachesAtmospheresFromHectopascals() {
        assertEquals("1 atm", WeatherFormat.pressure(1013.25, PressureUnit.ATM))
        assertEquals("0.987 atm", WeatherFormat.pressure(1000.0, PressureUnit.ATM))
        assertEquals("1013 hPa", WeatherFormat.pressure(1013.25, PressureUnit.HPA))
        assertEquals("101.3 kPa", WeatherFormat.pressure(1013.25, PressureUnit.KPA))
        assertEquals("29.53 inHg", WeatherFormat.pressure(1000.0, PressureUnit.INHG))
        assertEquals("750 mmHg", WeatherFormat.pressure(1000.0, PressureUnit.MMHG))
    }

    @Test
    fun distanceAndPrecipitationUseTheirOwnUnits() {
        assertEquals("10.0 km", WeatherFormat.distance(10.0, DistanceUnit.KM))
        assertEquals("10.0 mi", WeatherFormat.distance(16.09344, DistanceUnit.MILES))
        assertEquals("1 cm", WeatherFormat.precipitation(10.0, PrecipitationUnit.CM))
        assertEquals("10.0 mm", WeatherFormat.precipitation(10.0, PrecipitationUnit.MM))
        assertEquals("1.00 in", WeatherFormat.precipitation(25.4, PrecipitationUnit.INCHES))
    }

    @Test
    fun trimDecimalsNeverLeavesADanglingPoint() {
        assertEquals("1", WeatherFormat.trimDecimals(1.0, 2))
        assertEquals("1.5", WeatherFormat.trimDecimals(1.5, 2))
        assertEquals("1.25", WeatherFormat.trimDecimals(1.25, 2))
        assertEquals("0", WeatherFormat.trimDecimals(0.0, 1))
        assertEquals("-3", WeatherFormat.trimDecimals(-3.0, 1))
    }
}
