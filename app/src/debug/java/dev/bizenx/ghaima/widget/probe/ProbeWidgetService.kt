package dev.bizenx.ghaima.widget.probe

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import dev.bizenx.ghaima.R

/**
 * Feeds the AdapterViewFlipper row one frame at a time. Each getViewAt is a separate
 * RemoteViews transaction, which is why this route is not bound by the per-update bitmap cap.
 */
class ProbeWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = FrameFactory(applicationContext)

    private class FrameFactory(private val context: Context) : RemoteViewsFactory {
        override fun onCreate() = Unit
        override fun onDataSetChanged() = Unit
        override fun onDestroy() = Unit
        override fun getCount(): Int = ProbeWidgetProvider.FLIPPER_FRAMES
        override fun getViewAt(position: Int): RemoteViews =
            RemoteViews(context.packageName, R.layout.ghaima_probe_adapter_item).apply {
                setImageViewBitmap(
                    R.id.ghaima_probe_adapter_frame,
                    ProbeWidgetProvider.frameBitmap(context, position, ProbeWidgetProvider.FLIPPER_FRAMES)
                )
            }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 1
        override fun getItemId(position: Int): Long = position.toLong()
        override fun hasStableIds(): Boolean = true
    }
}
