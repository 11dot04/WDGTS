package com.wdgts.core

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.RectF
import kotlin.math.roundToInt
import kotlin.math.sqrt

object Render {
    /** Pixel size to draw at for this widget instance, capped to stay under RemoteViews bitmap limits. */
    fun sizePx(c: Context, m: AppWidgetManager, id: Int, defW: Int, defH: Int): Pair<Int, Int> {
        val o = m.getAppWidgetOptions(id)
        val port = c.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        val wDp = (if (port) o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        else o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)).takeIf { it > 0 } ?: defW
        val hDp = (if (port) o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        else o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)).takeIf { it > 0 } ?: defH
        val d = c.resources.displayMetrics.density
        var w = wDp * d
        var h = hDp * d
        val cap = 900_000f
        if (w * h > cap) { val k = sqrt(cap / (w * h)); w *= k; h *= k }
        return w.roundToInt().coerceAtLeast(1) to h.roundToInt().coerceAtLeast(1)
    }

    private val noPictures = ThreadLocal<Boolean>()

    fun setNoPictures(on: Boolean) = noPictures.set(on)

    /** Inside [block] (on this thread) the widgets leave out their pictures (cover art, crests, article images) and draw their no-picture state. */
    inline fun <T> withoutPictures(block: () -> T): T {
        setNoPictures(true)
        try { return block() } finally { setNoPictures(false) }
    }

    /** A picture a widget is about to draw: null while pictures are off, so the widget falls back to its no-picture design. */
    fun <T> picture(p: T?): T? = if (noPictures.get() == true) null else p

    /** A piece of lettering a widget drew: its box and its size, in pixels of the picture. */
    class TextRun(val l: Float, val t: Float, val r: Float, val b: Float, val size: Float)

    private val textRuns = ThreadLocal<ArrayList<TextRun>?>()

    fun setTextRuns(into: ArrayList<TextRun>?) = textRuns.set(into)

    /** Inside [block] (on this thread) every [label] reports where it drew and how big, into [into]. Only the AOD pass asks for this. */
    inline fun <T> recordingText(into: ArrayList<TextRun>, block: () -> T): T {
        setTextRuns(into)
        try { return block() } finally { setTextRuns(null) }
    }

    fun recordingText(): Boolean = textRuns.get() != null

    /** Called by [label] with the box of what it just drew; a no-op unless [recordingText] is on. */
    @Suppress("DEPRECATION")
    fun noteText(c: Canvas, l: Float, t: Float, r: Float, b: Float, size: Float) {
        val into = textRuns.get() ?: return
        val m = Matrix().also { c.getMatrix(it) }
        val box = RectF(l, t, r, b)
        m.mapRect(box)
        into += TextRun(box.left, box.top, box.right, box.bottom, m.mapRadius(size))
    }

    inline fun bitmap(w: Int, h: Int, block: Canvas.() -> Unit): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Look.canvas(b)
        c.block()
        if (c is AodCanvas) c.finish()
        return b
    }
}
