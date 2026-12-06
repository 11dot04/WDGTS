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
fun WidgetImage(kind: WidgetKind, modifier: Modifier = Modifier, radius: Dp = 24.dp) {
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
        Box(Modifier.size(fitW, fitH).clip(RoundedCornerShape(radius)).background(back)) {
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

/** The font size of a poster title, in dp. Every screen's title is this size. */
private const val POSTER_SIZE = 150

/** Splits a title into the one or two lines it is set on, breaking a long word mid-word like a poster. */
private fun posterLines(text: String): List<String> {
    if (text.isBlank()) return emptyList()
    val key = text.uppercase()
    val at = TitleBreaks[key] ?: if (key.length >= 7 && ' ' !in key) (key.length + 1) / 2 else null
    return if (at == null) listOf(text) else listOf(text.take(at), text.drop(at))
}

/** The poster type: light, wide, tight. [wdth] is the width axis, narrowed by the fitting code when a line is too wide. */
@Composable
private fun posterStyle(sizeDp: Float, color: Color, wdth: Float): TextStyle {
    val c = LocalContext.current
    val d = LocalDensity.current
    return TextStyle(
        fontFamily = WFonts.poster(c, wdth), fontWeight = FontWeight.Light,
        fontSize = with(d) { sizeDp.dp.toSp() }, lineHeight = with(d) { (sizeDp * 0.9f).dp.toSp() },
        letterSpacing = with(d) { (-0.02f * sizeDp).dp.toSp() }, color = color,
    )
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

/**
 * The huge title: one or two lines of light type, bleeding a little off both edges. The last line starts with the back
 * arrow. Each line takes the widest width axis that keeps it within about 8% of the screen width.
 */
@Composable
private fun PosterTitle(lines: List<String>, ink: Color, accent: Color, screenWidthDp: Float, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val d = LocalDensity.current
    val c = LocalContext.current
    val arrowW = POSTER_SIZE * 0.36f
    val gap = POSTER_SIZE * 0.10f
    Column(modifier.fillMaxWidth().clipToBounds()) {
        lines.forEachIndexed { i, line ->
            val last = i == lines.lastIndex
            val room = screenWidthDp * 1.08f - (if (last) arrowW + gap + 6f else 0f)
            val steps = listOf(118f, 108f, 100f, 92f, 84f, 75f)
            val base = posterStyle(POSTER_SIZE.toFloat(), ink, 118f)
            val wdth = remember(line, room) {
                steps.firstOrNull { w ->
                    with(d) {
                        measurer.measure(AnnotatedString(line), style = base.copy(fontFamily = WFonts.poster(c, w)), softWrap = false).size.width.toDp().value <= room
                    }
                } ?: steps.last()
            }
            Row(Modifier.offset(x = (-POSTER_SIZE * 0.035f).dp), verticalAlignment = Alignment.CenterVertically) {
                if (last) {
                    Box(
                        Modifier.padding(start = (POSTER_SIZE * 0.05f).dp).size(width = (arrowW + gap).dp, height = (POSTER_SIZE * 0.6f).dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onBack() },
                        contentAlignment = Alignment.CenterStart,
                    ) { PosterArrow(arrowW, accent) }
                }
                Text(
                    line, style = posterStyle(POSTER_SIZE.toFloat(), ink, wdth), maxLines = 1, softWrap = false,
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
 * little data beside it. Drawn full screen. Pulling it up opens the settings sheet; as the sheet opens, the title folds
 * into a header on top and the widget shrinks to sit beside it.
 *
 * With several widgets on one screen (the two countdowns, the three music widgets) small chips switch which is shown.
 * Given [spec] readouts, a square widget shares the poster with them. [height] is kept for older callers and ignored.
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
    val lines = remember(title) { posterLines(title.orEmpty()) }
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

        // where everything sits when the poster is showing (dp)
        val lineH = POSTER_SIZE * 0.9f
        val titleTop = h - lines.size * lineH + POSTER_SIZE * 0.12f
        val wC = kind?.wDp?.toFloat() ?: 0f
        val hC = kind?.hDp?.toFloat() ?: 0f
        val narrow = kind != null && kind.ratio < 1.5f
        val xC = w - wC - 20f
        val yC = (if (narrow) titleTop + lineH * 0.5f - hC else titleTop - hC - 14f).coerceAtLeast(status + 64f)

        // where the widget goes when the sheet is open (dp): to the right, under the small title
        val titleRowH = 52f
        val widgetRowH = 76f
        val sD = if (kind == null) 1f else minOf(widgetRowH / hC, 170f / wC)
        val xD = w - 18f - wC * sD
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
                    // chips and data beside a square widget; above a wide one
                    if (kind != null && narrow) {
                        Column(
                            Modifier.offset(x = 20.dp, y = yC.dp).width((xC - 20f - 16f).coerceAtLeast(60f).dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (kinds.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                kinds.forEachIndexed { i, k -> StageChip(k.short, i == sel, tint) { sel = i } }
                            }
                            spec.forEach { item ->
                                Column {
                                    Box(Modifier.fillMaxWidth().height(1.5.dp).background(tint.ink))
                                    Spacer(Modifier.height(2.dp))
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text(item.value, style = posterStyle(46f, tint.ink, 100f), maxLines = 1, softWrap = false)
                                        if (item.unit != null) Text(item.unit, style = wMono(11, tint.ink, FontWeight.Bold, 0f), modifier = Modifier.padding(start = 3.dp, top = 6.dp))
                                    }
                                    Text(item.caption.uppercase(), style = wMono(9, tint.soft, FontWeight.Medium, 1.2f))
                                }
                            }
                        }
                    } else if (kind != null && kinds.size > 1) {
                        FlowRow(
                            Modifier.offset(x = 20.dp, y = (yC - 34f).dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) { kinds.forEachIndexed { i, k -> StageChip(k.short, i == sel, tint) { sel = i } } }
                    }
                    // the title
                    PosterTitle(lines, tint.ink, tint.accent, w, onBack, Modifier.align(Alignment.BottomStart).offset(y = (POSTER_SIZE * 0.12f).dp))
                }
            }
        }

        // the widget itself: one element that glides from the poster to the header
        if (kind != null) {
            Box(
                Modifier
                    .offset(x = xC.dp, y = yC.dp)
                    .size(wC.dp, hC.dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        val e = ctl?.fraction ?: 0f
                        val s = lerp(1f, sD, e)
                        scaleX = s
                        scaleY = s
                        translationX = (xD - xC).dp.toPx() * e
                        translationY = (yD - yC).dp.toPx() * e
                    },
            ) { WidgetImage(kind, Modifier.fillMaxSize(), radius = 26.dp) }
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
                        title.orEmpty(), style = posterStyle(40f, tint.ink, 108f), maxLines = 1, softWrap = false,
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
