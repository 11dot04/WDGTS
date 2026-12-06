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
    val draw: (Context, Int, Int) -> Bitmap,
) {
    val ratio: Float get() = wDp.toFloat() / hDp
}

object Kinds {
    val Hud = WidgetKind("hud", "HUD", "HUD", "5×2", HudWidget::class.java, 350, 150) { c, w, h -> HudWidget().preview(c, w, h) }
    val Tithi = WidgetKind("tithi", "Panchang", "TITHI", "2×2", TithiWidget::class.java, 156, 156) { c, w, h -> TithiWidget.preview(c, w, h) }
    val Streaks = WidgetKind("streaks", "Streaks", "STREAKS", "3×3", StreaksWidget::class.java, 240, 240) { c, w, h -> StreaksWidget.preview(c, w, h) }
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
    val F1 = WidgetKind("f1", "Formula 1", "F1", "4×2", F1Widget::class.java, 320, 150) { c, w, h -> F1Widget().preview(c, w, h) }
    val Wiki = WidgetKind("wiki", "Wikipedia", "ARTICLE", "2×2", WikiWidget::class.java, 156, 156) { c, w, h -> WikiWidget().preview(c, w, h) }
    val WikiBody = WidgetKind("wiki_body", "Wikipedia text", "TEXT", "2×2", WikiBodyWidget::class.java, 156, 156) { c, w, h -> WikiBodyWidget().preview(c, w, h) }

    /** Gallery order. */
    val Breathe = WidgetKind("breathe", "Breathe", "BREATHE", "2×2", BreatheWidget::class.java, 156, 156) { c, w, h -> BreatheWidget.preview(c, w, h) }

    val all = listOf(Hud, Breathe, Tithi, TithiEditorial, Streaks, CountdownSwiss, CountdownShape, CountdownGiant, MusicDepth, MusicFrame, MusicRound, Team, F1, Kanji, KanjiGiant, Examples, Wiki, WikiBody)
}

/** The widget's picture, scaled to fit the space it is given (keeps the widget's own proportions). */
@Composable
fun WidgetImage(kind: WidgetKind, modifier: Modifier = Modifier, radius: Dp = 24.dp, plain: Boolean = false) {
    val c = LocalContext.current
    val density = LocalDensity.current.density
    // Widgets are drawn for a wallpaper and follow the phone's light or dark, not the app's: the backdrop does the same.
    val sysDark = (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val back = if (sysDark) Color(0xFF0C0C0C) else Color(0xFFF3F1EA)
    var bmp by remember(kind.id) { mutableStateOf<ImageBitmap?>(null) }
    val tick = Preview.tick
    LaunchedEffect(kind.id, tick) {
        // The widget itself is redrawn first; wait a moment so the picture agrees with it.
        if (bmp != null) delay(300)
        val w = (kind.wDp * density).toInt()
        val h = (kind.hDp * density).toInt()
        val b = withContext(Dispatchers.Default) { runCatching { kind.draw(c.applicationContext, w, h).asImageBitmap() }.getOrNull() }
        if (b != null) bmp = b
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val r = kind.ratio
        val fitW = if (maxWidth / maxHeight > r) maxHeight * r else maxWidth
        val fitH = fitW / r
        // plain: no backdrop and no clip, so only the widget's own shape is drawn (a round widget is round)
        Box(if (plain) Modifier.size(fitW, fitH) else Modifier.size(fitW, fitH).clip(RoundedCornerShape(radius)).background(back)) {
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
private const val POSTER_WDTH = 100f

/** The back arrow plus the gap after it, as a fraction of the title's font size. */
private const val ARROW_EM = 0.46f

/** One line of a poster title; the arrow, when it has one, is set before the text (and takes the place of an indent). */
private class PosterLine(val text: String, val arrow: Boolean = false)

/** The lines of a title, and the line the widget sits beside (null: it sits over the title's corner or above it). */
private class PosterPlan(val lines: List<PosterLine>, val widgetLine: Int? = null)

/** Splits a title into the one or two lines it is set on, breaking a long word mid-word like a poster. */
private fun posterLines(text: String): List<String> {
    if (text.isBlank()) return emptyList()
    val key = text.uppercase()
    val at = TitleBreaks[key] ?: if (key.length >= 7 && ' ' !in key) (key.length + 1) / 2 else null
    return if (at == null) listOf(text) else listOf(text.take(at), text.drop(at))
}

private fun posterPlan(title: String): PosterPlan {
    // The HUD is written out in full, "Heads-Up Display": the arrow stands in for the indent on the first line, "Up" is
    // flush left with the widget beside it, and "Display" runs the full width.
    if (title.equals("HUD", ignoreCase = true)) {
        return PosterPlan(listOf(PosterLine("Heads-", arrow = true), PosterLine("Up"), PosterLine("Display")), widgetLine = 1)
    }
    val parts = posterLines(title)
    return PosterPlan(parts.mapIndexed { i, t -> PosterLine(t, arrow = i == parts.lastIndex) })
}

/** The poster type: light, tight, one width. */
@Composable
private fun posterStyle(sizeDp: Float, color: Color): TextStyle {
    val c = LocalContext.current
    val d = LocalDensity.current
    return TextStyle(
        fontFamily = WFonts.poster(c, POSTER_WDTH), fontWeight = FontWeight.Light,
        fontSize = with(d) { sizeDp.dp.toSp() }, lineHeight = with(d) { (sizeDp * 0.9f).dp.toSp() },
        letterSpacing = with(d) { (-0.02f * sizeDp).dp.toSp() }, color = color,
    )
}

/** Measures how wide (in dp) a piece of poster text is at a given size. */
@Composable
private fun rememberPosterWidth(): (String, Float) -> Float {
    val measurer = rememberTextMeasurer()
    val d = LocalDensity.current
    val c = LocalContext.current
    return remember(measurer, d, c) {
        { text: String, size: Float ->
            val style = TextStyle(
                fontFamily = WFonts.poster(c, POSTER_WDTH), fontWeight = FontWeight.Light,
                fontSize = with(d) { size.dp.toSp() }, letterSpacing = with(d) { (-0.02f * size).dp.toSp() },
            )
            with(d) { measurer.measure(AnnotatedString(text), style = style, softWrap = false, maxLines = 1).size.width.toDp().value }
        }
    }
}

/**
 * The font size for a title: the one at which its longest piece just overflows the screen. "Just" means the last letter
 * may run off by up to 40% of its own width, so a letter is never lost, and the arrow's room is taken into account.
 */
private fun fitPosterSize(plan: PosterPlan, widthDp: Float, widthOf: (String, Float) -> Float): Float {
    val ref = 100f
    var best = Float.MAX_VALUE
    for (line in plan.lines) {
        if (line.text.isBlank()) continue
        val full = widthOf(line.text, ref)
        val last = widthOf(line.text.takeLast(1), ref)
        val textRef = full - 0.4f * last
        best = minOf(best, widthDp / (textRef / ref + (if (line.arrow) ARROW_EM else 0f)))
    }
    return if (best == Float.MAX_VALUE) 120f else best.coerceIn(84f, 200f)
}

/** The back arrow: a thick shaft and a curved head, the accent colour. [sizeDp] is its width and height. */
@Composable
private fun PosterArrow(sizeDp: Float, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(sizeDp.dp)) {
        val w = size.width
        val h = size.height
        val sw = h * 0.15f
        drawLine(color, Offset(w * 0.98f, h / 2), Offset(w * 0.04f, h / 2), strokeWidth = sw, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.52f, h * 0.06f)
            quadraticTo(w * 0.46f, h * 0.38f, w * 0.04f, h / 2)
            quadraticTo(w * 0.46f, h * 0.62f, w * 0.52f, h * 0.94f)
        }
        drawPath(head, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** The huge title, set at [size]: its lines left-aligned, bleeding a little off the right edge. */
@Composable
private fun PosterTitle(plan: PosterPlan, size: Float, ink: Color, accent: Color, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clipToBounds()) {
        plan.lines.forEach { line ->
            Row(Modifier.offset(x = (-size * 0.035f).dp), verticalAlignment = Alignment.CenterVertically) {
                if (line.arrow) {
                    Box(
                        Modifier.padding(start = (size * 0.05f).dp).size(width = (size * ARROW_EM).dp, height = (size * 0.6f).dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onBack() },
                        contentAlignment = Alignment.CenterStart,
                    ) { PosterArrow(size * 0.36f, accent) }
                }
                Text(
                    line.text, style = posterStyle(size, ink), maxLines = 1, softWrap = false,
                    modifier = Modifier.wrapContentWidth(align = Alignment.Start, unbounded = true),
                )
            }
        }
    }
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
 * The title is set at the size where its longest piece just overflows the screen. A widget under about half the width
 * sits over the title's corner; a bigger one sits above the title; the HUD sits beside the "Up" of "Heads-Up Display".
 * The widget is drawn plain, with no box behind it. The numbers go in the empty space above. With several widgets on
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
    val widthOf = rememberPosterWidth()
    val openFlag = { ctl?.fraction ?: 0f }
    val showBig by remember { derivedStateOf { openFlag() < 0.6f } }
    val showSmall by remember { derivedStateOf { openFlag() > 0.4f } }

    BoxWithConstraints(
        modifier.fillMaxSize().draggable(
            // pulling anywhere on the poster, the widget included, opens the sheet; pulling the header down closes it
            orientation = Orientation.Vertical,
            enabled = ctl != null,
            state = rememberDraggableState { ctl?.dragBy(it) },
            onDragStopped = { ctl?.settle(it) },
        ),
    ) {
        val w = maxWidth.value
        val h = maxHeight.value
        val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding().value

        // the title
        val size = remember(plan, w) { fitPosterSize(plan, w, widthOf) }
        val lineH = size * 0.9f
        val titleTop = h - plan.lines.size * lineH + size * 0.12f

        // the widget, as it sits on the poster (dp): where, and how big
        val natW = kind?.wDp?.toFloat() ?: 0f
        val natH = kind?.hDp?.toFloat() ?: 0f
        val beside = plan.widgetLine != null && kind != null
        val overCorner = !beside && kind != null && kind.ratio < 1.5f && natW <= w * 0.46f
        var wR = natW
        var hR = natH
        var xR = w - natW - 20f
        var yR: Float
        if (beside && kind != null) {
            // as tall as the line of type it sits beside, and no wider than the space left of the screen edge
            val lineTop = titleTop + plan.widgetLine!! * lineH
            hR = lineH * 0.94f
            wR = hR * kind.ratio
            val textEnd = widthOf(plan.lines[plan.widgetLine].text, size) + size * 0.05f + 16f
            xR = maxOf(textEnd, w - 20f - wR)
            if (xR + wR > w - 12f) { wR = w - 12f - xR; hR = wR / kind.ratio }
            yR = lineTop + (lineH - hR) / 2f
        } else {
            yR = if (overCorner) titleTop + lineH * 0.5f - hR else titleTop - hR - 14f
        }
        yR = yR.coerceAtLeast(status + 64f)

        // where the widget goes when the sheet is open (dp): to the right, under the small title
        val titleRowH = 52f
        val widgetRowH = 76f
        val sD = if (kind == null) 1f else minOf(widgetRowH / hR, 170f / wR)
        val xD = w - 18f - wR * sD
        val yD = status + 8f + titleRowH + 8f
        val dockDp = status + 8f + titleRowH + (if (kind != null) 8f + widgetRowH else 0f) + 12f
        SideEffect { ctl?.dockPx = with(density) { dockDp.dp.toPx() } }

        // the atmosphere
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to tint.top, 0.82f to tint.bottom, 1f to tint.bottom),
            ),
        )

        // the poster
        Box(Modifier.fillMaxSize()) {
            if (showBig) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = (1f - 2f * openFlag()).coerceIn(0f, 1f) }) {
                    // the top line: what it is, and the way into the settings
                    Row(
                        Modifier.fillMaxWidth().padding(top = (status + 14f).dp, start = 20.dp, end = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            if (kind != null) {
                                LiveDot()
                                Text("LIVE · ${kind.size}", style = wMono(10, tint.soft, FontWeight.Bold, 1.4f))
                            }
                        }
                        Text(
                            "SETTINGS ↑", style = wMono(10, tint.ink, FontWeight.Bold, 1.4f),
                            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { ctl?.open() }.padding(horizontal = 6.dp, vertical = 8.dp),
                        )
                    }

                    // the numbers, in the empty space above the widget
                    if (spec.isNotEmpty()) {
                        val roomTop = status + 64f
                        val roomBottom = minOf(if (kind != null) yR else titleTop, titleTop) - 56f
                        val specY = roomTop + (roomBottom - roomTop - 74f).coerceAtLeast(0f) * 0.45f
                        Row(
                            Modifier.offset(y = specY.dp).fillMaxWidth().padding(horizontal = 20.dp),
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

                    // the switcher: beside a widget that sits over the corner, above one that sits over the title
                    if (kind != null && kinds.size > 1 && !beside) {
                        FlowRow(
                            Modifier.offset(x = 20.dp, y = (if (overCorner) yR else yR - 34f).dp).width((if (overCorner) xR - 36f else w - 40f).coerceAtLeast(60f).dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) { kinds.forEachIndexed { i, k -> StageChip(k.short, i == sel, tint) { sel = i } } }
                    }

                    // the title
                    PosterTitle(plan, size, tint.ink, tint.accent, onBack, Modifier.align(Alignment.BottomStart).offset(y = (size * 0.12f).dp))
                }
            }
        }

        // the widget itself: one element that glides from the poster to the header
        if (kind != null) {
            Box(
                Modifier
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
            ) { WidgetImage(kind, Modifier.fillMaxSize(), plain = true) }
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
