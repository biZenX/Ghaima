package dev.bizenx.ghaima.weather.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import dev.bizenx.ghaima.ui.activities.WeatherActivity

private enum class ArtKind {
    EXPRESSIVE_SHAPE,
    EXPRESSIVE_CLOCK,
    EXPRESSIVE_DETAILS,
    EXPRESSIVE_SUN_MOON,
    EXPRESSIVE_STACK,
    DOT_MATRIX,
    ASCII_OLED,
    FULL_7DAY,
}

class ExpressiveShapeWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, ExpressiveShapeWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent { GlanceTheme { ArtBitmapWidget(kind = ArtKind.EXPRESSIVE_SHAPE) } }
    }
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.EXPRESSIVE_SHAPE, 360, 360)
    }
}

class ExpressiveShapeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpressiveShapeWidget()
}

class ExpressiveClockWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, ExpressiveClockWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent { GlanceTheme { ArtBitmapWidget(kind = ArtKind.EXPRESSIVE_CLOCK) } }
    }
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.EXPRESSIVE_CLOCK, 560, 260)
    }
}

class ExpressiveClockWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpressiveClockWidget()
}

class ExpressiveDetailsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, ExpressiveDetailsWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent { GlanceTheme { ArtBitmapWidget(kind = ArtKind.EXPRESSIVE_DETAILS) } }
    }
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.EXPRESSIVE_DETAILS, 440, 440)
    }
}

class ExpressiveDetailsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpressiveDetailsWidget()
}

class ExpressiveSunMoonWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, ExpressiveSunMoonWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent { GlanceTheme { ArtBitmapWidget(kind = ArtKind.EXPRESSIVE_SUN_MOON) } }
    }
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.EXPRESSIVE_SUN_MOON, 560, 260)
    }
}

class ExpressiveSunMoonWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpressiveSunMoonWidget()
}

class ExpressiveStackWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, ExpressiveStackWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent { GlanceTheme { ArtBitmapWidget(kind = ArtKind.EXPRESSIVE_STACK) } }
    }
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.EXPRESSIVE_STACK, 600, 340)
    }
}

class ExpressiveStackWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpressiveStackWidget()
}

class DotMatrixWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, DotMatrixWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent { GlanceTheme { ArtBitmapWidget(kind = ArtKind.DOT_MATRIX) } }
    }
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.DOT_MATRIX, 480, 480)
    }
}

class DotMatrixWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DotMatrixWidget()
}

class AsciiWeatherWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, AsciiWeatherWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent { GlanceTheme { ArtBitmapWidget(kind = ArtKind.ASCII_OLED) } }
    }
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.ASCII_OLED, 360, 360)
    }
}

class AsciiWeatherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AsciiWeatherWidget()
}

class FullForecastWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, FullForecastWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent { GlanceTheme { ArtBitmapWidget(kind = ArtKind.FULL_7DAY) } }
    }
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.FULL_7DAY, 640, 360)
    }
}

class FullForecastWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FullForecastWidget()
}

private suspend fun GlanceAppWidget.provideArtPreview(
    context: Context,
    kind: ArtKind,
    wPx: Int,
    hPx: Int,
) {
    val density = context.resources.displayMetrics.density.coerceAtLeast(2f)
    val cPx = WIDGET_CORNER.value * density
    val weather = WidgetHub.weather.value
    val bitmap = renderArtBitmap(context, kind, weather, wPx, hPx, cPx, density)
    provideContent {
        GlanceTheme {
            Box(modifier = GlanceModifier.fillMaxSize().cornerRadius(WIDGET_CORNER)) {
                Image(
                    provider = ImageProvider(bitmap),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = GlanceModifier.fillMaxSize(),
                )
            }
        }
    }
}

private fun renderArtBitmap(
    context: Context,
    kind: ArtKind,
    weather: WidgetWeather?,
    wPx: Int,
    hPx: Int,
    cPx: Float,
    density: Float,
) = when (kind) {
    ArtKind.EXPRESSIVE_SHAPE -> ExpressiveWidgetsRenderer.renderExpressiveShape(context, weather, wPx, hPx, density)
    ArtKind.EXPRESSIVE_CLOCK -> ExpressiveWidgetsRenderer.renderExpressiveClock(context, weather, wPx, hPx, cPx, density)
    ArtKind.EXPRESSIVE_DETAILS -> ExpressiveWidgetsRenderer.renderExpressiveDetails(context, weather, wPx, hPx, cPx, density)
    ArtKind.EXPRESSIVE_SUN_MOON -> ExpressiveWidgetsRenderer.renderExpressiveSunMoon(context, weather, wPx, hPx, cPx, density)
    ArtKind.EXPRESSIVE_STACK -> ExpressiveWidgetsRenderer.renderExpressiveStack(context, weather, wPx, hPx, cPx, density)
    ArtKind.DOT_MATRIX -> WidgetArtRenderer.renderDotMatrix(context, weather, wPx, hPx, cPx, density)
    ArtKind.ASCII_OLED -> WidgetArtRenderer.renderAsciiOled(context, weather, wPx, hPx, cPx, density)
    ArtKind.FULL_7DAY -> WidgetArtRenderer.renderFullForecastGlass(context, weather, wPx, hPx, cPx, density)
}

@Composable
private fun ArtBitmapWidget(kind: ArtKind) {
    val context = LocalContext.current
    val size = LocalSize.current
    val weather by WidgetHub.weather.collectAsState()
    val revision by WidgetHub.revision.collectAsState()
    val density = context.resources.displayMetrics.density
    val bitmap = remember(weather?.snapshot, weather?.now, weather?.units, size, kind, revision) {
        val wPx = (size.width.value * density).toInt()
        val hPx = (size.height.value * density).toInt()
        val cPx = WIDGET_CORNER.value * density
        renderArtBitmap(context, kind, weather, wPx, hPx, cPx, density)
    }
    val mod = if (kind == ArtKind.EXPRESSIVE_SHAPE) {
        GlanceModifier.fillMaxSize().clickable(actionStartActivity(Intent(context, WeatherActivity::class.java)))
    } else {
        GlanceModifier.fillMaxSize().cornerRadius(WIDGET_CORNER).clickable(actionStartActivity(Intent(context, WeatherActivity::class.java)))
    }
    Box(modifier = mod) {
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize(),
        )
    }
}
