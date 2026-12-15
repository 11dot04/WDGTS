@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.wdgts.hud.engine

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.graphics.shapes.RoundedPolygon

/**
 * The Material 3 Expressive shapes the HUD draws, always in the ink colour (the HUD stays monochrome on purpose).
 * Marks: one per app, picked by a hash of the package so an app always keeps its shape. Badges: the shapes offered for
 * the time-zone badge. Both lists are only ever indexed modulo their size, so a stored index can never be out of range.
 */
object HudShapes {
    val marks: List<RoundedPolygon> by lazy {
        listOf(
            MaterialShapes.Sunny, MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Flower,
            MaterialShapes.Pentagon, MaterialShapes.Gem, MaterialShapes.SoftBurst, MaterialShapes.Cookie6Sided,
        )
    }

    val badges: List<RoundedPolygon> by lazy {
        listOf(
            MaterialShapes.Cookie9Sided, MaterialShapes.Sunny, MaterialShapes.Flower,
            MaterialShapes.Pentagon, MaterialShapes.SoftBurst, MaterialShapes.Cookie12Sided,
        )
    }

    /** Names for the settings screen, in the order of [badges]. */
    val badgeNames = listOf("Cookie", "Sunny", "Flower", "Pentagon", "Soft burst", "Scallop")

    fun mark(i: Int): RoundedPolygon = marks[Math.floorMod(i, marks.size)]
    fun badge(i: Int): RoundedPolygon = badges[Math.floorMod(i, badges.size)]

    /** The shape of [pkg]'s notification mark, the same every time. */
    fun markFor(pkg: String): Int = Math.floorMod(pkg.hashCode(), marks.size)
}
