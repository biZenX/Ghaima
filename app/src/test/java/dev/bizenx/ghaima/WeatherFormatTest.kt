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
    /** Every reading is wrapped in bidi isolates; they are invisible, so the tests drop them. */
    private fun String.plain(): String = replace("\u2066", "").replace("\u2069", "")

    @Test
    fun celsiusKeepsTheRequestedDecimalsAndDropsTrailingZeros() {
        assertEquals("11°", WeatherFormat.temperature(11.0, TemperatureUnit.CELSIUS, 1).plain())
        assertEquals("11.5°", WeatherFormat.temperature(11.46, TemperatureUnit.CELSIUS, 1).plain())
        assertEquals("11.46°", WeatherFormat.temperature(11.456, TemperatureUnit.CELSIUS, 2).plain())
        assertEquals("11°", WeatherFormat.temperature(11.4, TemperatureUnit.CELSIUS, 0).plain())
        assertEquals("0°", WeatherFormat.temperature(0.0, TemperatureUnit.CELSIUS, 0).plain())
    }

    @Test
    fun temperatureIsAWholeNumberByDefault() {
        assertEquals("8°", WeatherFormat.temperature(8.3, TemperatureUnit.CELSIUS).plain())
        assertEquals("8°", WeatherFormat.temperature(8.4, TemperatureUnit.CELSIUS).plain())
        assertEquals("9°", WeatherFormat.temperature(8.5, TemperatureUnit.CELSIUS).plain())
        assertEquals("9°", WeatherFormat.temperature(8.7, TemperatureUnit.CELSIUS).plain())
        assertEquals("-8°", WeatherFormat.temperature(-8.4, TemperatureUnit.CELSIUS).plain())
        // roundToInt breaks a tie towards positive infinity, so -8.5 shows as -8, never -9 and never -8.5.
        assertEquals("-8°", WeatherFormat.temperature(-8.5, TemperatureUnit.CELSIUS).plain())
        assertEquals("-9°", WeatherFormat.temperature(-8.6, TemperatureUnit.CELSIUS).plain())
        // The picker still offers places, so the decimal path has to keep working.
        assertEquals("8.3°", WeatherFormat.temperature(8.3, TemperatureUnit.CELSIUS, 1).plain())
    }

    @Test
    fun theUnitsObjectDefaultsToWholeDegrees() {
        val scientific =
            dev.bizenx.ghaima.weather.WeatherUnits(
                temperature = TemperatureUnit.CELSIUS,
                wind = WindSpeedUnit.KPH,
                pressure = PressureUnit.ATM,
                distance = DistanceUnit.KM,
                precipitation = PrecipitationUnit.CM,
            )
        assertEquals("8°", scientific.temperature(8.3).plain())
        assertEquals("9°", scientific.temperature(8.5).plain())
        assertEquals("8.3°", scientific.copy(temperatureDecimals = 1).temperature(8.3).plain())
    }

    @Test
    fun fahrenheitConversionIsExactAtTheFixedPoints() {
        assertEquals("32°", WeatherFormat.temperature(0.0, TemperatureUnit.FAHRENHEIT, 0).plain())
        assertEquals("212°", WeatherFormat.temperature(100.0, TemperatureUnit.FAHRENHEIT, 0).plain())
        assertEquals("-40°", WeatherFormat.temperature(-40.0, TemperatureUnit.FAHRENHEIT, 0).plain())
        assertEquals("50°", WeatherFormat.temperature(10.0, TemperatureUnit.FAHRENHEIT, 0).plain())
    }

    @Test
    fun missingReadingsShowAPlaceholderInsteadOfGarbage() {
        assertEquals("--", WeatherFormat.temperature(Double.NaN, TemperatureUnit.CELSIUS).plain())
        assertEquals("--", WeatherFormat.wind(Double.POSITIVE_INFINITY, WindSpeedUnit.KPH).plain())
        assertEquals("--", WeatherFormat.pressure(Double.NaN, PressureUnit.ATM).plain())
        assertEquals("--", WeatherFormat.distance(Double.NEGATIVE_INFINITY, DistanceUnit.KM).plain())
        assertEquals("--", WeatherFormat.precipitation(Double.NaN, PrecipitationUnit.CM).plain())
    }

    @Test
    fun windConvertsFromKilometresPerHour() {
        assertEquals("10 km/h", WeatherFormat.wind(10.0, WindSpeedUnit.KPH).plain())
        assertEquals("10 mph", WeatherFormat.wind(16.09344, WindSpeedUnit.MPH).plain())
        assertEquals("1 m/s", WeatherFormat.wind(3.6, WindSpeedUnit.MPS).plain())
        assertEquals("1 kn", WeatherFormat.wind(1.852, WindSpeedUnit.KNOTS).plain())
    }

    @Test
    fun pressureReachesAtmospheresFromHectopascals() {
        assertEquals("1 atm", WeatherFormat.pressure(1013.25, PressureUnit.ATM).plain())
        assertEquals("0.987 atm", WeatherFormat.pressure(1000.0, PressureUnit.ATM).plain())
        assertEquals("1013 hPa", WeatherFormat.pressure(1013.25, PressureUnit.HPA).plain())
        assertEquals("101.3 kPa", WeatherFormat.pressure(1013.25, PressureUnit.KPA).plain())
        assertEquals("29.53 inHg", WeatherFormat.pressure(1000.0, PressureUnit.INHG).plain())
        assertEquals("750 mmHg", WeatherFormat.pressure(1000.0, PressureUnit.MMHG).plain())
    }

    @Test
    fun distanceAndPrecipitationUseTheirOwnUnits() {
        assertEquals("10.0 km", WeatherFormat.distance(10.0, DistanceUnit.KM).plain())
        assertEquals("10.0 mi", WeatherFormat.distance(16.09344, DistanceUnit.MILES).plain())
        assertEquals("1 cm", WeatherFormat.precipitation(10.0, PrecipitationUnit.CM).plain())
        assertEquals("10.0 mm", WeatherFormat.precipitation(10.0, PrecipitationUnit.MM).plain())
        assertEquals("1.00 in", WeatherFormat.precipitation(25.4, PrecipitationUnit.INCHES).plain())
    }

    @Test
    fun trimDecimalsNeverLeavesADanglingPoint() {
        assertEquals("1", WeatherFormat.trimDecimals(1.0, 2).plain())
        assertEquals("1.5", WeatherFormat.trimDecimals(1.5, 2).plain())
        assertEquals("1.25", WeatherFormat.trimDecimals(1.25, 2).plain())
        assertEquals("0", WeatherFormat.trimDecimals(0.0, 1).plain())
        assertEquals("-3", WeatherFormat.trimDecimals(-3.0, 1).plain())
    }
}
