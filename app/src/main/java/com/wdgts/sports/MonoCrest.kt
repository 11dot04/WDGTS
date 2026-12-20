package com.wdgts.sports

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.wdgts.core.Render
import com.wdgts.data.Http
import com.wdgts.hud.engine.SvgGlyph
import org.json.JSONObject
import java.io.File
import kotlin.math.ceil
import kotlin.math.max

/**
 * The single-colour crests of github.com/11dot04/football-crests-mono: one-path SVGs, plus a map from ESPN team ids to the file.
 * They are fetched on demand and kept in the cache folder (the repo keeps growing, so there is nothing to bundle and nothing to
 * update), and drawn as a white mask the caller tints. Anything missing (no map yet, a team without a crest, offline) returns
 * null from [load], and the caller falls back to the ESPN picture, so a crest is never worse off than before.
 *
 * The artwork comes from football-logos.cc, which asks for credit; the README carries it.
 */
object MonoCrest {
    private const val RAW = "https://raw.githubusercontent.com/11dot04/football-crests-mono/main/"
    private const val MAP_MAX_AGE_MS = 7L * 24 * 3_600_000
    private const val RETRY_MS = 6L * 3_600_000          // a crest that is not there (yet) is asked for again this much later
    private const val MASK_PX = 512f                     // longest side of the mask

    private val espnId = Regex("""/soccer/[^/]+/(\d+)\.png""")

    @Volatile private var map: Map<String, String>? = null
    private var mapTried = 0L
    private val missed = HashMap<String, Long>()
    private val masks = object : LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?) = size > 8
    }

    /** ESPN's team id out of a crest URL like .../teamlogos/soccer/500/359.png, or null for any other kind of URL. */
    fun idOf(url: String): String? = espnId.find(url)?.groupValues?.get(1)

    private fun mapFile(c: Context) = File(c.cacheDir, "mono_crests_map.json")
    private fun svgFile(c: Context, path: String) = File(c.cacheDir, "mono_crest_" + path.replace('/', '_') + ".svg")

    private fun parse(text: String): Map<String, String> {
        val o = JSONObject(text)
        return o.keys().asSequence().associateWith { o.getString(it) }
    }

    private fun pathFor(c: Context, id: String): String? {
        val m = map ?: mapFile(c).takeIf { it.exists() }?.let { f -> runCatching { parse(f.readText()) }.getOrNull() }?.also { map = it }
        return m?.get(id)
    }

    /** Fetches the map (weekly) and the crest for [url]'s team. Blocking: call it off the main thread, where [Crest.ensure] is called. */
    fun ensure(c: Context, url: String) {
        val id = idOf(url) ?: return
        val now = System.currentTimeMillis()
        val mf = mapFile(c)
        val stale = !mf.exists() || now - mf.lastModified() > MAP_MAX_AGE_MS
        if (stale && now - mapTried > RETRY_MS / 6) {
            mapTried = now
            Http.get(RAW + "mappings/espn.json", 15_000)?.let { body ->
                runCatching { parse(body) }.getOrNull()?.let { parsed -> mf.writeText(body); map = parsed }
            }
        }
        val path = pathFor(c, id) ?: return
        val f = svgFile(c, path)
        if (f.exists()) return
        synchronized(missed) { if (now - (missed[path] ?: 0L) < RETRY_MS) return }
        val svg = Http.get(RAW + "svg/$path.svg", 15_000)
        if (svg != null && "<path" in svg) f.writeText(svg) else synchronized(missed) { missed[path] = now }
    }

    /** The team's crest as a white-on-transparent mask to tint, or null (then use the ESPN picture). Never touches the network. */
    fun load(c: Context, url: String): Bitmap? {
        if (url.isBlank() || Render.picture(url) == null) return null
        val id = idOf(url) ?: return null
        val path = pathFor(c, id) ?: return null
        synchronized(masks) { masks[path]?.let { return it } }
        val f = svgFile(c, path).takeIf { it.exists() } ?: return null
        val svg = runCatching { SvgGlyph.parse(f.readText()) }.getOrNull() ?: return null
        if (svg.width <= 0f || svg.height <= 0f) return null
        val unit = MASK_PX / max(svg.width, svg.height)
        val bmp = Bitmap.createBitmap(
            ceil(svg.width * unit).toInt().coerceAtLeast(1), ceil(svg.height * unit).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888,
        )
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        svg.draw(Canvas(bmp), 0f, 0f, unit, fill, Paint(Paint.ANTI_ALIAS_FLAG))
        synchronized(masks) { masks[path] = bmp }
        return bmp
    }
}
