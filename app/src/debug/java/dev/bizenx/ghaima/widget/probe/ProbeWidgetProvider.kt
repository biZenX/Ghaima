package dev.bizenx.ghaima.widget.probe

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.util.TypedValue
import android.widget.RemoteViews
import dev.bizenx.ghaima.R

/**
 * Throwaway probe widget. It answers one question on a real launcher: which of the three
 * RemoteViews animation surfaces actually animates, and how fast.
 *
 * updatePeriodMillis is 0 and this class never schedules a wake, so every frame you see was
 * produced inside the launcher process. If a row moves, the mechanism works with zero app wakes.
 */
class ProbeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, build(context, id))
        }
    }

    private fun build(context: Context, appWidgetId: Int): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_ghaima_probe)

        // A: nothing to do. The ImageView's android:src points at an <animated-image>, so the
        // launcher inflates the AnimatedImageDrawable and it starts itself (autoStart=true).

        // B: ViewFlipper, frames pushed as small bitmaps. Total bitmap budget stays far under
        // the RemoteViews bitmap-memory cap because each frame is only 40dp tall.
        val flipperIds = intArrayOf(
            R.id.ghaima_probe_f0, R.id.ghaima_probe_f1, R.id.ghaima_probe_f2, R.id.ghaima_probe_f3,
            R.id.ghaima_probe_f4, R.id.ghaima_probe_f5, R.id.ghaima_probe_f6, R.id.ghaima_probe_f7
        )
        flipperIds.forEachIndexed { index, viewId ->
            rv.setImageViewBitmap(viewId, frameBitmap(context, index, FLIPPER_FRAMES))
        }

        // C: AdapterViewFlipper. Frames are pulled one at a time by the launcher from our
        // RemoteViewsService, so the per-update bitmap cap never applies.
        val serviceIntent = Intent(context, ProbeWidgetService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }
        rv.setRemoteAdapter(appWidgetId, R.id.ghaima_probe_adapter_flipper, serviceIntent)

        return rv
    }

    companion object {
        const val FLIPPER_FRAMES = 8

        /** A moving bar plus a big frame number, so motion is unmistakable in a screen recording. */
        fun frameBitmap(context: Context, index: Int, count: Int): Bitmap {
            val w = 480
            val h = 96
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.rgb(16, 22, 31))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = Color.rgb(120, 190, 255)
            val x = (index.toFloat() / count) * (w - 60)
            canvas.drawRect(x, 0f, x + 60f, h.toFloat(), paint)
            paint.color = Color.WHITE
            paint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 28f, context.resources.displayMetrics)
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("$index", w / 2f, h / 2f + paint.textSize / 3f, paint)
            return bitmap
        }
    }
}
