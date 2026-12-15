/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.widget.probe

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.ui.activities.WeatherActivity
import dev.bizenx.ghaima.weather.WeatherFormat
import dev.bizenx.ghaima.weather.model.WeatherCondition
import dev.bizenx.ghaima.weather.widget.WidgetTemperatureRenderer
import dev.bizenx.ghaima.ui.features.weather.conditionLabel
import dev.bizenx.ghaima.data.repository.AppLanguage

/**
 * A raw RemoteViews widget for the rain-loop study: the animated WebP is inflated by the launcher
 * from a layout that carries an `<animated-image>`, which is the mechanism already proven to animate
 * on this launcher. Glance cannot express it, so this sits beside the Glance widgets rather than
 * inside them. Debug only; nothing here reaches a release build.
 *
 * The text is drawn with the app's own renderers so it keeps the Arabic/Latin font split, and it is
 * refreshed only when the app pushes an update: updatePeriodMillis is 0 and no wake is scheduled, so
 * every frame of the rain comes from inside the launcher.
 */
class RainWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> manager.updateAppWidget(id, build(context, id, manager)) }
    }

    private fun build(context: Context, id: Int, manager: AppWidgetManager): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_rain)
        val options = manager.getAppWidgetOptions(id)
        val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160)
        val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140)
        val density = context.resources.displayMetrics.density
        val wide = widthDp > heightDp * 1.4f
        views.setImageViewResource(R.id.rain, if (wide) R.drawable.ghaima_rain_loop_4x2 else R.drawable.ghaima_rain_loop_2x2)

        val localized = AppLanguage.localized(context)
        val widthPx = (widthDp * density).toInt().coerceAtLeast(1)
        val heightPx = (heightDp * density).toInt().coerceAtLeast(1)
        val temperature = WeatherFormat.temperature(21.0, dev.bizenx.ghaima.weather.TemperatureUnit.CELSIUS)
        val subtitle = conditionLabel(localized, WeatherCondition.PARTLY_CLOUDY)
        views.setImageViewBitmap(
            R.id.temperature,
            WidgetTemperatureRenderer.render(context, temperature, widthPx, (heightPx * 0.55f).toInt(), Color.WHITE, shadow = false),
        )
        views.setImageViewBitmap(
            R.id.subtitle,
            WidgetTemperatureRenderer.renderText(
                context,
                subtitle,
                (heightDp * 0.11f) * density,
                widthPx,
                Color.WHITE,
                shadow = false,
            ),
        )
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, WeatherActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.rain_root, open)
        return views
    }
}
