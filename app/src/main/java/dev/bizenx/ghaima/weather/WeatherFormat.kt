package dev.bizenx.ghaima.weather

import java.util.Locale
import kotlin.math.roundToInt

object WeatherFormat {
    private const val MISSING = "--"
    private const val KM_PER_MILE = 1.609344

    // A reading is one left-to-right run: without the isolates an Arabic paragraph puts the unit
    // before the number ("cm 0" instead of "0 cm"). They are invisible in left-to-right text.
    private fun isolate(text: String): String = "\u2066" + text + "\u2069"

    // Providers can leave values out or send NaN/infinity; show a placeholder instead of garbage.
    private inline fun format(value: Double, block: (Double) -> String): String =
        if (value.isFinite()) block(value) else MISSING

    fun temperature(celsius: Double, unit: TemperatureUnit, decimals: Int = 1): String = format(celsius) {
        val converted = when (unit) {
            TemperatureUnit.CELSIUS -> it
            TemperatureUnit.FAHRENHEIT -> it * 9.0 / 5.0 + 32.0
        }
        isolate(if (decimals <= 0) "${converted.roundToInt()}°" else "${trimDecimals(converted, decimals)}°")
    }

    /** One helper so every reading trims trailing zeros the same way. */
    fun trimDecimals(value: Double, decimals: Int): String {
        if (decimals <= 0) return value.roundToInt().toString()
        val text = "%.${decimals}f".format(Locale.US, value)
        return if (text.contains('.')) text.trimEnd('0').trimEnd('.') else text
    }

    fun wind(kph: Double, unit: WindSpeedUnit): String = format(kph) {
        val converted = when (unit) {
            WindSpeedUnit.KPH -> it
            WindSpeedUnit.MPH -> it / KM_PER_MILE
            WindSpeedUnit.MPS -> it / 3.6
            WindSpeedUnit.KNOTS -> it / 1.852
        }
        isolate("${converted.roundToInt()} ${unit.symbol}")
    }

    fun pressure(hpa: Double, unit: PressureUnit): String = format(hpa) {
        isolate(
            when (unit) {
                PressureUnit.ATM -> "${trimDecimals(it / 1013.25, 3)} atm"
                PressureUnit.HPA -> "${it.roundToInt()} hPa"
                PressureUnit.KPA -> "%.1f kPa".format(Locale.US, it / 10.0)
                PressureUnit.INHG -> "%.2f inHg".format(Locale.US, it * 0.02953)
                PressureUnit.MMHG -> "${(it * 0.750062).roundToInt()} mmHg"
            },
        )
    }

    fun distance(km: Double, unit: DistanceUnit): String = format(km) {
        isolate(
            when (unit) {
                DistanceUnit.KM -> "%.1f km".format(Locale.US, it)
                DistanceUnit.MILES -> "%.1f mi".format(Locale.US, it / KM_PER_MILE)
            },
        )
    }

    fun precipitation(mm: Double, unit: PrecipitationUnit): String = format(mm) {
        isolate(
            when (unit) {
                PrecipitationUnit.CM -> "${trimDecimals(it / 10.0, 1)} cm"
                PrecipitationUnit.MM -> "%.1f mm".format(Locale.US, it)
                PrecipitationUnit.INCHES -> "%.2f in".format(Locale.US, it / 25.4)
            },
        )
    }
}
