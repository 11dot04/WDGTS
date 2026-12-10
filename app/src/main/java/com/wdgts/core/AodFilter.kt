package com.wdgts.core

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Turns a finished widget picture into how an always-on display would draw it: white on nothing. It works on the picture, not
 * on how the widget painted it, so it makes no difference how any widget is built.
 *
 *  - Big shapes and big lettering (a giant glyph, a headline) become an outline.
 *  - Thin strokes (small text, rules, icons) are left exactly as they are: only strokes thicker than twice the outline are hollowed.
 *  - Small knocked-out text inside a big shape (a label in a pill, or on a giant glyph) comes out as solid white text.
 *  - The card behind the widget is not drawn here: [Result.hasCard] says there was one, and the carousel draws its outline,
 *    so the outline can follow the item as it narrows.
 */
object AodFilter {
    class Result(val bitmap: Bitmap, val hasCard: Boolean)

    fun apply(src: Bitmap, density: Float): Result {
        val w = src.width
        val h = src.height
        val n = w * h
        val px = IntArray(n)
        src.getPixels(px, 0, w, 0, 0, w, h)

        val opaque = BooleanArray(n) { (px[it] ushr 24) > 40 }
        var total = 0
        val bins = IntArray(4096)
        for (i in 0 until n) if (opaque[i]) {
            val c = px[i]
            bins[(((c shr 20) and 0xF) shl 8) or (((c shr 12) and 0xF) shl 4) or ((c shr 4) and 0xF)]++
            total++
        }
        if (total == 0) return Result(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888), false)
        var best = 0
        for (k in 1 until 4096) if (bins[k] > bins[best]) best = k
        val cr = ((best shr 8) and 0xF) * 17
        val cg = ((best shr 4) and 0xF) * 17
        val cb = (best and 0xF) * 17

        // the card: the commonest flat colour, if it makes up a good part of what is drawn
        val cardLike = BooleanArray(n) {
            opaque[it] && abs(Color.red(px[it]) - cr) + abs(Color.green(px[it]) - cg) + abs(Color.blue(px[it]) - cb) < 48
        }
        // a widget with a card fills most of its canvas; one without (Round, the HUD) is shapes on nothing
        val hasCard = total > 0.6f * n
        val ink = BooleanArray(n) { opaque[it] && !(hasCard && cardLike[it]) }

        val r0 = max(2, (1.4f * density).roundToInt())
        val core = erode(ink, w, h, r0, outside = true)        // only a thick stroke has a core
        val out = BooleanArray(n) { ink[it] && !core[it] }      // a band along the edge of big things; thin strokes stay whole

        // small cut-outs inside big things come out solid: not the counters of small letters, which have no big thing round them
        val reach = reachableFromBorder(ink, w, h)
        val holes = BooleanArray(n) { !ink[it] && !reach[it] }
        val holeCore = erode(holes, w, h, r0, outside = false)
        val nearCore = dilate(core, w, h, max(4, (3.5f * density).roundToInt()))
        val maxArea = (476f * density * density).toInt()
        val seen = BooleanArray(n)
        val queue = IntArray(n)
        for (start in 0 until n) if (holes[start] && !seen[start]) {
            var head = 0; var tail = 0
            queue[tail++] = start; seen[start] = true
            var thick = false; var near = 0
            while (head < tail) {
                val p = queue[head++]
                if (holeCore[p]) thick = true
                if (nearCore[p]) near++
                val x = p % w; val y = p / w
                if (x > 0 && holes[p - 1] && !seen[p - 1]) { seen[p - 1] = true; queue[tail++] = p - 1 }
                if (x < w - 1 && holes[p + 1] && !seen[p + 1]) { seen[p + 1] = true; queue[tail++] = p + 1 }
                if (y > 0 && holes[p - w] && !seen[p - w]) { seen[p - w] = true; queue[tail++] = p - w }
                if (y < h - 1 && holes[p + w] && !seen[p + w]) { seen[p + w] = true; queue[tail++] = p + w }
            }
            if (!thick && tail < maxArea && near > 0.6f * tail) for (i in 0 until tail) out[queue[i]] = true
        }

        // soften the edges a little, so the lines are not stair-stepped
        val a = FloatArray(n) { if (out[it]) 1f else 0f }
        val tmp = FloatArray(n)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            tmp[i] = (a[i] * 2f + (if (x > 0) a[i - 1] else a[i]) + (if (x < w - 1) a[i + 1] else a[i])) / 4f
        }
        val res = IntArray(n)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val v = (tmp[i] * 2f + (if (y > 0) tmp[i - w] else tmp[i]) + (if (y < h - 1) tmp[i + w] else tmp[i])) / 4f
            res[i] = ((v.coerceIn(0f, 1f) * 255f).roundToInt() shl 24) or 0x00FFFFFF
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(res, 0, w, 0, 0, w, h)
        return Result(bmp, hasCard)
    }

    private fun erode(m: BooleanArray, w: Int, h: Int, r: Int, outside: Boolean): BooleanArray {
        val tmp = BooleanArray(m.size)
        val out = BooleanArray(m.size)
        for (y in 0 until h) for (x in 0 until w) {
            var ok = true
            var k = -r
            while (k <= r && ok) { val xx = x + k; if (xx in 0 until w) { if (!m[y * w + xx]) ok = false } else if (!outside) ok = false; k++ }
            tmp[y * w + x] = ok
        }
        for (y in 0 until h) for (x in 0 until w) {
            var ok = true
            var k = -r
            while (k <= r && ok) { val yy = y + k; if (yy in 0 until h) { if (!tmp[yy * w + x]) ok = false } else if (!outside) ok = false; k++ }
            out[y * w + x] = ok
        }
        return out
    }

    private fun dilate(m: BooleanArray, w: Int, h: Int, r: Int): BooleanArray {
        val tmp = BooleanArray(m.size)
        val out = BooleanArray(m.size)
        for (y in 0 until h) for (x in 0 until w) {
            var any = false
            var k = -r
            while (k <= r && !any) { val xx = x + k; if (xx in 0 until w && m[y * w + xx]) any = true; k++ }
            tmp[y * w + x] = any
        }
        for (y in 0 until h) for (x in 0 until w) {
            var any = false
            var k = -r
            while (k <= r && !any) { val yy = y + k; if (yy in 0 until h && tmp[yy * w + x]) any = true; k++ }
            out[y * w + x] = any
        }
        return out
    }

    /** The pixels that are not in [m] and can be reached from the border without crossing it. */
    private fun reachableFromBorder(m: BooleanArray, w: Int, h: Int): BooleanArray {
        val seen = BooleanArray(m.size)
        val queue = IntArray(m.size)
        var head = 0; var tail = 0
        fun push(p: Int) { if (!m[p] && !seen[p]) { seen[p] = true; queue[tail++] = p } }
        for (x in 0 until w) { push(x); push((h - 1) * w + x) }
        for (y in 0 until h) { push(y * w); push(y * w + w - 1) }
        while (head < tail) {
            val p = queue[head++]
            val x = p % w; val y = p / w
            if (x > 0) push(p - 1)
            if (x < w - 1) push(p + 1)
            if (y > 0) push(p - w)
            if (y < h - 1) push(p + w)
        }
        return seen
    }
}
