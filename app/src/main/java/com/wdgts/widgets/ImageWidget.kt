package com.wdgts.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.os.Bundle
import android.widget.RemoteViews
import com.wdgts.R
import com.wdgts.core.Look
import com.wdgts.core.Render

/** One bitmap + tap zones. Subclasses only draw ([paint]) and wire clicks ([bind]). */
abstract class ImageWidget(private val defDp: Int = 170) : AppWidgetProvider() {

    protected open val layoutRes: Int = R.layout.widget_simple

    /** False for a widget with a look of its own that the black style would only damage (the HUD). */
    protected open val blackStyle: Boolean = true
    protected abstract fun Canvas.paint(ctx: Context, w: Int, h: Int)
    protected open fun bind(ctx: Context, rv: RemoteViews) {}

    /** For widgets whose tap zones depend on the size of this particular instance. */
    protected open fun bind(ctx: Context, rv: RemoteViews, id: Int) = bind(ctx, rv)

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = ids.forEach { render(c, m, it) }

    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle) = render(c, m, id)

    fun refreshAll(c: Context) {
        // nobody is looking with the screen off: skip, and let the next screen-on bring everything up to date
        if (!com.wdgts.core.Awake.interactive(c)) { com.wdgts.core.Awake.stale = true; return }
        val m = AppWidgetManager.getInstance(c)
        m.getAppWidgetIds(ComponentName(c, this::class.java)).forEach { render(c, m, it) }
    }

    /** The widget's picture at a given size, for the previews inside the app. Same drawing code as the real widget. */
    fun preview(c: Context, w: Int, h: Int): android.graphics.Bitmap = Render.bitmap(w, h) { paint(c, w, h) }

    protected open fun render(c: Context, m: AppWidgetManager, id: Int) {
        val (w, h) = Render.sizePx(c, m, id, defDp, defDp)
        val bmp = if (blackStyle) Look.scope(c) { Render.bitmap(w, h) { paint(c, w, h) } } else Render.bitmap(w, h) { paint(c, w, h) }
        val rv = RemoteViews(c.packageName, layoutRes)
        rv.setImageViewBitmap(R.id.img, bmp)
        if (blackStyle) Look.background(c, rv)
        bind(c, rv, id)
        m.updateAppWidget(id, rv)
    }

    protected fun broadcast(c: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            c, code, Intent(c, this::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
