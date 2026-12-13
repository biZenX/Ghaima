package dev.bizenx.ghaima.weather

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
    val temperatureDecimals: Int = 0,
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

        fun from(settings: SettingsRepository): WeatherUnits {
            val country = settings.deviceCountryIso()
            return WeatherUnits(
                temperature = resolve(settings.getWeatherUnits(), TemperatureUnit.entries, { it.id }, { systemTemperature(country) }, ::scientificTemperature),
                wind = resolve(settings.getWindUnit(), WindSpeedUnit.entries, { it.id }, { systemWind(country) }, ::scientificWind),
                pressure = resolve(settings.getPressureUnit(), PressureUnit.entries, { it.id }, { systemPressure(country) }, ::scientificPressure),
                distance = resolve(settings.getDistanceUnit(), DistanceUnit.entries, { it.id }, { systemDistance(country) }, ::scientificDistance),
                precipitation = resolve(settings.getPrecipitationUnit(), PrecipitationUnit.entries, { it.id }, { systemPrecipitation(country) }, ::scientificPrecipitation),
                temperatureDecimals = settings.getTemperatureDecimals(),
            )
        }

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

        /**
         * Units follow the country, not the language. A phone set to English (US) in Egypt is still
         * an Egyptian phone, and reading Fahrenheit there is wrong; only the countries that really
         * use the imperial set get it.
         */
        private fun region(country: String): Region = when (country.uppercase(java.util.Locale.ROOT)) {
            "US", "PR", "GU", "VI", "AS", "MP" -> Region.US
            "GB" -> Region.UK
            else -> Region.METRIC
        }

        fun systemTemperature(country: String): TemperatureUnit =
            if (region(country) == Region.US) TemperatureUnit.FAHRENHEIT else TemperatureUnit.CELSIUS

        fun systemWind(country: String): WindSpeedUnit =
            if (region(country) == Region.METRIC) WindSpeedUnit.KPH else WindSpeedUnit.MPH

        fun systemPressure(country: String): PressureUnit =
            if (region(country) == Region.US) PressureUnit.INHG else PressureUnit.HPA

        fun systemDistance(country: String): DistanceUnit =
            if (region(country) == Region.METRIC) DistanceUnit.KM else DistanceUnit.MILES

        fun systemPrecipitation(country: String): PrecipitationUnit =
            if (region(country) == Region.US) PrecipitationUnit.INCHES else PrecipitationUnit.MM
    }
}
