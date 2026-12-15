/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.Log
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.bizenx.ghaima.ui.activities.WeatherActivity
import dev.bizenx.ghaima.weather.widget.WeatherWidgetReceiver
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Draws the app's widget through the framework's own path: a real AppWidgetHost binds our provider,
 * receives its RemoteViews and draws the host view into a bitmap. No launcher gestures are involved,
 * which is the part that could not be automated, and nothing here is a Compose preview: what lands in
 * the frame is what the launcher would be handed.
 */
@RunWith(AndroidJUnit4::class)
class WidgetHostRenderTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun theWidgetIsDrawnThroughARealHost() {
        val context = instrumentation.targetContext
        val activity = instrumentation.startActivitySync(
            Intent(context, WeatherActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        val manager = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, WeatherWidgetReceiver::class.java)
        val host = AppWidgetHost(activity, HOST_ID)
        host.startListening()
        val widgetId = host.allocateAppWidgetId()
        val bound = manager.bindAppWidgetIdIfAllowed(widgetId, provider)
        Log.d("GhaimaWidgetHost", "bound=$bound widgetId=$widgetId")
        assertTrue("the widget could not be bound to a host", bound)

        // Glance answers the system's update request, which arrives a moment after the bind.
        var view: View? = null
        for (attempt in 1..6) {
            Thread.sleep(4_000)
            val info = manager.getAppWidgetInfo(widgetId)
            val candidate = host.createView(activity, widgetId, info)
            val children = (candidate as? android.view.ViewGroup)?.childCount ?: 0
            Log.d("GhaimaWidgetHost", "attempt $attempt info=$info children=$children")
            if (children > 0) {
                view = candidate
                break
            }
        }
        val drawn = view
        assertTrue("the host never received the widget's views", drawn != null)

        drawn!!.measure(
            View.MeasureSpec.makeMeasureSpec(WIDTH_PX, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(HEIGHT_PX, View.MeasureSpec.EXACTLY),
        )
        drawn.layout(0, 0, WIDTH_PX, HEIGHT_PX)
        val bitmap = Bitmap.createBitmap(WIDTH_PX, HEIGHT_PX, Bitmap.Config.ARGB_8888)
        drawn.draw(Canvas(bitmap))
        val dir = File(context.filesDir, "capture").apply { mkdirs() }
        File(dir, "widget_host.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.d("GhaimaWidgetHost", "wrote ${File(dir, "widget_host.png").absolutePath}")
    }

    private companion object {
        const val HOST_ID = 4242
        const val WIDTH_PX = 1000
        const val HEIGHT_PX = 420
    }
}
