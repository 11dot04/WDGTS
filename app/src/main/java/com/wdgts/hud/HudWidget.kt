package com.wdgts.hud

import com.wdgts.core.Awake
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.wdgts.R
import com.wdgts.core.*
import com.wdgts.hud.engine.GlyphRegistry
import com.wdgts.hud.engine.Hud
import com.wdgts.hud.engine.HudColors
import com.wdgts.hud.engine.HudGlyph
import com.wdgts.hud.engine.HudHits
import com.wdgts.hud.engine.HudRenderer
import com.wdgts.hud.engine.HudSizing
import com.wdgts.hud.engine.IconPainter
import com.wdgts.hud.engine.TapRef
import com.wdgts.hud.engine.smartspacer.HudSmartspacerSource
import com.wdgts.hud.engine.smartspacer.SmartspacerIcons
import com.wdgts.hud.engine.smartspacer.SsIconKey
import com.wdgts.widgets.GlyphMask
import com.wdgts.widgets.ImageWidget
import com.wdgts.widgets.Sched
import com.wdgts.widgets.async
import java.util.WeakHashMap
import kotlin.math.max

/**
 * The Nothing-clockface HUD. What it says is decided by [HudComposer]; layout, pills and glyphs live in
 * com.wdgts.hud.engine; this class supplies the schedule, colours, tap zones and the icon painter.
 */
class HudWidget : ImageWidget() {
    override val layoutRes: Int = R.layout.widget_hud
    override val blackStyle: Boolean = false

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        HudPrefs.syncGeometry(c)
        super.onUpdate(c, m, ids)
        val app = c.applicationContext
        if (HudPrefs.usesSmartspacer(app)) HudSmartspacerSource.start(app) { HudWidget().refreshAll(app) }
        async { Weather.refreshIfStale(c); Aqi.refreshIfStale(c); HudFootball.sync(c); refreshAll(c) }
        armFallback(c)                                                                                     // fallback if the listener isn't running
        HudNative.armEdges(c)                                                                              // and the exact moments things start or stop mattering
    }

    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            ACTION_TICK -> {
                HudTools.tick(c)
                if (Awake.interactive(c)) {
                    refreshAll(c)
                    armFallback(c)
                    async { if (HudFootball.sync(c)) refreshAll(c) }
                } else Awake.stale = true                  // nobody is looking: the next screen-on redraws and re-arms
                HudNative.armEdges(c)
            }
            else -> super.onReceive(c, i)
        }
    }

    /**
     * Tap zones: every line is a row of up to five spans (see [HudHits]) laid over the bitmap, so an arrow pill,
     * a title, a chip and a countdown can each be their own target. A widget cannot report where you touched,
     * so spans are sized in pixels to match the layout; everything is anchored to the top.
     */
    override fun bind(ctx: Context, rv: RemoteViews, id: Int) {
        val g = HudGeometry.of(ctx, id)
        val slots = g.size.bodyLines
        val content = HudComposer.compose(ctx, slots)
        val laid = renderer(ctx).lay(g.widthPx, g.heightPx, content, HudPrefs.fill(ctx))
        val pad = Hud.PAD_H * laid.unit
        val pitchPx = Hud.LINE_PITCH * laid.unit
        rv.setViewLayoutMargin(R.id.zone_l1, RemoteViews.MARGIN_TOP, Hud.PAD_V * laid.unit, TypedValue.COMPLEX_UNIT_PX)
        for (i in 0 until Hud.MAX_LINES) {
            val lineId = viewId(ctx, "zone_l${i + 1}")
            if (i >= g.size.lines) {
                rv.setViewVisibility(lineId, View.GONE)
                continue
            }
            rv.setViewVisibility(lineId, View.VISIBLE)
            rv.setViewLayoutHeight(lineId, pitchPx, TypedValue.COMPLEX_UNIT_PX)
            val line = laid.lines.getOrNull(i) ?: emptyList()
            // line 1: the date, the temperature and the marks all belong to the header's tap unless they carry their own
            val fallback = if (i == 0) content.headerTap ?: TapRef(HudSources.LOCAL, HudSources.SETTINGS) else null
            val spans = HudHits.spans(line, laid.unit, pad, g.widthPx.toFloat(), fallback = fallback)
            for (j in 0 until SPANS) {
                val spanId = viewId(ctx, "zone_l${i + 1}_s${j + 1}")
                if (j >= spans.size) {
                    rv.setViewVisibility(spanId, View.GONE)
                    continue
                }
                val s = spans[j]
                var tap = s.tap
                if (i == 0 && tap == null) tap = content.headerTap
                rv.setViewVisibility(spanId, View.VISIBLE)
                rv.setViewLayoutWidth(spanId, max(1f, s.x1 - s.x0), TypedValue.COMPLEX_UNIT_PX)
                rv.setOnClickPendingIntent(spanId, HudTapActivity.pending(ctx, tap, 100 + i * 10 + j))
            }
        }
    }

    private fun viewId(ctx: Context, name: String) = ctx.resources.getIdentifier(name, "id", ctx.packageName)

    override fun Canvas.paint(ctx: Context, w: Int, h: Int) {
        HudPrefs.syncGeometry(ctx, h)
        val p = Palette.of(ctx)
        if (CARD) drawColor(p.surface)
        val ink = if (CARD) p.onSurface else (HudInk.override.get() ?: HudInk.resolve(ctx))
        val content = HudComposer.compose(ctx, HudSizing.of(w, h).bodyLines)
        renderer(ctx).draw(this, w, h, content, HudColors(ink, if (HudPrefs.materialYou(ctx)) ctx.getColor(if (ink == HudInk.DARK) android.R.color.system_accent1_700 else android.R.color.system_accent1_200) else null, HudPrefs.fill(ctx)), iconPainter(ctx))
        if (HudPrefs.showBounds(ctx)) {
            val edge = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.argb(200, 255, 80, 60) }
            drawRect(1.5f, 1.5f, w - 1.5f, h - 1.5f, edge)
        }
    }

    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val coverage = WeakHashMap<Bitmap, Float>()
    private val glyphMasks = HashMap<HudGlyph, Bitmap>()
    private val crestBitmaps = HashMap<String, Bitmap>()
    private val crestPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val crestRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    /** A team crest: in colour, as a grey-toned copy in the HUD's ink, or in colour inside an outlined ring like the pills. */
    private fun drawCrest(ctx: Context, c: Canvas, key: CrestKey, x: Float, cy: Float, size: Float, ink: Int) {
        // Mono: the single-colour crest, tinted in the ink; a team without one (or before it arrives) keeps the greyed ESPN picture
        val mono = if (key.mode == HudFootball.CREST_MONO) com.wdgts.sports.MonoCrest.load(ctx, key.url) else null
        val bmp = mono ?: synchronized(crestBitmaps) {
            crestBitmaps[key.url] ?: com.wdgts.sports.Crest.load(ctx, key.url)?.also {
                if (crestBitmaps.size > 6) crestBitmaps.clear()
                crestBitmaps[key.url] = it
            }
        } ?: return
        val cx = x + size / 2f
        var box = size * 1.25f                                   // a crest reads smaller than a glyph of the same box
        if (key.mode == HudFootball.CREST_RING) {
            crestRing.color = ink
            crestRing.strokeWidth = size * 0.1f
            val r = size * 0.66f
            c.drawCircle(cx, cy, r - crestRing.strokeWidth / 2f, crestRing)
            box = r * 1.2f
        }
        val k = box / max(bmp.width, bmp.height)
        val w = bmp.width * k
        val h = bmp.height * k
        crestPaint.colorFilter = when {
            mono != null -> PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN)
            key.mode == HudFootball.CREST_MONO -> monoFilter(ink)
            else -> null
        }
        c.drawBitmap(bmp, null, RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f), crestPaint)
        crestPaint.colorFilter = null
    }

    /** Luminance of the crest painted in the ink colour, so it keeps its detail but matches the monochrome HUD. */
    private fun monoFilter(ink: Int): ColorMatrixColorFilter {
        val r = Color.red(ink) / 255f
        val g = Color.green(ink) / 255f
        val b = Color.blue(ink) / 255f
        return ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    r * 0.299f, r * 0.587f, r * 0.114f, 0f, 0f,
                    g * 0.299f, g * 0.587f, g * 0.114f, 0f, 0f,
                    b * 0.299f, b * 0.587f, b * 0.114f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    }

    /** One of the HUD's own glyphs as a white mask cropped to its ink, so it can be tinted or knocked out of a pill like an app icon. */
    private fun glyphMask(ctx: Context, g: HudGlyph): Bitmap? = synchronized(glyphMasks) {
        glyphMasks[g]?.let { return it }
        val svg = GlyphRegistry(ctx).glyph(g) ?: return null
        val u = 10f
        val ink = svg.ink
        val bmp = Bitmap.createBitmap(
            kotlin.math.ceil(ink.width() * u).toInt().coerceAtLeast(1), kotlin.math.ceil(ink.height() * u).toInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.WHITE }
        svg.draw(Canvas(bmp), -ink.left * u, -ink.top * u, u, fill, stroke)
        glyphMasks[g] = bmp
        bmp
    }

    /** App icons (monochrome layer) and Smartspacer icons, optically sized; tinted, or cut out of a filled pill. */
    private fun iconPainter(ctx: Context) = IconPainter { key, c, x, cy, size, ink, knock ->
        if (key is CrestKey) {
            drawCrest(ctx, c, key, x, cy, size, ink)
            return@IconPainter
        }
        val mask: Bitmap = when (key) {
            is AppIconKey -> GlyphMask.forPackage(ctx, key.pkg)
            is SsIconKey -> SmartspacerIcons.get(key)
            is GlyphKey -> glyphMask(ctx, key.glyph)
            else -> null
        } ?: return@IconPainter
        val cov = coverage.getOrPut(mask) { GlyphMask.coverage(mask) }
        val target = size * GlyphMask.optical(cov).coerceAtMost(1.08f)   // never bigger than the box: thin artwork used to grow up to 22 %
        val k = target / max(mask.width, mask.height)
        val bw = mask.width * k
        val bh = mask.height * k
        val left = x + (size - bw) / 2f
        val top = cy - bh / 2f
        if (knock) {
            iconPaint.colorFilter = null
            iconPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        } else {
            iconPaint.xfermode = null
            iconPaint.colorFilter = PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN)
        }
        c.drawBitmap(mask, null, RectF(left, top, left + bw, top + bh), iconPaint)
        iconPaint.xfermode = null
    }

    companion object {
        const val ACTION_TICK = "com.wdgts.HUD_TICK"

        /** The five-minute fallback tick. It never wakes the phone, and it is not re-armed while the screen is off. */
        fun armFallback(c: Context) = Sched.armQuiet(c, HudWidget::class.java, ACTION_TICK, System.currentTimeMillis() + 5 * 60_000L, 70)
        private const val SPANS = 5

        /** The HUD as the app's previews draw it, in [ink] (null: as the wallpaper decides, like the real widget). */
        fun previewInk(c: Context, w: Int, h: Int, ink: Int?): Bitmap {
            HudInk.override.set(ink)
            try { return HudWidget().preview(c, w, h) } finally { HudInk.override.remove() }
        }

        /** true = draw the palette surface behind the text; false = transparent, white ink (the Nothing look). */
        private const val CARD = false

        /** 'wght' axis for a variable Geist Mono: regular body text, bold text inside pills, like the reference. */
        private const val WEIGHT_BODY = 400
        private const val WEIGHT_PILL = 650

        @Volatile private var cached: HudRenderer? = null

        private fun renderer(ctx: Context): HudRenderer = cached ?: synchronized(this) {
            cached ?: HudRenderer(typeface(ctx), GlyphRegistry(ctx), WEIGHT_BODY, WEIGHT_PILL).also { cached = it }
        }

        /** A Geist Mono file in assets/fonts (any file name containing "geist" and "mono"), else the app's mono font. */
        private fun typeface(ctx: Context): Typeface {
            val files = runCatching { ctx.assets.list("fonts") }.getOrNull().orEmpty()
            val f = files.firstOrNull { it.contains("geist", ignoreCase = true) && it.contains("mono", ignoreCase = true) }
            if (f != null) runCatching { return Typeface.createFromAsset(ctx.assets, "fonts/$f") }
            return Fonts.mono(ctx)
        }
    }
}
