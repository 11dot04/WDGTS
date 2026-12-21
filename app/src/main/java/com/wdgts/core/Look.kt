package com.wdgts.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.PowerManager

/**
 * The black style: a widget drawn as an always-on display would, white outlines and lettering on nothing, for black or dimmed
 * wallpapers. It is not a filter over the finished picture: while it is on, the canvas every widget draws on ([AodCanvas]) turns
 * what it is asked to draw into that look, and the palettes ([Palette], [Bold]) turn white, so every widget keeps its own layout.
 * A widget that needs to decide something by hand asks [on].
 *
 * Thread-local, like [Render.withoutPictures]: it is on for the drawing done inside [aod] or [scope] on this thread.
 */
object Look {
    private val aod = ThreadLocal<Boolean>()
    private val cardRadius = ThreadLocal<Float?>()
    private val card = ThreadLocal<Boolean>()
    private val vector = ThreadLocal<Boolean>()
    @Volatile private var lastEnabled: Boolean? = null

    fun on(): Boolean = aod.get() == true
    fun setOn(v: Boolean) = aod.set(v)

    /** The corner radius (px) of the card outline while a real widget is drawn; null in the in-app previews, which outline it themselves. */
    fun cardRadius(): Float? = cardRadius.get()
    fun setCardRadius(r: Float?) = cardRadius.set(r)

    /** Whether the last picture drawn in this style had a card (a fill covering the whole widget), for the preview to outline. */
    fun sawCard(): Boolean = card.get() == true
    fun setCard(v: Boolean) = card.set(v)

    /** Whether anything was drawn through an [AodCanvas]; false for a widget that draws some other way. */
    fun drewVector(): Boolean = vector.get() == true
    fun setVector(v: Boolean) = vector.set(v)

    /** Draws [block] in the black style, without pictures. */
    inline fun <T> aod(block: () -> T): T {
        val prev = on()
        setOn(true); setCard(false); setVector(false)
        try { return Render.withoutPictures(block) } finally { setOn(prev) }
    }

    /** 0 normal, 1 the black style always, 2 the black style while battery saver is on (see [Prefs.aodLook]). */
    fun enabled(c: Context): Boolean = when (Prefs.aodLook(c)) {
        1 -> true
        2 -> c.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
        else -> false
    }

    /** A real widget's picture: in the black style when that is switched on (and then with its card outlined), else as it is. */
    inline fun <T> scope(c: Context, block: () -> T): T {
        if (!enabled(c)) return block()
        setCardRadius(c.resources.getDimension(android.R.dimen.system_app_widget_background_radius))
        try { return aod(block) } finally { setCardRadius(null) }
    }

    /** True once when the automatic setting has flipped since it was last asked (battery saver came on or went off). */
    fun autoChanged(c: Context): Boolean {
        val now = enabled(c)
        val was = lastEnabled
        lastEnabled = now
        return was != null && was != now
    }

    /** The canvas to draw on: one that draws in the black style while it is on. Layers a widget composes use this too. */
    fun canvas(b: Bitmap): Canvas = if (on()) AodCanvas(b) else Canvas(b)
}

/**
 * A canvas that draws what it is asked to as the black style would:
 *  - everything is white (what was transparent stays out), keeping the alpha, so the palettes' muted tones stay quieter;
 *  - a filled shape is outlined, unless it is small (then it stays a solid white mark: dots, rules, small icons);
 *  - lettering is solid, unless it is big (a giant numeral or glyph: then its outline);
 *  - a fill over the whole widget is the card: it is not drawn, and the widget gets an outline of it when it is done ([finish]);
 *  - lettering knocked out of something is drawn as solid lettering instead (there is nothing left to knock it out of), and
 *    other knock-outs and gradients are left out;
 *  - bitmaps (layers a widget composes, tinted glyphs) pass through, as drawn.
 */
class AodCanvas(bitmap: Bitmap) : Canvas(bitmap) {
    private val w = bitmap.width.toFloat()
    private val h = bitmap.height.toFloat()
    private val side = minOf(w, h)
    private val line = maxOf(2f, side / 100f * 0.9f)      // about 1.4dp on a 156dp widget
    private val bigShape = 0.05f * side                    // a filled shape thinner than this stays solid
    private val artText = 0.30f * side                     // lettering this big is outlined
    private var card = false

    init { Look.setVector(true) }

    private fun white(c: Int) = (c and 0xFF000000.toInt()) or 0x00FFFFFF

    private fun markCard() { card = true; Look.setCard(true) }

    private fun isCard(l: Float, t: Float, r: Float, b: Float, p: Paint): Boolean {
        if (p.style == Paint.Style.STROKE || p.xfermode != null || r - l < 0.94f * w || b - t < 0.94f * h) return false
        markCard()
        return true
    }

    private fun shape(p: Paint, minSide: Float): Paint? {
        if (p.xfermode != null || p.shader != null || Color.alpha(p.color) == 0) return null
        return Paint(p).also {
            it.color = white(p.color)
            if (p.style != Paint.Style.STROKE && minSide >= bigShape) {
                it.style = Paint.Style.STROKE; it.strokeWidth = line; it.strokeJoin = Paint.Join.ROUND
            } else if (p.style == Paint.Style.FILL_AND_STROKE) it.style = Paint.Style.FILL
        }
    }

    private fun stroke(p: Paint): Paint? {
        if (p.xfermode != null || p.shader != null || Color.alpha(p.color) == 0) return null
        return Paint(p).also { it.color = white(p.color) }
    }

    private fun lettering(p: Paint): Paint? {
        if (p.xfermode == null && Color.alpha(p.color) == 0) return null
        return Paint(p).also {
            it.color = if (p.xfermode != null) Color.WHITE else white(p.color)
            it.xfermode = null
            if (p.textSize >= artText) { it.style = Paint.Style.STROKE; it.strokeWidth = line; it.strokeJoin = Paint.Join.ROUND }
        }
    }

    // ---- the card ----
    override fun drawColor(color: Int) = markCard()
    override fun drawPaint(paint: Paint) { if (paint.xfermode == null) markCard() else super.drawPaint(paint) }

    /** Called when the widget is done: the card's outline, on a real widget (the previews outline it themselves). */
    fun finish() {
        val radius = Look.cardRadius() ?: return
        if (!card) return
        val p = Paint(Paint.ANTI_ALIAS_FLAG).also { it.style = Paint.Style.STROKE; it.color = Color.WHITE; it.strokeWidth = line }
        val inset = line / 2f
        super.drawRoundRect(RectF(inset, inset, w - inset, h - inset), radius - inset, radius - inset, p)
    }

    // ---- shapes ----
    override fun drawRect(r: RectF, paint: Paint) {
        if (isCard(r.left, r.top, r.right, r.bottom, paint)) return
        super.drawRect(r, shape(paint, minOf(r.width(), r.height())) ?: return)
    }

    override fun drawRect(r: Rect, paint: Paint) {
        if (isCard(r.left.toFloat(), r.top.toFloat(), r.right.toFloat(), r.bottom.toFloat(), paint)) return
        super.drawRect(r, shape(paint, minOf(r.width(), r.height()).toFloat()) ?: return)
    }

    override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
        if (isCard(left, top, right, bottom, paint)) return
        super.drawRect(left, top, right, bottom, shape(paint, minOf(right - left, bottom - top)) ?: return)
    }

    override fun drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: Paint) {
        if (isCard(rect.left, rect.top, rect.right, rect.bottom, paint)) return
        super.drawRoundRect(rect, rx, ry, shape(paint, minOf(rect.width(), rect.height())) ?: return)
    }

    override fun drawRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, paint: Paint) {
        if (isCard(left, top, right, bottom, paint)) return
        super.drawRoundRect(left, top, right, bottom, rx, ry, shape(paint, minOf(right - left, bottom - top)) ?: return)
    }

    override fun drawCircle(cx: Float, cy: Float, radius: Float, paint: Paint) {
        super.drawCircle(cx, cy, radius, shape(paint, radius * 2f) ?: return)
    }

    override fun drawOval(oval: RectF, paint: Paint) {
        super.drawOval(oval, shape(paint, minOf(oval.width(), oval.height())) ?: return)
    }

    override fun drawOval(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
        super.drawOval(left, top, right, bottom, shape(paint, minOf(right - left, bottom - top)) ?: return)
    }

    override fun drawArc(oval: RectF, startAngle: Float, sweepAngle: Float, useCenter: Boolean, paint: Paint) {
        super.drawArc(oval, startAngle, sweepAngle, useCenter, shape(paint, minOf(oval.width(), oval.height())) ?: return)
    }

    override fun drawArc(left: Float, top: Float, right: Float, bottom: Float, startAngle: Float, sweepAngle: Float, useCenter: Boolean, paint: Paint) {
        super.drawArc(left, top, right, bottom, startAngle, sweepAngle, useCenter, shape(paint, minOf(right - left, bottom - top)) ?: return)
    }

    override fun drawPath(path: Path, paint: Paint) {
        val b = RectF()
        path.computeBounds(b, true)
        super.drawPath(path, shape(paint, minOf(b.width(), b.height())) ?: return)
    }

    override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) {
        super.drawLine(startX, startY, stopX, stopY, stroke(paint) ?: return)
    }

    // ---- lettering ----
    override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
        super.drawText(text, x, y, lettering(paint) ?: return)
    }

    override fun drawText(text: String, start: Int, end: Int, x: Float, y: Float, paint: Paint) {
        super.drawText(text, start, end, x, y, lettering(paint) ?: return)
    }

    override fun drawText(text: CharSequence, start: Int, end: Int, x: Float, y: Float, paint: Paint) {
        super.drawText(text, start, end, x, y, lettering(paint) ?: return)
    }

    override fun drawText(text: CharArray, index: Int, count: Int, x: Float, y: Float, paint: Paint) {
        super.drawText(text, index, count, x, y, lettering(paint) ?: return)
    }

    override fun drawTextRun(text: CharSequence, start: Int, end: Int, contextStart: Int, contextEnd: Int, x: Float, y: Float, isRtl: Boolean, paint: Paint) {
        super.drawTextRun(text, start, end, contextStart, contextEnd, x, y, isRtl, lettering(paint) ?: return)
    }

    override fun drawTextRun(text: CharArray, index: Int, count: Int, contextIndex: Int, contextCount: Int, x: Float, y: Float, isRtl: Boolean, paint: Paint) {
        super.drawTextRun(text, index, count, contextIndex, contextCount, x, y, isRtl, lettering(paint) ?: return)
    }
}
