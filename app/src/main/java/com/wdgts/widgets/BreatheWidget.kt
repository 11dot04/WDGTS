package com.wdgts.widgets

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.compose.remote.creation.compose.action.valueChangeAction
import androidx.compose.remote.creation.compose.capture.captureSingleRemoteDocument
import androidx.compose.remote.creation.compose.layout.RemoteAlignment
import androidx.compose.remote.creation.compose.layout.RemoteBox
import androidx.compose.remote.creation.compose.layout.RemoteCanvas
import androidx.compose.remote.creation.compose.layout.RemoteComposable
import androidx.compose.remote.creation.compose.layout.RemoteOffset
import androidx.compose.remote.creation.compose.layout.RemoteSize
import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.clickable
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.state.MutableRemoteFloat
import androidx.compose.remote.creation.compose.state.RemoteFloat
import androidx.compose.remote.creation.compose.state.RemotePaint
import androidx.compose.remote.creation.compose.state.RemotePaintingStyle
import androidx.compose.remote.creation.compose.state.RemoteString
import androidx.compose.remote.creation.compose.state.RemoteTimeVariables
import androidx.compose.remote.creation.compose.state.rc
import androidx.compose.remote.creation.compose.state.rf
import androidx.compose.remote.creation.compose.state.rs
import androidx.compose.remote.creation.profile.RcPlatformProfiles
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.wdgts.R
import com.wdgts.core.Prefs
import com.wdgts.core.Render
import kotlinx.coroutines.runBlocking

/**
 * A breathing pattern: seconds breathing in, holding full, breathing out, holding empty.
 *
 * The whole cycle must divide an hour exactly (3600 s). The launcher's clock variable wraps every hour, and a cycle
 * that divides it makes that wrap land on the start of a breath instead of cutting one in half.
 */
/** The three drawings, after Nothing's Breathing break widgets: Calm (rays), Focus (meridians), Relax (circle and lenses). */
enum class BreatheArt(val label: String) { CALM("CALM"), FOCUS("FOCUS"), RELAX("RELAX") }

class BreathePattern(
    val name: String,
    val inhale: Int,
    val holdIn: Int,
    val exhale: Int,
    val holdOut: Int,
    val blurb: String,
    val art: BreatheArt,
) {
    val total: Int get() = inhale + holdIn + exhale + holdOut

    /** A tap runs about a minute of breathing: whole cycles, so it always ends on an empty breath. */
    val cycles: Int get() = maxOf(2, Math.round(60f / total))

    /** Breaths a minute at this pace. */
    val perMinute: Float get() = 60f / total

    /** "4·4·4·4": the four numbers as a person says them. */
    val spoken: String get() = "$inhale·$holdIn·$exhale·$holdOut"
}

val BREATHE_PATTERNS = listOf(
    BreathePattern("Box", 4, 4, 4, 4, "Four in, four held, four out, four held. Steady and even; good before something stressful.", BreatheArt.FOCUS),
    BreathePattern("Calm", 5, 0, 5, 0, "Five in, five out: about six breaths a minute, the pace that tends to settle heart rate.", BreatheArt.CALM),
    BreathePattern("Long out", 4, 0, 8, 0, "A short breath in and a long one out. The slow exhale is what quietens you down.", BreatheArt.RELAX),
    BreathePattern("4-7-8", 4, 7, 8, 1, "Four in, seven held, eight out, with a one second rest so the cycle lasts twenty.", BreatheArt.RELAX),
)

/**
 * The breathing widget. It is not a bitmap: it sends the launcher a small drawn document (Remote Compose, which
 * Android 15 and up carries inside a RemoteViews) in which the circle's size, the word and the countdown are formulas
 * of the clock. The launcher evaluates them every frame by itself, so the app sleeps and nothing is re-pushed.
 *
 * At rest it is a still drawing. A tap starts about a minute of guided breathing (the drawing swells and shrinks, the
 * word and the seconds left show), then it settles back. The tap is handled inside the document: it stores the
 * document's own animation clock, and every frame is a formula of the time since that tap. Choosing a different
 * pattern in the app rebuilds the document with that pattern's numbers.
 */
class BreatheWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = build(context)
        for (id in appWidgetIds) appWidgetManager.updateAppWidget(id, views)
    }

    companion object {
        fun pattern(c: Context): BreathePattern = BREATHE_PATTERNS[Prefs.breathePattern(c).coerceIn(0, BREATHE_PATTERNS.lastIndex)]

        /** Rebuild every placed Breathe widget, after the pattern changed. */
        fun refreshAll(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, BreatheWidget::class.java))
            if (ids.isEmpty()) return
            val views = build(c)
            for (id in ids) m.updateAppWidget(id, views)
        }

        private fun build(c: Context): RemoteViews {
            // The platform only knows how to play a drawn document from Android 15 (API 35) on.
            if (Build.VERSION.SDK_INT < 35) return RemoteViews(c.packageName, R.layout.widget_breathe_loading)
            return drawn(c, pattern(c))
        }

        @RequiresApi(35)
        @SuppressLint("RestrictedApiAndroidX")
        private fun drawn(c: Context, p: BreathePattern): RemoteViews {
            val doc = runBlocking {
                captureSingleRemoteDocument(
                    context = c,
                    // the profile that says "this document is for a home-screen widget"
                    profile = RcPlatformProfiles.WIDGETS_V6,
                ) { BreatheContent(p, 11f * c.resources.displayMetrics.density, 1.6f * c.resources.displayMetrics.density) }
            }
            return RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(doc.bytes)).build())
        }

        /**
         * One still frame, for the in-app preview and the gallery: the widget at rest, the drawing half full.
         */
        fun preview(c: Context, w: Int, h: Int): Bitmap = Render.bitmap(w, h) {
            val ink = 0xFFF2F2EE.toInt()
            val p = pattern(c)
            val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt() }
            drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h * 0.16f, h * 0.16f, card)

            val m = minOf(w, h).toFloat()
            val cx = w / 2f
            val cy = h * 0.54f
            val maxR = m * 0.34f
            val level = 0.5f                                   // the resting pose
            val r = maxR * (0.42f + 0.58f * level)
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = m * 0.011f; color = ink }
            val faint = Paint(line).apply { alpha = 90 }
            when (p.art) {
                BreatheArt.CALM -> for (i in 0 until 8) {
                    val a = Math.PI / 4 * i
                    val inner = maxR * (0.10f + 0.34f * level)
                    val outer = maxR * (0.34f + 0.66f * level)
                    drawLine(cx + inner * Math.cos(a).toFloat(), cy + inner * Math.sin(a).toFloat(),
                        cx + outer * Math.cos(a).toFloat(), cy + outer * Math.sin(a).toFloat(), line)
                }
                BreatheArt.FOCUS -> {
                    val open = 0.30f + 0.70f * level
                    for (f in floatArrayOf(0.2f, 0.4f, 0.6f, 0.8f, 1f)) {
                        val ww = r * f * open
                        drawOval(RectF(cx - ww, cy - r, cx + ww, cy + r), line)
                    }
                }
                BreatheArt.RELAX -> {
                    drawCircle(cx, cy, r, line)
                    val open = 0.25f + 0.75f * level
                    for (f in floatArrayOf(0.45f, 0.8f)) {
                        val ww = r * f * open
                        drawOval(RectF(cx - ww, cy - r, cx + ww, cy + r), faint)
                    }
                }
            }
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                textSize = m * 0.07f; letterSpacing = 0.06f
            }
            val pad = m * 0.09f
            text.textAlign = Paint.Align.LEFT
            drawText(p.art.label, pad, pad + text.textSize, text)
            text.textAlign = Paint.Align.CENTER
            drawText("TAP TO BREATHE", cx, h - pad, text)
        }
    }
}

/** 0 below zero, 1 above one, itself in between. */
private fun clamp01(x: RemoteFloat): RemoteFloat =
    x.isLessThan(0f.rf).select(0f.rf, x.isGreaterThan(1f.rf).select(1f.rf, x))

/** Smoothstep: 0 to 1 with a soft start and a soft end, so the breath eases instead of ramping. */
private fun ease(x: RemoteFloat): RemoteFloat = x * x * (3f.rf - 2f.rf * x)

/** How full the drawing sits when nobody is breathing with it. */
private const val REST_LEVEL = 0.5f

/** Eight ray directions for Calm, as unit vectors (cos, sin) of 0, 45, 90 ... degrees. */
private val RAYS = (0 until 8).map { i -> Math.cos(Math.PI / 4 * i).toFloat() to Math.sin(Math.PI / 4 * i).toFloat() }

@Composable
@RemoteComposable
@SuppressLint("RestrictedApiAndroidX")
private fun BreatheContent(p: BreathePattern, textPx: Float, linePx: Float) {
    val ink = Color(0xFFF2F2EE)

    // The document's own clock, stored at the moment of the tap. Far in the past = no session yet.
    val start = remember { MutableRemoteFloat(-1000f) }
    val since = RemoteTimeVariables.animationTime - start
    val sessionEnd = (p.cycles * p.total).toFloat().rf
    // 1 while a session runs, 0 otherwise
    val run: RemoteFloat = since.isLessThan(0f.rf).select(0f.rf, since.isGreaterThan(sessionEnd).select(0f.rf, 1f.rf))
    val running = run.isGreaterThan(0.5f.rf)

    // where we are in the cycle, in seconds, and the four boundaries between the phases
    val t = since % p.total.toFloat().rf
    val b1 = p.inhale.toFloat().rf
    val b2 = (p.inhale + p.holdIn).toFloat().rf
    val b3 = (p.inhale + p.holdIn + p.exhale).toFloat().rf
    val end = p.total.toFloat().rf

    // 0 empty, 1 full. A pattern with no hold has b2 equal to b1, so no phase of length zero is ever divided by.
    val breathedIn = ease(clamp01(t / b1))
    val breathedOut = ease(clamp01((t - b2) / p.exhale.toFloat().rf))
    val breathing = breathedIn - breathedOut
    val level = run * breathing + (1f.rf - run) * REST_LEVEL.rf

    val word: RemoteString =
        t.isLessThan(b1).select("INHALE".rs, t.isLessThan(b2).select("HOLD".rs, t.isLessThan(b3).select("EXHALE".rs, "HOLD".rs)))
    val phaseEnd = t.isLessThan(b1).select(b1, t.isLessThan(b2).select(b2, t.isLessThan(b3).select(b3, end)))
    val left = (phaseEnd - t + 0.9999f.rf).toRemoteInt().toRemoteString()

    RemoteBox(
        modifier = RemoteModifier.fillMaxSize().clickable(valueChangeAction(start, RemoteTimeVariables.animationTime)),
        contentAlignment = RemoteAlignment.Center,
    ) {
        RemoteCanvas(modifier = RemoteModifier.fillMaxSize()) {
            val corner = size.minDimension * 0.16f.rf
            drawRoundRect(
                paint = RemotePaint {
                    color = Color(0xFF111111).rc
                    style = RemotePaintingStyle.Fill
                },
                cornerRadius = RemoteOffset(corner, corner),
            )

            val line = RemotePaint {
                color = ink.rc
                style = RemotePaintingStyle.Stroke
                strokeWidth = linePx.rf
            }
            val faint = RemotePaint {
                color = ink.copy(alpha = 0.35f).rc
                style = RemotePaintingStyle.Stroke
                strokeWidth = linePx.rf
            }
            val cx = size.width * 0.5f.rf
            val cy = size.height * 0.54f.rf
            val m = size.minDimension
            val maxR = m * 0.34f.rf
            val r = maxR * (0.42f.rf + 0.58f.rf * level)           // the drawing's radius, from small (empty) to full

            when (p.art) {
                BreatheArt.CALM -> {
                    // eight rays that draw in toward the middle on the out-breath
                    val inner = maxR * (0.10f.rf + 0.34f.rf * level)
                    val outer = maxR * (0.34f.rf + 0.66f.rf * level)
                    for ((dx, dy) in RAYS) {
                        drawLine(
                            paint = line,
                            start = RemoteOffset(cx + inner * dx.rf, cy + inner * dy.rf),
                            end = RemoteOffset(cx + outer * dx.rf, cy + outer * dy.rf),
                        )
                    }
                }
                BreatheArt.FOCUS -> {
                    // meridian lenses that open as the breath fills
                    val open = 0.30f.rf + 0.70f.rf * level
                    for (f in floatArrayOf(0.2f, 0.4f, 0.6f, 0.8f, 1f)) {
                        val w = r * (f.rf * open)
                        drawOval(
                            paint = line,
                            topLeft = RemoteOffset(cx - w, cy - r),
                            size = RemoteSize(w * 2f.rf, r * 2f.rf),
                        )
                    }
                }
                BreatheArt.RELAX -> {
                    // a circle with two lenses inside it that open the same way
                    drawCircle(paint = line, radius = r, center = RemoteOffset(cx, cy))
                    val open = 0.25f.rf + 0.75f.rf * level
                    for (f in floatArrayOf(0.45f, 0.8f)) {
                        val w = r * (f.rf * open)
                        drawOval(
                            paint = faint,
                            topLeft = RemoteOffset(cx - w, cy - r),
                            size = RemoteSize(w * 2f.rf, r * 2f.rf),
                        )
                    }
                }
            }

            val small = RemotePaint {
                color = ink.rc
                style = RemotePaintingStyle.Fill
                textSize = textPx.rf
            }
            val pad = m * 0.09f.rf
            // top left: which drawing; top right: seconds left in the phase while it runs
            drawAnchoredText(text = p.art.label.rs, anchorX = pad, anchorY = pad, paint = small, panX = (-1f).rf, panY = (-1f).rf)
            drawAnchoredText(
                text = running.select(left, "".rs),
                anchorX = size.width - pad, anchorY = pad, paint = small, panX = 1f.rf, panY = (-1f).rf,
            )
            // bottom: the word while it runs, the invitation while it rests
            drawAnchoredText(
                text = running.select(word, "TAP TO BREATHE".rs),
                anchorX = cx, anchorY = size.height - pad, paint = small, panX = 0f.rf, panY = 1f.rf,
            )
        }
    }
}
