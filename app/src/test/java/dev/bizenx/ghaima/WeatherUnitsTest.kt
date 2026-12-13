/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import dev.bizenx.ghaima.weather.DistanceUnit
import dev.bizenx.ghaima.weather.PrecipitationUnit
import dev.bizenx.ghaima.weather.PressureUnit
import dev.bizenx.ghaima.weather.TemperatureUnit
import dev.bizenx.ghaima.weather.WeatherUnits
import dev.bizenx.ghaima.weather.WindSpeedUnit
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The units follow the country, and the country is whatever the phone reports.
 *
 * This exists because the emulator cannot be made to report Egypt: it answers a US SIM and an empty
 * region no matter what is set, so a capture can only ever prove the imperial branch. The country
 * table itself is checkable here, and Egypt is the case the owner cares about.
 */
class WeatherUnitsTest {
    @Test
    fun egyptResolvesMetric() {
        assertEquals(TemperatureUnit.CELSIUS, WeatherUnits.systemTemperature("EG"))
        assertEquals(WindSpeedUnit.KPH, WeatherUnits.systemWind("EG"))
        assertEquals(PressureUnit.HPA, WeatherUnits.systemPressure("EG"))
        assertEquals(DistanceUnit.KM, WeatherUnits.systemDistance("EG"))
        assertEquals(PrecipitationUnit.MM, WeatherUnits.systemPrecipitation("EG"))
    }

    @Test
    fun theUnitedStatesResolvesImperial() {
        assertEquals(TemperatureUnit.FAHRENHEIT, WeatherUnits.systemTemperature("US"))
        assertEquals(WindSpeedUnit.MPH, WeatherUnits.systemWind("US"))
        assertEquals(PressureUnit.INHG, WeatherUnits.systemPressure("US"))
        assertEquals(DistanceUnit.MILES, WeatherUnits.systemDistance("US"))
        assertEquals(PrecipitationUnit.INCHES, WeatherUnits.systemPrecipitation("US"))
    }

    @Test
    fun theNeighboursOfEgyptAgreeWithIt() {
        listOf("SA", "AE", "LY", "SD", "JO").forEach { country ->
            assertEquals("$country temperature", TemperatureUnit.CELSIUS, WeatherUnits.systemTemperature(country))
            assertEquals("$country wind", WindSpeedUnit.KPH, WeatherUnits.systemWind(country))
            assertEquals("$country pressure", PressureUnit.HPA, WeatherUnits.systemPressure(country))
        }
    }

    @Test
    fun anUnknownCountryFallsBackToMetric() {
        assertEquals(TemperatureUnit.CELSIUS, WeatherUnits.systemTemperature(""))
        assertEquals(WindSpeedUnit.KPH, WeatherUnits.systemWind(""))
    }
}
