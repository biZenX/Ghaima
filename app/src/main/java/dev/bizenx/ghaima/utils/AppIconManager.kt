/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.weather.WeatherRepository
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import java.util.Calendar

enum class AppIconVariant(
    val id: String,
    val aliasClassName: String,
    @DrawableRes val previewRes: Int,
) {
    DEFAULT("default", "dev.bizenx.ghaima.LauncherDay", R.drawable.app_icon_preview_default),
    DAY("day", "dev.bizenx.ghaima.LauncherSunny", R.drawable.app_icon_preview_day),
    CLOUDY("cloudy", "dev.bizenx.ghaima.LauncherCloudy", R.drawable.app_icon_preview_cloudy),
    RAIN("rain", "dev.bizenx.ghaima.LauncherRain", R.drawable.app_icon_preview_rain),
    NIGHT("night", "dev.bizenx.ghaima.LauncherNight", R.drawable.app_icon_preview_night),
}

enum class AppIconMode(
    val id: String,
    @StringRes val labelRes: Int,
    val fixedVariant: AppIconVariant?,
) {
    DEFAULT("default", R.string.app_icon_default, AppIconVariant.DEFAULT),
    AUTO("auto", R.string.app_icon_auto, null),
    DAY("day", R.string.app_icon_day, AppIconVariant.DAY),
    CLOUDY("cloudy", R.string.app_icon_cloudy, AppIconVariant.CLOUDY),
    RAIN("rain", R.string.app_icon_rain, AppIconVariant.RAIN),
    NIGHT("night", R.string.app_icon_night, AppIconVariant.NIGHT),
    ;

    companion object {
        fun fromId(id: String?): AppIconMode = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

object AppIconManager {

    fun resolveVariant(snapshot: WeatherSnapshot?, nowMillis: Long = System.currentTimeMillis()): AppIconVariant {
        val isDay = snapshot?.isDay ?: run {
            val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
            hour in 6..18
        }
        if (!isDay) return AppIconVariant.NIGHT

        return when (snapshot?.condition) {
            WeatherCondition.DRIZZLE,
            WeatherCondition.RAIN,
            WeatherCondition.HEAVY_RAIN,
            WeatherCondition.SLEET,
            WeatherCondition.THUNDERSTORM,
            WeatherCondition.HAIL,
            -> AppIconVariant.RAIN

            WeatherCondition.CLOUDY,
            WeatherCondition.FOG,
            WeatherCondition.SNOW,
            -> AppIconVariant.CLOUDY

            WeatherCondition.CLEAR,
            WeatherCondition.PARTLY_CLOUDY,
            WeatherCondition.UNKNOWN,
            null,
            -> AppIconVariant.DAY
        }
    }

    fun applyMode(context: Context, mode: AppIconMode, snapshot: WeatherSnapshot? = WeatherRepository.state.value.snapshot) {
        val target = mode.fixedVariant ?: resolveVariant(snapshot)
        applyVariant(context, target)
    }

    fun syncForWeather(context: Context, snapshot: WeatherSnapshot?) {
        val mode = AppIconMode.fromId(SettingsRepository(context).getAppIconMode())
        if (mode == AppIconMode.AUTO) {
            applyVariant(context, resolveVariant(snapshot))
        }
    }

    fun applyVariant(context: Context, target: AppIconVariant) {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val pkg = appContext.packageName

        val targetComponent = ComponentName(pkg, target.aliasClassName)
        val others = AppIconVariant.entries.filter { it != target }

        val targetState = pm.getComponentEnabledSetting(targetComponent)
        val targetActive = targetState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
            (target == AppIconVariant.DEFAULT && targetState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)

        val othersDisabled = others.all { other ->
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, other.aliasClassName))
            state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                (other != AppIconVariant.DEFAULT && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        }

        if (targetActive && othersDisabled) return

        // Enable target FIRST so the launcher never sees zero active MAIN/LAUNCHER aliases.
        pm.setComponentEnabledSetting(
            targetComponent,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        others.forEach { other ->
            pm.setComponentEnabledSetting(
                ComponentName(pkg, other.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
