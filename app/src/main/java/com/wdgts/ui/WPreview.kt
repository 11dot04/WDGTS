@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.wdgts.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wdgts.core.AodFilter
import com.wdgts.core.Look
import com.wdgts.core.Render
import com.wdgts.f1.F1Widget
import com.wdgts.hud.HudWidget
import com.wdgts.music.MusicDepthWidget
import com.wdgts.music.MusicFrameWidget
import com.wdgts.music.MusicRoundWidget
import com.wdgts.sports.TeamWidget
import com.wdgts.widgets.CountdownBrutalWidget
import com.wdgts.widgets.CountdownGiantWidget
import com.wdgts.widgets.KanjiGiantWidget
import com.wdgts.widgets.TithiEditorialWidget
import com.wdgts.widgets.CountdownShapeWidget
import com.wdgts.widgets.ExamplesWidget
import com.wdgts.widgets.KanjiWidget
import com.wdgts.widgets.StreaksWidget
import com.wdgts.widgets.BreatheWidget
import com.wdgts.widgets.TithiWidget
import com.wdgts.wiki.WikiBodyWidget
import com.wdgts.wiki.WikiWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.wdgts.hud.HudInk
import com.wdgts.hud.engine.Hud
import com.wdgts.hud.HudPrefs
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.drawscope.DrawScope

// ==========================================================
// LIVE PREVIEWS
// Every widget draws itself into a bitmap; the app asks the very same drawing code for a picture at the widget's
// usual size. So a preview is never a mock-up: change a setting and the picture is what the home screen will show.
// ==========================================================

/** Bumped whenever a setting changes; every preview on screen redraws shortly after. */
object Preview {
    var tick by mutableIntStateOf(0)
        private set

    fun bump() { tick++ }
}

class WidgetKind(
    val id: String,
    val label: String,
    /** Short label for the little switcher under a preview. */
    val short: String,
    /** Grid size as launchers count it, for example "2×2". */
    val size: String,
    val cls: Class<*>,
    /** The size to draw at, in dp (what a launcher usually gives that many cells). */
    val wDp: Int,
    val hDp: Int,
    /** For a widget that writes straight on the wallpaper (the HUD): draws it in the given ink (null = its own choice). */
    val drawInk: ((Context, Int, Int, Int?) -> Bitmap)? = null,
    val draw: (Context, Int, Int) -> Bitmap,
) {
    val ratio: Float get() = wDp.toFloat() / hDp
}

object Kinds {
    val Hud = WidgetKind(
        "hud", "HUD", "HUD", "5×2", HudWidget::class.java, 350, 150,
        // the app shows it against its own background, so it writes in the ink that reads on that, unless the setting fixes one
        drawInk = { c, w, h, ink ->
            HudWidget.previewInk(c, w, h, when (HudPrefs.ink(c)) { HudInk.ALWAYS_LIGHT -> HudInk.LIGHT; HudInk.ALWAYS_DARK -> HudInk.DARK; else -> ink })
        },
    ) { c, w, h -> HudWidget().preview(c, w, h) }
    val Tithi = WidgetKind("tithi", "Panchang", "TITHI", "2×2", TithiWidget::class.java, 156, 156) { c, w, h -> TithiWidget.preview(c, w, h) }
    val Streaks = WidgetKind("streaks", "Streaks", "STREAKS", "2×2 +3×3", StreaksWidget::class.java, 156, 156) { c, w, h -> StreaksWidget.preview(c, w, h) }
    val Kanji = WidgetKind("kanji", "Kanji", "KANJI", "2×2", KanjiWidget::class.java, 156, 156) { c, w, h -> KanjiWidget.preview(c, w, h) }
    val Examples = WidgetKind("examples", "Kanji examples", "WORDS", "2×2", ExamplesWidget::class.java, 156, 156) { c, w, h -> ExamplesWidget.preview(c, w, h) }
    val CountdownSwiss = WidgetKind("cd_swiss", "Countdown · Swiss", "SWISS", "2×2", CountdownBrutalWidget::class.java, 156, 156) { c, w, h -> CountdownBrutalWidget().preview(c, w, h) }
    val CountdownShape = WidgetKind("cd_shape", "Countdown · Shape", "SHAPE", "2×2", CountdownShapeWidget::class.java, 156, 156) { c, w, h -> CountdownShapeWidget().preview(c, w, h) }
    val CountdownGiant = WidgetKind("cd_giant", "Countdown · Giant", "GIANT", "2×2", CountdownGiantWidget::class.java, 156, 156) { c, w, h -> CountdownGiantWidget().preview(c, w, h) }
    val TithiEditorial = WidgetKind("tithi_editorial", "Panchang · Editorial", "EDITORIAL", "2×2", TithiEditorialWidget::class.java, 156, 156) { c, w, h -> TithiEditorialWidget().preview(c, w, h) }
    val KanjiGiant = WidgetKind("kanji_giant", "Kanji · Giant", "GIANT", "2×2", KanjiGiantWidget::class.java, 156, 156) { c, w, h -> KanjiGiantWidget().preview(c, w, h) }
    val MusicDepth = WidgetKind("music_depth", "Music · Depth", "DEPTH", "2×2", MusicDepthWidget::class.java, 156, 156) { c, w, h -> MusicDepthWidget().preview(c, w, h) }
    val MusicFrame = WidgetKind("music_frame", "Music · Frame", "FRAME", "2×2", MusicFrameWidget::class.java, 156, 156) { c, w, h -> MusicFrameWidget().preview(c, w, h) }
    val MusicRound = WidgetKind("music_round", "Music · Round", "ROUND", "2×2", MusicRoundWidget::class.java, 156, 156) { c, w, h -> MusicRoundWidget().preview(c, w, h) }
    val Team = WidgetKind("team", "Team match", "TEAM", "2×2", TeamWidget::class.java, 156, 156) { c, w, h -> TeamWidget().preview(c, w, h) }
    val F1 = WidgetKind("f1", "Formula 1", "F1", "2×2 +4×2", F1Widget::class.java, 156, 156) { c, w, h -> F1Widget().preview(c, w, h) }
    val Wiki = WidgetKind("wiki", "Wikipedia", "ARTICLE", "2×2", WikiWidget::class.java, 156, 156) { c, w, h -> WikiWidget().preview(c, w, h) }
    val WikiBody = WidgetKind("wiki_body", "Wikipedia text", "TEXT", "2×2", WikiBodyWidget::class.java, 156, 156) { c, w, h -> WikiBodyWidget().preview(c, w, h) }

    /** Gallery order. */
    val Breathe = WidgetKind("breathe", "Breathe", "BREATHE", "2×2", BreatheWidget::class.java, 156, 156) { c, w, h -> BreatheWidget.preview(c, w, h) }

    val all = listOf(Hud, Breathe, Tithi, TithiEditorial, Streaks, CountdownSwiss, CountdownShape, CountdownGiant, MusicDepth, MusicFrame, MusicRound, Team, F1, Kanji, KanjiGiant, Examples, Wiki, WikiBody)
}

/** The widget's picture, scaled to fit the space it is given (keeps the widget's own proportions). */
@Composable
fun WidgetImage(
    kind: WidgetKind,
    modifier: Modifier = Modifier,
    radius: Dp = 24.dp,
    /** No backdrop box behind it: only the widget's own shape is drawn (still rounded, so a square card has soft corners). */
    plain: Boolean = false,
    /** For a widget that writes on the wallpaper (the HUD): the ink to draw it in. Null picks the one that reads on the backdrop. */
    ink: Int? = null,
    /** Draw it at this size in dp instead of the kind's own, and show it at exactly that size (no scaling). */
    drawDp: Pair<Float, Float>? = null,
    /** Draw it as an always-on display would: no pictures, white outlines on nothing (for the variants panel). */
    aod: Boolean = false,
    /** In [aod] mode: told whether the widget has a card behind it, so the caller can outline the card to follow its own shape. */
    onCard: ((Boolean) -> Unit)? = null,
) {
    val c = LocalContext.current
    val density = LocalDensity.current.density
    // Widgets are drawn for a wallpaper and follow the phone's light or dark, not the app's: the backdrop does the same.
    val sysDark = (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val back = if (sysDark) Color(0xFF0C0C0C) else Color(0xFFF3F1EA)
    val effInk: Int? = if (aod) (if (kind.drawInk != null) HudInk.LIGHT else null)
    else ink ?: if (kind.drawInk != null) (if (back.luminance() > 0.5f) HudInk.DARK else HudInk.LIGHT) else null
    val dw = drawDp?.first ?: kind.wDp.toFloat()
    val dh = drawDp?.second ?: kind.hDp.toFloat()
    var bmp by remember(kind.id) { mutableStateOf<ImageBitmap?>(null) }
    val tick = Preview.tick
    if (kind.drawInk != null) {
        // the HUD has a clock on it: redraw as the minute changes, only while the app is on screen
        var shown by remember { mutableStateOf(true) }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { shown = true }
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { shown = false }
        LaunchedEffect(shown) {
            while (shown) {
                delay(60_000L - System.currentTimeMillis() % 60_000L + 250L)
                Preview.bump()
            }
        }
    }
    LaunchedEffect(kind.id, tick, effInk, dw, dh, aod) {
        // The widget itself is redrawn first; wait a moment so the picture agrees with it.
        if (bmp != null) delay(300)
        val w = (dw * density).toInt()
        val h = (dh * density).toInt()
        val app = c.applicationContext
        val b = withContext(Dispatchers.Default) {
            runCatching {
                val di = kind.drawInk
                val draw = { if (effInk != null && di != null) di(app, w, h, effInk) else kind.draw(app, w, h) }
                if (aod) {
                    if (kind.drawInk == null) {
                        // the widget's own drawing in the black style: white outlines and lettering, no pictures, no filter
                        val pic = Look.aod { draw() }
                        if (Look.drewVector()) Look.sawCard() to pic.asImageBitmap()
                        else AodFilter.apply(pic, density).let { it.hasCard to it.bitmap.asImageBitmap() }
                    } else {
                        // the HUD writes straight onto the wallpaper: its finished picture gets the outline pass
                        val runs = ArrayList<Render.TextRun>()
                        val r = AodFilter.apply(Render.recordingText(runs) { Render.withoutPictures(draw) }, density, runs)
                        r.hasCard to r.bitmap.asImageBitmap()
                    }
                } else false to draw().asImageBitmap()
            }.getOrNull()
        }
        if (b != null) { bmp = b.second; onCard?.invoke(b.first) }
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val r = dw / dh
        val fitW = if (maxWidth / maxHeight > r) maxHeight * r else maxWidth
        val fitH = fitW / r
        val shape = RoundedCornerShape(radius)
        Box(if (plain || aod) Modifier.size(fitW, fitH).clip(shape) else Modifier.size(fitW, fitH).clip(shape).background(back)) {
            val shown = bmp
            if (shown != null) Image(shown, kind.label, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        }
    }
}

/** The dotted drawing-board under a preview, with crop marks in the corners. Off with "Micrographics". */
@Composable
fun StageGrid(modifier: Modifier = Modifier) {
    val p = LocalW.current
    if (!UiPrefs.micro) return
    Canvas(modifier) {
        val step = 14.dp.toPx()
        val r = 1.1.dp.toPx()
        var y = step / 2
        while (y < size.height) {
            var x = step / 2
            while (x < size.width) { drawCircle(p.outline, r, Offset(x, y)); x += step }
            y += step
        }
        val m = 10.dp.toPx(); val l = 10.dp.toPx(); val sw = 1.5.dp.toPx()
        fun mark(cx: Float, cy: Float, sx: Float, sy: Float) {
            drawLine(p.soft, Offset(cx, cy), Offset(cx + sx * l, cy), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(p.soft, Offset(cx, cy), Offset(cx, cy + sy * l), strokeWidth = sw, cap = StrokeCap.Round)
        }
        mark(m, m, 1f, 1f); mark(size.width - m, m, -1f, 1f)
        mark(m, size.height - m, 1f, -1f); mark(size.width - m, size.height - m, -1f, -1f)
    }
}

/** A small accent dot that breathes: "this is live". Still when motion is reduced. */
@Composable
private fun LiveDot() {
    val p = LocalW.current
    val a = if (WMotion.enabled) {
        val t by rememberInfiniteTransition(label = "live").animateFloat(
            0.35f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse), label = "liveAlpha",
        )
        t
    } else 1f
    Box(Modifier.size(7.dp).alpha(a).clip(CircleShape).background(p.acidText))
}

@Composable
private fun MiniChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalW.current
    Box(
        Modifier.height(26.dp).clip(CircleShape)
            .background(if (selected) p.acid else p.paper)
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = wMono(10, if (selected) p.onAcid else p.soft, FontWeight.Bold, 1f)) }
}

/** Every poster title is set at this width axis, so the type looks the same on every screen; only its size changes. */
internal const val POSTER_WDTH = 100f

/**
 * The back arrow is the same size and in the same place on every screen (dp), so it is always where a thumb expects it:
 * [ARROW_DP] across, [ARROW_X_DP] from the left edge, its centre [ARROW_CY_DP] above the bottom of the screen. The line it
 * sits before is indented by [ARROW_ROOM_DP] (the arrow plus the gap after it).
 */
internal const val ARROW_DP = 46f
internal const val ARROW_ROOM_DP = 58f
internal const val ARROW_X_DP = 8f
internal const val ARROW_CY_DP = 64f

/** The distance between two lines of a title (baseline to baseline), as a fraction of the font size. Tight, like the mock. */
internal const val POSTER_LEAD = 0.86f

/** The room below the last baseline, as a fraction of the font size: a descender bleeds a little off the screen. */
internal const val POSTER_DESC = 0.14f

/** One line of a poster title; the arrow, when it has one, is set before the text (and takes the place of an indent). */
internal class PosterLine(val text: String, val arrow: Boolean = false)

/** The lines of a title, and the line the widget sits above in the notch after its first letter (null: it sits over the title's corner or above it). */
internal class PosterPlan(val lines: List<PosterLine>, val widgetLine: Int? = null)

/**
 * What each screen's poster title says: caps with the vowels dropped, like the app's own name (WDGTS), and where it breaks.
 * Every title is set at the same size ([POSTER_SIZE_FRAC] of the width), so these were measured with the real font to land
 * at about the same bleed: from just touching the edge to the last letter a little over half cut off. A few screens are
 * named a little differently where the plain word came out too long or too short (Complications is Signals, Widgets is
 * Gallery, Test is Demo, Access is Perms, Remote is Buttons, Ranking is Order, Breathe is Relax). The hue of a screen is still looked up
 * by its real title, so none of that moves a colour.
 */
private val PosterNames: Map<String, List<String>> = mapOf(
    "panchang" to listOf("PN", "CHNG"), "streaks" to listOf("STRKS"), "countdown" to listOf("CN", "TDWN"),
    "wikipedia" to listOf("WKPD"), "sports" to listOf("SPRTS"), "music" to listOf("MUSIC"), "study" to listOf("STUDY"),
    "breathe" to listOf("RELAX"), "complications" to listOf("SGNLS"), "test" to listOf("DEMO"), "remote" to listOf("BTTNS"),
    "ranking" to listOf("ORDR"), "chips" to listOf("CHIPS"), "widgets" to listOf("GLLRY"), "access" to listOf("PERMS"),
    "wdgts" to listOf("WD", "GTS"),
)

/** The lines a title is set on: its entry in [PosterNames], or the word itself in caps. */
private fun posterLines(text: String): List<String> {
    if (text.isBlank()) return emptyList()
    return PosterNames[text.lowercase()] ?: listOf(text.uppercase())
}

internal fun posterPlan(title: String, arrow: Boolean = true): PosterPlan {
    // The HUD is written out in full, "Heads-Up Display". The arrow is before the last line, where it is on every screen, and
    // the widget sits above the first line, in the notch between the H and the d.
    if (title.equals("HUD", ignoreCase = true)) {
        return PosterPlan(listOf(PosterLine("Heads-"), PosterLine("Up"), PosterLine("Display", arrow = arrow)), widgetLine = 0)
    }
    val parts = posterLines(title)
    return PosterPlan(parts.mapIndexed { i, t -> PosterLine(t, arrow = arrow && i == parts.lastIndex) })
}

/** What the poster layout needs to know about the type: how wide a piece of text is, and how tall a capital is. */
internal class PosterMetrics(val widthOf: (String, Float) -> Float, val capRatio: Float, val xRatio: Float = 0.5f)

@Composable
internal fun rememberPosterMetrics(): PosterMetrics {
    val measurer = rememberTextMeasurer()
    val d = LocalDensity.current
    val c = LocalContext.current
    return remember(measurer, d, c) {
        fun style(size: Float) = TextStyle(
            fontFamily = WFonts.poster(c, POSTER_WDTH), fontWeight = FontWeight.Light,
            fontSize = with(d) { size.dp.toSp() }, letterSpacing = with(d) { (-0.02f * size).dp.toSp() },
        )
        val widthOf = { text: String, size: Float ->
            with(d) { measurer.measure(AnnotatedString(text), style(size), softWrap = false, maxLines = 1).size.width.toDp().value }
        }
        // the capital H, measured from its outline, so the layout knows where a line's cap-height sits above its baseline
        val cap = runCatching {
            val b = measurer.measure(AnnotatedString("H"), style(100f), softWrap = false, maxLines = 1).getPathForRange(0, 1).getBounds()
            with(d) { b.height.toDp().value } / 100f
        }.getOrDefault(0.72f)
        // the lowercase x, the same way: the height of the letters between the baseline and the top of an e or an a
        val xh = runCatching {
            val b = measurer.measure(AnnotatedString("x"), style(100f), softWrap = false, maxLines = 1).getPathForRange(0, 1).getBounds()
            with(d) { b.height.toDp().value } / 100f
        }.getOrDefault(0.5f)
        PosterMetrics(widthOf, cap.coerceIn(0.5f, 0.9f), xh.coerceIn(0.3f, 0.7f))
    }
}

/** Every poster title is set at this fraction of the screen's width (about 129dp on a 403dp screen), on every screen. */
internal const val POSTER_SIZE_FRAC = 0.32f

/**
 * The font size of a title: the same on every screen, so the titles read as one system and only their length decides how far
 * each one runs off the edge. (The plan and the measurer are kept in the signature for the call sites.)
 */
@Suppress("UNUSED_PARAMETER")
internal fun fitPosterSize(plan: PosterPlan, widthDp: Float, widthOf: (String, Float) -> Float): Float =
    widthDp * POSTER_SIZE_FRAC

/** The height of the title's box (dp): from the top of the first line's capitals to the bottom of the bleed. */
internal fun posterBoxHeight(plan: PosterPlan, size: Float, m: PosterMetrics): Float =
    if (plan.lines.isEmpty()) 0f else m.capRatio * size + (plan.lines.size - 1) * size * POSTER_LEAD + size * POSTER_DESC

/** The poster type, drawn with the text engine at exact baselines, so the spacing is the same on every screen. */
private fun DrawScope.drawPosterArrow(origin: Offset, a: Float, color: Color) {
    val sw = a * 0.15f
    drawLine(color, Offset(origin.x + a * 0.98f, origin.y + a / 2f), Offset(origin.x + a * 0.04f, origin.y + a / 2f), strokeWidth = sw, cap = StrokeCap.Round)
    val head = Path().apply {
        moveTo(origin.x + a * 0.52f, origin.y + a * 0.06f)
        quadraticTo(origin.x + a * 0.46f, origin.y + a * 0.38f, origin.x + a * 0.04f, origin.y + a / 2f)
        quadraticTo(origin.x + a * 0.46f, origin.y + a * 0.62f, origin.x + a * 0.52f, origin.y + a * 0.94f)
    }
    drawPath(head, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The small back arrow of the docked header. */
@Composable
private fun PosterArrow(sizeDp: Float, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(sizeDp.dp)) { drawPosterArrow(Offset.Zero, size.width, color) }
}

/**
 * The huge title, set at [size]: its lines left-aligned, bleeding a little off the right edge. Drawn on a canvas at exact
 * baselines (a line's pitch is [POSTER_LEAD] of the size), with the back arrow before any line that has one. The box is as
 * tall as [posterBoxHeight]; put it at the bottom of the screen.
 */
@Composable
internal fun PosterTitle(plan: PosterPlan, fontDp: Float, m: PosterMetrics, ink: Color, accent: Color, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val d = LocalDensity.current
    val c = LocalContext.current
    val pitch = fontDp * POSTER_LEAD
    val capH = m.capRatio * fontDp
    val style = remember(fontDp, ink) {
        TextStyle(
            fontFamily = WFonts.poster(c, POSTER_WDTH), fontWeight = FontWeight.Light,
            fontSize = with(d) { fontDp.dp.toSp() }, letterSpacing = with(d) { (-0.02f * fontDp).dp.toSp() }, color = ink,
        )
    }
    val layouts = remember(plan, style) { plan.lines.map { measurer.measure(AnnotatedString(it.text), style, softWrap = false, maxLines = 1) } }
    val label = plan.lines.joinToString("") { it.text }
    Box(modifier.fillMaxWidth().height(posterBoxHeight(plan, fontDp, m).dp).semantics { contentDescription = label }) {
        Canvas(Modifier.fillMaxSize()) {
            plan.lines.forEachIndexed { i, line ->
                val baseline = (capH + i * pitch) * density
                val x0 = (0f + (if (line.arrow) ARROW_ROOM_DP else 0f)) * density
                drawText(layouts[i], topLeft = Offset(x0, baseline - layouts[i].firstBaseline))
                if (line.arrow) {
                    // fixed size and place: only the line it is before moves with the type
                    val a = ARROW_DP * density
                    drawPosterArrow(Offset(ARROW_X_DP * density, size.height - ARROW_CY_DP * density - a / 2f), a, accent)
                }
            }
        }
        // the arrow is the way back: a generous tap target over it
        if (plan.lines.any { it.arrow }) {
            Box(
                Modifier
                    .offset(y = (posterBoxHeight(plan, fontDp, m) - ARROW_CY_DP - 28f).dp)
                    .size(width = (ARROW_ROOM_DP + 14f).dp, height = 56.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onBack() },
            )
        }
    }
}

/** The poster type for the small header. */
@Composable
private fun posterStyle(sizeDp: Float, color: Color): TextStyle {
    val c = LocalContext.current
    val d = LocalDensity.current
    return TextStyle(
        fontFamily = WFonts.poster(c, POSTER_WDTH), fontWeight = FontWeight.Light,
        fontSize = with(d) { sizeDp.dp.toSp() }, lineHeight = with(d) { (sizeDp * 1.1f).dp.toSp() },
        letterSpacing = with(d) { (-0.02f * sizeDp).dp.toSp() }, color = color,
    )
}

/** A switcher chip on the poster, drawn in the poster's own ink. */
@Composable
private fun StageChip(text: String, selected: Boolean, tint: WTint, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) tint.ink else Color.Transparent)
            .border(1.5.dp, tint.ink.copy(alpha = if (selected) 1f else 0.55f), shape)
            .clickable { onClick() }
            .padding(horizontal = 11.dp, vertical = 5.dp),
    ) { Text(text, style = wMono(10, if (selected) tint.bottom else tint.ink, FontWeight.Bold, 1.2f)) }
}

/**
 * The poster half of a detail screen (see WSubFrame): the screen's gradient, the title, the widget at real size and a
 * little data. Drawn full screen. Pulling it up opens the settings sheet; as the sheet opens, the title folds into a
 * header on top and the widget shrinks to sit under it.
 *
 * The title is set at the size where its longest piece just overflows the screen. The widget sits beside the first line
 * with its bottom on that line's baseline, if that line is short enough that the widget hides at most a fifth of it;
 * otherwise it sits above the title. The HUD sits above the "Heads-" of "Heads-Up Display", in the notch after the H, drawn
 * at its real scale in the width there. The widget is drawn without a backdrop. The numbers go in the empty space above. With several widgets on
 * one screen, small chips switch which is shown. [height] is kept for older callers and ignored.
 */
@Composable
fun PreviewStage(
    kinds: List<WidgetKind>,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") height: Dp = 148.dp,
    title: String? = null,
    spec: List<SpecItem> = emptyList(),
) {
    val p = LocalW.current
    val ctl = LocalSheet.current
    val onBack = LocalOnBack.current
    val density = LocalDensity.current
    val tint = remember(title, p.dark) { tintFor(hueFor(title), p.dark) }
    var sel by remember(kinds.firstOrNull()?.id) { mutableIntStateOf(0) }
    val kind = if (kinds.isEmpty()) null else kinds[sel.coerceIn(0, kinds.lastIndex)]
    val plan = remember(title) { posterPlan(title.orEmpty()) }
    val m = rememberPosterMetrics()
    val vc = LocalVariants.current
    var pullingVariants by remember { mutableStateOf(false) }
    val pageActive = LocalPageActive.current
    // the page on screen tells the panel which variants it has and which is showing
    if (vc != null && pageActive) SideEffect { vc.set = VariantSet(kinds, sel) { sel = it } }
    val openFlag = { ctl?.fraction ?: 0f }
    val showBig by remember { derivedStateOf { openFlag() < 0.6f } }
    val showSmall by remember { derivedStateOf { openFlag() > 0.4f } }

    BoxWithConstraints(
        modifier.fillMaxSize().draggable(
            // pulling anywhere on the poster, the widget included, opens the sheet; pulling the header down closes it
            orientation = Orientation.Vertical,
            enabled = ctl != null,
            state = rememberDraggableState { dy ->
                // pulling down on a closed poster brings the variants panel down over it (if there is more than one variant)
                val sheetClosed = (ctl?.fraction ?: 0f) <= 0.001f
                if (vc != null && vc.available && sheetClosed && (dy > 0f || vc.fraction > 0.001f)) {
                    pullingVariants = true
                    vc.dragBy(dy)
                } else ctl?.dragBy(dy)
            },
            onDragStopped = { v ->
                if (pullingVariants) { pullingVariants = false; vc?.settle(v) } else ctl?.settle(v)
            },
        ),
    ) {
        val w = maxWidth.value
        val h = maxHeight.value
        val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding().value

        // the title: its size, and where its baselines fall (dp from the top of the screen)
        val size = remember(plan, w, m) { fitPosterSize(plan, w, m.widthOf) }
        val pitch = size * POSTER_LEAD
        val capH = m.capRatio * size
        val boxH = posterBoxHeight(plan, size, m)
        val titleTop = h - boxH // the top of the first line's capitals
        fun baseline(i: Int) = titleTop + capH + i * pitch

        // the widget, as it sits on the poster (dp): where, and how big
        val natW = kind?.wDp?.toFloat() ?: 0f
        val natH = kind?.hDp?.toFloat() ?: 0f
        var wR = natW
        var hR = natH
        var xR = w - natW - 20f
        var yR = 0f
        var drawDp: Pair<Float, Float>? = null
        val lineK = plan.widgetLine
        if (kind != null && lineK != null) {
            // above the first line, in the notch between the H and the d: from just right of the H to the screen's edge (riding
            // the d's ascender is fine), its bottom on the line of the lowercase letters' tops. The HUD sets its type by its width,
            // so a wider box is bigger text; the height is exactly what the HUD needs to show its lines at that width.
            val line = plan.lines[lineK]
            val lineX0 = 0f + (if (line.arrow) ARROW_ROOM_DP else 0f)
            xR = lineX0 + m.widthOf(line.text.take(1), size) + 6f
            wR = (w - 12f - xR).coerceAtLeast(120f)
            hR = Hud.HEIGHT_UNITS * wR / Hud.WIDTH_UNITS
            yR = baseline(lineK) - m.xRatio * size - hR
            drawDp = wR to hR
        } else if (kind != null) {
            val first = plan.lines.firstOrNull()
            val firstW = if (first == null) 0f else m.widthOf(first.text, size) - size * 0.035f + (if (first.arrow) ARROW_ROOM_DP else 0f)
            val covered = if (firstW > xR) (firstW - xR) / firstW else 0f
            yR = if (natW <= w * 0.46f && covered <= 0.18f) baseline(0) - natH // beside the first line, bottom on its baseline
            else titleTop - size * 0.10f - natH - 14f                          // above the title, clear of its ascenders
        }
        yR = yR.coerceAtLeast(status + 64f)
        val narrow = kind != null && lineK == null && natW <= w * 0.46f

        // where the widget goes when the sheet is open (dp): to the right, under the small title
        val titleRowH = 52f
        val widgetRowH = 76f
        val sD = if (kind == null) 1f else minOf(widgetRowH / hR, 170f / wR)
        val xD = w - 18f - wR * sD
        val yD = status + 8f + titleRowH + 8f
        val dockDp = status + 8f + titleRowH + (if (kind != null) 8f + widgetRowH else 0f) + 12f
        SideEffect { ctl?.dockPx = with(density) { dockDp.dp.toPx() } }

        // the atmosphere, and the ink a see-through widget (the HUD) writes in on it: dark where the gradient is light
        // on a page of the widget pager the backdrop is drawn once behind all the pages, so it can flow from one hue to the next
        if (!LocalSharedBackdrop.current) Box(Modifier.fillMaxSize().posterBackdrop(hueFor(title), p.dark))
        val widgetInk: Int? = if (kind?.drawInk != null) {
            val fx = ((xR + wR / 2f) / w).coerceIn(0f, 1f)
            val fy = ((yR + hR / 2f) / h).coerceIn(0f, 1f)
            if (backdropLuma(hueFor(title), p.dark, fx, fy, w / h) > 0.40f) HudInk.DARK else HudInk.LIGHT
        } else null

        // the poster
        Box(Modifier.fillMaxSize()) {
            if (showBig) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = (1f - 2f * openFlag()).coerceIn(0f, 1f) }) {
                    // the top line: what it is, and the way into the settings
                    Row(
                        // the same place on every page: it only cross-fades when the page changes
                        Modifier.pageHold().fillMaxWidth().padding(top = (status + 14f).dp, start = 20.dp, end = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            // the way into the variants panel (the same as pulling the poster down); nothing on a screen with one variant
                            if (vc != null && vc.available && (vc.fraction) < 0.5f) {
                                Text(
                                    "VARIANTS ↓", style = wMono(10, tint.ink, FontWeight.Bold, 1.4f),
                                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable { vc.open() }.padding(horizontal = 6.dp, vertical = 8.dp),
                                )
                            }
                        }
                        // with the variants panel down, the way out of it is here, in thumb's reach, not up in its own corner
                        val variantsDown = (vc?.fraction ?: 0f) > 0.5f
                        Text(
                            if (variantsDown) "CLOSE ↑" else "SETTINGS ↑", style = wMono(10, tint.ink, FontWeight.Bold, 1.4f),
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .clickable { if (variantsDown) vc?.close() else ctl?.open() }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                        )
                    }

                    // the numbers, in the empty space above the widget
                    if (spec.isNotEmpty()) {
                        val roomTop = status + 64f
                        val roomBottom = minOf(if (kind != null) yR else titleTop, titleTop) - 56f
                        val specY = roomTop + (roomBottom - roomTop - 74f).coerceAtLeast(0f) * 0.45f
                        Row(
                            Modifier.pageSlide(2).offset(y = specY.dp).fillMaxWidth().padding(horizontal = 20.dp),
                            horizontalArrangement = if (spec.size > 1) Arrangement.SpaceBetween else Arrangement.Start,
                        ) {
                            spec.forEach { item ->
                                Column {
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text(item.value, style = wDisplay(56, tint.ink, wdth = 100f, lineHeight = 58, spacing = -1f), maxLines = 1, softWrap = false)
                                        if (item.unit != null) Text(item.unit, style = wMono(12, tint.ink, FontWeight.Bold, 0f), modifier = Modifier.padding(start = 3.dp, top = 6.dp))
                                    }
                                    Text(item.caption.uppercase(), style = wMono(9, tint.soft, FontWeight.Medium, 1.2f))
                                }
                            }
                        }
                    }

                    // the switcher: beside a narrow widget, above a wide one
                    if (kind != null && kinds.size > 1 && lineK == null && vc == null) {
                        FlowRow(
                            Modifier.pageSlide(3).offset(x = 20.dp, y = (if (narrow) yR else yR - 34f).dp).width((if (narrow) xR - 36f else w - 40f).coerceAtLeast(60f).dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) { kinds.forEachIndexed { i, k -> StageChip(k.short, i == sel, tint) { sel = i } } }
                    }

                    // the title
                    if (plan.lines.isNotEmpty()) PosterTitle(plan, size, m, tint.ink, tint.accent, onBack, Modifier.align(Alignment.BottomStart).pageSlide(0))
                }
            }
        }

        // the widget itself: one element that glides from the poster to the header
        if (kind != null) {
            Box(
                Modifier
                    .pageSlide(1)
                    .offset(x = xR.dp, y = yR.dp)
                    .size(wR.dp, hR.dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        val e = ctl?.fraction ?: 0f
                        val s = lerp(1f, sD, e)
                        scaleX = s
                        scaleY = s
                        translationX = (xD - xR).dp.toPx() * e
                        translationY = (yD - yR).dp.toPx() * e
                    },
            ) { WidgetImage(kind, Modifier.fillMaxSize(), radius = 26.dp, plain = true, ink = widgetInk, drawDp = drawDp) }
        }

        // the header that the title folds into when the sheet is open
        if (showSmall) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = (2f * openFlag() - 1f).coerceIn(0f, 1f) }) {
                Row(
                    Modifier.padding(top = (status + 8f).dp, start = 14.dp).height(titleRowH.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).clickable { onBack() },
                        contentAlignment = Alignment.Center,
                    ) { PosterArrow(26f, tint.accent) }
                    Text(
                        title.orEmpty(), style = posterStyle(40f, tint.ink), maxLines = 1, softWrap = false,
                        modifier = Modifier.padding(start = 6.dp, end = 14.dp),
                    )
                }
                if (kind != null) {
                    Column(
                        Modifier.offset(x = 20.dp, y = yD.dp).width((xD - 20f - 10f).coerceAtLeast(40f).dp).height(widgetRowH.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (kinds.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            kinds.forEachIndexed { i, k -> StageChip(k.short, i == sel, tint) { sel = i } }
                        }
                        if (spec.isNotEmpty()) {
                            if (kinds.size > 1) Spacer(Modifier.height(8.dp))
                            Text(
                                spec.joinToString("   ") { it.value + (it.unit ?: "") },
                                style = wMono(12, tint.ink, FontWeight.Bold, 0.6f), maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Asks the launcher to pin the widget; if it can't, says where to find it. */
fun pinWidget(c: Context, kind: WidgetKind) {
    val m = AppWidgetManager.getInstance(c)
    if (m.isRequestPinAppWidgetSupported) {
        m.requestPinAppWidget(ComponentName(c, kind.cls), null, null)
    } else {
        Toast.makeText(c, "Long-press the home screen, then Widgets, then WDGTS", Toast.LENGTH_LONG).show()
    }
}

/** One widget in the gallery: its preview, its name and size, and the Add button. */
@Composable
fun WidgetCard(kind: WidgetKind, onAdd: () -> Unit) {
    val p = LocalW.current
    Column(Modifier.fillMaxWidth().wSurface(RoundedCornerShape(26.dp))) {
        Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
            StageGrid(Modifier.fillMaxSize())
            WidgetImage(kind, Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp))
        }
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 2.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(kind.label, style = wBody(17, 700))
                Spacer(Modifier.height(2.dp))
                Text(kind.size, style = wMono(11, p.soft, FontWeight.Medium, 1.4f))
            }
            WButton("Add", onAdd)
        }
    }
}
