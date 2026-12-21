package com.wdgts.widgets

import java.util.Random

/**
 * Where the tiles go on the widget's 4 x 4 grid, for any number of apps from 1 to 16.
 *
 * The grid is always filled exactly. What the tiles are depends only on how many there are: one hero tile (the biggest), then
 * some 2x2, some two-cell tiles (wide or tall), then single cells; the streaks with the highest counts get the biggest tiles.
 * Where they sit is not a regular grid: every way of tiling the 4 x 4 with those pieces is tried, and the least symmetric and
 * least ruled-off one is used. Which of the good ones is picked is stable for a given set of apps (it is seeded by their ids),
 * so the widget does not rearrange itself when a count changes.
 */
object StreakLayout {
    class Placed(val def: StreakDef, val col: Int, val row: Int, val w: Int, val h: Int)

    /** A piece of the tiling: the (width, height) shapes it may take. */
    private class Piece(vararg val shapes: IntArray) {
        val key = shapes.joinToString("/") { "${it[0]}x${it[1]}" }
    }

    private fun piece(vararg wh: Int) = Piece(*Array(wh.size / 2) { intArrayOf(wh[2 * it], wh[2 * it + 1]) })

    /** The pieces for [n] tiles. They add up to 16 cells. */
    private fun pieces(n: Int): List<Piece> = when (n) {
        1 -> listOf(piece(4, 4))
        2 -> listOf(piece(4, 3, 3, 4), piece(4, 1, 1, 4))
        3 -> listOf(piece(3, 3), piece(1, 3, 3, 1), piece(4, 1, 1, 4))
        else -> {
            val heroArea = when { n <= 11 -> 6; n <= 13 -> 4; n <= 15 -> 2; else -> 1 }
            val hero = when (heroArea) { 6 -> piece(3, 2, 2, 3); 4 -> piece(2, 2); 2 -> piece(2, 1, 1, 2); else -> piece(1, 1) }
            val rest = 16 - heroArea
            val t = rest - (n - 1)                       // 3 * (2x2 pieces) + (two-cell pieces)
            val big = if (heroArea == 6 || heroArea == 4 && n < 12) t / 3 else 0
            val wide = t - 3 * big
            val small = n - 1 - big - wide
            listOf(hero) + List(big) { piece(2, 2) } + List(wide) { piece(2, 1, 1, 2) } + List(small) { piece(1, 1) }
        }
    }

    /** One placement: col, row, w, h. */
    private class Tiling(val tiles: List<IntArray>)

    private fun tilings(pieces: List<Piece>, seed: Int, limit: Int): List<Tiling> {
        val grid = IntArray(16) { -1 }
        val used = BooleanArray(pieces.size)
        val at = arrayOfNulls<IntArray>(pieces.size)
        val out = ArrayList<Tiling>()
        val rnd = Random(seed.toLong())
        val kinds = pieces.map { it.key }.distinct()

        fun fits(c: Int, r: Int, w: Int, h: Int): Boolean {
            if (c + w > 4 || r + h > 4) return false
            for (y in r until r + h) for (x in c until c + w) if (grid[y * 4 + x] >= 0) return false
            return true
        }

        fun go(depth: Int) {
            if (out.size >= limit) return
            val pos = grid.indexOfFirst { it < 0 }
            if (pos < 0) { out += Tiling(at.map { it!!.clone() }); return }
            val r = pos / 4; val c = pos % 4
            // the kinds in a different order at each step, so that the first few thousand tilings are not all alike
            for (kind in kinds.shuffled(rnd)) {
                val i = pieces.indices.firstOrNull { !used[it] && pieces[it].key == kind } ?: continue
                for (s in pieces[i].shapes) {
                    if (!fits(c, r, s[0], s[1])) continue
                    for (y in r until r + s[1]) for (x in c until c + s[0]) grid[y * 4 + x] = i
                    used[i] = true; at[i] = intArrayOf(c, r, s[0], s[1])
                    go(depth + 1)
                    used[i] = false; at[i] = null
                    for (y in r until r + s[1]) for (x in c until c + s[0]) grid[y * 4 + x] = -1
                }
            }
        }
        go(0)
        return out
    }

    /** How good a tiling is: no mirror or turned copy of itself, few seams running right across, and a little seeded variety. */
    private fun score(t: Tiling, seed: Int, index: Int): Int {
        val cell = IntArray(16)
        t.tiles.forEachIndexed { i, p -> for (y in p[1] until p[1] + p[3]) for (x in p[0] until p[0] + p[2]) cell[y * 4 + x] = i }
        fun canon(g: IntArray): List<Int> {                 // the partition, named by order of first appearance
            val names = HashMap<Int, Int>()
            return g.map { names.getOrPut(it) { names.size } }
        }
        val own = canon(cell)
        val maps = listOf<(Int, Int) -> Pair<Int, Int>>(
            { r, c -> r to 3 - c }, { r, c -> 3 - r to c }, { r, c -> 3 - r to 3 - c },
            { r, c -> c to r }, { r, c -> 3 - c to 3 - r }, { r, c -> c to 3 - r }, { r, c -> 3 - c to r },
        )
        var s = 0
        for (m in maps) {
            val g = IntArray(16) { i -> val (r2, c2) = m(i / 4, i % 4); cell[r2 * 4 + c2] }
            if (canon(g) == own) s -= 1000
        }
        for (k in 1..3) {
            if ((0 until 4).none { cell[it * 4 + k - 1] == cell[it * 4 + k] }) s -= 40      // a vertical seam all the way down
            if ((0 until 4).none { cell[(k - 1) * 4 + it] == cell[k * 4 + it] }) s -= 40    // a horizontal one all the way across
        }
        return s + Math.floorMod(seed xor (index * -1640531535), 25)
    }

    private val cache = HashMap<Long, List<IntArray>>()

    /** The tiles for [n] apps, biggest first (ties in reading order), each as col, row, w, h. */
    private fun tiles(n: Int, seed: Int): List<IntArray> = synchronized(cache) {
        cache.getOrPut(n.toLong() shl 32 or (seed.toLong() and 0xffffffffL)) {
            val all = tilings(pieces(n), seed, 4000)
            val best = all.withIndex().maxByOrNull { (i, t) -> score(t, seed, i) }?.value?.tiles
                ?: fallback(n)
            best.sortedWith(compareBy({ -(it[2] * it[3]) }, { it[1] + it[0] }, { it[1] }))
        }
    }

    /** A plain grid, if no tiling is found: 2x2 pieces first, then 2x1, then 1x1, in reading order. Always fits. */
    private fun fallback(n: Int): List<IntArray> {
        val free = 16 - n
        val big = minOf(4, free / 3)
        val wide = free - 3 * big
        val spans = List(big) { 2 to 2 } + List(wide) { 2 to 1 } + List(n - big - wide) { 1 to 1 }
        val taken = Array(4) { BooleanArray(4) }
        val out = ArrayList<IntArray>()
        for ((sw, sh) in spans) {
            loop@ for (r in 0..4 - sh) for (c in 0..4 - sw) {
                var ok = true
                for (y in r until r + sh) for (x in c until c + sw) if (taken[y][x]) ok = false
                if (!ok) continue
                for (y in r until r + sh) for (x in c until c + sw) taken[y][x] = true
                out += intArrayOf(c, r, sw, sh)
                break@loop
            }
        }
        return out
    }

    /** The tiles for [defs] (the first 16), the biggest counts in the biggest places. [count] is a tile's streak. */
    fun place(defs: List<StreakDef>, count: (StreakDef) -> Int): List<Placed> {
        val items = defs.take(MAX_STREAKS)
        if (items.isEmpty()) return emptyList()
        val counts = items.map(count)
        val ranked = counts.indices.sortedWith(compareByDescending<Int> { counts[it] }.thenBy { it }).map { items[it] }
        val seed = items.map { it.id }.sorted().joinToString("|").hashCode()
        val tiles = tiles(items.size, seed)
        return ranked.indices.map { val t = tiles[it]; Placed(ranked[it], t[0], t[1], t[2], t[3]) }
    }
}
