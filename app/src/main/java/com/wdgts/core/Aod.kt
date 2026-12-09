package com.wdgts.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF

/**
 * A canvas that draws what it is given the way an always-on display draws a widget: shapes become thin white outlines, text
 * goes white (big text is outlined too), pictures lose their colour, and the soft things (shadows, scrims, gradients) and
 * knock-outs are left out. Every widget paints through one canvas, so this is switched on for all of them at once
 * ([Render.withAod]); it is a close approximation, not each widget's own AOD design.
 */
class AodCanvas(bitmap: Bitmap, density: Float) : Canvas(bitmap) {
    private val line = 1.4f * density
    private val bigText = 30f * density
    private val gray = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })

    /** A filled or stroked shape as a white outline; null where there is nothing to outline (a scrim, a gradient, a cut-out). */
    private fun shape(p: Paint): Paint? {
        if (p.xfermode != null || p.shader != null) return null
        val filled = p.style != Paint.Style.STROKE
        if (filled && Color.alpha(p.color) < 64) return null
        return Paint(p).apply {
            colorFilter = null
            maskFilter = null
            style = Paint.Style.STROKE
            strokeWidth = if (filled) line else minOf(maxOf(p.strokeWidth, line), line * 3f)
            color = Color.WHITE
            alpha = 255
        }
    }

    private fun stroke(p: Paint): Paint = Paint(p).apply { colorFilter = null; shader = null; color = Color.WHITE; alpha = 255 }

    private fun ink(p: Paint): Paint = Paint(p).apply {
        xfermode = null
        shader = null
        colorFilter = null
        color = Color.WHITE
        alpha = 255
        if (textSize >= bigText) { style = Paint.Style.STROKE; strokeWidth = line } else style = Paint.Style.FILL
    }

    private fun bw(p: Paint?): Paint? {
        if (p?.xfermode != null) return p
        return Paint(p ?: Paint()).apply { colorFilter = gray; isFilterBitmap = true }
    }

    override fun drawRect(r: RectF, p: Paint) { shape(p)?.let { super.drawRect(r, it) } }
    override fun drawRect(r: Rect, p: Paint) { shape(p)?.let { super.drawRect(r, it) } }
    override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, p: Paint) { shape(p)?.let { super.drawRect(left, top, right, bottom, it) } }
    override fun drawRoundRect(r: RectF, rx: Float, ry: Float, p: Paint) { shape(p)?.let { super.drawRoundRect(r, rx, ry, it) } }
    override fun drawRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, p: Paint) {
        shape(p)?.let { super.drawRoundRect(left, top, right, bottom, rx, ry, it) }
    }
    override fun drawCircle(cx: Float, cy: Float, radius: Float, p: Paint) { shape(p)?.let { super.drawCircle(cx, cy, radius, it) } }
    override fun drawOval(oval: RectF, p: Paint) { shape(p)?.let { super.drawOval(oval, it) } }
    override fun drawOval(left: Float, top: Float, right: Float, bottom: Float, p: Paint) { shape(p)?.let { super.drawOval(left, top, right, bottom, it) } }
    override fun drawPath(path: Path, p: Paint) { shape(p)?.let { super.drawPath(path, it) } }
    override fun drawArc(oval: RectF, startAngle: Float, sweepAngle: Float, useCenter: Boolean, p: Paint) {
        shape(p)?.let { super.drawArc(oval, startAngle, sweepAngle, useCenter, it) }
    }
    override fun drawArc(left: Float, top: Float, right: Float, bottom: Float, startAngle: Float, sweepAngle: Float, useCenter: Boolean, p: Paint) {
        shape(p)?.let { super.drawArc(left, top, right, bottom, startAngle, sweepAngle, useCenter, it) }
    }
    override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, p: Paint) { super.drawLine(startX, startY, stopX, stopY, stroke(p)) }

    override fun drawText(text: String, x: Float, y: Float, p: Paint) = super.drawText(text, x, y, ink(p))
    override fun drawText(text: String, start: Int, end: Int, x: Float, y: Float, p: Paint) = super.drawText(text, start, end, x, y, ink(p))
    override fun drawText(text: CharSequence, start: Int, end: Int, x: Float, y: Float, p: Paint) = super.drawText(text, start, end, x, y, ink(p))
    override fun drawText(text: CharArray, index: Int, count: Int, x: Float, y: Float, p: Paint) = super.drawText(text, index, count, x, y, ink(p))
    override fun drawTextRun(
        text: CharSequence, start: Int, end: Int, contextStart: Int, contextEnd: Int, x: Float, y: Float, isRtl: Boolean, p: Paint,
    ) = super.drawTextRun(text, start, end, contextStart, contextEnd, x, y, isRtl, ink(p))

    override fun drawBitmap(bitmap: Bitmap, left: Float, top: Float, p: Paint?) = super.drawBitmap(bitmap, left, top, bw(p))
    override fun drawBitmap(bitmap: Bitmap, src: Rect?, dst: RectF, p: Paint?) = super.drawBitmap(bitmap, src, dst, bw(p))
    override fun drawBitmap(bitmap: Bitmap, src: Rect?, dst: Rect, p: Paint?) = super.drawBitmap(bitmap, src, dst, bw(p))
    override fun drawBitmap(bitmap: Bitmap, matrix: Matrix, p: Paint?) = super.drawBitmap(bitmap, matrix, bw(p))
}
