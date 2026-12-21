package com.wdgts.widgets

/**
 * Where the tiles go on the widget's 4 x 4 grid, for any number of apps from 1 to 16. The sizes depend only on how many there
 * are, so that the grid is always full; the streaks with the highest counts get the biggest tiles.
 *
 *  1: one 4x4      2: two 4x2      3: a 4x2 and two 2x2      4: four 2x2      from 5 on, as many 2x2 as leave room for the rest,
 *  then 2x1 tiles, then 1x1 (6: three 2x2, a 2x1, two 1x1;  10: two 2x2 and eight 1x1;  16: sixteen 1x1).
 */
object StreakLayout {
    class Placed(val def: StreakDef, val col: Int, val row: Int, val w: Int, val h: Int)

    /** (width, height) in cells, biggest first. Their areas add up to 16 (or a little less with one or two apps). */
    fun spans(n: Int): List<Pair<Int, Int>> = when (n) {
        0 -> emptyList()
        1 -> listOf(4 to 4)
        2 -> listOf(4 to 2, 4 to 2)
        3 -> listOf(4 to 2, 2 to 2, 2 to 2)
        else -> {
            val free = 16 - n                                   // each 2x2 uses 3 cells more than the one it stands for, each 2x1 one more
            val big = minOf(4, free / 3)
            val wide = free - 3 * big
            List(big) { 2 to 2 } + List(wide) { 2 to 1 } + List(n - big - wide) { 1 to 1 }
        }
    }

    /** The tiles for [defs] (the first 16), the biggest counts in the biggest places. [count] is a tile's streak. */
    fun place(defs: List<StreakDef>, count: (StreakDef) -> Int): List<Placed> {
        val counts = defs.take(MAX_STREAKS).map(count)
        val ranked = counts.indices.sortedWith(compareByDescending<Int> { counts[it] }.thenBy { it }).map { defs[it] }
        val spans = spans(ranked.size)
        val taken = Array(4) { BooleanArray(4) }
        val out = ArrayList<Placed>()
        for ((i, def) in ranked.withIndex()) {
            val (sw, sh) = spans[i]
            // first fit, reading order: the bigger tiles are placed first, so the free cells always start on a tile boundary
            loop@ for (r in 0..4 - sh) for (c in 0..4 - sw) {
                var free = true
                for (y in r until r + sh) for (x in c until c + sw) if (taken[y][x]) free = false
                if (!free) continue
                for (y in r until r + sh) for (x in c until c + sw) taken[y][x] = true
                out += Placed(def, c, r, sw, sh)
                break@loop
            }
        }
        return out
    }
}
