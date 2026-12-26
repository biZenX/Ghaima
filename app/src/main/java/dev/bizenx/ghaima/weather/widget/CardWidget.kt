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
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.ui.activities.WeatherActivity
import dev.bizenx.ghaima.ui.features.weather.displayCondition
import dev.bizenx.ghaima.weather.WeatherFormat
import dev.bizenx.ghaima.weather.WeatherIconSlot
import dev.bizenx.ghaima.weather.WeatherIconStyle
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Expressive Google Weather-inspired Card Widget showing current temp, H/L, condition, and next 4 hours.
 */
class CardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, CardWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent {
            GlanceTheme {
                CardWidgetContent()
            }
        }
    }
}

@Composable
private fun CardWidgetContent() {
    val context = LocalContext.current
    val localized = AppLanguage.localized(context)
    val weather by WidgetHub.weather.collectAsState()
    val current = weather
    val snapshot = current?.snapshot
    val style = current?.style ?: WeatherIconStyle.fromId(SettingsRepository(context).getWeatherIconStyle())
    val units = current?.units ?: dev.bizenx.ghaima.weather.WeatherUnits.from(SettingsRepository(context))
    val locale = AppLanguage.locale(AppLanguage.state.value)
    val hourFmt = SimpleDateFormat("ha", locale)

    val temp = snapshot?.let { WeatherFormat.temperature(it.tempC, units.temperature) } ?: "--°"
    val city = snapshot?.locationName.orEmpty()
    val cond = snapshot?.let { displayCondition(localized, it.condition, it.conditionText) }.orEmpty()
    val hiLo = snapshot?.let {
        "${WeatherFormat.temperature(it.todayHighC(), units.temperature)} / ${WeatherFormat.temperature(it.todayLowC(), units.temperature)}"
    }.orEmpty()
    val iconRes = snapshot?.let { style.icon(it.condition, it.isDay) } ?: style.icon(WeatherIconSlot.PARTLY_CLOUDY_DAY)
    val nextHours = snapshot?.upcomingHours()?.take(4).orEmpty()

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .background(ColorProvider(Color(0xEB13223A)))
            .clickable(actionStartActivity<WeatherActivity>())
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                if (city.isNotBlank()) {
                    Text(
                        text = city,
                        style = TextStyle(color = ColorProvider(Color(0xC8DCEBFF)), fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        maxLines = 1,
                    )
                }
                Text(
                    text = temp,
                    style = TextStyle(color = ColorProvider(Color.White), fontSize = 32.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Image(
                    provider = ImageProvider(iconRes),
                    contentDescription = null,
                    colorFilter = if (style.tintable) ColorFilter.tint(ColorProvider(Color.White)) else null,
                    modifier = GlanceModifier.size(36.dp),
                )
                if (cond.isNotBlank()) {
                    Text(
                        text = cond,
                        style = TextStyle(color = ColorProvider(Color(0xD8E8F1FF)), fontSize = 12.sp),
                        maxLines = 1,
                    )
                }
                if (hiLo.isNotBlank()) {
                    Text(
                        text = hiLo,
                        style = TextStyle(color = ColorProvider(Color(0xA8C8DCFF)), fontSize = 11.sp),
                        maxLines = 1,
                    )
                }
            }
        }

        if (nextHours.isNotEmpty()) {
            Spacer(GlanceModifier.height(10.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                nextHours.forEach { hr ->
                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = hourFmt.format(Date(hr.timeMillis)),
                            style = TextStyle(color = ColorProvider(Color(0xA8C8DCFF)), fontSize = 11.sp),
                            maxLines = 1,
                        )
                        Image(
                            provider = ImageProvider(style.icon(hr.condition, hr.isDay)),
                            contentDescription = null,
                            colorFilter = if (style.tintable) ColorFilter.tint(ColorProvider(Color.White)) else null,
                            modifier = GlanceModifier.size(22.dp).padding(vertical = 2.dp),
                        )
                        Text(
                            text = WeatherFormat.temperature(hr.tempC, units.temperature),
                            style = TextStyle(color = ColorProvider(Color.White), fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

class CardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CardWidget()
}
