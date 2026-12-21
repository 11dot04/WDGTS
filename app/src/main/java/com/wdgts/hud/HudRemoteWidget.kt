package com.wdgts.hud

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import com.wdgts.R
import com.wdgts.core.Palette
import com.wdgts.core.Render
import com.wdgts.music.MusicIcons
import com.wdgts.widgets.ImageWidget

/**
 * The remote for the HUD, in the look of Material 3 Expressive quick settings tiles: a grid of icon-only tiles, lit tiles
 * as full pills in the accent colour, the rest as quiet rounded squares. It is meant to sit in the background of a home
 * screen. Resize it and the grid follows (2, 3, 4 or 6 columns, 1 to 3 rows); the buttons and their sizes are chosen in
 * the HUD settings. A tap runs the tool; its result shows on the HUD.
 */
class HudRemoteWidget : ImageWidget(defDp = 130) {
    override val layoutRes: Int = R.layout.widget_hud_remote
    override val blackStyle: Boolean = false

    private class Tile(val tool: HudTools.Tool, val col: Int, val row: Int, val span: Int)
    private class Grid(val cols: Int, val rows: Int, val tiles: List<Tile>)

    private fun nearest(v: Float, options: IntArray): Int = options.minByOrNull { Math.abs(it - v) }!!

    private fun grid(ctx: Context, w: Int, h: Int): Grid {
        val d = ctx.resources.displayMetrics.density
        val cell = 56f * d
        val cols = nearest(w / cell, intArrayOf(2, 3, 4, 6))
        val rows = nearest(h / cell, intArrayOf(1, 2, 3))
        val tiles = ArrayList<Tile>()
        var col = 0
        var row = 0
        for (t in HudTools.ALL) {
            if (!HudTools.enabled(ctx, t.id)) continue
            val span = if (HudTools.wide(ctx, t.id) && cols >= 2) 2 else 1
            if (col + span > cols) { col = 0; row++ }
            if (row >= rows) break
            tiles += Tile(t, col, row, span)
            col += span
        }
        return Grid(cols, rows, tiles)
    }

    override fun Canvas.paint(ctx: Context, w: Int, h: Int) {
        val p = Palette.of(ctx)
        val g = grid(ctx, w, h)
        val gap = 5f * ctx.resources.displayMetrics.density
        val cw = (w - gap * (g.cols - 1)) / g.cols
        val ch = (h - gap * (g.rows - 1)) / g.rows
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        for (t in g.tiles) {
            val r = RectF(t.col * (cw + gap), t.row * (ch + gap), t.col * (cw + gap) + t.span * cw + (t.span - 1) * gap, t.row * (ch + gap) + ch)
            val on = HudTools.active(ctx, t.tool.id)
            val radius = if (on) minOf(r.width(), r.height()) / 2f else minOf(r.width(), r.height()) * 0.30f      // lit = a full pill
            fill.color = if (on) p.accent else Color.argb(150, Color.red(p.surface), Color.green(p.surface), Color.blue(p.surface))
            drawRoundRect(r, radius, radius, fill)
            val icon = if (on) p.onAccent else p.muted
            MusicIcons.draw(this, ctx, t.tool.icon, r.centerX(), r.centerY(), minOf(r.width(), r.height()) * 0.42f, icon)
        }
    }

    override fun bind(ctx: Context, rv: RemoteViews, id: Int) {
        val m = AppWidgetManager.getInstance(ctx)
        val (w, h) = Render.sizePx(ctx, m, id, 130, 130)
        val g = grid(ctx, w, h)
        val zc = 12 / g.cols
        val zr = 6 / g.rows
        for (t in g.tiles) {
            val pi = PendingIntent.getBroadcast(
                ctx, 900 + HudTools.ALL.indexOf(t.tool),
                Intent(ctx, HudRemoteWidget::class.java).setAction(ACT_TOOL).putExtra("tool", t.tool.id),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            for (r in t.row * zr until (t.row + 1) * zr) for (c in t.col * zc until (t.col + t.span) * zc) {
                val zid = ctx.resources.getIdentifier("zr${r}c$c", "id", ctx.packageName)
                if (zid != 0) rv.setOnClickPendingIntent(zid, pi)
            }
        }
    }

    override fun onReceive(c: Context, i: Intent) {
        if (i.action == ACT_TOOL) i.getStringExtra("tool")?.let { HudTools.press(c, it) } else super.onReceive(c, i)
    }

    companion object { const val ACT_TOOL = "com.wdgts.HUD_REMOTE_TOOL" }
}
