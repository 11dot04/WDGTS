package com.wdgts.core

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Turns a finished widget picture into how an always-on display would draw it: white on nothing. It works on the picture, not
 * on how the widget painted it, so it makes no difference how any widget is built.
 *
 *  - Only big shapes (a giant glyph, a pill, a blob: parts thicker than about 6dp) become an outline. Lettering that is not
 *    that thick, headlines included, stays solid, as do small text, rules and icons.
 *  - Small text knocked out of a big shape (the label in a pill) or sitting in it (a label on a giant glyph) comes out as solid
 *    white text, and the shape is just its outline. The counters of letters (the inside of an a or an e) are never filled.
 *  - Lettering is whatever [label] drew (the widget reports each piece, see [Render.recordingText]): the ink pieces that sit inside
 *    one reported text box stay solid however heavy they are, and the counters of their letters stay open. Only artwork-sized
 *    lettering (a giant glyph or numeral, [GLYPH_FRAC] of the picture or more) is treated as a shape and outlined.
 *  - A hole is a letter's counter when the smallest text box around it also holds the ink around it. Any other thin hole is text
 *    cut out of something bigger, and comes out solid.
 *  - The card behind the widget is not drawn here: [Result.hasCard] says there was one, and the carousel draws its outline,
 *    so the outline can follow the item as it narrows.
 */
object AodFilter {
    class Result(val bitmap: Bitmap, val hasCard: Boolean)

    /** Lettering this big, as a fraction of the picture's size (the geometric mean of its sides), is artwork, not lettering. */
    private const val GLYPH_FRAC = 0.30f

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

        val reach = reachableFromBorder(ink, w, h)
        val queue = IntArray(n)

        // the ink in pieces (4-connected): each with its box, its area and whether it touches the open background. The ink inside a
        // letter's counter is a piece of its own (an island) that does not.
        val inkId = IntArray(n)
        val cap = n / 2 + 2
        val pMinX = IntArray(cap); val pMinY = IntArray(cap); val pMaxX = IntArray(cap); val pMaxY = IntArray(cap)
        val pArea = IntArray(cap)
        val pOpen = BooleanArray(cap)
        var pieces = 0
        for (s0 in 0 until n) if (ink[s0] && inkId[s0] == 0) {
            pieces++
            var head = 0; var tail = 0
            queue[tail++] = s0; inkId[s0] = pieces
            var x0 = w; var y0 = h; var x1 = 0; var y1 = 0
            var open = false
            while (head < tail) {
                val p = queue[head++]
                val x = p % w; val y = p / w
                if (x < x0) x0 = x; if (x > x1) x1 = x
                if (y < y0) y0 = y; if (y > y1) y1 = y
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) open = true
                if (x > 0) { if (ink[p - 1]) { if (inkId[p - 1] == 0) { inkId[p - 1] = pieces; queue[tail++] = p - 1 } } else if (reach[p - 1]) open = true }
                if (x < w - 1) { if (ink[p + 1]) { if (inkId[p + 1] == 0) { inkId[p + 1] = pieces; queue[tail++] = p + 1 } } else if (reach[p + 1]) open = true }
                if (y > 0) { if (ink[p - w]) { if (inkId[p - w] == 0) { inkId[p - w] = pieces; queue[tail++] = p - w } } else if (reach[p - w]) open = true }
                if (y < h - 1) { if (ink[p + w]) { if (inkId[p + w] == 0) { inkId[p + w] = pieces; queue[tail++] = p + w } } else if (reach[p + w]) open = true }
            }
            pMinX[pieces] = x0; pMinY[pieces] = y0; pMaxX[pieces] = x1 + 1; pMaxY[pieces] = y1 + 1
            pArea[pieces] = tail; pOpen[pieces] = open
        }

        // is this piece within the box of this piece of lettering? (a little slack for overhang and tracking)
        fun within(piece: Int, r: Render.TextRun): Boolean {
            val m = 0.1f * r.size + 2f
            return pMinX[piece] >= r.l - m && pMinY[piece] >= r.t - m && pMaxX[piece] <= r.r + m && pMaxY[piece] <= r.b + m
        }

        // the lettering: pieces that touch the open background and sit inside one text box that is not artwork-sized. They stay solid.
        val glyphMin = GLYPH_FRAC * sqrt(w.toFloat() * h)
        val keepPiece = BooleanArray(pieces + 1)
        if (text.isNotEmpty()) for (p in 1..pieces) if (pOpen[p]) {
            for (r in text) if (r.size < glyphMin && within(p, r)) { keepPiece[p] = true; break }
        }
        val keep = BooleanArray(n) { inkId[it] != 0 && keepPiece[inkId[it]] }

        // the cut-outs: pixels enclosed by ink. A thin one is small lettering knocked out of a shape; one inside the lettering
        // that owns the ink around it is a counter, and stays a hole.
        val holes = BooleanArray(n) { !ink[it] && !reach[it] }
        val holeDist = chamfer(holes, w, h, outsideIsInside = false)
        val thinHole = BooleanArray(n)
        val seen = BooleanArray(n)
        for (start in 0 until n) if (holes[start] && !seen[start]) {
            var head = 0; var tail = 0
            queue[tail++] = start; seen[start] = true
            var fattest = 0
            var sx = 0f; var sy = 0f
            var host = 0; var hostArea = 0          // the biggest piece of ink around this hole
            while (head < tail) {
                val p = queue[head++]
                if (holeDist[p] > fattest) fattest = holeDist[p]
                val x = p % w; val y = p / w
                sx += x; sy += y
                for (d in 0 until 4) {
                    val q = when (d) {
                        0 -> if (x > 0) p - 1 else -1
                        1 -> if (x < w - 1) p + 1 else -1
                        2 -> if (y > 0) p - w else -1
                        else -> if (y < h - 1) p + w else -1
                    }
                    if (q < 0) continue
                    if (holes[q]) { if (!seen[q]) { seen[q] = true; queue[tail++] = q } }
                    else if (inkId[q] != 0 && pArea[inkId[q]] > hostArea) { host = inkId[q]; hostArea = pArea[host] }
                }
            }
            var counter = false
            if (host != 0 && text.isNotEmpty()) {
                val cx = sx / tail; val cy = sy / tail
                var tight: Render.TextRun? = null      // the smallest piece of lettering this hole is in
                for (r in text) if (cx >= r.l && cx <= r.r && cy >= r.t && cy <= r.b && (tight == null || r.size < tight.size)) tight = r
                if (tight != null && within(host, tight)) counter = true
            }
            if (!counter && fattest <= 3 * textStroke) for (i in 0 until tail) thinHole[queue[i]] = true
        }

        // the big shapes: the shape with its lettering filled in, opened by the big radius, so only thick parts are left
        val shape = BooleanArray(n) { (ink[it] && !keep[it]) || thinHole[it] }
        val core = erode(shape, w, h, big)
        val thick = dilate(core, w, h, big)
        val shapeEdge = erode(thick, w, h, line, outsideIsInside = true)

        val out = BooleanArray(n)
        for (i in 0 until n) {
            out[i] = keep[i] ||                      // lettering stays solid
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
