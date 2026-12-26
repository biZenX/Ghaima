package dev.bizenx.ghaima.ui.features.weather

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import java.util.Calendar

class WeatherPalette(
    val glow: Color,
    val glowSecondary: Color,
    val accent: Color,
    val base: Color = Color.Black,
    val card: Color = Color.White.copy(alpha = 0.09f),
    val onBase: Color = Color.White,
    val onBaseMuted: Color = Color.White.copy(alpha = 0.66f),
) {
    private enum class Phase(val sky: Color, val skyLow: Color, val accent: Color) {
        NIGHT(Color(0xFF16224A), Color(0xFF0C1734), Color(0xFFB8C4FF)),
        DAWN(Color(0xFF4A3470), Color(0xFF8A4B5E), Color(0xFFFFB38A)),
        DAY(Color(0xFF14609F), Color(0xFF0C3C66), Color(0xFFFFD166)),
        DUSK(Color(0xFF5B2B66), Color(0xFF9A4A3C), Color(0xFFFF9E80)),
    }

    private class Tint(val color: Color, val accent: Color, val amount: Float)

    companion object {
        val Neutral = WeatherPalette(Color(0xFF1E1E1E), Color(0xFF121212), Color.White)

        private const val TWILIGHT_MS = 50 * 60_000L

        fun from(
            snapshot: WeatherSnapshot?,
            now: Long,
            override: String? = null,
            lightTheme: Boolean = false,
            solidCards: Boolean = false,
            accentOverride: Color? = null,
        ): WeatherPalette {
            val basePalette = if (snapshot == null) {
                Neutral
            } else {
                val phase = when (override) {
                    "dawn" -> Phase.DAWN
                    "day" -> Phase.DAY
                    "dusk" -> Phase.DUSK
                    "night" -> Phase.NIGHT
                    else -> phaseFor(snapshot, now)
                }
                val tint = tintFor(snapshot.condition)
                val glow = lerp(phase.sky, tint.color, tint.amount)
                val secondary = lerp(phase.skyLow, lerp(tint.color, Color.Black, 0.45f), tint.amount)
                val accent = lerp(phase.accent, tint.accent, tint.amount * 0.7f)
                WeatherPalette(glow, secondary, accent)
            }
            val resolvedAccent = accentOverride ?: basePalette.accent
            if (lightTheme) {
                val lightGlow = lerp(basePalette.glow, Color(0xFFD8ECFF), 0.58f)
                val lightSecondary = lerp(basePalette.glowSecondary, Color(0xFFEFF5FC), 0.72f)
                val lightBase = Color(0xFFF3F6FB)
                val lightCard = if (solidCards) Color(0xFFFFFFFF) else Color.White.copy(alpha = 0.76f)
                val lightOnBase = Color(0xFF101824)
                val lightOnBaseMuted = Color(0xFF42526B)
                val lightAccent = accentOverride ?: lerp(basePalette.glow, Color(0xFF0057C2), 0.45f)
                return WeatherPalette(
                    glow = lightGlow,
                    glowSecondary = lightSecondary,
                    accent = lightAccent,
                    base = lightBase,
                    card = lightCard,
                    onBase = lightOnBase,
                    onBaseMuted = lightOnBaseMuted,
                )
            }
            val darkCard = if (solidCards) Color(0xFF161C27) else basePalette.card
            return WeatherPalette(
                glow = basePalette.glow,
                glowSecondary = basePalette.glowSecondary,
                accent = resolvedAccent,
                base = basePalette.base,
                card = darkCard,
                onBase = basePalette.onBase,
                onBaseMuted = basePalette.onBaseMuted,
            )
        }

        private fun phaseFor(snapshot: WeatherSnapshot, now: Long): Phase {
            // The sky body and this palette have to agree, or the page shows a moon over a daytime
            // blue. skyState is the same computation the sky itself uses, so the phase comes from it
            // first and the sun-time guesswork below is only the fallback.
            skyState(snapshot, now)?.let { (t, isSun) ->
                return when {
                    isSun && t < 0.08f -> Phase.DAWN
                    isSun && t > 0.92f -> Phase.DUSK
                    isSun -> Phase.DAY
                    t > 0.94f -> Phase.DUSK
                    t < 0.06f -> Phase.DAWN
                    else -> Phase.NIGHT
                }
            }
            // The day's own sun times first: extras are not filled by every provider, and the
            // hour-bucket fallback below reads the phone's clock, not the place's.
            val today = snapshot.daily.orEmpty().lastOrNull { it.dayMillis <= now }
            val rise = today?.sunriseMillis ?: snapshot.extras?.sunriseMillis
            val set = today?.sunsetMillis ?: snapshot.extras?.sunsetMillis
            if (rise != null && set != null) {
                val day = 24 * 60 * 60_000L
                val shift = Math.floorDiv(now - rise, day) * day
                val r = rise + shift
                val s = set + shift
                return when {
                    now in (r - TWILIGHT_MS)..(r + TWILIGHT_MS) -> Phase.DAWN
                    now in (s - TWILIGHT_MS)..(s + TWILIGHT_MS) -> Phase.DUSK
                    now in r..s -> Phase.DAY
                    else -> Phase.NIGHT
                }
            }
            val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
            return when {
                !snapshot.isDayAt(now) -> Phase.NIGHT
                hour in 5..7 -> Phase.DAWN
                hour in 17..19 -> Phase.DUSK
                else -> Phase.DAY
            }
        }

        private fun tintFor(condition: WeatherCondition): Tint = when (condition) {
            WeatherCondition.CLEAR -> Tint(Color(0xFF14609F), Color(0xFFFFD166), 0f)
            WeatherCondition.PARTLY_CLOUDY -> Tint(Color(0xFF3B5A75), Color(0xFFFFE0A0), 0.25f)
            WeatherCondition.CLOUDY -> Tint(Color(0xFF3A434D), Color(0xFFB0BEC5), 0.6f)
            WeatherCondition.FOG -> Tint(Color(0xFF424A50), Color(0xFFCFD8DC), 0.7f)
            WeatherCondition.DRIZZLE -> Tint(Color(0xFF22384A), Color(0xFF7CC4FF), 0.55f)
            WeatherCondition.RAIN -> Tint(Color(0xFF1C3145), Color(0xFF6EC1FF), 0.65f)
            WeatherCondition.HEAVY_RAIN -> Tint(Color(0xFF142234), Color(0xFF4FA3E3), 0.75f)
            WeatherCondition.SLEET -> Tint(Color(0xFF2B3A4A), Color(0xFFBBD9F2), 0.65f)
            WeatherCondition.SNOW -> Tint(Color(0xFF3A4C60), Color(0xFFDCEBFF), 0.6f)
            WeatherCondition.HAIL -> Tint(Color(0xFF26343F), Color(0xFFB7D4EA), 0.7f)
            WeatherCondition.THUNDERSTORM -> Tint(Color(0xFF281E45), Color(0xFFFFE066), 0.8f)
            WeatherCondition.UNKNOWN -> Tint(Color(0xFF2A2A2A), Color.White, 0.5f)
        }
    }
}

@Composable
fun animatedPalette(target: WeatherPalette): WeatherPalette {
    val glow by animateColorAsState(target.glow, tween(900), label = "weatherGlow")
    val secondary by animateColorAsState(target.glowSecondary, tween(900), label = "weatherGlowSecondary")
    val accent by animateColorAsState(target.accent, tween(900), label = "weatherAccent")
    return WeatherPalette(glow, secondary, accent, target.base, target.card, target.onBase, target.onBaseMuted)
}
