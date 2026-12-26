/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.weather.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalGlanceId
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.ui.activities.WeatherActivity
import dev.bizenx.ghaima.ui.features.weather.displayCondition
import dev.bizenx.ghaima.weather.WeatherFormat
import dev.bizenx.ghaima.weather.WeatherIconStyle

/**
 * Compact Google Weather-inspired rounded Pill Widget showing live icon, temperature, and city.
 */
class PillWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, PillWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent {
            GlanceTheme {
                PillWidgetContent()
            }
        }
    }
}

@Composable
private fun PillWidgetContent() {
    val context = LocalContext.current
    val localized = AppLanguage.localized(context)
    val weather by WidgetHub.weather.collectAsState()
    val current = weather
    val snapshot = current?.snapshot
    val style = current?.style ?: WeatherIconStyle.fromId(SettingsRepository(context).getWeatherIconStyle())
    val units = current?.units ?: dev.bizenx.ghaima.weather.WeatherUnits.from(SettingsRepository(context))

    val temp = snapshot?.let { WeatherFormat.temperature(it.tempC, units.temperature) } ?: "--°"
    val subtitle = snapshot?.let { it.locationName.ifBlank { displayCondition(localized, it.condition, it.conditionText) } } ?: ""
    val iconRes = snapshot?.let { style.icon(it.condition, it.isDay) } ?: style.icon(dev.bizenx.ghaima.weather.WeatherIconSlot.PARTLY_CLOUDY_DAY)

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(40.dp)
            .background(ColorProvider(Color(0xE614233C)))
            .clickable(actionStartActivity<WeatherActivity>())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = null,
            colorFilter = if (style.tintable) ColorFilter.tint(ColorProvider(Color.White)) else null,
            modifier = GlanceModifier.size(34.dp),
        )
        Spacer(GlanceModifier.width(10.dp))
        Column(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = temp,
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = TextStyle(
                        color = ColorProvider(Color(0xB8E0ECFF)),
                        fontSize = 12.sp,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

class PillWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PillWidget()
}
