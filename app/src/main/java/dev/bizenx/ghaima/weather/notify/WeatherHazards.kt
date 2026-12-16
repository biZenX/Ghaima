/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: Notifications
 * File: WeatherHazards.kt
 * Description: The three weather interruptions the owner asked for: rain on its way, a heat wave,
 * and a dust storm. All three go through one gate, so quiet hours, the daily cap and the per-event
 * memory behave the same for each.
 */

package dev.bizenx.ghaima.weather.notify

import android.content.Context
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.weather.aqi.AqiData
import dev.bizenx.ghaima.weather.aqi.AqiRepository
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import java.util.Calendar

object WeatherHazards {
    /** One interruption, with the key that decides whether it has already been said. */
    private data class Alert(
        val key: String,
        val channel: String,
        val titleRes: Int,
        val textRes: Int,
        val textArg: String,
    )

    private const val PREFS = "hazard_alerts"
    private const val KEY_SENT = "sent"
    private const val KEY_COUNT_DAY = "count_day"
    private const val KEY_COUNT = "count"
    private const val ID_BASE = 3300

    /** At most this many interruptions a day, whatever is happening. */
    private const val DAILY_CAP = 3

    /** Nothing is posted inside these hours; the event is not lost, it is re-checked afterwards. */
    private const val QUIET_START_HOUR = 23
    private const val QUIET_END_HOUR = 7

    private const val HOUR_MS = 60 * 60_000L

    // Rain: inside the next hour, by chance or by amount.
    private const val RAIN_WINDOW_MS = 60 * 60_000L
    private const val RAIN_CHANCE = 40
    private const val RAIN_MM = 0.2
    private const val RAIN_HEAVY_MM = 2.5
    private const val RAIN_FLOOR_MS = 3 * HOUR_MS

    // Heat: today's maximum on its own, or well above the week it sits in.
    private const val HEAT_ABSOLUTE_C = 40.0
    private const val HEAT_ABOVE_MEAN_C = 5.0
    private const val HEAT_EARLIEST_HOUR = 8
    private const val HEAT_DAYS_BACK = 7

    // Dust: the air itself, or the visibility and wind that go with a blowing storm.
    private const val DUST_PM10 = 300.0
    private const val DUST_VISIBILITY_KM = 2.0
    private const val DUST_WIND_KPH = 30.0
    private const val DUST_FLOOR_MS = 4 * HOUR_MS

    /**
     * Checks the three and posts whichever are due. Safe to call after every refresh: everything
     * that would make a second notification redundant is decided here rather than by the caller.
     */
    suspend fun check(context: Context, snapshot: WeatherSnapshot, aqi: AqiData? = null) {
        if (!WeatherNotifications.canPost(context)) return
        val settings = SettingsRepository(context)
        val now = System.currentTimeMillis()
        val air = aqi ?: AqiRepository.cached() ?: runCatching { AqiRepository.current(context) }.getOrNull()

        // Most time-critical first: the daily cap should be spent on the rain he can still beat
        // home from, not on the third reminder about the same hot afternoon.
        rain(settings, snapshot, now)?.let { fire(context, snapshot, it, now, RAIN_FLOOR_MS) }
        dust(settings, snapshot, air, now)?.let { fire(context, snapshot, it, now, DUST_FLOOR_MS) }
        heat(settings, snapshot, now)?.let { fire(context, snapshot, it, now, 0L) }
    }

    private fun rain(settings: SettingsRepository, snapshot: WeatherSnapshot, now: Long): Alert? {
        if (!settings.isRainAlertEnabled()) return null
        val minutely = snapshot.extras?.minutely.orEmpty()
        val start = if (minutely.isNotEmpty()) {
            // Already wet: this is not a "rain is coming" moment.
            if (minutely.first().mm >= RAIN_MM && minutely.first().timeMillis <= now) return null
            minutely.firstOrNull { it.mm >= RAIN_MM && it.timeMillis - now in 0..RAIN_WINDOW_MS }?.timeMillis
        } else {
            snapshot.upcomingHours(now)
                .firstOrNull { hour ->
                    hour.timeMillis - now in 0..RAIN_WINDOW_MS &&
                        (hour.chanceOfRain >= RAIN_CHANCE || (hour.precipitationMm ?: 0.0) >= RAIN_MM)
                }
                ?.timeMillis
        } ?: return null
        val heavy = minutely.any { it.timeMillis in now..(now + RAIN_WINDOW_MS) && it.mm >= RAIN_HEAVY_MM } ||
            snapshot.upcomingHours(now).firstOrNull { it.timeMillis - now in 0..RAIN_WINDOW_MS }
                ?.let { (it.precipitationMm ?: 0.0) >= RAIN_HEAVY_MM } == true
        val minutes = ((start - now) / 60_000L).toInt().coerceIn(5, 60)
        return Alert(
            key = "rain:${start / RAIN_FLOOR_MS}",
            channel = WeatherNotifications.CHANNEL_HAZARD,
            titleRes = R.string.hazard_rain_title,
            textRes = if (heavy) R.string.hazard_rain_heavy else R.string.hazard_rain_light,
            textArg = minutes.toString(),
        )
    }

    private fun heat(settings: SettingsRepository, snapshot: WeatherSnapshot, now: Long): Alert? {
        if (!settings.isHeatAlertEnabled()) return null
        if (Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY) < HEAT_EARLIEST_HOUR) return null
        val high = snapshot.todayHighC(now)
        val past = snapshot.upcomingDays(now)
            .filter { it.dayMillis < dayStart(now) }
            .takeLast(HEAT_DAYS_BACK)
            .map { it.highC }
        val mean = if (past.size >= 3) past.average() else null
        val wave = high >= HEAT_ABSOLUTE_C || (mean != null && high - mean >= HEAT_ABOVE_MEAN_C)
        if (!wave) return null
        val unit = dev.bizenx.ghaima.weather.WeatherUnits.from(settings)
        return Alert(
            key = "heat:${dayStart(now)}",
            channel = WeatherNotifications.CHANNEL_HAZARD,
            titleRes = R.string.hazard_heat_title,
            textRes = R.string.hazard_heat_text,
            textArg = dev.bizenx.ghaima.weather.WeatherFormat.temperature(high, unit.temperature),
        )
    }

    private fun dust(settings: SettingsRepository, snapshot: WeatherSnapshot, air: AqiData?, now: Long): Alert? {
        if (!settings.isDustAlertEnabled()) return null
        val pm10 = air?.pm10 ?: air?.dust
        val blowing = (snapshot.extras?.visibilityKm ?: Double.MAX_VALUE) < DUST_VISIBILITY_KM &&
            snapshot.windKph >= DUST_WIND_KPH
        val dusty = (pm10 != null && pm10 >= DUST_PM10) || blowing
        if (!dusty) return null
        return Alert(
            key = "dust:${now / DUST_FLOOR_MS}",
            channel = WeatherNotifications.CHANNEL_HAZARD,
            titleRes = R.string.hazard_dust_title,
            textRes = R.string.hazard_dust_text,
            textArg = "",
        )
    }

    /**
     * The gate: quiet hours, the daily cap, and whether this event has already been announced.
     * A suppressed alert is not recorded, so the next refresh decides again on fresh numbers
     * instead of replaying weather that has moved on.
     */
    private fun fire(context: Context, snapshot: WeatherSnapshot, alert: Alert, now: Long, floorMs: Long) {
        if (isQuiet(now)) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val sent = prefs.getStringSet(KEY_SENT, emptySet()).orEmpty()
        val already = sent.any { entry ->
            val key = entry.substringBefore('@')
            val at = entry.substringAfter('@', "0").toLongOrNull() ?: 0L
            key == alert.key && (floorMs == 0L || at > now - floorMs)
        }
        if (already) return

        val today = dayStart(now)
        val counted = if (prefs.getLong(KEY_COUNT_DAY, 0L) == today) prefs.getInt(KEY_COUNT, 0) else 0
        if (counted >= DAILY_CAP) return

        val title = context.getString(R.string.hazard_title_with_place, context.getString(alert.titleRes), snapshot.locationName)
        val text = if (alert.textArg.isEmpty()) {
            context.getString(alert.textRes)
        } else {
            context.getString(alert.textRes, alert.textArg)
        }
        if (!WeatherNotifications.postHazard(context, ID_BASE + alert.key.hashCode().and(0xffff), alert.channel, title, text)) return

        val kept = sent.filter { entry -> (entry.substringAfter('@', "0").toLongOrNull() ?: 0L) > now - 7 * 24 * HOUR_MS }
        prefs.edit()
            .putStringSet(KEY_SENT, (kept + "${alert.key}@$now").toSet())
            .putLong(KEY_COUNT_DAY, today)
            .putInt(KEY_COUNT, counted + 1)
            .apply()
    }

    private fun isQuiet(now: Long): Boolean {
        val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return hour >= QUIET_START_HOUR || hour < QUIET_END_HOUR
    }

    private fun dayStart(millis: Long): Long =
        (Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }).timeInMillis
}
