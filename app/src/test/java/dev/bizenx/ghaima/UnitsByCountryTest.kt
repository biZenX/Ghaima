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
 * Units follow the country, not the language. An Egyptian phone set to English (US) was reading
 * Fahrenheit, miles and inches because the "system" set came from the locale, so the mapping is
 * pinned per country here.
 */
class UnitsByCountryTest {
    @Test
    fun egyptGetsTheMetricSet() {
        assertEquals(TemperatureUnit.CELSIUS, WeatherUnits.systemTemperature("EG"))
        assertEquals(WindSpeedUnit.KPH, WeatherUnits.systemWind("EG"))
        assertEquals(PressureUnit.HPA, WeatherUnits.systemPressure("EG"))
        assertEquals(DistanceUnit.KM, WeatherUnits.systemDistance("EG"))
        assertEquals(PrecipitationUnit.MM, WeatherUnits.systemPrecipitation("EG"))
    }

    @Test
    fun theCountryIsReadWhateverItsCase() {
        assertEquals(TemperatureUnit.CELSIUS, WeatherUnits.systemTemperature("eg"))
        assertEquals(PressureUnit.HPA, WeatherUnits.systemPressure("eg"))
    }

    @Test
    fun theUnitedStatesKeepsItsOwnSet() {
        assertEquals(TemperatureUnit.FAHRENHEIT, WeatherUnits.systemTemperature("US"))
        assertEquals(WindSpeedUnit.MPH, WeatherUnits.systemWind("US"))
        assertEquals(PressureUnit.INHG, WeatherUnits.systemPressure("US"))
        assertEquals(DistanceUnit.MILES, WeatherUnits.systemDistance("US"))
        assertEquals(PrecipitationUnit.INCHES, WeatherUnits.systemPrecipitation("US"))
    }

    @Test
    fun britainKeepsMilesAndMphButNotFahrenheit() {
        assertEquals(TemperatureUnit.CELSIUS, WeatherUnits.systemTemperature("GB"))
        assertEquals(WindSpeedUnit.MPH, WeatherUnits.systemWind("GB"))
        assertEquals(PressureUnit.HPA, WeatherUnits.systemPressure("GB"))
        assertEquals(DistanceUnit.MILES, WeatherUnits.systemDistance("GB"))
        assertEquals(PrecipitationUnit.MM, WeatherUnits.systemPrecipitation("GB"))
    }

    @Test
    fun aCountryWeDoNotKnowFallsBackToMetric() {
        for (country in listOf("", "ZZ", "DE", "SA")) {
            assertEquals(country, TemperatureUnit.CELSIUS, WeatherUnits.systemTemperature(country))
            assertEquals(country, PressureUnit.HPA, WeatherUnits.systemPressure(country))
            assertEquals(country, PrecipitationUnit.MM, WeatherUnits.systemPrecipitation(country))
        }
    }

    @Test
    fun theScientificPresetStaysItsOwnSet() {
        assertEquals(TemperatureUnit.CELSIUS, WeatherUnits.scientificTemperature())
        assertEquals(WindSpeedUnit.KPH, WeatherUnits.scientificWind())
        assertEquals(PressureUnit.ATM, WeatherUnits.scientificPressure())
        assertEquals(DistanceUnit.KM, WeatherUnits.scientificDistance())
        assertEquals(PrecipitationUnit.CM, WeatherUnits.scientificPrecipitation())
    }
}
