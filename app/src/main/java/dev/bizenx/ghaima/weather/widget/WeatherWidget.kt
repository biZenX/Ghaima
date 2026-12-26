package dev.bizenx.ghaima.weather.widget

import dev.bizenx.ghaima.ui.features.weather.conditionLabel
import dev.bizenx.ghaima.ui.features.weather.displayCondition
import dev.bizenx.ghaima.weather.model.WeatherCondition
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalGlanceId
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.unit.ColorProvider
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.weather.WeatherFormat
import dev.bizenx.ghaima.weather.WeatherIconSlot
import dev.bizenx.ghaima.weather.WeatherIconStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WeatherWidget : GlanceAppWidget() {
    // Exact gives us the real size on every resize, so the temperature is redrawn to fit rather than picked from presets.
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, WeatherWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent {
            GlanceTheme {
                WeatherWidgetRoot()
            }
        }
    }

    // Android 15+ asks for this when it shows the widget picker; it follows the chosen icon style.
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val style = WeatherIconStyle.fromId(SettingsRepository(context).getWeatherIconStyle())
        val icon = style.icon(WeatherIconSlot.PARTLY_CLOUDY_DAY)
        // What the preview actually resolved, printed once: the preview's condition line came out in
        // the phone's language even with the app set to Arabic, and this says which of the two inputs
        // was wrong rather than guessing between them.
        val localized = AppLanguage.localized(context)
        android.util.Log.d(
            "GhaimaWidgetPreview",
            "state=${AppLanguage.state.value} phone=${context.resources.configuration.locales[0]} " +
                "wrapped=${localized.resources.configuration.locales[0]} " +
                "label=${conditionLabel(localized, WeatherCondition.PARTLY_CLOUDY)}",
        )
        provideContent {
            GlanceTheme {
                WeatherWidgetContent(
                    temperature = "21°",
                    subtitle = conditionLabel(AppLanguage.localized(context), WeatherCondition.PARTLY_CLOUDY),
                    icon = icon,
                    tintable = style.tintable,
                    mode = WidgetBackground.NONE,
                    weather = null,
                    background = GlanceModifier.background(ColorProvider(Color(0xFF14609F))).cornerRadius(WIDGET_CORNER),
                )
            }
        }
    }
}

class WeatherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val store = WidgetConfigStore(context)
        appWidgetIds.forEach { store.remove(it) }
    }
}

@Composable
private fun WeatherWidgetRoot() {
    val context = LocalContext.current
    val glanceId = LocalGlanceId.current
    val weather by WidgetHub.weather.collectAsState()
    val revision by WidgetHub.revision.collectAsState()
    val mode = remember(revision) { WidgetConfigStore(context).background(GlanceAppWidgetManager(context).getAppWidgetId(glanceId)) }
    val forecast = remember(revision) { WidgetConfigStore(context).forecast(GlanceAppWidgetManager(context).getAppWidgetId(glanceId)) }
    val spacing = remember(revision, mode) { resolveSpacing(context, GlanceAppWidgetManager(context).getAppWidgetId(glanceId), mode) }
    val current = weather ?: return
    val snapshot = current.snapshot
    val temperature = snapshot?.let { WeatherFormat.temperature(it.tempC, current.units.temperature) } ?: "--°"
    val subtitle = snapshot?.let { displayCondition(context, it.condition, it.conditionText) } ?: context.getString(R.string.widget_weather_empty)
    val icon = snapshot?.let { current.style.icon(it.condition, it.isDay) } ?: current.style.icon(WeatherIconSlot.CLOUDY)
    val items = remember(current, forecast) {
        when (forecast) {
            WidgetForecast.HOURLY -> hourlyItems(context, current)
            WidgetForecast.DAILY -> dailyItems(context, current)
            WidgetForecast.OFF -> emptyList()
        }
    }
    WeatherWidgetContent(temperature, subtitle, icon, current.style.tintable, mode, current, items, spacing)
}

@Composable
private fun WeatherWidgetContent(
    temperature: String,
    subtitle: String,
    icon: Int,
    tintable: Boolean,
    mode: WidgetBackground,
    weather: WidgetWeather?,
    forecastItems: List<ForecastItem> = emptyList(),
    spacing: Dp = widgetPadding(mode),
    background: GlanceModifier = GlanceModifier,
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val resources = context.resources
    val density = resources.displayMetrics.density
    val textColor = widgetTextColor(mode)
    val textArgb = WIDGET_TEXT_ARGB
    
    val shadow = mode == WidgetBackground.NONE
    val padding = spacing
    
    val sectionGap = spacing * 0.5f
    // The forecast row only appears once the widget is tall enough to hold it alongside the temperature.
    val showForecast = forecastItems.isNotEmpty() && size.height >= 100.dp
    val forecastHeight = if (showForecast) (size.height * 0.36f).coerceIn(56.dp, 120.dp) else 0.dp
    val forecastGap = if (showForecast) sectionGap else 0.dp
    val topHeight = size.height - padding * 2 - forecastHeight - forecastGap
    val showSubtitle = topHeight >= 72.dp
    val subtitleHeight = if (showSubtitle) (topHeight * 0.2f).coerceIn(24.dp, 34.dp) else 0.dp
    val subtitleGap = if (showSubtitle) sectionGap else 0.dp
    val iconSize = subtitleHeight * 0.7f
    val tempWidth = ((size.width - padding * 2).value * density).toInt().coerceAtLeast(1)
    val tempHeight = ((topHeight - subtitleHeight - subtitleGap).value * density).toInt().coerceAtLeast(1)
    val bitmap = remember(temperature, tempWidth, tempHeight, textArgb, shadow) {
        WidgetTemperatureRenderer.render(context, temperature, tempWidth, tempHeight, textArgb, shadow = shadow)
    }
    val subtitleSp = (subtitleHeight.value * 0.5f).coerceIn(11f, 16f)
    val subtitleMaxWidth = ((size.width - padding * 2 - iconSize - 6.dp).value * density).toInt()
    val subtitleBitmap = remember(subtitle, subtitleSp, subtitleMaxWidth, textArgb, shadow) {
        WidgetTemperatureRenderer.renderText(
            context, subtitle, subtitleSp * density * resources.configuration.fontScale, subtitleMaxWidth, textArgb, shadow = shadow,
        )
    }
    WidgetSurface(mode, weather, background) {
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = temperature,
                contentScale = ContentScale.Fit,
                colorFilter = widgetTextTint(mode),
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
            )
            if (showSubtitle) {
                Spacer(GlanceModifier.height(subtitleGap))
                Row(
                    modifier = GlanceModifier.fillMaxWidth().height(subtitleHeight),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(icon),
                        contentDescription = null,
                        colorFilter = if (tintable) ColorFilter.tint(textColor) else null,
                        modifier = GlanceModifier.size(iconSize),
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    Image(
                        provider = ImageProvider(subtitleBitmap),
                        contentDescription = subtitle,
                        colorFilter = widgetTextTint(mode),
                    )
                }
            }
            if (showForecast) {
                Spacer(GlanceModifier.height(forecastGap))
                ForecastRow(
                    items = forecastItems,
                    tintable = tintable,
                    mode = mode,
                    width = size.width - padding * 2,
                    height = forecastHeight,
                    gap = spacing * 0.35f,
                    modifier = GlanceModifier.fillMaxWidth().height(forecastHeight),
                )
            }
        }
    }
}

object WeatherWidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Cheap to call from anywhere; does nothing when no widget is placed.
    fun updateAll(context: Context) {
        val app = context.applicationContext
        scope.launch {
            runCatching { WidgetHub.refresh(app) }
            runCatching { updateHosted(app) }
        }
    }

    private suspend fun updateHosted(app: Context) {
        val appWidgets = AppWidgetManager.getInstance(app)
        val glance = GlanceAppWidgetManager(app)
        val hosts = listOf(
            WeatherWidgetReceiver::class.java to WeatherWidget(),
            HourlyWidgetReceiver::class.java to HourlyWidget(),
            DailyWidgetReceiver::class.java to DailyWidget(),
            ExpressiveShapeWidgetReceiver::class.java to ExpressiveShapeWidget(),
            ExpressiveClockWidgetReceiver::class.java to ExpressiveClockWidget(),
            ExpressiveDetailsWidgetReceiver::class.java to ExpressiveDetailsWidget(),
            ExpressiveSunMoonWidgetReceiver::class.java to ExpressiveSunMoonWidget(),
            ExpressiveStackWidgetReceiver::class.java to ExpressiveStackWidget(),
            DotMatrixWidgetReceiver::class.java to DotMatrixWidget(),
            AsciiWeatherWidgetReceiver::class.java to AsciiWeatherWidget(),
            FullForecastWidgetReceiver::class.java to FullForecastWidget(),
            PillWidgetReceiver::class.java to PillWidget(),
            CardWidgetReceiver::class.java to CardWidget(),
        )
        hosts.forEach { (receiver, widget) ->
            appWidgets.getAppWidgetIds(ComponentName(app, receiver)).forEach { appWidgetId ->
                runCatching { widget.update(app, glance.getGlanceIdBy(appWidgetId)) }
            }
        }
    }

    // Generated previews only exist on Android 15+, and the system rate-limits how often they can be set.
    fun refreshPreview(context: Context) {
        if (Build.VERSION.SDK_INT < 35) return
        val app = context.applicationContext
        scope.launch {
            val manager = GlanceAppWidgetManager(app)
            runCatching { manager.setWidgetPreviews(WeatherWidgetReceiver::class) }
            runCatching { manager.setWidgetPreviews(HourlyWidgetReceiver::class) }
            runCatching { manager.setWidgetPreviews(DailyWidgetReceiver::class) }
            runCatching { manager.setWidgetPreviews(ExpressiveShapeWidgetReceiver::class) }
            runCatching { manager.setWidgetPreviews(ExpressiveClockWidgetReceiver::class) }
            runCatching { manager.setWidgetPreviews(ExpressiveDetailsWidgetReceiver::class) }
            runCatching { manager.setWidgetPreviews(ExpressiveSunMoonWidgetReceiver::class) }
            runCatching { manager.setWidgetPreviews(ExpressiveStackWidgetReceiver::class) }
            runCatching { manager.setWidgetPreviews(DotMatrixWidgetReceiver::class) }
            runCatching { manager.setWidgetPreviews(AsciiWeatherWidgetReceiver::class) }
            runCatching { manager.setWidgetPreviews(FullForecastWidgetReceiver::class) }
        }
    }
}
