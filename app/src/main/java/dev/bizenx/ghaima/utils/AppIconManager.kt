/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.utils

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.weather.WeatherRepository
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.model.WeatherSnapshot
import java.util.Calendar
import java.util.concurrent.atomic.AtomicInteger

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
    AURORA("aurora", "dev.bizenx.ghaima.LauncherAurora", R.drawable.app_icon_preview_aurora),
    SUNSET("sunset", "dev.bizenx.ghaima.LauncherSunset", R.drawable.app_icon_preview_sunset),
    STORM("storm", "dev.bizenx.ghaima.LauncherStorm", R.drawable.app_icon_preview_storm),
    OBSIDIAN("obsidian", "dev.bizenx.ghaima.LauncherObsidian", R.drawable.app_icon_preview_obsidian),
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
    AURORA("aurora", R.string.app_icon_aurora, AppIconVariant.AURORA),
    SUNSET("sunset", R.string.app_icon_sunset, AppIconVariant.SUNSET),
    STORM("storm", R.string.app_icon_storm, AppIconVariant.STORM),
    OBSIDIAN("obsidian", R.string.app_icon_obsidian, AppIconVariant.OBSIDIAN),
    ;

    companion object {
        fun fromId(id: String?): AppIconMode = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

object AppIconManager {

    private val startedActivities = AtomicInteger(0)

    @Volatile
    private var pendingVariant: AppIconVariant? = null

    fun attach(application: Application) {
        application.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                override fun onActivityStarted(activity: Activity) {
                    startedActivities.incrementAndGet()
                }

                override fun onActivityStopped(activity: Activity) {
                    val remaining = startedActivities.decrementAndGet().coerceAtLeast(0)
                    if (remaining == 0) {
                        startedActivities.set(0)
                        // Never switch launcher aliases during rotation/locale recreation.
                        if (!activity.isChangingConfigurations) {
                            flushPending(application)
                        }
                    }
                }

                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
                override fun onActivityResumed(activity: Activity) = Unit
                override fun onActivityPaused(activity: Activity) = Unit
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
                override fun onActivityDestroyed(activity: Activity) = Unit
            },
        )
    }

    fun isInForeground(): Boolean = startedActivities.get() > 0

    fun resolveVariant(snapshot: WeatherSnapshot?, nowMillis: Long = System.currentTimeMillis()): AppIconVariant {
        val isDay = snapshot?.isDay ?: run {
            val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
            hour in 6..18
        }
        if (!isDay) return AppIconVariant.NIGHT

        return when (snapshot?.condition) {
            WeatherCondition.THUNDERSTORM,
            WeatherCondition.HAIL,
            -> AppIconVariant.STORM

            WeatherCondition.DRIZZLE,
            WeatherCondition.RAIN,
            WeatherCondition.HEAVY_RAIN,
            WeatherCondition.SLEET,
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
        scheduleOrApply(context, target)
    }

    fun syncForWeather(context: Context, snapshot: WeatherSnapshot?) {
        val mode = AppIconMode.fromId(SettingsRepository(context).getAppIconMode())
        if (mode == AppIconMode.AUTO) {
            scheduleOrApply(context, resolveVariant(snapshot))
        }
    }

    /**
     * Switching a LAUNCHER activity-alias while an Activity is in the foreground causes many
     * Android launchers (MIUI/HyperOS, OneUI, ColorOS) to force-close the task and kick the user
     * back to the home screen. Defer the PackageManager switch until the app moves to background
     * (onActivityStopped), or apply immediately when already running in background (WorkManager).
     */
    private fun scheduleOrApply(context: Context, target: AppIconVariant) {
        if (isVariantActive(context, target)) {
            pendingVariant = null
            return
        }
        if (isInForeground()) {
            pendingVariant = target
        } else {
            pendingVariant = null
            applyVariant(context, target)
        }
    }

    fun flushPending(context: Context) {
        val target = pendingVariant ?: return
        pendingVariant = null
        applyVariant(context, target)
    }

    private fun isVariantActive(context: Context, target: AppIconVariant): Boolean {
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
        return targetActive && othersDisabled
    }

    fun applyVariant(context: Context, target: AppIconVariant) {
        if (isVariantActive(context, target)) return
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val pkg = appContext.packageName
        val targetComponent = ComponentName(pkg, target.aliasClassName)
        val others = AppIconVariant.entries.filter { it != target }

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
