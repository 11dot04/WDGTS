package com.wdgts.core

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Turns a finished widget picture into how an always-on display would draw it: white on nothing. It works on the picture, not
 * on how the widget painted it, so it makes no difference how any widget is built.
 *
 *  - Only big shapes (a giant glyph, a pill, a blob: parts thicker than about 6dp) become an outline. Lettering that is not
 *    that thick, headlines included, stays solid, as do small text, rules and icons.
 *  - Small text knocked out of a big shape (the label in a pill) or sitting in it (a label on a giant glyph) comes out as solid
 *    white text, and the shape is just its outline. The counters of letters (the inside of an a or an e) are never filled.
 *  - Lettering that [label] reported as big (a headline, a numeral, a giant glyph) never has its counters taken for cut-out text:
 *    a hole inside it is the inside of a letter. Where a counter is too small to show an outline (heavy headline weights), the
 *    letter stays solid instead, so the outline never closes the counter up. Only a hole inside small lettering, or inside no
 *    reported lettering at all, can be text knocked out of a shape.
 *  - The card behind the widget is not drawn here: [Result.hasCard] says there was one, and the carousel draws its outline,
 *    so the outline can follow the item as it narrows.
 */
object AodFilter {
    class Result(val bitmap: Bitmap, val hasCard: Boolean)

    /** Lettering at least this big (dp) is "big": its counters are letters' insides, never cut-out text. */
    private const val LETTER_DP = 24f

    /** Lettering at least this big (dp) is a giant glyph: it is outlined whatever its counters look like. */
    private const val GIANT_DP = 60f

    /** [text] is every piece of lettering the widget drew ([Render.recordingText]); without it every thin hole is cut-out text. */
    fun apply(src: Bitmap, density: Float, text: List<Render.TextRun> = emptyList()): Result {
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

        // a widget with a card fills most of its canvas; one without (Round, the HUD) is shapes on nothing
        val hasCard = total > 0.6f * n
        val cardLike = BooleanArray(n) {
            opaque[it] && abs(Color.red(px[it]) - cr) + abs(Color.green(px[it]) - cg) + abs(Color.blue(px[it]) - cb) < 48
        }
        val ink = BooleanArray(n) { opaque[it] && !(hasCard && cardLike[it]) }

        val big = max(3, (3f * density).roundToInt())          // a part thicker than twice this is a "big shape"
        val line = max(2, (1.4f * density).roundToInt())        // the outline
        val textStroke = max(2, (1.4f * density).roundToInt())  // a hole thinner than twice this is a letter, not a counter

        // the cut-outs: pixels enclosed by ink. A thin one is small lettering; a fat one is a counter of something big.
        val reach = reachableFromBorder(ink, w, h)
        val holes = BooleanArray(n) { !ink[it] && !reach[it] }
        val holeDist = chamfer(holes, w, h, outsideIsInside = false)
        val thinHole = BooleanArray(n)
        val seen = BooleanArray(n)
        val queue = IntArray(n)
        val letter = LETTER_DP * density
        val giant = GIANT_DP * density
        val seeds = IntArray(n)                 // ink next to a counter too small to outline: that letter stays solid
        var nSeeds = 0
        for (start in 0 until n) if (holes[start] && !seen[start]) {
            var head = 0; var tail = 0
            queue[tail++] = start; seen[start] = true
            var fattest = 0
            var sx = 0f; var sy = 0f
            while (head < tail) {
                val p = queue[head++]
                if (holeDist[p] > fattest) fattest = holeDist[p]
                val x = p % w; val y = p / w
                sx += x; sy += y
                if (x > 0 && holes[p - 1] && !seen[p - 1]) { seen[p - 1] = true; queue[tail++] = p - 1 }
                if (x < w - 1 && holes[p + 1] && !seen[p + 1]) { seen[p + 1] = true; queue[tail++] = p + 1 }
                if (y > 0 && holes[p - w] && !seen[p - w]) { seen[p - w] = true; queue[tail++] = p - w }
                if (y < h - 1 && holes[p + w] && !seen[p + w]) { seen[p + w] = true; queue[tail++] = p + w }
            }
            // which lettering is this hole in? (judged by its centre)
            var inBig = false; var inSmall = false; var smallestBig = Float.MAX_VALUE
            if (text.isNotEmpty()) {
                val cx = sx / tail; val cy = sy / tail
                for (r in text) if (cx >= r.l && cx <= r.r && cy >= r.t && cy <= r.b) {
                    if (r.size >= letter) { inBig = true; smallestBig = min(smallestBig, r.size) } else inSmall = true
                }
            }
            if (inBig && !inSmall) {
                // a counter of big lettering: it stays a hole. If it is too small for an outline to leave it open, the letter stays solid.
                if (smallestBig < giant && fattest <= 3 * 2 * line) {
                    for (i in 0 until tail) {
                        val p = queue[i]
                        val x = p % w; val y = p / w
                        if (x > 0 && ink[p - 1] && nSeeds < n) seeds[nSeeds++] = p - 1
                        if (x < w - 1 && ink[p + 1] && nSeeds < n) seeds[nSeeds++] = p + 1
                        if (y > 0 && ink[p - w] && nSeeds < n) seeds[nSeeds++] = p - w
                        if (y < h - 1 && ink[p + w] && nSeeds < n) seeds[nSeeds++] = p + w
                    }
                }
            } else if (fattest <= 3 * textStroke) for (i in 0 until tail) thinHole[queue[i]] = true
        }

        // the letters that stay solid: the ink pieces touching those counters
        val keep = BooleanArray(n)
        if (nSeeds > 0) {
            var head = 0; var tail = 0
            for (k in 0 until nSeeds) { val p = seeds[k]; if (!keep[p]) { keep[p] = true; queue[tail++] = p } }
            while (head < tail) {
                val p = queue[head++]
                val x = p % w; val y = p / w
                if (x > 0 && ink[p - 1] && !keep[p - 1]) { keep[p - 1] = true; queue[tail++] = p - 1 }
                if (x < w - 1 && ink[p + 1] && !keep[p + 1]) { keep[p + 1] = true; queue[tail++] = p + 1 }
                if (y > 0 && ink[p - w] && !keep[p - w]) { keep[p - w] = true; queue[tail++] = p - w }
                if (y < h - 1 && ink[p + w] && !keep[p + w]) { keep[p + w] = true; queue[tail++] = p + w }
            }
        }

        // the big shapes: the shape with its lettering filled in, opened by the big radius, so only thick parts are left
        val shape = BooleanArray(n) { (ink[it] && !keep[it]) || thinHole[it] }
        val core = erode(shape, w, h, big)
        val thick = dilate(core, w, h, big)
        val shapeEdge = erode(thick, w, h, line, outsideIsInside = true)

        val out = BooleanArray(n)
        for (i in 0 until n) {
            out[i] = keep[i] ||                      // lettering whose counters are too small for an outline stays solid
                (ink[i] && !thick[i]) ||             // thin strokes stay as they are
                (thick[i] && !shapeEdge[i]) ||        // a big shape is its outline
                (thinHole[i] && thick[i])             // lettering knocked out of it is solid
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

    /**
     * For each pixel in [m], its distance to the nearest pixel not in [m], in thirds of a pixel (a chamfer 3-4 transform: one
     * pass each way, close to a true circle). The edge of the picture counts as outside unless [outsideIsInside].
     */
    private fun chamfer(m: BooleanArray, w: Int, h: Int, outsideIsInside: Boolean): IntArray {
        val inf = 1_000_000
        val d = IntArray(m.size) { if (m[it]) inf else 0 }
        val edge = if (outsideIsInside) inf else 0
        fun at(x: Int, y: Int) = if (x < 0 || y < 0 || x >= w || y >= h) edge else d[y * w + x]
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (d[i] == 0) continue
            var v = d[i]
            v = min(v, at(x - 1, y) + 3); v = min(v, at(x - 1, y - 1) + 4)
            v = min(v, at(x, y - 1) + 3); v = min(v, at(x + 1, y - 1) + 4)
            d[i] = v
        }
        for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) {
            val i = y * w + x
            if (d[i] == 0) continue
            var v = d[i]
            v = min(v, at(x + 1, y) + 3); v = min(v, at(x + 1, y + 1) + 4)
            v = min(v, at(x, y + 1) + 3); v = min(v, at(x - 1, y + 1) + 4)
            d[i] = v
        }
        return d
    }

    /** The pixels of [m] that are more than [r] pixels from the edge of it. */
    private fun erode(m: BooleanArray, w: Int, h: Int, r: Int, outsideIsInside: Boolean = false): BooleanArray {
        val d = chamfer(m, w, h, outsideIsInside)
        return BooleanArray(m.size) { d[it] > 3 * r }
    }

    /** The pixels within [r] pixels of [m]. */
    private fun dilate(m: BooleanArray, w: Int, h: Int, r: Int): BooleanArray {
        val d = chamfer(BooleanArray(m.size) { !m[it] }, w, h, outsideIsInside = true)
        return BooleanArray(m.size) { d[it] <= 3 * r }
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
