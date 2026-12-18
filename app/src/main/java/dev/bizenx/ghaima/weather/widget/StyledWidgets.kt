package dev.bizenx.ghaima.weather.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
    GLASS_PILL,
    DOT_MATRIX,
    ASCII_OLED,
    LANDMARK,
    BENTO,
    FULL_7DAY,
}

/**
 * Pure Translucent Frosted Glass Widget (2x2 Toronto Card / 4x2 Weekly Pill).
 */
class RainGlassWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, RainGlassWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent {
            GlanceTheme {
                ArtBitmapWidget(kind = ArtKind.GLASS_PILL)
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.GLASS_PILL, 360, 360)
    }
}

class RainGlassWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RainGlassWidget()
}

/**
 * High-Density OLED Halftone Dot-Matrix Weather Widget.
 */
class DotMatrixWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, DotMatrixWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent {
            GlanceTheme {
                ArtBitmapWidget(kind = ArtKind.DOT_MATRIX)
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.DOT_MATRIX, 480, 480)
    }
}

class DotMatrixWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DotMatrixWidget()
}

/**
 * Minimalist OLED ASCII Art Weather Widget.
 */
class AsciiWeatherWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, AsciiWeatherWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent {
            GlanceTheme {
                ArtBitmapWidget(kind = ArtKind.ASCII_OLED)
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.ASCII_OLED, 360, 360)
    }
}

class AsciiWeatherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AsciiWeatherWidget()
}

/**
 * Iconic City Landmark Weather Widget (Cairo Tower, Kaaba, Big Ben, Burj Khalifa, Eiffel Tower, etc.).
 */
class LandmarkWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, LandmarkWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        val snap = WidgetHub.weather.value?.snapshot
        if (snap != null) {
            LandmarkPhotoRepository.prefetchAsync(context, snap.region, snap.locationName)
        }
        provideContent {
            GlanceTheme {
                ArtBitmapWidget(kind = ArtKind.LANDMARK)
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val snap = WidgetHub.weather.value?.snapshot
        val landmark = LandmarkPhotoRepository.loadCached(context, snap?.region ?: "Cairo", snap?.locationName ?: "Cairo")
        provideArtPreview(context, ArtKind.LANDMARK, 480, 480, landmark)
    }
}

class LandmarkWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LandmarkWidget()
}

/**
 * Bento Split Forecast Dashboard Widget (Sky-blue top + dark 4-day bottom).
 */
class BentoForecastWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, BentoForecastWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent {
            GlanceTheme {
                ArtBitmapWidget(kind = ArtKind.BENTO)
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideArtPreview(context, ArtKind.BENTO, 640, 360)
    }
}

class BentoForecastWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BentoForecastWidget()
}

/**
 * Full 7-Day Glass Forecast Dashboard (Sunrise/Sunset pill + Rain % + 7 daily capsules).
 */
class FullForecastWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        if (!id.isHostedBy(context, FullForecastWidgetReceiver::class.java)) return
        WidgetHub.refresh(context)
        provideContent {
            GlanceTheme {
                ArtBitmapWidget(kind = ArtKind.FULL_7DAY)
            }
        }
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
    landmark: Bitmap? = null,
) {
    val density = context.resources.displayMetrics.density.coerceAtLeast(2f)
    val cPx = WIDGET_CORNER.value * density
    val weather = WidgetHub.weather.value
    val bitmap = when (kind) {
        ArtKind.GLASS_PILL -> WidgetArtRenderer.renderGlassPillOrCard(context, weather, wPx, hPx, cPx, density)
        ArtKind.DOT_MATRIX -> WidgetArtRenderer.renderDotMatrix(context, weather, wPx, hPx, cPx, density)
        ArtKind.ASCII_OLED -> WidgetArtRenderer.renderAsciiOled(context, weather, wPx, hPx, cPx, density)
        ArtKind.LANDMARK -> WidgetArtRenderer.renderLandmarkCard(context, weather, landmark, wPx, hPx, cPx, density)
        ArtKind.BENTO -> WidgetArtRenderer.renderBentoDashboard(context, weather, wPx, hPx, cPx, density)
        ArtKind.FULL_7DAY -> WidgetArtRenderer.renderFullForecastGlass(context, weather, wPx, hPx, cPx, density)
    }
    provideContent {
        GlanceTheme {
            Box(
                modifier = GlanceModifier.fillMaxSize().cornerRadius(WIDGET_CORNER),
            ) {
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

@Composable
private fun ArtBitmapWidget(kind: ArtKind, landmark: Bitmap? = null) {
    val context = LocalContext.current
    val size = LocalSize.current
    val weather by WidgetHub.weather.collectAsState()
    val revision by WidgetHub.revision.collectAsState()
    val density = context.resources.displayMetrics.density
    val cachedLandmark = landmark ?: remember(weather?.snapshot?.region, weather?.snapshot?.locationName, revision) {
        val snap = weather?.snapshot
        if (snap != null) {
            LandmarkPhotoRepository.loadCached(context, snap.region, snap.locationName).also { bmp ->
                if (bmp == null && kind == ArtKind.LANDMARK) {
                    LandmarkPhotoRepository.prefetchAsync(context, snap.region, snap.locationName)
                }
            }
        } else {
            null
        }
    }
    val bitmap = remember(weather?.snapshot, weather?.now, weather?.units, size, kind, cachedLandmark, revision) {
        val wPx = (size.width.value * density).toInt()
        val hPx = (size.height.value * density).toInt()
        val cPx = WIDGET_CORNER.value * density
        when (kind) {
            ArtKind.GLASS_PILL -> WidgetArtRenderer.renderGlassPillOrCard(context, weather, wPx, hPx, cPx, density)
            ArtKind.DOT_MATRIX -> WidgetArtRenderer.renderDotMatrix(context, weather, wPx, hPx, cPx, density)
            ArtKind.ASCII_OLED -> WidgetArtRenderer.renderAsciiOled(context, weather, wPx, hPx, cPx, density)
            ArtKind.LANDMARK -> WidgetArtRenderer.renderLandmarkCard(context, weather, cachedLandmark, wPx, hPx, cPx, density)
            ArtKind.BENTO -> WidgetArtRenderer.renderBentoDashboard(context, weather, wPx, hPx, cPx, density)
            ArtKind.FULL_7DAY -> WidgetArtRenderer.renderFullForecastGlass(context, weather, wPx, hPx, cPx, density)
        }
    }
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(WIDGET_CORNER)
            .clickable(actionStartActivity(Intent(context, WeatherActivity::class.java))),
    ) {
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize(),
        )
    }
}
