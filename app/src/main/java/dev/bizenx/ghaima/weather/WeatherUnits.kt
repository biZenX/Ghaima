package dev.bizenx.ghaima.weather

import android.icu.util.LocaleData
import android.icu.util.ULocale
import androidx.core.text.util.LocalePreferences
import dev.bizenx.ghaima.data.repository.SettingsRepository

enum class TemperatureUnit(val id: String, val symbol: String) {
    CELSIUS("celsius", "°C"),
    FAHRENHEIT("fahrenheit", "°F"),
}

enum class WindSpeedUnit(val id: String, val symbol: String) {
    KPH("kph", "km/h"),
    MPH("mph", "mph"),
    MPS("mps", "m/s"),
    KNOTS("knots", "kn"),
}

enum class PressureUnit(val id: String, val symbol: String) {
    ATM("atm", "atm"),
    HPA("hpa", "hPa"),
    INHG("inhg", "inHg"),
    MMHG("mmhg", "mmHg"),
    KPA("kpa", "kPa"),
}

enum class DistanceUnit(val id: String, val symbol: String) {
    KM("km", "km"),
    MILES("mi", "mi"),
}

enum class PrecipitationUnit(val id: String, val symbol: String) {
    CM("cm", "cm"),
    MM("mm", "mm"),
    INCHES("in", "in"),
}

data class WeatherUnits(
    val temperature: TemperatureUnit,
    val wind: WindSpeedUnit,
    val pressure: PressureUnit,
    val distance: DistanceUnit,
    val precipitation: PrecipitationUnit,
    val temperatureDecimals: Int = 1,
) {
    /** A temperature with the user's decimal places applied. */
    fun temperature(celsius: Double): String = WeatherFormat.temperature(celsius, temperature, temperatureDecimals)

    companion object {
        /** The scientific preset: Celsius, km/h, atm, km, cm. It is the app default. */
        const val SCIENTIFIC = "scientific"

        fun scientificTemperature(): TemperatureUnit = TemperatureUnit.CELSIUS
        fun scientificWind(): WindSpeedUnit = WindSpeedUnit.KPH
        fun scientificPressure(): PressureUnit = PressureUnit.ATM
        fun scientificDistance(): DistanceUnit = DistanceUnit.KM
        fun scientificPrecipitation(): PrecipitationUnit = PrecipitationUnit.CM

        fun from(settings: SettingsRepository): WeatherUnits = WeatherUnits(
            temperature = resolve(settings.getWeatherUnits(), TemperatureUnit.entries, { it.id }, ::systemTemperature, ::scientificTemperature),
            wind = resolve(settings.getWindUnit(), WindSpeedUnit.entries, { it.id }, ::systemWind, ::scientificWind),
            pressure = resolve(settings.getPressureUnit(), PressureUnit.entries, { it.id }, ::systemPressure, ::scientificPressure),
            distance = resolve(settings.getDistanceUnit(), DistanceUnit.entries, { it.id }, ::systemDistance, ::scientificDistance),
            precipitation = resolve(settings.getPrecipitationUnit(), PrecipitationUnit.entries, { it.id }, ::systemPrecipitation, ::scientificPrecipitation),
            temperatureDecimals = settings.getTemperatureDecimals(),
        )

        // "scientific" is a real preset, "system" follows the device, and a stale stored value falls back to the preset.
        private fun <T> resolve(
            setting: String,
            options: List<T>,
            id: (T) -> String,
            system: () -> T,
            scientific: () -> T,
        ): T = when {
            setting == SCIENTIFIC -> scientific()
            setting == "system" -> system()
            else -> options.firstOrNull { id(it) == setting } ?: scientific()
        }

        private enum class Region { METRIC, UK, US }

        private fun region(): Region {
            val system = LocaleData.getMeasurementSystem(ULocale.forLocale(java.util.Locale.getDefault()))
            return when (system) {
                LocaleData.MeasurementSystem.US -> Region.US
                LocaleData.MeasurementSystem.UK -> Region.UK
                else -> Region.METRIC
            }
        }

        fun systemTemperature(): TemperatureUnit =
            if (LocalePreferences.getTemperatureUnit() == LocalePreferences.TemperatureUnit.FAHRENHEIT) {
                TemperatureUnit.FAHRENHEIT
            } else {
                TemperatureUnit.CELSIUS
            }

        fun systemWind(): WindSpeedUnit = if (region() == Region.METRIC) WindSpeedUnit.KPH else WindSpeedUnit.MPH

        fun systemPressure(): PressureUnit = if (region() == Region.US) PressureUnit.INHG else PressureUnit.HPA

        fun systemDistance(): DistanceUnit = if (region() == Region.METRIC) DistanceUnit.KM else DistanceUnit.MILES

        fun systemPrecipitation(): PrecipitationUnit = if (region() == Region.US) PrecipitationUnit.INCHES else PrecipitationUnit.MM
    }
}
